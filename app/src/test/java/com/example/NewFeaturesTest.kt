package com.example

import com.example.data.local.entity.AccountEntity
import com.example.data.local.entity.BudgetEntity
import com.example.data.local.entity.CategoryEntity
import com.example.domain.backup.BackupCodec
import com.example.domain.backup.BackupInspection
import com.example.domain.backup.BackupSettingsPayload
import com.example.domain.backup.BackupSnapshot
import com.example.domain.calendar.EthiopianCalendar
import com.example.domain.calendar.EthiopianDate
import com.example.domain.ledger.BudgetCalculator
import com.example.domain.ledger.BudgetProgress
import com.example.domain.model.AccountType
import com.example.domain.model.AppLanguage
import com.example.domain.model.CalendarMode
import com.example.domain.model.CategoryKind
import com.example.domain.model.ThemeMode
import com.example.domain.model.TransactionRecord
import com.example.domain.model.TransactionType
import com.example.domain.report.MonthlyReportCalculator
import java.util.Calendar
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NewFeaturesTest {

  private fun utcMillis(year: Int, monthOneBased: Int, day: Int, hour: Int = 12): Long =
    Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
      clear()
      set(year, monthOneBased - 1, day, hour, 0, 0)
    }.timeInMillis

  @Test
  fun ethiopianCalendar_knownNewYearAndPagumeDates() {
    // 2024-09-11 Gregorian = Meskerem 1, 2017 EC (following 2024 Gregorian leap year -> Sep 11)
    assertEquals(EthiopianDate(2017, 1, 1), EthiopianCalendar.fromGregorian(2024, 9, 11))
    // 2025-09-11 Gregorian = Meskerem 1, 2018 EC
    assertEquals(EthiopianDate(2018, 1, 1), EthiopianCalendar.fromGregorian(2025, 9, 11))
    // 2023-09-11 Gregorian = Pagume 6, 2015 EC (Ethiopian leap year before 2016)
    assertEquals(EthiopianDate(2015, 13, 6), EthiopianCalendar.fromGregorian(2023, 9, 11))
    // 2024-09-10 Gregorian = Pagume 5, 2016 EC
    assertEquals(EthiopianDate(2016, 13, 5), EthiopianCalendar.fromGregorian(2024, 9, 10))
    // Localized month labels
    assertEquals("Meskerem", EthiopianCalendar.monthName(1, AppLanguage.EN))
    assertEquals("መስከረም", EthiopianCalendar.monthName(1, AppLanguage.AM))
    assertEquals("Fulbaana", EthiopianCalendar.monthName(1, AppLanguage.OM))
  }

  @Test
  fun budgetCalculator_safeToSpendAndRollover() {
    val utc = TimeZone.getTimeZone("UTC")
    val period = BudgetCalculator.currentPeriod(utcMillis(2026, 4, 21), startDay = 1, timeZone = utc)
    // April 21..April 30 inclusive = 10 days left
    assertEquals(10, BudgetCalculator.daysRemainingInPeriod(period, utcMillis(2026, 4, 21), utc))
    // April 30 = last day -> 1 day left
    assertEquals(1, BudgetCalculator.daysRemainingInPeriod(period, utcMillis(2026, 4, 30), utc))

    val prev = BudgetCalculator.previousPeriod(period, startDay = 1, timeZone = utc)
    assertEquals(2026, prev.startYear)
    assertEquals(Calendar.MARCH, prev.startMonth)

    assertEquals(30_000L, BudgetCalculator.rolloverFromPrevious(baseLimitSantim = 100_000L, previousSpentSantim = 70_000L, rolloverEnabled = true))
    assertEquals(0L, BudgetCalculator.rolloverFromPrevious(baseLimitSantim = 100_000L, previousSpentSantim = 120_000L, rolloverEnabled = true))
    assertEquals(0L, BudgetCalculator.rolloverFromPrevious(baseLimitSantim = 100_000L, previousSpentSantim = 50_000L, rolloverEnabled = false))

    val progress =
      BudgetProgress(
        categoryId = null,
        limitSantim = 130_000L,
        spentSantim = 30_000L,
        baseLimitSantim = 100_000L,
        rolloverSantim = 30_000L,
        rolloverEnabled = true,
      )
    assertEquals(10_000L, progress.safeToSpendPerDay(daysRemaining = 10))
    val over = progress.copy(spentSantim = 150_000L)
    assertEquals(0L, over.safeToSpendPerDay(daysRemaining = 5))
  }

  @Test
  fun monthlyReportCalculator_computesDeltasSavingsRateAndRankings() {
    val utc = TimeZone.getTimeZone("UTC")
    val current = BudgetCalculator.currentPeriod(utcMillis(2026, 4, 15), startDay = 1, timeZone = utc)
    val previous = BudgetCalculator.previousPeriod(current, startDay = 1, timeZone = utc)

    val txs =
      listOf(
        // Previous period: income 1000, spending 500
        TransactionRecord(id = 1L, accountId = 1L, type = TransactionType.INCOME, amount = 100_000L, occurredAt = utcMillis(2026, 3, 5)),
        TransactionRecord(id = 2L, accountId = 1L, type = TransactionType.EXPENSE, amount = 50_000L, categoryId = 10L, occurredAt = utcMillis(2026, 3, 12)),
        // Current period: income 1200 (+20%), spending 600 (+20%) incl fee 20 -> savings 600 -> 50%
        TransactionRecord(id = 3L, accountId = 1L, type = TransactionType.INCOME, amount = 120_000L, occurredAt = utcMillis(2026, 4, 2)),
        TransactionRecord(id = 4L, accountId = 1L, type = TransactionType.EXPENSE, amount = 30_000L, fee = 1_000L, categoryId = 10L, occurredAt = utcMillis(2026, 4, 6)),
        TransactionRecord(id = 5L, accountId = 1L, type = TransactionType.EXPENSE, amount = 19_000L, categoryId = 10L, occurredAt = utcMillis(2026, 4, 7)),
        TransactionRecord(id = 6L, accountId = 1L, type = TransactionType.EXPENSE, amount = 10_000L, categoryId = 11L, occurredAt = utcMillis(2026, 4, 8)),
      )
    val report =
      MonthlyReportCalculator.build(
        transactions = txs,
        currentPeriod = current,
        previousPeriod = previous,
        categoryNames = mapOf(10L to "Food", 11L to "Transport", 99L to "Fees"),
        counterpartiesByTxId = mapOf(4L to "Tomoca", 5L to "tomoca", 6L to "Ride"),
        feesCategoryId = 99L,
      )

    assertEquals(60_000L, report.currentNetSavings)
    assertEquals(50, report.savingsRatePercent)
    assertEquals(20, report.incomeDeltaPercent)
    assertEquals(20, report.spendingDeltaPercent)
    assertNull(report.feesDeltaPercent) // previous fees was 0
    assertEquals("Food", report.topCategories.first().label)
    assertEquals("Tomoca", report.topMerchants.first().label)
    assertEquals(2, report.topMerchants.first().count)
    assertEquals(50_000L, report.topMerchants.first().amountSantim)
  }

  @Test
  fun backupCodec_roundTripsNewOptionalFieldsAndReadsLegacyJson() {
    val snap =
      BackupSnapshot(
        exportedAt = 1_760_000_000_000L,
        settings =
          BackupSettingsPayload(
            paydayStartDay = 1,
            themeMode = ThemeMode.LIGHT,
            calendarMode = CalendarMode.ETHIOPIAN,
            appLanguage = AppLanguage.AM,
          ),
        accounts =
          listOf(
            AccountEntity(
              id = 1L,
              name = "Awash Savings",
              type = AccountType.OTHER_BANK,
              openingBalance = 250_000L,
              customTypeLabel = "Awash Bank",
              iconKey = "savings",
              colorHex = 0xFF0B6E4FL,
            )
          ),
        categories = listOf(CategoryEntity(id = 1L, name = "Food", kind = CategoryKind.EXPENSE, icon = "restaurant", colorHex = 0xFFE57373L)),
        transactions = emptyList(),
        smsTemplates = emptyList(),
        pendingSms = emptyList(),
        budgets = listOf(BudgetEntity(id = 1L, scopeKey = "OVERALL", categoryId = null, limitAmount = 500_000L, rolloverEnabled = true)),
        bills = emptyList(),
        savingsGoals = emptyList(),
        savingsContributions = emptyList(),
        equbs = emptyList(),
        equbPayments = emptyList(),
        debts = emptyList(),
        debtRepayments = emptyList(),
      )

    val json = BackupCodec.encodeToJson(snap)
    val restored = BackupCodec.inspectBackup(json)
    assertTrue(restored is BackupInspection.Ready)
    assertEquals(snap, (restored as BackupInspection.Ready).snapshot)

    // Legacy backup missing new optional fields defaults safely
    val legacyJson =
      """{"format":"birrledger-backup","schemaVersion":1,"settings":{"paydayStartDay":1,"themeMode":"SYSTEM"},"accounts":[{"id":1,"name":"Cash","type":"CASH","openingBalance":1000}],"categories":[],"transactions":[],"budgets":[{"id":1,"scopeKey":"OVERALL","limitAmount":50000}]}"""
    val legacyInspection = BackupCodec.inspectBackup(legacyJson)
    assertTrue(legacyInspection is BackupInspection.Ready)
    val legacySnap = (legacyInspection as BackupInspection.Ready).snapshot
    assertEquals(CalendarMode.GREGORIAN, legacySnap.settings.calendarMode)
    assertEquals(AppLanguage.EN, legacySnap.settings.appLanguage)
    assertNull(legacySnap.accounts.first().iconKey)
    assertNull(legacySnap.accounts.first().colorHex)
    assertEquals(false, legacySnap.budgets.first().rolloverEnabled)
  }
}
