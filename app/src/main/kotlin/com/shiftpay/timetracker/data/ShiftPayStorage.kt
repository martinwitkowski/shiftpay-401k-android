package com.shiftpay.timetracker.data

import android.content.Context
import com.shiftpay.timetracker.model.AppStateData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

interface ShiftPayStorage {
    suspend fun load(): AppStateData
    suspend fun save(state: AppStateData)
}

class FileShiftPayStorage(private val context: Context) : ShiftPayStorage {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val dataFile: File
        get() = File(context.filesDir, "shiftpay_data.json")

    override suspend fun load(): AppStateData = withContext(Dispatchers.IO) {
        val file = dataFile
        if (!file.exists()) {
            return@withContext AppStateData()
        }
        runCatching {
            val raw = file.readText()
            json.decodeFromString<AppStateData>(raw)
        }.getOrDefault(AppStateData())
    }

    override suspend fun save(state: AppStateData): Unit = withContext(Dispatchers.IO) {
        runCatching {
            val encoded = json.encodeToString(state)
            val tmpFile = File(context.filesDir, "shiftpay_data.tmp")
            tmpFile.writeText(encoded)
            if (!tmpFile.renameTo(dataFile)) {
                dataFile.writeText(encoded)
                tmpFile.delete()
            }
        }
        Unit
    }
}
