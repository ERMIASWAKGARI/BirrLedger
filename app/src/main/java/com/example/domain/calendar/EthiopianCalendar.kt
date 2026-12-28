package com.example.domain.calendar

import com.example.domain.model.AppLanguage
import java.util.Calendar
import java.util.TimeZone

data class EthiopianDate(
  val year: Int,
  val month: Int, // 1..13 (13 = Pagume)
  val day: Int,   // 1..30 (1..5 or 6 for Pagume)
)

/**
 * Pure Kotlin Gregorian ↔ Ethiopian calendar converter using exact Julian Day Number (JDN) math.
 * Handles all 13 Ethiopian months including Pagume leap years.
 */
object EthiopianCalendar {
  private const val ETHIOPIC_EPOCH_JDN = 1723856

  private val MONTHS_EN =
    arrayOf(
      "Meskerem",
      "Tikimt",
      "Hidar",
      "Tahsas",
      "Tir",
      "Yekatit",
      "Megabit",
      "Miazia",
      "Ginbot",
      "Sene",
      "Hamle",
      "Nehase",
      "Pagume",
    )

  private val MONTHS_SHORT_EN =
    arrayOf("Mes", "Tik", "Hid", "Tah", "Tir", "Yek", "Meg", "Mia", "Gin", "Sen", "Ham", "Neh", "Pag")

  private val MONTHS_AM =
    arrayOf(
      "መስከረም",
      "ጥቅምት",
      "ኅዳር",
      "ታኅሣሥ",
      "ጥር",
      "የካቲት",
      "መጋቢት",
      "ሚያዝያ",
      "ግንቦት",
      "ሰኔ",
      "ሐምሌ",
      "ነሐሴ",
      "ጳጉሜን",
    )

  private val MONTHS_OM =
    arrayOf(
      "Fulbaana",
      "Onkololeessa",
      "Sadaasa",
      "Muddee",
      "Amajjii",
      "Guraandhala",
      "Bitootessa",
      "Ebla",
      "Caamsaa",
      "Waxabajjii",
      "Adoolessa",
      "Hagayya",
      "Qaammee",
    )

  private val MONTHS_SHORT_OM =
    arrayOf("Ful", "Onk", "Sad", "Mud", "Ama", "Gur", "Bit", "Ebl", "Caa", "Wax", "Ado", "Hag", "Qaa")

  private val WEEKDAYS_AM = arrayOf("እሑድ", "ሰኞ", "ማክሰኞ", "ረቡዕ", "ሐሙስ", "ዓርብ", "ቅዳሜ")
  private val WEEKDAYS_OM = arrayOf("Dil", "Wix", "Qib", "Rob", "Kam", "Jim", "San")
  private val WEEKDAYS_EN = arrayOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")

  fun fromGregorian(year: Int, monthOneBased: Int, day: Int): EthiopianDate {
    val jdn = gregorianToJdn(year, monthOneBased, day)
    return jdnToEthiopic(jdn)
  }

  fun fromMillis(millis: Long, timeZone: TimeZone = TimeZone.getDefault()): EthiopianDate {
    val cal = Calendar.getInstance(timeZone).apply { timeInMillis = millis }
    return fromGregorian(
      year = cal.get(Calendar.YEAR),
      monthOneBased = cal.get(Calendar.MONTH) + 1,
      day = cal.get(Calendar.DAY_OF_MONTH),
    )
  }

  fun monthName(month: Int, language: AppLanguage, short: Boolean = false): String {
    val idx = (month - 1).coerceIn(0, 12)
    return when (language) {
      AppLanguage.AM -> MONTHS_AM[idx]
      AppLanguage.OM -> if (short) MONTHS_SHORT_OM[idx] else MONTHS_OM[idx]
      AppLanguage.EN -> if (short) MONTHS_SHORT_EN[idx] else MONTHS_EN[idx]
    }
  }

  fun weekdayShort(calendarDayOfWeek: Int, language: AppLanguage): String {
    val idx = (calendarDayOfWeek - 1).coerceIn(0, 6)
    return when (language) {
      AppLanguage.AM -> WEEKDAYS_AM[idx]
      AppLanguage.OM -> WEEKDAYS_OM[idx]
      AppLanguage.EN -> WEEKDAYS_EN[idx]
    }
  }

  fun formatShort(millis: Long, language: AppLanguage, timeZone: TimeZone = TimeZone.getDefault()): String {
    val ed = fromMillis(millis, timeZone)
    return "${monthName(ed.month, language, short = true)} ${ed.day}, ${ed.year}"
  }

  fun formatMonthYear(millis: Long, language: AppLanguage, timeZone: TimeZone = TimeZone.getDefault()): String {
    val ed = fromMillis(millis, timeZone)
    return "${monthName(ed.month, language, short = false)} ${ed.year}"
  }

  fun formatDayMonth(millis: Long, language: AppLanguage, timeZone: TimeZone = TimeZone.getDefault()): String {
    val ed = fromMillis(millis, timeZone)
    return "${monthName(ed.month, language, short = true)} ${ed.day}"
  }

  fun formatWithWeekday(millis: Long, language: AppLanguage, timeZone: TimeZone = TimeZone.getDefault()): String {
    val cal = Calendar.getInstance(timeZone).apply { timeInMillis = millis }
    val ed = fromGregorian(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
    val wd = weekdayShort(cal.get(Calendar.DAY_OF_WEEK), language)
    return "$wd, ${monthName(ed.month, language, short = true)} ${ed.day}, ${ed.year}"
  }

  private fun gregorianToJdn(year: Int, month: Int, day: Int): Int {
    val a = (14 - month) / 12
    val y = year + 4800 - a
    val m = month + 12 * a - 3
    return day + (153 * m + 2) / 5 + 365 * y + y / 4 - y / 100 + y / 400 - 32045
  }

  private fun jdnToEthiopic(jdn: Int): EthiopianDate {
    val r = (jdn - ETHIOPIC_EPOCH_JDN) % 1461
    val n = (r % 365) + 365 * (r / 1460)
    val year = 4 * ((jdn - ETHIOPIC_EPOCH_JDN) / 1461) + r / 365 - r / 1460
    val month = (n / 30) + 1
    val day = (n % 30) + 1
    return EthiopianDate(year = year, month = month, day = day)
  }
}
