package com.shiftpay.timetracker.domain

import com.shiftpay.timetracker.model.AppStateData
import com.shiftpay.timetracker.model.RecurringShiftSettings
import com.shiftpay.timetracker.model.ReminderSettings
import com.shiftpay.timetracker.model.TimeEntry
import java.time.LocalDate
import java.util.Locale

data class ReminderNotificationCopy(
    val title: String,
    val body: String
)

data class QuickAddOvertimeResult(
    val updatedState: AppStateData,
    val updatedEntry: TimeEntry,
    val confirmationMessage: String
)

object ReminderLogic {

    fun shouldFireOnDate(
        date: LocalDate,
        reminder: ReminderSettings,
        recurring: RecurringShiftSettings
    ): Boolean {
        if (!reminder.enabled) return false
        if (reminder.onlyOnRecurringWorkdays && recurring.enabled && recurring.daysOfWeek.isNotEmpty()) {
            return date.dayOfWeek.value in recurring.daysOfWeek
        }
        return true
    }

    fun buildReminderCopy(
        entries: List<TimeEntry>,
        dateIso: String
    ): ReminderNotificationCopy {
        val todaysEntries = entries.filter { it.dateIso == dateIso }
        val straightTotal = todaysEntries.sumOf { it.straightHours.coerceAtLeast(0.0) }
        val otTotal = todaysEntries.sumOf { it.overtimeHours.coerceAtLeast(0.0) }

        return when {
            straightTotal > 0.0 && otTotal == 0.0 -> ReminderNotificationCopy(
                title = "Daily Shift Check-In",
                body = "I have successfully added ${formatHoursPhrase(straightTotal)} of straight time today. Do you need to add any overtime? Tap below to quick-add, or dismiss if you're done."
            )
            straightTotal > 0.0 && otTotal > 0.0 -> ReminderNotificationCopy(
                title = "Daily Shift Check-In",
                body = "You have ${formatHoursPhrase(straightTotal)} of straight time and ${formatHoursPhrase(otTotal)} of overtime logged today. Need to add more overtime?"
            )
            straightTotal == 0.0 && otTotal > 0.0 -> ReminderNotificationCopy(
                title = "Daily Shift Check-In",
                body = "You have ${formatHoursPhrase(otTotal)} of overtime logged today (0 hours straight time). Need to add more overtime?"
            )
            else -> ReminderNotificationCopy(
                title = "Daily Shift Check-In",
                body = "No straight time has been added for today yet. Tap to open ShiftPay, quick-add overtime below, or dismiss."
            )
        }
    }

    fun applyQuickAddOvertime(
        state: AppStateData,
        addedOvertimeHours: Double,
        dateIso: String
    ): QuickAddOvertimeResult {
        val addOt = addedOvertimeHours.coerceAtLeast(0.0)
        val existingIndex = state.entries.indexOfLast { it.dateIso == dateIso }

        val updatedEntry: TimeEntry
        val updatedEntries: List<TimeEntry>

        if (existingIndex >= 0) {
            val existing = state.entries[existingIndex]
            updatedEntry = existing.copy(
                overtimeHours = (existing.overtimeHours + addOt).coerceAtLeast(0.0)
            )
            updatedEntries = state.entries.toMutableList().apply {
                set(existingIndex, updatedEntry)
            }
        } else {
            val date = PayCalculator.parseDateOrNull(dateIso)
            val recurring = state.recurringShiftSettings
            val defaultStraight = if (
                recurring.enabled &&
                date != null &&
                date.dayOfWeek.value in recurring.daysOfWeek
            ) {
                recurring.straightHours.coerceAtLeast(0.0)
            } else {
                0.0
            }
            updatedEntry = TimeEntry(
                dateIso = dateIso,
                straightHours = defaultStraight,
                overtimeHours = addOt,
                location = if (recurring.enabled) recurring.defaultLocation else "",
                shiftStartTimeMinutes = if (recurring.enabled) recurring.defaultStartTimeMinutes else null,
                shiftEndTimeMinutes = if (recurring.enabled) recurring.defaultEndTimeMinutes else null
            )
            updatedEntries = state.entries + updatedEntry
        }

        val updatedRecurring = if (dateIso in state.recurringShiftSettings.suppressedDates) {
            state.recurringShiftSettings.copy(
                suppressedDates = state.recurringShiftSettings.suppressedDates - dateIso
            )
        } else {
            state.recurringShiftSettings
        }

        val updatedState = state.copy(
            entries = updatedEntries,
            recurringShiftSettings = updatedRecurring
        )

        val todayStraight = updatedEntries.filter { it.dateIso == dateIso }.sumOf { it.straightHours }
        val todayOt = updatedEntries.filter { it.dateIso == dateIso }.sumOf { it.overtimeHours }
        val confirmation = "Added +${formatShortHours(addOt)} OT for today " +
            "(Total: ${formatShortHours(todayStraight)} straight, ${formatShortHours(todayOt)} OT)"

        return QuickAddOvertimeResult(
            updatedState = updatedState,
            updatedEntry = updatedEntry,
            confirmationMessage = confirmation
        )
    }

    fun validQuickAddPresets(settings: ReminderSettings): List<Double> {
        return listOf(
            settings.quickAddOption1,
            settings.quickAddOption2,
            settings.quickAddOption3
        ).filter { it > 0.0 }
    }

    fun formatShortHours(value: Double): String {
        return if (value % 1.0 == 0.0) {
            "${value.toInt()}h"
        } else {
            "${"%.2f".format(Locale.US, value).trimEnd('0').trimEnd('.')}h"
        }
    }

    fun formatHoursPhrase(value: Double): String {
        val numberStr = if (value % 1.0 == 0.0) {
            value.toInt().toString()
        } else {
            "%.2f".format(Locale.US, value).trimEnd('0').trimEnd('.')
        }
        val unit = if (value == 1.0) "hour" else "hours"
        return "$numberStr $unit"
    }
}
