package com.example.ui.screens.transactions

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.AccountEntity
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.TransactionEntity
import com.example.domain.model.TransactionType
import com.example.ui.components.EmptyStateView
import com.example.ui.screens.home.TransactionRowItem
import com.example.ui.theme.LocalLedgerColors
import com.example.ui.util.AppStrings
import com.example.ui.util.DateFormatHelper
import com.example.ui.util.LocalAppLanguage
import com.example.ui.viewmodel.DateRangeFilter
import com.example.ui.viewmodel.LedgerUiState
import com.example.ui.viewmodel.TransactionFilters

@Composable
fun TransactionsScreen(
  uiState: LedgerUiState,
  onQueryChange: (String) -> Unit,
  onFiltersChange: ((TransactionFilters) -> TransactionFilters) -> Unit,
  onResetFilters: () -> Unit,
  onTransactionClick: (TransactionEntity) -> Unit,
  modifier: Modifier = Modifier,
) {
  val ledgerColors = LocalLedgerColors.current
  val lang = LocalAppLanguage.current
  val accountsById = remember(uiState.accounts) { uiState.accounts.associateBy { it.id } }
  val categoriesById = remember(uiState.categories) { uiState.categories.associateBy { it.id } }
  var showFilterDialog by remember { mutableStateOf(false) }

  val grouped =
    remember(uiState.filteredTransactions) {
      uiState.filteredTransactions.groupBy { DateFormatHelper.startOfDay(it.occurredAt) }
    }

  Column(modifier = modifier.fillMaxSize()) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Text(
        text = AppStrings.tr(lang, "Transactions", "ግብይቶች", "Daldala"),
        style = MaterialTheme.typography.headlineMedium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f).padding(end = 8.dp),
      )
      IconButton(
        onClick = { showFilterDialog = true },
        modifier = Modifier.testTag("tx_open_filters_button"),
      ) {
        Icon(
          Icons.Rounded.FilterList,
          contentDescription = AppStrings.tr(lang, "Filter transactions", "ግብይቶችን አጣራ", "Daldala calali"),
          tint =
            if (uiState.filters.hasActiveFilter) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }

    OutlinedTextField(
      value = uiState.filters.query,
      onValueChange = onQueryChange,
      placeholder = { Text(AppStrings.tr(lang, "Search merchant, note, reference, account...", "ነጋዴ፣ ማስታወሻ፣ ማጣቀሻ፣ ሂሳብ ፈልግ...", "Daldalaa, yaadannoo, wabii, herrega barbaadi...")) },
      leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
      trailingIcon = {
        if (uiState.filters.query.isNotEmpty()) {
          IconButton(onClick = { onQueryChange("") }) {
            Icon(Icons.Rounded.Close, contentDescription = AppStrings.tr(lang, "Clear search", "ፍለጋ አጽዳ", "Barbaada haqi"))
          }
        }
      },
      singleLine = true,
      shape = RoundedCornerShape(16.dp),
      modifier =
        Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp)
          .testTag("tx_search_input"),
    )

    Spacer(Modifier.height(8.dp))
    Row(
      modifier =
        Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState())
          .padding(horizontal = 16.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      listOf(
        null to AppStrings.all(lang),
        TransactionType.EXPENSE to AppStrings.txType(TransactionType.EXPENSE, lang),
        TransactionType.INCOME to AppStrings.income(lang),
        TransactionType.TRANSFER to AppStrings.txType(TransactionType.TRANSFER, lang),
      ).forEach { (type, label) ->
        FilterChip(
          selected = uiState.filters.type == type,
          onClick = { onFiltersChange { it.copy(type = type) } },
          label = { Text(label) },
          modifier = Modifier.heightIn(min = 48.dp),
        )
      }
      FilterChip(
        selected = uiState.filters.dateRange != DateRangeFilter.ALL,
        onClick = { showFilterDialog = true },
        label = { Text(AppStrings.dateRangeFilter(uiState.filters.dateRange, lang)) },
        modifier = Modifier.heightIn(min = 48.dp),
      )
      if (uiState.filters.hasActiveFilter) {
        TextButton(onClick = onResetFilters, modifier = Modifier.heightIn(min = 48.dp)) {
          Text(AppStrings.reset(lang))
        }
      }
    }

    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(top = 8.dp, bottom = 104.dp, start = 16.dp, end = 16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      if (grouped.isEmpty()) {
        item {
          EmptyStateView(
            icon = Icons.Rounded.SearchOff,
            title = if (uiState.filters.hasActiveFilter) AppStrings.tr(lang, "No matching entries", "ተዛማጅ ግብይት አልተገኘም", "Daldalli walsimu hin argamne") else AppStrings.tr(lang, "No transactions yet", "ገና ምንም ግብይቶች የሉም", "Amma daldalli hin jiru"),
            description =
              if (uiState.filters.hasActiveFilter) AppStrings.tr(lang, "Try clearing your search or filters.", "ፍለጋውን ወይም ማጣሪያውን ለማጽዳት ይሞክሩ።", "Barbaada ykn calaltuu haquuf yaali.")
              else AppStrings.tr(lang, "Use the Add button to record your first income, expense, or transfer.", "የመጀመሪያውን ገቢ፣ ወጪ ወይም ማስተላለፍ ለመመዝገብ የመደመር አዝራሩን ይጠቀሙ።", "Galii, baasii ykn dabarsa jalqabaa galmeessuuf mallattoo + fayyadami."),
            actionLabel = if (uiState.filters.hasActiveFilter) AppStrings.tr(lang, "Clear filters", "ማጣሪያ አጽዳ", "Calaltuu haqi") else null,
            onAction = if (uiState.filters.hasActiveFilter) onResetFilters else null,
          )
        }
      } else {
        grouped.forEach { (dayStart, dayTxs) ->
          item(key = "day_$dayStart") {
            Column {
              Text(
                text = DateFormatHelper.formatDayHeading(dayStart),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp),
              )
              Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
              ) {
                Column {
                  dayTxs.forEachIndexed { idx, tx ->
                    TransactionRowItem(
                      tx = tx,
                      accountsById = accountsById,
                      categoriesById = categoriesById,
                      incomeColor = ledgerColors.income,
                      expenseColor = ledgerColors.expense,
                      transferColor = ledgerColors.transfer,
                      onClick = { onTransactionClick(tx) },
                    )
                    if (idx < dayTxs.lastIndex) {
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
    }
  }

  if (showFilterDialog) {
    TransactionFilterDialog(
      filters = uiState.filters,
      accounts = uiState.accounts,
      categories = uiState.categories,
      onApply = { updated ->
        onFiltersChange { updated }
        showFilterDialog = false
      },
      onReset = {
        onResetFilters()
        showFilterDialog = false
      },
      onDismiss = { showFilterDialog = false },
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TransactionFilterDialog(
  filters: TransactionFilters,
  accounts: List<AccountEntity>,
  categories: List<CategoryEntity>,
  onApply: (TransactionFilters) -> Unit,
  onReset: () -> Unit,
  onDismiss: () -> Unit,
) {
  val lang = LocalAppLanguage.current
  var accountId by remember { mutableStateOf(filters.accountId) }
  var categoryId by remember { mutableStateOf(filters.categoryId) }
  var type by remember { mutableStateOf(filters.type) }
  var dateRange by remember { mutableStateOf(filters.dateRange) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(AppStrings.tr(lang, "Filter Transactions", "ግብይቶችን አጣራ", "Daldala Calali")) },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        FilterDropdown(
          label = AppStrings.account(lang),
          options = listOf(null to AppStrings.tr(lang, "All accounts", "ሁሉም ሂሳቦች", "Herrega hunda")) + accounts.map { it.id to it.name },
          selectedKey = accountId,
          onSelected = { accountId = it },
        )
        FilterDropdown(
          label = AppStrings.category(lang),
          options = listOf(null to AppStrings.tr(lang, "All categories", "ሁሉም ምድቦች", "Gosa hunda")) + categories.map { it.id to "${it.name} (${AppStrings.categoryKind(it.kind, lang)})" },
          selectedKey = categoryId,
          onSelected = { categoryId = it },
        )
        FilterDropdown(
          label = AppStrings.type(lang),
          options = listOf(null to AppStrings.tr(lang, "All types", "ሁሉም ዓይነቶች", "Gosa hunda")) + TransactionType.entries.map { it to AppStrings.txType(it, lang) },
          selectedKey = type,
          onSelected = { type = it },
        )
        FilterDropdown(
          label = AppStrings.tr(lang, "Date range", "የቀን ክልል", "Daangaa guyyaa"),
          options = DateRangeFilter.entries.map { it to AppStrings.dateRangeFilter(it, lang) },
          selectedKey = dateRange,
          onSelected = { dateRange = it ?: DateRangeFilter.ALL },
        )
      }
    },
    confirmButton = {
      TextButton(
        onClick = {
          onApply(
            filters.copy(
              accountId = accountId,
              categoryId = categoryId,
              type = type,
              dateRange = dateRange,
            )
          )
        }
      ) {
        Text(AppStrings.apply(lang))
      }
    },
    dismissButton = {
      Row {
        TextButton(onClick = onReset) { Text(AppStrings.reset(lang)) }
        Spacer(Modifier.width(4.dp))
        TextButton(onClick = onDismiss) { Text(AppStrings.cancel(lang)) }
      }
    },
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> FilterDropdown(
  label: String,
  options: List<Pair<T, String>>,
  selectedKey: T,
  onSelected: (T) -> Unit,
) {
  var expanded by remember { mutableStateOf(false) }
  val currentLabel = options.firstOrNull { it.first == selectedKey }?.second ?: options.first().second
  ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
    OutlinedTextField(
      value = currentLabel,
      onValueChange = {},
      readOnly = true,
      label = { Text(label) },
      trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
      modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable),
    )
    ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
      options.forEach { (key, text) ->
        DropdownMenuItem(
          text = { Text(text) },
          onClick = {
            onSelected(key)
            expanded = false
          },
        )
      }
    }
  }
}
