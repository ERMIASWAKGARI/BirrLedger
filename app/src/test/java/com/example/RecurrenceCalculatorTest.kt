package com.example

import com.example.domain.model.Frequency
import com.example.domain.schedule.RecurrenceCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RecurrenceCalculatorTest {

  @Test
  fun parseIso_validAndInvalidInputs() {
    assertEquals(Triple(2026, 12, 22), RecurrenceCalculator.parseIso("2026-12-22"))
    assertEquals(Triple(2024, 2, 29), RecurrenceCalculator.parseIso("2024-02-29"))
    assertNull(RecurrenceCalculator.parseIso("2025-02-29"))
    assertNull(RecurrenceCalculator.parseIso("2026-13-01"))
    assertNull(RecurrenceCalculator.parseIso("2026-04-31"))
    assertNull(RecurrenceCalculator.parseIso("22-12-2026"))
    assertNull(RecurrenceCalculator.parseIso(""))
    assertNull(RecurrenceCalculator.parseIso(null))
  }

  @Test
  fun advanceDate_weeklyAndBiweekly() {
    assertEquals("2026-01-08", RecurrenceCalculator.advanceDate("2026-01-01", Frequency.WEEKLY))
    assertEquals("2026-01-15", RecurrenceCalculator.advanceDate("2026-01-01", Frequency.BIWEEKLY))
    assertEquals("2026-03-01", RecurrenceCalculator.advanceDate("2026-02-22", Frequency.WEEKLY))
    assertEquals("2024-02-29", RecurrenceCalculator.advanceDate("2024-02-15", Frequency.BIWEEKLY))
  }

  @Test
  fun advanceDate_monthlyClampsMonthEndAndLeapYear() {
    // Non-leap year clamping
    assertEquals("2025-02-28", RecurrenceCalculator.advanceDate("2025-01-31", Frequency.MONTHLY))
    assertEquals("2025-02-28", RecurrenceCalculator.advanceDate("2025-01-30", Frequency.MONTHLY))
    assertEquals("2025-02-28", RecurrenceCalculator.advanceDate("2025-01-29", Frequency.MONTHLY))
    // Leap year clamping
    assertEquals("2024-02-29", RecurrenceCalculator.advanceDate("2024-01-31", Frequency.MONTHLY))
    assertEquals("2024-02-29", RecurrenceCalculator.advanceDate("2024-01-29", Frequency.MONTHLY))
    // 30-day month clamping and year rollover
    assertEquals("2025-04-30", RecurrenceCalculator.advanceDate("2025-03-31", Frequency.MONTHLY))
    assertEquals("2026-01-15", RecurrenceCalculator.advanceDate("2025-12-15", Frequency.MONTHLY))
  }

  @Test
  fun advanceDate_quarterlyAndYearly() {
    assertEquals("2025-04-30", RecurrenceCalculator.advanceDate("2025-01-31", Frequency.QUARTERLY))
    assertEquals("2026-02-28", RecurrenceCalculator.advanceDate("2025-11-30", Frequency.QUARTERLY))
    assertEquals("2025-02-28", RecurrenceCalculator.advanceDate("2024-02-29", Frequency.YEARLY))
    assertEquals("2026-06-15", RecurrenceCalculator.advanceDate("2025-06-15", Frequency.YEARLY))
  }

  @Test
  fun advanceDate_returnsInputIfMalformed() {
    assertEquals("not-a-date", RecurrenceCalculator.advanceDate("not-a-date", Frequency.MONTHLY))
  }

  @Test
  fun roundDueDate_oneBasedOffset() {
    assertEquals("2025-01-31", RecurrenceCalculator.roundDueDate("2025-01-31", Frequency.MONTHLY, 1))
    assertEquals("2025-02-28", RecurrenceCalculator.roundDueDate("2025-01-31", Frequency.MONTHLY, 2))
    assertEquals("2025-03-31", RecurrenceCalculator.roundDueDate("2025-01-31", Frequency.MONTHLY, 3))
    assertEquals("2025-01-15", RecurrenceCalculator.roundDueDate("2025-01-01", Frequency.WEEKLY, 3))
  }

  @Test
  fun daysUntil_andRelativeLabels() {
    assertEquals(0, RecurrenceCalculator.daysUntil("2026-12-22", "2026-12-22"))
    assertEquals(1, RecurrenceCalculator.daysUntil("2026-12-23", "2026-12-22"))
    assertEquals(-3, RecurrenceCalculator.daysUntil("2026-12-19", "2026-12-22"))
    assertNull(RecurrenceCalculator.daysUntil("bad", "2026-12-22"))

    assertEquals("Due today", RecurrenceCalculator.formatRelativeDue("2026-12-22", "2026-12-22"))
    assertEquals("Due tomorrow", RecurrenceCalculator.formatRelativeDue("2026-12-23", "2026-12-22"))
    assertEquals("Overdue by 1d", RecurrenceCalculator.formatRelativeDue("2026-12-21", "2026-12-22"))
    assertEquals("Overdue by 3d (2026-12-19)", RecurrenceCalculator.formatRelativeDue("2026-12-19", "2026-12-22"))
    assertEquals("In 5 days (2026-12-27)", RecurrenceCalculator.formatRelativeDue("2026-12-27", "2026-12-22"))
    assertEquals("Due 2027-01-10", RecurrenceCalculator.formatRelativeDue("2027-01-10", "2026-12-22"))
  }
}
