package com.example.ui.screens.plans

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.AccountEntity
import com.example.data.local.entity.BillEntity
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.DebtEntity
import com.example.data.local.entity.EqubEntity
import com.example.data.local.entity.SavingsGoalEntity
import com.example.data.repository.LedgerResult
import com.example.domain.model.CategoryKind
import com.example.domain.model.DebtDirection
import com.example.domain.model.EqubPaymentKind
import com.example.domain.model.Frequency
import com.example.domain.money.MoneyMath
import com.example.domain.schedule.RecurrenceCalculator
import com.example.ui.components.MoneyField
import kotlinx.coroutines.launch

@Composable
fun BillEditorDialog(
  existing: BillEntity?,
  accounts: List<AccountEntity>,
  categories: List<CategoryEntity>,
  onSave: suspend (Long, String, Long, Frequency, String, Long?, Long?) -> LedgerResult<Long>,
  onDelete: (BillEntity) -> Unit,
  onDismiss: () -> Unit,
) {
  val scope = rememberCoroutineScope()
  val expenseCats = remember(categories) { categories.filter { it.kind == CategoryKind.EXPENSE && !it.archived } }
  var name by remember { mutableStateOf(existing?.name.orEmpty()) }
  var amountText by remember { mutableStateOf(existing?.let { MoneyMath.santimToInputString(it.amount) }.orEmpty()) }
  var frequency by remember { mutableStateOf(existing?.frequency ?: Frequency.MONTHLY) }
  var nextDue by remember { mutableStateOf(existing?.nextDueDate ?: RecurrenceCalculator.todayIso()) }
  var accountId by remember { mutableStateOf(existing?.accountId ?: accounts.firstOrNull()?.id) }
  var categoryId by remember { mutableStateOf(existing?.categoryId ?: expenseCats.firstOrNull()?.id) }
  var error by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(if (existing == null) "Add Bill" else "Edit Bill") },
    text = {
      Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        MoneyField(value = amountText, onValueChange = { amountText = it }, label = "Amount")
        SimpleDropdown("Frequency", Frequency.entries.map { it to it.displayName }, frequency) { frequency = it }
        OutlinedTextField(value = nextDue, onValueChange = { nextDue = it }, label = { Text("Next Due Date (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        if (accounts.isNotEmpty()) {
          SimpleDropdown("Default Account", accounts.map { it.id to it.name }, accountId) { accountId = it }
        }
        if (expenseCats.isNotEmpty()) {
          SimpleDropdown("Category", expenseCats.map { it.id to it.name }, categoryId) { categoryId = it }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
      }
    },
    confirmButton = {
      Button(onClick = {
        val santim = MoneyMath.parseEtbToSantim(amountText)
        if (santim == null || santim <= 0L) error = "Enter a valid amount."
        else scope.launch {
          val res = onSave(existing?.id ?: 0L, name, santim, frequency, nextDue, accountId, categoryId)
          if (res is LedgerResult.Success) onDismiss() else if (res is LedgerResult.Error) error = res.message
        }
      }) { Text("Save") }
    },
    dismissButton = {
      Row {
        if (existing != null) {
          TextButton(onClick = { onDelete(existing); onDismiss() }, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text("Delete") }
        }
        TextButton(onClick = onDismiss) { Text("Cancel") }
      }
    },
  )
}

@Composable
fun MarkBillPaidDialog(
  bill: BillEntity,
  accounts: List<AccountEntity>,
  onPay: suspend (Long, Long, Long, Long, String?) -> LedgerResult<Long>,
  onDismiss: () -> Unit,
) {
  val scope = rememberCoroutineScope()
  var accountId by remember { mutableStateOf(bill.accountId ?: accounts.firstOrNull()?.id) }
  var amountText by remember { mutableStateOf(MoneyMath.santimToInputString(bill.amount)) }
  var feeText by remember { mutableStateOf("") }
  var ref by remember { mutableStateOf("") }
  var error by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Mark \"${bill.name}\" Paid") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Creates one Expense transaction and advances due date to ${RecurrenceCalculator.advanceDate(bill.nextDueDate, bill.frequency)}.", style = MaterialTheme.typography.bodySmall)
        if (accounts.isNotEmpty()) {
          SimpleDropdown("Paid From", accounts.map { it.id to it.name }, accountId) { accountId = it }
        } else {
          Text("Create an account first.", color = MaterialTheme.colorScheme.error)
        }
        MoneyField(value = amountText, onValueChange = { amountText = it }, label = "Amount")
        MoneyField(value = feeText, onValueChange = { feeText = it }, label = "Fee (optional)")
        OutlinedTextField(value = ref, onValueChange = { ref = it }, label = { Text("Reference (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
      }
    },
    confirmButton = {
      Button(onClick = {
        val acc = accountId
        val amt = MoneyMath.parseEtbToSantim(amountText)
        val fee = if (feeText.isBlank()) 0L else MoneyMath.parseEtbToSantim(feeText)
        when {
          acc == null -> error = "Add an account first."
          amt == null || amt <= 0L -> error = "Enter a valid amount."
          fee == null || fee < 0L -> error = "Enter a valid fee."
          else -> scope.launch {
            val res = onPay(bill.id, acc, amt, fee, ref.ifBlank { null })
            if (res is LedgerResult.Success) onDismiss() else if (res is LedgerResult.Error) error = res.message
          }
        }
      }) { Text("Confirm Paid") }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

@Composable
fun GoalEditorDialog(
  existing: SavingsGoalEntity?,
  onSave: suspend (Long, String, Long, String?) -> LedgerResult<Long>,
  onDelete: (SavingsGoalEntity) -> Unit,
  onDismiss: () -> Unit,
) {
  val scope = rememberCoroutineScope()
  var name by remember { mutableStateOf(existing?.name.orEmpty()) }
  var targetText by remember { mutableStateOf(existing?.let { MoneyMath.santimToInputString(it.targetAmount) }.orEmpty()) }
  var targetDate by remember { mutableStateOf(existing?.targetDate.orEmpty()) }
  var error by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(if (existing == null) "New Savings Goal" else "Edit Savings Goal") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Goal Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        MoneyField(value = targetText, onValueChange = { targetText = it }, label = "Target Amount")
        OutlinedTextField(value = targetDate, onValueChange = { targetDate = it }, label = { Text("Target Date (YYYY-MM-DD, optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
      }
    },
    confirmButton = {
      Button(onClick = {
        val target = MoneyMath.parseEtbToSantim(targetText)
        if (target == null || target <= 0L) error = "Enter a valid target."
        else scope.launch {
          val res = onSave(existing?.id ?: 0L, name, target, targetDate.ifBlank { null })
          if (res is LedgerResult.Success) onDismiss() else if (res is LedgerResult.Error) error = res.message
        }
      }) { Text("Save") }
    },
    dismissButton = {
      Row {
        if (existing != null) {
          TextButton(onClick = { onDelete(existing); onDismiss() }, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text("Delete") }
        }
        TextButton(onClick = onDismiss) { Text("Cancel") }
      }
    },
  )
}

@Composable
fun GoalContributionDialog(
  goal: SavingsGoalEntity,
  accounts: List<AccountEntity>,
  onContribute: suspend (Long, Long, String?, Long?, Long?, Long) -> LedgerResult<Long>,
  onDismiss: () -> Unit,
) {
  val scope = rememberCoroutineScope()
  var amountText by remember { mutableStateOf("") }
  var note by remember { mutableStateOf("") }
  var recordTransfer by remember { mutableStateOf(false) }
  var fromId by remember { mutableStateOf(accounts.firstOrNull()?.id) }
  var toId by remember { mutableStateOf(accounts.getOrNull(1)?.id) }
  var error by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Add to \"${goal.name}\"") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        MoneyField(value = amountText, onValueChange = { amountText = it }, label = "Amount")
        OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Note (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        if (accounts.size >= 2) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = recordTransfer, onCheckedChange = { recordTransfer = it })
            Text("Also transfer between accounts", style = MaterialTheme.typography.bodySmall)
          }
          if (recordTransfer) {
            SimpleDropdown("From", accounts.map { it.id to it.name }, fromId) { fromId = it }
            SimpleDropdown("To", accounts.filter { it.id != fromId }.map { it.id to it.name }, toId) { toId = it }
          }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
      }
    },
    confirmButton = {
      Button(onClick = {
        val amt = MoneyMath.parseEtbToSantim(amountText)
        if (amt == null || amt <= 0L) error = "Enter a valid amount."
        else scope.launch {
          val res =
            onContribute(
              goal.id,
              amt,
              note.ifBlank { null },
              if (recordTransfer) fromId else null,
              if (recordTransfer) toId else null,
              0L,
            )
          if (res is LedgerResult.Success) onDismiss() else if (res is LedgerResult.Error) error = res.message
        }
      }) { Text("Save") }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

@Composable
fun EqubEditorDialog(
  existing: EqubEntity?,
  accounts: List<AccountEntity>,
  onSave: suspend (Long, String, Long, Frequency, Int, String, Int, Long?) -> LedgerResult<Long>,
  onDelete: (EqubEntity) -> Unit,
  onDismiss: () -> Unit,
) {
  val scope = rememberCoroutineScope()
  var name by remember { mutableStateOf(existing?.name.orEmpty()) }
  var contribText by remember { mutableStateOf(existing?.let { MoneyMath.santimToInputString(it.contributionAmount) }.orEmpty()) }
  var frequency by remember { mutableStateOf(existing?.frequency ?: Frequency.MONTHLY) }
  var membersText by remember { mutableStateOf(existing?.members?.toString() ?: "10") }
  var startDate by remember { mutableStateOf(existing?.startDate ?: RecurrenceCalculator.todayIso()) }
  var myRoundText by remember { mutableStateOf(existing?.myPayoutRound?.toString() ?: "1") }
  var accountId by remember { mutableStateOf(existing?.defaultAccountId ?: accounts.firstOrNull()?.id) }
  var error by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(if (existing == null) "Add Equb" else "Edit Equb") },
    text = {
      Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Equb Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        MoneyField(value = contribText, onValueChange = { contribText = it }, label = "Contribution per round")
        SimpleDropdown("Frequency", listOf(Frequency.WEEKLY, Frequency.BIWEEKLY, Frequency.MONTHLY).map { it to it.displayName }, frequency) { frequency = it }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = membersText,
            onValueChange = { membersText = it.filter(Char::isDigit) },
            label = { Text("Members") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = myRoundText,
            onValueChange = { myRoundText = it.filter(Char::isDigit) },
            label = { Text("My Round") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f),
          )
        }
        OutlinedTextField(value = startDate, onValueChange = { startDate = it }, label = { Text("Start Date (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        if (accounts.isNotEmpty()) {
          SimpleDropdown("Default Account", accounts.map { it.id to it.name }, accountId) { accountId = it }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
      }
    },
    confirmButton = {
      Button(onClick = {
        val contrib = MoneyMath.parseEtbToSantim(contribText)
        val members = membersText.toIntOrNull()
        val myRound = myRoundText.toIntOrNull()
        when {
          contrib == null || contrib <= 0L -> error = "Enter a valid contribution."
          members == null || members < 2 -> error = "At least 2 members required."
          myRound == null || myRound !in 1..members -> error = "My round must be 1..$members."
          else -> scope.launch {
            val res = onSave(existing?.id ?: 0L, name, contrib, frequency, members, startDate, myRound, accountId)
            if (res is LedgerResult.Success) onDismiss() else if (res is LedgerResult.Error) error = res.message
          }
        }
      }) { Text("Save") }
    },
    dismissButton = {
      Row {
        if (existing != null) {
          TextButton(onClick = { onDelete(existing); onDismiss() }, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text("Delete") }
        }
        TextButton(onClick = onDismiss) { Text("Cancel") }
      }
    },
  )
}

@Composable
fun EqubPaymentDialog(
  equb: EqubEntity,
  roundNumber: Int,
  kind: EqubPaymentKind,
  accounts: List<AccountEntity>,
  onRecord: suspend (Long, Int, EqubPaymentKind, Long, Long, Long, String?) -> LedgerResult<Long>,
  onDismiss: () -> Unit,
) {
  val scope = rememberCoroutineScope()
  val defaultAmount =
    if (kind == EqubPaymentKind.CONTRIBUTION) equb.contributionAmount
    else equb.contributionAmount * equb.members
  var accountId by remember { mutableStateOf(equb.defaultAccountId ?: accounts.firstOrNull()?.id) }
  var amountText by remember { mutableStateOf(MoneyMath.santimToInputString(defaultAmount)) }
  var feeText by remember { mutableStateOf("") }
  var ref by remember { mutableStateOf("") }
  var error by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(if (kind == EqubPaymentKind.CONTRIBUTION) "Pay Round $roundNumber" else "Record Equb Payout")
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text =
            if (kind == EqubPaymentKind.CONTRIBUTION) "Counted as savings, not spending. Fees count under Fees."
            else "Adds to account balance. Not counted as income.",
          style = MaterialTheme.typography.bodySmall,
        )
        if (accounts.isNotEmpty()) {
          SimpleDropdown("Account", accounts.map { it.id to it.name }, accountId) { accountId = it }
        } else {
          Text("Add an account first.", color = MaterialTheme.colorScheme.error)
        }
        MoneyField(value = amountText, onValueChange = { amountText = it }, label = "Amount")
        MoneyField(value = feeText, onValueChange = { feeText = it }, label = "Fee (optional)")
        OutlinedTextField(value = ref, onValueChange = { ref = it }, label = { Text("Reference (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
      }
    },
    confirmButton = {
      Button(onClick = {
        val acc = accountId
        val amt = MoneyMath.parseEtbToSantim(amountText)
        val fee = if (feeText.isBlank()) 0L else MoneyMath.parseEtbToSantim(feeText)
        when {
          acc == null -> error = "Add an account first."
          amt == null || amt <= 0L -> error = "Enter a valid amount."
          fee == null || fee < 0L -> error = "Enter a valid fee."
          else -> scope.launch {
            val res = onRecord(equb.id, roundNumber, kind, acc, amt, fee, ref.ifBlank { null })
            if (res is LedgerResult.Success) onDismiss() else if (res is LedgerResult.Error) error = res.message
          }
        }
      }) { Text("Confirm") }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DebtEditorDialog(
  existing: DebtEntity?,
  accounts: List<AccountEntity>,
  onSave: suspend (Long, String, DebtDirection, Long, String?, String?, Long?, Boolean) -> LedgerResult<Long>,
  onDelete: (DebtEntity) -> Unit,
  onDismiss: () -> Unit,
) {
  val scope = rememberCoroutineScope()
  var person by remember { mutableStateOf(existing?.person.orEmpty()) }
  var direction by remember { mutableStateOf(existing?.direction ?: DebtDirection.LENT) }
  var amountText by remember { mutableStateOf(existing?.let { MoneyMath.santimToInputString(it.principalAmount) }.orEmpty()) }
  var dueDate by remember { mutableStateOf(existing?.dueDate.orEmpty()) }
  var note by remember { mutableStateOf(existing?.note.orEmpty()) }
  var createTx by remember { mutableStateOf(existing == null && accounts.isNotEmpty()) }
  var accountId by remember { mutableStateOf(accounts.firstOrNull()?.id) }
  var error by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(if (existing == null) "Add Debt" else "Edit Debt") },
    text = {
      Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (existing == null) {
          SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            DebtDirection.entries.forEachIndexed { idx, dir ->
              SegmentedButton(
                selected = direction == dir,
                onClick = { direction = dir },
                shape = SegmentedButtonDefaults.itemShape(idx, DebtDirection.entries.size),
                modifier = Modifier.heightIn(min = 48.dp),
              ) { Text(if (dir == DebtDirection.LENT) "I Lent" else "I Borrowed") }
            }
          }
        }
        OutlinedTextField(value = person, onValueChange = { person = it }, label = { Text("Person") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        if (existing == null) {
          MoneyField(value = amountText, onValueChange = { amountText = it }, label = "Principal Amount")
        }
        OutlinedTextField(value = dueDate, onValueChange = { dueDate = it }, label = { Text("Due Date (YYYY-MM-DD, optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Note (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        if (existing == null && accounts.isNotEmpty()) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = createTx, onCheckedChange = { createTx = it })
            Text("Also update account balance now", style = MaterialTheme.typography.bodySmall)
          }
          if (createTx) {
            SimpleDropdown("Account", accounts.map { it.id to it.name }, accountId) { accountId = it }
          }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
      }
    },
    confirmButton = {
      Button(onClick = {
        val amt = if (existing != null) existing.principalAmount else MoneyMath.parseEtbToSantim(amountText)
        if (amt == null || amt <= 0L) error = "Enter a valid amount."
        else scope.launch {
          val res = onSave(existing?.id ?: 0L, person, direction, amt, dueDate.ifBlank { null }, note.ifBlank { null }, accountId, createTx)
          if (res is LedgerResult.Success) onDismiss() else if (res is LedgerResult.Error) error = res.message
        }
      }) { Text("Save") }
    },
    dismissButton = {
      Row {
        if (existing != null) {
          TextButton(onClick = { onDelete(existing); onDismiss() }, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text("Delete") }
        }
        TextButton(onClick = onDismiss) { Text("Cancel") }
      }
    },
  )
}

@Composable
fun DebtRepaymentDialog(
  debt: DebtEntity,
  remainingSantim: Long,
  accounts: List<AccountEntity>,
  onRepay: suspend (Long, Long, Long, Long, String?, String?) -> LedgerResult<Long>,
  onDismiss: () -> Unit,
) {
  val scope = rememberCoroutineScope()
  var accountId by remember { mutableStateOf(accounts.firstOrNull()?.id) }
  var amountText by remember { mutableStateOf(MoneyMath.santimToInputString(remainingSantim)) }
  var feeText by remember { mutableStateOf("") }
  var note by remember { mutableStateOf("") }
  var ref by remember { mutableStateOf("") }
  var error by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Repayment: ${debt.person}") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Remaining: ${MoneyMath.formatEtb(remainingSantim)}. Changes balance without affecting income or spending.", style = MaterialTheme.typography.bodySmall)
        if (accounts.isNotEmpty()) {
          SimpleDropdown("Account", accounts.map { it.id to it.name }, accountId) { accountId = it }
        } else {
          Text("Add an account first.", color = MaterialTheme.colorScheme.error)
        }
        MoneyField(value = amountText, onValueChange = { amountText = it }, label = "Repayment Amount")
        MoneyField(value = feeText, onValueChange = { feeText = it }, label = "Fee (optional)")
        OutlinedTextField(value = ref, onValueChange = { ref = it }, label = { Text("Reference (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Note (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
      }
    },
    confirmButton = {
      Button(onClick = {
        val acc = accountId
        val amt = MoneyMath.parseEtbToSantim(amountText)
        val fee = if (feeText.isBlank()) 0L else MoneyMath.parseEtbToSantim(feeText)
        when {
          acc == null -> error = "Add an account first."
          amt == null || amt <= 0L -> error = "Enter a valid amount."
          fee == null || fee < 0L -> error = "Enter a valid fee."
          else -> scope.launch {
            val res = onRepay(debt.id, acc, amt, fee, note.ifBlank { null }, ref.ifBlank { null })
            if (res is LedgerResult.Success) onDismiss() else if (res is LedgerResult.Error) error = res.message
          }
        }
      }) { Text("Save Repayment") }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> SimpleDropdown(
  label: String,
  options: List<Pair<T, String>>,
  selected: T,
  onSelect: (T) -> Unit,
) {
  var expanded by remember { mutableStateOf(false) }
  val text = options.firstOrNull { it.first == selected }?.second ?: options.firstOrNull()?.second.orEmpty()
  ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
    OutlinedTextField(
      value = text,
      onValueChange = {},
      readOnly = true,
      label = { Text(label) },
      trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
      modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable),
    )
    ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
      options.forEach { (key, title) ->
        DropdownMenuItem(text = { Text(title) }, onClick = { onSelect(key); expanded = false })
      }
    }
  }
}
