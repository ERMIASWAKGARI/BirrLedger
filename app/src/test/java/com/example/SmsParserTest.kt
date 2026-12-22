package com.example

import com.example.domain.model.SmsDirection
import com.example.domain.sms.SmsParseResult
import com.example.domain.sms.SmsParser
import com.example.domain.sms.SmsTemplateRule
import com.example.domain.sms.TemplateCompileResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * All sample SMS senders and bodies below are strictly synthetic and marked DUMMY.
 */
class SmsParserTest {

  private val dummyOutTemplate =
    SmsTemplateRule(
      id = 1L,
      senderId = "DUMMY_BANK",
      name = "DUMMY Outgoing Payment",
      pattern = "DUMMY: You paid ETB {amount} to {counterparty}. Fee: ETB {fee}. Ref: {reference}. Bal: ETB {balance}. {skip}",
      direction = SmsDirection.OUT,
    )

  private val dummyInTemplate =
    SmsTemplateRule(
      id = 2L,
      senderId = "DUMMY_WALLET",
      name = "DUMMY Incoming Credit",
      pattern = "DUMMY: Received {amount} Br from {counterparty} (Ref {reference}). New balance {balance} Br.",
      direction = SmsDirection.IN,
    )

  private val dummyTransferTemplate =
    SmsTemplateRule(
      id = 3L,
      senderId = "DUMMY_BANK",
      name = "DUMMY Transfer",
      pattern = "DUMMY: Transferred ETB {amount} charge {fee} Ref#{reference} {skip}",
      direction = SmsDirection.TRANSFER,
    )

  @Test
  fun parsesCommasInAmountsFeesBalanceCounterpartyAndReference() {
    val body =
      "DUMMY: You paid ETB 12,450.75 to Sample Market PLC. Fee: ETB 15.25. Ref: DUM-2026-001. Bal: ETB 84,320.50. Thank you."

    val result =
      SmsParser.parse(
        sender = "dummy_bank",
        body = body,
        knownSenders = setOf("DUMMY_BANK"),
        templates = listOf(dummyOutTemplate),
      )

    assertTrue(result is SmsParseResult.Matched)
    val matched = result as SmsParseResult.Matched
    assertEquals(SmsDirection.OUT, matched.fields.direction)
    assertEquals(1_245_075L, matched.fields.amountSantim)
    assertEquals(1_525L, matched.fields.feeSantim)
    assertEquals(8_432_050L, matched.fields.balanceSantim)
    assertEquals("Sample Market PLC", matched.fields.counterparty)
    assertEquals("DUM-2026-001", matched.fields.reference)
  }

  @Test
  fun escapesRegexMetacharactersInLiteralTemplateText() {
    val body = "DUMMY: Received 3,200.5 Br from Sender Test (Ref TXN_99). New balance 9,100 Br."
    val result =
      SmsParser.parse(
        sender = "DUMMY_WALLET",
        body = body,
        knownSenders = setOf("DUMMY_WALLET"),
        templates = listOf(dummyInTemplate),
      )

    assertTrue(result is SmsParseResult.Matched)
    val fields = (result as SmsParseResult.Matched).fields
    assertEquals(SmsDirection.IN, fields.direction)
    assertEquals(320_050L, fields.amountSantim)
    assertEquals(0L, fields.feeSantim)
    assertEquals(910_000L, fields.balanceSantim)
    assertEquals("Sender Test", fields.counterparty)
    assertEquals("TXN_99", fields.reference)
  }

  @Test
  fun parsesTransferDirectionWithFee() {
    val body = "DUMMY: Transferred ETB 2,000.00 charge 3.50 Ref#TR-7788 extra note here"
    val result =
      SmsParser.parse(
        sender = "DUMMY_BANK",
        body = body,
        knownSenders = setOf("DUMMY_BANK"),
        templates = listOf(dummyOutTemplate, dummyTransferTemplate),
      )

    assertTrue(result is SmsParseResult.Matched)
    val matched = result as SmsParseResult.Matched
    assertEquals(SmsDirection.TRANSFER, matched.fields.direction)
    assertEquals(200_000L, matched.fields.amountSantim)
    assertEquals(350L, matched.fields.feeSantim)
    assertEquals("TR-7788", matched.fields.reference)
  }

  @Test
  fun joinsMultipartSmsBeforeParsing() {
    val parts =
      listOf(
        "DUMMY_BANK" to "DUMMY: You paid ETB 1,250.00 to Corner ",
        "OTHER_SENDER" to "DUMMY promo message ignored",
        "dummy_bank" to "Bakery. Fee: ETB 2.50. Ref: MP-44. ",
        "DUMMY_BANK" to "Bal: ETB 4,000.00. End.",
      )

    val joined = SmsParser.joinMultipartMessages(parts)
    assertEquals(2, joined.size)

    val (bankSender, bankBody) = joined.first()
    val bankResult =
      SmsParser.parse(
        sender = bankSender,
        body = bankBody,
        knownSenders = setOf("DUMMY_BANK"),
        templates = listOf(dummyOutTemplate),
      )
    assertTrue(bankResult is SmsParseResult.Matched)
    val fields = (bankResult as SmsParseResult.Matched).fields
    assertEquals(125_000L, fields.amountSantim)
    assertEquals(250L, fields.feeSantim)
    assertEquals("Corner Bakery", fields.counterparty)
    assertEquals("MP-44", fields.reference)
    assertEquals(400_000L, fields.balanceSantim)

    val (otherSender, otherBody) = joined[1]
    val unknownResult =
      SmsParser.parse(
        sender = otherSender,
        body = otherBody,
        knownSenders = setOf("DUMMY_BANK"),
        templates = listOf(dummyOutTemplate),
      )
    assertTrue(unknownResult is SmsParseResult.UnknownSender)
  }

  @Test
  fun knownSenderWithoutMatchingTemplateReturnsUnrecognised() {
    val result =
      SmsParser.parse(
        sender = "DUMMY_BANK",
        body = "DUMMY: Your one-time maintenance notice for Friday.",
        knownSenders = setOf("DUMMY_BANK"),
        templates = listOf(dummyOutTemplate),
      )
    assertTrue(result is SmsParseResult.Unrecognised)
  }

  @Test
  fun disabledTemplatesAreIgnored() {
    val disabled = dummyOutTemplate.copy(enabled = false)
    val result =
      SmsParser.parse(
        sender = "DUMMY_BANK",
        body = "DUMMY: You paid ETB 50.00 to Test. Fee: ETB 0. Ref: R1. Bal: ETB 100. ok",
        knownSenders = setOf("DUMMY_BANK"),
        templates = listOf(disabled),
      )
    assertTrue(result is SmsParseResult.Unrecognised)
  }

  @Test
  fun duplicateBodyHashNormalizesSenderCaseAndWhitespace() {
    val hash1 = SmsParser.computeBodyHash("DUMMY_BANK", "DUMMY: Paid ETB 100.00\nRef: X1")
    val hash2 = SmsParser.computeBodyHash("  dummy_bank ", "  DUMMY: Paid   ETB 100.00   Ref: X1  ")
    val hash3 = SmsParser.computeBodyHash("DUMMY_BANK", "DUMMY: Paid ETB 100.00 Ref: X2")

    assertEquals(hash1, hash2)
    assertNotEquals(hash1, hash3)
  }

  @Test
  fun compilerValidatesRequiredAndUnknownPlaceholders() {
    assertTrue(SmsParser.compileTemplate("DUMMY hello {unknown}") is TemplateCompileResult.Error)
    assertTrue(SmsParser.compileTemplate("DUMMY paid {counterparty}") is TemplateCompileResult.Error)
    assertTrue(SmsParser.compileTemplate("DUMMY {amount} and {amount}") is TemplateCompileResult.Error)
    assertTrue(SmsParser.compileTemplate("DUMMY paid {amount} to {counterparty}") is TemplateCompileResult.Success)
  }

  @Test
  fun livePreviewReturnsFieldsOrHelpfulError() {
    val ok =
      SmsParser.previewTemplate(
        pattern = "DUMMY: Paid {amount} fee {fee} ref {reference}",
        direction = SmsDirection.OUT,
        sampleBody = "DUMMY: Paid 1,500.25 fee 4.75 ref AB-10",
      )
    assertTrue(ok.isSuccess)
    assertEquals(150_025L, ok.getOrThrow().amountSantim)
    assertEquals(475L, ok.getOrThrow().feeSantim)

    val bad =
      SmsParser.previewTemplate(
        pattern = "DUMMY: Paid {amount} fee {fee}",
        direction = SmsDirection.OUT,
        sampleBody = "DUMMY: Totally unrelated text",
      )
    assertTrue(bad.isFailure)
  }
}
