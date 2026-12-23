package com.example.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.AccountEntity
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.TransactionEntity
import com.example.data.repository.LedgerResult
import com.example.domain.model.AccountType
import com.example.domain.model.CategoryKind
import com.example.domain.model.TransactionType
import com.example.domain.money.MoneyMath
import com.example.ui.util.DateFormatHelper
import kotlinx.coroutines.launch

/**
 * 3-tap quick cash entry sheet launched from the FAB:
 * 1) Amount  2) Category  3) Save (defaults to Cash account or first active account).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QuickCashEntrySheet(
  accounts: List<AccountEntity>,
  categories: List<CategoryEntity>,
  onDismiss: () -> Unit,
  onOpenFullEditor: (prefillAmountText: String, prefillCategoryId: Long?) -> Unit,
  onAddAccountClick: () -> Unit,
  onSave: suspend (accountId: Long, categoryId: Long, amountSantim: Long) -> LedgerResult<Long>,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val scope = rememberCoroutineScope()
  val expenseCategories =
    remember(categories) { categories.filter { it.kind == CategoryKind.EXPENSE && !it.archived && !it.isSystemFees } }
  val defaultAccount =
    remember(accounts) { accounts.firstOrNull { it.type == AccountType.CASH } ?: accounts.firstOrNull() }

  var amountText by remember { mutableStateOf("") }
  var selectedCategoryId by remember(expenseCategories) { mutableStateOf(expenseCategories.firstOrNull()?.id) }
  var errorText by remember { mutableStateOf<String?>(null) }
  var isSaving by remember { mutableStateOf(false) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .navigationBarsPadding()
          .padding(horizontal = 20.dp)
          .padding(bottom = 20.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          Text("Quick Cash Expense", style = MaterialTheme.typography.titleLarge)
          if (defaultAccount != null) {
            Text(
              text = "From ${defaultAccount.name}",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        TextButton(
          onClick = { onOpenFullEditor(amountText, selectedCategoryId) },
          modifier = Modifier.heightIn(min = 48.dp).testTag("open_full_editor_button"),
        ) {
          Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(4.dp))
          Text("More options")
        }
      }

      if (defaultAccount == null) {
        Spacer(Modifier.height(12.dp))
        EmptyStateView(
          icon = LedgerIcons.accountIcon(AccountType.CASH),
          title = "Add an account first",
          description = "Create Cash, Telebirr, or a bank account to start logging entries.",
          actionLabel = "Add account",
          onAction = {
            onDismiss()
            onAddAccountClick()
          },
        )
      } else {
        Spacer(Modifier.height(12.dp))
        MoneyField(
          value = amountText,
          onValueChange = {
            amountText = it
            errorText = null
          },
          label = "Amount",
          isError = errorText != null,
          supportingText = errorText,
          testTag = "quick_amount_input",
        )
        Spacer(Modifier.height(14.dp))
        Text(
          text = "Category",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
          modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(max = 200.dp),
        ) {
          expenseCategories.forEach { cat ->
            FilterChip(
              selected = selectedCategoryId == cat.id,
              onClick = { selectedCategoryId = cat.id },
              label = { Text(cat.name) },
              leadingIcon = {
                Icon(
                  imageVector = LedgerIcons.categoryIcon(cat.icon),
                  contentDescription = null,
                  tint = if (selectedCategoryId == cat.id) MaterialTheme.colorScheme.primary else Color(cat.colorHex),
                  modifier = Modifier.size(18.dp),
                )
              },
              modifier = Modifier.heightIn(min = 48.dp).testTag("quick_cat_${cat.name.lowercase().replace(' ', '_')}"),
            )
          }
        }
        Spacer(Modifier.height(18.dp))
        Button(
          onClick = {
            val santim = MoneyMath.parseEtbToSantim(amountText)
            val catId = selectedCategoryId
            when {
              santim == null || santim <= 0L -> errorText = "Enter a valid amount greater than 0."
              catId == null -> errorText = "Pick a category."
              else -> {
                isSaving = true
                scope.launch {
                  val res = onSave(defaultAccount.id, catId, santim)
                  isSaving = false
                  if (res is LedgerResult.Success) onDismiss()
                  else if (res is LedgerResult.Error) errorText = res.message
                }
              }
            }
          },
          enabled = !isSaving,
          modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("quick_save_button"),
        ) {
          Text(if (isSaving) "Saving..." else "Save Expense")
        }
      }
    }
  }
}

/**
 * Full add/edit modal sheet for Income, Expense, and Transfer transactions.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionEditorSheet(
  existing: TransactionEntity?,
  accounts: List<AccountEntity>,
  categories: List<CategoryEntity>,
  titleOverride: String? = null,
  saveLabelOverride: String? = null,
  prefillType: TransactionType? = null,
  prefillAmountText: String = "",
  prefillFeeText: String = "",
  prefillAccountId: Long? = null,
  prefillCategoryId: Long? = null,
  prefillCounterparty: String = "",
  prefillReference: String = "",
  prefillNote: String = "",
  prefillOccurredAt: Long? = null,
  accountBalances: Map<Long, Long> = emptyMap(),
  reportedBalanceSantim: Long? = null,
  initialAutoAdjustToReportedBalance: Boolean = false,
  onLookupLastCategory: suspend (String?) -> Long?,
  onDismiss: () -> Unit,
  onDelete: ((Long) -> Unit)? = null,
  onSaveWithReconciliation: (suspend (
    id: Long,
    accountId: Long,
    toAccountId: Long?,
    type: TransactionType,
    amountSantim: Long,
    feeSantim: Long,
    categoryId: Long?,
    counterparty: String?,
    note: String?,
    occurredAt: Long,
    reference: String?,
    adjustToReportedBalance: Long?,
  ) -> LedgerResult<Long>)? = null,
  onSave: suspend (
    id: Long,
    accountId: Long,
    toAccountId: Long?,
    type: TransactionType,
    amountSantim: Long,
    feeSantim: Long,
    categoryId: Long?,
    counterparty: String?,
    note: String?,
    occurredAt: Long,
    reference: String?,
  ) -> LedgerResult<Long>,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val scope = rememberCoroutineScope()

  val editableTypes = remember { listOf(TransactionType.EXPENSE, TransactionType.INCOME, TransactionType.TRANSFER) }
  var selectedType by remember {
    mutableStateOf(
      existing?.type?.takeIf { it in editableTypes } ?: prefillType ?: TransactionType.EXPENSE
    )
  }
  var amountText by remember {
    mutableStateOf(existing?.let { MoneyMath.santimToInputString(it.amount) } ?: prefillAmountText)
  }
  var feeText by remember {
    mutableStateOf(
      existing?.fee?.takeIf { it > 0L }?.let { MoneyMath.santimToInputString(it) } ?: prefillFeeText
    )
  }
  var selectedAccountId by remember {
    mutableStateOf(existing?.accountId ?: prefillAccountId ?: accounts.firstOrNull()?.id)
  }
  var selectedToAccountId by remember {
    mutableStateOf(
      existing?.toAccountId ?: accounts.firstOrNull { it.id != selectedAccountId }?.id
    )
  }

  val availableCategories =
    remember(categories, selectedType) {
      when (selectedType) {
        TransactionType.INCOME -> categories.filter { it.kind == CategoryKind.INCOME && !it.archived }
        TransactionType.EXPENSE -> categories.filter { it.kind == CategoryKind.EXPENSE && !it.archived }
        else -> emptyList()
      }
    }
  var selectedCategoryId by remember {
    mutableStateOf(existing?.categoryId ?: prefillCategoryId ?: availableCategories.firstOrNull()?.id)
  }
  LaunchedEffect(selectedType) {
    if (selectedType != TransactionType.TRANSFER && availableCategories.none { it.id == selectedCategoryId }) {
      selectedCategoryId = availableCategories.firstOrNull()?.id
    }
  }

  var counterparty by remember { mutableStateOf(existing?.counterparty ?: prefillCounterparty) }
  var reference by remember { mutableStateOf(existing?.reference ?: prefillReference) }
  var note by remember { mutableStateOf(existing?.note ?: prefillNote) }
  var occurredAt by remember {
    mutableLongStateOf(existing?.occurredAt ?: prefillOccurredAt ?: System.currentTimeMillis())
  }
  var showDatePicker by remember { mutableStateOf(false) }
  var confirmDelete by remember { mutableStateOf(false) }
  var errorText by remember { mutableStateOf<String?>(null) }
  var isSaving by remember { mutableStateOf(false) }
  var autoAdjustToSms by remember { mutableStateOf(initialAutoAdjustToReportedBalance) }

  val liveReconciliation =
    remember(reportedBalanceSantim, selectedAccountId, selectedType, amountText, feeText, accountBalances) {
      val target = reportedBalanceSantim ?: return@remember null
      val accId = selectedAccountId ?: return@remember null
      val currentBal = accountBalances[accId] ?: return@remember null
      val draftAmount = MoneyMath.parseEtbToSantim(amountText) ?: 0L
      val draftFee = if (feeText.isBlank()) 0L else (MoneyMath.parseEtbToSantim(feeText) ?: 0L)
      val delta = com.example.domain.ledger.BalanceCalculator.projectedSourceDelta(
        type = selectedType,
        amountSantim = draftAmount,
        feeSantim = draftFee,
      )
      com.example.domain.ledger.BalanceCalculator.checkPendingSmsDiscrepancy(
        accountId = accId,
        currentBalance = currentBal,
        txDeltaOnSourceAccount = delta,
        reportedBalance = target,
      )
    }

  // Auto-prefill last-used category when counterparty matches previous entry (only on new entry)
  LaunchedEffect(counterparty) {
    if (existing == null && selectedType != TransactionType.TRANSFER && counterparty.trim().length >= 2) {
      val suggested = onLookupLastCategory(counterparty)
      if (suggested != null && availableCategories.any { it.id == suggested }) {
        selectedCategoryId = suggested
      }
    }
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
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = titleOverride ?: if (existing == null) "Add Transaction" else "Edit Transaction",
          style = MaterialTheme.typography.titleLarge,
        )
        if (existing != null && onDelete != null) {
          IconButton(
            onClick = { confirmDelete = true },
            modifier = Modifier.testTag("delete_transaction_button"),
          ) {
            Icon(
              Icons.Rounded.DeleteOutline,
              contentDescription = "Delete transaction",
              tint = MaterialTheme.colorScheme.error,
            )
          }
        }
      }

      Spacer(Modifier.height(12.dp))
      SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        editableTypes.forEachIndexed { index, txType ->
          SegmentedButton(
            selected = selectedType == txType,
            onClick = {
              selectedType = txType
              errorText = null
            },
            shape = SegmentedButtonDefaults.itemShape(index = index, count = editableTypes.size),
            modifier = Modifier.heightIn(min = 48.dp).testTag("type_${txType.name.lowercase()}"),
          ) {
            Text(txType.displayName)
          }
        }
      }

      Spacer(Modifier.height(14.dp))
      MoneyField(
        value = amountText,
        onValueChange = {
          amountText = it
          errorText = null
        },
        label = "Amount",
        testTag = "tx_amount_input",
      )

      Spacer(Modifier.height(10.dp))
      MoneyField(
        value = feeText,
        onValueChange = {
          feeText = it
          errorText = null
        },
        label = "Fee / Service Charge (optional, counts as Fees)",
        testTag = "tx_fee_input",
      )

      Spacer(Modifier.height(12.dp))
      AccountDropdownField(
        label = if (selectedType == TransactionType.TRANSFER) "From Account" else "Account",
        accounts = accounts,
        selectedId = selectedAccountId,
        onSelected = { id ->
          selectedAccountId = id
          if (selectedToAccountId == id) {
            selectedToAccountId = accounts.firstOrNull { it.id != id }?.id
          }
        },
      )

      if (selectedType == TransactionType.TRANSFER) {
        Spacer(Modifier.height(10.dp))
        AccountDropdownField(
          label = "To Account",
          accounts = accounts.filter { it.id != selectedAccountId },
          selectedId = selectedToAccountId,
          onSelected = { selectedToAccountId = it },
        )
      } else {
        Spacer(Modifier.height(10.dp))
        Text(
          text = "Category",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(6.dp))
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          availableCategories.forEach { cat ->
            FilterChip(
              selected = selectedCategoryId == cat.id,
              onClick = { selectedCategoryId = cat.id },
              label = { Text(cat.name) },
              leadingIcon = {
                Icon(
                  imageVector = LedgerIcons.categoryIcon(cat.icon),
                  contentDescription = null,
                  tint = Color(cat.colorHex),
                  modifier = Modifier.size(18.dp),
                )
              },
              modifier = Modifier.heightIn(min = 48.dp),
            )
          }
        }
      }

      Spacer(Modifier.height(10.dp))
      OutlinedButton(
        onClick = { showDatePicker = true },
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("tx_date_button"),
      ) {
        Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Date: ${DateFormatHelper.formatShortDate(occurredAt)}")
      }

      if (selectedType != TransactionType.TRANSFER) {
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
          value = counterparty,
          onValueChange = { counterparty = it },
          label = { Text(if (selectedType == TransactionType.INCOME) "From / Payer" else "Merchant / Recipient") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth().testTag("tx_counterparty_input"),
        )
      }

      Spacer(Modifier.height(10.dp))
      OutlinedTextField(
        value = reference,
        onValueChange = {
          reference = it
          errorText = null
        },
        label = { Text("Reference Number (optional)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth().testTag("tx_reference_input"),
      )

      Spacer(Modifier.height(10.dp))
      OutlinedTextField(
        value = note,
        onValueChange = { note = it },
        label = { Text("Note (optional)") },
        maxLines = 2,
        modifier = Modifier.fillMaxWidth().testTag("tx_note_input"),
      )

      if (liveReconciliation != null) {
        Spacer(Modifier.height(12.dp))
        val matches = !liveReconciliation.hasDiscrepancy
        androidx.compose.material3.Surface(
          shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
          color =
            if (matches) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
            else MaterialTheme.colorScheme.secondaryContainer,
          modifier = Modifier.fillMaxWidth().testTag("tx_sms_reconciliation_card"),
        ) {
          Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (matches) {
              Text(
                text = "Matches SMS remaining balance after save (${MoneyMath.formatEtb(liveReconciliation.reportedBalance)})",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
              )
            } else {
              Text(
                text = "Prior balance gap after this entry: ${MoneyMath.formatEtb(liveReconciliation.difference, showPlusSign = true)}",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
              )
              Text(
                text = "After save: ${MoneyMath.formatEtb(liveReconciliation.calculatedBalance)} · SMS says: ${MoneyMath.formatEtb(liveReconciliation.reportedBalance)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
              )
              if (onSaveWithReconciliation != null) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Text(
                    text = "Also add adjustment to match SMS",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                  )
                  androidx.compose.material3.Switch(
                    checked = autoAdjustToSms,
                    onCheckedChange = { autoAdjustToSms = it },
                    modifier = Modifier.testTag("tx_auto_adjust_switch"),
                  )
                }
              }
            }
          }
        }
      }

      if (errorText != null) {
        Spacer(Modifier.height(10.dp))
        Text(
          text = errorText!!,
          color = MaterialTheme.colorScheme.error,
          style = MaterialTheme.typography.bodySmall,
        )
      }

      Spacer(Modifier.height(18.dp))
      Button(
        onClick = {
          val amountSantim = MoneyMath.parseEtbToSantim(amountText)
          val feeSantim =
            if (feeText.isBlank()) 0L else MoneyMath.parseEtbToSantim(feeText)
          val accId = selectedAccountId
          when {
            accId == null -> errorText = "Select an account."
            amountSantim == null || amountSantim <= 0L -> errorText = "Enter a valid amount greater than 0."
            feeSantim == null || feeSantim < 0L -> errorText = "Enter a valid fee amount."
            selectedType == TransactionType.TRANSFER && selectedToAccountId == null ->
              errorText = "Add a second account to record a transfer."
            else -> {
              isSaving = true
              scope.launch {
                val targetBalance =
                  if (autoAdjustToSms && liveReconciliation?.hasDiscrepancy == true) reportedBalanceSantim
                  else null
                val res =
                  if (onSaveWithReconciliation != null) {
                    onSaveWithReconciliation(
                      existing?.id ?: 0L,
                      accId,
                      if (selectedType == TransactionType.TRANSFER) selectedToAccountId else null,
                      selectedType,
                      amountSantim,
                      feeSantim,
                      if (selectedType == TransactionType.TRANSFER) null else selectedCategoryId,
                      counterparty.ifBlank { null },
                      note.ifBlank { null },
                      occurredAt,
                      reference.ifBlank { null },
                      targetBalance,
                    )
                  } else {
                    onSave(
                      existing?.id ?: 0L,
                      accId,
                      if (selectedType == TransactionType.TRANSFER) selectedToAccountId else null,
                      selectedType,
                      amountSantim,
                      feeSantim,
                      if (selectedType == TransactionType.TRANSFER) null else selectedCategoryId,
                      counterparty.ifBlank { null },
                      note.ifBlank { null },
                      occurredAt,
                      reference.ifBlank { null },
                    )
                  }
                isSaving = false
                if (res is LedgerResult.Success) onDismiss()
                else if (res is LedgerResult.Error) errorText = res.message
              }
            }
          }
        },
        enabled = !isSaving,
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("tx_save_button"),
      ) {
        Text(
          if (isSaving) "Saving..."
          else saveLabelOverride ?: if (existing == null) "Save Transaction" else "Update Transaction"
        )
      }
    }
  }

  if (showDatePicker) {
    val pickerState = rememberDatePickerState(initialSelectedDateMillis = occurredAt)
    DatePickerDialog(
      onDismissRequest = { showDatePicker = false },
      confirmButton = {
        TextButton(
          onClick = {
            pickerState.selectedDateMillis?.let { occurredAt = it }
            showDatePicker = false
          }
        ) {
          Text("OK")
        }
      },
      dismissButton = {
        TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
      },
    ) {
      DatePicker(state = pickerState)
    }
  }

  if (confirmDelete && existing != null && onDelete != null) {
    AlertDialog(
      onDismissRequest = { confirmDelete = false },
      title = { Text("Delete transaction?") },
      text = { Text("Account balances will be recalculated immediately.") },
      confirmButton = {
        TextButton(
          onClick = {
            confirmDelete = false
            onDelete(existing.id)
            onDismiss()
          },
          colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
        ) {
          Text("Delete")
        }
      },
      dismissButton = {
        TextButton(onClick = { confirmDelete = false }) { Text("Cancel") }
      },
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AccountDropdownField(
  label: String,
  accounts: List<AccountEntity>,
  selectedId: Long?,
  onSelected: (Long) -> Unit,
) {
  var expanded by remember { mutableStateOf(false) }
  val selected = accounts.firstOrNull { it.id == selectedId }
  ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
    OutlinedTextField(
      value = selected?.let { "${it.name} (${it.type.displayName})" } ?: "No account available",
      onValueChange = {},
      readOnly = true,
      label = { Text(label) },
      trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
      modifier =
        Modifier
          .fillMaxWidth()
          .menuAnchor(MenuAnchorType.PrimaryNotEditable),
    )
    ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
      accounts.forEach { acc ->
        DropdownMenuItem(
          text = { Text("${acc.name} · ${acc.type.displayName}") },
          onClick = {
            onSelected(acc.id)
            expanded = false
          },
        )
      }
    }
  }
}
