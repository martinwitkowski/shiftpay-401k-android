package com.shiftpay.timetracker.data

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.shiftpay.timetracker.domain.RecurringShiftGenerator
import java.util.concurrent.TimeUnit

class DailyBackupWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val storage = FileShiftPayStorage(applicationContext)
        var state = storage.load()

        // Generate any due recurring shifts automatically even if the user hasn't opened the app today
        val generated = RecurringShiftGenerator.generateMissingEntries(
            existingEntries = state.entries,
            settings = state.recurringShiftSettings
        )
        if (generated.isNotEmpty()) {
            state = state.copy(entries = state.entries + generated)
            storage.save(state)
        }

        if (!state.backupSettings.dailyBackupEnabled) {
            return Result.success()
        }

        val backupManager = AndroidBackupManager(applicationContext)
        val result = backupManager.performBackup(state)
        if (result.success) {
            storage.save(state.copy(backupSettings = result.updatedSettings))
        }
        return Result.success()
    }

    companion object {
        private const val UNIQUE_WORK_NAME = "shiftpay_daily_csv_backup"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<DailyBackupWorker>(24, TimeUnit.HOURS).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_WORK_NAME)
        }
    }
}
