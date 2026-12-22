package com.example.platform.notifications

import com.example.data.local.entity.BudgetEntity
import com.example.domain.ledger.BudgetProgress
import com.example.domain.ledger.BudgetThreshold
import com.example.domain.money.MoneyMath

data class BudgetAlertItem(
  val key: String,
  val message: String,
)

/**
 * Computes new 80% / 100% budget warning alerts not yet emitted for the current period.
 */
object BudgetAlertEvaluator {
  fun evaluate(
    periodKey: String,
    overallSpent: Long,
    overallLimit: Long?,
    categoryBudgets: List<BudgetEntity>,
    spendingByCategory: Map<Long, Long>,
    categoryNames: Map<Long, String>,
    alreadyAlertedKeys: Set<String>,
  ): List<BudgetAlertItem> {
    val results = mutableListOf<BudgetAlertItem>()

    if (overallLimit != null && overallLimit > 0L) {
      val progress = BudgetProgress(categoryId = null, limitSantim = overallLimit, spentSantim = overallSpent)
      buildAlert(periodKey, "OVERALL", "Overall budget", progress, alreadyAlertedKeys)?.let(results::add)
    }

    categoryBudgets.forEach { budget ->
      val catId = budget.categoryId ?: return@forEach
      if (budget.limitAmount <= 0L) return@forEach
      val spent = spendingByCategory[catId] ?: 0L
      val name = categoryNames[catId] ?: "Category"
      val progress = BudgetProgress(categoryId = catId, limitSantim = budget.limitAmount, spentSantim = spent)
      buildAlert(periodKey, "CAT:$catId", "$name budget", progress, alreadyAlertedKeys)?.let(results::add)
    }

    return results
  }

  private fun buildAlert(
    periodKey: String,
    scope: String,
    label: String,
    progress: BudgetProgress,
    alreadyAlertedKeys: Set<String>,
  ): BudgetAlertItem? {
    val (tier, verb) =
      when (progress.threshold) {
        BudgetThreshold.EXCEEDED_100 -> "100" to "exceeded"
        BudgetThreshold.WARNING_80 -> "80" to "reached ${progress.percentWhole}% of"
        BudgetThreshold.NORMAL -> return null
      }
    val key = "$periodKey:$scope:$tier"
    if (key in alreadyAlertedKeys) return null
    val msg = "$label $verb ${MoneyMath.formatEtb(progress.limitSantim)} (spent ${MoneyMath.formatEtb(progress.spentSantim)})."
    return BudgetAlertItem(key = key, message = msg)
  }
}
