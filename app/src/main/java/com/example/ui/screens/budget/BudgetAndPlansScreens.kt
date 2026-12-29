package com.example.ui.screens.budget

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.CategoryEntity
import com.example.data.repository.LedgerResult
import com.example.domain.ledger.BudgetProgress
import com.example.domain.ledger.BudgetThreshold
import com.example.domain.model.CategoryKind
import com.example.domain.money.MoneyMath
import com.example.ui.components.CategoryDonutChart
import com.example.ui.components.CategorySlice
import com.example.ui.components.EmptyStateView
import com.example.ui.components.LedgerIcons
import com.example.ui.components.LedgerProgressBar
import com.example.ui.components.MoneyField
import com.example.ui.components.SixMonthIncomeExpenseChart
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.util.AppStrings
import com.example.ui.util.DateFormatHelper
import com.example.ui.viewmodel.LedgerUiState
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BudgetScreen(
  uiState: LedgerUiState,
  onSaveBudget: suspend (categoryId: Long?, limitSantim: Long, rolloverEnabled: Boolean) -> LedgerResult<Long>,
  onDeleteBudget: (categoryId: Long?) -> Unit,
  onSetPaydayDay: (Int) -> Unit,
  onSaveCategory: suspend (
    id: Long,
    name: String,
    kind: CategoryKind,
    icon: String,
    colorHex: Long,
    archived: Boolean,
  ) -> LedgerResult<Long>,
  onOpenMonthlyReport: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val ledgerColors = LocalLedgerColors.current
  val lang = uiState.settings.appLanguage
  val primaryCode = uiState.settings.primaryCurrency.code
  val categoriesById = remember(uiState.categories) { uiState.categories.associateBy { it.id } }
  val expenseCategories =
    remember(uiState.categories) {
      uiState.categories.filter { it.kind == CategoryKind.EXPENSE && !it.archived }
    }

  val slices =
    remember(uiState.currentPeriodSpendingByCategory, categoriesById) {
      uiState.currentPeriodSpendingByCategory.entries
        .filter { it.value > 0L }
        .sortedByDescending { it.value }
        .map { (catId, amount) ->
          val cat = categoriesById[catId]
          CategorySlice(
            name = cat?.name ?: "Uncategorized",
            amountSantim = amount,
            color = cat?.let { Color(it.colorHex) } ?: Color(0xFF64748BL),
          )
        }
    }

  val incomeSlices =
    remember(uiState.currentPeriodIncomeByCategory, categoriesById) {
      uiState.currentPeriodIncomeByCategory.entries
        .filter { it.value > 0L }
        .sortedByDescending { it.value }
        .map { (catId, amount) ->
          val cat = categoriesById[catId]
          CategorySlice(
            name = cat?.name ?: "Uncategorized",
            amountSantim = amount,
            color = cat?.let { Color(it.colorHex) } ?: Color(0xFF10B981L),
          )
        }
    }

  var showStartDayDialog by remember { mutableStateOf(false) }
  var editingBudget by remember { mutableStateOf<Pair<Boolean, BudgetProgress?>?>(null) } // (isOverall, existing)

  LazyColumn(
    modifier = modifier.fillMaxSize(),
    contentPadding = PaddingValues(top = 12.dp, bottom = 104.dp, start = 16.dp, end = 16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    // Header + configurable payday start day
    item {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
          Text(
            text = AppStrings.navBudget(uiState.settings.appLanguage),
            style = MaterialTheme.typography.headlineMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = uiState.currentPeriod?.let { DateFormatHelper.formatPeriodRange(it) } ?: AppStrings.tr(lang, "Current month", "የአሁኑ ወር", "Ji'a kana"),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        AssistChip(
          onClick = { showStartDayDialog = true },
          leadingIcon = { Icon(Icons.Rounded.CalendarMonth, contentDescription = null) },
          label = { Text(AppStrings.tr(lang, "Day ${uiState.settings.paydayStartDay}", "ቀን ${uiState.settings.paydayStartDay}", "Guyyaa ${uiState.settings.paydayStartDay}"), maxLines = 1, softWrap = false) },
          modifier = Modifier.heightIn(min = 48.dp).testTag("budget_start_day_chip"),
        )
      }
    }

    // Overall monthly budget
    item {
      val overall = uiState.overallBudget
      Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = AppStrings.tr(lang, "Overall Monthly Limit", "አጠቃላይ ወርሃዊ ገደብ", "Daangaa Ji'aa Waliigalaa"),
              style = MaterialTheme.typography.titleLarge,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f).padding(end = 8.dp),
            )
            TextButton(
              onClick = { editingBudget = true to overall },
              modifier = Modifier.heightIn(min = 48.dp).testTag("set_overall_budget_button"),
            ) {
              Text(if (overall == null) AppStrings.tr(lang, "Set limit", "ገደብ አዘጋጅ", "Daangaa kaa'i") else AppStrings.edit(lang), maxLines = 1, softWrap = false)
            }
          }

          if (overall == null) {
            Text(
              text = AppStrings.tr(
                lang,
                "Spent ${MoneyMath.formatAmount(uiState.currentPeriodSummary.spending, primaryCode)} of income ${MoneyMath.formatAmount(uiState.currentPeriodSummary.income, primaryCode)}. Set a monthly limit to track spending.",
                "ከገቢ ${MoneyMath.formatAmount(uiState.currentPeriodSummary.income, primaryCode)} ውስጥ ${MoneyMath.formatAmount(uiState.currentPeriodSummary.spending, primaryCode)} ወጥቷል። ወጪን ለመከታተል ወርሃዊ ገደብ ያዘጋጁ።",
                "Galii ${MoneyMath.formatAmount(uiState.currentPeriodSummary.income, primaryCode)} keessaa ${MoneyMath.formatAmount(uiState.currentPeriodSummary.spending, primaryCode)} baheera. Baasii hordofuuf daangaa ji'aa kaa'i.",
              ),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          } else {
            val rolloverSuffix =
              when {
                overall.rolloverSantim > 0L -> AppStrings.tr(lang, " · +${MoneyMath.formatAmount(overall.rolloverSantim, primaryCode)} rolled over", " · +${MoneyMath.formatAmount(overall.rolloverSantim, primaryCode)} ተሸጋግሯል", " · +${MoneyMath.formatAmount(overall.rolloverSantim, primaryCode)} darbe")
                overall.rolloverEnabled -> AppStrings.tr(lang, " · Rollover on", " · ማሸጋገር በርቷል", " · Dabarsi banameera")
                else -> ""
              }
            val statusText =
              when (overall.threshold) {
                BudgetThreshold.EXCEEDED_100 ->
                  AppStrings.tr(lang, "Exceeded by ${MoneyMath.formatAmount(-overall.remainingSantim, primaryCode)} (${overall.percentWhole}%)$rolloverSuffix", "በ${MoneyMath.formatAmount(-overall.remainingSantim, primaryCode)} አልፏል (${overall.percentWhole}%)$rolloverSuffix", "${MoneyMath.formatAmount(-overall.remainingSantim, primaryCode)} darbeera (${overall.percentWhole}%)$rolloverSuffix")
                BudgetThreshold.WARNING_80 ->
                  AppStrings.tr(lang, "Warning: ${overall.percentWhole}% used · ${MoneyMath.formatAmount(overall.remainingSantim, primaryCode)} left$rolloverSuffix", "ማስጠንቀቂያ: ${overall.percentWhole}% ጥቅም ላይ ውሏል · ${MoneyMath.formatAmount(overall.remainingSantim, primaryCode)} ቀርቷል$rolloverSuffix", "Akeekkachiisa: ${overall.percentWhole}% itti fayyadame · ${MoneyMath.formatAmount(overall.remainingSantim, primaryCode)} hafe$rolloverSuffix")
                BudgetThreshold.NORMAL ->
                  AppStrings.tr(lang, "${overall.percentWhole}% used · ${MoneyMath.formatAmount(overall.remainingSantim, primaryCode)} left$rolloverSuffix", "${overall.percentWhole}% ጥቅም ላይ ውሏል · ${MoneyMath.formatAmount(overall.remainingSantim, primaryCode)} ቀርቷል$rolloverSuffix", "${overall.percentWhole}% itti fayyadame · ${MoneyMath.formatAmount(overall.remainingSantim, primaryCode)} hafe$rolloverSuffix")
              }
            LedgerProgressBar(
              label = AppStrings.tr(lang, "Total spending (incl. Fees)", "ጠቅላላ ወጪ (ክፍያን ጨምሮ)", "Baasii waliigalaa (kaffaltii dabalatee)"),
              currentSantim = overall.spentSantim,
              limitSantim = overall.limitSantim,
              subtitle = statusText,
              currencyCode = primaryCode,
            )
            Surface(
              shape = RoundedCornerShape(12.dp),
              color =
                if (overall.remainingSantim > 0L) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
              modifier = Modifier.fillMaxWidth().testTag("budget_safe_to_spend_card"),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Text(
                  text = AppStrings.safePerDayLabel(uiState.settings.appLanguage, uiState.daysRemainingInPeriod),
                  style = MaterialTheme.typography.labelLarge,
                  color =
                    if (overall.remainingSantim > 0L) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onErrorContainer,
                  modifier = Modifier.weight(1f).padding(end = 8.dp),
                )
                Text(
                  text = MoneyMath.formatAmount(overall.safeToSpendPerDay(uiState.daysRemainingInPeriod), primaryCode),
                  style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                  color =
                    if (overall.remainingSantim > 0L) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onErrorContainer,
                  maxLines = 1,
                  softWrap = false,
                )
              }
            }
          }

          if (uiState.currentPeriodSummary.fees > 0L || uiState.currentPeriodSummary.equbSavings > 0L) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            FlowRow(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Text(
                text = "${AppStrings.fees(lang)}: ${MoneyMath.formatAmount(uiState.currentPeriodSummary.fees, primaryCode)}",
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 12.dp),
              )
              if (uiState.currentPeriodSummary.equbSavings > 0L) {
                Text(
                  text = "${AppStrings.tr(lang, "Equb savings", "እቁብ ቁጠባ", "Qusannaa iqqubii")}: ${MoneyMath.formatAmount(uiState.currentPeriodSummary.equbSavings, primaryCode)}",
                  style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                  color = ledgerColors.income,
                )
              }
            }
          }
        }
      }
    }

    // Month-over-month report & PDF export entry
    item {
      Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier =
          Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onOpenMonthlyReport)
            .testTag("open_monthly_report_card"),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(18.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier =
              Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.secondaryContainer),
          ) {
            Icon(
              Icons.Rounded.Assessment,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSecondaryContainer,
            )
          }
          Spacer(Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
              text = AppStrings.monthlyReport(uiState.settings.appLanguage),
              style = MaterialTheme.typography.titleMedium,
            )
            Text(
              text = AppStrings.tr(lang, "Compare vs. last month, top merchants & export PDF", "ከባለፈው ወር ጋር ያወዳድሩ፣ ዋና ነጋዴዎች እና PDF ይላኩ", "Ji'a darbe waliin madaali, daldaltoota gurguddoo fi PDF baasi"),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          }
          Text(
            text = AppStrings.open(lang),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
          )
        }
      }
    }

    // Category budgets
    item {
      Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = AppStrings.tr(lang, "Category Limits", "የምድብ ገደቦች", "Daangaa Gosa"),
              style = MaterialTheme.typography.titleLarge,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f).padding(end = 8.dp),
            )
            TextButton(
              onClick = { editingBudget = false to null },
              modifier = Modifier.heightIn(min = 48.dp).testTag("add_category_budget_button"),
            ) {
              Icon(Icons.Rounded.Add, contentDescription = null)
              Spacer(Modifier.width(4.dp))
              Text(AppStrings.add(lang), maxLines = 1, softWrap = false)
            }
          }

          if (uiState.categoryBudgets.isEmpty()) {
            Text(
              text = AppStrings.tr(lang, "Optionally cap big categories like Food, Transport, Rent, or Airtime.", "እንደ ምግብ፣ ትራንስፖርት፣ ኪራይ ወይም አየር ሰዓት ላሉ ትላልቅ ምድቦች ገደብ ማበጀት ይችላሉ።", "Gosa gurguddoo akka Nyaata, Geejjiba, Kiraa ykn Kaardii daangessuu dandeessa."),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          } else {
            uiState.categoryBudgets.forEachIndexed { idx, progress ->
              val catName = categoriesById[progress.categoryId]?.name ?: AppStrings.category(lang)
              val catRolloverSuffix =
                when {
                  progress.rolloverSantim > 0L -> AppStrings.tr(lang, " · +${MoneyMath.formatAmount(progress.rolloverSantim, primaryCode)} rolled over", " · +${MoneyMath.formatAmount(progress.rolloverSantim, primaryCode)} ተሸጋግሯል", " · +${MoneyMath.formatAmount(progress.rolloverSantim, primaryCode)} darbe")
                  progress.rolloverEnabled -> AppStrings.tr(lang, " · Rollover on", " · ማሸጋገር በርቷል", " · Dabarsi banameera")
                  else -> ""
                }
              val statusNote =
                when (progress.threshold) {
                  BudgetThreshold.EXCEEDED_100 -> AppStrings.tr(lang, "Over budget (${progress.percentWhole}%)$catRolloverSuffix", "ከበጀት አልፏል (${progress.percentWhole}%)$catRolloverSuffix", "Baajata darbe (${progress.percentWhole}%)$catRolloverSuffix")
                  BudgetThreshold.WARNING_80 -> AppStrings.tr(lang, "80%+ warning · ${MoneyMath.formatAmount(progress.remainingSantim, primaryCode)} left$catRolloverSuffix", "80%+ ማስጠንቀቂያ · ${MoneyMath.formatAmount(progress.remainingSantim, primaryCode)} ቀርቷል$catRolloverSuffix", "80%+ akeekkachiisa · ${MoneyMath.formatAmount(progress.remainingSantim, primaryCode)} hafe$catRolloverSuffix")
                  BudgetThreshold.NORMAL -> AppStrings.tr(lang, "${MoneyMath.formatAmount(progress.remainingSantim, primaryCode)} left$catRolloverSuffix", "${MoneyMath.formatAmount(progress.remainingSantim, primaryCode)} ቀርቷል$catRolloverSuffix", "${MoneyMath.formatAmount(progress.remainingSantim, primaryCode)} hafe$catRolloverSuffix")
                }
              Column(
                modifier =
                  Modifier
                    .fillMaxWidth()
                    .clickable { editingBudget = false to progress }
                    .padding(vertical = 4.dp),
              ) {
                LedgerProgressBar(
                  label = catName,
                  currentSantim = progress.spentSantim,
                  limitSantim = progress.limitSantim,
                  subtitle = statusNote,
                  currencyCode = primaryCode,
                )
              }
              if (idx < uiState.categoryBudgets.lastIndex) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
              }
            }
          }
        }
      }
    }

    // Spending by category chart (Compose Canvas)
    item {
      Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      ) {
        Column(modifier = Modifier.padding(18.dp)) {
          Text(AppStrings.tr(lang, "Spending by Category", "ወጪ በምድብ", "Baasii Gosaatiin"), style = MaterialTheme.typography.titleLarge)
          Spacer(Modifier.height(14.dp))
          if (slices.isEmpty()) {
            EmptyStateView(
              icon = Icons.Rounded.PieChart,
              title = AppStrings.tr(lang, "No spending this period", "በዚህ ጊዜ ምንም ወጪ የለም", "Yeroo kana baasiin hin jiru"),
              description = AppStrings.tr(lang, "Record expenses or fees to see the category breakdown chart.", "የምድብ ዝርዝር ቻርቱን ለማየት ወጪዎችን ወይም ክፍያዎችን ይመዝግቡ።", "Chaartii gosaatiin ilaaluuf baasii ykn kaffaltii galmeessi."),
            )
          } else {
            CategoryDonutChart(
              slices = slices,
              totalSantim = uiState.currentPeriodSummary.spending,
              centerLabel = AppStrings.spent(lang),
              currencyCode = primaryCode,
            )
          }
        }
      }
    }

    // Income by category chart (Compose Canvas)
    item {
      Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      ) {
        Column(modifier = Modifier.padding(18.dp)) {
          Text(AppStrings.tr(lang, "Income by Category", "ገቢ በምድብ", "Galii Gosaatiin"), style = MaterialTheme.typography.titleLarge)
          Spacer(Modifier.height(4.dp))
          Text(
            text = AppStrings.tr(lang, "Transfers, borrowed funds, repayments, and Equb payouts are excluded.", "ማስተላለፎች፣ የተበደሩ ገንዘቦች፣ ክፍያዎች እና የእቁብ ክፍያዎች አልተካተቱም።", "Dabarsi, liqiin, deebiin liqii fi kaffaltiin iqqubii hin dabalatamne."),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(Modifier.height(14.dp))
          if (incomeSlices.isEmpty()) {
            EmptyStateView(
              icon = Icons.Rounded.PieChart,
              title = AppStrings.tr(lang, "No income this period", "በዚህ ጊዜ ምንም ገቢ የለም", "Yeroo kana galiin hin jiru"),
              description = AppStrings.tr(lang, "Record income entries to see your income breakdown by category.", "የገቢ ዝርዝርዎን በምድብ ለማየት የገቢ መዝገቦችን ያስገቡ።", "Galii gosaatiin ilaaluuf galii galmeessi."),
            )
          } else {
            CategoryDonutChart(
              slices = incomeSlices,
              totalSantim = uiState.currentPeriodSummary.income,
              centerLabel = AppStrings.income(lang),
              currencyCode = primaryCode,
            )
          }
        }
      }
    }

    // 6-month income vs expense chart (Compose Canvas)
    item {
      Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      ) {
        Column(modifier = Modifier.padding(18.dp)) {
          Text(AppStrings.tr(lang, "Last 6 Months: Income vs Expense", "ያለፉት 6 ወራት: ገቢ እና ወጪ", "Ji'oota 6 Darban: Galii fi Baasii"), style = MaterialTheme.typography.titleLarge)
          Spacer(Modifier.height(4.dp))
          Text(
            text = AppStrings.tr(lang, "Transfers, loans, repayments, and Equb payouts are excluded.", "ማስተላለፎች፣ ብድሮች፣ ክፍያዎች እና የእቁብ ክፍያዎች አልተካተቱም።", "Dabarsi, liqiin, deebiin liqii fi kaffaltiin iqqubii hin dabalatamne."),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(Modifier.height(14.dp))
          SixMonthIncomeExpenseChart(points = uiState.sixMonthSeries)
        }
      }
    }
  }

  if (showStartDayDialog) {
    StartDayDialog(
      currentDay = uiState.settings.paydayStartDay,
      onSave = { day ->
        onSetPaydayDay(day)
        showStartDayDialog = false
      },
      onDismiss = { showStartDayDialog = false },
    )
  }

  editingBudget?.let { (isOverall, existing) ->
    BudgetLimitDialog(
      isOverall = isOverall,
      existing = existing,
      expenseCategories = expenseCategories,
      existingCategoryIds = uiState.categoryBudgets.mapNotNull { it.categoryId }.toSet(),
      onSave = onSaveBudget,
      onCreateCategory = { name, colorHex ->
        onSaveCategory(0L, name, CategoryKind.EXPENSE, "category", colorHex, false)
      },
      onDelete = { catId ->
        onDeleteBudget(catId)
        editingBudget = null
      },
      onDismiss = { editingBudget = null },
      currencyCode = primaryCode,
    )
  }
}

@Composable
private fun StartDayDialog(
  currentDay: Int,
  onSave: (Int) -> Unit,
  onDismiss: () -> Unit,
) {
  val lang = com.example.ui.util.LocalAppLanguage.current
  var sliderValue by remember { mutableFloatStateOf(currentDay.toFloat()) }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(AppStrings.tr(lang, "Budget Month Start Day", "የበጀት ወር መጀመሪያ ቀን", "Guyyaa Jalqaba Baajata Ji'aa")) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = AppStrings.tr(lang, "Start on day ${sliderValue.roundToInt()}", "በቀን ${sliderValue.roundToInt()} ጀምር", "Guyyaa ${sliderValue.roundToInt()} irratti jalqabi"),
          style = MaterialTheme.typography.titleMedium,
        )
        Text(
          text = AppStrings.tr(lang, "Day 1 is the default. For payday start days 29–31, shorter months automatically clamp to their last day.", "ነባሪው ቀን 1 ነው። ከ29–31 ለሚጀምሩ ወራት አጭር ወራት ወደ መጨረሻ ቀናቸው በራስ ሰር ይስተካከላሉ።", "Guyyaan 1 durtoodha. Ji'oota gaggabaabootti guyyaa 29–31 gara guyyaa xumuraatti ofumaan sirrata."),
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Slider(
          value = sliderValue,
          onValueChange = { sliderValue = it },
          valueRange = 1f..31f,
          steps = 29,
        )
      }
    },
    confirmButton = {
      Button(onClick = { onSave(sliderValue.roundToInt()) }) { Text(AppStrings.save(lang)) }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(AppStrings.cancel(lang)) }
    },
  )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun BudgetLimitDialog(
  isOverall: Boolean,
  existing: BudgetProgress?,
  expenseCategories: List<CategoryEntity>,
  existingCategoryIds: Set<Long>,
  onSave: suspend (categoryId: Long?, limitSantim: Long, rolloverEnabled: Boolean) -> LedgerResult<Long>,
  onCreateCategory: suspend (name: String, colorHex: Long) -> LedgerResult<Long>,
  onDelete: (categoryId: Long?) -> Unit,
  onDismiss: () -> Unit,
  currencyCode: String = MoneyMath.CURRENCY_CODE,
) {
  val scope = rememberCoroutineScope()
  val lang = com.example.ui.util.LocalAppLanguage.current
  val selectableCategories =
    remember(expenseCategories, existingCategoryIds, existing) {
      if (existing != null) expenseCategories
      else expenseCategories.filter { it.id !in existingCategoryIds }
    }

  var selectedCatId by remember {
    mutableStateOf(
      if (isOverall) null
      else existing?.categoryId ?: selectableCategories.firstOrNull()?.id
    )
  }
  var customCreatedName by remember { mutableStateOf<String?>(null) }
  var showCreateCategory by remember {
    mutableStateOf(!isOverall && existing == null && selectableCategories.isEmpty())
  }
  var newCatName by remember { mutableStateOf("") }
  var newCatColor by remember { mutableLongStateOf(LedgerIcons.paletteColors.first()) }
  var newCatError by remember { mutableStateOf<String?>(null) }
  var isCreatingCat by remember { mutableStateOf(false) }

  var limitText by remember {
    mutableStateOf(existing?.let { MoneyMath.santimToInputString(it.baseLimitSantim) }.orEmpty())
  }
  var rolloverEnabled by remember { mutableStateOf(existing?.rolloverEnabled ?: false) }
  var errorText by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        when {
          isOverall -> AppStrings.tr(lang, "Overall Monthly Budget", "አጠቃላይ ወርሃዊ በጀት", "Baajata Ji'aa Waliigalaa")
          existing == null -> AppStrings.tr(lang, "Add Category Budget", "የምድብ በጀት ጨምር", "Baajata Gosa Dabali")
          else -> AppStrings.tr(lang, "Edit ${expenseCategories.firstOrNull { it.id == existing.categoryId }?.name ?: "Category"} Budget", "የ${expenseCategories.firstOrNull { it.id == existing.categoryId }?.name ?: "ምድብ"} በጀት አርትዕ", "Baajata ${expenseCategories.firstOrNull { it.id == existing.categoryId }?.name ?: "Gosa"} Gulaali")
        }
      )
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        if (!isOverall && existing == null) {
          if (selectableCategories.isEmpty() && selectedCatId == null && !showCreateCategory) {
            Text(AppStrings.tr(lang, "All active expense categories already have budgets.", "ሁሉም ንቁ የወጪ ምድቦች በጀት አላቸው።", "Gosti baasii hundi baajata qabu."))
          } else if ((selectableCategories.isNotEmpty() || selectedCatId != null) && !showCreateCategory) {
            var expanded by remember { mutableStateOf(false) }
            val currentName =
              selectableCategories.firstOrNull { it.id == selectedCatId }?.name
                ?: expenseCategories.firstOrNull { it.id == selectedCatId }?.name
                ?: customCreatedName
                ?: AppStrings.tr(lang, "Select category", "ምድብ ይምረጡ", "Gosa filadhu")
            ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
              OutlinedTextField(
                value = currentName,
                onValueChange = {},
                readOnly = true,
                label = { Text(AppStrings.category(lang)) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable),
              )
              ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                selectableCategories.forEach { cat ->
                  DropdownMenuItem(
                    text = { Text(cat.name) },
                    onClick = {
                      selectedCatId = cat.id
                      customCreatedName = null
                      expanded = false
                      errorText = null
                    },
                  )
                }
                HorizontalDivider()
                DropdownMenuItem(
                  text = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                      Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                      Spacer(Modifier.width(6.dp))
                      Text(AppStrings.tr(lang, "Create new category", "አዲስ ምድብ ፍጠር", "Gosa haaraa uumi"))
                    }
                  },
                  onClick = {
                    expanded = false
                    newCatError = null
                    showCreateCategory = true
                  },
                )
              }
            }
          }

          if (showCreateCategory) {
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
              modifier = Modifier.fillMaxWidth().testTag("budget_new_category_card"),
            ) {
              Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                  AppStrings.tr(lang, "New Expense Category", "አዲስ የወጪ ምድብ", "Gosa Baasii Haaraa"),
                  style = MaterialTheme.typography.titleSmall,
                )
                OutlinedTextField(
                  value = newCatName,
                  onValueChange = {
                    newCatName = it
                    newCatError = null
                  },
                  label = { Text(AppStrings.tr(lang, "Category Name", "የምድብ ስም", "Maqaa Gosa")) },
                  singleLine = true,
                  isError = newCatError != null,
                  supportingText = newCatError?.let { msg -> { Text(msg) } },
                  modifier = Modifier.fillMaxWidth().testTag("budget_new_category_name_input"),
                )
                FlowRow(
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  LedgerIcons.paletteColors.take(8).forEach { hex ->
                    Box(
                      modifier =
                        Modifier
                          .minimumInteractiveComponentSize()
                          .size(28.dp)
                          .clip(CircleShape)
                          .background(Color(hex))
                          .border(
                            width = if (newCatColor == hex) 3.dp else 0.dp,
                            color = if (newCatColor == hex) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                            shape = CircleShape,
                          )
                          .clickable { newCatColor = hex },
                    )
                  }
                }
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.End,
                ) {
                  if (selectableCategories.isNotEmpty()) {
                    TextButton(
                      onClick = { showCreateCategory = false },
                      modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                      Text(AppStrings.cancel(lang))
                    }
                  }
                  Button(
                    onClick = {
                      if (newCatName.isBlank()) {
                        newCatError = AppStrings.tr(lang, "Enter a category name.", "የምድብ ስም ያስገቡ።", "Maqaa gosa galchi.")
                        return@Button
                      }
                      isCreatingCat = true
                      val pendingName = newCatName.trim()
                      scope.launch {
                        val res = onCreateCategory(pendingName, newCatColor)
                        isCreatingCat = false
                        when (res) {
                          is LedgerResult.Success -> {
                            selectedCatId = res.value
                            customCreatedName = pendingName
                            newCatName = ""
                            newCatError = null
                            errorText = null
                            showCreateCategory = false
                          }
                          is LedgerResult.Error -> newCatError = res.message
                        }
                      }
                    },
                    enabled = !isCreatingCat,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("budget_save_new_category_button"),
                  ) {
                    Text(
                      if (isCreatingCat) AppStrings.tr(lang, "Creating...", "በመፍጠር ላይ...", "Uumamaa jira...")
                      else AppStrings.tr(lang, "Add Category", "ምድብ ጨምር", "Gosa Dabali")
                    )
                  }
                }
              }
            }
          } else {
            TextButton(
              onClick = {
                newCatError = null
                showCreateCategory = true
              },
              modifier = Modifier.heightIn(min = 48.dp).testTag("budget_create_category_button"),
            ) {
              Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(4.dp))
              Text(AppStrings.tr(lang, "Create new category", "አዲስ ምድብ ፍጠር", "Gosa haaraa uumi"))
            }
          }
        }
        MoneyField(
          value = limitText,
          onValueChange = {
            limitText = it
            errorText = null
          },
          label = AppStrings.tr(lang, "Monthly Limit", "ወርሃዊ ገደብ", "Daangaa Ji'aa"),
          isError = errorText != null,
          supportingText = errorText,
          currencyCode = currencyCode,
          testTag = "budget_limit_input",
        )
        Row(
          modifier =
            Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .clickable { rolloverEnabled = !rolloverEnabled }
              .padding(vertical = 4.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(AppStrings.tr(lang, "Carry unused budget to next month", "ያልተጠቀሙትን በጀት ወደ ሚቀጥለው ወር አሸጋግር", "Baajata hin itti fayyadamin gara ji'a itti aanutti dabarsi"), style = MaterialTheme.typography.bodyMedium)
            Text(
              text = AppStrings.tr(lang, "Unspent amount rolls over automatically each period.", "ያልወጣው መጠን በየጊዜው በራስ ሰር ይሸጋገራል።", "Kan hin bahin yeroo hunda ofumaan darba."),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(
            checked = rolloverEnabled,
            onCheckedChange = { rolloverEnabled = it },
            modifier = Modifier.testTag("budget_rollover_switch"),
          )
        }
        Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)) {
          Text(
            text =
              if (existing != null && existing.rolloverSantim > 0L) {
                AppStrings.tr(lang, "Includes +${MoneyMath.formatAmount(existing.rolloverSantim, currencyCode)} rolled over from last period.", "ካለፈው ጊዜ የተሸጋገረ +${MoneyMath.formatAmount(existing.rolloverSantim, currencyCode)} ያካትታል።", "Kan yeroo darbe irraa darbe +${MoneyMath.formatAmount(existing.rolloverSantim, currencyCode)} dabalata.")
              } else {
                AppStrings.tr(lang, "Highlights when nearing or over your limit.", "ወደ ገደብዎ ሲቃረቡ ወይም ሲያልፉ ያሳያል።", "Daangaa yeroo dhiyaattu ykn dabartu agarsiisa.")
              },
            style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.padding(10.dp),
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          val santim = MoneyMath.parseEtbToSantim(limitText)
          when {
            !isOverall && selectedCatId == null -> errorText = AppStrings.tr(lang, "Select or create a category first.", "መጀመሪያ ምድብ ይምረጡ ወይም ይፍጠሩ።", "Dura gosa filadhu ykn uumi.")
            santim == null || santim <= 0L -> errorText = AppStrings.tr(lang, "Enter a valid limit greater than 0.", "ከ0 የሚበልጥ ትክክለኛ ገደብ ያስገቡ።", "Daangaa sirrii 0 ol galchi.")
            else -> {
              scope.launch {
                val res = onSave(if (isOverall) null else selectedCatId, santim, rolloverEnabled)
                if (res is LedgerResult.Success) onDismiss()
                else if (res is LedgerResult.Error) errorText = res.message
              }
            }
          }
        },
        modifier = Modifier.testTag("budget_save_button"),
      ) {
        Text(AppStrings.save(lang))
      }
    },
    dismissButton = {
      Row {
        if (existing != null) {
          TextButton(
            onClick = { onDelete(if (isOverall) null else existing.categoryId) },
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
          ) {
            Text(AppStrings.remove(lang))
          }
        }
        TextButton(onClick = onDismiss) { Text(AppStrings.cancel(lang)) }
      }
    },
  )
}
