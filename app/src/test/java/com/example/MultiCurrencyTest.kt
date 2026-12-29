package com.example

import com.example.domain.model.AppCurrency
import com.example.domain.money.MoneyMath
import org.junit.Assert.assertEquals
import org.junit.Test

class MultiCurrencyTest {

  @Test
  fun fromCodeDefaultsToEtbForUnknownOrBlank() {
    assertEquals(AppCurrency.ETB, AppCurrency.fromCode(null))
    assertEquals(AppCurrency.ETB, AppCurrency.fromCode(""))
    assertEquals(AppCurrency.ETB, AppCurrency.fromCode("EUR"))
    assertEquals(AppCurrency.ETB, AppCurrency.fromCode("etb"))
    assertEquals(AppCurrency.USD, AppCurrency.fromCode("USD"))
    assertEquals(AppCurrency.USD, AppCurrency.fromCode("usd"))
  }

  @Test
  fun parseEtbToSantimAcceptsUsdAndDollarSymbols() {
    assertEquals(1250L, MoneyMath.parseEtbToSantim("$12.50"))
    assertEquals(1250L, MoneyMath.parseEtbToSantim("USD 12.50"))
    assertEquals(100000L, MoneyMath.parseEtbToSantim("usd 1,000"))
    assertEquals(500L, MoneyMath.parseEtbToSantim("ETB 5.00"))
  }

  @Test
  fun formatAmountFormatsEtbAndUsdWithSigns() {
    assertEquals("ETB 1,250.50", MoneyMath.formatAmount(125_050L, "ETB"))
    assertEquals("USD 45.25", MoneyMath.formatAmount(4_525L, "USD"))
    assertEquals("+USD 45.25", MoneyMath.formatAmount(4_525L, "USD", showPlusSign = true))
    assertEquals("-USD 45.25", MoneyMath.formatAmount(-4_525L, "USD"))
    assertEquals("45.25", MoneyMath.formatAmount(4_525L, "USD", includeCurrency = false))
    assertEquals("ETB 10.00", MoneyMath.formatAmount(1_000L, ""))
  }

  @Test
  fun convertAmountHandlesSameCurrencyAndHalfUpRounding() {
    val rate = 12_500L // 125.00 ETB per 1 USD
    assertEquals(5_000L, MoneyMath.convertAmount(5_000L, "ETB", "ETB", rate))
    assertEquals(5_000L, MoneyMath.convertAmount(5_000L, "USD", "USD", rate))
    assertEquals(0L, MoneyMath.convertAmount(0L, "USD", "ETB", rate))

    // $10.00 -> ETB 1,250.00
    assertEquals(125_000L, MoneyMath.convertAmount(1_000L, "USD", "ETB", rate))
    // ETB 1,250.00 -> $10.00
    assertEquals(1_000L, MoneyMath.convertAmount(125_000L, "ETB", "USD", rate))
    // $1.00 at 125.33 -> ETB 125.33
    assertEquals(12_533L, MoneyMath.convertAmount(100L, "USD", "ETB", 12_533L))
    // ETB 100.00 at 125.00 -> $0.80
    assertEquals(80L, MoneyMath.convertAmount(10_000L, "ETB", "USD", rate))
    // ETB 1.00 at 130.00 -> 100/130 = 0.769... -> $0.01 (1 cent)
    assertEquals(1L, MoneyMath.convertAmount(100L, "ETB", "USD", 13_000L))
  }
}
