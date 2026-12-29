package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.entity.AccountEntity
import com.example.data.local.entity.BillEntity
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.DebtEntity
import com.example.data.local.entity.DebtRepaymentEntity
import com.example.data.local.entity.EqubEntity
import com.example.data.local.entity.EqubPaymentEntity
import com.example.data.local.entity.PendingSmsEntity
import com.example.data.local.entity.SavingsContributionEntity
import com.example.data.local.entity.SavingsGoalEntity
import com.example.data.local.entity.SmsTemplateEntity
import com.example.data.local.entity.TransactionEntity
import com.example.data.local.prefs.AppSettings
import com.example.data.local.prefs.SettingsDataStore
import com.example.data.repository.BackupRepository
import com.example.data.repository.LedgerRepository
import com.example.data.repository.LedgerRepository.Companion.toRecord
import com.example.data.repository.LedgerRepository.Companion.toSnapshot
import com.example.data.repository.LedgerResult
import com.example.data.repository.PlansRepository
import com.example.data.repository.SmsIngestOutcome
import com.example.data.repository.SmsPlanLink
import com.example.domain.backup.BackupSnapshot
import com.example.domain.ledger.BalanceCalculator
import com.example.domain.ledger.BudgetCalculator
import com.example.domain.ledger.BudgetPeriod
import com.example.domain.ledger.BudgetProgress
import com.example.domain.ledger.MonthlyCashFlowPoint
import com.example.domain.model.AccountType
import com.example.domain.model.AppLanguage
import com.example.domain.model.CalendarMode
import com.example.domain.model.CategoryKind
import com.example.domain.model.DebtDirection
import com.example.domain.model.EqubPaymentKind
import com.example.domain.model.Frequency
import com.example.domain.model.PendingSmsSource
import com.example.domain.model.PeriodSummary
import com.example.domain.model.SmsDirection
import com.example.domain.model.ThemeMode
import com.example.domain.model.TransactionSource
import com.example.domain.model.TransactionType
import com.example.domain.report.MonthlyComparisonReport
import com.example.domain.report.MonthlyReportCalculator
import com.example.platform.report.MonthlyReportPdfGenerator
import com.example.ui.util.DateFormatHelper
import com.example.domain.sms.AiParsedSmsDraft
import com.example.domain.sms.AiTemplateDraft
import com.example.domain.sms.SmsParseResult
import com.example.platform.ai.AiSmsAssistant
import com.example.platform.notifications.BudgetAlertEvaluator
import com.example.platform.notifications.NotificationHelper
import com.example.platform.notifications.ReminderScheduler
import com.example.platform.security.AppLockManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AiSmsMode { PARSE, DRAFT_TEMPLATE }

sealed interface AiSmsUiState {
  data object Idle : AiSmsUiState
  data class Loading(val smsId: Long, val mode: AiSmsMode) : AiSmsUiState
  data class Error(val smsId: Long, val message: String) : AiSmsUiState
}

enum class DateRangeFilter(val label: String) {
  ALL("All dates"),
  THIS_PERIOD("This month"),
  LAST_7_DAYS("Last 7 days"),
  LAST_30_DAYS("Last 30 days"),
}

data class TransactionFilters(
  val query: String = "",
  val accountId: Long? = null,
  val categoryId: Long? = null,
  val type: TransactionType? = null,
  val dateRange: DateRangeFilter = DateRangeFilter.ALL,
) {
  val hasActiveFilter: Boolean
    get() =
      query.isNotBlank() ||
        accountId != null ||
        categoryId != null ||
        type != null ||
        dateRange != DateRangeFilter.ALL
}

data class LedgerUiState(
  val accounts: List<AccountEntity> = emptyList(),
  val activeAccounts: List<AccountEntity> = emptyList(),
  val accountBalances: Map<Long, Long> = emptyMap(),
  val totalBalance: Long = 0L,
  val categories: List<CategoryEntity> = emptyList(),
  val transactions: List<TransactionEntity> = emptyList(),
  val recentTransactions: List<TransactionEntity> = emptyList(),
  val filteredTransactions: List<TransactionEntity> = emptyList(),
  val currentPeriodSummary: PeriodSummary = PeriodSummary(0L, 0L, 0L, 0L),
  val currentPeriodSpendingByCategory: Map<Long, Long> = emptyMap(),
  val currentPeriodIncomeByCategory: Map<Long, Long> = emptyMap(),
  val currentPeriod: BudgetPeriod? = null,
  val daysRemainingInPeriod: Int = 1,
  val overallBudget: BudgetProgress? = null,
  val categoryBudgets: List<BudgetProgress> = emptyList(),
  val monthlyReport: MonthlyComparisonReport? = null,
  val sixMonthSeries: List<MonthlyCashFlowPoint> = emptyList(),
  val activeBills: List<BillEntity> = emptyList(),
  val activeGoals: List<SavingsGoalEntity> = emptyList(),
  val goalContributions: List<SavingsContributionEntity> = emptyList(),
  val activeEqubs: List<EqubEntity> = emptyList(),
  val equbPayments: List<EqubPaymentEntity> = emptyList(),
  val debts: List<DebtEntity> = emptyList(),
  val debtRepayments: List<DebtRepaymentEntity> = emptyList(),
  val pendingSmsCount: Int = 0,
  val pendingSmsItems: List<PendingSmsEntity> = emptyList(),
  val smsTemplates: List<SmsTemplateEntity> = emptyList(),
  val filters: TransactionFilters = TransactionFilters(),
  val settings: AppSettings = AppSettings(),
  val feesCategoryId: Long? = null,
  val isLoaded: Boolean = false,
) {
  val customAccountTypes: List<String>
    get() {
      val builtInLower = AccountType.entries.map { it.displayName.lowercase() }.toSet()
      val seen = mutableSetOf<String>()
      return (settings.customAccountTypes + accounts.mapNotNull { it.customTypeLabel })
        .map { it.trim() }
        .filter { it.isNotEmpty() && it.lowercase() !in builtInLower && seen.add(it.lowercase()) }
    }
}

private data class PlansBundle(
  val budgets: List<com.example.data.local.entity.BudgetEntity>,
  val bills: List<BillEntity>,
  val goals: List<SavingsGoalEntity>,
  val contributions: List<SavingsContributionEntity>,
  val equbs: List<EqubEntity>,
  val equbPayments: List<EqubPaymentEntity>,
  val debts: List<DebtEntity>,
  val debtRepayments: List<DebtRepaymentEntity>,
)

class LedgerViewModel(
  private val app: Application,
  private val repository: LedgerRepository,
  private val plansRepository: PlansRepository,
  private val backupRepository: BackupRepository,
  private val settingsDataStore: SettingsDataStore,
  val lockManager: AppLockManager,
  private val aiSmsAssistant: AiSmsAssistant,
) : ViewModel() {

  private val _filters = MutableStateFlow(TransactionFilters())
  private val _message = MutableStateFlow<String?>(null)
  val message: StateFlow<String?> = _message

  private val _aiSmsState = MutableStateFlow<AiSmsUiState>(AiSmsUiState.Idle)
  val aiSmsState: StateFlow<AiSmsUiState> = _aiSmsState

  val isLocked: StateFlow<Boolean> = lockManager.isLocked

  private val plansFlow =
    combine(
      combine(repository.budgets, plansRepository.activeBills) { b, bills -> b to bills },
      combine(plansRepository.activeGoals, plansRepository.allContributions) { g, c -> g to c },
      combine(plansRepository.activeEqubs, plansRepository.allEqubPayments) { e, p -> e to p },
      combine(plansRepository.debts, plansRepository.allDebtRepayments) { d, r -> d to r },
    ) { (budgets, bills), (goals, contribs), (equbs, equbPays), (debts, debtReps) ->
      PlansBundle(budgets, bills, goals, contribs, equbs, equbPays, debts, debtReps)
    }

  private data class DerivedLedgerState(
    val accounts: List<AccountEntity>,
    val activeAccounts: List<AccountEntity>,
    val accountBalances: Map<Long, Long>,
    val totalBalance: Long,
    val categories: List<CategoryEntity>,
    val transactions: List<TransactionEntity>,
    val recentTransactions: List<TransactionEntity>,
    val currentPeriodSummary: PeriodSummary,
    val currentPeriodSpendingByCategory: Map<Long, Long>,
    val currentPeriodIncomeByCategory: Map<Long, Long>,
    val currentPeriod: BudgetPeriod,
    val daysRemainingInPeriod: Int,
    val overallBudget: BudgetProgress?,
    val categoryBudgets: List<BudgetProgress>,
    val monthlyReport: MonthlyComparisonReport,
    val sixMonthSeries: List<MonthlyCashFlowPoint>,
    val plans: PlansBundle,
    val inboxItems: List<PendingSmsEntity>,
    val templates: List<SmsTemplateEntity>,
    val settings: AppSettings,
    val feesCategoryId: Long?,
    val accountNamesLower: Map<Long, String>,
    val categoryNamesLower: Map<Long, String>,
    val computedAtMillis: Long,
  )

  private val derivedLedgerFlow =
    combine(
      repository.accounts,
      repository.categories,
      repository.transactions,
      combine(repository.pendingSmsItems, repository.smsTemplates) { inbox, templates -> inbox to templates },
      combine(settingsDataStore.settings, plansFlow) { settings, plans -> settings to plans },
    ) { accounts, categories, transactions, (inboxItems, templates), (settings, plans) ->
      lockManager.onSettingsLoaded(settings.appLockEnabled)
      DateFormatHelper.configure(settings.calendarMode, settings.appLanguage)

      val accountsById = accounts.associateBy { it.id }
      val primaryCode = settings.primaryCurrency.code
      val rate = settings.usdToEtbRateSantim

      val snapshots = accounts.map { it.toSnapshot() }
      val records = transactions.map { it.toRecord() }
      val balances = BalanceCalculator.calculateAllBalances(snapshots, records)
      val activeAccounts = accounts.filterNot { it.archived }
      val total =
        activeAccounts.sumOf { acc ->
          val bal = balances[acc.id] ?: acc.openingBalance
          com.example.domain.money.MoneyMath.convertAmount(bal, acc.currency, primaryCode, rate)
        }
      val convertedRecords =
        records.map { rec ->
          val accCurrency = accountsById[rec.accountId]?.currency ?: com.example.domain.money.MoneyMath.CURRENCY_CODE
          if (accCurrency.equals(primaryCode, ignoreCase = true)) rec
          else rec.copy(
            amount = com.example.domain.money.MoneyMath.convertAmount(rec.amount, accCurrency, primaryCode, rate),
            fee = com.example.domain.money.MoneyMath.convertAmount(rec.fee, accCurrency, primaryCode, rate),
          )
        }
      val feesCategoryId = categories.firstOrNull { it.isSystemFees }?.id

      val now = System.currentTimeMillis()
      val period = BudgetCalculator.currentPeriod(now, settings.paydayStartDay)
      val prevPeriod = BudgetCalculator.previousPeriod(period, settings.paydayStartDay)
      val daysLeft = BudgetCalculator.daysRemainingInPeriod(period, now)

      val periodRecords = convertedRecords.filter { it.occurredAt in period.startMillis until period.endMillisExclusive }
      val prevPeriodRecords = convertedRecords.filter { it.occurredAt in prevPeriod.startMillis until prevPeriod.endMillisExclusive }

      val summary = BalanceCalculator.summarizePeriod(periodRecords)
      val prevSummary = BalanceCalculator.summarizePeriod(prevPeriodRecords)
      val spendByCat = BalanceCalculator.spendingByCategory(periodRecords, feesCategoryId)
      val prevSpendByCat = BalanceCalculator.spendingByCategory(prevPeriodRecords, feesCategoryId)
      val incomeByCat = BalanceCalculator.incomeByCategory(periodRecords)

      val overallBudgetRow = plans.budgets.firstOrNull { it.categoryId == null }
      val overallProgress =
        overallBudgetRow?.let { row ->
          val rollover =
            BudgetCalculator.rolloverFromPrevious(
              baseLimitSantim = row.limitAmount,
              previousSpentSantim = prevSummary.spending,
              rolloverEnabled = row.rolloverEnabled,
            )
          BudgetProgress(
            categoryId = null,
            limitSantim = row.limitAmount + rollover,
            spentSantim = summary.spending,
            baseLimitSantim = row.limitAmount,
            rolloverSantim = rollover,
            rolloverEnabled = row.rolloverEnabled,
          )
        }
      val categoryProgress =
        plans.budgets
          .filter { it.categoryId != null }
          .map { row ->
            val rollover =
              BudgetCalculator.rolloverFromPrevious(
                baseLimitSantim = row.limitAmount,
                previousSpentSantim = prevSpendByCat[row.categoryId] ?: 0L,
                rolloverEnabled = row.rolloverEnabled,
              )
            BudgetProgress(
              categoryId = row.categoryId,
              limitSantim = row.limitAmount + rollover,
              spentSantim = spendByCat[row.categoryId] ?: 0L,
              baseLimitSantim = row.limitAmount,
              rolloverSantim = rollover,
              rolloverEnabled = row.rolloverEnabled,
            )
          }
          .sortedByDescending { it.ratio }

      val monthlyReport =
        MonthlyReportCalculator.build(
          transactions = convertedRecords,
          currentPeriod = period,
          previousPeriod = prevPeriod,
          categoryNames = categories.associate { it.id to it.name },
          counterpartiesByTxId = transactions.associate { it.id to it.counterparty },
          feesCategoryId = feesCategoryId,
        )

      val sixMonth = BudgetCalculator.cashFlowSeries(convertedRecords, now, settings.paydayStartDay, count = 6)

      DerivedLedgerState(
        accounts = accounts,
        activeAccounts = activeAccounts,
        accountBalances = balances,
        totalBalance = total,
        categories = categories,
        transactions = transactions,
        recentTransactions = transactions.take(8),
        currentPeriodSummary = summary,
        currentPeriodSpendingByCategory = spendByCat,
        currentPeriodIncomeByCategory = incomeByCat,
        currentPeriod = period,
        daysRemainingInPeriod = daysLeft,
        overallBudget = overallProgress,
        categoryBudgets = categoryProgress,
        monthlyReport = monthlyReport,
        sixMonthSeries = sixMonth,
        plans = plans,
        inboxItems = inboxItems,
        templates = templates,
        settings = settings,
        feesCategoryId = feesCategoryId,
        accountNamesLower = accounts.associate { it.id to it.name.lowercase() },
        categoryNamesLower = categories.associate { it.id to it.name.lowercase() },
        computedAtMillis = now,
      )
    }.flowOn(Dispatchers.Default)

  val uiState: StateFlow<LedgerUiState> =
    combine(derivedLedgerFlow, _filters) { derived, filters ->
      val filtered =
        applyFilters(
          transactions = derived.transactions,
          filters = filters,
          periodStart = derived.currentPeriod.startMillis,
          periodEnd = derived.currentPeriod.endMillisExclusive,
          now = derived.computedAtMillis,
          accountNames = derived.accountNamesLower,
          categoryNames = derived.categoryNamesLower,
        )

      LedgerUiState(
        accounts = derived.accounts,
        activeAccounts = derived.activeAccounts,
        accountBalances = derived.accountBalances,
        totalBalance = derived.totalBalance,
        categories = derived.categories,
        transactions = derived.transactions,
        recentTransactions = derived.recentTransactions,
        filteredTransactions = filtered,
        currentPeriodSummary = derived.currentPeriodSummary,
        currentPeriodSpendingByCategory = derived.currentPeriodSpendingByCategory,
        currentPeriodIncomeByCategory = derived.currentPeriodIncomeByCategory,
        currentPeriod = derived.currentPeriod,
        daysRemainingInPeriod = derived.daysRemainingInPeriod,
        overallBudget = derived.overallBudget,
        categoryBudgets = derived.categoryBudgets,
        monthlyReport = derived.monthlyReport,
        sixMonthSeries = derived.sixMonthSeries,
        activeBills = derived.plans.bills,
        activeGoals = derived.plans.goals,
        goalContributions = derived.plans.contributions,
        activeEqubs = derived.plans.equbs,
        equbPayments = derived.plans.equbPayments,
        debts = derived.plans.debts,
        debtRepayments = derived.plans.debtRepayments,
        pendingSmsCount = derived.inboxItems.size,
        pendingSmsItems = derived.inboxItems,
        smsTemplates = derived.templates,
        filters = filters,
        settings = derived.settings,
        feesCategoryId = derived.feesCategoryId,
        isLoaded = true,
      )
    }
      .flowOn(Dispatchers.Default)
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LedgerUiState(),
      )

  fun clearMessage() {
    _message.value = null
  }

  fun updateQuery(query: String) {
    _filters.value = _filters.value.copy(query = query)
  }

  fun updateFilters(transform: (TransactionFilters) -> TransactionFilters) {
    _filters.value = transform(_filters.value)
  }

  fun resetFilters() {
    _filters.value = TransactionFilters()
  }

  suspend fun saveAccount(
    id: Long = 0L,
    name: String,
    type: AccountType,
    openingBalance: Long,
    senderIdsRaw: String,
    archived: Boolean = false,
    customTypeLabel: String? = null,
    iconKey: String? = null,
    colorHex: Long? = null,
    currency: String = "ETB",
  ): LedgerResult<Long> {
    val cleanCustomType =
      customTypeLabel?.trim()?.replace(Regex("\\s+"), " ")?.takeIf { it.isNotEmpty() }?.take(32)
    val result =
      repository.saveAccount(
        id = id,
        name = name,
        type = type,
        openingBalance = openingBalance,
        senderIdsRaw = senderIdsRaw,
        archived = archived,
        customTypeLabel = cleanCustomType,
        iconKey = iconKey,
        colorHex = colorHex,
        currency = currency,
      )
    if (result is LedgerResult.Success) {
      if (cleanCustomType != null && AccountType.entries.none { it.displayName.equals(cleanCustomType, ignoreCase = true) }) {
        settingsDataStore.addCustomAccountType(cleanCustomType)
      }
      _message.value = if (id == 0L) "Account added." else "Account updated."
    }
    return result
  }

  suspend fun addCustomAccountType(rawLabel: String): LedgerResult<String> {
    val clean = rawLabel.trim().replace(Regex("\\s+"), " ").take(32)
    if (clean.isEmpty()) return LedgerResult.Error("Enter a type name.")
    val matchedBuiltIn = AccountType.entries.firstOrNull { it.displayName.equals(clean, ignoreCase = true) }
    if (matchedBuiltIn != null) return LedgerResult.Success(matchedBuiltIn.displayName)
    settingsDataStore.addCustomAccountType(clean)
    return LedgerResult.Success(clean)
  }

  suspend fun removeCustomAccountType(label: String): LedgerResult<Unit> {
    val inUseCount = uiState.value.accounts.count { it.customTypeLabel.equals(label, ignoreCase = true) }
    if (inUseCount > 0) {
      return LedgerResult.Error("\"$label\" is used by $inUseCount account${if (inUseCount == 1) "" else "s"}.")
    }
    settingsDataStore.removeCustomAccountType(label)
    _message.value = "Removed \"$label\"."
    return LedgerResult.Success(Unit)
  }

  fun toggleAccountArchived(account: AccountEntity) {
    viewModelScope.launch {
      val result = repository.setAccountArchived(account.id, !account.archived)
      _message.value =
        when (result) {
          is LedgerResult.Success ->
            if (!account.archived) "${account.name} archived." else "${account.name} restored."
          is LedgerResult.Error -> result.message
        }
    }
  }

  fun deleteAccountIfEmpty(accountId: Long) {
    viewModelScope.launch {
      val result = repository.deleteAccountIfEmpty(accountId)
      _message.value =
        when (result) {
          is LedgerResult.Success -> "Account deleted."
          is LedgerResult.Error -> result.message
        }
    }
  }

  suspend fun saveCategory(
    id: Long = 0L,
    name: String,
    kind: CategoryKind,
    icon: String,
    colorHex: Long,
    archived: Boolean = false,
  ): LedgerResult<Long> {
    val result = repository.saveCategory(id, name, kind, icon, colorHex, archived)
    if (result is LedgerResult.Success) {
      _message.value = if (id == 0L) "Category added." else "Category updated."
    }
    return result
  }

  suspend fun saveTransaction(
    id: Long = 0L,
    accountId: Long,
    toAccountId: Long? = null,
    type: TransactionType,
    amount: Long,
    fee: Long = 0L,
    categoryId: Long? = null,
    counterparty: String? = null,
    note: String? = null,
    occurredAt: Long = System.currentTimeMillis(),
    reference: String? = null,
  ): LedgerResult<Long> {
    val result =
      repository.saveTransaction(
        id = id,
        accountId = accountId,
        toAccountId = toAccountId,
        type = type,
        amount = amount,
        fee = fee,
        categoryId = categoryId,
        counterparty = counterparty,
        note = note,
        occurredAt = occurredAt,
        reference = reference,
        source = TransactionSource.MANUAL,
      )
    if (result is LedgerResult.Success) {
      _message.value = if (id == 0L) "Entry saved." else "Entry updated."
      checkBudgetAlertsNow()
    }
    return result
  }

  fun deleteTransaction(id: Long) {
    viewModelScope.launch {
      repository.deleteTransaction(id)
      _message.value = "Transaction deleted."
    }
  }

  suspend fun lookupLastCategoryForCounterparty(counterparty: String?): Long? =
    repository.lastCategoryForCounterparty(counterparty)

  suspend fun saveSmsTemplate(
    id: Long = 0L,
    senderId: String,
    name: String,
    pattern: String,
    direction: SmsDirection,
    sampleBody: String,
    defaultAccountId: Long?,
    enabled: Boolean,
  ): LedgerResult<Long> {
    val result =
      repository.saveSmsTemplate(id, senderId, name, pattern, direction, sampleBody, defaultAccountId, enabled)
    if (result is LedgerResult.Success) {
      _message.value = if (id == 0L) "SMS template saved." else "SMS template updated."
    }
    return result
  }

  fun deleteSmsTemplate(template: SmsTemplateEntity) {
    viewModelScope.launch {
      repository.deleteSmsTemplate(template)
      _message.value = "Template deleted."
    }
  }

  fun setSmsTemplateEnabled(template: SmsTemplateEntity, enabled: Boolean) {
    viewModelScope.launch { repository.setSmsTemplateEnabled(template, enabled) }
  }

  suspend fun previewPasteSms(sender: String, body: String): SmsParseResult =
    repository.previewPasteSms(sender, body)

  suspend fun isSmsAlreadyCaptured(sender: String, body: String): Boolean =
    repository.isSmsAlreadyCaptured(sender, body)

  suspend fun ingestPasteSms(sender: String, body: String): SmsIngestOutcome {
    val outcome =
      repository.ingestSms(
        sender = sender,
        body = body,
        receivedAt = System.currentTimeMillis(),
        source = PendingSmsSource.PASTE,
      )
    _message.value =
      when (outcome) {
        is SmsIngestOutcome.QueuedPending -> "Parsed and added to Review inbox."
        is SmsIngestOutcome.QueuedUnrecognised -> "Added as Unrecognised in Review inbox."
        SmsIngestOutcome.DiscardedUnknownSender ->
          "Sender \"$sender\" is not configured on any account or template."
        SmsIngestOutcome.DuplicateSms -> "Duplicate SMS — already in inbox or confirmed."
      }
    return outcome
  }

  suspend fun confirmPendingSms(
    pendingId: Long,
    accountId: Long,
    toAccountId: Long?,
    type: TransactionType,
    amount: Long,
    fee: Long,
    categoryId: Long?,
    counterparty: String?,
    note: String?,
    occurredAt: Long,
    reference: String?,
    adjustToReportedBalance: Long? = null,
  ): LedgerResult<Long> {
    val result =
      repository.confirmPendingSms(
        pendingId = pendingId,
        accountId = accountId,
        toAccountId = toAccountId,
        type = type,
        amount = amount,
        fee = fee,
        categoryId = categoryId,
        counterparty = counterparty,
        note = note,
        occurredAt = occurredAt,
        reference = reference,
        adjustToReportedBalance = adjustToReportedBalance,
      )
    if (result is LedgerResult.Success) {
      _message.value =
        if (adjustToReportedBalance != null) "Transaction confirmed and balance matched to SMS."
        else "Transaction confirmed and saved."
      checkBudgetAlertsNow()
    }
    return result
  }

  fun ignorePendingSms(pendingId: Long) {
    viewModelScope.launch {
      repository.ignorePendingSms(pendingId)
      _message.value = "SMS ignored."
    }
  }

  fun saveBalanceAdjustment(
    accountId: Long,
    differenceSantim: Long,
    note: String,
    reference: String? = null,
  ) {
    viewModelScope.launch {
      val result = repository.saveBalanceAdjustment(accountId, differenceSantim, note, reference)
      _message.value =
        when (result) {
          is LedgerResult.Success -> "Balance adjustment saved."
          is LedgerResult.Error -> result.message
        }
    }
  }

  suspend fun saveBudget(
    categoryId: Long?,
    limitSantim: Long,
    rolloverEnabled: Boolean = false,
  ): LedgerResult<Long> {
    val result = repository.saveBudget(categoryId, limitSantim, rolloverEnabled)
    if (result is LedgerResult.Success) {
      _message.value = if (categoryId == null) "Overall monthly budget saved." else "Category budget saved."
      checkBudgetAlertsNow()
    }
    return result
  }

  fun deleteBudget(categoryId: Long?) {
    viewModelScope.launch {
      repository.deleteBudget(categoryId)
      _message.value = "Budget removed."
    }
  }

  fun setCalendarMode(mode: CalendarMode) {
    viewModelScope.launch {
      DateFormatHelper.calendarMode = mode
      settingsDataStore.setCalendarMode(mode)
    }
  }

  fun setAppLanguage(language: AppLanguage) {
    viewModelScope.launch {
      DateFormatHelper.appLanguage = language
      settingsDataStore.setAppLanguage(language)
    }
  }

  fun toggleAllBalances() {
    viewModelScope.launch {
      settingsDataStore.toggleAllBalances()
    }
  }

  fun toggleAccountBalanceVisibility(accountId: Long) {
    viewModelScope.launch {
      settingsDataStore.toggleAccountBalanceVisibility(accountId)
    }
  }

  fun setPrimaryCurrency(currency: com.example.domain.model.AppCurrency) {
    viewModelScope.launch {
      settingsDataStore.setPrimaryCurrency(currency)
    }
  }

  fun setUsdToEtbRateSantim(rateSantim: Long) {
    viewModelScope.launch {
      settingsDataStore.setUsdToEtbRateSantim(rateSantim)
      _message.value = "Exchange rate updated."
    }
  }

  suspend fun generateMonthlyReportPdf(): LedgerResult<ByteArray> =
    withContext(Dispatchers.Default) {
      val state = uiState.value
      val report = state.monthlyReport ?: return@withContext LedgerResult.Error("No report data available yet.")
      try {
        val bytes =
          MonthlyReportPdfGenerator.generatePdfBytes(
            report = report,
            accounts = state.accounts,
            accountBalances = state.accountBalances,
            totalBalance = state.totalBalance,
          )
        LedgerResult.Success(bytes)
      } catch (e: Exception) {
        LedgerResult.Error(e.message ?: "Failed to create PDF report.")
      }
    }

  fun setAppLockEnabled(enabled: Boolean) {
    viewModelScope.launch {
      settingsDataStore.setAppLockEnabled(enabled)
      if (!enabled) lockManager.unlock()
      _message.value = if (enabled) "App lock enabled." else "App lock disabled."
    }
  }

  fun setPaydayStartDay(day: Int) {
    viewModelScope.launch {
      settingsDataStore.setPaydayStartDay(day)
      _message.value = "Budget month starts on day ${day.coerceIn(1, 31)}."
    }
  }

  fun setThemeMode(mode: ThemeMode) {
    viewModelScope.launch { settingsDataStore.setThemeMode(mode) }
  }

  private fun applyFilters(
    transactions: List<TransactionEntity>,
    filters: TransactionFilters,
    periodStart: Long,
    periodEnd: Long,
    now: Long,
    accountNames: Map<Long, String>,
    categoryNames: Map<Long, String>,
  ): List<TransactionEntity> {
    val q = filters.query.trim().lowercase()
    val rangeStart: Long? =
      when (filters.dateRange) {
        DateRangeFilter.ALL -> null
        DateRangeFilter.THIS_PERIOD -> periodStart
        DateRangeFilter.LAST_7_DAYS -> now - 7L * 24L * 60L * 60L * 1000L
        DateRangeFilter.LAST_30_DAYS -> now - 30L * 24L * 60L * 60L * 1000L
      }
    val rangeEnd: Long? =
      if (filters.dateRange == DateRangeFilter.THIS_PERIOD) periodEnd else null

    return transactions.filter { tx ->
      if (filters.accountId != null && tx.accountId != filters.accountId && tx.toAccountId != filters.accountId) {
        return@filter false
      }
      if (filters.categoryId != null && tx.categoryId != filters.categoryId) {
        return@filter false
      }
      if (filters.type != null && tx.type != filters.type) {
        return@filter false
      }
      if (rangeStart != null && tx.occurredAt < rangeStart) return@filter false
      if (rangeEnd != null && tx.occurredAt >= rangeEnd) return@filter false
      if (q.isNotEmpty()) {
        val hay =
          listOfNotNull(
            tx.counterparty?.lowercase(),
            tx.note?.lowercase(),
            tx.reference?.lowercase(),
            tx.type.displayName.lowercase(),
            accountNames[tx.accountId],
            tx.toAccountId?.let { accountNames[it] },
            tx.categoryId?.let { categoryNames[it] },
          )
        if (hay.none { it.contains(q) }) return@filter false
      }
      true
    }
  }

  // --- Plans CRUD & single-tx actions ---

  suspend fun saveBill(
    id: Long = 0L,
    name: String,
    amountSantim: Long,
    frequency: Frequency,
    nextDueDate: String,
    accountId: Long?,
    categoryId: Long?,
  ): LedgerResult<Long> {
    val res = plansRepository.saveBill(id, name, amountSantim, frequency, nextDueDate, accountId, categoryId)
    if (res is LedgerResult.Success) _message.value = if (id == 0L) "Bill added." else "Bill updated."
    return res
  }

  fun deleteBill(bill: BillEntity) {
    viewModelScope.launch { plansRepository.deleteBill(bill); _message.value = "Bill removed." }
  }

  suspend fun markBillPaid(billId: Long, accountId: Long, amountSantim: Long, feeSantim: Long = 0L, reference: String? = null): LedgerResult<Long> {
    val res = plansRepository.markBillPaid(billId, accountId, amountSantim, feeSantim, reference)
    if (res is LedgerResult.Success) _message.value = "Bill marked paid and recorded once."
    return res
  }

  suspend fun saveGoal(id: Long = 0L, name: String, targetSantim: Long, targetDate: String?): LedgerResult<Long> {
    val res = plansRepository.saveGoal(id, name, targetSantim, targetDate)
    if (res is LedgerResult.Success) _message.value = if (id == 0L) "Savings goal added." else "Goal updated."
    return res
  }

  fun deleteGoal(goal: SavingsGoalEntity) {
    viewModelScope.launch { plansRepository.deleteGoal(goal); _message.value = "Goal deleted." }
  }

  suspend fun addGoalContribution(
    goalId: Long,
    amountSantim: Long,
    note: String?,
    fromAccountId: Long?,
    toAccountId: Long?,
    feeSantim: Long = 0L,
  ): LedgerResult<Long> {
    val res = plansRepository.addGoalContribution(goalId, amountSantim, note, fromAccountId, toAccountId, feeSantim)
    if (res is LedgerResult.Success) _message.value = "Contribution saved."
    return res
  }

  suspend fun saveEqub(
    id: Long = 0L,
    name: String,
    contributionSantim: Long,
    frequency: Frequency,
    members: Int,
    startDate: String,
    myPayoutRound: Int,
    defaultAccountId: Long?,
  ): LedgerResult<Long> {
    val res = plansRepository.saveEqub(id, name, contributionSantim, frequency, members, startDate, myPayoutRound, defaultAccountId)
    if (res is LedgerResult.Success) _message.value = if (id == 0L) "Equb created." else "Equb updated."
    return res
  }

  fun deleteEqub(equb: EqubEntity) {
    viewModelScope.launch { plansRepository.deleteEqub(equb); _message.value = "Equb removed." }
  }

  suspend fun recordEqubPayment(
    equbId: Long,
    roundNumber: Int,
    kind: EqubPaymentKind,
    accountId: Long,
    amountSantim: Long,
    feeSantim: Long = 0L,
    reference: String? = null,
  ): LedgerResult<Long> {
    val res = plansRepository.recordEqubPayment(equbId, roundNumber, kind, accountId, amountSantim, feeSantim, reference)
    if (res is LedgerResult.Success) {
      _message.value =
        if (kind == EqubPaymentKind.CONTRIBUTION) "Equb round $roundNumber saved as savings."
        else "Equb payout recorded."
    }
    return res
  }

  suspend fun saveDebt(
    id: Long = 0L,
    person: String,
    direction: DebtDirection,
    principalSantim: Long,
    dueDate: String?,
    note: String?,
    initialAccountId: Long?,
    createInitialTransaction: Boolean,
  ): LedgerResult<Long> {
    val res = plansRepository.saveDebt(id, person, direction, principalSantim, dueDate, note, initialAccountId, createInitialTransaction)
    if (res is LedgerResult.Success) _message.value = if (id == 0L) "Debt saved." else "Debt updated."
    return res
  }

  fun deleteDebt(debt: DebtEntity) {
    viewModelScope.launch { plansRepository.deleteDebt(debt); _message.value = "Debt deleted." }
  }

  suspend fun recordDebtRepayment(
    debtId: Long,
    accountId: Long,
    amountSantim: Long,
    feeSantim: Long = 0L,
    note: String?,
    reference: String? = null,
  ): LedgerResult<Long> {
    val res = plansRepository.recordDebtRepayment(debtId, accountId, amountSantim, feeSantim, note, reference)
    if (res is LedgerResult.Success) _message.value = "Repayment recorded."
    return res
  }

  suspend fun confirmSmsWithPlanLink(
    pendingId: Long,
    link: SmsPlanLink,
    accountId: Long,
    amountSantim: Long,
    feeSantim: Long,
    occurredAt: Long,
    reference: String?,
    note: String?,
  ): LedgerResult<Long> {
    val res = plansRepository.confirmSmsWithPlanLink(pendingId, link, accountId, amountSantim, feeSantim, occurredAt, reference, note)
    if (res is LedgerResult.Success) _message.value = "SMS confirmed and linked."
    return res
  }

  // --- Reminders & Backup ---

  fun setDailyCashReminder(enabled: Boolean) {
    viewModelScope.launch {
      settingsDataStore.setDailyCashReminder(enabled)
      syncReminders()
      _message.value = if (enabled) "Daily cash reminder scheduled." else "Daily cash reminder turned off."
    }
  }

  fun setDailyReminderTime(hour: Int, minute: Int) {
    viewModelScope.launch {
      settingsDataStore.setDailyReminderTime(hour, minute)
      syncReminders()
    }
  }

  fun setBillsEqubReminders(enabled: Boolean) {
    viewModelScope.launch {
      settingsDataStore.setBillsEqubReminders(enabled)
      syncReminders()
      _message.value = if (enabled) "Bills & Equb reminders enabled." else "Bills & Equb reminders off."
    }
  }

  fun setDebtReminders(enabled: Boolean) {
    viewModelScope.launch {
      settingsDataStore.setDebtReminders(enabled)
      syncReminders()
      _message.value = if (enabled) "Debt due-date reminders enabled." else "Debt reminders off."
    }
  }

  fun setBudgetAlertsEnabled(enabled: Boolean) {
    viewModelScope.launch {
      settingsDataStore.setBudgetAlertsEnabled(enabled)
      syncReminders()
      _message.value = if (enabled) "Budget alerts enabled." else "Budget alerts off."
    }
  }

  fun setReminderLeadDays(days: Int) {
    viewModelScope.launch {
      settingsDataStore.setReminderLeadDays(days)
      syncReminders()
    }
  }

  fun sendTestNotification() {
    val posted =
      NotificationHelper.showReminderNotification(
        context = app,
        notificationId = 2199,
        title = "BirrLedger reminder test",
        content = "Reminders are working.",
      )
    _message.value =
      if (posted) "Test notification sent."
      else "Notifications are blocked. Enable them in system settings first."
  }

  private suspend fun syncReminders() {
    val settings = settingsDataStore.settings.first()
    ReminderScheduler.syncAll(app, settings)
  }

  private fun checkBudgetAlertsNow() {
    viewModelScope.launch {
      val settings = settingsDataStore.settings.first()
      if (!settings.budgetAlertsEnabled) return@launch
      val state = uiState.value
      val period = state.currentPeriod ?: return@launch
      val budgets = repository.budgets.first()
      val catsById = state.categories.associate { it.id to it.name }
      val overall = budgets.firstOrNull { it.categoryId == null }
      val alerts =
        BudgetAlertEvaluator.evaluate(
          periodKey = period.rangeLabel,
          overallSpent = state.currentPeriodSummary.spending,
          overallLimit = overall?.limitAmount,
          categoryBudgets = budgets.filter { it.categoryId != null },
          spendingByCategory = state.currentPeriodSpendingByCategory,
          categoryNames = catsById,
          alreadyAlertedKeys = settings.lastBudgetAlertKeys,
        )
      if (alerts.isNotEmpty()) {
        val posted =
          NotificationHelper.showReminderNotification(
            context = app,
            notificationId = NotificationHelper.NOTIFICATION_ID_BUDGET,
            title = "Budget warning",
            content = alerts.joinToString("\n") { it.message },
            targetTabExtra = NotificationHelper.TARGET_BUDGET,
          )
        if (posted) {
          settingsDataStore.recordBudgetAlertKeys(
            newKeys = alerts.map { it.key }.toSet(),
            periodPrefix = "${period.rangeLabel}:",
          )
        }
      }
    }
  }

  suspend fun exportJsonBackup(password: String?): LedgerResult<String> =
    backupRepository.exportJson(password)

  suspend fun exportCsvTransactions(): LedgerResult<String> =
    backupRepository.exportCsv()

  suspend fun restoreBackup(snapshot: BackupSnapshot): LedgerResult<Unit> {
    val res = backupRepository.restoreSnapshot(snapshot)
    if (res is LedgerResult.Success) {
      syncReminders()
      _message.value = "Backup restored safely."
    }
    return res
  }

  fun clearAiSmsState() {
    _aiSmsState.value = AiSmsUiState.Idle
  }

  fun parseUnrecognisedSmsWithAi(
    item: PendingSmsEntity,
    onSuccess: (AiParsedSmsDraft) -> Unit,
  ) {
    viewModelScope.launch {
      _aiSmsState.value = AiSmsUiState.Loading(item.id, AiSmsMode.PARSE)
      try {
        val result = aiSmsAssistant.parseSms(item.senderId, item.body)
        result
          .onSuccess { draft ->
            _aiSmsState.value = AiSmsUiState.Idle
            onSuccess(draft)
          }
          .onFailure { err ->
            _aiSmsState.value = AiSmsUiState.Error(
              smsId = item.id,
              message = err.message ?: "Could not parse this SMS right now.",
            )
          }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _aiSmsState.value = AiSmsUiState.Error(
          smsId = item.id,
          message = e.localizedMessage ?: "Could not parse this SMS right now.",
        )
      }
    }
  }

  fun draftTemplateWithAi(
    item: PendingSmsEntity,
    onSuccess: (AiTemplateDraft) -> Unit,
  ) {
    viewModelScope.launch {
      _aiSmsState.value = AiSmsUiState.Loading(item.id, AiSmsMode.DRAFT_TEMPLATE)
      try {
        val result = aiSmsAssistant.draftTemplate(item.senderId, item.body)
        result
          .onSuccess { draft ->
            _aiSmsState.value = AiSmsUiState.Idle
            onSuccess(draft)
          }
          .onFailure { err ->
            _aiSmsState.value = AiSmsUiState.Error(
              smsId = item.id,
              message = err.message ?: "Could not draft a template right now.",
            )
          }
      } catch (e: CancellationException) {
        throw e
      } catch (e: Exception) {
        _aiSmsState.value = AiSmsUiState.Error(
          smsId = item.id,
          message = e.localizedMessage ?: "Could not draft a template right now.",
        )
      }
    }
  }

  class Factory(
    private val app: Application,
    private val repository: LedgerRepository,
    private val plansRepository: PlansRepository,
    private val backupRepository: BackupRepository,
    private val settingsDataStore: SettingsDataStore,
    private val lockManager: AppLockManager,
    private val aiSmsAssistant: AiSmsAssistant,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      return LedgerViewModel(
        app,
        repository,
        plansRepository,
        backupRepository,
        settingsDataStore,
        lockManager,
        aiSmsAssistant,
      ) as T
    }
  }
}
