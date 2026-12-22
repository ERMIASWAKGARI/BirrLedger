package com.example

import com.example.domain.ledger.BudgetCalculator
import com.example.domain.ledger.BudgetThreshold
import com.example.domain.model.FlowDirection
import com.example.domain.model.TransactionRecord
import com.example.domain.model.TransactionType
import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BudgetCalculatorTest {

  private val utc = TimeZone.getTimeZone("UTC")

  private fun utcMillis(year: Int, month: Int, day: Int, hour: Int = 12): Long =
    Calendar.getInstance(utc).apply {
      clear()
      set(year, month, day, hour, 0, 0)
    }.timeInMillis

  private fun ymd(millis: Long): Triple<Int, Int, Int> {
    val c = Calendar.getInstance(utc).apply { timeInMillis = millis }
    return Triple(c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH))
  }

  @Test
  fun startDay1UsesCalendarMonthsAndRollsAcrossYear() {
    val jan10 = utcMillis(2026, Calendar.JANUARY, 10)
    val p = BudgetCalculator.currentPeriod(jan10, startDay = 1, timeZone = utc)
    assertEquals(Triple(2026, Calendar.JANUARY, 1), ymd(p.startMillis))
    assertEquals(Triple(2026, Calendar.FEBRUARY, 1), ymd(p.endMillisExclusive))

    val series = BudgetCalculator.recentPeriods(jan10, startDay = 1, count = 6, timeZone = utc)
    assertEquals(6, series.size)
    assertEquals(Triple(2025, Calendar.AUGUST, 1), ymd(series.first().startMillis))
    assertEquals(Triple(2026, Calendar.FEBRUARY, 1), ymd(series.last().endMillisExclusive))
  }

  @Test
  fun startDay29HandlesLeapAndNonLeapFebruary() {
    // Non-leap year 2026: Feb clamps to 28
    val feb20NonLeap = utcMillis(2026, Calendar.FEBRUARY, 20)
    val pNonLeap = BudgetCalculator.currentPeriod(feb20NonLeap, startDay = 29, timeZone = utc)
    assertEquals(Triple(2026, Calendar.JANUARY, 29), ymd(pNonLeap.startMillis))
    assertEquals(Triple(2026, Calendar.FEBRUARY, 28), ymd(pNonLeap.endMillisExclusive))

    // On Feb 28 in non-leap year, the NEW period already starts on Feb 28!
    val feb28NonLeap = utcMillis(2026, Calendar.FEBRUARY, 28, hour = 0)
    val pNewNonLeap = BudgetCalculator.currentPeriod(feb28NonLeap, startDay = 29, timeZone = utc)
    assertEquals(Triple(2026, Calendar.FEBRUARY, 28), ymd(pNewNonLeap.startMillis))
    assertEquals(Triple(2026, Calendar.MARCH, 29), ymd(pNewNonLeap.endMillisExclusive))

    // Leap year 2024: Feb stays 29
    val feb29Leap = utcMillis(2024, Calendar.FEBRUARY, 29, hour = 0)
    val pLeap = BudgetCalculator.currentPeriod(feb29Leap, startDay = 29, timeZone = utc)
    assertEquals(Triple(2024, Calendar.FEBRUARY, 29), ymd(pLeap.startMillis))
    assertEquals(Triple(2024, Calendar.MARCH, 29), ymd(pLeap.endMillisExclusive))
  }

  @Test
  fun startDay30And31ClampFebruaryAnd30DayMonths() {
    val mar15 = utcMillis(2026, Calendar.MARCH, 15)

    val p30 = BudgetCalculator.currentPeriod(mar15, startDay = 30, timeZone = utc)
    assertEquals(Triple(2026, Calendar.FEBRUARY, 28), ymd(p30.startMillis))
    assertEquals(Triple(2026, Calendar.MARCH, 30), ymd(p30.endMillisExclusive))

    val p31 = BudgetCalculator.currentPeriod(mar15, startDay = 31, timeZone = utc)
    assertEquals(Triple(2026, Calendar.FEBRUARY, 28), ymd(p31.startMillis))
    assertEquals(Triple(2026, Calendar.MARCH, 31), ymd(p31.endMillisExclusive))

    // April has 30 days -> clamped to April 30 when startDay = 31
    val may10 = utcMillis(2026, Calendar.MAY, 10)
    val pMay = BudgetCalculator.currentPeriod(may10, startDay = 31, timeZone = utc)
    assertEquals(Triple(2026, Calendar.APRIL, 30), ymd(pMay.startMillis))
    assertEquals(Triple(2026, Calendar.MAY, 31), ymd(pMay.endMillisExclusive))
  }

  @Test
  fun recentSixPeriodsAreStrictlyContiguousForDays1To31() {
    val anchor = utcMillis(2026, Calendar.MAY, 15)
    for (day in listOf(1, 15, 28, 29, 30, 31)) {
      val periods = BudgetCalculator.recentPeriods(anchor, startDay = day, count = 6, timeZone = utc)
      assertEquals(6, periods.size)
      for (i in 0 until periods.size - 1) {
        assertEquals(
          "Gap/overlap for startDay=$day between period $i and ${i + 1}",
          periods[i].endMillisExclusive,
          periods[i + 1].startMillis,
        )
        assertTrue(periods[i].startMillis < periods[i].endMillisExclusive)
      }
      assertTrue(anchor in periods.last().startMillis until periods.last().endMillisExclusive)
    }
  }

  @Test
  fun exactIntegerThresholdBoundariesAt80And100Percent() {
    val limit = 100_000L // ETB 1,000.00
    assertEquals(BudgetThreshold.NORMAL, BudgetCalculator.evaluateThreshold(0L, limit))
    assertEquals(BudgetThreshold.NORMAL, BudgetCalculator.evaluateThreshold(79_999L, limit))
    assertEquals(BudgetThreshold.WARNING_80, BudgetCalculator.evaluateThreshold(80_000L, limit))
    assertEquals(BudgetThreshold.WARNING_80, BudgetCalculator.evaluateThreshold(99_999L, limit))
    assertEquals(BudgetThreshold.EXCEEDED_100, BudgetCalculator.evaluateThreshold(100_000L, limit))
    assertEquals(BudgetThreshold.EXCEEDED_100, BudgetCalculator.evaluateThreshold(150_000L, limit))
    assertEquals(BudgetThreshold.NORMAL, BudgetCalculator.evaluateThreshold(50_000L, 0L))
  }

  @Test
  fun sixMonthCashFlowSeriesFollowsMoneyRules() {
    val anchor = utcMillis(2026, Calendar.JUNE, 10)
    val txs =
      listOf(
        TransactionRecord(id = 1L, accountId = 1L, type = TransactionType.INCOME, amount = 500_000L, occurredAt = utcMillis(2026, Calendar.JUNE, 2)),
        TransactionRecord(id = 2L, accountId = 1L, type = TransactionType.EXPENSE, amount = 120_000L, fee = 500L, occurredAt = utcMillis(2026, Calendar.JUNE, 3)),
        TransactionRecord(id = 3L, accountId = 1L, toAccountId = 2L, type = TransactionType.TRANSFER, amount = 80_000L, fee = 200L, occurredAt = utcMillis(2026, Calendar.JUNE, 4)),
        TransactionRecord(id = 4L, accountId = 1L, type = TransactionType.EQUB_CONTRIBUTION, amount = 50_000L, occurredAt = utcMillis(2026, Calendar.JUNE, 5)),
        TransactionRecord(id = 5L, accountId = 1L, type = TransactionType.EQUB_PAYOUT, amount = 250_000L, occurredAt = utcMillis(2026, Calendar.JUNE, 6)),
        TransactionRecord(id = 6L, accountId = 1L, type = TransactionType.LEND, amount = 20_000L, occurredAt = utcMillis(2026, Calendar.MAY, 12)),
        TransactionRecord(id = 7L, accountId = 1L, type = TransactionType.REPAYMENT, amount = 10_000L, direction = FlowDirection.IN, occurredAt = utcMillis(2026, Calendar.MAY, 15)),
        TransactionRecord(id = 8L, accountId = 1L, type = TransactionType.EXPENSE, amount = 30_000L, occurredAt = utcMillis(2026, Calendar.MAY, 18)),
      )

    val series = BudgetCalculator.cashFlowSeries(txs, anchor, startDay = 1, count = 6, timeZone = utc)
    val june = series.last()
    val may = series[series.size - 2]

    assertEquals(500_000L, june.incomeSantim)
    assertEquals(120_700L, june.spendingSantim) // expense 120,000 + expense fee 500 + transfer fee 200
    assertEquals(0L, may.incomeSantim)
    assertEquals(30_000L, may.spendingSantim) // excludes lend & repayment
  }
}
