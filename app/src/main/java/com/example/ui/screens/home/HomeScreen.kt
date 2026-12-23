package com.example.ui.screens.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.MarkEmailUnread
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.AccountEntity
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.TransactionEntity
import com.example.domain.ledger.BudgetThreshold
import com.example.domain.model.EqubPaymentKind
import com.example.domain.model.TransactionType
import com.example.domain.money.MoneyMath
import com.example.domain.schedule.RecurrenceCalculator
import com.example.ui.components.EmptyStateView
import com.example.ui.components.LedgerIcons
import com.example.ui.components.LedgerListRow
import com.example.ui.components.LedgerProgressBar
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.util.DateFormatHelper
import com.example.ui.viewmodel.LedgerUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
  uiState: LedgerUiState,
  onOpenInbox: () -> Unit,
  onOpenBudget: () -> Unit,
  onOpenPlans: () -> Unit,
  onManageAccounts: () -> Unit,
  onViewAllTransactions: () -> Unit,
  onOpenTransaction: (TransactionEntity) -> Unit,
  onAddEntry: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val ledgerColors = LocalLedgerColors.current
  val accountsById = uiState.accounts.associateBy { it.id }
  val categoriesById = uiState.categories.associateBy { it.id }
  val upcomingItems =
    remember(uiState.activeBills, uiState.activeEqubs, uiState.equbPayments) {
      val today = RecurrenceCalculator.todayIso()
      val billEntries =
        uiState.activeBills.map { bill ->
          Triple(
            RecurrenceCalculator.daysUntil(bill.nextDueDate, today) ?: Int.MAX_VALUE,
            bill.name to "${RecurrenceCalculator.formatRelativeDue(bill.nextDueDate, today)} · Bill",
            bill.amount,
          )
        }
      val equbEntries =
        uiState.activeEqubs.mapNotNull { equb ->
          val paidRounds =
            uiState.equbPayments
              .filter { it.equbId == equb.id && it.kind == EqubPaymentKind.CONTRIBUTION }
              .map { it.roundNumber }
              .toSet()
          val nextRound = (1..equb.members).firstOrNull { it !in paidRounds } ?: return@mapNotNull null
          val dueIso = RecurrenceCalculator.roundDueDate(equb.startDate, equb.frequency, nextRound)
          val roundLabel = if (nextRound == equb.myPayoutRound) "Equb R$nextRound (Payout)" else "Equb R$nextRound"
          Triple(
            RecurrenceCalculator.daysUntil(dueIso, today) ?: Int.MAX_VALUE,
            equb.name to "${RecurrenceCalculator.formatRelativeDue(dueIso, today)} · $roundLabel",
            equb.contributionAmount,
          )
        }
      (billEntries + equbEntries).sortedBy { it.first }.take(4)
    }

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(top = 12.dp, bottom = 104.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    // Header
    item {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
          Text(
            text = "BirrLedger",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = DateFormatHelper.formatMonthYear(System.currentTimeMillis()),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.secondaryContainer,
          modifier = Modifier.heightIn(min = 36.dp),
        ) {
          Text(
            text = "ETB",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
          )
        }
      }
    }

    // Pending SMS banner (only shown when items exist)
    if (uiState.pendingSmsCount > 0) {
      item {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.tertiaryContainer,
          modifier =
            Modifier
              .fillMaxWidth()
              .padding(horizontal = 16.dp)
              .clip(RoundedCornerShape(16.dp))
              .clickable(onClick = onOpenInbox)
              .testTag("home_review_inbox_banner"),
        ) {
          Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Icon(
              Icons.Rounded.MarkEmailUnread,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onTertiaryContainer,
            )
            Spacer(Modifier.width(12.dp))
            Text(
              text = "${uiState.pendingSmsCount} SMS alert(s) awaiting review · Tap to open",
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.onTertiaryContainer,
              modifier = Modifier.weight(1f),
            )
          }
        }
      }
    }

    // 1. Account balances
    item {
      Column(modifier = Modifier.fillMaxWidth()) {
        Box(
          modifier =
            Modifier
              .fillMaxWidth()
              .padding(horizontal = 16.dp)
              .clip(RoundedCornerShape(24.dp))
              .background(
                Brush.linearGradient(
                  colors =
                    listOf(
                      Color(0xFF0B4F3F),
                      Color(0xFF146652),
                    )
                )
              )
              .padding(22.dp),
        ) {
          BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val fontScale = LocalDensity.current.fontScale
            val totalBalanceText = MoneyMath.formatEtb(uiState.totalBalance)
            val balanceStyle =
              when {
                maxWidth < 270.dp || (fontScale > 1.25f && totalBalanceText.length > 11) ->
                  MaterialTheme.typography.headlineMedium.copy(fontSize = 24.sp, lineHeight = 30.sp)
                maxWidth < 310.dp || fontScale > 1.2f || totalBalanceText.length > 14 ->
                  MaterialTheme.typography.headlineMedium
                else ->
                  MaterialTheme.typography.displaySmall
              }

            Column(modifier = Modifier.fillMaxWidth()) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = "Total Balance",
                  style = MaterialTheme.typography.labelLarge,
                  color = Color.White.copy(alpha = 0.8f),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f).padding(end = 8.dp),
                )
                Text(
                  text = "Manage",
                  style = MaterialTheme.typography.labelLarge,
                  color = Color(0xFFF2C869),
                  maxLines = 1,
                  softWrap = false,
                  modifier =
                    Modifier
                      .minimumInteractiveComponentSize()
                      .clip(RoundedCornerShape(8.dp))
                      .clickable(onClick = onManageAccounts)
                      .padding(horizontal = 8.dp, vertical = 6.dp)
                      .testTag("home_manage_accounts"),
                )
              }
              Spacer(Modifier.height(6.dp))
              Text(
                text = totalBalanceText,
                style = balanceStyle,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Spacer(Modifier.height(14.dp))
              FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                HeroStat(
                  label = "Income",
                  value = MoneyMath.formatEtb(uiState.currentPeriodSummary.income, includeCurrency = false),
                  tint = Color(0xFF9AF0CE),
                )
                HeroStat(
                  label = "Spending",
                  value = MoneyMath.formatEtb(uiState.currentPeriodSummary.spending, includeCurrency = false),
                  tint = Color(0xFFFFC1BA),
                )
                if (uiState.currentPeriodSummary.fees > 0L) {
                  HeroStat(
                    label = "Fees",
                    value = MoneyMath.formatEtb(uiState.currentPeriodSummary.fees, includeCurrency = false),
                    tint = Color(0xFFF2C869),
                  )
                }
              }
            }
          }
        }

        Spacer(Modifier.height(12.dp))
        Row(
          modifier =
            Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState())
              .padding(horizontal = 16.dp),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          uiState.activeAccounts.forEach { acc ->
            val bal = uiState.accountBalances[acc.id] ?: acc.openingBalance
            AccountMiniCard(
              account = acc,
              balance = bal,
              onClick = onManageAccounts,
            )
          }
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier =
              Modifier
                .width(124.dp)
                .heightIn(min = 86.dp)
                .clickable(onClick = onManageAccounts)
                .testTag("home_add_account_card"),
          ) {
            Column(
              modifier = Modifier.padding(14.dp),
              verticalArrangement = Arrangement.Center,
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              Icon(
                Icons.Rounded.Add,
                contentDescription = "Add account",
                tint = MaterialTheme.colorScheme.primary,
              )
              Spacer(Modifier.height(4.dp))
              Text(
                text = if (uiState.activeAccounts.isEmpty()) "Add account" else "Accounts",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
              )
            }
          }
        }
      }
    }

    // 2. Spending vs budget
    item {
      val overall = uiState.overallBudget
      Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier =
          Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onOpenBudget),
      ) {
        Column(modifier = Modifier.padding(18.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "Spending vs Budget",
              style = MaterialTheme.typography.titleLarge,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f).padding(end = 8.dp),
            )
            Text(
              text = uiState.currentPeriod?.rangeLabel ?: "Day ${uiState.settings.paydayStartDay}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              softWrap = false,
            )
          }
          Spacer(Modifier.height(10.dp))
          if (overall != null) {
            val statusText =
              when (overall.threshold) {
                BudgetThreshold.EXCEEDED_100 ->
                  "Over budget by ${MoneyMath.formatEtb(-overall.remainingSantim)}"
                BudgetThreshold.WARNING_80 ->
                  "Warning: ${overall.percentWhole}% used · ${MoneyMath.formatEtb(overall.remainingSantim)} left"
                BudgetThreshold.NORMAL ->
                  "${overall.percentWhole}% used · ${MoneyMath.formatEtb(overall.remainingSantim)} remaining"
              }
            LedgerProgressBar(
              label = "Monthly limit",
              currentSantim = overall.spentSantim,
              limitSantim = overall.limitSantim,
              subtitle = statusText,
            )
          } else {
            Text(
              text = "Spent ${MoneyMath.formatEtb(uiState.currentPeriodSummary.spending)} this period" +
                if (uiState.currentPeriodSummary.fees > 0L)
                  " (${MoneyMath.formatEtb(uiState.currentPeriodSummary.fees)} in fees)"
                else "",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Text(
                text = "Tap to set an overall monthly budget and category limits.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(12.dp),
              )
            }
          }
        }
      }
    }

    // 3. Upcoming bills and Equb
    item {
      Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier =
          Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onOpenPlans)
            .testTag("home_upcoming_plans_card"),
      ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier =
                Modifier
                  .size(42.dp)
                  .clip(RoundedCornerShape(12.dp))
                  .background(MaterialTheme.colorScheme.secondaryContainer),
            ) {
              Icon(
                Icons.Rounded.CalendarMonth,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
              )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
              Text("Upcoming Bills & Equb", style = MaterialTheme.typography.titleMedium)
              if (upcomingItems.isEmpty()) {
                Spacer(Modifier.height(2.dp))
                Text(
                  text = "No upcoming bills or Equb rounds scheduled yet.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            Text(
              text = "Plans",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.primary,
            )
          }

          upcomingItems.forEachIndexed { idx, (delta, labelPair, amountSantim) ->
            if (idx > 0) {
              HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }
            val (name, dueSub) = labelPair
            Row(
              modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                  text = name,
                  style = MaterialTheme.typography.bodyMedium,
                  fontWeight = FontWeight.Medium,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                Text(
                  text = dueSub,
                  style = MaterialTheme.typography.bodySmall,
                  color =
                    if (delta < 0) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              Text(
                text = MoneyMath.formatEtb(amountSantim),
                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
          }
        }
      }
    }

    // 4. Recent transactions
    item {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Recent Transactions",
          style = MaterialTheme.typography.titleLarge,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f).padding(end = 8.dp),
        )
        if (uiState.transactions.isNotEmpty()) {
          TextButton(onClick = onViewAllTransactions, modifier = Modifier.heightIn(min = 48.dp)) {
            Text("See all", maxLines = 1, softWrap = false)
          }
        }
      }
    }

    if (uiState.recentTransactions.isEmpty()) {
      item {
        Card(
          shape = RoundedCornerShape(20.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        ) {
          if (uiState.activeAccounts.isEmpty()) {
            EmptyStateView(
              icon = Icons.Rounded.AccountBalanceWallet,
              title = "Welcome to BirrLedger",
              description = "Start by adding Telebirr, CBE, CBE Birr, another bank, or Cash with its opening balance.",
              actionLabel = "Set up accounts",
              actionTestTag = "welcome_setup_accounts",
              onAction = onManageAccounts,
            )
          } else {
            EmptyStateView(
              icon = Icons.Rounded.ReceiptLong,
              title = "No transactions yet",
              description = "Tap the Add button to record your first cash expense, income, or transfer.",
              actionLabel = "Add entry",
              actionTestTag = "welcome_add_entry",
              onAction = onAddEntry,
            )
          }
        }
      }
    } else {
      item {
        Card(
          shape = RoundedCornerShape(20.dp),
          colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        ) {
          Column {
            uiState.recentTransactions.forEachIndexed { idx, tx ->
              TransactionRowItem(
                tx = tx,
                accountsById = accountsById,
                categoriesById = categoriesById,
                incomeColor = ledgerColors.income,
                expenseColor = ledgerColors.expense,
                transferColor = ledgerColors.transfer,
                onClick = { onOpenTransaction(tx) },
              )
              if (idx < uiState.recentTransactions.lastIndex) {
                HorizontalDivider(
                  modifier = Modifier.padding(start = 70.dp, end = 16.dp),
                  color = MaterialTheme.colorScheme.outlineVariant,
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun HeroStat(label: String, value: String, tint: Color) {
  Column {
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = Color.White.copy(alpha = 0.72f),
    )
    Text(
      text = value,
      style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
      color = tint,
      fontWeight = FontWeight.SemiBold,
    )
  }
}

@Composable
private fun AccountMiniCard(
  account: AccountEntity,
  balance: Long,
  onClick: () -> Unit,
) {
  Card(
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    modifier = Modifier.widthIn(min = 144.dp, max = 172.dp).clickable(onClick = onClick),
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
          imageVector = LedgerIcons.accountIcon(account.type),
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
          text = account.name,
          style = MaterialTheme.typography.labelLarge,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Spacer(Modifier.height(10.dp))
      Text(
        text = MoneyMath.formatEtb(balance),
        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = account.type.displayName,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
fun TransactionRowItem(
  tx: TransactionEntity,
  accountsById: Map<Long, AccountEntity>,
  categoriesById: Map<Long, CategoryEntity>,
  incomeColor: Color,
  expenseColor: Color,
  transferColor: Color,
  onClick: () -> Unit,
) {
  val category = tx.categoryId?.let { categoriesById[it] }
  val fromAcc = accountsById[tx.accountId]?.name ?: "Unknown"
  val toAcc = tx.toAccountId?.let { accountsById[it]?.name }

  val title =
    when (tx.type) {
      TransactionType.TRANSFER -> "$fromAcc → ${toAcc ?: "Account"}"
      else -> tx.counterparty ?: category?.name ?: tx.type.displayName
    }
  val subtitle =
    when (tx.type) {
      TransactionType.TRANSFER ->
        buildString {
          append("Transfer")
          if (!tx.reference.isNullOrBlank()) append(" · #${tx.reference}")
        }
      else ->
        buildString {
          append(fromAcc)
          category?.let { append(" · ${it.name}") }
          if (!tx.reference.isNullOrBlank()) append(" · #${tx.reference}")
        }
    }
  val (amountText, amountColor) =
    when (tx.type) {
      TransactionType.INCOME, TransactionType.BORROW, TransactionType.EQUB_PAYOUT ->
        "+${MoneyMath.formatEtb(tx.amount)}" to incomeColor
      TransactionType.TRANSFER ->
        MoneyMath.formatEtb(tx.amount) to transferColor
      else ->
        "-${MoneyMath.formatEtb(tx.amount)}" to expenseColor
    }
  val icon =
    if (tx.type == TransactionType.TRANSFER) Icons.Rounded.SwapHoriz
    else LedgerIcons.categoryIcon(category?.icon)
  val tint =
    if (tx.type == TransactionType.TRANSFER) transferColor
    else category?.let { Color(it.colorHex) } ?: MaterialTheme.colorScheme.primary

  LedgerListRow(
    title = title,
    subtitle = subtitle,
    icon = icon,
    iconTint = tint,
    trailingTitle = amountText,
    trailingSubtitle =
      if (tx.fee > 0L) "Fee ${MoneyMath.formatEtb(tx.fee, includeCurrency = false)}"
      else DateFormatHelper.formatShortDate(tx.occurredAt),
    trailingColor = amountColor,
    onClick = onClick,
  )
}
