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
import com.example.ui.util.AppStrings
import com.example.ui.util.LocalAppLanguage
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
  val lang = LocalAppLanguage.current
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
        title = { Text(AppStrings.tr(lang, "Paste SMS", "ኤስኤምኤስ ለጥፍ", "SMS Maxxansi")) },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = AppStrings.back(lang))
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
          text = AppStrings.tr(
            lang,
            "Runs the exact same parser and duplicate checks as automatic SMS capture. Great for missed alerts or testing templates.",
            "ልክ እንደ ራስ-ሰር ኤስኤምኤስ መሰብሰብ ተመሳሳይ ትንተና እና ድግግሞሽ ፍተሻ ያደርጋል። ላመለጡ መልዕክቶች ወይም ቅርጸት ለመሞከር ይጠቅማል።",
            "Akkuma qabiinsa SMS ofiin, xiinxala fi sakatta'iinsa walfakkaataa raawwata. Ergaa darbe ykn qajeelfama yaaluuf gaariidha.",
          ),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      item {
        OutlinedTextField(
          value = sender,
          onValueChange = { sender = it },
          label = { Text(AppStrings.tr(lang, "Sender ID", "ላኪ መለያ", "ID Ergaa")) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("paste_sender_input"),
        )
      }

      if (knownSenders.isNotEmpty()) {
        item {
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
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
          label = { Text(AppStrings.tr(lang, "SMS Message Text", "የኤስኤምኤስ መልዕክት ጽሑፍ", "Barruu Ergaa SMS")) },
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
          Text("  ${AppStrings.tr(lang, "Paste from clipboard", "ከክሊፕቦርድ ለጥፍ", "Kilipboordii irraa maxxansi")}")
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
                Text(
                  "  ${AppStrings.tr(lang, "Duplicate detected — this SMS is already captured.", "ድግግሞሽ ተገኝቷል — ይህ ኤስኤምኤስ ቀደም ብሎ ተመዝግቧል።", "Irra-deebiin argame — SMS kun duraan qabameera.")}",
                  style = MaterialTheme.typography.bodySmall,
                )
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
                    Text("  ${AppStrings.tr(lang, "Matched", "ተዛምዷል", "Walsime")}: ${res.template.name}", style = MaterialTheme.typography.titleMedium, color = ledgerColors.income)
                  }
                  Text("${AppStrings.tr(lang, "Direction", "አቅጣጫ", "Kallattii")}: ${AppStrings.smsDirection(res.fields.direction, lang)}", style = MaterialTheme.typography.bodySmall)
                  Text("${AppStrings.amount(lang)}: ${MoneyMath.formatEtb(res.fields.amountSantim)}", style = MaterialTheme.typography.bodySmall)
                  if (res.fields.feeSantim > 0L) Text("${AppStrings.tr(lang, "Fee", "ክፍያ", "Kaffaltii")}: ${MoneyMath.formatEtb(res.fields.feeSantim)}", style = MaterialTheme.typography.bodySmall)
                  res.fields.balanceSantim?.let { Text("${AppStrings.tr(lang, "Balance", "ቀሪ", "Haftee")}: ${MoneyMath.formatEtb(it)}", style = MaterialTheme.typography.bodySmall) }
                  res.fields.counterparty?.let { Text("${AppStrings.tr(lang, "Counterparty", "ተቃዋሚ/ነጋዴ", "Daldalaa")}: $it", style = MaterialTheme.typography.bodySmall) }
                  res.fields.reference?.let { Text("${AppStrings.tr(lang, "Reference", "ማጣቀሻ", "Wabii")}: $it", style = MaterialTheme.typography.bodySmall) }
                }
                is SmsParseResult.Unrecognised -> {
                  Text(AppStrings.tr(lang, "Unrecognised (known sender)", "ያልታወቀ (የሚታወቅ ላኪ)", "Hin beekamne (ergaa beekamaa)"), style = MaterialTheme.typography.titleMedium, color = ledgerColors.warning)
                  Text(res.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                  Text(
                    AppStrings.tr(
                      lang,
                      "Sending to inbox lets you enter it manually or build a template from it.",
                      "ወደ ገቢ ሳጥን መላክ በእጅ ለመመዝገብ ወይም ቅርጸት ለመስራት ያስችላል።",
                      "Gara sanduuqaatti erguun harkaan galchuuf ykn qajeelfama ijaaruuf gargaara.",
                    ),
                    style = MaterialTheme.typography.bodySmall,
                  )
                }
                is SmsParseResult.UnknownSender -> {
                  Text(AppStrings.tr(lang, "Unknown sender", "ያልታወቀ ላኪ", "Ergaa hin beekamne"), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.error)
                  Text(
                    AppStrings.tr(
                      lang,
                      "Add \"${res.senderId}\" to an account or template first.",
                      "መጀመሪያ \"${res.senderId}\" ወደ ሂሳብ ወይም ቅርጸት ያክሉ።",
                      "Dura \"${res.senderId}\" gara herregaa ykn qajeelfamaatti dabali.",
                    ),
                    style = MaterialTheme.typography.bodySmall,
                  )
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
          Text(AppStrings.tr(lang, "Send to Review Inbox", "ወደ ግምገማ ሳጥን ላክ", "Gara Sanduuqaatti Ergi"))
        }
      }
    }
  }
}
