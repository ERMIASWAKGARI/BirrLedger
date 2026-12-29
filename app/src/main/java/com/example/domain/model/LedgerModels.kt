package com.example.domain.model

enum class AccountType(val displayName: String) {
  TELEBIRR("Telebirr"),
  CBE("CBE"),
  CBE_BIRR("CBE Birr"),
  OTHER_BANK("Other Bank"),
  CASH("Cash"),
}

enum class CategoryKind(val displayName: String) {
  EXPENSE("Expense"),
  INCOME("Income"),
}

enum class TransactionType(val displayName: String) {
  INCOME("Income"),
  EXPENSE("Expense"),
  TRANSFER("Transfer"),
  LEND("Lend"),
  BORROW("Borrow"),
  REPAYMENT("Repayment"),
  EQUB_CONTRIBUTION("Equb Contribution"),
  EQUB_PAYOUT("Equb Payout"),
  ADJUSTMENT("Adjustment"),
}

enum class TransactionSource {
  MANUAL,
  SMS,
  PASTE,
  ADJUSTMENT,
}

enum class SmsDirection {
  IN,
  OUT,
  TRANSFER,
}

enum class PendingSmsStatus {
  PENDING,
  UNRECOGNISED,
  CONFIRMED,
  IGNORED,
}

enum class PendingSmsSource {
  BROADCAST,
  PASTE,
}

enum class Frequency(val displayName: String) {
  WEEKLY("Weekly"),
  BIWEEKLY("Biweekly"),
  MONTHLY("Monthly"),
  QUARTERLY("Quarterly"),
  YEARLY("Yearly"),
}

enum class EqubPaymentKind {
  CONTRIBUTION,
  PAYOUT,
}

enum class DebtDirection {
  LENT,
  BORROWED,
}

enum class DebtStatus {
  OPEN,
  SETTLED,
}

/** Sign qualifier used by REPAYMENT (IN = collecting lent money, OUT = repaying borrowed) and ADJUSTMENT. */
enum class FlowDirection {
  IN,
  OUT,
}

enum class ThemeMode(val displayName: String) {
  SYSTEM("System"),
  LIGHT("Light"),
  DARK("Dark"),
}

enum class CalendarMode(val displayName: String) {
  GREGORIAN("Gregorian"),
  ETHIOPIAN("Ethiopian"),
}

enum class AppLanguage(val displayName: String, val localeTag: String) {
  EN("English", "en"),
  AM("አማርኛ", "am"),
  OM("Afaan Oromoo", "om"),
}

enum class AppCurrency(val code: String, val displayName: String, val symbol: String) {
  ETB("ETB", "Ethiopian Birr", "ETB"),
  USD("USD", "US Dollar", "$");

  companion object {
    fun fromCode(raw: String?): AppCurrency =
      entries.firstOrNull { it.code.equals(raw?.trim(), ignoreCase = true) } ?: ETB
  }
}

data class AccountSnapshot(
  val id: Long,
  val openingBalance: Long,
  val archived: Boolean = false,
)

data class TransactionRecord(
  val id: Long = 0,
  val accountId: Long,
  val toAccountId: Long? = null,
  val type: TransactionType,
  val amount: Long,
  val fee: Long = 0L,
  val categoryId: Long? = null,
  val direction: FlowDirection? = null,
  val reference: String? = null,
  val occurredAt: Long = 0L,
)

data class AccountBalance(
  val accountId: Long,
  val openingBalance: Long,
  val currentBalance: Long,
)

data class BalanceDiscrepancy(
  val accountId: Long,
  val calculatedBalance: Long,
  val reportedBalance: Long,
  val difference: Long,
) {
  val hasDiscrepancy: Boolean
    get() = difference != 0L
}

data class PeriodSummary(
  val income: Long,
  val spending: Long,
  val fees: Long,
  val equbSavings: Long,
) {
  val netCashFlow: Long
    get() = income - spending
}
