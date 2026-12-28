package com.example.ui.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import com.example.data.local.entity.AccountEntity
import com.example.domain.model.AccountType
import com.example.domain.model.AppLanguage
import com.example.domain.model.CalendarMode
import com.example.domain.model.CategoryKind
import com.example.domain.model.DebtDirection
import com.example.domain.model.DebtStatus
import com.example.domain.model.Frequency
import com.example.domain.model.SmsDirection
import com.example.domain.model.ThemeMode
import com.example.domain.model.TransactionType
import com.example.domain.schedule.RecurrenceCalculator
import com.example.ui.viewmodel.DateRangeFilter

/**
 * Provides the active in-app language to the entire Compose tree so switching between
 * English, Amharic (አማርኛ), and Afaan Oromo (Afaan Oromoo) updates every screen immediately.
 */
val LocalAppLanguage = staticCompositionLocalOf { AppLanguage.EN }

@Composable
fun tr(en: String, am: String, om: String): String =
  AppStrings.tr(LocalAppLanguage.current, en, am, om)

/**
 * Centralized localized strings and enum label formatters for English, Amharic, and Afaan Oromo.
 */
object AppStrings {
  fun tr(lang: AppLanguage, en: String, am: String, om: String): String = when (lang) {
    AppLanguage.AM -> am
    AppLanguage.OM -> om
    AppLanguage.EN -> en
  }

  // Navigation & primary headings
  fun navHome(lang: AppLanguage) = tr(lang, "Home", "መነሻ", "Mana")
  fun navHistory(lang: AppLanguage) = tr(lang, "History", "ታሪክ", "Seenaa")
  fun navBudget(lang: AppLanguage) = tr(lang, "Budget", "በጀት", "Baajata")
  fun navPlans(lang: AppLanguage) = tr(lang, "Plans", "ዕቅዶች", "Karoora")
  fun navMore(lang: AppLanguage) = tr(lang, "More", "ተጨማሪ", "Dabalata")
  fun quickAdd(lang: AppLanguage) = tr(lang, "Add Entry", "መዝግብ", "Galmee")
  fun totalBalance(lang: AppLanguage) = tr(lang, "Total Balance", "ጠቅላላ ቀሪ", "Haftee Waliigalaa")
  fun income(lang: AppLanguage) = tr(lang, "Income", "ገቢ", "Galii")
  fun spending(lang: AppLanguage) = tr(lang, "Spending", "ወጪ", "Baasii")
  fun spent(lang: AppLanguage) = tr(lang, "Spent", "የወጣ", "Kan Bahe")
  fun fees(lang: AppLanguage) = tr(lang, "Fees", "ክፍያዎች", "Kaffaltii")
  fun monthlyReport(lang: AppLanguage) = tr(lang, "Monthly Report", "ወርሃዊ ሪፖርት", "Gabaasa Ji'aa")
  fun accounts(lang: AppLanguage) = tr(lang, "Accounts", "ሂሳቦች", "Herrega")
  fun hideBalance(lang: AppLanguage) = tr(lang, "Hide balance", "ቀሪ ደብቅ", "Haftee dhoksi")
  fun showBalance(lang: AppLanguage) = tr(lang, "Show balance", "ቀሪ አሳይ", "Haftee mul'isi")
  fun hideAllBalances(lang: AppLanguage) = tr(lang, "Hide all balances", "ሁሉንም ቀሪዎች ደብቅ", "Haftee hunda dhoksi")
  fun showAllBalances(lang: AppLanguage) = tr(lang, "Show all balances", "ሁሉንም ቀሪዎች አሳይ", "Haftee hunda mul'isi")

  fun safePerDayLabel(lang: AppLanguage, daysLeft: Int): String = when (lang) {
    AppLanguage.AM -> "በቀን (ለ$daysLeft ቀን)"
    AppLanguage.OM -> "Guyyaatti (guyyaa $daysLeft)"
    AppLanguage.EN -> "Safe per day ($daysLeft day${if (daysLeft == 1) "" else "s"} left)"
  }

  fun lockTitle(lang: AppLanguage) = tr(lang, "BirrLedger Locked", "BirrLedger ተቆልፏል", "BirrLedger Cufameera")
  fun lockSubtitle(lang: AppLanguage) = tr(
    lang,
    "Unlock with your fingerprint, face, or device PIN",
    "በጣት አሻራ፣ ፊት ወይም የስልክ ፒን ይክፈቱ",
    "Ashaaraa qubaa, fuula ykn PIN bilbilaatiin bani",
  )
  fun lockButton(lang: AppLanguage) = tr(lang, "Unlock", "ክፈት", "Bani")

  // Shared common words
  fun back(lang: AppLanguage) = tr(lang, "Back", "ተመለስ", "Deebi'i")
  fun save(lang: AppLanguage) = tr(lang, "Save", "አስቀምጥ", "Olkaa'i")
  fun saving(lang: AppLanguage) = tr(lang, "Saving...", "በማስቀመጥ ላይ...", "Olkaa'amaa jira...")
  fun cancel(lang: AppLanguage) = tr(lang, "Cancel", "ሰርዝ", "Haqi")
  fun delete(lang: AppLanguage) = tr(lang, "Delete", "አጥፋ", "Balleessi")
  fun remove(lang: AppLanguage) = tr(lang, "Remove", "አስወግድ", "Kaasi")
  fun edit(lang: AppLanguage) = tr(lang, "Edit", "አርትዕ", "Gulaali")
  fun add(lang: AppLanguage) = tr(lang, "Add", "ጨምር", "Dabali")
  fun done(lang: AppLanguage) = tr(lang, "Done", "ተጠናቋል", "Xumurame")
  fun ok(lang: AppLanguage) = tr(lang, "OK", "እሺ", "Tole")
  fun apply(lang: AppLanguage) = tr(lang, "Apply", "ተግብር", "Raawwadhu")
  fun reset(lang: AppLanguage) = tr(lang, "Reset", "ዳግም አስጀምር", "Deebisi")
  fun confirm(lang: AppLanguage) = tr(lang, "Confirm", "አረጋግጥ", "Mirkaneessi")
  fun ignore(lang: AppLanguage) = tr(lang, "Ignore", "ተወው", "Dhiisi")
  fun open(lang: AppLanguage) = tr(lang, "Open", "ክፈት", "Bani")
  fun enable(lang: AppLanguage) = tr(lang, "Enable", "አብራ", "Bani")
  fun all(lang: AppLanguage) = tr(lang, "All", "ሁሉም", "Hunda")
  fun archive(lang: AppLanguage) = tr(lang, "Archive", "አስቀምጥ", "Kuusi")
  fun restore(lang: AppLanguage) = tr(lang, "Restore", "መልስ", "Deebisi")
  fun defaultLabel(lang: AppLanguage) = tr(lang, "Default", "ነባሪ", "Durtoo")
  fun manage(lang: AppLanguage) = tr(lang, "Manage", "አስተዳድር", "Bulchi")
  fun amount(lang: AppLanguage) = tr(lang, "Amount", "መጠን", "Hanga")
  fun category(lang: AppLanguage) = tr(lang, "Category", "ምድብ", "Gosa")
  fun account(lang: AppLanguage) = tr(lang, "Account", "ሂሳብ", "Herrega")
  fun type(lang: AppLanguage) = tr(lang, "Type", "ዓይነት", "Gosa")
  fun name(lang: AppLanguage) = tr(lang, "Name", "ስም", "Maqaa")
  fun date(lang: AppLanguage) = tr(lang, "Date", "ቀን", "Guyyaa")
  fun feeOptional(lang: AppLanguage) = tr(lang, "Fee (optional)", "ክፍያ (አማራጭ)", "Kaffaltii (filannoo)")
  fun refOptional(lang: AppLanguage) = tr(lang, "Reference (optional)", "ማጣቀሻ (አማራጭ)", "Wabii (filannoo)")
  fun noteOptional(lang: AppLanguage) = tr(lang, "Note (optional)", "ማስታወሻ (አማራጭ)", "Yaadannoo (filannoo)")

  // Domain enum formatters
  fun accountType(type: AccountType, lang: AppLanguage): String = when (type) {
    AccountType.TELEBIRR -> tr(lang, "Telebirr", "ቴሌብር", "Telebirr")
    AccountType.CBE -> tr(lang, "CBE", "ንግድ ባንክ", "CBE")
    AccountType.CBE_BIRR -> tr(lang, "CBE Birr", "ሲቢኢ ብር", "CBE Birr")
    AccountType.OTHER_BANK -> tr(lang, "Other Bank", "ሌላ ባንክ", "Baankii Biraa")
    AccountType.CASH -> tr(lang, "Cash", "ጥሬ ገንዘብ", "Maallaqa Harkaa")
  }

  fun accountTypeDisplay(account: AccountEntity, lang: AppLanguage): String =
    account.customTypeLabel?.takeIf { it.isNotBlank() } ?: accountType(account.type, lang)

  fun txType(type: TransactionType, lang: AppLanguage): String = when (type) {
    TransactionType.INCOME -> tr(lang, "Income", "ገቢ", "Galii")
    TransactionType.EXPENSE -> tr(lang, "Expense", "ወጪ", "Baasii")
    TransactionType.TRANSFER -> tr(lang, "Transfer", "ማስተላለፍ", "Dabarsa")
    TransactionType.LEND -> tr(lang, "Lend", "ብድር መስጠት", "Liqeessuu")
    TransactionType.BORROW -> tr(lang, "Borrow", "መበደር", "Liqeeffachuu")
    TransactionType.REPAYMENT -> tr(lang, "Repayment", "ብድር ክፍያ", "Kaffaltii Liqii")
    TransactionType.EQUB_CONTRIBUTION -> tr(lang, "Equb Contribution", "እቁብ መዋጮ", "Buusii Iqqubii")
    TransactionType.EQUB_PAYOUT -> tr(lang, "Equb Payout", "እቁብ ክፍያ", "Kaffaltii Iqqubii")
    TransactionType.ADJUSTMENT -> tr(lang, "Adjustment", "ማስተካከያ", "Sirreeffama")
  }

  fun categoryKind(kind: CategoryKind, lang: AppLanguage): String = when (kind) {
    CategoryKind.EXPENSE -> tr(lang, "Expense", "ወጪ", "Baasii")
    CategoryKind.INCOME -> tr(lang, "Income", "ገቢ", "Galii")
  }

  fun frequency(freq: Frequency, lang: AppLanguage): String = when (freq) {
    Frequency.WEEKLY -> tr(lang, "Weekly", "ሳምንታዊ", "Torbaniin")
    Frequency.BIWEEKLY -> tr(lang, "Biweekly", "በየ2 ሳምንቱ", "Torban 2n")
    Frequency.MONTHLY -> tr(lang, "Monthly", "ወርሃዊ", "Ji'aan")
    Frequency.QUARTERLY -> tr(lang, "Quarterly", "በየ3 ወሩ", "Ji'a 3n")
    Frequency.YEARLY -> tr(lang, "Yearly", "ዓመታዊ", "Waggaatiin")
  }

  fun debtDirection(dir: DebtDirection, lang: AppLanguage): String = when (dir) {
    DebtDirection.LENT -> tr(lang, "Lent", "የተሰጠ", "Kan Liqeessame")
    DebtDirection.BORROWED -> tr(lang, "Borrowed", "የተወሰደ", "Kan Liqeeffame")
  }

  fun debtStatus(status: DebtStatus, lang: AppLanguage): String = when (status) {
    DebtStatus.OPEN -> tr(lang, "Open", "ክፍት", "Banaa")
    DebtStatus.SETTLED -> tr(lang, "Settled", "ተከፍሏል", "Xumurame")
  }

  fun smsDirection(dir: SmsDirection, lang: AppLanguage): String = when (dir) {
    SmsDirection.IN -> tr(lang, "In", "ገቢ", "Seene")
    SmsDirection.OUT -> tr(lang, "Out", "ወጪ", "Bahe")
    SmsDirection.TRANSFER -> tr(lang, "Transfer", "ማስተላለፍ", "Dabarsa")
  }

  fun themeMode(mode: ThemeMode, lang: AppLanguage): String = when (mode) {
    ThemeMode.SYSTEM -> tr(lang, "System", "ስርዓት", "Sirna")
    ThemeMode.LIGHT -> tr(lang, "Light", "ብሩህ", "Ifaa")
    ThemeMode.DARK -> tr(lang, "Dark", "ጨለማ", "Dukkana")
  }

  fun calendarMode(mode: CalendarMode, lang: AppLanguage): String = when (mode) {
    CalendarMode.GREGORIAN -> tr(lang, "Gregorian", "ግሪጎሪያን", "Goorgooriyaan")
    CalendarMode.ETHIOPIAN -> tr(lang, "Ethiopian", "ኢትዮጵያዊ", "Itoophiyaa")
  }

  fun dateRangeFilter(filter: DateRangeFilter, lang: AppLanguage): String = when (filter) {
    DateRangeFilter.ALL -> tr(lang, "All dates", "ሁሉም ቀናት", "Guyyoota hunda")
    DateRangeFilter.THIS_PERIOD -> tr(lang, "This month", "ይህ ወር", "Ji'a kana")
    DateRangeFilter.LAST_7_DAYS -> tr(lang, "Last 7 days", "ያለፉት 7 ቀናት", "Guyyoota 7 darban")
    DateRangeFilter.LAST_30_DAYS -> tr(lang, "Last 30 days", "ያለፉት 30 ቀናት", "Guyyoota 30 darban")
  }

  fun relativeDue(isoDate: String, lang: AppLanguage, todayIso: String = RecurrenceCalculator.todayIso()): String {
    val delta = RecurrenceCalculator.daysUntil(isoDate, todayIso) ?: return isoDate
    return when {
      delta == 0 -> tr(lang, "Due today", "ዛሬ ይደርሳል", "Har'a gaha")
      delta == 1 -> tr(lang, "Due tomorrow", "ነገ ይደርሳል", "Boru gaha")
      delta > 1 -> tr(lang, "Due in $delta days", "በ$delta ቀን ውስጥ", "Guyyaa $delta keessatti")
      delta == -1 -> tr(lang, "Overdue by 1 day", "1 ቀን አልፏል", "Guyyaa 1 darbe")
      else -> tr(lang, "Overdue by ${-delta} days", "${-delta} ቀን አልፏል", "Guyyaa ${-delta} darbe")
    }
  }

  fun categoryIconLabel(key: String, fallback: String, lang: AppLanguage): String = when (key) {
    "restaurant" -> tr(lang, "Food", "ምግብ", "Nyaata")
    "directions_bus" -> tr(lang, "Transport", "ትራንስፖርት", "Geejjiba")
    "home" -> tr(lang, "Home", "ቤት", "Mana")
    "bolt" -> tr(lang, "Utilities", "አገልግሎቶች", "Tajaajila")
    "wifi" -> tr(lang, "Internet", "ኢንተርኔት", "Intarneeta")
    "family_restroom" -> tr(lang, "Family", "ቤተሰብ", "Maatii")
    "medical_services" -> tr(lang, "Health", "ጤና", "Fayyaa")
    "school" -> tr(lang, "Education", "ትምህርት", "Barnoota")
    "shopping_bag" -> tr(lang, "Shopping", "ግብይት", "Bittaa")
    "movie" -> tr(lang, "Fun", "መዝናኛ", "Bashannana")
    "volunteer_activism" -> tr(lang, "Giving", "ስጦታ", "Kennaa")
    "receipt_long" -> tr(lang, "Fees", "ክፍያዎች", "Kaffaltii")
    "payments" -> tr(lang, "Salary", "ደመወዝ", "Mindaa")
    "work" -> tr(lang, "Work", "ሥራ", "Hojii")
    "card_giftcard" -> tr(lang, "Gift", "ስጦታ", "Kennaa")
    "category" -> tr(lang, "Other", "ሌላ", "Biraa")
    "add_circle" -> tr(lang, "Plus", "ተጨማሪ", "Dabalata")
    else -> fallback
  }

  fun accountIconLabel(key: String, fallback: String, lang: AppLanguage): String = when (key) {
    "bank" -> tr(lang, "Bank", "ባንክ", "Baankii")
    "wallet" -> tr(lang, "Wallet", "ቦርሳ", "Borsaa")
    "phone" -> tr(lang, "Mobile", "ሞባይል", "Mobaayila")
    "card" -> tr(lang, "Card", "ካርድ", "Kaardii")
    "savings" -> tr(lang, "Savings", "ቁጠባ", "Qusannaa")
    "cash" -> tr(lang, "Cash", "ጥሬ ገንዘብ", "Maallaqa")
    "store" -> tr(lang, "Business", "ንግድ", "Daldala")
    "work" -> tr(lang, "Work", "ሥራ", "Hojii")
    "home" -> tr(lang, "Home", "ቤት", "Mana")
    else -> fallback
  }
}
