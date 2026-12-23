package com.example.domain.ledger

import com.example.domain.model.AccountBalance
import com.example.domain.model.AccountSnapshot
import com.example.domain.model.BalanceDiscrepancy
import com.example.domain.model.FlowDirection
import com.example.domain.model.PeriodSummary
import com.example.domain.model.SmsDirection
import com.example.domain.model.TransactionRecord
import com.example.domain.model.TransactionType
import com.example.domain.money.MoneyMath
import java.util.Calendar
import java.util.TimeZone

/**
 * Pure Kotlin ledger engine implementing every money rule from the specification:
 * - Balances = opening balance + confirmed transaction deltas (all Long santim).
 * - Transfers between own accounts are neither income nor expense.
 * - Fees/taxes on ANY transaction count as spending under Fees and reduce the source account.
 * - Lend, borrow, and repayments change balances but NOT income or spending.
 * - Equb contributions count as savings (not spending); Equb payouts are NOT income.
 * - Adjustments change balance without counting as income or spending.
 */
object BalanceCalculator {

  /** Calculates the current balance for a single account from its opening balance and transactions. */
  fun calculateAccountBalance(
    account: AccountSnapshot,
    transactions: List<TransactionRecord>,
  ): AccountBalance {
    var balance = account.openingBalance
    for (tx in transactions) {
      balance += deltaForAccount(tx, account.id)
    }
    return AccountBalance(
      accountId = account.id,
      openingBalance = account.openingBalance,
      currentBalance = balance,
    )
  }

  /** Calculates balances for all accounts in a single pass. */
  fun calculateAllBalances(
    accounts: List<AccountSnapshot>,
    transactions: List<TransactionRecord>,
  ): Map<Long, Long> {
    val result = accounts.associate { it.id to it.openingBalance }.toMutableMap()
    for (tx in transactions) {
      require(tx.amount >= 0L) { "Transaction amount must be non-negative santim" }
      require(tx.fee >= 0L) { "Transaction fee must be non-negative santim" }

      val sourceDelta = sourceAccountDelta(tx)
      result[tx.accountId]?.let { current -> result[tx.accountId] = current + sourceDelta }

      if (tx.type == TransactionType.TRANSFER && tx.toAccountId != null) {
        result[tx.toAccountId]?.let { current -> result[tx.toAccountId] = current + tx.amount }
      }
    }
    return result
  }

  /** Sums non-archived account balances for the net total shown on Home. */
  fun calculateTotalBalance(
    accounts: List<AccountSnapshot>,
    transactions: List<TransactionRecord>,
  ): Long {
    val perAccount = calculateAllBalances(accounts, transactions)
    return accounts.filterNot { it.archived }.sumOf { perAccount[it.id] ?: it.openingBalance }
  }

  /** Returns the signed delta applied to [accountId] by [tx]. */
  fun deltaForAccount(tx: TransactionRecord, accountId: Long): Long {
    var delta = 0L
    if (tx.accountId == accountId) {
      delta += sourceAccountDelta(tx)
    }
    if (tx.type == TransactionType.TRANSFER && tx.toAccountId == accountId) {
      delta += tx.amount
    }
    return delta
  }

  private fun sourceAccountDelta(tx: TransactionRecord): Long {
    val amount = tx.amount
    val fee = tx.fee
    return when (tx.type) {
      TransactionType.INCOME -> amount - fee
      TransactionType.EXPENSE -> -(amount + fee)
      TransactionType.TRANSFER -> -(amount + fee)
      TransactionType.LEND -> -(amount + fee)
      TransactionType.BORROW -> amount - fee
      TransactionType.REPAYMENT ->
        when (tx.direction) {
          FlowDirection.IN -> amount - fee
          FlowDirection.OUT, null -> -(amount + fee)
        }
      TransactionType.EQUB_CONTRIBUTION -> -(amount + fee)
      TransactionType.EQUB_PAYOUT -> amount - fee
      TransactionType.ADJUSTMENT ->
        when (tx.direction) {
          FlowDirection.OUT -> -amount - fee
          FlowDirection.IN, null -> amount - fee
        }
    }
  }

  /**
   * Computes income, spending (expenses + ALL transaction fees), fees total, and Equb savings
   * for the provided list of transactions (typically filtered to a billing period).
   */
  fun summarizePeriod(transactions: List<TransactionRecord>): PeriodSummary {
    var income = 0L
    var spending = 0L
    var fees = 0L
    var equbSavings = 0L

    for (tx in transactions) {
      fees += tx.fee
      spending += tx.fee
      when (tx.type) {
        TransactionType.INCOME -> income += tx.amount
        TransactionType.EXPENSE -> spending += tx.amount
        TransactionType.EQUB_CONTRIBUTION -> equbSavings += tx.amount
        TransactionType.TRANSFER,
        TransactionType.LEND,
        TransactionType.BORROW,
        TransactionType.REPAYMENT,
        TransactionType.EQUB_PAYOUT,
        TransactionType.ADJUSTMENT -> Unit
      }
    }
    return PeriodSummary(
      income = income,
      spending = spending,
      fees = fees,
      equbSavings = equbSavings,
    )
  }

  /**
   * Aggregates spending per category ID. Fees from all transactions (even transfers or Equb)
   * are attributed to [feesCategoryId] when provided.
   */
  fun spendingByCategory(
    transactions: List<TransactionRecord>,
    feesCategoryId: Long?,
    uncategorizedKey: Long = -1L,
  ): Map<Long, Long> {
    val totals = LinkedHashMap<Long, Long>()
    for (tx in transactions) {
      if (tx.type == TransactionType.EXPENSE) {
        val key = tx.categoryId ?: uncategorizedKey
        totals[key] = (totals[key] ?: 0L) + tx.amount
      }
      if (tx.fee > 0L) {
        val feeKey = feesCategoryId ?: tx.categoryId ?: uncategorizedKey
        totals[feeKey] = (totals[feeKey] ?: 0L) + tx.fee
      }
    }
    return totals
  }

  /**
   * Aggregates income per category ID for true INCOME entries only.
   * Transfers, loans, repayments, Equb payouts, and adjustments are excluded.
   */
  fun incomeByCategory(
    transactions: List<TransactionRecord>,
    uncategorizedKey: Long = -1L,
  ): Map<Long, Long> {
    val totals = LinkedHashMap<Long, Long>()
    for (tx in transactions) {
      if (tx.type == TransactionType.INCOME) {
        val key = tx.categoryId ?: uncategorizedKey
        totals[key] = (totals[key] ?: 0L) + tx.amount
      }
    }
    return totals
  }

  /** Compares calculated balance with an SMS-reported balance for discrepancy detection. */
  fun checkDiscrepancy(
    accountId: Long,
    calculatedBalance: Long,
    reportedBalance: Long,
  ): BalanceDiscrepancy =
    BalanceDiscrepancy(
      accountId = accountId,
      calculatedBalance = calculatedBalance,
      reportedBalance = reportedBalance,
      difference = reportedBalance - calculatedBalance,
    )

  /** Returns the signed balance change expected on the source account from a pending SMS. */
  fun projectedDeltaForPendingSms(
    direction: SmsDirection,
    amountSantim: Long,
    feeSantim: Long = 0L,
  ): Long =
    when (direction) {
      SmsDirection.IN -> amountSantim - feeSantim
      SmsDirection.OUT, SmsDirection.TRANSFER -> -(amountSantim + feeSantim)
    }

  /** Returns the signed source-account delta for a draft transaction type, amount, and fee. */
  fun projectedSourceDelta(
    type: TransactionType,
    amountSantim: Long,
    feeSantim: Long = 0L,
    direction: FlowDirection? = null,
  ): Long =
    sourceAccountDelta(
      TransactionRecord(
        id = 0L,
        accountId = 0L,
        type = type,
        amount = amountSantim,
        fee = feeSantim,
        direction = direction,
      )
    )

  /**
   * Compares the SMS remaining balance against the account's *projected* balance after applying
   * the pending SMS transaction, so the pending transaction itself is never misreported as a gap.
   */
  fun checkPendingSmsDiscrepancy(
    accountId: Long,
    currentBalance: Long,
    txDeltaOnSourceAccount: Long,
    reportedBalance: Long,
  ): BalanceDiscrepancy {
    val expectedAfterTx = currentBalance + txDeltaOnSourceAccount
    return BalanceDiscrepancy(
      accountId = accountId,
      calculatedBalance = expectedAfterTx,
      reportedBalance = reportedBalance,
      difference = reportedBalance - expectedAfterTx,
    )
  }

  /**
   * Checks whether [reference] already exists on [accountId] (ignoring [excludingTransactionId]
   * when editing an existing entry). Blank references are never considered duplicates.
   */
  fun isDuplicateReference(
    accountId: Long,
    reference: String?,
    existing: List<TransactionRecord>,
    excludingTransactionId: Long? = null,
  ): Boolean {
    val normalized = MoneyMath.normalizeReference(reference)?.lowercase() ?: return false
    return existing.any { tx ->
      tx.id != excludingTransactionId &&
        tx.accountId == accountId &&
        MoneyMath.normalizeReference(tx.reference)?.lowercase() == normalized
    }
  }

  /**
   * Returns inclusive [startMillis, endMillisExclusive] for the budget month containing [nowMillis],
   * honoring [paydayStartDay] (1–31, clamped to the month's actual max days).
   */
  fun currentPeriodBounds(
    nowMillis: Long,
    paydayStartDay: Int = 1,
    timeZone: TimeZone = TimeZone.getDefault(),
  ): Pair<Long, Long> {
    val safeDay = paydayStartDay.coerceIn(1, 31)
    val cal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
    val year = cal.get(Calendar.YEAR)
    val month = cal.get(Calendar.MONTH)
    val dayOfMonth = cal.get(Calendar.DAY_OF_MONTH)

    val thisMonthStartDay = minOf(safeDay, daysInMonth(year, month, timeZone))
    val startYear: Int
    val startMonth: Int
    if (dayOfMonth >= thisMonthStartDay) {
      startYear = year
      startMonth = month
    } else {
      if (month == Calendar.JANUARY) {
        startYear = year - 1
        startMonth = Calendar.DECEMBER
      } else {
        startYear = year
        startMonth = month - 1
      }
    }
    val nextYear = if (startMonth == Calendar.DECEMBER) startYear + 1 else startYear
    val nextMonth = if (startMonth == Calendar.DECEMBER) Calendar.JANUARY else startMonth + 1

    val startCal =
      Calendar.getInstance(timeZone).apply {
        clear()
        set(startYear, startMonth, minOf(safeDay, daysInMonth(startYear, startMonth, timeZone)), 0, 0, 0)
      }
    val endCal =
      Calendar.getInstance(timeZone).apply {
        clear()
        set(nextYear, nextMonth, minOf(safeDay, daysInMonth(nextYear, nextMonth, timeZone)), 0, 0, 0)
      }
    return startCal.timeInMillis to endCal.timeInMillis
  }

  private fun daysInMonth(year: Int, month: Int, timeZone: TimeZone): Int {
    val cal =
      Calendar.getInstance(timeZone).apply {
        clear()
        set(year, month, 1)
      }
    return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
  }
}
