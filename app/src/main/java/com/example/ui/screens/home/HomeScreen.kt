package com.example.ui.screens.home

import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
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
import com.example.ui.util.AppStrings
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
  onToggleAllBalances: () -> Unit = {},
  onToggleAccountBalance: (Long) -> Unit = {},
  onToggleCurrency: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val ledgerColors = LocalLedgerColors.current
  val accountsById = uiState.accounts.associateBy { it.id }
  val categoriesById = uiState.categories.associateBy { it.id }
  val lang = uiState.settings.appLanguage
  val primaryCode = uiState.settings.primaryCurrency.code
  val usdToEtbRateSantim = uiState.settings.usdToEtbRateSantim
  val upcomingItems =
    remember(uiState.activeBills, uiState.activeEqubs, uiState.equbPayments, lang) {
      val today = RecurrenceCalculator.todayIso()
      val billEntries =
        uiState.activeBills.map { bill ->
          Triple(
            RecurrenceCalculator.daysUntil(bill.nextDueDate, today) ?: Int.MAX_VALUE,
            bill.name to "${AppStrings.relativeDue(bill.nextDueDate, lang, today)} · ${AppStrings.tr(lang, "Bill", "ሂሳብ", "Kaffaltii")}",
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
          val roundLabel =
            if (nextRound == equb.myPayoutRound) {
              AppStrings.tr(lang, "Equb R$nextRound (Payout)", "እቁብ ዙር $nextRound (ክፍያ)", "Iqqubii R$nextRound (Kaffaltii)")
            } else {
              AppStrings.tr(lang, "Equb R$nextRound", "እቁብ ዙር $nextRound", "Iqqubii R$nextRound")
            }
          Triple(
            RecurrenceCalculator.daysUntil(dueIso, today) ?: Int.MAX_VALUE,
            equb.name to "${AppStrings.relativeDue(dueIso, lang, today)} · $roundLabel",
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
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.weight(1f).padding(end = 8.dp),
        ) {
          Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(40.dp),
          ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(5.dp)) {
              Image(
                painter = painterResource(R.drawable.ic_launcher_art),
                contentDescription = "BirrLedger",
                colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onPrimaryContainer),
                modifier = Modifier.fillMaxSize(),
              )
            }
          }
          Spacer(Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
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
        }
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.secondaryContainer,
          modifier =
            Modifier
              .minimumInteractiveComponentSize()
              .heightIn(min = 36.dp)
              .clip(RoundedCornerShape(12.dp))
              .clickable(onClick = onToggleCurrency)
              .testTag("home_currency_toggle"),
        ) {
          Text(
            text = primaryCode,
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
              text = AppStrings.tr(
                lang,
                "${uiState.pendingSmsCount} SMS alert(s) awaiting review · Tap to open",
                "${uiState.pendingSmsCount} የኤስኤምኤስ መልእክት(ቶች) ለግምገማ ይጠብቃሉ · ለመክፈት ይንኩ",
                "Ergaa SMS ${uiState.pendingSmsCount} gamaaggama eegaa jira · Banuuf tuqi",
              ),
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
                      Color(0xFF0F5132),
                      Color(0xFF166942),
                    )
                )
              )
              .padding(22.dp),
        ) {
          BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val fontScale = LocalDensity.current.fontScale
            val isTotalHidden = uiState.settings.hideBalances
            val totalBalanceText =
              if (isTotalHidden) "$primaryCode ••••••"
              else MoneyMath.formatAmount(uiState.totalBalance, primaryCode)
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
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier.weight(1f).padding(end = 4.dp),
                ) {
                  Text(
                    text = AppStrings.totalBalance(uiState.settings.appLanguage),
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White.copy(alpha = 0.8f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                  )
                  IconButton(
                    onClick = onToggleAllBalances,
                    modifier = Modifier.testTag("home_toggle_balance_visibility"),
                  ) {
                    Icon(
                      imageVector = if (isTotalHidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                      contentDescription =
                        if (isTotalHidden) AppStrings.showAllBalances(lang)
                        else AppStrings.hideAllBalances(lang),
                      tint = Color.White.copy(alpha = 0.88f),
                      modifier = Modifier.size(20.dp),
                    )
                  }
                }
                Text(
                  text = AppStrings.manage(lang),
                  style = MaterialTheme.typography.labelLarge,
                  color = Color(0xFFD2E8DD),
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
              Spacer(Modifier.height(4.dp))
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
                  label = AppStrings.income(uiState.settings.appLanguage),
                  value =
                    if (isTotalHidden) "••••••"
                    else MoneyMath.formatEtb(uiState.currentPeriodSummary.income, includeCurrency = false),
                  tint = Color(0xFF9AF0CE),
                )
                HeroStat(
                  label = AppStrings.spending(uiState.settings.appLanguage),
                  value =
                    if (isTotalHidden) "••••••"
                    else MoneyMath.formatEtb(uiState.currentPeriodSummary.spending, includeCurrency = false),
                  tint = Color(0xFFFFC1BA),
                )
                if (uiState.currentPeriodSummary.fees > 0L) {
                  HeroStat(
                    label = AppStrings.fees(uiState.settings.appLanguage),
                    value =
                      if (isTotalHidden) "••••••"
                      else MoneyMath.formatEtb(uiState.currentPeriodSummary.fees, includeCurrency = false),
                    tint = Color(0xFFF2C869),
                  )
                }
              }
              uiState.overallBudget?.let { overall ->
                val safePerDay = overall.safeToSpendPerDay(uiState.daysRemainingInPeriod)
                Spacer(Modifier.height(12.dp))
                Surface(
                  shape = RoundedCornerShape(10.dp),
                  color = Color.White.copy(alpha = 0.14f),
                  modifier = Modifier.clickable(onClick = onOpenBudget).testTag("home_safe_to_spend_pill"),
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text(
                      text = AppStrings.safePerDayLabel(uiState.settings.appLanguage, uiState.daysRemainingInPeriod),
                      style = MaterialTheme.typography.labelSmall,
                      color = Color.White.copy(alpha = 0.85f),
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text =
                        if (isTotalHidden) "$primaryCode ••••••"
                        else MoneyMath.formatAmount(safePerDay, primaryCode),
                      style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                      color = if (overall.remainingSantim > 0L) Color(0xFF9AF0CE) else Color(0xFFFFC1BA),
                      maxLines = 1,
                      softWrap = false,
                    )
                  }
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
              displayCurrencyCode = primaryCode,
              usdToEtbRateSantim = usdToEtbRateSantim,
              isHidden = uiState.settings.isAccountBalanceHidden(acc.id),
              onToggleVisibility = { onToggleAccountBalance(acc.id) },
              onClick = onManageAccounts,
            )
          }
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier =
              Modifier
                .width(124.dp)
                .heightIn(min = 104.dp)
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
                contentDescription = AppStrings.tr(lang, "Add account", "ሂሳብ ጨምር", "Herrega dabali"),
                tint = MaterialTheme.colorScheme.primary,
              )
              Spacer(Modifier.height(4.dp))
              Text(
                text = if (uiState.activeAccounts.isEmpty()) AppStrings.tr(lang, "Add account", "ሂሳብ ጨምር", "Herrega dabali") else AppStrings.accounts(lang),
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
              text = AppStrings.tr(lang, "Spending vs Budget", "ወጪ እና በጀት", "Baasii fi Baajata"),
              style = MaterialTheme.typography.titleLarge,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f).padding(end = 8.dp),
            )
            Text(
              text = uiState.currentPeriod?.let { DateFormatHelper.formatPeriodRange(it) } ?: AppStrings.tr(lang, "Day ${uiState.settings.paydayStartDay}", "ቀን ${uiState.settings.paydayStartDay}", "Guyyaa ${uiState.settings.paydayStartDay}"),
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
                  AppStrings.tr(
                    lang,
                    "Over budget by ${MoneyMath.formatAmount(-overall.remainingSantim, primaryCode)}",
                    "በ${MoneyMath.formatAmount(-overall.remainingSantim, primaryCode)} ከበጀት አልፏል",
                    "Baajata irra ${MoneyMath.formatAmount(-overall.remainingSantim, primaryCode)} darbe",
                  )
                BudgetThreshold.WARNING_80 ->
                  AppStrings.tr(
                    lang,
                    "Warning: ${overall.percentWhole}% used · ${MoneyMath.formatAmount(overall.remainingSantim, primaryCode)} left",
                    "ማስጠንቀቂያ: ${overall.percentWhole}% ጥቅም ላይ ውሏል · ${MoneyMath.formatAmount(overall.remainingSantim, primaryCode)} ቀርቷል",
                    "Akeekkachiisa: ${overall.percentWhole}% itti fayyadame · ${MoneyMath.formatAmount(overall.remainingSantim, primaryCode)} hafe",
                  )
                BudgetThreshold.NORMAL ->
                  AppStrings.tr(
                    lang,
                    "${overall.percentWhole}% used · ${MoneyMath.formatAmount(overall.remainingSantim, primaryCode)} remaining",
                    "${overall.percentWhole}% ጥቅም ላይ ውሏል · ${MoneyMath.formatAmount(overall.remainingSantim, primaryCode)} ቀርቷል",
                    "${overall.percentWhole}% itti fayyadame · ${MoneyMath.formatAmount(overall.remainingSantim, primaryCode)} hafe",
                  )
              }
            LedgerProgressBar(
              label = AppStrings.tr(lang, "Monthly limit", "ወርሃዊ ገደብ", "Daangaa ji'aa"),
              currentSantim = overall.spentSantim,
              limitSantim = overall.limitSantim,
              subtitle = statusText,
              currencyCode = primaryCode,
            )
          } else {
            Text(
              text = AppStrings.tr(
                lang,
                "Spent ${MoneyMath.formatAmount(uiState.currentPeriodSummary.spending, primaryCode)} this period" +
                  if (uiState.currentPeriodSummary.fees > 0L)
                    " (${MoneyMath.formatAmount(uiState.currentPeriodSummary.fees, primaryCode)} in fees)"
                  else "",
                "በዚህ ጊዜ ${MoneyMath.formatAmount(uiState.currentPeriodSummary.spending, primaryCode)} ወጥቷል" +
                  if (uiState.currentPeriodSummary.fees > 0L)
                    " (${MoneyMath.formatAmount(uiState.currentPeriodSummary.fees, primaryCode)} ክፍያ)"
                  else "",
                "Yeroo kana ${MoneyMath.formatAmount(uiState.currentPeriodSummary.spending, primaryCode)} baheera" +
                  if (uiState.currentPeriodSummary.fees > 0L)
                    " (${MoneyMath.formatAmount(uiState.currentPeriodSummary.fees, primaryCode)} kaffaltii)"
                  else "",
              ),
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
                text = AppStrings.tr(
                  lang,
                  "Tap to set an overall monthly budget and category limits.",
                  "ወርሃዊ አጠቃላይ በጀት እና የምድብ ገደብ ለማዘጋጀት ይንኩ።",
                  "Baajata ji'aa fi daangaa gosa kaa'uuf tuqi.",
                ),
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
              Text(
                AppStrings.tr(lang, "Upcoming Bills & Equb", "የሚመጡ ሂሳቦች እና እቁብ", "Kaffaltii fi Iqqubii Dhufaa"),
                style = MaterialTheme.typography.titleMedium,
              )
              if (upcomingItems.isEmpty()) {
                Spacer(Modifier.height(2.dp))
                Text(
                  text = AppStrings.tr(
                    lang,
                    "No upcoming bills or Equb rounds scheduled yet.",
                    "ገና ምንም የሚመጡ ሂሳቦች ወይም የእቁብ ዙሮች የሉም።",
                    "Kaffaltiin ykn marsaan iqqubii dhufaa hin qophoofne.",
                  ),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
            Text(
              text = AppStrings.navPlans(lang),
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
          text = AppStrings.tr(lang, "Recent Transactions", "የቅርብ ጊዜ ግብይቶች", "Daldala Dhihoo"),
          style = MaterialTheme.typography.titleLarge,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f).padding(end = 8.dp),
        )
        if (uiState.transactions.isNotEmpty()) {
          TextButton(onClick = onViewAllTransactions, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(AppStrings.tr(lang, "See all", "ሁሉንም እይ", "Hunda ilaali"), maxLines = 1, softWrap = false)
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
              title = AppStrings.tr(lang, "Welcome to BirrLedger", "እንኳን ወደ BirrLedger በደህና መጡ", "Baga gara BirrLedger dhuftan"),
              description = AppStrings.tr(
                lang,
                "Start by adding Telebirr, CBE, CBE Birr, another bank, or Cash with its opening balance.",
                "ቴሌብር፣ ንግድ ባንክ፣ ሲቢኢ ብር፣ ሌላ ባንክ ወይም ጥሬ ገንዘብ በመክፈቻ ቀሪ ገንዘብ በመጨመር ይጀምሩ።",
                "Telebirr, CBE, CBE Birr, baankii biraa ykn maallaqa harkaa haftee jalqabaatiin dabaluun jalqabi.",
              ),
              actionLabel = AppStrings.tr(lang, "Set up accounts", "ሂሳቦችን አዘጋጅ", "Herrega qopheessi"),
              actionTestTag = "welcome_setup_accounts",
              onAction = onManageAccounts,
            )
          } else {
            EmptyStateView(
              icon = Icons.Rounded.ReceiptLong,
              title = AppStrings.tr(lang, "No transactions yet", "ገና ምንም ግብይቶች የሉም", "Amma daldalli hin jiru"),
              description = AppStrings.tr(
                lang,
                "Tap the Add button to record your first cash expense, income, or transfer.",
                "የመጀመሪያውን ወጪ፣ ገቢ ወይም ማስተላለፍ ለመመዝገብ የመደመር አዝራሩን ይንኩ።",
                "Baasii, galii ykn dabarsa kee jalqabaa galmeessuuf mallattoo + tuqi.",
              ),
              actionLabel = AppStrings.quickAdd(lang),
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
  displayCurrencyCode: String,
  usdToEtbRateSantim: Long,
  isHidden: Boolean,
  onToggleVisibility: () -> Unit,
  onClick: () -> Unit,
) {
  val lang = com.example.ui.util.LocalAppLanguage.current
  val isDifferentCurrency = !account.currency.equals(displayCurrencyCode, ignoreCase = true)
  val convertedBalance =
    MoneyMath.convertAmount(balance, account.currency, displayCurrencyCode, usdToEtbRateSantim)
  val displayBalance =
    if (isHidden) "$displayCurrencyCode ••••••"
    else MoneyMath.formatAmount(convertedBalance, displayCurrencyCode)
  val typeLabel = AppStrings.accountTypeDisplay(account, lang)
  val subtitleText =
    when {
      !isDifferentCurrency -> typeLabel
      isHidden -> "$typeLabel · ${account.currency}"
      else -> "$typeLabel · ${MoneyMath.formatAmount(balance, account.currency)}"
    }

  Card(
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    modifier = Modifier.widthIn(min = 168.dp, max = 216.dp).clickable(onClick = onClick),
  ) {
    Column(modifier = Modifier.padding(start = 14.dp, top = 12.dp, end = 4.dp, bottom = 12.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(end = 10.dp),
      ) {
        Icon(
          imageVector = LedgerIcons.accountIcon(account),
          contentDescription = null,
          tint = account.colorHex?.let { Color(it) } ?: MaterialTheme.colorScheme.primary,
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
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Text(
          text = displayBalance,
          style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        IconButton(
          onClick = onToggleVisibility,
          modifier = Modifier.testTag("home_toggle_account_balance_${account.id}"),
        ) {
          Icon(
            imageVector = if (isHidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
            contentDescription =
              if (isHidden) AppStrings.showBalance(lang)
              else AppStrings.hideBalance(lang),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp),
          )
        }
      }
      Text(
        text = subtitleText,
        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(end = 10.dp),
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
  val lang = com.example.ui.util.LocalAppLanguage.current
  val category = tx.categoryId?.let { categoriesById[it] }
  val fromAccEntity = accountsById[tx.accountId]
  val txCurrency = fromAccEntity?.currency ?: MoneyMath.CURRENCY_CODE
  val fromAcc = fromAccEntity?.name ?: AppStrings.tr(lang, "Unknown", "ያልታወቀ", "Hin beekamne")
  val toAcc = tx.toAccountId?.let { accountsById[it]?.name }

  val title =
    when (tx.type) {
      TransactionType.TRANSFER -> "$fromAcc → ${toAcc ?: AppStrings.account(lang)}"
      else -> tx.counterparty ?: category?.name ?: AppStrings.txType(tx.type, lang)
    }
  val subtitle =
    when (tx.type) {
      TransactionType.TRANSFER ->
        buildString {
          append(AppStrings.txType(TransactionType.TRANSFER, lang))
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
        "+${MoneyMath.formatAmount(tx.amount, txCurrency)}" to incomeColor
      TransactionType.TRANSFER ->
        MoneyMath.formatAmount(tx.amount, txCurrency) to transferColor
      else ->
        "-${MoneyMath.formatAmount(tx.amount, txCurrency)}" to expenseColor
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
      if (tx.fee > 0L) "${AppStrings.tr(lang, "Fee", "ክፍያ", "Kaffaltii")} ${MoneyMath.formatAmount(tx.fee, txCurrency, includeCurrency = false)}"
      else DateFormatHelper.formatShortDate(tx.occurredAt),
    trailingColor = amountColor,
    onClick = onClick,
  )
}
