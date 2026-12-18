package com.shiftpay.timetracker.domain

import com.shiftpay.timetracker.model.AppStateData
import com.shiftpay.timetracker.model.RecurringShiftSettings
import com.shiftpay.timetracker.model.ReminderSettings
import com.shiftpay.timetracker.model.TimeEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ReminderLogicTest {

    @Test
    fun buildsStraightTimeCheckInCopyAccurately() {
        val entries = listOf(
            TimeEntry(dateIso = "2026-12-18", straightHours = 7.0, overtimeHours = 0.0)
        )
        val copy = ReminderLogic.buildReminderCopy(entries, "2026-12-18")
        assertTrue(copy.body.contains("7 hours of straight time"))
        assertTrue(copy.body.contains("overtime"))
    }

    @Test
    fun quickAddOvertimeAppendsToTodaysExistingEntry() {
        val state = AppStateData(
            entries = listOf(
                TimeEntry(dateIso = "2026-12-18", straightHours = 7.0, overtimeHours = 0.0, notes = "Morning work")
            )
        )

        val result = ReminderLogic.applyQuickAddOvertime(state, addedOvertimeHours = 2.0, dateIso = "2026-12-18")

        assertEquals(1, result.updatedState.entries.size)
        assertEquals(7.0, result.updatedEntry.straightHours, 0.01)
        assertEquals(2.0, result.updatedEntry.overtimeHours, 0.01)
        assertEquals("Morning work", result.updatedEntry.notes)
        assertTrue(result.confirmationMessage.contains("+2h OT"))
        assertTrue(result.confirmationMessage.contains("7h straight"))
    }

    @Test
    fun quickAddOvertimeCreatesEntryWithRecurringStraightHoursIfMissing() {
        // Friday Dec 18, 2026 is a recurring Mon-Fri workday
        val state = AppStateData(
            entries = emptyList(),
            recurringShiftSettings = RecurringShiftSettings(
                enabled = true,
                daysOfWeek = setOf(1, 2, 3, 4, 5),
                straightHours = 7.0
            )
        )

        val result = ReminderLogic.applyQuickAddOvertime(state, addedOvertimeHours = 4.0, dateIso = "2026-12-18")

        assertEquals(1, result.updatedState.entries.size)
        assertEquals(7.0, result.updatedEntry.straightHours, 0.01)
        assertEquals(4.0, result.updatedEntry.overtimeHours, 0.01)
    }

    @Test
    fun respectsWorkdayFilterWhenOnlyOnRecurringWorkdaysEnabled() {
        val reminder = ReminderSettings(enabled = true, onlyOnRecurringWorkdays = true)
        val recurring = RecurringShiftSettings(enabled = true, daysOfWeek = setOf(1, 2, 3, 4, 5))

        // Friday Dec 18 -> fire; Saturday Dec 19 -> skip
        assertTrue(ReminderLogic.shouldFireOnDate(LocalDate.of(2026, 12, 18), reminder, recurring))
        assertFalse(ReminderLogic.shouldFireOnDate(LocalDate.of(2026, 12, 19), reminder, recurring))
    }
}
