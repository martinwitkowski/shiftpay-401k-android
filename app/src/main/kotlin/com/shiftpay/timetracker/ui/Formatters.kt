package com.shiftpay.timetracker.ui

import com.shiftpay.timetracker.domain.PayrollWindow
import java.text.NumberFormat
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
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
    private val compactMonthDayFormatter = DateTimeFormatter.ofPattern("MMM d", Locale.US)
    private val timestampFormatter = DateTimeFormatter.ofPattern("MMM d, h:mm a", Locale.US)
    private val timeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.US)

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

    fun signedHours(value: Double): String {
        val prefix = when {
            value > 0.005 -> "+"
            value < -0.005 -> "-"
            else -> ""
        }
        return "$prefix${hours(abs(value))}"
    }

    fun percent(value: Double): String {
        return "${"%.2f".format(value).trimEnd('0').trimEnd('.')}%"
    }

    fun percentPrecise(value: Double): String {
        return "${"%.3f".format(Locale.US, value).trimEnd('0').trimEnd('.')}%"
    }

    fun decimalInput(value: Double): String {
        if (value == 0.0) return "0"
        return "%.2f".format(Locale.US, value).trimEnd('0').trimEnd('.')
    }

    fun decimalInputPrecise(value: Double): String {
        if (value == 0.0) return "0"
        return "%.3f".format(Locale.US, value).trimEnd('0').trimEnd('.')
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

    fun formatTimeOfDay(hour: Int, minute: Int): String {
        val time = LocalTime.of(hour.coerceIn(0, 23), minute.coerceIn(0, 59))
        return time.format(timeFormatter)
    }

    fun formatMinutesOfDay(minutes: Int): String {
        val clamped = minutes.coerceIn(0, 23 * 60 + 59)
        return formatTimeOfDay(clamped / 60, clamped % 60)
    }

    fun formatShiftTimeRange(startMinutes: Int?, endMinutes: Int?): String? {
        return when {
            startMinutes != null && endMinutes != null -> {
                val suffix = if (endMinutes < startMinutes) " (+1d)" else ""
                "${formatMinutesOfDay(startMinutes)} – ${formatMinutesOfDay(endMinutes)}$suffix"
            }
            startMinutes != null -> "Started ${formatMinutesOfDay(startMinutes)}"
            endMinutes != null -> "Ended ${formatMinutesOfDay(endMinutes)}"
            else -> null
        }
    }

    fun formatPayrollRange(window: PayrollWindow): String {
        val startDate = window.startDateTime.toLocalDate().format(compactMonthDayFormatter)
        val endDate = window.endDateTime.toLocalDate().format(compactMonthDayFormatter)
        val endTime = window.endDateTime.toLocalTime().format(timeFormatter)
        return if (window.isCustomRange) {
            "$startDate – $endDate ($endTime)"
        } else {
            "$startDate – $endDate ($endTime cutoff)"
        }
    }

    fun dayOfWeekShort(isoDay: Int): String {
        return DayOfWeek.of(isoDay.coerceIn(1, 7)).getDisplayName(TextStyle.SHORT, Locale.US)
    }

    fun dayOfWeekFull(isoDay: Int): String {
        return DayOfWeek.of(isoDay.coerceIn(1, 7)).getDisplayName(TextStyle.FULL, Locale.US)
    }
}
