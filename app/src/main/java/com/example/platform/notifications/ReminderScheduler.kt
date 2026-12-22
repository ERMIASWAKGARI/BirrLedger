package com.example.platform.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.example.data.local.prefs.AppSettings
import java.util.Calendar

/**
 * Schedules battery-friendly daily alarms via AlarmManager without requiring exact-alarm permissions.
 * Alarms are self-rescheduled on trigger and restored by [BootRescheduleReceiver] on reboot/clock changes.
 */
object ReminderScheduler {
  const val ACTION_DAILY_CASH_REMINDER = "com.example.action.DAILY_CASH_REMINDER"
  const val ACTION_DUE_DATES_CHECK = "com.example.action.DUE_DATES_CHECK"

  private const val REQUEST_DAILY_CASH = 3101
  private const val REQUEST_DUE_DATES = 3102

  const val DUE_CHECK_HOUR = 9
  const val DUE_CHECK_MINUTE = 0

  fun syncAll(context: Context, settings: AppSettings) {
    if (settings.dailyCashReminderEnabled) {
      scheduleDaily(
        context = context,
        action = ACTION_DAILY_CASH_REMINDER,
        requestCode = REQUEST_DAILY_CASH,
        hour = settings.dailyReminderHour,
        minute = settings.dailyReminderMinute,
      )
    } else {
      cancel(context, ACTION_DAILY_CASH_REMINDER, REQUEST_DAILY_CASH)
    }

    val needsMorningCheck =
      settings.billsEqubRemindersEnabled || settings.debtRemindersEnabled || settings.budgetAlertsEnabled
    if (needsMorningCheck) {
      scheduleDaily(
        context = context,
        action = ACTION_DUE_DATES_CHECK,
        requestCode = REQUEST_DUE_DATES,
        hour = DUE_CHECK_HOUR,
        minute = DUE_CHECK_MINUTE,
      )
    } else {
      cancel(context, ACTION_DUE_DATES_CHECK, REQUEST_DUE_DATES)
    }
  }

  fun scheduleDaily(
    context: Context,
    action: String,
    requestCode: Int,
    hour: Int,
    minute: Int,
    forceTomorrow: Boolean = false,
  ) {
    val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
    val triggerAt = nextTriggerMillis(hour, minute, System.currentTimeMillis(), forceTomorrow)
    val pi = buildPendingIntent(context, action, requestCode)
    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pi)
  }

  fun cancel(context: Context, action: String, requestCode: Int) {
    val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
    val pi = buildPendingIntent(context, action, requestCode)
    alarmManager.cancel(pi)
    pi.cancel()
  }

  fun nextTriggerMillis(
    hour: Int,
    minute: Int,
    nowMillis: Long,
    forceTomorrow: Boolean = false,
  ): Long {
    val cal =
      Calendar.getInstance().apply {
        timeInMillis = nowMillis
        set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
        set(Calendar.MINUTE, minute.coerceIn(0, 59))
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
      }
    if (forceTomorrow || cal.timeInMillis <= nowMillis + 60_000L) {
      cal.add(Calendar.DAY_OF_YEAR, 1)
    }
    return cal.timeInMillis
  }

  private fun buildPendingIntent(context: Context, action: String, requestCode: Int): PendingIntent {
    val intent = Intent(context, ReminderReceiver::class.java).apply { this.action = action }
    return PendingIntent.getBroadcast(
      context,
      requestCode,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
  }
}
