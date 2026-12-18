package com.shiftpay.timetracker.domain

import com.shiftpay.timetracker.model.PayrollCycleType
import com.shiftpay.timetracker.model.PayrollPeriodSettings
import com.shiftpay.timetracker.model.TimeEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class PayrollPeriodCalculatorTest {

    @Test
    fun weeklyWednesday2pmCutoffRoutesShiftsAccuratelyWithoutOverlap() {
        val settings = PayrollPeriodSettings(
            cycleType = PayrollCycleType.WEEKLY,
            endDayOfWeek = 3, // Wednesday
            cutoffHour = 14,  // 2:00 PM
            cutoffMinute = 0
        )

        // Friday Dec 18, 2026 -> Current payroll is Wed Dec 16 14:00 .. Wed Dec 23 14:00
        val friNow = LocalDateTime.of(2026, 12, 18, 10, 0)
        val current = PayrollPeriodCalculator.resolveWindow(settings, periodOffset = 0, now = friNow)
        val next = PayrollPeriodCalculator.resolveWindow(settings, periodOffset = 1, now = friNow)
        val prev = PayrollPeriodCalculator.resolveWindow(settings, periodOffset = -1, now = friNow)

        assertEquals(LocalDateTime.of(2026, 12, 16, 14, 0), current.startDateTime)
        assertEquals(LocalDateTime.of(2026, 12, 23, 14, 0), current.endDateTime)

        // Regular shift ending at 2:00 PM on Dec 16 belongs to PREVIOUS payroll, not current
        val prevWedShift = TimeEntry(dateIso = "2026-12-16", straightHours = 7.0, overtimeHours = 0.0, shiftEndTimeMinutes = 14 * 60)
        assertTrue(PayrollPeriodCalculator.isEntryInWindow(prevWedShift, prev, settings))
        assertFalse(PayrollPeriodCalculator.isEntryInWindow(prevWedShift, current, settings))

        // Post-2pm shift on Dec 16 (ended at 4:00 PM) belongs to CURRENT payroll
        val dec16AfterCutoff = TimeEntry(dateIso = "2026-12-16", straightHours = 0.0, overtimeHours = 2.0, shiftEndTimeMinutes = 16 * 60)
        assertFalse(PayrollPeriodCalculator.isEntryInWindow(dec16AfterCutoff, prev, settings))
        assertTrue(PayrollPeriodCalculator.isEntryInWindow(dec16AfterCutoff, current, settings))

        // Regular shift ending at 2:00 PM on Dec 23 belongs to CURRENT payroll
        val dec23BeforeCutoff = TimeEntry(dateIso = "2026-12-23", straightHours = 7.0, overtimeHours = 0.0, shiftEndTimeMinutes = 14 * 60)
        assertTrue(PayrollPeriodCalculator.isEntryInWindow(dec23BeforeCutoff, current, settings))
        assertFalse(PayrollPeriodCalculator.isEntryInWindow(dec23BeforeCutoff, next, settings))

        // Shift on Dec 23 ending at 3:30 PM (after 2:00 PM cutoff) rolls into NEXT payroll
        val dec23AfterCutoff = TimeEntry(dateIso = "2026-12-23", straightHours = 0.0, overtimeHours = 1.5, shiftEndTimeMinutes = 15 * 60 + 30)
        assertFalse(PayrollPeriodCalculator.isEntryInWindow(dec23AfterCutoff, current, settings))
        assertTrue(PayrollPeriodCalculator.isEntryInWindow(dec23AfterCutoff, next, settings))

        // Once clock passes Wed Dec 23 2:00 PM, active payroll advances automatically
        val wedAfterCutoffNow = LocalDateTime.of(2026, 12, 23, 14, 5)
        val rolledWindow = PayrollPeriodCalculator.resolveWindow(settings, periodOffset = 0, now = wedAfterCutoffNow)
        assertEquals(LocalDateTime.of(2026, 12, 23, 14, 0), rolledWindow.startDateTime)
        assertEquals(LocalDateTime.of(2026, 12, 30, 14, 0), rolledWindow.endDateTime)
    }

    @Test
    fun customDateRangeIncludesStartAndEndDays() {
        val settings = PayrollPeriodSettings(
            cycleType = PayrollCycleType.CUSTOM_RANGE,
            customStartDateIso = "2026-12-10",
            customEndDateIso = "2026-12-20",
            cutoffHour = 14,
            cutoffMinute = 0
        )
        val window = PayrollPeriodCalculator.resolveWindow(settings, now = LocalDateTime.of(2026, 12, 15, 9, 0))
        assertEquals(LocalDate.of(2026, 12, 10), window.startDateTime.toLocalDate())
        assertEquals(LocalDate.of(2026, 12, 20), window.endDateTime.toLocalDate())

        val onStart = TimeEntry(dateIso = "2026-12-10", straightHours = 7.0, overtimeHours = 0.0)
        val onEndBeforeCutoff = TimeEntry(dateIso = "2026-12-20", straightHours = 7.0, overtimeHours = 0.0, shiftEndTimeMinutes = 14 * 60)
        val onEndAfterCutoff = TimeEntry(dateIso = "2026-12-20", straightHours = 2.0, overtimeHours = 0.0, assignToNextPayroll = true)

        assertTrue(PayrollPeriodCalculator.isEntryInWindow(onStart, window, settings))
        assertTrue(PayrollPeriodCalculator.isEntryInWindow(onEndBeforeCutoff, window, settings))
        assertFalse(PayrollPeriodCalculator.isEntryInWindow(onEndAfterCutoff, window, settings))
    }

    @Test
    fun overnightSecondShiftCalculatesDurationAndRoutesPastCutoff() {
        val settings = PayrollPeriodSettings(
            cycleType = PayrollCycleType.WEEKLY,
            endDayOfWeek = 3, // Wednesday
            cutoffHour = 14,  // 2:00 PM
            cutoffMinute = 0
        )

        // Duration checks: 7:00 AM – 2:00 PM = 7h; 5:00 PM – 1:00 AM overnight = 8h
        assertEquals(7.0, PayrollPeriodCalculator.shiftDurationHours(7 * 60, 14 * 60), 0.001)
        assertEquals(8.0, PayrollPeriodCalculator.shiftDurationHours(17 * 60, 1 * 60), 0.001)
        assertTrue(PayrollPeriodCalculator.crossesMidnight(17 * 60, 1 * 60))
        assertFalse(PayrollPeriodCalculator.crossesMidnight(7 * 60, 14 * 60))

        // Fri Dec 18 -> Current payroll is Wed Dec 16 14:00 .. Wed Dec 23 14:00
        val friNow = LocalDateTime.of(2026, 12, 18, 10, 0)
        val current = PayrollPeriodCalculator.resolveWindow(settings, periodOffset = 0, now = friNow)
        val next = PayrollPeriodCalculator.resolveWindow(settings, periodOffset = 1, now = friNow)

        // Two shifts on Wed Dec 23:
        // Shift 1: 7:00 AM – 2:00 PM -> stays in current payroll
        val morningShift = TimeEntry(
            dateIso = "2026-12-23",
            straightHours = 7.0,
            overtimeHours = 0.0,
            location = "Tower A",
            shiftStartTimeMinutes = 7 * 60,
            shiftEndTimeMinutes = 14 * 60
        )
        // Shift 2: 5:00 PM – 1:00 AM (next morning) -> rolls into NEXT payroll!
        val overnightSecondShift = TimeEntry(
            dateIso = "2026-12-23",
            straightHours = 0.0,
            overtimeHours = 8.0,
            location = "Tower B",
            shiftStartTimeMinutes = 17 * 60,
            shiftEndTimeMinutes = 1 * 60
        )

        assertFalse(PayrollPeriodCalculator.isEntryPastCutoff(morningShift, settings))
        assertTrue(PayrollPeriodCalculator.isEntryInWindow(morningShift, current, settings))
        assertFalse(PayrollPeriodCalculator.isEntryInWindow(morningShift, next, settings))

        assertTrue(PayrollPeriodCalculator.isEntryPastCutoff(overnightSecondShift, settings))
        assertFalse(PayrollPeriodCalculator.isEntryInWindow(overnightSecondShift, current, settings))
        assertTrue(PayrollPeriodCalculator.isEntryInWindow(overnightSecondShift, next, settings))
    }
}
