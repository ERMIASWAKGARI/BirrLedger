package com.example.platform.notifications

import android.Manifest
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
import com.example.MainActivity
import com.example.R

object NotificationHelper {
  const val CHANNEL_SMS_INBOX = "sms_inbox_quiet"
  const val CHANNEL_REMINDERS = "reminders_alerts"
  private const val NOTIFICATION_ID_SMS_INBOX = 2001
  const val NOTIFICATION_ID_DAILY_CASH = 2101
  const val NOTIFICATION_ID_BILLS_EQUB = 2102
  const val NOTIFICATION_ID_DEBTS = 2103
  const val NOTIFICATION_ID_BUDGET = 2104

  fun ensureChannels(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val manager = context.getSystemService(NotificationManager::class.java) ?: return
      val smsChannel =
        NotificationChannel(
          CHANNEL_SMS_INBOX,
          "SMS Review Inbox",
          NotificationManager.IMPORTANCE_LOW,
        ).apply {
          description = "Quiet alerts when a new SMS from a configured sender awaits review."
          setShowBadge(true)
        }
      val remindersChannel =
        NotificationChannel(
          CHANNEL_REMINDERS,
          "Reminders & Budget Alerts",
          NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
          description = "Daily cash entry, bill/Equb/debt due dates, and 80%/100% budget warnings."
          setShowBadge(true)
        }
      manager.createNotificationChannel(smsChannel)
      manager.createNotificationChannel(remindersChannel)
    }
  }

  fun canPostNotifications(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
    } else {
      NotificationManagerCompat.from(context).areNotificationsEnabled()
    }
  }

  fun showPendingSmsNotification(context: Context, title: String, content: String) {
    if (!canPostNotifications(context)) return
    ensureChannels(context)

    val intent =
      Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        putExtra(EXTRA_OPEN_INBOX, true)
      }
    val pendingIntent =
      PendingIntent.getActivity(
        context,
        NOTIFICATION_ID_SMS_INBOX,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val publicVersion =
      NotificationCompat.Builder(context, CHANNEL_SMS_INBOX)
        .setSmallIcon(R.mipmap.ic_launcher)
        .setContentTitle("BirrLedger")
        .setContentText("New SMS alert ready to review")
        .setPriority(NotificationCompat.PRIORITY_LOW)
        .build()

    val notification =
      NotificationCompat.Builder(context, CHANNEL_SMS_INBOX)
        .setSmallIcon(R.mipmap.ic_launcher)
        .setContentTitle(title)
        .setContentText(content)
        .setPriority(NotificationCompat.PRIORITY_LOW)
        .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
        .setPublicVersion(publicVersion)
        .setAutoCancel(true)
        .setContentIntent(pendingIntent)
        .build()

    NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_SMS_INBOX, notification)
  }

  fun showReminderNotification(
    context: Context,
    notificationId: Int,
    title: String,
    content: String,
    targetTabExtra: String? = null,
  ): Boolean {
    if (!canPostNotifications(context)) return false
    ensureChannels(context)

    val intent =
      Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        if (targetTabExtra != null) {
          putExtra(EXTRA_OPEN_TARGET, targetTabExtra)
        }
      }
    val pendingIntent =
      PendingIntent.getActivity(
        context,
        notificationId,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val publicVersion =
      NotificationCompat.Builder(context, CHANNEL_REMINDERS)
        .setSmallIcon(R.mipmap.ic_launcher)
        .setContentTitle("BirrLedger")
        .setContentText("You have a new financial reminder")
        .setPriority(NotificationCompat.PRIORITY_DEFAULT)
        .build()

    val notification =
      NotificationCompat.Builder(context, CHANNEL_REMINDERS)
        .setSmallIcon(R.mipmap.ic_launcher)
        .setContentTitle(title)
        .setContentText(content)
        .setStyle(NotificationCompat.BigTextStyle().bigText(content))
        .setPriority(NotificationCompat.PRIORITY_DEFAULT)
        .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
        .setPublicVersion(publicVersion)
        .setAutoCancel(true)
        .setContentIntent(pendingIntent)
        .build()

    NotificationManagerCompat.from(context).notify(notificationId, notification)
    return true
  }

  const val EXTRA_OPEN_INBOX = "open_review_inbox"
  const val EXTRA_OPEN_TARGET = "open_target_tab"
  const val TARGET_PLANS = "plans"
  const val TARGET_BUDGET = "budget"
  const val TARGET_QUICK_ADD = "quick_add"
}
