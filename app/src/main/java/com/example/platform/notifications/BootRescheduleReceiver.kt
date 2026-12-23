package com.example.platform.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.BirrLedgerApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Restores scheduled reminders after device reboot, clock changes, timezone changes, or app updates.
 */
class BootRescheduleReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    val action = intent.action ?: return
    if (
      action != Intent.ACTION_BOOT_COMPLETED &&
        action != Intent.ACTION_TIME_CHANGED &&
        action != Intent.ACTION_TIMEZONE_CHANGED &&
        action != Intent.ACTION_MY_PACKAGE_REPLACED
    ) {
      return
    }
    val app = context.applicationContext as? BirrLedgerApp ?: return
    val pendingResult = goAsync()
    CoroutineScope(Dispatchers.IO).launch {
      try {
        withTimeoutOrNull(8_500L) {
          val settings = app.container.settingsDataStore.settings.first()
          ReminderScheduler.syncAll(context.applicationContext, settings)
        }
      } finally {
        pendingResult.finish()
      }
    }
  }
}
