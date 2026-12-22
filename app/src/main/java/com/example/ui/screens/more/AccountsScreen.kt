package com.example.ui.screens.more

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
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.AccountEntity
import com.example.data.repository.LedgerResult
import com.example.domain.model.AccountType
import com.example.domain.money.MoneyMath
import com.example.ui.components.EmptyStateView
import com.example.ui.components.LedgerIcons
import com.example.ui.components.LedgerListRow
import com.example.ui.components.MoneyField
import com.example.ui.viewmodel.LedgerUiState
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountsScreen(
  uiState: LedgerUiState,
  onBack: () -> Unit,
  onSaveAccount: suspend (
    id: Long,
    name: String,
    type: AccountType,
    openingBalance: Long,
    senderIdsRaw: String,
    archived: Boolean,
  ) -> LedgerResult<Long>,
  onToggleArchive: (AccountEntity) -> Unit,
  onDeleteIfEmpty: (Long) -> Unit,
) {
  BackHandler(onBack = onBack)

  var editingAccount by remember { mutableStateOf<AccountEntity?>(null) }
  var showEditor by remember { mutableStateOf(false) }

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("Accounts") },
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
          editingAccount = null
          showEditor = true
        },
        modifier = Modifier.testTag("add_account_fab"),
      ) {
        Icon(Icons.Rounded.Add, contentDescription = "Add account")
      }
    },
  ) { innerPadding ->
    if (uiState.accounts.isEmpty()) {
      EmptyStateView(
        icon = Icons.Rounded.AccountBalanceWallet,
        title = "No accounts yet",
        description = "Add Telebirr, CBE, CBE Birr, other banks, or Cash with each opening balance.",
        actionLabel = "Add first account",
        actionTestTag = "add_first_account_button",
        onAction = {
          editingAccount = null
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
        items(uiState.accounts, key = { it.id }) { acc ->
          val currentBal = uiState.accountBalances[acc.id] ?: acc.openingBalance
          Card(
            shape = RoundedCornerShape(18.dp),
            colors =
              CardDefaults.cardColors(
                containerColor =
                  if (acc.archived) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                  else MaterialTheme.colorScheme.surface
              ),
          ) {
            LedgerListRow(
              title = if (acc.archived) "${acc.name} (Archived)" else acc.name,
              subtitle =
                buildString {
                  append(acc.type.displayName)
                  append(" · Opening ")
                  append(MoneyMath.formatEtb(acc.openingBalance, includeCurrency = false))
                  if (acc.senderIdList().isNotEmpty()) {
                    append(" · SMS: ${acc.senderIdList().joinToString(", ")}")
                  }
                },
              icon = LedgerIcons.accountIcon(acc.type),
              iconTint = if (acc.archived) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
              trailingTitle = MoneyMath.formatEtb(currentBal),
              trailingSubtitle = "Current",
              onClick = {
                editingAccount = acc
                showEditor = true
              },
            )
          }
        }
      }
    }
  }

  if (showEditor) {
    AccountEditorSheet(
      existing = editingAccount,
      onDismiss = { showEditor = false },
      onToggleArchive = {
        onToggleArchive(it)
        showEditor = false
      },
      onDelete = {
        onDeleteIfEmpty(it.id)
        showEditor = false
      },
      onSave = onSaveAccount,
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun AccountEditorSheet(
  existing: AccountEntity?,
  onDismiss: () -> Unit,
  onToggleArchive: (AccountEntity) -> Unit,
  onDelete: (AccountEntity) -> Unit,
  onSave: suspend (
    id: Long,
    name: String,
    type: AccountType,
    openingBalance: Long,
    senderIdsRaw: String,
    archived: Boolean,
  ) -> LedgerResult<Long>,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val scope = rememberCoroutineScope()

  var name by remember { mutableStateOf(existing?.name.orEmpty()) }
  var selectedType by remember { mutableStateOf(existing?.type ?: AccountType.TELEBIRR) }
  var openingText by remember {
    mutableStateOf(
      existing?.openingBalance?.takeIf { it != 0L }?.let { MoneyMath.santimToInputString(it) } ?: ""
    )
  }
  var senderIds by remember { mutableStateOf(existing?.senderIds.orEmpty()) }
  var errorText by remember { mutableStateOf<String?>(null) }
  var isSaving by remember { mutableStateOf(false) }

  ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .navigationBarsPadding()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp)
          .padding(bottom = 24.dp),
    ) {
      Text(
        text = if (existing == null) "Add Account" else "Edit Account",
        style = MaterialTheme.typography.titleLarge,
      )
      Spacer(Modifier.height(14.dp))

      OutlinedTextField(
        value = name,
        onValueChange = {
          name = it
          errorText = null
        },
        label = { Text("Account Name (e.g., Cash, Telebirr, Main Bank)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("account_name_input"),
      )

      Spacer(Modifier.height(12.dp))
      Text("Type", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
      Spacer(Modifier.height(6.dp))
      FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        AccountType.entries.forEach { type ->
          FilterChip(
            selected = selectedType == type,
            onClick = {
              selectedType = type
              if (name.isBlank() && existing == null) name = type.displayName
            },
            label = { Text(type.displayName) },
            modifier = Modifier.heightIn(min = 48.dp),
          )
        }
      }

      Spacer(Modifier.height(12.dp))
      MoneyField(
        value = openingText,
        onValueChange = {
          openingText = it
          errorText = null
        },
        label = "Opening Balance (optional, defaults to 0.00)",
        testTag = "account_opening_balance_input",
      )

      Spacer(Modifier.height(12.dp))
      OutlinedTextField(
        value = senderIds,
        onValueChange = { senderIds = it },
        label = { Text("SMS Sender IDs (comma or newline separated)") },
        supportingText = { Text("Optional. Used in the SMS capture phase; never hardcoded.") },
        maxLines = 3,
        modifier = Modifier.fillMaxWidth().testTag("account_senders_input"),
      )

      if (errorText != null) {
        Spacer(Modifier.height(10.dp))
        Text(errorText!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
      }

      Spacer(Modifier.height(18.dp))
      Button(
        onClick = {
          val openingSantim =
            if (openingText.isBlank()) 0L
            else MoneyMath.parseEtbToSantim(openingText, allowNegative = true)
          if (openingSantim == null) {
            errorText = "Enter a valid opening balance."
          } else {
            isSaving = true
            scope.launch {
              val res =
                onSave(
                  existing?.id ?: 0L,
                  name,
                  selectedType,
                  openingSantim,
                  senderIds,
                  existing?.archived ?: false,
                )
              isSaving = false
              if (res is LedgerResult.Success) onDismiss()
              else if (res is LedgerResult.Error) errorText = res.message
            }
          }
        },
        enabled = !isSaving,
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("save_account_button"),
      ) {
        Text(if (isSaving) "Saving..." else if (existing == null) "Create Account" else "Save Changes")
      }

      if (existing != null) {
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedButton(
            onClick = { onToggleArchive(existing) },
            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
          ) {
            Icon(
              if (existing.archived) Icons.Rounded.Unarchive else Icons.Rounded.Archive,
              contentDescription = null,
            )
            Spacer(Modifier.padding(start = 6.dp))
            Text(if (existing.archived) "Restore" else "Archive")
          }
          OutlinedButton(
            onClick = { onDelete(existing) },
            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
          ) {
            Icon(Icons.Rounded.DeleteOutline, contentDescription = null)
            Spacer(Modifier.padding(start = 6.dp))
            Text("Delete")
          }
        }
      }
    }
  }
}
