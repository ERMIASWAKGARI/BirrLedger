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
        .replace("USD", "", ignoreCase = true)
        .replace("Br", "", ignoreCase = true)
        .replace("$", "")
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
  ): String = formatAmount(santim, CURRENCY_CODE, includeCurrency, showPlusSign)

  /**
   * Formats minor units (santim/cents) with the given ISO currency code (e.g. "ETB 1,250.50", "USD 45.00").
   */
  fun formatAmount(
    minorUnits: Long,
    currencyCode: String,
    includeCurrency: Boolean = true,
    showPlusSign: Boolean = false,
  ): String {
    val isNegative = minorUnits < 0L
    val absUnits = kotlin.math.abs(minorUnits)
    val whole = absUnits / SANTIM_PER_BIRR
    val frac = absUnits % SANTIM_PER_BIRR

    val wholeFormatted = addThousandsSeparators(whole)
    val fracFormatted = frac.toString().padStart(2, '0')
    val sign =
      when {
        isNegative -> "-"
        showPlusSign && minorUnits > 0L -> "+"
        else -> ""
      }
    val code = currencyCode.ifBlank { CURRENCY_CODE }.uppercase()
    val prefix = if (includeCurrency) "$code " else ""
    return "$sign$prefix$wholeFormatted.$fracFormatted"
  }

  /**
   * Converts integer minor units between ETB and USD using a manual rate (ETB per 1 USD in santim).
   * Uses BigDecimal integer arithmetic with HALF_UP rounding to avoid floating-point drift.
   */
  fun convertAmount(
    minorUnits: Long,
    fromCurrency: String,
    toCurrency: String,
    usdToEtbRateSantim: Long,
  ): Long {
    val from = fromCurrency.ifBlank { CURRENCY_CODE }.uppercase()
    val to = toCurrency.ifBlank { CURRENCY_CODE }.uppercase()
    if (from == to || minorUnits == 0L || usdToEtbRateSantim <= 0L) return minorUnits

    val amount = BigDecimal.valueOf(minorUnits)
    val rate = BigDecimal.valueOf(usdToEtbRateSantim)
    val hundred = BigDecimal.valueOf(SANTIM_PER_BIRR)

    val converted =
      when {
        from == "USD" && to == "ETB" -> amount.multiply(rate).divide(hundred, 0, RoundingMode.HALF_UP)
        from == "ETB" && to == "USD" -> amount.multiply(hundred).divide(rate, 0, RoundingMode.HALF_UP)
        else -> amount
      }
    return try {
      converted.longValueExact().coerceIn(-MAX_AMOUNT_SANTIM, MAX_AMOUNT_SANTIM)
    } catch (_: ArithmeticException) {
      if (minorUnits > 0L) MAX_AMOUNT_SANTIM else -MAX_AMOUNT_SANTIM
    }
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
