package com.example.platform.sms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.example.BirrLedgerApp
import com.example.data.repository.SmsIngestOutcome
import com.example.domain.model.PendingSmsSource
import com.example.domain.sms.SmsParser
import com.example.platform.notifications.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Listens only for new incoming SMS broadcasts (RECEIVE_SMS, never READ_SMS).
 * Multipart segments are joined before parsing. Senders not added by the user are discarded unread.
 */
class SmsBroadcastReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent?) {
    if (intent?.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
    val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
    if (messages.isNullOrEmpty()) return

    val rawParts =
      messages.take(MAX_PARTS_PER_BROADCAST).mapNotNull { msg ->
        val sender = msg.displayOriginatingAddress ?: msg.originatingAddress ?: return@mapNotNull null
        val body = msg.displayMessageBody ?: msg.messageBody ?: return@mapNotNull null
        sender to body
      }
    if (rawParts.isEmpty()) return

    val joinedMessages = SmsParser.joinMultipartMessages(rawParts)
    if (joinedMessages.isEmpty()) return

    val receivedAt = messages.firstOrNull()?.timestampMillis?.takeIf { it > 0L } ?: System.currentTimeMillis()
    val app = context.applicationContext as? BirrLedgerApp ?: return
    val appContext = context.applicationContext
    val pendingResult = goAsync()

    CoroutineScope(Dispatchers.IO).launch {
      try {
        withTimeoutOrNull(8_500L) {
          for ((sender, body) in joinedMessages) {
            when (
              app.container.repository.ingestSms(
                sender = sender,
                body = body,
                receivedAt = receivedAt,
                source = PendingSmsSource.BROADCAST,
              )
            ) {
              is SmsIngestOutcome.QueuedPending -> {
                NotificationHelper.showPendingSmsNotification(
                  context = appContext,
                  title = "Transaction awaiting review",
                  content = "From $sender — tap to confirm, edit, or ignore.",
                )
              }
              is SmsIngestOutcome.QueuedUnrecognised -> {
                NotificationHelper.showPendingSmsNotification(
                  context = appContext,
                  title = "Unrecognised alert from $sender",
                  content = "Tap to enter manually or create a format template.",
                )
              }
              SmsIngestOutcome.DiscardedUnknownSender,
              SmsIngestOutcome.DuplicateSms -> Unit
            }
          }
        }
      } finally {
        pendingResult.finish()
      }
    }
  }

  companion object {
    private const val MAX_PARTS_PER_BROADCAST = 20
  }
}
