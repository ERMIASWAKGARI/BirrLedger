package com.example

import com.example.domain.ledger.BalanceCalculator
import com.example.domain.model.AccountSnapshot
import com.example.domain.model.FlowDirection
import com.example.domain.model.TransactionRecord
import com.example.domain.model.TransactionType
import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BalanceCalculatorTest {

  private val telebirr = AccountSnapshot(id = 1L, openingBalance = 100_000L) // ETB 1,000.00
  private val bank = AccountSnapshot(id = 2L, openingBalance = 500_000L) // ETB 5,000.00
  private val cash = AccountSnapshot(id = 3L, openingBalance = 25_000L) // ETB 250.00

  @Test
  fun openingBalancePlusIncomeAndExpenseWithFees() {
    val txs =
      listOf(
        TransactionRecord(
          id = 1L,
          accountId = bank.id,
          type = TransactionType.INCOME,
          amount = 200_000L, // +2,000.00
          categoryId = 20L,
        ),
        TransactionRecord(
          id = 2L,
          accountId = bank.id,
          type = TransactionType.EXPENSE,
          amount = 45_050L, // -450.50
          fee = 500L, // -5.00 fee
          categoryId = 10L,
        ),
      )

    val balances = BalanceCalculator.calculateAllBalances(listOf(bank), txs)
    assertEquals(654_450L, balances[bank.id])

    val summary = BalanceCalculator.summarizePeriod(txs)
    assertEquals(200_000L, summary.income)
    assertEquals(45_550L, summary.spending) // expense + fee
    assertEquals(500L, summary.fees)
    assertEquals(0L, summary.equbSavings)
  }

  @Test
  fun transferAndCashWithdrawalAreNeitherIncomeNorExpenseButFeeCountsAsSpending() {
    val txs =
      listOf(
        // Bank -> Telebirr with ETB 3.00 fee
        TransactionRecord(
          id = 1L,
          accountId = bank.id,
          toAccountId = telebirr.id,
          type = TransactionType.TRANSFER,
          amount = 100_000L,
          fee = 300L,
        ),
        // ATM Cash withdrawal modeled as Bank -> Cash transfer with ETB 2.00 fee
        TransactionRecord(
          id = 2L,
          accountId = bank.id,
          toAccountId = cash.id,
          type = TransactionType.TRANSFER,
          amount = 50_000L,
          fee = 200L,
        ),
      )

    val balances = BalanceCalculator.calculateAllBalances(listOf(telebirr, bank, cash), txs)
    assertEquals(200_000L, balances[telebirr.id]) // 1,000 + 1,000
    assertEquals(349_500L, balances[bank.id]) // 5,000 - 1,000 - 3 - 500 - 2
    assertEquals(75_000L, balances[cash.id]) // 250 + 500

    // Total drops ONLY by the 500 santim in fees
    assertEquals(624_500L, BalanceCalculator.calculateTotalBalance(listOf(telebirr, bank, cash), txs))

    val summary = BalanceCalculator.summarizePeriod(txs)
    assertEquals(0L, summary.income)
    assertEquals(500L, summary.spending) // ONLY fees!
    assertEquals(500L, summary.fees)

    val byCategory = BalanceCalculator.spendingByCategory(txs, feesCategoryId = 99L)
    assertEquals(500L, byCategory[99L])
  }

  @Test
  fun lendBorrowAndRepaymentsChangeBalancesWithoutAffectingIncomeOrSpending() {
    val txs =
      listOf(
        TransactionRecord(id = 1L, accountId = cash.id, type = TransactionType.LEND, amount = 10_000L),
        TransactionRecord(id = 2L, accountId = bank.id, type = TransactionType.BORROW, amount = 40_000L),
        TransactionRecord(
          id = 3L,
          accountId = cash.id,
          type = TransactionType.REPAYMENT,
          amount = 6_000L,
          direction = FlowDirection.IN, // friend repaid part of lent cash
        ),
        TransactionRecord(
          id = 4L,
          accountId = bank.id,
          type = TransactionType.REPAYMENT,
          amount = 15_000L,
          fee = 100L,
          direction = FlowDirection.OUT, // repaid borrowed money with fee
        ),
      )

    val balances = BalanceCalculator.calculateAllBalances(listOf(cash, bank), txs)
    assertEquals(21_000L, balances[cash.id]) // 250 - 100 + 60
    assertEquals(524_900L, balances[bank.id]) // 5000 + 400 - 150 - 1

    val summary = BalanceCalculator.summarizePeriod(txs)
    assertEquals(0L, summary.income)
    assertEquals(100L, summary.spending) // only fee
    assertEquals(100L, summary.fees)
  }

  @Test
  fun equbContributionIsSavingsNotSpendingAndPayoutIsNotIncome() {
    val txs =
      listOf(
        TransactionRecord(
          id = 1L,
          accountId = telebirr.id,
          type = TransactionType.EQUB_CONTRIBUTION,
          amount = 50_000L,
          fee = 150L,
        ),
        TransactionRecord(
          id = 2L,
          accountId = bank.id,
          type = TransactionType.EQUB_PAYOUT,
          amount = 250_000L,
        ),
      )

    val balances = BalanceCalculator.calculateAllBalances(listOf(telebirr, bank), txs)
    assertEquals(49_850L, balances[telebirr.id])
    assertEquals(750_000L, balances[bank.id])

    val summary = BalanceCalculator.summarizePeriod(txs)
    assertEquals(0L, summary.income)
    assertEquals(150L, summary.spending) // fee only
    assertEquals(50_000L, summary.equbSavings)
  }

  @Test
  fun adjustmentsAndArchivedAccounts() {
    val archived = AccountSnapshot(id = 4L, openingBalance = 99_999L, archived = true)
    val txs =
      listOf(
        TransactionRecord(
          id = 1L,
          accountId = cash.id,
          type = TransactionType.ADJUSTMENT,
          amount = 1_500L,
          direction = FlowDirection.OUT,
        ),
        TransactionRecord(
          id = 2L,
          accountId = cash.id,
          type = TransactionType.ADJUSTMENT,
          amount = 500L,
          direction = FlowDirection.IN,
        ),
      )

    val accBalance = BalanceCalculator.calculateAccountBalance(cash, txs)
    assertEquals(24_000L, accBalance.currentBalance)
    // Archived accounts are excluded from total balance
    assertEquals(24_000L, BalanceCalculator.calculateTotalBalance(listOf(cash, archived), txs))
    val summary = BalanceCalculator.summarizePeriod(txs)
    assertEquals(0L, summary.income)
    assertEquals(0L, summary.spending)
  }

  @Test
  fun smsDiscrepancyDetection() {
    val match = BalanceCalculator.checkDiscrepancy(bank.id, 500_000L, 500_000L)
    assertFalse(match.hasDiscrepancy)
    assertEquals(0L, match.difference)

    val mismatch = BalanceCalculator.checkDiscrepancy(bank.id, 500_000L, 495_000L)
    assertTrue(mismatch.hasDiscrepancy)
    assertEquals(-5_000L, mismatch.difference)
  }

  @Test
  fun duplicateReferenceCheckIsScopedPerAccountAndIgnoresBlanks() {
    val existing =
      listOf(
        TransactionRecord(id = 1L, accountId = bank.id, type = TransactionType.EXPENSE, amount = 100L, reference = "REF-123"),
        TransactionRecord(id = 2L, accountId = bank.id, type = TransactionType.EXPENSE, amount = 100L, reference = "   "),
      )

    assertTrue(BalanceCalculator.isDuplicateReference(bank.id, "ref-123", existing))
    assertFalse(BalanceCalculator.isDuplicateReference(bank.id, "REF-123", existing, excludingTransactionId = 1L))
    assertFalse(BalanceCalculator.isDuplicateReference(telebirr.id, "REF-123", existing))
    assertFalse(BalanceCalculator.isDuplicateReference(bank.id, "", existing))
    assertFalse(BalanceCalculator.isDuplicateReference(bank.id, null, existing))
  }

  @Test
  fun paydayPeriodBoundsClampShortMonths() {
    val tz = TimeZone.getTimeZone("UTC")
    val feb10 =
      Calendar.getInstance(tz).apply {
        clear()
        set(2026, Calendar.FEBRUARY, 10, 12, 0, 0)
      }.timeInMillis

    val (start, end) = BalanceCalculator.currentPeriodBounds(feb10, paydayStartDay = 31, timeZone = tz)
    val startCal = Calendar.getInstance(tz).apply { timeInMillis = start }
    val endCal = Calendar.getInstance(tz).apply { timeInMillis = end }

    assertEquals(Calendar.JANUARY, startCal.get(Calendar.MONTH))
    assertEquals(31, startCal.get(Calendar.DAY_OF_MONTH))
    assertEquals(Calendar.FEBRUARY, endCal.get(Calendar.MONTH))
    assertEquals(28, endCal.get(Calendar.DAY_OF_MONTH)) // clamped for non-leap Feb 2026
  }
}
