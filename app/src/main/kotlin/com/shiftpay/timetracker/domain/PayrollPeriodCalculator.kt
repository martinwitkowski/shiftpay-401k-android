package com.shiftpay.timetracker.domain

import com.shiftpay.timetracker.model.PayrollCycleType
import com.shiftpay.timetracker.model.PayrollPeriodSettings
import com.shiftpay.timetracker.model.TimeEntry
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

data class PayrollWindow(
    val startDateTime: LocalDateTime,
    val endDateTime: LocalDateTime,
    val offsetFromCurrent: Int,
    val isCustomRange: Boolean
)

object PayrollPeriodCalculator {

    fun cutoffTime(settings: PayrollPeriodSettings): LocalTime =
        LocalTime.of(settings.cutoffHour.coerceIn(0, 23), settings.cutoffMinute.coerceIn(0, 59))

    fun endDayOfWeek(settings: PayrollPeriodSettings): DayOfWeek =
        DayOfWeek.of(settings.endDayOfWeek.coerceIn(1, 7))

    fun resolveWindow(
        settings: PayrollPeriodSettings,
        periodOffset: Int = 0,
        now: LocalDateTime = LocalDateTime.now()
    ): PayrollWindow {
        val cutTime = cutoffTime(settings)

        return when (settings.cycleType) {
            PayrollCycleType.WEEKLY -> {
                val endDow = endDayOfWeek(settings)
                val nextOrSameEndDate = now.toLocalDate().with(TemporalAdjusters.nextOrSame(endDow))
                var currentEnd = nextOrSameEndDate.atTime(cutTime)
                if (now.isAfter(currentEnd)) {
                    currentEnd = currentEnd.plusWeeks(1)
                }
                val targetEnd = currentEnd.plusWeeks(periodOffset.toLong())
                val targetStart = targetEnd.minusWeeks(1)
                PayrollWindow(
                    startDateTime = targetStart,
                    endDateTime = targetEnd,
                    offsetFromCurrent = periodOffset,
                    isCustomRange = false
                )
            }

            PayrollCycleType.BI_WEEKLY -> {
                val endDow = endDayOfWeek(settings)
                val anchorDate = settings.biWeeklyAnchorEndDateIso
                    ?.let { PayCalculator.parseDateOrNull(it) }
                    ?: now.toLocalDate().with(TemporalAdjusters.nextOrSame(endDow))
                var currentEnd = anchorDate.atTime(cutTime)
                // Advance or rewind in 14-day steps until `now` lies in (currentEnd - 14d, currentEnd]
                while (now.isAfter(currentEnd)) {
                    currentEnd = currentEnd.plusWeeks(2)
                }
                while (!now.isAfter(currentEnd.minusWeeks(2))) {
                    currentEnd = currentEnd.minusWeeks(2)
                }
                val targetEnd = currentEnd.plusWeeks(periodOffset.toLong() * 2L)
                val targetStart = targetEnd.minusWeeks(2)
                PayrollWindow(
                    startDateTime = targetStart,
                    endDateTime = targetEnd,
                    offsetFromCurrent = periodOffset,
                    isCustomRange = false
                )
            }

            PayrollCycleType.CUSTOM_RANGE -> {
                val rawStart = settings.customStartDateIso?.let { PayCalculator.parseDateOrNull(it) }
                    ?: now.toLocalDate().minusDays(6)
                val rawEnd = settings.customEndDateIso?.let { PayCalculator.parseDateOrNull(it) }
                    ?: now.toLocalDate()
                val startDate = if (rawStart.isAfter(rawEnd)) rawEnd else rawStart
                val endDate = if (rawEnd.isBefore(rawStart)) rawStart else rawEnd
                val spanDays = (ChronoUnit.DAYS.between(startDate, endDate) + 1L).coerceAtLeast(1L)
                val shiftedStart = startDate.plusDays(spanDays * periodOffset.toLong())
                val shiftedEnd = endDate.plusDays(spanDays * periodOffset.toLong())
                PayrollWindow(
                    startDateTime = shiftedStart.atStartOfDay(),
                    endDateTime = shiftedEnd.atTime(cutTime),
                    offsetFromCurrent = periodOffset,
                    isCustomRange = true
                )
            }
        }
    }

    fun crossesMidnight(startMinutes: Int?, endMinutes: Int?): Boolean =
        startMinutes != null && endMinutes != null && endMinutes < startMinutes

    /**
     * Computes shift duration in hours between [startMinutes] and [endMinutes].
     * If [endMinutes] is earlier than [startMinutes], treats the shift as overnight crossing midnight.
     */
    fun shiftDurationHours(startMinutes: Int, endMinutes: Int): Double {
        val start = startMinutes.coerceIn(0, 23 * 60 + 59)
        val end = endMinutes.coerceIn(0, 23 * 60 + 59)
        val diffMinutes = when {
            end > start -> end - start
            end < start -> (24 * 60 - start) + end
            else -> 0
        }
        return kotlin.math.round((diffMinutes / 60.0) * 100.0) / 100.0
    }

    /**
     * Determines the effective timestamp for a shift when assigning it to a payroll window.
     * - If the shift crosses midnight (e.g. 5:00 PM – 1:00 AM), uses the actual next-morning end timestamp.
     * - Else if [TimeEntry.assignToNextPayroll] is true, it is treated as occurring after cutoff time.
     * - Else if [TimeEntry.shiftEndTimeMinutes] is provided, that exact end time is used.
     * - Otherwise (legacy entries without a time), it uses the cutoff time so it stays in the
     *   period ending on that date rather than jumping forward.
     */
    fun effectiveEntryDateTime(entry: TimeEntry, settings: PayrollPeriodSettings): LocalDateTime? {
        val date = PayCalculator.parseDateOrNull(entry.dateIso) ?: return null
        val cutMins = settings.cutoffMinutesOfDay
        if (entry.shiftEndTimeMinutes != null && crossesMidnight(entry.shiftStartTimeMinutes, entry.shiftEndTimeMinutes)) {
            val endMins = entry.shiftEndTimeMinutes.coerceIn(0, 23 * 60 + 59)
            return date.plusDays(1).atTime(LocalTime.of(endMins / 60, endMins % 60))
        }
        val effectiveMinutes = when {
            entry.assignToNextPayroll -> (cutMins + 1).coerceAtMost(23 * 60 + 59)
            entry.shiftEndTimeMinutes != null -> entry.shiftEndTimeMinutes.coerceIn(0, 23 * 60 + 59)
            else -> cutMins
        }
        return date.atTime(LocalTime.of(effectiveMinutes / 60, effectiveMinutes % 60))
    }

    fun isEntryInWindow(
        entry: TimeEntry,
        window: PayrollWindow,
        settings: PayrollPeriodSettings
    ): Boolean {
        val dt = effectiveEntryDateTime(entry, settings) ?: return false
        return if (window.isCustomRange) {
            !dt.isBefore(window.startDateTime) && !dt.isAfter(window.endDateTime)
        } else {
            // Half-open interval (startDateTime, endDateTime] guarantees zero gaps & zero overlaps:
            // e.g. Wed 2:00 PM belongs to the ending period; Wed 2:01 PM belongs to the next period.
            dt.isAfter(window.startDateTime) && !dt.isAfter(window.endDateTime)
        }
    }

    fun isCutoffDay(dateIso: String, settings: PayrollPeriodSettings): Boolean {
        val date = PayCalculator.parseDateOrNull(dateIso) ?: return false
        return when (settings.cycleType) {
            PayrollCycleType.WEEKLY, PayrollCycleType.BI_WEEKLY ->
                date.dayOfWeek == endDayOfWeek(settings)
            PayrollCycleType.CUSTOM_RANGE ->
                settings.customEndDateIso == dateIso
        }
    }

    fun isEntryPastCutoff(entry: TimeEntry, settings: PayrollPeriodSettings): Boolean {
        if (!isCutoffDay(entry.dateIso, settings)) return false
        if (entry.assignToNextPayroll) return true
        val endMins = entry.shiftEndTimeMinutes ?: return false
        if (crossesMidnight(entry.shiftStartTimeMinutes, endMins)) return true
        return endMins > settings.cutoffMinutesOfDay
    }
}
