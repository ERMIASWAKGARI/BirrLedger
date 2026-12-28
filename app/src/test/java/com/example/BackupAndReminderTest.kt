package com.example

import com.example.data.local.entity.AccountEntity
import com.example.data.local.entity.BillEntity
import com.example.data.local.entity.BudgetEntity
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
import com.example.domain.backup.BackupCodec
import com.example.domain.backup.BackupCrypto
import com.example.domain.backup.BackupInspection
import com.example.domain.backup.BackupSettingsPayload
import com.example.domain.backup.BackupSnapshot
import com.example.domain.backup.CsvExporter
import com.example.domain.backup.MinimalJson
import com.example.domain.model.AccountType
import com.example.domain.model.CategoryKind
import com.example.domain.model.DebtDirection
import com.example.domain.model.DebtStatus
import com.example.domain.model.EqubPaymentKind
import com.example.domain.model.FlowDirection
import com.example.domain.model.Frequency
import com.example.domain.model.PendingSmsSource
import com.example.domain.model.PendingSmsStatus
import com.example.domain.model.SmsDirection
import com.example.domain.model.ThemeMode
import com.example.domain.model.TransactionSource
import com.example.domain.model.TransactionType
import com.example.platform.notifications.BudgetAlertEvaluator
import java.util.TimeZone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupAndReminderTest {

  private fun sampleSnapshot(): BackupSnapshot {
    val account1 = AccountEntity(id = 1L, name = "Telebirr", type = AccountType.TELEBIRR, openingBalance = 150_000L, senderIds = "DUMMY_SENDER")
    val account2 = AccountEntity(id = 2L, name = "Cash", type = AccountType.CASH, openingBalance = 20_000L)
    val account3 = AccountEntity(id = 3L, name = "Main Awash", type = AccountType.OTHER_BANK, openingBalance = 50_000L, customTypeLabel = "Awash Bank")
    val catFood = CategoryEntity(id = 1L, name = "Food", kind = CategoryKind.EXPENSE, icon = "restaurant", colorHex = 0xFFE57373L)
    val catFees = CategoryEntity(id = 2L, name = "Fees", kind = CategoryKind.EXPENSE, icon = "receipt", colorHex = 0xFF78909CL, isSystemFees = true)
    val template = SmsTemplateEntity(id = 1L, senderId = "DUMMY_SENDER", name = "Dummy Out", pattern = "DUMMY paid {amount}", direction = SmsDirection.OUT, sampleBody = "DUMMY paid 100", defaultAccountId = 1L)
    val pending = PendingSmsEntity(id = 1L, senderId = "DUMMY_SENDER", body = "DUMMY msg", bodyHash = "abc123", receivedAt = 1_760_000_000_000L, templateId = 1L, suggestedAccountId = 1L, parsedDirection = SmsDirection.OUT, parsedAmount = 50_000L, parsedFee = 500L, source = PendingSmsSource.PASTE, status = PendingSmsStatus.CONFIRMED, linkedTransactionId = 1L)
    val tx = TransactionEntity(id = 1L, accountId = 1L, type = TransactionType.EXPENSE, amount = 50_000L, fee = 500L, categoryId = 1L, counterparty = "Cafe", counterpartyNorm = "cafe", note = "Line1\n\"Line2\", =SUM(A1)", occurredAt = 1_760_000_000_000L, reference = "REF-01", source = TransactionSource.PASTE, sourceSmsHash = "abc123", pendingSmsId = 1L)
    val budget = BudgetEntity(id = 1L, scopeKey = "OVERALL", categoryId = null, limitAmount = 500_000L)
    val bill = BillEntity(id = 1L, name = "Internet", amount = 120_000L, frequency = Frequency.MONTHLY, nextDueDate = "2026-12-28", accountId = 1L, categoryId = 1L)
    val goal = SavingsGoalEntity(id = 1L, name = "Emergency", targetAmount = 1_000_000L, targetDate = "2027-06-30")
    val contrib = SavingsContributionEntity(id = 1L, goalId = 1L, amount = 100_000L, occurredAt = 1_760_000_000_000L, note = "Start")
    val equb = EqubEntity(id = 1L, name = "Office Equb", contributionAmount = 200_000L, frequency = Frequency.MONTHLY, members = 6, startDate = "2026-10-01", myPayoutRound = 3, defaultAccountId = 1L)
    val equbPay = EqubPaymentEntity(id = 1L, equbId = 1L, roundNumber = 1, kind = EqubPaymentKind.CONTRIBUTION, amount = 200_000L, occurredAt = 1_760_000_000_000L)
    val debt = DebtEntity(id = 1L, person = "Abebe", direction = DebtDirection.LENT, principalAmount = 300_000L, dueDate = "2027-01-15", status = DebtStatus.OPEN)
    val repay = DebtRepaymentEntity(id = 1L, debtId = 1L, amount = 100_000L, occurredAt = 1_760_000_000_000L, note = "Partial")

    return BackupSnapshot(
      exportedAt = 1_760_000_000_000L,
      settings = BackupSettingsPayload(paydayStartDay = 25, themeMode = ThemeMode.DARK),
      accounts = listOf(account1, account2, account3),
      categories = listOf(catFood, catFees),
      transactions = listOf(tx),
      smsTemplates = listOf(template),
      pendingSms = listOf(pending),
      budgets = listOf(budget),
      bills = listOf(bill),
      savingsGoals = listOf(goal),
      savingsContributions = listOf(contrib),
      equbs = listOf(equb),
      equbPayments = listOf(equbPay),
      debts = listOf(debt),
      debtRepayments = listOf(repay),
    )
  }

  @Test
  fun plainJsonRoundTrip_preservesExactLongsAndAllTables() {
    val original = sampleSnapshot()
    val json = BackupCodec.encodeToJson(original)
    val inspection = BackupCodec.inspectBackup(json)
    assertTrue(inspection is BackupInspection.Ready)
    val restored = (inspection as BackupInspection.Ready)
    assertFalse(restored.wasEncrypted)
    assertEquals(original, restored.snapshot)
  }

  @Test
  fun encryptedBackup_roundTripAndWrongPasswordRejection() {
    val original = sampleSnapshot()
    val plain = BackupCodec.encodeToJson(original)
    val encrypted = BackupCrypto.encryptJson(plain, "strong-pass-123")

    // Without password -> NeedsPassword
    assertTrue(BackupCodec.inspectBackup(encrypted) is BackupInspection.NeedsPassword)

    // Wrong password -> Invalid
    val wrong = BackupCodec.inspectBackup(encrypted, "wrong-password")
    assertTrue(wrong is BackupInspection.Invalid)

    // Correct password -> Ready with exact data
    val ok = BackupCodec.inspectBackup(encrypted, "strong-pass-123")
    assertTrue(ok is BackupInspection.Ready)
    val ready = ok as BackupInspection.Ready
    assertTrue(ready.wasEncrypted)
    assertEquals(original, ready.snapshot)
  }

  @Test
  fun encryptedBackup_rejectsTamperedCiphertext() {
    val plain = BackupCodec.encodeToJson(sampleSnapshot())
    val encrypted = BackupCrypto.encryptJson(plain, "birr-secret")
    val obj = MinimalJson.parse(encrypted) as MinimalJson.JsonObject
    val origCt = (obj.fields["ciphertext"] as MinimalJson.JsonString).value
    val flipped = origCt.dropLast(2) + if (origCt.endsWith("AA")) "BB" else "AA"
    obj.fields["ciphertext"] = MinimalJson.JsonString(flipped)
    val tampered = MinimalJson.stringify(obj)
    assertTrue(BackupCodec.inspectBackup(tampered, "birr-secret") is BackupInspection.Invalid)
  }

  @Test
  fun validator_rejectsBrokenForeignKeyFloatAmountAndBadDate() {
    val badFk = sampleSnapshot().copy(
      transactions = listOf(
        TransactionEntity(id = 1L, accountId = 999L, type = TransactionType.EXPENSE, amount = 100L, occurredAt = 1L)
      )
    )
    assertTrue(BackupCodec.inspectBackup(BackupCodec.encodeToJson(badFk)) is BackupInspection.Invalid)

    val badDate = sampleSnapshot().copy(
      bills = listOf(BillEntity(id = 1L, name = "Bad", amount = 100L, frequency = Frequency.MONTHLY, nextDueDate = "2025-02-29"))
    )
    assertTrue(BackupCodec.inspectBackup(BackupCodec.encodeToJson(badDate)) is BackupInspection.Invalid)

    val floatJson = """{"format":"birrledger-backup","schemaVersion":1,"accounts":[],"categories":[],"transactions":[{"id":1,"accountId":1,"type":"EXPENSE","amount":12.5,"occurredAt":1}]}"""
    assertTrue(BackupCodec.inspectBackup(floatJson) is BackupInspection.Invalid)

    val badDupRef = sampleSnapshot().copy(
      transactions = listOf(
        TransactionEntity(id = 1L, accountId = 1L, type = TransactionType.EXPENSE, amount = 100L, occurredAt = 1L, reference = "DUP1"),
        TransactionEntity(id = 2L, accountId = 1L, type = TransactionType.EXPENSE, amount = 200L, occurredAt = 2L, reference = "dup1"),
      )
    )
    assertTrue(BackupCodec.inspectBackup(BackupCodec.encodeToJson(badDupRef)) is BackupInspection.Invalid)
  }

  @Test
  fun csvExporter_escapesQuotesNewlinesAndFormulaInjection() {
    val s = sampleSnapshot()
    val csv = CsvExporter.exportTransactions(s.transactions, s.accounts, s.categories, TimeZone.getTimeZone("UTC"))
    assertTrue(csv.startsWith("Date,Type,Account,To Account,Category,Amount (ETB),Fee (ETB),Direction,Counterparty,Reference,Source,Note"))
    assertTrue(csv.contains("500.00,5.00"))
    // Note has quotes, newline, and comma -> RFC 4180 quoted & escaped
    assertTrue(csv.contains("\"Line1\n\"\"Line2\"\", =SUM(A1)\""))

    val formulaTx = TransactionEntity(
      id = 9L,
      accountId = 1L,
      type = TransactionType.EXPENSE,
      amount = 10_000L,
      counterparty = "=HYPERLINK(\"x\")",
      occurredAt = 1_760_000_000_000L,
    )
    val formulaCsv = CsvExporter.exportTransactions(listOf(formulaTx), s.accounts, s.categories, TimeZone.getTimeZone("UTC"))
    assertTrue(formulaCsv.contains("\"'=HYPERLINK(\"\"x\"\")\""))
  }

  @Test
  fun budgetAlertEvaluator_triggersOncePerTierPerPeriod() {
    val catBudget = BudgetEntity(id = 2L, scopeKey = "CAT:1", categoryId = 1L, limitAmount = 100_000L)
    val first =
      BudgetAlertEvaluator.evaluate(
        periodKey = "2026-12",
        overallSpent = 80_000L,
        overallLimit = 100_000L,
        categoryBudgets = listOf(catBudget),
        spendingByCategory = mapOf(1L to 105_000L),
        categoryNames = mapOf(1L to "Food"),
        alreadyAlertedKeys = emptySet(),
      )
    assertEquals(2, first.size)
    assertTrue(first.any { it.key == "2026-12:OVERALL:80" })
    assertTrue(first.any { it.key == "2026-12:CAT:1:100" })

    // Re-evaluating with emitted keys produces zero duplicate alerts
    val second =
      BudgetAlertEvaluator.evaluate(
        periodKey = "2026-12",
        overallSpent = 85_000L,
        overallLimit = 100_000L,
        categoryBudgets = listOf(catBudget),
        spendingByCategory = mapOf(1L to 110_000L),
        categoryNames = mapOf(1L to "Food"),
        alreadyAlertedKeys = first.map { it.key }.toSet(),
      )
    assertTrue(second.isEmpty())
  }
}
