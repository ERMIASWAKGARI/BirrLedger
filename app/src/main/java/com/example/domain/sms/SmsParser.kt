package com.example.domain.sms

import com.example.domain.model.SmsDirection
import com.example.domain.money.MoneyMath
import java.security.MessageDigest

/** Pure domain template definition matching SmsTemplateEntity without Room dependency. */
data class SmsTemplateRule(
  val id: Long = 0L,
  val senderId: String,
  val name: String,
  val pattern: String,
  val direction: SmsDirection,
  val defaultAccountId: Long? = null,
  val enabled: Boolean = true,
)

data class ParsedSmsFields(
  val direction: SmsDirection,
  val amountSantim: Long,
  val feeSantim: Long = 0L,
  val balanceSantim: Long? = null,
  val counterparty: String? = null,
  val reference: String? = null,
)

sealed interface SmsParseResult {
  data class Matched(
    val template: SmsTemplateRule,
    val fields: ParsedSmsFields,
  ) : SmsParseResult

  data class Unrecognised(
    val senderId: String,
    val body: String,
    val reason: String,
  ) : SmsParseResult

  data class UnknownSender(
    val senderId: String,
  ) : SmsParseResult
}

data class CompiledTemplate(
  val regex: Regex,
  val placeholders: List<String>,
)

sealed interface TemplateCompileResult {
  data class Success(val compiled: CompiledTemplate) : TemplateCompileResult
  data class Error(val message: String) : TemplateCompileResult
}

/**
 * Pure Kotlin SMS template compiler, parser, multipart PDU joiner, and SHA-256 deduplicator.
 * Supports placeholders: {amount}, {fee}, {balance}, {counterparty}, {reference}, {skip}.
 * Zero bank sender names or message wording are hardcoded.
 */
object SmsParser {
  val SUPPORTED_PLACEHOLDERS = listOf("amount", "fee", "balance", "counterparty", "reference", "skip")

  private val PLACEHOLDER_TOKEN_REGEX = Regex("\\{([a-zA-Z_]+)\\}")
  private val MONEY_CAPTURE = "([\\d,]+(?:\\.\\d{1,2})?)"
  private val REF_CAPTURE = "([A-Za-z0-9._/-]+)"
  private val COUNTERPARTY_CAPTURE = "(.+?)"
  private val SKIP_CAPTURE = "(?:.*?)"

  /** Normalizes a sender ID for case-insensitive trimmed matching. */
  fun normalizeSender(sender: String?): String =
    sender?.trim()?.replace(Regex("\\s+"), " ")?.lowercase().orEmpty()

  /** Checks whether [sender] matches any user-configured sender in [knownSenders]. */
  fun isKnownSender(sender: String, knownSenders: Set<String>): Boolean {
    val norm = normalizeSender(sender)
    if (norm.isEmpty()) return false
    return knownSenders.any { normalizeSender(it) == norm }
  }

  /**
   * Joins multipart SMS segments belonging to the same sender while preserving order.
   * Each input pair is (originatingAddress, messageBodyPart).
   */
  fun joinMultipartMessages(parts: List<Pair<String, String>>): List<Pair<String, String>> {
    val grouped = LinkedHashMap<String, Pair<String, StringBuilder>>()
    for ((rawSender, bodyPart) in parts) {
      val key = normalizeSender(rawSender)
      if (key.isEmpty()) continue
      val entry = grouped[key]
      if (entry == null) {
        grouped[key] = rawSender.trim() to StringBuilder(bodyPart)
      } else {
        entry.second.append(bodyPart)
      }
    }
    return grouped.values.map { (sender, builder) -> sender to builder.toString() }
  }

  /** Computes a deterministic SHA-256 hex hash over normalized sender and whitespace-collapsed body. */
  fun computeBodyHash(sender: String, body: String): String {
    val normSender = normalizeSender(sender)
    val normBody = body.trim().replace(Regex("\\s+"), " ")
    val payload = "$normSender\u0000$normBody".toByteArray(Charsets.UTF_8)
    val digest = MessageDigest.getInstance("SHA-256").digest(payload)
    val sb = StringBuilder(digest.size * 2)
    for (b in digest) {
      sb.append(String.format("%02x", b))
    }
    return sb.toString()
  }

  /** Compiles a user-editable template pattern into a case-insensitive Regex. */
  fun compileTemplate(pattern: String): TemplateCompileResult {
    val trimmed = pattern.trim()
    if (trimmed.isEmpty()) {
      return TemplateCompileResult.Error("Template pattern cannot be empty.")
    }

    val placeholders = mutableListOf<String>()
    val regexBuilder = StringBuilder("^\\s*")
    var cursor = 0
    var hasAmount = false

    val matches = PLACEHOLDER_TOKEN_REGEX.findAll(trimmed).toList()
    for (m in matches) {
      val literal = trimmed.substring(cursor, m.range.first)
      regexBuilder.append(escapeLiteralWithFlexibleWhitespace(literal))

      val token = m.groupValues[1].lowercase()
      if (token !in SUPPORTED_PLACEHOLDERS) {
        return TemplateCompileResult.Error(
          "Unknown placeholder {$token}. Use: ${SUPPORTED_PLACEHOLDERS.joinToString(", ") { "{$it}" }}"
        )
      }
      if (token == "amount") hasAmount = true
      if (token != "skip") {
        if (token in placeholders) {
          return TemplateCompileResult.Error("Duplicate placeholder {$token} in template.")
        }
        placeholders.add(token)
      }

      regexBuilder.append(
        when (token) {
          "amount", "fee", "balance" -> MONEY_CAPTURE
          "reference" -> REF_CAPTURE
          "counterparty" -> COUNTERPARTY_CAPTURE
          "skip" -> SKIP_CAPTURE
          else -> SKIP_CAPTURE
        }
      )
      cursor = m.range.last + 1
    }

    val tail = trimmed.substring(cursor)
    regexBuilder.append(escapeLiteralWithFlexibleWhitespace(tail))
    regexBuilder.append("\\s*$")

    if (!hasAmount) {
      return TemplateCompileResult.Error("Template must include {amount}.")
    }

    return try {
      val regex = Regex(regexBuilder.toString(), setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
      TemplateCompileResult.Success(CompiledTemplate(regex = regex, placeholders = placeholders))
    } catch (e: Exception) {
      TemplateCompileResult.Error("Invalid template pattern: ${e.message ?: "syntax error"}")
    }
  }

  /** Tests a single pattern directly against a sample SMS string (used for live editor preview). */
  fun previewTemplate(
    pattern: String,
    direction: SmsDirection,
    sampleBody: String,
  ): Result<ParsedSmsFields> {
    if (sampleBody.isBlank()) {
      return Result.failure(IllegalArgumentException("Paste a sample message to preview."))
    }
    val compiled =
      when (val res = compileTemplate(pattern)) {
        is TemplateCompileResult.Success -> res.compiled
        is TemplateCompileResult.Error -> return Result.failure(IllegalArgumentException(res.message))
      }
    val parsed = matchCompiled(compiled, direction, sampleBody)
    return if (parsed != null) {
      Result.success(parsed)
    } else {
      Result.failure(
        IllegalStateException("Sample message did not match this pattern. Check spacing, words, or use {skip}.")
      )
    }
  }

  /**
   * Parses an SMS body against user-configured [knownSenders] and [templates].
   * Unknown senders are never processed and return [SmsParseResult.UnknownSender].
   */
  fun parse(
    sender: String,
    body: String,
    knownSenders: Set<String>,
    templates: List<SmsTemplateRule>,
  ): SmsParseResult {
    val normSender = normalizeSender(sender)
    val allKnown =
      knownSenders.map { normalizeSender(it) }.toMutableSet().apply {
        templates.filter { it.enabled }.forEach { add(normalizeSender(it.senderId)) }
      }

    if (normSender.isEmpty() || normSender !in allKnown) {
      return SmsParseResult.UnknownSender(sender.trim())
    }

    val matchingTemplates =
      templates.filter { it.enabled && normalizeSender(it.senderId) == normSender }
    if (matchingTemplates.isEmpty()) {
      return SmsParseResult.Unrecognised(
        senderId = sender.trim(),
        body = body.trim(),
        reason = "No enabled template for sender \"${sender.trim()}\".",
      )
    }

    for (template in matchingTemplates) {
      val compiled = (compileTemplate(template.pattern) as? TemplateCompileResult.Success)?.compiled ?: continue
      val fields = matchCompiled(compiled, template.direction, body)
      if (fields != null) {
        return SmsParseResult.Matched(template = template, fields = fields)
      }
    }

    return SmsParseResult.Unrecognised(
      senderId = sender.trim(),
      body = body.trim(),
      reason = "Message from \"${sender.trim()}\" did not match any enabled template.",
    )
  }

  private fun matchCompiled(
    compiled: CompiledTemplate,
    direction: SmsDirection,
    body: String,
  ): ParsedSmsFields? {
    val match = compiled.regex.matchEntire(body.trim()) ?: return null
    val values = mutableMapOf<String, String>()
    compiled.placeholders.forEachIndexed { idx, name ->
      values[name] = match.groupValues[idx + 1].trim()
    }

    val amountSantim = MoneyMath.parseEtbToSantim(values["amount"].orEmpty()) ?: return null
    if (amountSantim <= 0L) return null

    val feeSantim =
      values["fee"]?.let { rawFee ->
        MoneyMath.parseEtbToSantim(rawFee) ?: return null
      } ?: 0L

    val balanceSantim =
      values["balance"]?.let { rawBal ->
        MoneyMath.parseEtbToSantim(rawBal, allowNegative = true) ?: return null
      }

    val counterparty = values["counterparty"]?.replace(Regex("\\s+"), " ")?.trim()?.ifEmpty { null }
    val reference = MoneyMath.normalizeReference(values["reference"])

    return ParsedSmsFields(
      direction = direction,
      amountSantim = amountSantim,
      feeSantim = feeSantim,
      balanceSantim = balanceSantim,
      counterparty = counterparty,
      reference = reference,
    )
  }

  private fun escapeLiteralWithFlexibleWhitespace(literal: String): String {
    if (literal.isEmpty()) return ""
    val sb = StringBuilder()
    var i = 0
    while (i < literal.length) {
      if (literal[i].isWhitespace()) {
        while (i < literal.length && literal[i].isWhitespace()) i++
        sb.append("\\s+")
      } else {
        val start = i
        while (i < literal.length && !literal[i].isWhitespace()) i++
        sb.append(Regex.escape(literal.substring(start, i)))
      }
    }
    return sb.toString()
  }
}
