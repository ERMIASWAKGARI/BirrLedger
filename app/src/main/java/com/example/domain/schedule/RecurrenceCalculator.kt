package com.example.domain.schedule

import com.example.domain.model.Frequency
import java.util.Calendar
import java.util.TimeZone

/**
 * Pure Kotlin API 24-safe ISO-8601 (yyyy-MM-dd) recurrence calculator for Bills and Equb rounds.
 */
object RecurrenceCalculator {

  fun todayIso(
    nowMillis: Long = System.currentTimeMillis(),
    timeZone: TimeZone = TimeZone.getDefault(),
  ): String {
    val c = Calendar.getInstance(timeZone).apply { timeInMillis = nowMillis }
    return formatIso(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
  }

  /** Parses yyyy-MM-dd into Triple(year, month1Based, day). Returns null if malformed. */
  fun parseIso(iso: String?): Triple<Int, Int, Int>? {
    val trimmed = iso?.trim() ?: return null
    val match = Regex("^(\\d{4})-(\\d{2})-(\\d{2})$").matchEntire(trimmed) ?: return null
    val y = match.groupValues[1].toIntOrNull() ?: return null
    val m = match.groupValues[2].toIntOrNull() ?: return null
    val d = match.groupValues[3].toIntOrNull() ?: return null
    if (m !in 1..12) return null
    val maxDay = daysInMonth(y, m - 1)
    if (d !in 1..maxDay) return null
    return Triple(y, m, d)
  }

  fun formatIso(year: Int, month1Based: Int, day: Int): String =
    "%04d-%02d-%02d".format(year, month1Based, day)

  /** Advances [isoDate] by one [frequency] step, clamping month-end dates (e.g., Jan 31 -> Feb 28). */
  fun advanceDate(isoDate: String, frequency: Frequency, steps: Int = 1): String {
    val parsed = parseIso(isoDate) ?: return isoDate
    val (year, month1, day) = parsed
    val month0 = month1 - 1
    return when (frequency) {
      Frequency.WEEKLY -> addDays(year, month0, day, 7 * steps)
      Frequency.BIWEEKLY -> addDays(year, month0, day, 14 * steps)
      Frequency.MONTHLY -> addMonthsClamped(year, month0, day, steps)
      Frequency.QUARTERLY -> addMonthsClamped(year, month0, day, 3 * steps)
      Frequency.YEARLY -> addMonthsClamped(year, month0, day, 12 * steps)
    }
  }

  /** Returns the due date for Equb [roundNumber] (1-based; round 1 == [startDateIso]). */
  fun roundDueDate(startDateIso: String, frequency: Frequency, roundNumber: Int): String {
    val offset = (roundNumber - 1).coerceAtLeast(0)
    return if (offset == 0) startDateIso else advanceDate(startDateIso, frequency, offset)
  }

  /** Returns integer day delta (target - today). Negative means overdue. */
  fun daysUntil(targetIso: String, todayIsoStr: String = todayIso()): Int? {
    val target = parseIso(targetIso) ?: return null
    val today = parseIso(todayIsoStr) ?: return null
    val utc = TimeZone.getTimeZone("UTC")
    val tCal = Calendar.getInstance(utc).apply { clear(); set(target.first, target.second - 1, target.third) }
    val cCal = Calendar.getInstance(utc).apply { clear(); set(today.first, today.second - 1, today.third) }
    return ((tCal.timeInMillis - cCal.timeInMillis) / DAY_MS).toInt()
  }

  fun formatRelativeDue(targetIso: String, todayIsoStr: String = todayIso()): String {
    val delta = daysUntil(targetIso, todayIsoStr) ?: return targetIso
    return when {
      delta < -1 -> "Overdue by ${-delta}d ($targetIso)"
      delta == -1 -> "Overdue by 1d"
      delta == 0 -> "Due today"
      delta == 1 -> "Due tomorrow"
      delta <= 7 -> "In $delta days ($targetIso)"
      else -> "Due $targetIso"
    }
  }

  private fun addDays(year: Int, month0: Int, day: Int, days: Int): String {
    val cal =
      Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(year, month0, day)
        add(Calendar.DAY_OF_YEAR, days)
      }
    return formatIso(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1, cal.get(Calendar.DAY_OF_MONTH))
  }

  private fun addMonthsClamped(year: Int, month0: Int, day: Int, months: Int): String {
    val totalMonths = year * 12 + month0 + months
    val newYear = totalMonths / 12
    val newMonth0 = totalMonths % 12
    val clampedDay = minOf(day, daysInMonth(newYear, newMonth0))
    return formatIso(newYear, newMonth0 + 1, clampedDay)
  }

  private fun daysInMonth(year: Int, month0: Int): Int {
    val cal =
      Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(year, month0, 1)
      }
    return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
  }

  private const val DAY_MS = 24L * 60L * 60L * 1000L
}
