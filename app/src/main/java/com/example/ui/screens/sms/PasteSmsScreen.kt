package com.example.ui.screens.sms

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.repository.SmsIngestOutcome
import com.example.domain.money.MoneyMath
import com.example.domain.sms.SmsParseResult
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.viewmodel.LedgerUiState
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PasteSmsScreen(
  uiState: LedgerUiState,
  onBack: () -> Unit,
  onOpenInbox: () -> Unit,
  onPreview: suspend (sender: String, body: String) -> SmsParseResult,
  onCheckDuplicate: suspend (sender: String, body: String) -> Boolean,
  onIngest: suspend (sender: String, body: String) -> SmsIngestOutcome,
) {
  BackHandler(onBack = onBack)
  val clipboard = LocalClipboardManager.current
  val scope = rememberCoroutineScope()
  val ledgerColors = LocalLedgerColors.current

  val knownSenders =
    remember(uiState.accounts, uiState.smsTemplates) {
      buildSet {
        uiState.accounts.forEach { addAll(it.senderIdList()) }
        uiState.smsTemplates.forEach { if (it.senderId.isNotBlank()) add(it.senderId.trim()) }
      }.sorted()
    }

  var sender by remember { mutableStateOf(knownSenders.firstOrNull().orEmpty()) }
  var body by remember { mutableStateOf("") }
  var preview by remember { mutableStateOf<SmsParseResult?>(null) }
  var isDuplicate by remember { mutableStateOf(false) }

  LaunchedEffect(sender, body) {
    if (sender.isBlank() || body.isBlank()) {
      preview = null
      isDuplicate = false
    } else {
      preview = onPreview(sender, body)
      isDuplicate = onCheckDuplicate(sender, body)
    }
  }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("Paste SMS") },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
          }
        },
      )
    }
  ) { innerPadding ->
    LazyColumn(
      modifier = Modifier.fillMaxSize().padding(innerPadding),
      contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 40.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        Text(
          text = "Runs the exact same parser and duplicate checks as automatic SMS capture. Great for missed alerts or testing templates.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      item {
        OutlinedTextField(
          value = sender,
          onValueChange = { sender = it },
          label = { Text("Sender ID") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("paste_sender_input"),
        )
      }

      if (knownSenders.isNotEmpty()) {
        item {
          FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            knownSenders.forEach { s ->
              FilterChip(
                selected = sender.equals(s, ignoreCase = true),
                onClick = { sender = s },
                label = { Text(s) },
                modifier = Modifier.heightIn(min = 48.dp),
              )
            }
          }
        }
      }

      item {
        OutlinedTextField(
          value = body,
          onValueChange = { body = it },
          label = { Text("SMS Message Text") },
          minLines = 4,
          maxLines = 8,
          modifier = Modifier.fillMaxWidth().testTag("paste_body_input"),
        )
        Spacer(Modifier.height(6.dp))
        OutlinedButton(
          onClick = {
            clipboard.getText()?.text?.let { body = it }
          },
          modifier = Modifier.heightIn(min = 48.dp),
        ) {
          Icon(Icons.Rounded.ContentPaste, contentDescription = null)
          Text("  Paste from clipboard")
        }
      }

      if (preview != null) {
        item {
          if (isDuplicate) {
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = MaterialTheme.colorScheme.secondaryContainer,
              modifier = Modifier.fillMaxWidth(),
            ) {
              Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = ledgerColors.warning)
                Text("  Duplicate detected — this SMS is already captured.", style = MaterialTheme.typography.bodySmall)
              }
            }
          }
        }
        item {
          Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              when (val res = preview!!) {
                is SmsParseResult.Matched -> {
                  Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = ledgerColors.income)
                    Text("  Matched: ${res.template.name}", style = MaterialTheme.typography.titleMedium, color = ledgerColors.income)
                  }
                  Text("Direction: ${res.fields.direction.name}", style = MaterialTheme.typography.bodySmall)
                  Text("Amount: ${MoneyMath.formatEtb(res.fields.amountSantim)}", style = MaterialTheme.typography.bodySmall)
                  if (res.fields.feeSantim > 0L) Text("Fee: ${MoneyMath.formatEtb(res.fields.feeSantim)}", style = MaterialTheme.typography.bodySmall)
                  res.fields.balanceSantim?.let { Text("Balance: ${MoneyMath.formatEtb(it)}", style = MaterialTheme.typography.bodySmall) }
                  res.fields.counterparty?.let { Text("Counterparty: $it", style = MaterialTheme.typography.bodySmall) }
                  res.fields.reference?.let { Text("Reference: $it", style = MaterialTheme.typography.bodySmall) }
                }
                is SmsParseResult.Unrecognised -> {
                  Text("Unrecognised (known sender)", style = MaterialTheme.typography.titleMedium, color = ledgerColors.warning)
                  Text(res.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  Text("Sending to inbox lets you enter it manually or build a template from it.", style = MaterialTheme.typography.bodySmall)
                }
                is SmsParseResult.UnknownSender -> {
                  Text("Unknown sender", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error)
                  Text("Add \"${res.senderId}\" to an account or template first.", style = MaterialTheme.typography.bodySmall)
                }
              }
            }
          }
        }
      }

      item {
        Button(
          onClick = {
            scope.launch {
              val outcome = onIngest(sender, body)
              if (outcome is SmsIngestOutcome.QueuedPending || outcome is SmsIngestOutcome.QueuedUnrecognised) {
                body = ""
                onOpenInbox()
              }
            }
          },
          enabled = sender.isNotBlank() && body.isNotBlank() && !isDuplicate && preview !is SmsParseResult.UnknownSender,
          modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("paste_send_to_inbox_button"),
        ) {
          Text("Send to Review Inbox")
        }
      }
    }
  }
}
