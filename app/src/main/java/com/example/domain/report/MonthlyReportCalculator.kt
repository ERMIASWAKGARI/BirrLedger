package com.example.domain.report

import com.example.domain.ledger.BalanceCalculator
import com.example.domain.ledger.BudgetPeriod
import com.example.domain.model.PeriodSummary
import com.example.domain.model.TransactionRecord
import com.example.domain.model.TransactionType

data class RankedAmountItem(
  val label: String,
  val amountSantim: Long,
  val count: Int,
)

data class MonthlyComparisonReport(
  val currentPeriod: BudgetPeriod,
  val previousPeriod: BudgetPeriod,
  val currentSummary: PeriodSummary,
  val previousSummary: PeriodSummary,
  val topMerchants: List<RankedAmountItem>,
  val topCategories: List<RankedAmountItem>,
) {
  val currentNetSavings: Long
    get() = currentSummary.income - currentSummary.spending

  val previousNetSavings: Long
    get() = previousSummary.income - previousSummary.spending

  /** Returns null when current income is zero to avoid misleading division by zero. */
  val savingsRatePercent: Int?
    get() =
      if (currentSummary.income > 0L) ((currentNetSavings * 100L) / currentSummary.income).toInt()
      else null

  val incomeDeltaPercent: Int?
    get() = percentChange(previousSummary.income, currentSummary.income)

  val spendingDeltaPercent: Int?
    get() = percentChange(previousSummary.spending, currentSummary.spending)

  val feesDeltaPercent: Int?
    get() = percentChange(previousSummary.fees, currentSummary.fees)

  private fun percentChange(previous: Long, current: Long): Int? {
    if (previous <= 0L) return null
    return (((current - previous) * 100L) / previous).toInt()
  }
}

object MonthlyReportCalculator {
  fun build(
    transactions: List<TransactionRecord>,
    currentPeriod: BudgetPeriod,
    previousPeriod: BudgetPeriod,
    categoryNames: Map<Long, String>,
    counterpartiesByTxId: Map<Long, String?>,
    feesCategoryId: Long?,
    topLimit: Int = 5,
  ): MonthlyComparisonReport {
    val currentTx = transactions.filter { it.occurredAt in currentPeriod.startMillis until currentPeriod.endMillisExclusive }
    val previousTx = transactions.filter { it.occurredAt in previousPeriod.startMillis until previousPeriod.endMillisExclusive }

    val currentSummary = BalanceCalculator.summarizePeriod(currentTx)
    val previousSummary = BalanceCalculator.summarizePeriod(previousTx)

    val spendByCat = BalanceCalculator.spendingByCategory(currentTx, feesCategoryId)
    val countByCat = mutableMapOf<Long, Int>()
    currentTx.forEach { tx ->
      if (tx.type == TransactionType.EXPENSE && tx.categoryId != null) {
        countByCat[tx.categoryId] = (countByCat[tx.categoryId] ?: 0) + 1
      }
      if (tx.fee > 0L && feesCategoryId != null && tx.type != TransactionType.ADJUSTMENT) {
        countByCat[feesCategoryId] = (countByCat[feesCategoryId] ?: 0) + 1
      }
    }
    val topCategories =
      spendByCat.entries
        .sortedByDescending { it.value }
        .take(topLimit)
        .map { (catId, amount) ->
          RankedAmountItem(
            label = categoryNames[catId] ?: "Uncategorized",
            amountSantim = amount,
            count = countByCat[catId] ?: 1,
          )
        }

    val merchantAgg = mutableMapOf<String, Triple<String, Long, Int>>() // norm -> (display, total, count)
    currentTx.forEach { tx ->
      if (tx.type == TransactionType.EXPENSE) {
        val raw = counterpartiesByTxId[tx.id]?.trim()
        if (!raw.isNullOrEmpty()) {
          val norm = raw.lowercase()
          val prev = merchantAgg[norm]
          val total = tx.amount + tx.fee
          merchantAgg[norm] =
            if (prev == null) Triple(raw, total, 1)
            else Triple(prev.first, prev.second + total, prev.third + 1)
        }
      }
    }
    val topMerchants =
      merchantAgg.values
        .sortedByDescending { it.second }
        .take(topLimit)
        .map { (name, total, count) ->
          RankedAmountItem(label = name, amountSantim = total, count = count)
        }

    return MonthlyComparisonReport(
      currentPeriod = currentPeriod,
      previousPeriod = previousPeriod,
      currentSummary = currentSummary,
      previousSummary = previousSummary,
      topMerchants = topMerchants,
      topCategories = topCategories,
    )
  }
}
