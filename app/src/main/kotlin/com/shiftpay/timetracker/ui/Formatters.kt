package com.shiftpay.timetracker.ui

import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

object Formatters {
    private val currencyFormat: NumberFormat
        get() = NumberFormat.getCurrencyInstance(Locale.US)

    private val wholeCurrencyFormat: NumberFormat
        get() = NumberFormat.getCurrencyInstance(Locale.US).apply {
            maximumFractionDigits = 0
            minimumFractionDigits = 0
        }

    private val displayDateFormatter = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.US)
    private val shortDateFormatter = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.US)
    private val timestampFormatter = DateTimeFormatter.ofPattern("MMM d, h:mm a", Locale.US)

    fun currency(amount: Double): String = currencyFormat.format(amount)

    fun wholeCurrency(amount: Double): String = wholeCurrencyFormat.format(amount)

    fun signedCurrency(amount: Double, whole: Boolean = false): String {
        val prefix = when {
            amount > 0.005 -> "+"
            amount < -0.005 -> "-"
            else -> ""
        }
        val formatted = if (whole) wholeCurrency(abs(amount)) else currency(abs(amount))
        return "$prefix$formatted"
    }

    fun compactCurrency(amount: Double): String {
        val absVal = abs(amount)
        val sign = if (amount < 0) "-" else ""
        return when {
            absVal >= 1_000_000.0 -> "${sign}$${"%.2f".format(absVal / 1_000_000.0)}M"
            absVal >= 1_000.0 -> "${sign}$${"%.0f".format(absVal / 1_000.0)}k"
            else -> "${sign}$${"%.0f".format(absVal)}"
        }
    }

    fun hours(value: Double): String {
        return if (value % 1.0 == 0.0) {
            "${value.toInt()}h"
        } else {
            "${"%.2f".format(value).trimEnd('0').trimEnd('.')}h"
        }
    }

    fun percent(value: Double): String {
        return "${"%.2f".format(value).trimEnd('0').trimEnd('.')}%"
    }

    fun decimalInput(value: Double): String {
        if (value == 0.0) return "0"
        return "%.2f".format(Locale.US, value).trimEnd('0').trimEnd('.')
    }

    fun formatDateDisplay(iso: String, short: Boolean = false): String {
        return runCatching {
            val date = LocalDate.parse(iso)
            date.format(if (short) shortDateFormatter else displayDateFormatter)
        }.getOrDefault(iso)
    }

    fun formatTimestamp(epochMs: Long): String {
        return runCatching {
            java.time.Instant.ofEpochMilli(epochMs)
                .atZone(java.time.ZoneId.systemDefault())
                .format(timestampFormatter)
        }.getOrDefault("")
    }
}
