package com.shiftpay.timetracker.notifications

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.shiftpay.timetracker.MainActivity
import com.shiftpay.timetracker.R
import com.shiftpay.timetracker.domain.ReminderLogic
import com.shiftpay.timetracker.model.AppStateData
import com.shiftpay.timetracker.model.ReminderSettings
import java.time.LocalDate
import java.time.ZonedDateTime

interface ReminderScheduler {
    fun syncSchedule(settings: ReminderSettings)
    fun sendTestNotification(state: AppStateData): Boolean
}

class AndroidReminderScheduler(private val context: Context) : ReminderScheduler {
    override fun syncSchedule(settings: ReminderSettings) {
        ShiftReminderManager.scheduleNextReminder(context, settings)
    }

    override fun sendTestNotification(state: AppStateData): Boolean {
        return ShiftReminderManager.showCheckInNotification(context, state, LocalDate.now())
    }
}

object ShiftReminderManager {

    const val CHANNEL_REMINDER_ID = "shiftpay_daily_checkin"
    const val CHANNEL_CONFIRM_ID = "shiftpay_quick_confirm"
    const val NOTIFICATION_REMINDER_ID = 4101
    const val NOTIFICATION_CONFIRM_ID = 4102

    const val ACTION_QUICK_ADD_OT = "com.shiftpay.timetracker.ACTION_QUICK_ADD_OT"
    const val EXTRA_OT_HOURS = "extra_ot_hours"
    const val EXTRA_DATE_ISO = "extra_date_iso"

    private const val ALARM_REQUEST_CODE = 4200
    private const val ACTION_REQUEST_CODE_BASE = 4300

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val reminderChannel = NotificationChannel(
            CHANNEL_REMINDER_ID,
            "Daily Shift & Overtime Reminder",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Daily check-in showing logged straight time with quick-add overtime buttons"
        }

        val confirmChannel = NotificationChannel(
            CHANNEL_CONFIRM_ID,
            "Quick-Add Confirmations",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Brief confirmation after quick-adding overtime from a notification"
        }

        manager.createNotificationChannel(reminderChannel)
        manager.createNotificationChannel(confirmChannel)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun scheduleNextReminder(context: Context, settings: ReminderSettings) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ShiftReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        if (!settings.enabled) {
            alarmManager.cancel(pendingIntent)
            return
        }

        val now = ZonedDateTime.now()
        var target = now
            .withHour(settings.hour.coerceIn(0, 23))
            .withMinute(settings.minute.coerceIn(0, 59))
            .withSecond(0)
            .withNano(0)

        if (!target.isAfter(now.plusSeconds(15))) {
            target = target.plusDays(1)
        }

        val triggerAtMillis = target.toInstant().toEpochMilli()

        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (alarmManager.canScheduleExactAlarms()) {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
                } else {
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
                }
            } else {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            }
        }.onFailure {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        }
    }

    fun showCheckInNotification(
        context: Context,
        state: AppStateData,
        date: LocalDate = LocalDate.now()
    ): Boolean {
        if (!hasNotificationPermission(context)) return false
        ensureChannels(context)

        val dateIso = date.toString()
        val copy = ReminderLogic.buildReminderCopy(state.entries, dateIso)

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            4199,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, CHANNEL_REMINDER_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(copy.title)
            .setContentText(copy.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(copy.body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(contentPendingIntent)
            .setAutoCancel(true)

        // Attach up to 3 customizable quick-add overtime buttons (+1h OT, +2h OT, +4h OT by default)
        val presets = ReminderLogic.validQuickAddPresets(state.reminderSettings).take(3)
        presets.forEachIndexed { index, hours ->
            val actionIntent = Intent(context, ReminderActionReceiver::class.java).apply {
                action = ACTION_QUICK_ADD_OT
                putExtra(EXTRA_OT_HOURS, hours)
                putExtra(EXTRA_DATE_ISO, dateIso)
            }
            val actionPendingIntent = PendingIntent.getBroadcast(
                context,
                ACTION_REQUEST_CODE_BASE + index,
                actionIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(
                0,
                "+${ReminderLogic.formatShortHours(hours)} OT",
                actionPendingIntent
            )
        }

        return runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_REMINDER_ID, builder.build())
            true
        }.getOrDefault(false)
    }

    fun showConfirmationNotification(context: Context, confirmationText: String) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)

        val manager = NotificationManagerCompat.from(context)
        manager.cancel(NOTIFICATION_REMINDER_ID)

        val notification = NotificationCompat.Builder(context, CHANNEL_CONFIRM_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Overtime Logged")
            .setContentText(confirmationText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(confirmationText))
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setAutoCancel(true)
            .setTimeoutAfter(8000L)
            .build()

        runCatching {
            manager.notify(NOTIFICATION_CONFIRM_ID, notification)
        }
    }
}
