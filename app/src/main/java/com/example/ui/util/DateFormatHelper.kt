package com.example.ui.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object DateFormatHelper {
  fun formatShortDate(millis: Long): String =
    SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date(millis))

  fun formatMonthYear(millis: Long): String =
    SimpleDateFormat("MMMM yyyy", Locale.US).format(Date(millis))

  fun formatDayHeading(millis: Long): String {
    val today = startOfDay(System.currentTimeMillis())
    val target = startOfDay(millis)
    return when {
      target == today -> "Today"
      target == today - DAY_MS -> "Yesterday"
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
