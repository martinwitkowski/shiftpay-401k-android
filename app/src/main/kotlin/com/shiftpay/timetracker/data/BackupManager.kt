package com.shiftpay.timetracker.data

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import com.shiftpay.timetracker.domain.CsvBackupCodec
import com.shiftpay.timetracker.model.AppStateData
import com.shiftpay.timetracker.model.BackupSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class BackupExecutionResult(
    val success: Boolean,
    val updatedSettings: BackupSettings,
    val message: String
)

interface BackupService {
    suspend fun linkBackupFile(uri: Uri, state: AppStateData): BackupExecutionResult
    suspend fun performBackup(state: AppStateData): BackupExecutionResult
    suspend fun createShareableCsvUri(state: AppStateData): Uri
    suspend fun readCsvFromUri(uri: Uri): String
    fun syncDailySchedule(enabled: Boolean)
}

class AndroidBackupManager(private val context: Context) : BackupService {

    companion object {
        const val DEFAULT_BACKUP_FILENAME = "ShiftPay_Backup.csv"
        private const val DOCUMENTS_SUBFOLDER = "ShiftPay"
    }

    override suspend fun linkBackupFile(uri: Uri, state: AppStateData): BackupExecutionResult =
        withContext(Dispatchers.IO) {
            val displayName = resolveDisplayName(uri) ?: DEFAULT_BACKUP_FILENAME

            // Request persistent read/write permission so future saves overwrite automatically.
            // Some Google Drive SAF providers only grant one-time access; handle both cleanly.
            val persistentGranted = runCatching {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                context.contentResolver.takePersistableUriPermission(uri, flags)
                true
            }.getOrDefault(false)

            val csv = CsvBackupCodec.exportToCsv(state.entries, state.paySettings, state.payrollPeriodSettings)
            val linkedWritten = writeToContentUri(uri, csv)
            val localWritten = writeLocalSafetyCopy(csv)

            val now = System.currentTimeMillis()
            val summary = when {
                linkedWritten && persistentGranted ->
                    "Auto-sync linked to $displayName (+ Documents copy)"
                linkedWritten && !persistentGranted ->
                    "Saved to $displayName (one-time Drive write; local Documents copy auto-updates)"
                localWritten ->
                    "Saved local copy in Documents/$DOCUMENTS_SUBFOLDER/$DEFAULT_BACKUP_FILENAME"
                else ->
                    "Could not write backup file"
            }

            val updated = state.backupSettings.copy(
                linkedUri = if (persistentGranted) uri.toString() else state.backupSettings.linkedUri,
                linkedDisplayName = if (persistentGranted) displayName else displayName,
                persistentUriSupported = persistentGranted,
                lastBackupTimestampMs = if (linkedWritten || localWritten) now else state.backupSettings.lastBackupTimestampMs,
                lastBackupSummary = summary
            )

            BackupExecutionResult(
                success = linkedWritten || localWritten,
                updatedSettings = updated,
                message = summary
            )
        }

    override suspend fun performBackup(state: AppStateData): BackupExecutionResult =
        withContext(Dispatchers.IO) {
            val csv = CsvBackupCodec.exportToCsv(state.entries, state.paySettings, state.payrollPeriodSettings)
            val settings = state.backupSettings
            var persistentStillValid = settings.persistentUriSupported
            var linkedWritten = false

            val linkedUriString = settings.linkedUri
            if (linkedUriString != null && persistentStillValid) {
                val parsedUri = Uri.parse(linkedUriString)
                linkedWritten = writeToContentUri(parsedUri, csv)
                if (!linkedWritten) {
                    persistentStillValid = false
                }
            }

            val localWritten = writeLocalSafetyCopy(csv)
            val now = System.currentTimeMillis()
            val displayName = settings.linkedDisplayName ?: DEFAULT_BACKUP_FILENAME

            val summary = when {
                linkedWritten -> "Synced to $displayName + Documents/$DOCUMENTS_SUBFOLDER"
                localWritten && linkedUriString != null && !persistentStillValid ->
                    "Updated Documents/$DOCUMENTS_SUBFOLDER (re-link Drive file or tap Share for cloud sync)"
                localWritten -> "Backed up to Documents/$DOCUMENTS_SUBFOLDER/$DEFAULT_BACKUP_FILENAME"
                else -> "Backup failed — tap Share CSV to export manually"
            }

            val updated = settings.copy(
                persistentUriSupported = persistentStillValid,
                lastBackupTimestampMs = if (linkedWritten || localWritten) now else settings.lastBackupTimestampMs,
                lastBackupSummary = summary
            )

            BackupExecutionResult(
                success = linkedWritten || localWritten,
                updatedSettings = updated,
                message = summary
            )
        }

    override suspend fun createShareableCsvUri(state: AppStateData): Uri =
        withContext(Dispatchers.IO) {
            val csv = CsvBackupCodec.exportToCsv(state.entries, state.paySettings, state.payrollPeriodSettings)
            val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val exportFile = File(exportDir, DEFAULT_BACKUP_FILENAME)
            exportFile.writeText(csv, Charsets.UTF_8)
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                exportFile
            )
        }

    override suspend fun readCsvFromUri(uri: Uri): String =
        withContext(Dispatchers.IO) {
            context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                ?: throw IllegalStateException("Could not open selected CSV file.")
        }

    override fun syncDailySchedule(enabled: Boolean) {
        if (enabled) {
            DailyBackupWorker.schedule(context)
        } else {
            DailyBackupWorker.cancel(context)
        }
    }

    private fun writeToContentUri(uri: Uri, content: String): Boolean {
        return runCatching {
            val stream = context.contentResolver.openOutputStream(uri, "wt")
                ?: context.contentResolver.openOutputStream(uri, "w")
                ?: return false
            stream.use { out ->
                out.write(content.toByteArray(Charsets.UTF_8))
                out.flush()
            }
            true
        }.getOrDefault(false)
    }

    /**
     * Keeps an always-up-to-date CSV copy in Documents/ShiftPay/ShiftPay_Backup.csv
     * (no storage permission required on Android 10+ via MediaStore).
     */
    private fun writeLocalSafetyCopy(content: String): Boolean {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val relativePath = "${Environment.DIRECTORY_DOCUMENTS}/$DOCUMENTS_SUBFOLDER/"
                val collection = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)

                val existingUri = findExistingMediaStoreFile(collection, relativePath, DEFAULT_BACKUP_FILENAME)
                val targetUri = existingUri ?: run {
                    val values = ContentValues().apply {
                        put(MediaStore.MediaColumns.DISPLAY_NAME, DEFAULT_BACKUP_FILENAME)
                        put(MediaStore.MediaColumns.MIME_TYPE, "text/csv")
                        put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                    }
                    context.contentResolver.insert(collection, values)
                }

                if (targetUri != null && writeToContentUri(targetUri, content)) {
                    return true
                }
            }

            // Fallback for Android 8-9 or if MediaStore insert was unavailable
            val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS) ?: context.filesDir
            val folder = File(dir, DOCUMENTS_SUBFOLDER).apply { mkdirs() }
            File(folder, DEFAULT_BACKUP_FILENAME).writeText(content, Charsets.UTF_8)
            true
        }.getOrDefault(false)
    }

    private fun findExistingMediaStoreFile(collection: Uri, relativePath: String, displayName: String): Uri? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val projection = arrayOf(MediaStore.MediaColumns._ID)
        val selection = "${MediaStore.MediaColumns.DISPLAY_NAME} = ? AND ${MediaStore.MediaColumns.RELATIVE_PATH} = ?"
        val args = arrayOf(displayName, relativePath)
        return context.contentResolver.query(collection, projection, selection, args, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val id = cursor.getLong(0)
                ContentUris.withAppendedId(collection, id)
            } else {
                null
            }
        }
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()
    }
}
