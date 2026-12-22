package com.example

import com.example.domain.model.SmsDirection
import com.example.domain.sms.AiSmsDraftParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AiSmsDraftParserTest {

  @Test
  fun parseSmsDraftJson_extractsExactSantimAmountsAndOptionalFields() {
    val json =
      """
      {
        "direction": "OUT",
        "amount": "1250.50",
        "fee": "12.25",
        "balance": "8420.00",
        "counterparty": "  DUMMY Coffee Shop  ",
        "reference": "TXN-998811",
        "note": "Card payment"
      }
      """.trimIndent()

    val draft = AiSmsDraftParser.parseSmsDraftJson(json).getOrThrow()
    assertEquals(SmsDirection.OUT, draft.direction)
    assertEquals(125_050L, draft.amountSantim)
    assertEquals(1_225L, draft.feeSantim)
    assertEquals(842_000L, draft.balanceSantim)
    assertEquals("DUMMY Coffee Shop", draft.counterparty)
    assertEquals("TXN-998811", draft.reference)
    assertEquals("Card payment", draft.note)
  }

  @Test
  fun parseSmsDraftJson_handlesMinimalIncomeWithNullOptionals() {
    val json =
      """
      {
        "direction": "IN",
        "amount": "5000",
        "fee": null,
        "balance": null,
        "counterparty": null,
        "reference": null,
        "note": null
      }
      """.trimIndent()

    val draft = AiSmsDraftParser.parseSmsDraftJson(json).getOrThrow()
    assertEquals(SmsDirection.IN, draft.direction)
    assertEquals(500_000L, draft.amountSantim)
    assertEquals(0L, draft.feeSantim)
    assertNull(draft.balanceSantim)
    assertNull(draft.counterparty)
    assertNull(draft.reference)
    assertNull(draft.note)
  }

  @Test
  fun parseSmsDraftJson_rejectsMissingOrZeroAmount() {
    assertTrue(AiSmsDraftParser.parseSmsDraftJson("""{"direction":"OUT"}""").isFailure)
    assertTrue(AiSmsDraftParser.parseSmsDraftJson("""{"direction":"OUT","amount":"0.00"}""").isFailure)
    assertTrue(AiSmsDraftParser.parseSmsDraftJson("""{"direction":"OUT","amount":"abc"}""").isFailure)
    assertTrue(AiSmsDraftParser.parseSmsDraftJson("""not json""").isFailure)
  }

  @Test
  fun parseTemplateDraftJson_validatesMatchingDraftAgainstSampleBody() {
    val sample = "DUMMY paid Br 450.75 to Sample Store fee Br 5.00 bal Br 1200.25 ref ABC123"
    val json =
      """
      {
        "name": "DUMMY Payment",
        "direction": "OUT",
        "pattern": "DUMMY paid Br {amount} to {counterparty} fee Br {fee} bal Br {balance} ref {reference}"
      }
      """.trimIndent()

    val draft = AiSmsDraftParser.parseTemplateDraftJson(json, sample).getOrThrow()
    assertEquals("DUMMY Payment", draft.name)
    assertEquals(SmsDirection.OUT, draft.direction)
    assertTrue(draft.matchesSample)
    assertNull(draft.validationMessage)
    assertEquals(45_075L, draft.previewFields?.amountSantim)
    assertEquals(500L, draft.previewFields?.feeSantim)
    assertEquals(120_025L, draft.previewFields?.balanceSantim)
    assertEquals("Sample Store", draft.previewFields?.counterparty)
    assertEquals("ABC123", draft.previewFields?.reference)
  }

  @Test
  fun parseTemplateDraftJson_flagsInvalidPlaceholderOrMismatch() {
    val sample = "DUMMY sent Br 300.00"
    val badPlaceholder =
      """
      {
        "name": "Bad Draft",
        "direction": "OUT",
        "pattern": "DUMMY sent Br {money}"
      }
      """.trimIndent()
    val res1 = AiSmsDraftParser.parseTemplateDraftJson(badPlaceholder, sample).getOrThrow()
    assertFalse(res1.matchesSample)
    assertTrue(res1.validationMessage.orEmpty().contains("Unknown placeholder"))

    val mismatch =
      """
      {
        "name": "Mismatch Draft",
        "direction": "OUT",
        "pattern": "DUMMY received Br {amount}"
      }
      """.trimIndent()
    val res2 = AiSmsDraftParser.parseTemplateDraftJson(mismatch, sample).getOrThrow()
    assertFalse(res2.matchesSample)
    assertTrue(res2.validationMessage.orEmpty().isNotBlank())
  }
}
