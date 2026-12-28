package com.example.ui.util

import com.example.domain.calendar.EthiopianCalendar
import com.example.domain.ledger.BudgetPeriod
import com.example.domain.model.AppLanguage
import com.example.domain.model.CalendarMode
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object DateFormatHelper {
  @Volatile var calendarMode: CalendarMode = CalendarMode.GREGORIAN
  @Volatile var appLanguage: AppLanguage = AppLanguage.EN

  fun configure(mode: CalendarMode, language: AppLanguage) {
    calendarMode = mode
    appLanguage = language
  }

  fun formatShortDate(millis: Long): String =
    if (calendarMode == CalendarMode.ETHIOPIAN) {
      EthiopianCalendar.formatShort(millis, appLanguage)
    } else {
      SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date(millis))
    }

  fun formatMonthYear(millis: Long): String =
    if (calendarMode == CalendarMode.ETHIOPIAN) {
      EthiopianCalendar.formatMonthYear(millis, appLanguage)
    } else {
      SimpleDateFormat("MMMM yyyy", Locale.US).format(Date(millis))
    }

  fun formatPeriodShort(period: BudgetPeriod): String =
    if (calendarMode == CalendarMode.ETHIOPIAN) {
      val ed = EthiopianCalendar.fromMillis(period.startMillis)
      EthiopianCalendar.monthName(ed.month, appLanguage, short = true)
    } else {
      period.shortLabel
    }

  fun formatPeriodRange(period: BudgetPeriod): String =
    if (calendarMode == CalendarMode.ETHIOPIAN) {
      val lastInclusive = period.endMillisExclusive - DAY_MS
      "${EthiopianCalendar.formatDayMonth(period.startMillis, appLanguage)} – ${EthiopianCalendar.formatDayMonth(lastInclusive, appLanguage)}"
    } else {
      period.rangeLabel
    }

  fun formatDayHeading(millis: Long): String {
    val today = startOfDay(System.currentTimeMillis())
    val target = startOfDay(millis)
    return when {
      target == today ->
        when (appLanguage) {
          AppLanguage.AM -> "ዛሬ"
          AppLanguage.OM -> "Har'a"
          AppLanguage.EN -> "Today"
        }
      target == today - DAY_MS ->
        when (appLanguage) {
          AppLanguage.AM -> "ትናንት"
          AppLanguage.OM -> "Kaleessa"
          AppLanguage.EN -> "Yesterday"
        }
      calendarMode == CalendarMode.ETHIOPIAN ->
        EthiopianCalendar.formatWithWeekday(millis, appLanguage)
      else -> SimpleDateFormat("EEE, MMM d, yyyy", Locale.US).format(Date(millis))
    }
  }

  fun formatTime(millis: Long): String =
    SimpleDateFormat("h:mm a", Locale.US).format(Date(millis))

  fun startOfDay(millis: Long): Long =
    Calendar.getInstance().apply {
      timeInMillis = millis
      set(Calendar.HOUR_OF_DAY, 0)
      set(Calendar.MINUTE, 0)
      set(Calendar.SECOND, 0)
      set(Calendar.MILLISECOND, 0)
    }.timeInMillis

  fun endOfDayExclusive(millis: Long): Long =
    Calendar.getInstance().apply {
      timeInMillis = startOfDay(millis)
      add(Calendar.DAY_OF_YEAR, 1)
    }.timeInMillis

  const val DAY_MS: Long = 24L * 60L * 60L * 1000L
}
