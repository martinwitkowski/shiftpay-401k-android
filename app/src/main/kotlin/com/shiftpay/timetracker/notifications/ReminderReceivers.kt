package com.shiftpay.timetracker.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.shiftpay.timetracker.data.AndroidBackupManager
import com.shiftpay.timetracker.data.FileShiftPayStorage
import com.shiftpay.timetracker.domain.RecurringShiftGenerator
import com.shiftpay.timetracker.domain.ReminderLogic
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * Fires at the user's chosen reminder time (default 7:00 PM), ensures today's recurring
 * straight time is logged first, displays the check-in notification with quick-add OT actions,
 * and schedules tomorrow's alarm.
 */
class ShiftReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val appContext = context.applicationContext
                val storage = FileShiftPayStorage(appContext)
                var state = storage.load()

                // Always re-schedule the next day's reminder
                ShiftReminderManager.scheduleNextReminder(appContext, state.reminderSettings)

                val today = LocalDate.now()
                if (!ReminderLogic.shouldFireOnDate(today, state.reminderSettings, state.recurringShiftSettings)) {
                    return@launch
                }

                // Auto-log today's recurring straight time first so the notification accurately reports it
                val generated = RecurringShiftGenerator.generateMissingEntries(
                    existingEntries = state.entries,
                    settings = state.recurringShiftSettings,
                    throughDate = today
                )
                if (generated.isNotEmpty()) {
                    state = state.copy(entries = state.entries + generated)
                    storage.save(state)
                    if (state.backupSettings.autoBackupOnChange) {
                        val backup = AndroidBackupManager(appContext).performBackup(state)
                        if (backup.updatedSettings != state.backupSettings) {
                            state = state.copy(backupSettings = backup.updatedSettings)
                            storage.save(state)
                        }
                    }
                }

                ShiftReminderManager.showCheckInNotification(appContext, state, today)
            } finally {
                pendingResult.finish()
            }
        }
    }
}

/**
 * Handles tapping a quick-add overtime action button (+1h OT, +2h OT, +4h OT)
 * directly from the notification shade without needing to open the app.
 */
class ReminderActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ShiftReminderManager.ACTION_QUICK_ADD_OT) return
        val otHours = intent.getDoubleExtra(ShiftReminderManager.EXTRA_OT_HOURS, 0.0)
        if (otHours <= 0.0) return
        val dateIso = intent.getStringExtra(ShiftReminderManager.EXTRA_DATE_ISO)
            ?: LocalDate.now().toString()

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val appContext = context.applicationContext
                val storage = FileShiftPayStorage(appContext)
                val loaded = storage.load()

                val applied = ReminderLogic.applyQuickAddOvertime(
                    state = loaded,
                    addedOvertimeHours = otHours,
                    dateIso = dateIso
                )
                var updatedState = applied.updatedState
                storage.save(updatedState)

                if (updatedState.backupSettings.autoBackupOnChange) {
                    val backup = AndroidBackupManager(appContext).performBackup(updatedState)
                    if (backup.updatedSettings != updatedState.backupSettings) {
                        updatedState = updatedState.copy(backupSettings = backup.updatedSettings)
                        storage.save(updatedState)
                    }
                }

                ShiftReminderManager.showConfirmationNotification(
                    context = appContext,
                    confirmationText = applied.confirmationMessage
                )
            } finally {
                pendingResult.finish()
            }
        }
    }
}

/**
 * Re-schedules the daily reminder alarm after phone restart or app update.
 */
class ReminderBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val appContext = context.applicationContext
                val state = FileShiftPayStorage(appContext).load()
                if (state.reminderSettings.enabled) {
                    ShiftReminderManager.scheduleNextReminder(appContext, state.reminderSettings)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
