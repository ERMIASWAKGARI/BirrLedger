package com.example.ui.screens.sms

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.AccountEntity
import com.example.data.local.entity.PendingSmsEntity
import com.example.data.repository.LedgerResult
import com.example.data.repository.SmsPlanLink
import com.example.domain.model.DebtDirection
import com.example.domain.model.DebtStatus
import com.example.domain.model.EqubPaymentKind
import com.example.domain.model.SmsDirection
import com.example.domain.money.MoneyMath
import com.example.ui.components.MoneyField
import com.example.ui.util.AppStrings
import com.example.ui.util.LocalAppLanguage
import com.example.ui.viewmodel.LedgerUiState
import kotlinx.coroutines.launch

private enum class PlanLinkTab(val label: String) {
  BILL("Bill"),
  GOAL("Goal"),
  EQUB("Equb"),
  DEBT("Debt"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LinkSmsToPlanDialog(
  pendingSms: PendingSmsEntity,
  uiState: LedgerUiState,
  onConfirm: suspend (
    pendingId: Long,
    link: SmsPlanLink,
    accountId: Long,
    amountSantim: Long,
    feeSantim: Long,
    occurredAt: Long,
    reference: String?,
    note: String?,
  ) -> LedgerResult<Long>,
  onDismiss: () -> Unit,
) {
  val lang = LocalAppLanguage.current
  val scope = rememberCoroutineScope()
  val accounts = uiState.activeAccounts.ifEmpty { uiState.accounts }
  val bills = uiState.activeBills
  val goals = uiState.activeGoals
  val equbs = uiState.activeEqubs
  val openDebts = remember(uiState.debts) { uiState.debts.filter { it.status == DebtStatus.OPEN } }

  val availableTabs =
    remember(bills, goals, equbs, openDebts) {
      buildList {
        if (bills.isNotEmpty()) add(PlanLinkTab.BILL)
        if (goals.isNotEmpty()) add(PlanLinkTab.GOAL)
        if (equbs.isNotEmpty()) add(PlanLinkTab.EQUB)
        if (openDebts.isNotEmpty()) add(PlanLinkTab.DEBT)
      }
    }

  var selectedTab by remember(availableTabs) {
    mutableStateOf(availableTabs.firstOrNull() ?: PlanLinkTab.BILL)
  }

  var selectedBillId by remember(bills) { mutableStateOf(bills.firstOrNull()?.id) }
  var selectedGoalId by remember(goals) { mutableStateOf(goals.firstOrNull()?.id) }
  var selectedEqubId by remember(equbs) { mutableStateOf(equbs.firstOrNull()?.id) }
  var equbKind by remember(pendingSms) {
    mutableStateOf(
      if (pendingSms.parsedDirection == SmsDirection.IN) EqubPaymentKind.PAYOUT
      else EqubPaymentKind.CONTRIBUTION
    )
  }

  val selectedEqub = equbs.firstOrNull { it.id == selectedEqubId }
  val unpaidEqubRounds =
    remember(selectedEqub, equbKind, uiState.equbPayments) {
      if (selectedEqub == null) emptyList()
      else {
        val paid =
          uiState.equbPayments
            .filter { it.equbId == selectedEqub.id && it.kind == equbKind }
            .map { it.roundNumber }
            .toSet()
        (1..selectedEqub.members).filter { it !in paid }
      }
    }
  var selectedRound by remember(selectedEqubId, equbKind, unpaidEqubRounds) {
    mutableIntStateOf(
      if (equbKind == EqubPaymentKind.PAYOUT && selectedEqub != null && selectedEqub.myPayoutRound in unpaidEqubRounds) {
        selectedEqub.myPayoutRound
      } else {
        unpaidEqubRounds.firstOrNull() ?: 1
      }
    )
  }

  var selectedDebtId by remember(openDebts) { mutableStateOf(openDebts.firstOrNull()?.id) }
  var selectedAccountId by remember(accounts, pendingSms) {
    mutableStateOf(pendingSms.suggestedAccountId ?: accounts.firstOrNull()?.id)
  }
  var amountText by remember(pendingSms) {
    mutableStateOf(pendingSms.parsedAmount?.let { MoneyMath.santimToInputString(it) }.orEmpty())
  }
  var feeText by remember(pendingSms) {
    mutableStateOf(pendingSms.parsedFee?.takeIf { it > 0L }?.let { MoneyMath.santimToInputString(it) }.orEmpty())
  }
  var referenceText by remember(pendingSms) { mutableStateOf(pendingSms.parsedReference.orEmpty()) }
  var noteText by remember(pendingSms) { mutableStateOf("From ${pendingSms.senderId}") }
  var errorText by remember { mutableStateOf<String?>(null) }
  var saving by remember { mutableStateOf(false) }

  AlertDialog(
    onDismissRequest = { if (!saving) onDismiss() },
    title = { Text(AppStrings.tr(lang, "Link SMS to Plan", "ኤስኤምኤስ ከዕቅድ ጋር አገናኝ", "SMS Karoora Waliin Walqabsiisi")) },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = AppStrings.tr(
              lang,
              "Creates 1 linked transaction from this SMS instead of a second entry.",
              "ሁለተኛ ምዝገባ ከመፍጠር ይልቅ ከዚህ ኤስኤምኤስ 1 የተገናኘ ግብይት ይፈጥራል።",
              "Galmee lammaffaa uumuu mannaa SMS kana irraa daldala 1 walqabate uuma.",
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(10.dp),
          )
        }

        // Plan type chips
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          availableTabs.forEach { tab ->
            val label = when (tab) {
              PlanLinkTab.BILL -> AppStrings.tr(lang, "Bill", "ሂሳብ", "Kaffaltii")
              PlanLinkTab.GOAL -> AppStrings.tr(lang, "Goal", "ግብ", "Galma")
              PlanLinkTab.EQUB -> AppStrings.tr(lang, "Equb", "እቁብ", "Iqqubii")
              PlanLinkTab.DEBT -> AppStrings.tr(lang, "Debt", "ብድር", "Liqii")
            }
            FilterChip(
              selected = selectedTab == tab,
              onClick = {
                selectedTab = tab
                errorText = null
              },
              label = { Text(label) },
              modifier = Modifier.heightIn(min = 48.dp).testTag("link_plan_tab_${tab.name.lowercase()}"),
            )
          }
        }

        when (selectedTab) {
          PlanLinkTab.BILL -> {
            SimpleOptionDropdown(
              label = AppStrings.tr(lang, "Bill", "ሂሳብ", "Kaffaltii"),
              options = bills,
              selected = bills.firstOrNull { it.id == selectedBillId },
              optionLabel = { "${it.name} · ${MoneyMath.formatEtb(it.amount, includeCurrency = false)}" },
              onSelect = { selectedBillId = it.id },
            )
          }
          PlanLinkTab.GOAL -> {
            SimpleOptionDropdown(
              label = AppStrings.tr(lang, "Savings Goal", "የቁጠባ ግብ", "Galma Qusannaa"),
              options = goals,
              selected = goals.firstOrNull { it.id == selectedGoalId },
              optionLabel = { it.name },
              onSelect = { selectedGoalId = it.id },
            )
            Text(
              text = AppStrings.tr(
                lang,
                "Deducted from the selected account as a transfer without counting as spending or income.",
                "እንደ ወጪ ወይም ገቢ ሳይቆጠር ከተመረጠው ሂሳብ እንደ ዝውውር ይቀነሳል።",
                "Akka baasii ykn galiitti osoo hin lakkaa'amin herrega filatame irraa akka dabarsaatti hir'ifama.",
              ),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          PlanLinkTab.EQUB -> {
            SimpleOptionDropdown(
              label = AppStrings.tr(lang, "Equb Circle", "የእቁብ ክብ", "Garee Iqqubii"),
              options = equbs,
              selected = selectedEqub,
              optionLabel = { it.name },
              onSelect = { selectedEqubId = it.id },
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              FilterChip(
                selected = equbKind == EqubPaymentKind.CONTRIBUTION,
                onClick = { equbKind = EqubPaymentKind.CONTRIBUTION },
                label = { Text(AppStrings.tr(lang, "Contribution", "አስተዋጽኦ", "Gumaacha")) },
                modifier = Modifier.heightIn(min = 48.dp),
              )
              FilterChip(
                selected = equbKind == EqubPaymentKind.PAYOUT,
                onClick = { equbKind = EqubPaymentKind.PAYOUT },
                label = { Text(AppStrings.tr(lang, "Payout", "እጣ", "Kaffaltii")) },
                modifier = Modifier.heightIn(min = 48.dp),
              )
            }
            if (unpaidEqubRounds.isEmpty()) {
              Text(
                text = AppStrings.tr(
                  lang,
                  "All ${equbKind.name.lowercase()} rounds are already recorded for this Equb.",
                  "የዚህ እቁብ ሁሉም ዙሮች ቀደም ብለው ተመዝግበዋል።",
                  "Marsaan iqqubii kanaa hundi duraan galmaa'aniiru.",
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
              )
            } else {
              SimpleOptionDropdown(
                label = AppStrings.tr(lang, "Round", "ዙር", "Marsaa"),
                options = unpaidEqubRounds,
                selected = selectedRound.takeIf { it in unpaidEqubRounds } ?: unpaidEqubRounds.first(),
                optionLabel = { r ->
                  val suffix = if (selectedEqub?.myPayoutRound == r) AppStrings.tr(lang, " (My payout round)", " (የእኔ ዙር)", " (Marsaa koo)") else ""
                  "${AppStrings.tr(lang, "Round", "ዙር", "Marsaa")} $r$suffix"
                },
                onSelect = { selectedRound = it },
              )
            }
          }
          PlanLinkTab.DEBT -> {
            SimpleOptionDropdown(
              label = AppStrings.tr(lang, "Open Debt", "ክፍት ብድር", "Liqii Banaa"),
              options = openDebts,
              selected = openDebts.firstOrNull { it.id == selectedDebtId },
              optionLabel = { debt ->
                val dirLabel =
                  if (debt.direction == DebtDirection.LENT) AppStrings.tr(lang, "Lent to", "የተሰጠ ለ", "Kan liqeessameef")
                  else AppStrings.tr(lang, "Borrowed from", "የተወሰደ ከ", "Kan liqeeffame irraa")
                "$dirLabel ${debt.person}"
              },
              onSelect = { selectedDebtId = it.id },
            )
          }
        }

        SimpleOptionDropdown<AccountEntity>(
          label = AppStrings.account(lang),
          options = accounts,
          selected = accounts.firstOrNull { it.id == selectedAccountId },
          optionLabel = { it.name },
          onSelect = { selectedAccountId = it.id },
        )

        MoneyField(
          value = amountText,
          onValueChange = {
            amountText = it
            errorText = null
          },
          label = AppStrings.amount(lang),
          testTag = "link_plan_amount_input",
        )
        MoneyField(
          value = feeText,
          onValueChange = {
            feeText = it
            errorText = null
          },
          label = AppStrings.feeOptional(lang),
          testTag = "link_plan_fee_input",
        )
        OutlinedTextField(
          value = referenceText,
          onValueChange = { referenceText = it },
          label = { Text(AppStrings.refOptional(lang)) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
          value = noteText,
          onValueChange = { noteText = it },
          label = { Text(AppStrings.noteOptional(lang)) },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )

        errorText?.let {
          Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
      }
    },
    confirmButton = {
      Button(
        enabled = !saving,
        onClick = {
          val accId = selectedAccountId
          val amount = MoneyMath.parseEtbToSantim(amountText)
          val fee = if (feeText.isBlank()) 0L else MoneyMath.parseEtbToSantim(feeText)
          val link: SmsPlanLink? =
            when (selectedTab) {
              PlanLinkTab.BILL -> selectedBillId?.let { SmsPlanLink.Bill(it) }
              PlanLinkTab.GOAL -> selectedGoalId?.let { SmsPlanLink.SavingsGoal(it) }
              PlanLinkTab.EQUB -> {
                val eqId = selectedEqubId
                if (eqId != null && unpaidEqubRounds.isNotEmpty()) {
                  SmsPlanLink.EqubRound(eqId, selectedRound, equbKind)
                } else null
              }
              PlanLinkTab.DEBT -> selectedDebtId?.let { SmsPlanLink.DebtRepayment(it) }
            }

          when {
            accId == null -> errorText = AppStrings.tr(lang, "Select an account.", "ሂሳብ ይምረጡ።", "Herrega filadhu.")
            link == null -> errorText = AppStrings.tr(lang, "Select a valid plan item to link.", "ለማገናኘት ትክክለኛ የዕቅድ ንጥል ይምረጡ።", "Qabxii karooraa sirrii filadhu.")
            amount == null || amount <= 0L -> errorText = AppStrings.tr(lang, "Enter a valid amount greater than 0.", "ከ0 የሚበልጥ ትክክለኛ መጠን ያስገቡ።", "Hanga sirrii 0 ol ta'e galchi.")
            fee == null || fee < 0L -> errorText = AppStrings.tr(lang, "Enter a valid fee or leave blank.", "ትክክለኛ ክፍያ ያስገቡ ወይም ባዶ ይተዉ።", "Kaffaltii sirrii galchi ykn duwwaa dhiisi.")
            else -> {
              saving = true
              scope.launch {
                val res =
                  onConfirm(
                    pendingSms.id,
                    link,
                    accId,
                    amount,
                    fee,
                    pendingSms.receivedAt,
                    referenceText.ifBlank { null },
                    noteText.ifBlank { null },
                  )
                saving = false
                when (res) {
                  is LedgerResult.Success -> onDismiss()
                  is LedgerResult.Error -> errorText = res.message
                }
              }
            }
          }
        },
        modifier = Modifier.heightIn(min = 48.dp).testTag("link_plan_confirm_button"),
      ) {
        Text(AppStrings.tr(lang, "Confirm & Link", "አረጋግጥ እና አገናኝ", "Mirkaneessi & Walqabsiisi"))
      }
    },
    dismissButton = {
      TextButton(
        enabled = !saving,
        onClick = onDismiss,
        modifier = Modifier.heightIn(min = 48.dp),
      ) {
        Text(AppStrings.cancel(lang))
      }
    },
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> SimpleOptionDropdown(
  label: String,
  options: List<T>,
  selected: T?,
  optionLabel: (T) -> String,
  onSelect: (T) -> Unit,
) {
  val lang = LocalAppLanguage.current
  var expanded by remember { mutableStateOf(false) }
  ExposedDropdownMenuBox(
    expanded = expanded,
    onExpandedChange = { if (options.isNotEmpty()) expanded = !expanded },
  ) {
    OutlinedTextField(
      value = selected?.let(optionLabel) ?: AppStrings.tr(lang, "None available", "ምንም የለም", "Homtuu hin jiru"),
      onValueChange = {},
      readOnly = true,
      label = { Text(label) },
      trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
      modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable),
    )
    ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
      options.forEach { item ->
        DropdownMenuItem(
          text = { Text(optionLabel(item)) },
          onClick = {
            onSelect(item)
            expanded = false
          },
        )
      }
    }
  }
}
