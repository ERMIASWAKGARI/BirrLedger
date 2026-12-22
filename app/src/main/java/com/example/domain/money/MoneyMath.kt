package com.example.domain.money

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Strict integer-based ETB money helpers. All amounts are stored as whole santim (1 ETB = 100 santim)
 * in a [Long] and never passed through Double or Float.
 */
object MoneyMath {
  const val SANTIM_PER_BIRR: Long = 100L
  const val CURRENCY_CODE: String = "ETB"

  private val MAX_AMOUNT_SANTIM = Long.MAX_VALUE / 4

  /**
   * Parses a user-entered ETB amount string (e.g., "1,250.50", "500", "0.75", "12.5")
   * into whole santim. Returns null if invalid, negative, or exceeding safe bounds.
   */
  fun parseEtbToSantim(input: String, allowNegative: Boolean = false): Long? {
    val cleaned =
      input
        .trim()
        .replace(",", "")
        .replace("ETB", "", ignoreCase = true)
        .replace("Br", "", ignoreCase = true)
        .replace(" ", "")
    if (cleaned.isEmpty() || cleaned == "." || cleaned == "-" || cleaned == "+") return null

    // Reject exponent notation or more than 2 decimal places
    val match = Regex("^([+-]?)(\\d*)(?:\\.(\\d{0,2}))?$").matchEntire(cleaned) ?: return null
    val sign = match.groupValues[1]
    val wholeStr = match.groupValues[2]
    val fracStr = match.groupValues[3]
    if (wholeStr.isEmpty() && fracStr.isEmpty()) return null
    if (sign == "-" && !allowNegative) return null

    val bd =
      try {
        BigDecimal(cleaned).setScale(2, RoundingMode.UNNECESSARY)
      } catch (_: Exception) {
        return null
      }

    return try {
      val santim = bd.movePointRight(2).longValueExact()
      if (santim == Long.MIN_VALUE || kotlin.math.abs(santim) > MAX_AMOUNT_SANTIM) null
      else santim
    } catch (_: ArithmeticException) {
      null
    }
  }

  /**
   * Formats santim as "ETB 1,250.50" or "-ETB 1,250.50".
   * Optionally prefixes "+" for positive signed values.
   */
  fun formatEtb(
    santim: Long,
    includeCurrency: Boolean = true,
    showPlusSign: Boolean = false,
  ): String {
    val isNegative = santim < 0L
    val absSantim = kotlin.math.abs(santim)
    val birr = absSantim / SANTIM_PER_BIRR
    val remSantim = absSantim % SANTIM_PER_BIRR

    val birrFormatted = addThousandsSeparators(birr)
    val fracFormatted = remSantim.toString().padStart(2, '0')
    val sign =
      when {
        isNegative -> "-"
        showPlusSign && santim > 0L -> "+"
        else -> ""
      }
    val prefix = if (includeCurrency) "$CURRENCY_CODE " else ""
    return "$sign$prefix$birrFormatted.$fracFormatted"
  }

  /** Converts santim to editable text suitable for a money input field (e.g., "1250.50" or "500"). */
  fun santimToInputString(santim: Long): String {
    if (santim == 0L) return ""
    val isNegative = santim < 0L
    val absSantim = kotlin.math.abs(santim)
    val birr = absSantim / SANTIM_PER_BIRR
    val rem = absSantim % SANTIM_PER_BIRR
    val sign = if (isNegative) "-" else ""
    return if (rem == 0L) "$sign$birr" else "$sign$birr.${rem.toString().padStart(2, '0')}"
  }

  /** Normalizes a reference string so blank values become null for unique SQLite indexing. */
  fun normalizeReference(reference: String?): String? {
    val trimmed = reference?.trim().orEmpty()
    return trimmed.ifEmpty { null }
  }

  /** Normalizes a counterparty name for consistent last-used category lookup. */
  fun normalizeCounterparty(counterparty: String?): String? {
    val collapsed = counterparty?.trim()?.replace(Regex("\\s+"), " ")?.lowercase().orEmpty()
    return collapsed.ifEmpty { null }
  }

  private fun addThousandsSeparators(value: Long): String {
    val raw = value.toString()
    if (raw.length <= 3) return raw
    val sb = StringBuilder(raw.length + raw.length / 3)
    var count = 0
    for (i in raw.length - 1 downTo 0) {
      if (count == 3) {
        sb.append(',')
        count = 0
      }
      sb.append(raw[i])
      count++
    }
    return sb.reverse().toString()
  }
}
