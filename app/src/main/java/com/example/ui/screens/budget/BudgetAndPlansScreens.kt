package com.example.ui.screens.budget

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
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
import com.example.ui.components.LedgerProgressBar
import com.example.ui.components.MoneyField
import com.example.ui.components.SixMonthIncomeExpenseChart
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.viewmodel.LedgerUiState
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

@Composable
fun BudgetScreen(
  uiState: LedgerUiState,
  onSaveBudget: suspend (categoryId: Long?, limitSantim: Long) -> LedgerResult<Long>,
  onDeleteBudget: (categoryId: Long?) -> Unit,
  onSetPaydayDay: (Int) -> Unit,
  modifier: Modifier = Modifier,
) {
  val ledgerColors = LocalLedgerColors.current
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
        Column(modifier = Modifier.weight(1f)) {
          Text("Budget", style = MaterialTheme.typography.headlineMedium)
          Text(
            text = uiState.currentPeriod?.rangeLabel ?: "Current month",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        AssistChip(
          onClick = { showStartDayDialog = true },
          leadingIcon = { Icon(Icons.Rounded.CalendarMonth, contentDescription = null) },
          label = { Text("Day ${uiState.settings.paydayStartDay}") },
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
            Text("Overall Monthly Limit", style = MaterialTheme.typography.titleLarge)
            TextButton(
              onClick = { editingBudget = true to overall },
              modifier = Modifier.heightIn(min = 48.dp).testTag("set_overall_budget_button"),
            ) {
              Text(if (overall == null) "Set limit" else "Edit")
            }
          }

          if (overall == null) {
            Text(
              text =
                "Spent ${MoneyMath.formatEtb(uiState.currentPeriodSummary.spending)} " +
                  "of income ${MoneyMath.formatEtb(uiState.currentPeriodSummary.income)}. " +
                  "Set a monthly limit to get 80% and 100% warnings.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          } else {
            val statusText =
              when (overall.threshold) {
                BudgetThreshold.EXCEEDED_100 ->
                  "Exceeded by ${MoneyMath.formatEtb(-overall.remainingSantim)} (${overall.percentWhole}%)"
                BudgetThreshold.WARNING_80 ->
                  "Warning: ${overall.percentWhole}% used · ${MoneyMath.formatEtb(overall.remainingSantim)} left"
                BudgetThreshold.NORMAL ->
                  "${overall.percentWhole}% used · ${MoneyMath.formatEtb(overall.remainingSantim)} left"
              }
            LedgerProgressBar(
              label = "Total spending (incl. Fees)",
              currentSantim = overall.spentSantim,
              limitSantim = overall.limitSantim,
              subtitle = statusText,
            )
          }

          if (uiState.currentPeriodSummary.fees > 0L || uiState.currentPeriodSummary.equbSavings > 0L) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
              Text(
                text = "Fees: ${MoneyMath.formatEtb(uiState.currentPeriodSummary.fees)}",
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              if (uiState.currentPeriodSummary.equbSavings > 0L) {
                Text(
                  text = "Equb savings: ${MoneyMath.formatEtb(uiState.currentPeriodSummary.equbSavings)}",
                  style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                  color = ledgerColors.income,
                )
              }
            }
          }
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
            Text("Category Limits", style = MaterialTheme.typography.titleLarge)
            TextButton(
              onClick = { editingBudget = false to null },
              modifier = Modifier.heightIn(min = 48.dp).testTag("add_category_budget_button"),
            ) {
              Icon(Icons.Rounded.Add, contentDescription = null)
              Spacer(Modifier.width(4.dp))
              Text("Add")
            }
          }

          if (uiState.categoryBudgets.isEmpty()) {
            Text(
              text = "Optionally cap big categories like Food, Transport, Rent, or Airtime.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          } else {
            uiState.categoryBudgets.forEachIndexed { idx, progress ->
              val catName = categoriesById[progress.categoryId]?.name ?: "Category"
              val statusNote =
                when (progress.threshold) {
                  BudgetThreshold.EXCEEDED_100 -> "Over budget (${progress.percentWhole}%)"
                  BudgetThreshold.WARNING_80 -> "80%+ warning · ${MoneyMath.formatEtb(progress.remainingSantim)} left"
                  BudgetThreshold.NORMAL -> "${MoneyMath.formatEtb(progress.remainingSantim)} left"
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
          Text("Spending by Category", style = MaterialTheme.typography.titleLarge)
          Spacer(Modifier.height(14.dp))
          if (slices.isEmpty()) {
            EmptyStateView(
              icon = Icons.Rounded.PieChart,
              title = "No spending this period",
              description = "Record expenses or fees to see the category breakdown chart.",
            )
          } else {
            CategoryDonutChart(
              slices = slices,
              totalSantim = uiState.currentPeriodSummary.spending,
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
          Text("Last 6 Months: Income vs Expense", style = MaterialTheme.typography.titleLarge)
          Spacer(Modifier.height(4.dp))
          Text(
            text = "Transfers, loans, repayments, and Equb payouts are excluded.",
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
      onDelete = { catId ->
        onDeleteBudget(catId)
        editingBudget = null
      },
      onDismiss = { editingBudget = null },
    )
  }
}

@Composable
private fun StartDayDialog(
  currentDay: Int,
  onSave: (Int) -> Unit,
  onDismiss: () -> Unit,
) {
  var sliderValue by remember { mutableFloatStateOf(currentDay.toFloat()) }
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Budget Month Start Day") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "Start on day ${sliderValue.roundToInt()}",
          style = MaterialTheme.typography.titleMedium,
        )
        Text(
          text = "Day 1 is the default. For payday start days 29–31, shorter months automatically clamp to their last day.",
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
      Button(onClick = { onSave(sliderValue.roundToInt()) }) { Text("Save") }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BudgetLimitDialog(
  isOverall: Boolean,
  existing: BudgetProgress?,
  expenseCategories: List<CategoryEntity>,
  existingCategoryIds: Set<Long>,
  onSave: suspend (categoryId: Long?, limitSantim: Long) -> LedgerResult<Long>,
  onDelete: (categoryId: Long?) -> Unit,
  onDismiss: () -> Unit,
) {
  val scope = rememberCoroutineScope()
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
  var limitText by remember {
    mutableStateOf(existing?.let { MoneyMath.santimToInputString(it.limitSantim) }.orEmpty())
  }
  var errorText by remember { mutableStateOf<String?>(null) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(if (isOverall) "Overall Monthly Budget" else if (existing == null) "Add Category Budget" else "Edit Category Budget") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (!isOverall && existing == null) {
          if (selectableCategories.isEmpty()) {
            Text("All active expense categories already have budgets.")
          } else {
            var expanded by remember { mutableStateOf(false) }
            val currentName = selectableCategories.firstOrNull { it.id == selectedCatId }?.name ?: "Select category"
            ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
              OutlinedTextField(
                value = currentName,
                onValueChange = {},
                readOnly = true,
                label = { Text("Category") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable),
              )
              ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                selectableCategories.forEach { cat ->
                  DropdownMenuItem(
                    text = { Text(cat.name) },
                    onClick = {
                      selectedCatId = cat.id
                      expanded = false
                    },
                  )
                }
              }
            }
          }
        }
        MoneyField(
          value = limitText,
          onValueChange = {
            limitText = it
            errorText = null
          },
          label = "Monthly Limit",
          isError = errorText != null,
          supportingText = errorText,
          testTag = "budget_limit_input",
        )
        Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)) {
          Text(
            text = "Highlights at 80% (warning) and 100% (exceeded).",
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
            !isOverall && selectedCatId == null -> errorText = "Select a category."
            santim == null || santim <= 0L -> errorText = "Enter a valid limit greater than 0."
            else -> {
              scope.launch {
                val res = onSave(if (isOverall) null else selectedCatId, santim)
                if (res is LedgerResult.Success) onDismiss()
                else if (res is LedgerResult.Error) errorText = res.message
              }
            }
          }
        },
        modifier = Modifier.testTag("budget_save_button"),
      ) {
        Text("Save")
      }
    },
    dismissButton = {
      Row {
        if (existing != null) {
          TextButton(
            onClick = { onDelete(if (isOverall) null else existing.categoryId) },
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
          ) {
            Text("Remove")
          }
        }
        TextButton(onClick = onDismiss) { Text("Cancel") }
      }
    },
  )
}
