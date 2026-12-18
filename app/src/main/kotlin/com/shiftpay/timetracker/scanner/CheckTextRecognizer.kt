package com.shiftpay.timetracker.scanner

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

object CheckTextRecognizer {

    suspend fun recognizeTextFromUri(context: Context, imageUri: Uri): String {
        val image = InputImage.fromFilePath(context, imageUri)
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val visionText = suspendCancellableCoroutine<Text> { continuation ->
            recognizer.process(image)
                .addOnSuccessListener { result ->
                    if (continuation.isActive) {
                        continuation.resume(result)
                    }
                }
                .addOnFailureListener { error ->
                    if (continuation.isActive) {
                        continuation.resumeWithException(error)
                    }
                }
        }
        return reconstructTabularLines(visionText)
    }

    /**
     * Paystubs are tabular (labels on the left, dollar columns on the right).
     * ML Kit often groups columns into separate text blocks. Grouping OCR lines by
     * vertical Y-band and sorting left-to-right reconstructs each row accurately.
     */
    private fun reconstructTabularLines(visionText: Text): String {
        val allLines = visionText.textBlocks.flatMap { it.lines }
        if (allLines.isEmpty()) return visionText.text

        data class PositionedLine(
            val text: String,
            val centerY: Int,
            val left: Int,
            val height: Int
        )

        val positioned = allLines.mapNotNull { line ->
            val box = line.boundingBox ?: return@mapNotNull null
            PositionedLine(
                text = line.text.trim(),
                centerY = (box.top + box.bottom) / 2,
                left = box.left,
                height = (box.bottom - box.top).coerceAtLeast(10)
            )
        }.sortedBy { it.centerY }

        if (positioned.isEmpty()) return visionText.text

        val rows = mutableListOf<MutableList<PositionedLine>>()
        for (item in positioned) {
            val matchingRow = rows.lastOrNull { row ->
                val rowAvgY = row.map { it.centerY }.average()
                val tolerance = (row.map { it.height }.average() * 0.65).coerceAtLeast(12.0)
                kotlin.math.abs(item.centerY - rowAvgY) <= tolerance
            }
            if (matchingRow != null) {
                matchingRow.add(item)
            } else {
                rows.add(mutableListOf(item))
            }
        }

        return rows.joinToString("\n") { row ->
            row.sortedBy { it.left }.joinToString("   ") { it.text }
        }
    }
}
