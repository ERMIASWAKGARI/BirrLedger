package com.example.ui.screens.plans

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.BillEntity
import com.example.data.local.entity.DebtEntity
import com.example.data.local.entity.EqubEntity
import com.example.data.local.entity.SavingsGoalEntity
import com.example.data.repository.LedgerResult
import com.example.domain.model.DebtDirection
import com.example.domain.model.DebtStatus
import com.example.domain.model.EqubPaymentKind
import com.example.domain.model.Frequency
import com.example.domain.money.MoneyMath
import com.example.domain.schedule.RecurrenceCalculator
import com.example.ui.components.EmptyStateView
import com.example.ui.components.LedgerProgressBar
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.viewmodel.LedgerUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlansScreen(
  uiState: LedgerUiState,
  onSaveBill: suspend (Long, String, Long, Frequency, String, Long?, Long?) -> LedgerResult<Long>,
  onDeleteBill: (BillEntity) -> Unit,
  onMarkBillPaid: suspend (Long, Long, Long, Long, String?) -> LedgerResult<Long>,
  onSaveGoal: suspend (Long, String, Long, String?) -> LedgerResult<Long>,
  onDeleteGoal: (SavingsGoalEntity) -> Unit,
  onAddGoalContribution: suspend (Long, Long, String?, Long?, Long?, Long) -> LedgerResult<Long>,
  onSaveEqub: suspend (Long, String, Long, Frequency, Int, String, Int, Long?) -> LedgerResult<Long>,
  onDeleteEqub: (EqubEntity) -> Unit,
  onRecordEqubPayment: suspend (Long, Int, EqubPaymentKind, Long, Long, Long, String?) -> LedgerResult<Long>,
  onSaveDebt: suspend (Long, String, DebtDirection, Long, String?, String?, Long?, Boolean) -> LedgerResult<Long>,
  onDeleteDebt: (DebtEntity) -> Unit,
  onRecordDebtRepayment: suspend (Long, Long, Long, Long, String?, String?) -> LedgerResult<Long>,
  modifier: Modifier = Modifier,
) {
  val tabs = remember { listOf("Bills", "Goals", "Equb", "Debts") }
  var selectedTab by remember { mutableIntStateOf(0) }
  val ledgerColors = LocalLedgerColors.current

  var billEditor by remember { mutableStateOf<Pair<Boolean, BillEntity?>?>(null) }
  var payBillTarget by remember { mutableStateOf<BillEntity?>(null) }
  var goalEditor by remember { mutableStateOf<Pair<Boolean, SavingsGoalEntity?>?>(null) }
  var contributeGoalTarget by remember { mutableStateOf<SavingsGoalEntity?>(null) }
  var equbEditor by remember { mutableStateOf<Pair<Boolean, EqubEntity?>?>(null) }
  var equbPayTarget by remember { mutableStateOf<Triple<EqubEntity, Int, EqubPaymentKind>?>(null) }
  var debtEditor by remember { mutableStateOf<Pair<Boolean, DebtEntity?>?>(null) }
  var repayDebtTarget by remember { mutableStateOf<DebtEntity?>(null) }

  Column(modifier = modifier.fillMaxSize()) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = "Plans",
        style = MaterialTheme.typography.headlineMedium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f).padding(end = 8.dp),
      )
      Button(
        onClick = {
          when (selectedTab) {
            0 -> billEditor = true to null
            1 -> goalEditor = true to null
            2 -> equbEditor = true to null
            else -> debtEditor = true to null
          }
        },
        modifier = Modifier.heightIn(min = 48.dp).testTag("plans_add_button"),
      ) {
        Icon(Icons.Rounded.Add, contentDescription = null)
        Spacer(Modifier.width(4.dp))
        Text(
          text =
            when (selectedTab) {
              0 -> "Bill"
              1 -> "Goal"
              2 -> "Equb"
              else -> "Debt"
            },
          maxLines = 1,
          softWrap = false,
        )
      }
    }

    PrimaryTabRow(selectedTabIndex = selectedTab) {
      tabs.forEachIndexed { index, title ->
        Tab(
          selected = selectedTab == index,
          onClick = { selectedTab = index },
          text = {
            Text(
              text = title,
              maxLines = 1,
              softWrap = false,
              overflow = TextOverflow.Ellipsis,
            )
          },
          modifier = Modifier.testTag("plans_tab_${title.lowercase()}"),
        )
      }
    }

    when (selectedTab) {
      0 -> {
        if (uiState.activeBills.isEmpty()) {
          EmptyStateView(
            icon = Icons.Rounded.Receipt,
            title = "No bills yet",
            description = "Track rent, utilities, internet, and subscriptions. Marking paid records one expense transaction and advances the due date.",
            actionLabel = "Add first bill",
            onAction = { billEditor = true to null },
            modifier = Modifier.padding(top = 36.dp),
          )
        } else {
          LazyColumn(
            contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 104.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            items(uiState.activeBills, key = { it.id }) { bill ->
              val overdue = (RecurrenceCalculator.daysUntil(bill.nextDueDate) ?: 0) < 0
              Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                      Text(
                        text = bill.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      Text(
                        text = "${bill.frequency.displayName} · ${RecurrenceCalculator.formatRelativeDue(bill.nextDueDate)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (overdue) ledgerColors.expense else MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                    Text(
                      text = MoneyMath.formatEtb(bill.amount),
                      style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                      maxLines = 1,
                      softWrap = false,
                    )
                  }
                  ResponsiveCardActions(
                    primaryLabel = "Mark Paid",
                    primaryTag = "bill_mark_paid_${bill.id}",
                    onPrimaryClick = { payBillTarget = bill },
                    secondaryLabel = "Edit",
                    onSecondaryClick = { billEditor = true to bill },
                  )
                }
              }
            }
          }
        }
      }

      1 -> {
        if (uiState.activeGoals.isEmpty()) {
          EmptyStateView(
            icon = Icons.Rounded.Savings,
            title = "No savings goals yet",
            description = "Save toward an emergency fund, device, or trip with progress bars and optional account transfers.",
            actionLabel = "Create goal",
            onAction = { goalEditor = true to null },
            modifier = Modifier.padding(top = 36.dp),
          )
        } else {
          LazyColumn(
            contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 104.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            items(uiState.activeGoals, key = { it.id }) { goal ->
              val saved = uiState.goalContributions.filter { it.goalId == goal.id }.sumOf { it.amount }
              val pct = if (goal.targetAmount > 0L) ((saved * 100L) / goal.targetAmount).toInt() else 0
              Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                  LedgerProgressBar(
                    label = goal.name,
                    currentSantim = saved,
                    limitSantim = goal.targetAmount,
                    subtitle = "$pct% saved" + (goal.targetDate?.let { " · Target $it" } ?: ""),
                  )
                  ResponsiveCardActions(
                    primaryLabel = "Add Contribution",
                    onPrimaryClick = { contributeGoalTarget = goal },
                    secondaryLabel = "Edit",
                    onSecondaryClick = { goalEditor = true to goal },
                  )
                }
              }
            }
          }
        }
      }

      2 -> {
        if (uiState.activeEqubs.isEmpty()) {
          EmptyStateView(
            icon = Icons.Rounded.Group,
            title = "No Equb circles yet",
            description = "Track your rounds, contributions (saved as savings, not spending), and payout round (not income).",
            actionLabel = "Add Equb",
            onAction = { equbEditor = true to null },
            modifier = Modifier.padding(top = 36.dp),
          )
        } else {
          LazyColumn(
            contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 104.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            items(uiState.activeEqubs, key = { it.id }) { equb ->
              val payments = uiState.equbPayments.filter { it.equbId == equb.id }
              val paidRounds = payments.filter { it.kind == EqubPaymentKind.CONTRIBUTION }.map { it.roundNumber }.toSet()
              val payoutDone = payments.any { it.kind == EqubPaymentKind.PAYOUT }
              val nextRound = (1..equb.members).firstOrNull { it !in paidRounds }
              val pot = equb.contributionAmount * equb.members
              val myPayoutDate = RecurrenceCalculator.roundDueDate(equb.startDate, equb.frequency, equb.myPayoutRound)

              Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                      Text(
                        text = equb.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      Text(
                        text = "${equb.members} members · ${equb.frequency.displayName} · Pot ${MoneyMath.formatEtb(pot)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                    TextButton(onClick = { equbEditor = true to equb }, modifier = Modifier.heightIn(min = 48.dp)) {
                      Text("Edit", maxLines = 1, softWrap = false)
                    }
                  }

                  LedgerProgressBar(
                    label = "Rounds paid",
                    currentSantim = paidRounds.size.toLong() * equb.contributionAmount,
                    limitSantim = pot,
                    subtitle = "${paidRounds.size} / ${equb.members} rounds · My payout: Round ${equb.myPayoutRound} ($myPayoutDate)",
                  )

                  FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    if (nextRound != null) {
                      Button(
                        onClick = { equbPayTarget = Triple(equb, nextRound, EqubPaymentKind.CONTRIBUTION) },
                        modifier = Modifier.heightIn(min = 48.dp),
                      ) {
                        Text("Pay Round $nextRound", maxLines = 1, overflow = TextOverflow.Ellipsis)
                      }
                    } else {
                      Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                          Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = ledgerColors.income)
                          Text("  All rounds paid", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                        }
                      }
                    }
                    if (!payoutDone) {
                      OutlinedButton(
                        onClick = { equbPayTarget = Triple(equb, equb.myPayoutRound, EqubPaymentKind.PAYOUT) },
                        modifier = Modifier.heightIn(min = 48.dp),
                      ) {
                        Text("Record Payout", maxLines = 1, overflow = TextOverflow.Ellipsis)
                      }
                    }
                  }
                }
              }
            }
          }
        }
      }

      else -> {
        if (uiState.debts.isEmpty()) {
          EmptyStateView(
            icon = Icons.Rounded.AccountBalance,
            title = "No debts recorded",
            description = "Track money lent or borrowed with partial repayments. Never counted as income or spending.",
            actionLabel = "Add debt",
            onAction = { debtEditor = true to null },
            modifier = Modifier.padding(top = 36.dp),
          )
        } else {
          LazyColumn(
            contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 104.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            items(uiState.debts, key = { it.id }) { debt ->
              val repaid = uiState.debtRepayments.filter { it.debtId == debt.id }.sumOf { it.amount }
              val remaining = (debt.principalAmount - repaid).coerceAtLeast(0L)
              val isSettled = debt.status == DebtStatus.SETTLED || remaining == 0L
              Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                      Text(
                        text = "${debt.person} · ${if (debt.direction == DebtDirection.LENT) "Lent" else "Borrowed"}",
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      Text(
                        text =
                          if (isSettled) "Settled"
                          else buildString {
                            append("Remaining ${MoneyMath.formatEtb(remaining)}")
                            debt.dueDate?.let { append(" · ${RecurrenceCalculator.formatRelativeDue(it)}") }
                          },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isSettled) ledgerColors.income else MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                    Text(
                      text = MoneyMath.formatEtb(debt.principalAmount),
                      style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                      color = if (debt.direction == DebtDirection.LENT) ledgerColors.income else ledgerColors.expense,
                      maxLines = 1,
                      softWrap = false,
                    )
                  }
                  if (!isSettled) {
                    LedgerProgressBar(
                      label = "Repaid",
                      currentSantim = repaid,
                      limitSantim = debt.principalAmount,
                    )
                  }
                  if (!isSettled) {
                    ResponsiveCardActions(
                      primaryLabel = "Record Repayment",
                      onPrimaryClick = { repayDebtTarget = debt },
                      secondaryLabel = "Edit",
                      onSecondaryClick = { debtEditor = true to debt },
                    )
                  } else {
                    OutlinedButton(
                      onClick = { debtEditor = true to debt },
                      modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                      Text("Edit", maxLines = 1, softWrap = false)
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  // Dialogs
  billEditor?.let { (_, existing) ->
    BillEditorDialog(
      existing = existing,
      accounts = uiState.activeAccounts,
      categories = uiState.categories,
      onSave = onSaveBill,
      onDelete = onDeleteBill,
      onDismiss = { billEditor = null },
    )
  }
  payBillTarget?.let { bill ->
    MarkBillPaidDialog(
      bill = bill,
      accounts = uiState.activeAccounts,
      onPay = onMarkBillPaid,
      onDismiss = { payBillTarget = null },
    )
  }
  goalEditor?.let { (_, existing) ->
    GoalEditorDialog(
      existing = existing,
      onSave = onSaveGoal,
      onDelete = onDeleteGoal,
      onDismiss = { goalEditor = null },
    )
  }
  contributeGoalTarget?.let { goal ->
    GoalContributionDialog(
      goal = goal,
      accounts = uiState.activeAccounts,
      onContribute = onAddGoalContribution,
      onDismiss = { contributeGoalTarget = null },
    )
  }
  equbEditor?.let { (_, existing) ->
    EqubEditorDialog(
      existing = existing,
      accounts = uiState.activeAccounts,
      onSave = onSaveEqub,
      onDelete = onDeleteEqub,
      onDismiss = { equbEditor = null },
    )
  }
  equbPayTarget?.let { (equb, round, kind) ->
    EqubPaymentDialog(
      equb = equb,
      roundNumber = round,
      kind = kind,
      accounts = uiState.activeAccounts,
      onRecord = onRecordEqubPayment,
      onDismiss = { equbPayTarget = null },
    )
  }
  debtEditor?.let { (_, existing) ->
    DebtEditorDialog(
      existing = existing,
      accounts = uiState.activeAccounts,
      onSave = onSaveDebt,
      onDelete = onDeleteDebt,
      onDismiss = { debtEditor = null },
    )
  }
  repayDebtTarget?.let { debt ->
    val repaid = uiState.debtRepayments.filter { it.debtId == debt.id }.sumOf { it.amount }
    DebtRepaymentDialog(
      debt = debt,
      remainingSantim = (debt.principalAmount - repaid).coerceAtLeast(0L),
      accounts = uiState.activeAccounts,
      onRepay = onRecordDebtRepayment,
      onDismiss = { repayDebtTarget = null },
    )
  }
}

@Composable
private fun ResponsiveCardActions(
  primaryLabel: String,
  onPrimaryClick: () -> Unit,
  secondaryLabel: String,
  onSecondaryClick: () -> Unit,
  primaryTag: String? = null,
) {
  val fontScale = LocalDensity.current.fontScale
  BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
    val stack = maxWidth < 300.dp || fontScale > 1.25f
    val primaryModifier = if (primaryTag != null) Modifier.testTag(primaryTag) else Modifier
    if (stack) {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Button(
          onClick = onPrimaryClick,
          modifier = primaryModifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
          Text(primaryLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        OutlinedButton(
          onClick = onSecondaryClick,
          modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        ) {
          Text(secondaryLabel, maxLines = 1, softWrap = false)
        }
      }
    } else {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Button(
          onClick = onPrimaryClick,
          modifier = primaryModifier.weight(1f).heightIn(min = 48.dp),
        ) {
          Text(primaryLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        OutlinedButton(
          onClick = onSecondaryClick,
          modifier = Modifier.heightIn(min = 48.dp),
        ) {
          Text(secondaryLabel, maxLines = 1, softWrap = false)
        }
      }
    }
  }
}
