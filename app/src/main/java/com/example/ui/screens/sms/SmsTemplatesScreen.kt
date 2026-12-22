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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.AccountEntity
import com.example.data.local.entity.SmsTemplateEntity
import com.example.data.repository.LedgerResult
import com.example.domain.model.SmsDirection
import com.example.domain.money.MoneyMath
import com.example.domain.sms.SmsParser
import com.example.ui.components.EmptyStateView
import com.example.ui.components.LedgerListRow
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.viewmodel.LedgerUiState
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmsTemplatesScreen(
  uiState: LedgerUiState,
  prefillSender: String = "",
  prefillSample: String = "",
  prefillName: String = "",
  prefillPattern: String = "",
  prefillDirection: SmsDirection? = null,
  prefillFromAi: Boolean = false,
  onBack: () -> Unit,
  onSaveTemplate: suspend (
    id: Long,
    senderId: String,
    name: String,
    pattern: String,
    direction: SmsDirection,
    sampleBody: String,
    defaultAccountId: Long?,
    enabled: Boolean,
  ) -> LedgerResult<Long>,
  onDeleteTemplate: (SmsTemplateEntity) -> Unit,
  onToggleEnabled: (SmsTemplateEntity, Boolean) -> Unit,
) {
  BackHandler(onBack = onBack)

  var editing by remember { mutableStateOf<SmsTemplateEntity?>(null) }
  var showEditor by remember(prefillSender, prefillSample, prefillPattern) {
    mutableStateOf(prefillSender.isNotBlank() || prefillSample.isNotBlank() || prefillPattern.isNotBlank())
  }
  val accountSenders =
    remember(uiState.accounts) {
      uiState.accounts.flatMap { it.senderIdList() }.distinct().sorted()
    }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("SMS Formats") },
        navigationIcon = {
          IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
          }
        },
      )
    },
    floatingActionButton = {
      FloatingActionButton(
        onClick = {
          editing = null
          showEditor = true
        },
        modifier = Modifier.testTag("add_template_fab"),
      ) {
        Icon(Icons.Rounded.Add, contentDescription = "Add SMS template")
      }
    },
  ) { innerPadding ->
    if (uiState.smsTemplates.isEmpty()) {
      EmptyStateView(
        icon = Icons.Rounded.Sms,
        title = "No SMS formats yet",
        description = "Create templates using your real bank or wallet messages with placeholders like {amount}, {fee}, {balance}, {counterparty}, {reference}, and {skip}.",
        actionLabel = "Create template",
        actionTestTag = "create_first_template_button",
        onAction = {
          editing = null
          showEditor = true
        },
        modifier = Modifier.padding(innerPadding).padding(top = 48.dp),
      )
    } else {
      LazyColumn(
        modifier = Modifier.fillMaxSize().padding(innerPadding),
        contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 100.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        items(uiState.smsTemplates, key = { it.id }) { tpl ->
          Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          ) {
            LedgerListRow(
              title = tpl.name,
              subtitle = "${tpl.senderId} · ${tpl.direction.name} · ${tpl.pattern}",
              icon = Icons.Rounded.Sms,
              iconTint = if (tpl.enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
              onClick = {
                editing = tpl
                showEditor = true
              },
              trailingContent = {
                Switch(
                  checked = tpl.enabled,
                  onCheckedChange = { onToggleEnabled(tpl, it) },
                )
              },
            )
          }
        }
      }
    }
  }

  if (showEditor) {
    SmsTemplateEditorSheet(
      existing = editing,
      prefillSender = prefillSender,
      prefillSample = prefillSample,
      prefillName = prefillName,
      prefillPattern = prefillPattern,
      prefillDirection = prefillDirection,
      prefillFromAi = prefillFromAi,
      knownSenders = accountSenders,
      accounts = uiState.activeAccounts,
      onDismiss = { showEditor = false },
      onDelete = {
        onDeleteTemplate(it)
        showEditor = false
      },
      onSave = onSaveTemplate,
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SmsTemplateEditorSheet(
  existing: SmsTemplateEntity?,
  prefillSender: String = "",
  prefillSample: String = "",
  prefillName: String = "",
  prefillPattern: String = "",
  prefillDirection: SmsDirection? = null,
  prefillFromAi: Boolean = false,
  knownSenders: List<String>,
  accounts: List<AccountEntity>,
  onDismiss: () -> Unit,
  onDelete: ((SmsTemplateEntity) -> Unit)? = null,
  onSave: suspend (
    id: Long,
    senderId: String,
    name: String,
    pattern: String,
    direction: SmsDirection,
    sampleBody: String,
    defaultAccountId: Long?,
    enabled: Boolean,
  ) -> LedgerResult<Long>,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val scope = rememberCoroutineScope()
  val ledgerColors = LocalLedgerColors.current

  var name by remember { mutableStateOf(existing?.name ?: prefillName) }
  var senderId by remember { mutableStateOf(existing?.senderId ?: prefillSender) }
  var direction by remember { mutableStateOf(existing?.direction ?: prefillDirection ?: SmsDirection.OUT) }
  var pattern by remember { mutableStateOf(existing?.pattern ?: prefillPattern) }
  var sampleBody by remember { mutableStateOf(existing?.sampleBody ?: prefillSample) }
  var defaultAccountId by remember { mutableStateOf(existing?.defaultAccountId) }
  var errorText by remember { mutableStateOf<String?>(null) }
  var isSaving by remember { mutableStateOf(false) }

  val previewResult =
    remember(pattern, direction, sampleBody) {
      if (pattern.isBlank() || sampleBody.isBlank()) null
      else SmsParser.previewTemplate(pattern, direction, sampleBody)
    }

  ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .navigationBarsPadding()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp)
          .padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = if (existing == null) "New SMS Template" else "Edit SMS Template",
          style = MaterialTheme.typography.titleLarge,
        )
        if (existing != null && onDelete != null) {
          IconButton(onClick = { onDelete(existing) }) {
            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete template", tint = MaterialTheme.colorScheme.error)
          }
        }
      }

      if (existing == null && prefillFromAi) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f),
          modifier = Modifier.fillMaxWidth().testTag("tpl_ai_draft_banner"),
        ) {
          Text(
            text = "Drafted from your SMS. Check the live preview below and adjust placeholders if needed before saving.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(10.dp),
          )
        }
      }

      OutlinedTextField(
        value = name,
        onValueChange = {
          name = it
          errorText = null
        },
        label = { Text("Template Name (e.g., Debit Alert)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("tpl_name_input"),
      )

      OutlinedTextField(
        value = senderId,
        onValueChange = {
          senderId = it
          errorText = null
        },
        label = { Text("SMS Sender ID (exact name or number)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("tpl_sender_input"),
      )
      if (knownSenders.isNotEmpty()) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          knownSenders.forEach { sender ->
            FilterChip(
              selected = senderId.equals(sender, ignoreCase = true),
              onClick = { senderId = sender },
              label = { Text(sender) },
              modifier = Modifier.heightIn(min = 48.dp),
            )
          }
        }
      }

      SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        SmsDirection.entries.forEachIndexed { idx, dir ->
          SegmentedButton(
            selected = direction == dir,
            onClick = { direction = dir },
            shape = SegmentedButtonDefaults.itemShape(index = idx, count = SmsDirection.entries.size),
            modifier = Modifier.heightIn(min = 48.dp),
          ) {
            Text(
              when (dir) {
                SmsDirection.IN -> "In"
                SmsDirection.OUT -> "Out"
                SmsDirection.TRANSFER -> "Transfer"
              }
            )
          }
        }
      }

      if (accounts.isNotEmpty()) {
        var expanded by remember { mutableStateOf(false) }
        val selectedLabel = accounts.firstOrNull { it.id == defaultAccountId }?.name ?: "Auto from sender"
        ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
          OutlinedTextField(
            value = selectedLabel,
            onValueChange = {},
            readOnly = true,
            label = { Text("Default Account (optional)") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable),
          )
          ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
              text = { Text("Auto from sender") },
              onClick = {
                defaultAccountId = null
                expanded = false
              },
            )
            accounts.forEach { acc ->
              DropdownMenuItem(
                text = { Text(acc.name) },
                onClick = {
                  defaultAccountId = acc.id
                  expanded = false
                },
              )
            }
          }
        }
      }

      Text("Insert placeholder", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
      FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        SmsParser.SUPPORTED_PLACEHOLDERS.forEach { token ->
          AssistChip(
            onClick = {
              pattern = if (pattern.isEmpty() || pattern.endsWith(" ")) "$pattern{$token}" else "$pattern {$token}"
              errorText = null
            },
            label = { Text("{$token}") },
            modifier = Modifier.heightIn(min = 48.dp),
          )
        }
      }

      OutlinedTextField(
        value = pattern,
        onValueChange = {
          pattern = it
          errorText = null
        },
        label = { Text("Pattern") },
        placeholder = { Text("DUMMY paid ETB {amount} to {counterparty} fee {fee} bal {balance} ref {reference}") },
        minLines = 2,
        maxLines = 5,
        modifier = Modifier.fillMaxWidth().testTag("tpl_pattern_input"),
      )

      OutlinedTextField(
        value = sampleBody,
        onValueChange = { sampleBody = it },
        label = { Text("Sample SMS for Live Preview") },
        placeholder = { Text("Paste a real message or DUMMY test sample") },
        minLines = 2,
        maxLines = 5,
        modifier = Modifier.fillMaxWidth().testTag("tpl_sample_input"),
      )

      if (previewResult != null) {
        previewResult
          .onSuccess { fields ->
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
              modifier = Modifier.fillMaxWidth().testTag("tpl_preview_success"),
            ) {
              Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = ledgerColors.income)
                  Text(" Matched (${fields.direction.name})", style = MaterialTheme.typography.titleSmall, color = ledgerColors.income)
                }
                Text("Amount: ${MoneyMath.formatEtb(fields.amountSantim)}", style = MaterialTheme.typography.bodySmall)
                if (fields.feeSantim > 0L) {
                  Text("Fee: ${MoneyMath.formatEtb(fields.feeSantim)}", style = MaterialTheme.typography.bodySmall)
                }
                fields.balanceSantim?.let {
                  Text("Balance: ${MoneyMath.formatEtb(it)}", style = MaterialTheme.typography.bodySmall)
                }
                fields.counterparty?.let {
                  Text("Counterparty: $it", style = MaterialTheme.typography.bodySmall)
                }
                fields.reference?.let {
                  Text("Reference: $it", style = MaterialTheme.typography.bodySmall)
                }
              }
            }
          }
          .onFailure { err ->
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.errorContainer,
              modifier = Modifier.fillMaxWidth().testTag("tpl_preview_error"),
            ) {
              Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                Text(
                  text = " ${err.message ?: "No match"}",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onErrorContainer,
                )
              }
            }
          }
      }

      if (errorText != null) {
        Text(errorText!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
      }

      Spacer(Modifier.height(4.dp))
      Button(
        onClick = {
          isSaving = true
          scope.launch {
            val res =
              onSave(
                existing?.id ?: 0L,
                senderId,
                name,
                pattern,
                direction,
                sampleBody,
                defaultAccountId,
                existing?.enabled ?: true,
              )
            isSaving = false
            if (res is LedgerResult.Success) onDismiss()
            else if (res is LedgerResult.Error) errorText = res.message
          }
        },
        enabled = !isSaving,
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("save_template_button"),
      ) {
        Text(if (isSaving) "Saving..." else "Save Template")
      }
    }
  }
}
