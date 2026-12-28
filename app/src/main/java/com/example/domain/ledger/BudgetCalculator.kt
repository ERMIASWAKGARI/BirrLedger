package com.example.domain.ledger

import com.example.domain.model.TransactionRecord
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class BudgetThreshold {
  NORMAL,
  WARNING_80,
  EXCEEDED_100,
}

data class BudgetPeriod(
  val startYear: Int,
  val startMonth: Int, // Calendar.JANUARY..Calendar.DECEMBER
  val startMillis: Long,
  val endMillisExclusive: Long,
  val shortLabel: String,
  val rangeLabel: String,
)

data class MonthlyCashFlowPoint(
  val period: BudgetPeriod,
  val incomeSantim: Long,
  val spendingSantim: Long,
)

data class BudgetProgress(
  val categoryId: Long?, // null means overall
  val limitSantim: Long, // effective limit (base + rollover)
  val spentSantim: Long,
  val baseLimitSantim: Long = limitSantim,
  val rolloverSantim: Long = 0L,
  val rolloverEnabled: Boolean = false,
) {
  val remainingSantim: Long
    get() = limitSantim - spentSantim

  val ratio: Float
    get() = if (limitSantim > 0L) spentSantim.toFloat() / limitSantim.toFloat() else 0f

  val percentWhole: Int
    get() = if (limitSantim > 0L) ((spentSantim * 100L) / limitSantim).toInt() else 0

  val threshold: BudgetThreshold
    get() = BudgetCalculator.evaluateThreshold(spentSantim, limitSantim)

  fun safeToSpendPerDay(daysRemaining: Int): Long {
    val safeDays = daysRemaining.coerceAtLeast(1)
    return if (remainingSantim <= 0L) 0L else remainingSantim / safeDays
  }
}

/**
 * Pure Kotlin budget engine handling payday-aware period boundaries (clamping days 29–31
 * to shorter months), 80% / 100% alert thresholds, and 6-month income vs spending series.
 */
object BudgetCalculator {
  const val OVERALL_SCOPE_KEY = "OVERALL"

  fun scopeKeyForCategory(categoryId: Long?): String =
    if (categoryId == null) OVERALL_SCOPE_KEY else "CAT:$categoryId"

  /** Uses exact integer math so 79.99% stays NORMAL and 80.00% triggers WARNING_80. */
  fun evaluateThreshold(spentSantim: Long, limitSantim: Long): BudgetThreshold {
    if (limitSantim <= 0L) return BudgetThreshold.NORMAL
    return when {
      spentSantim >= limitSantim -> BudgetThreshold.EXCEEDED_100
      spentSantim * 100L >= limitSantim * 80L -> BudgetThreshold.WARNING_80
      else -> BudgetThreshold.NORMAL
    }
  }

  /** Returns the budget period containing [nowMillis] for [startDay] (1..31, clamped). */
  fun currentPeriod(
    nowMillis: Long,
    startDay: Int,
    timeZone: TimeZone = TimeZone.getDefault(),
  ): BudgetPeriod {
    val safeDay = startDay.coerceIn(1, 31)
    val cal = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
    val year = cal.get(Calendar.YEAR)
    val month = cal.get(Calendar.MONTH)
    val dayOfMonth = cal.get(Calendar.DAY_OF_MONTH)

    val thisMonthStartDay = minOf(safeDay, daysInMonth(year, month, timeZone))
    val (startYear, startMonth) =
      if (dayOfMonth >= thisMonthStartDay) {
        year to month
      } else if (month == Calendar.JANUARY) {
        (year - 1) to Calendar.DECEMBER
      } else {
        year to (month - 1)
      }

    return buildPeriod(startYear, startMonth, safeDay, timeZone)
  }

  /** Returns the budget period immediately preceding [current]. */
  fun previousPeriod(
    current: BudgetPeriod,
    startDay: Int,
    timeZone: TimeZone = TimeZone.getDefault(),
  ): BudgetPeriod {
    val safeDay = startDay.coerceIn(1, 31)
    val prevYear = if (current.startMonth == Calendar.JANUARY) current.startYear - 1 else current.startYear
    val prevMonth = if (current.startMonth == Calendar.JANUARY) Calendar.DECEMBER else current.startMonth - 1
    return buildPeriod(prevYear, prevMonth, safeDay, timeZone)
  }

  /** Number of calendar days left in [period] including today (always >= 1). */
  fun daysRemainingInPeriod(
    period: BudgetPeriod,
    nowMillis: Long,
    timeZone: TimeZone = TimeZone.getDefault(),
  ): Int {
    val todayCal =
      Calendar.getInstance(timeZone).apply {
        timeInMillis = nowMillis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
      }
    val endMillis = period.endMillisExclusive
    if (todayCal.timeInMillis >= endMillis) return 1
    var days = 0
    while (todayCal.timeInMillis < endMillis && days < 40) {
      todayCal.add(Calendar.DAY_OF_YEAR, 1)
      days += 1
    }
    return days.coerceAtLeast(1)
  }

  /** Unused budget carried over from the previous period (never negative). */
  fun rolloverFromPrevious(
    baseLimitSantim: Long,
    previousSpentSantim: Long,
    rolloverEnabled: Boolean,
  ): Long =
    if (!rolloverEnabled || baseLimitSantim <= 0L) 0L
    else (baseLimitSantim - previousSpentSantim).coerceAtLeast(0L)

  /** Returns [count] contiguous budget periods ending with the current period (oldest first). */
  fun recentPeriods(
    nowMillis: Long,
    startDay: Int,
    count: Int = 6,
    timeZone: TimeZone = TimeZone.getDefault(),
  ): List<BudgetPeriod> {
    val safeDay = startDay.coerceIn(1, 31)
    val current = currentPeriod(nowMillis, safeDay, timeZone)
    val periods = ArrayList<BudgetPeriod>(count)
    var y = current.startYear
    var m = current.startMonth

    repeat(count) {
      periods.add(buildPeriod(y, m, safeDay, timeZone))
      if (m == Calendar.JANUARY) {
        y -= 1
        m = Calendar.DECEMBER
      } else {
        m -= 1
      }
    }
    return periods.reversed()
  }

  /** Builds the 6-month (or N-period) income vs spending series using ledger rules. */
  fun cashFlowSeries(
    transactions: List<TransactionRecord>,
    nowMillis: Long,
    startDay: Int,
    count: Int = 6,
    timeZone: TimeZone = TimeZone.getDefault(),
  ): List<MonthlyCashFlowPoint> {
    val periods = recentPeriods(nowMillis, startDay, count, timeZone)
    return periods.map { period ->
      val inPeriod = transactions.filter { it.occurredAt in period.startMillis until period.endMillisExclusive }
      val summary = BalanceCalculator.summarizePeriod(inPeriod)
      MonthlyCashFlowPoint(
        period = period,
        incomeSantim = summary.income,
        spendingSantim = summary.spending,
      )
    }
  }

  private fun buildPeriod(
    startYear: Int,
    startMonth: Int,
    safeStartDay: Int,
    timeZone: TimeZone,
  ): BudgetPeriod {
    val nextYear = if (startMonth == Calendar.DECEMBER) startYear + 1 else startYear
    val nextMonth = if (startMonth == Calendar.DECEMBER) Calendar.JANUARY else startMonth + 1

    val actualStartDay = minOf(safeStartDay, daysInMonth(startYear, startMonth, timeZone))
    val actualEndDay = minOf(safeStartDay, daysInMonth(nextYear, nextMonth, timeZone))

    val startCal =
      Calendar.getInstance(timeZone).apply {
        clear()
        set(startYear, startMonth, actualStartDay, 0, 0, 0)
      }
    val endCal =
      Calendar.getInstance(timeZone).apply {
        clear()
        set(nextYear, nextMonth, actualEndDay, 0, 0, 0)
      }
    val lastInclusiveCal =
      Calendar.getInstance(timeZone).apply {
        timeInMillis = endCal.timeInMillis
        add(Calendar.DAY_OF_YEAR, -1)
      }

    val shortFmt = SimpleDateFormat("MMM", Locale.US).apply { this.timeZone = timeZone }
    val rangeFmt = SimpleDateFormat("MMM d", Locale.US).apply { this.timeZone = timeZone }

    val shortLabel = shortFmt.format(Date(startCal.timeInMillis))
    val rangeLabel = "${rangeFmt.format(Date(startCal.timeInMillis))} – ${rangeFmt.format(Date(lastInclusiveCal.timeInMillis))}"

    return BudgetPeriod(
      startYear = startYear,
      startMonth = startMonth,
      startMillis = startCal.timeInMillis,
      endMillisExclusive = endCal.timeInMillis,
      shortLabel = shortLabel,
      rangeLabel = rangeLabel,
    )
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
