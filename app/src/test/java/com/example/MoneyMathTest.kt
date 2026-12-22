package com.example

import com.example.domain.money.MoneyMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyMathTest {

  @Test
  fun parseEtbAvoidsFloatingPointDrift() {
    assertEquals(10L, MoneyMath.parseEtbToSantim("0.10"))
    assertEquals(20L, MoneyMath.parseEtbToSantim("0.20"))
    assertEquals(30L, MoneyMath.parseEtbToSantim("0.10")!! + MoneyMath.parseEtbToSantim("0.20")!!)
    assertEquals(125_050L, MoneyMath.parseEtbToSantim("1,250.50"))
    assertEquals(50_000L, MoneyMath.parseEtbToSantim("ETB 500"))
    assertEquals(75L, MoneyMath.parseEtbToSantim("Br 0.75"))
    assertEquals(1_250L, MoneyMath.parseEtbToSantim("12.5"))
  }

  @Test
  fun parseRejectsInvalidAndOverPrecisionInputs() {
    assertNull(MoneyMath.parseEtbToSantim(""))
    assertNull(MoneyMath.parseEtbToSantim("."))
    assertNull(MoneyMath.parseEtbToSantim("12.345"))
    assertNull(MoneyMath.parseEtbToSantim("-50"))
    assertEquals(-5_000L, MoneyMath.parseEtbToSantim("-50", allowNegative = true))
    assertNull(MoneyMath.parseEtbToSantim("1e5"))
  }

  @Test
  fun formatEtbFormatsPositiveNegativeAndThousands() {
    assertEquals("ETB 0.00", MoneyMath.formatEtb(0L))
    assertEquals("ETB 1,250.50", MoneyMath.formatEtb(125_050L))
    assertEquals("-ETB 45.05", MoneyMath.formatEtb(-4_505L))
    assertEquals("+ETB 1,000.00", MoneyMath.formatEtb(100_000L, showPlusSign = true))
    assertEquals("1,000.00", MoneyMath.formatEtb(100_000L, includeCurrency = false))
  }

  @Test
  fun normalizersHandleBlanksAndWhitespace() {
    assertNull(MoneyMath.normalizeReference(""))
    assertNull(MoneyMath.normalizeReference("   "))
    assertEquals("FT-99", MoneyMath.normalizeReference("  FT-99  "))
    assertEquals("abc shop", MoneyMath.normalizeCounterparty("  ABC   Shop "))
  }
}
