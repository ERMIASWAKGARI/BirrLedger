package com.example.domain.sms

import com.example.domain.backup.MinimalJson
import com.example.domain.model.SmsDirection
import com.example.domain.money.MoneyMath

/**
 * Result of asking Gemini to extract fields from a single unrecognised SMS.
 * Amounts are strictly converted from exact decimal strings to whole santim Longs.
 */
data class AiParsedSmsDraft(
  val direction: SmsDirection,
  val amountSantim: Long,
  val feeSantim: Long = 0L,
  val balanceSantim: Long? = null,
  val counterparty: String? = null,
  val reference: String? = null,
  val note: String? = null,
)

/**
 * Result of asking Gemini to draft a reusable BirrLedger SMS template pattern.
 * [matchesSample] and [validationMessage] come from running the drafted pattern
 * through [SmsParser.previewTemplate] locally on the original SMS body.
 */
data class AiTemplateDraft(
  val name: String,
  val direction: SmsDirection,
  val pattern: String,
  val matchesSample: Boolean,
  val validationMessage: String? = null,
  val previewFields: ParsedSmsFields? = null,
)

/**
 * Pure Kotlin strict parser for structured JSON responses returned by Gemini.
 * Preserves exact santim precision via [MoneyMath.parseEtbToSantim].
 */
object AiSmsDraftParser {

  fun parseDirection(raw: String?): SmsDirection {
    return when (raw?.trim()?.uppercase()) {
      "IN", "INCOME", "CREDIT", "RECEIVED" -> SmsDirection.IN
      "TRANSFER" -> SmsDirection.TRANSFER
      else -> SmsDirection.OUT
    }
  }

  fun parseSmsDraftJson(rawJson: String): Result<AiParsedSmsDraft> {
    return runCatching {
      val obj = MinimalJson.parse(rawJson.trim()) as? MinimalJson.JsonObject
        ?: throw IllegalArgumentException("Expected a JSON object for parsed SMS.")
      val fields = obj.fields

      val amountRaw = stringOrNull(fields["amount"])?.trim().orEmpty()
      if (amountRaw.isEmpty()) {
        throw IllegalArgumentException("Could not find a transaction amount in this SMS.")
      }
      val amountSantim = MoneyMath.parseEtbToSantim(amountRaw)
        ?: throw IllegalArgumentException("Invalid amount format returned: \"$amountRaw\".")
      if (amountSantim <= 0L) {
        throw IllegalArgumentException("Transaction amount must be greater than zero.")
      }

      val feeRaw = stringOrNull(fields["fee"])?.trim().orEmpty()
      val feeSantim =
        if (feeRaw.isEmpty() || feeRaw == "0" || feeRaw == "0.00") 0L
        else MoneyMath.parseEtbToSantim(feeRaw) ?: 0L

      val balanceRaw = stringOrNull(fields["balance"])?.trim().orEmpty()
      val balanceSantim =
        if (balanceRaw.isEmpty()) null
        else MoneyMath.parseEtbToSantim(balanceRaw, allowNegative = true)

      val counterparty = stringOrNull(fields["counterparty"])?.replace(Regex("\\s+"), " ")?.trim()?.ifEmpty { null }
      val reference = MoneyMath.normalizeReference(stringOrNull(fields["reference"]))
      val note = stringOrNull(fields["note"])?.trim()?.ifEmpty { null }
      val direction = parseDirection(stringOrNull(fields["direction"]))

      AiParsedSmsDraft(
        direction = direction,
        amountSantim = amountSantim,
        feeSantim = feeSantim,
        balanceSantim = balanceSantim,
        counterparty = counterparty,
        reference = reference,
        note = note,
      )
    }
  }

  fun parseTemplateDraftJson(rawJson: String, sampleBody: String): Result<AiTemplateDraft> {
    return runCatching {
      val obj = MinimalJson.parse(rawJson.trim()) as? MinimalJson.JsonObject
        ?: throw IllegalArgumentException("Expected a JSON object for template draft.")
      val fields = obj.fields

      val name = stringOrNull(fields["name"])?.trim()?.ifEmpty { "AI Drafted Format" } ?: "AI Drafted Format"
      val direction = parseDirection(stringOrNull(fields["direction"]))
      val pattern = stringOrNull(fields["pattern"])?.trim().orEmpty()
      if (pattern.isEmpty()) {
        throw IllegalArgumentException("AI returned an empty template pattern.")
      }

      val compileResult = SmsParser.compileTemplate(pattern)
      if (compileResult is TemplateCompileResult.Error) {
        return@runCatching AiTemplateDraft(
          name = name,
          direction = direction,
          pattern = pattern,
          matchesSample = false,
          validationMessage = compileResult.message,
        )
      }

      val preview = SmsParser.previewTemplate(pattern, direction, sampleBody)
      if (preview.isSuccess) {
        AiTemplateDraft(
          name = name,
          direction = direction,
          pattern = pattern,
          matchesSample = true,
          validationMessage = null,
          previewFields = preview.getOrNull(),
        )
      } else {
        AiTemplateDraft(
          name = name,
          direction = direction,
          pattern = pattern,
          matchesSample = false,
          validationMessage = preview.exceptionOrNull()?.message ?: "Draft did not match this SMS yet — adjust before saving.",
        )
      }
    }
  }

  private fun stringOrNull(value: MinimalJson.JsonValue?): String? {
    return when (value) {
      is MinimalJson.JsonString -> value.value
      is MinimalJson.JsonLong -> value.value.toString()
      else -> null
    }
  }
}
