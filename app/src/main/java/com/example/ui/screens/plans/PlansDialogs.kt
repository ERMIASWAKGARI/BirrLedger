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
import com.example.ui.util.AppStrings
import com.example.ui.util.LocalAppLanguage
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
  val lang = LocalAppLanguage.current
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
    title = {
      Text(
        if (existing == null) AppStrings.tr(lang, "Add Bill", "ሂሳብ ጨምር", "Kaffaltii Dabali")
        else AppStrings.tr(lang, "Edit Bill", "ሂሳብ አርትዕ", "Kaffaltii Gulaali")
      )
    },
    text = {
      Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(AppStrings.name(lang)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        MoneyField(value = amountText, onValueChange = { amountText = it }, label = AppStrings.amount(lang))
        SimpleDropdown(AppStrings.tr(lang, "Frequency", "ድግግሞሽ", "Irra-deebii"), Frequency.entries.map { it to AppStrings.frequency(it, lang) }, frequency) { frequency = it }
        OutlinedTextField(
          value = nextDue,
          onValueChange = { nextDue = it },
          label = { Text(AppStrings.tr(lang, "Next Due Date (YYYY-MM-DD)", "ቀጣይ መክፈያ ቀን (YYYY-MM-DD)", "Guyyaa Itti Aanu (YYYY-MM-DD)")) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        if (accounts.isNotEmpty()) {
          SimpleDropdown(AppStrings.tr(lang, "Default Account", "ነባሪ ሂሳብ", "Herrega Durtoo"), accounts.map { it.id to it.name }, accountId) { accountId = it }
        }
        if (expenseCats.isNotEmpty()) {
          SimpleDropdown(AppStrings.category(lang), expenseCats.map { it.id to it.name }, categoryId) { categoryId = it }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
      }
    },
    confirmButton = {
      Button(onClick = {
        val santim = MoneyMath.parseEtbToSantim(amountText)
        if (santim == null || santim <= 0L) error = AppStrings.tr(lang, "Enter a valid amount.", "ትክክለኛ መጠን ያስገቡ።", "Hanga sirrii galchi.")
        else scope.launch {
          val res = onSave(existing?.id ?: 0L, name, santim, frequency, nextDue, accountId, categoryId)
          if (res is LedgerResult.Success) onDismiss() else if (res is LedgerResult.Error) error = res.message
        }
      }) { Text(AppStrings.save(lang)) }
    },
    dismissButton = {
      Row {
        if (existing != null) {
          TextButton(onClick = { onDelete(existing); onDismiss() }, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text(AppStrings.delete(lang)) }
        }
        TextButton(onClick = onDismiss) { Text(AppStrings.cancel(lang)) }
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
  val lang = LocalAppLanguage.current
  val scope = rememberCoroutineScope()
  var accountId by remember { mutableStateOf(bill.accountId ?: accounts.firstOrNull()?.id) }
  var amountText by remember { mutableStateOf(MoneyMath.santimToInputString(bill.amount)) }
  var feeText by remember { mutableStateOf("") }
  var ref by remember { mutableStateOf("") }
  var error by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(AppStrings.tr(lang, "Mark \"${bill.name}\" Paid", "\"${bill.name}\" ተከፍሏል", "\"${bill.name}\" Kaffalame")) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val nextDate = RecurrenceCalculator.advanceDate(bill.nextDueDate, bill.frequency)
        Text(
          AppStrings.tr(
            lang,
            "Creates one Expense transaction and advances due date to $nextDate.",
            "አንድ የወጪ ግብይት ይመዘግባል እና የመክፈያ ቀኑን ወደ $nextDate ያስተላልፋል።",
            "Baasii tokko galmeessee guyyaa kaffaltii gara $nextDate tti dabarsa.",
          ),
          style = MaterialTheme.typography.bodySmall,
        )
        if (accounts.isNotEmpty()) {
          SimpleDropdown(AppStrings.tr(lang, "Paid From", "የተከፈለው ከ", "Irraa Kaffalame"), accounts.map { it.id to it.name }, accountId) { accountId = it }
        } else {
          Text(AppStrings.tr(lang, "Create an account first.", "መጀመሪያ ሂሳብ ይፍጠሩ።", "Dura herrega uumi."), color = MaterialTheme.colorScheme.error)
        }
        MoneyField(value = amountText, onValueChange = { amountText = it }, label = AppStrings.amount(lang))
        MoneyField(value = feeText, onValueChange = { feeText = it }, label = AppStrings.feeOptional(lang))
        OutlinedTextField(value = ref, onValueChange = { ref = it }, label = { Text(AppStrings.refOptional(lang)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
      }
    },
    confirmButton = {
      Button(onClick = {
        val acc = accountId
        val amt = MoneyMath.parseEtbToSantim(amountText)
        val fee = if (feeText.isBlank()) 0L else MoneyMath.parseEtbToSantim(feeText)
        when {
          acc == null -> error = AppStrings.tr(lang, "Add an account first.", "መጀመሪያ ሂሳብ ይጨምሩ።", "Dura herrega dabali.")
          amt == null || amt <= 0L -> error = AppStrings.tr(lang, "Enter a valid amount.", "ትክክለኛ መጠን ያስገቡ።", "Hanga sirrii galchi.")
          fee == null || fee < 0L -> error = AppStrings.tr(lang, "Enter a valid fee.", "ትክክለኛ ክፍያ ያስገቡ።", "Kaffaltii sirrii galchi.")
          else -> scope.launch {
            val res = onPay(bill.id, acc, amt, fee, ref.ifBlank { null })
            if (res is LedgerResult.Success) onDismiss() else if (res is LedgerResult.Error) error = res.message
          }
        }
      }) { Text(AppStrings.tr(lang, "Confirm Paid", "ክፍያ አረጋግጥ", "Kaffaltii Mirkaneessi")) }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text(AppStrings.cancel(lang)) } },
  )
}

@Composable
fun GoalEditorDialog(
  existing: SavingsGoalEntity?,
  onSave: suspend (Long, String, Long, String?) -> LedgerResult<Long>,
  onDelete: (SavingsGoalEntity) -> Unit,
  onDismiss: () -> Unit,
) {
  val lang = LocalAppLanguage.current
  val scope = rememberCoroutineScope()
  var name by remember { mutableStateOf(existing?.name.orEmpty()) }
  var targetText by remember { mutableStateOf(existing?.let { MoneyMath.santimToInputString(it.targetAmount) }.orEmpty()) }
  var targetDate by remember { mutableStateOf(existing?.targetDate.orEmpty()) }
  var error by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        if (existing == null) AppStrings.tr(lang, "New Savings Goal", "አዲስ የቁጠባ ግብ", "Galma Qusannaa Haaraa")
        else AppStrings.tr(lang, "Edit Savings Goal", "የቁጠባ ግብ አርትዕ", "Galma Qusannaa Gulaali")
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(AppStrings.tr(lang, "Goal Name", "የግብ ስም", "Maqaa Galmaa")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        MoneyField(value = targetText, onValueChange = { targetText = it }, label = AppStrings.tr(lang, "Target Amount", "ዒላማ መጠን", "Hanga Galmaa"))
        OutlinedTextField(
          value = targetDate,
          onValueChange = { targetDate = it },
          label = { Text(AppStrings.tr(lang, "Target Date (YYYY-MM-DD, optional)", "ዒላማ ቀን (YYYY-MM-DD, አማራጭ)", "Guyyaa Galmaa (YYYY-MM-DD, filannoo)")) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
      }
    },
    confirmButton = {
      Button(onClick = {
        val target = MoneyMath.parseEtbToSantim(targetText)
        if (target == null || target <= 0L) error = AppStrings.tr(lang, "Enter a valid target.", "ትክክለኛ ዒላማ ያስገቡ።", "Galma sirrii galchi.")
        else scope.launch {
          val res = onSave(existing?.id ?: 0L, name, target, targetDate.ifBlank { null })
          if (res is LedgerResult.Success) onDismiss() else if (res is LedgerResult.Error) error = res.message
        }
      }) { Text(AppStrings.save(lang)) }
    },
    dismissButton = {
      Row {
        if (existing != null) {
          TextButton(onClick = { onDelete(existing); onDismiss() }, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text(AppStrings.delete(lang)) }
        }
        TextButton(onClick = onDismiss) { Text(AppStrings.cancel(lang)) }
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
  val lang = LocalAppLanguage.current
  val scope = rememberCoroutineScope()
  var amountText by remember { mutableStateOf("") }
  var note by remember { mutableStateOf("") }
  var recordTransfer by remember { mutableStateOf(false) }
  var fromId by remember { mutableStateOf(accounts.firstOrNull()?.id) }
  var toId by remember { mutableStateOf(accounts.getOrNull(1)?.id) }
  var error by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(AppStrings.tr(lang, "Add to \"${goal.name}\"", "ወደ \"${goal.name}\" ጨምር", "Gara \"${goal.name}\" Dabali")) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        MoneyField(value = amountText, onValueChange = { amountText = it }, label = AppStrings.amount(lang))
        OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text(AppStrings.noteOptional(lang)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        if (accounts.size >= 2) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = recordTransfer, onCheckedChange = { recordTransfer = it })
            Text(AppStrings.tr(lang, "Also transfer between accounts", "በሂሳቦች መካከልም አስተላልፍ", "Herregota gidduuttis dabarsi"), style = MaterialTheme.typography.bodySmall)
          }
          if (recordTransfer) {
            SimpleDropdown(AppStrings.tr(lang, "From", "ከ", "Irraa"), accounts.map { it.id to it.name }, fromId) { fromId = it }
            SimpleDropdown(AppStrings.tr(lang, "To", "ወደ", "Gara"), accounts.filter { it.id != fromId }.map { it.id to it.name }, toId) { toId = it }
          }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
      }
    },
    confirmButton = {
      Button(onClick = {
        val amt = MoneyMath.parseEtbToSantim(amountText)
        if (amt == null || amt <= 0L) error = AppStrings.tr(lang, "Enter a valid amount.", "ትክክለኛ መጠን ያስገቡ።", "Hanga sirrii galchi.")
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
      }) { Text(AppStrings.save(lang)) }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text(AppStrings.cancel(lang)) } },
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
  val lang = LocalAppLanguage.current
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
    title = {
      Text(
        if (existing == null) AppStrings.tr(lang, "Add Equb", "እቁብ ጨምር", "Iqqubii Dabali")
        else AppStrings.tr(lang, "Edit Equb", "እቁብ አርትዕ", "Iqqubii Gulaali")
      )
    },
    text = {
      Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(AppStrings.tr(lang, "Equb Name", "የእቁብ ስም", "Maqaa Iqqubii")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        MoneyField(value = contribText, onValueChange = { contribText = it }, label = AppStrings.tr(lang, "Contribution per round", "በአንድ ዙር የሚከፈል", "Gumaacha marsaa tokkoo"))
        SimpleDropdown(
          AppStrings.tr(lang, "Frequency", "ድግግሞሽ", "Irra-deebii"),
          listOf(Frequency.WEEKLY, Frequency.BIWEEKLY, Frequency.MONTHLY).map { it to AppStrings.frequency(it, lang) },
          frequency,
        ) { frequency = it }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = membersText,
            onValueChange = { membersText = it.filter(Char::isDigit) },
            label = { Text(AppStrings.tr(lang, "Members", "አባላት", "Miseensota")) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f),
          )
          OutlinedTextField(
            value = myRoundText,
            onValueChange = { myRoundText = it.filter(Char::isDigit) },
            label = { Text(AppStrings.tr(lang, "My Round", "የእኔ ዙር", "Marsaa Koo")) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.weight(1f),
          )
        }
        OutlinedTextField(
          value = startDate,
          onValueChange = { startDate = it },
          label = { Text(AppStrings.tr(lang, "Start Date (YYYY-MM-DD)", "መጀመሪያ ቀን (YYYY-MM-DD)", "Guyyaa Jalqabaa (YYYY-MM-DD)")) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        if (accounts.isNotEmpty()) {
          SimpleDropdown(AppStrings.tr(lang, "Default Account", "ነባሪ ሂሳብ", "Herrega Durtoo"), accounts.map { it.id to it.name }, accountId) { accountId = it }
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
          contrib == null || contrib <= 0L -> error = AppStrings.tr(lang, "Enter a valid contribution.", "ትክክለኛ መጠን ያስገቡ።", "Gumaacha sirrii galchi.")
          members == null || members < 2 -> error = AppStrings.tr(lang, "At least 2 members required.", "ቢያንስ 2 አባላት ያስፈልጋሉ።", "Yoo xiqqaate miseensonni 2 barbaachisu.")
          myRound == null || myRound !in 1..members -> error = AppStrings.tr(lang, "My round must be 1..$members.", "የእኔ ዙር ከ1..$members መሆን አለበት።", "Marsaan koo 1..$members ta'uu qaba.")
          else -> scope.launch {
            val res = onSave(existing?.id ?: 0L, name, contrib, frequency, members, startDate, myRound, accountId)
            if (res is LedgerResult.Success) onDismiss() else if (res is LedgerResult.Error) error = res.message
          }
        }
      }) { Text(AppStrings.save(lang)) }
    },
    dismissButton = {
      Row {
        if (existing != null) {
          TextButton(onClick = { onDelete(existing); onDismiss() }, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text(AppStrings.delete(lang)) }
        }
        TextButton(onClick = onDismiss) { Text(AppStrings.cancel(lang)) }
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
  val lang = LocalAppLanguage.current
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
      Text(
        if (kind == EqubPaymentKind.CONTRIBUTION) AppStrings.tr(lang, "Pay Round $roundNumber", "ዙር $roundNumber ክፈል", "Marsaa $roundNumber Kaffali")
        else AppStrings.tr(lang, "Record Equb Payout", "የእቁብ እጣ መዝግብ", "Kaffaltii Iqqubii Galmeessi")
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text =
            if (kind == EqubPaymentKind.CONTRIBUTION) {
              AppStrings.tr(lang, "Counted as savings, not spending. Fees count under Fees.", "እንደ ቁጠባ ይቆጠራል፣ እንደ ወጪ አይደለም። ክፍያዎች በክፍያዎች ምድብ ይመዘገባሉ።", "Akka qusannaatti malee akka baasiitti hin lakkaa'amu. Kaffaltiin gara Kaffaltii gala.")
            } else {
              AppStrings.tr(lang, "Adds to account balance. Not counted as income.", "ወደ ሂሳብ ቀሪ ይጨመራል። እንደ ገቢ አይቆጠርም።", "Haftee herregaatti dabalama. Akka galiitti hin lakkaa'amu.")
            },
          style = MaterialTheme.typography.bodySmall,
        )
        if (accounts.isNotEmpty()) {
          SimpleDropdown(AppStrings.account(lang), accounts.map { it.id to it.name }, accountId) { accountId = it }
        } else {
          Text(AppStrings.tr(lang, "Add an account first.", "መጀመሪያ ሂሳብ ይጨምሩ።", "Dura herrega dabali."), color = MaterialTheme.colorScheme.error)
        }
        MoneyField(value = amountText, onValueChange = { amountText = it }, label = AppStrings.amount(lang))
        MoneyField(value = feeText, onValueChange = { feeText = it }, label = AppStrings.feeOptional(lang))
        OutlinedTextField(value = ref, onValueChange = { ref = it }, label = { Text(AppStrings.refOptional(lang)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
      }
    },
    confirmButton = {
      Button(onClick = {
        val acc = accountId
        val amt = MoneyMath.parseEtbToSantim(amountText)
        val fee = if (feeText.isBlank()) 0L else MoneyMath.parseEtbToSantim(feeText)
        when {
          acc == null -> error = AppStrings.tr(lang, "Add an account first.", "መጀመሪያ ሂሳብ ይጨምሩ።", "Dura herrega dabali.")
          amt == null || amt <= 0L -> error = AppStrings.tr(lang, "Enter a valid amount.", "ትክክለኛ መጠን ያስገቡ።", "Hanga sirrii galchi.")
          fee == null || fee < 0L -> error = AppStrings.tr(lang, "Enter a valid fee.", "ትክክለኛ ክፍያ ያስገቡ።", "Kaffaltii sirrii galchi.")
          else -> scope.launch {
            val res = onRecord(equb.id, roundNumber, kind, acc, amt, fee, ref.ifBlank { null })
            if (res is LedgerResult.Success) onDismiss() else if (res is LedgerResult.Error) error = res.message
          }
        }
      }) { Text(AppStrings.confirm(lang)) }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text(AppStrings.cancel(lang)) } },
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
  val lang = LocalAppLanguage.current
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
    title = {
      Text(
        if (existing == null) AppStrings.tr(lang, "Add Debt", "ብድር ጨምር", "Liqii Dabali")
        else AppStrings.tr(lang, "Edit Debt", "ብድር አርትዕ", "Liqii Gulaali")
      )
    },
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
              ) {
                Text(
                  if (dir == DebtDirection.LENT) AppStrings.tr(lang, "I Lent", "ሰጥቻለሁ", "Liqeesseera")
                  else AppStrings.tr(lang, "I Borrowed", "ተበድሬያለሁ", "Liqeeffadheera"),
                  maxLines = 1,
                )
              }
            }
          }
        }
        OutlinedTextField(value = person, onValueChange = { person = it }, label = { Text(AppStrings.tr(lang, "Person", "ሰው", "Nama")) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        if (existing == null) {
          MoneyField(value = amountText, onValueChange = { amountText = it }, label = AppStrings.tr(lang, "Principal Amount", "ዋና መጠን", "Hanga Liqii"))
        }
        OutlinedTextField(
          value = dueDate,
          onValueChange = { dueDate = it },
          label = { Text(AppStrings.tr(lang, "Due Date (YYYY-MM-DD, optional)", "መክፈያ ቀን (YYYY-MM-DD, አማራጭ)", "Guyyaa Kaffaltii (YYYY-MM-DD, filannoo)")) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text(AppStrings.noteOptional(lang)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        if (existing == null && accounts.isNotEmpty()) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = createTx, onCheckedChange = { createTx = it })
            Text(AppStrings.tr(lang, "Also update account balance now", "የሂሳብ ቀሪውንም አሁን አዘምን", "Haftee herregaas amma haaromsi"), style = MaterialTheme.typography.bodySmall)
          }
          if (createTx) {
            SimpleDropdown(AppStrings.account(lang), accounts.map { it.id to it.name }, accountId) { accountId = it }
          }
        }
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
      }
    },
    confirmButton = {
      Button(onClick = {
        val amt = if (existing != null) existing.principalAmount else MoneyMath.parseEtbToSantim(amountText)
        if (amt == null || amt <= 0L) error = AppStrings.tr(lang, "Enter a valid amount.", "ትክክለኛ መጠን ያስገቡ።", "Hanga sirrii galchi.")
        else scope.launch {
          val res = onSave(existing?.id ?: 0L, person, direction, amt, dueDate.ifBlank { null }, note.ifBlank { null }, accountId, createTx)
          if (res is LedgerResult.Success) onDismiss() else if (res is LedgerResult.Error) error = res.message
        }
      }) { Text(AppStrings.save(lang)) }
    },
    dismissButton = {
      Row {
        if (existing != null) {
          TextButton(onClick = { onDelete(existing); onDismiss() }, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) { Text(AppStrings.delete(lang)) }
        }
        TextButton(onClick = onDismiss) { Text(AppStrings.cancel(lang)) }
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
  val lang = LocalAppLanguage.current
  val scope = rememberCoroutineScope()
  var accountId by remember { mutableStateOf(accounts.firstOrNull()?.id) }
  var amountText by remember { mutableStateOf(MoneyMath.santimToInputString(remainingSantim)) }
  var feeText by remember { mutableStateOf("") }
  var note by remember { mutableStateOf("") }
  var ref by remember { mutableStateOf("") }
  var error by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(AppStrings.tr(lang, "Repayment: ${debt.person}", "ብድር ክፍያ: ${debt.person}", "Kaffaltii Liqii: ${debt.person}")) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          AppStrings.tr(
            lang,
            "Remaining: ${MoneyMath.formatEtb(remainingSantim)}. Changes balance without affecting income or spending.",
            "የቀረ: ${MoneyMath.formatEtb(remainingSantim)}። ገቢ ወይም ወጪን ሳይነካ ቀሪውን ያዘምናል።",
            "Kan hafe: ${MoneyMath.formatEtb(remainingSantim)}. Galii ykn baasii osoo hin tuqin haftee jijjiira.",
          ),
          style = MaterialTheme.typography.bodySmall,
        )
        if (accounts.isNotEmpty()) {
          SimpleDropdown(AppStrings.account(lang), accounts.map { it.id to it.name }, accountId) { accountId = it }
        } else {
          Text(AppStrings.tr(lang, "Add an account first.", "መጀመሪያ ሂሳብ ይጨምሩ።", "Dura herrega dabali."), color = MaterialTheme.colorScheme.error)
        }
        MoneyField(value = amountText, onValueChange = { amountText = it }, label = AppStrings.tr(lang, "Repayment Amount", "የክፍያ መጠን", "Hanga Kaffaltii"))
        MoneyField(value = feeText, onValueChange = { feeText = it }, label = AppStrings.feeOptional(lang))
        OutlinedTextField(value = ref, onValueChange = { ref = it }, label = { Text(AppStrings.refOptional(lang)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text(AppStrings.noteOptional(lang)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
      }
    },
    confirmButton = {
      Button(onClick = {
        val acc = accountId
        val amt = MoneyMath.parseEtbToSantim(amountText)
        val fee = if (feeText.isBlank()) 0L else MoneyMath.parseEtbToSantim(feeText)
        when {
          acc == null -> error = AppStrings.tr(lang, "Add an account first.", "መጀመሪያ ሂሳብ ይጨምሩ።", "Dura herrega dabali.")
          amt == null || amt <= 0L -> error = AppStrings.tr(lang, "Enter a valid amount.", "ትክክለኛ መጠን ያስገቡ።", "Hanga sirrii galchi.")
          fee == null || fee < 0L -> error = AppStrings.tr(lang, "Enter a valid fee.", "ትክክለኛ ክፍያ ያስገቡ።", "Kaffaltii sirrii galchi.")
          else -> scope.launch {
            val res = onRepay(debt.id, acc, amt, fee, note.ifBlank { null }, ref.ifBlank { null })
            if (res is LedgerResult.Success) onDismiss() else if (res is LedgerResult.Error) error = res.message
          }
        }
      }) { Text(AppStrings.tr(lang, "Save Repayment", "ክፍያ አስቀምጥ", "Kaffaltii Olkaa'i")) }
    },
    dismissButton = { TextButton(onClick = onDismiss) { Text(AppStrings.cancel(lang)) } },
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
