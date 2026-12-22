package com.example.domain.backup

/**
 * Pure Kotlin RFC 8259 JSON serializer and strict parser that preserves exact 64-bit Long integers
 * (no Double rounding on santim amounts or epoch timestamps) and works identically on Android API 24+
 * and JVM unit tests without extra dependencies.
 */
object MinimalJson {

  sealed interface JsonValue
  data object JsonNull : JsonValue
  data class JsonBool(val value: Boolean) : JsonValue
  data class JsonLong(val value: Long) : JsonValue
  data class JsonString(val value: String) : JsonValue
  data class JsonArray(val items: List<JsonValue>) : JsonValue
  data class JsonObject(val fields: LinkedHashMap<String, JsonValue>) : JsonValue

  fun obj(builder: LinkedHashMap<String, JsonValue>.() -> Unit): JsonObject {
    val map = LinkedHashMap<String, JsonValue>()
    map.builder()
    return JsonObject(map)
  }

  fun stringify(value: JsonValue, pretty: Boolean = false): String {
    val sb = StringBuilder(256)
    writeValue(sb, value, pretty, 0)
    return sb.toString()
  }

  private fun writeValue(sb: StringBuilder, value: JsonValue, pretty: Boolean, depth: Int) {
    when (value) {
      JsonNull -> sb.append("null")
      is JsonBool -> sb.append(if (value.value) "true" else "false")
      is JsonLong -> sb.append(value.value)
      is JsonString -> writeString(sb, value.value)
      is JsonArray -> {
        if (value.items.isEmpty()) {
          sb.append("[]")
          return
        }
        sb.append('[')
        value.items.forEachIndexed { i, item ->
          if (i > 0) sb.append(',')
          if (pretty) {
            sb.append('\n')
            repeat(depth + 1) { sb.append("  ") }
          }
          writeValue(sb, item, pretty, depth + 1)
        }
        if (pretty) {
          sb.append('\n')
          repeat(depth) { sb.append("  ") }
        }
        sb.append(']')
      }
      is JsonObject -> {
        if (value.fields.isEmpty()) {
          sb.append("{}")
          return
        }
        sb.append('{')
        var first = true
        value.fields.forEach { (k, v) ->
          if (!first) sb.append(',')
          first = false
          if (pretty) {
            sb.append('\n')
            repeat(depth + 1) { sb.append("  ") }
          }
          writeString(sb, k)
          sb.append(if (pretty) ": " else ":")
          writeValue(sb, v, pretty, depth + 1)
        }
        if (pretty) {
          sb.append('\n')
          repeat(depth) { sb.append("  ") }
        }
        sb.append('}')
      }
    }
  }

  private fun writeString(sb: StringBuilder, str: String) {
    sb.append('"')
    for (ch in str) {
      when (ch) {
        '"' -> sb.append("\\\"")
        '\\' -> sb.append("\\\\")
        '\b' -> sb.append("\\b")
        '\u000C' -> sb.append("\\f")
        '\n' -> sb.append("\\n")
        '\r' -> sb.append("\\r")
        '\t' -> sb.append("\\t")
        else -> {
          if (ch.code < 0x20) {
            sb.append("\\u").append(ch.code.toString(16).padStart(4, '0'))
          } else {
            sb.append(ch)
          }
        }
      }
    }
    sb.append('"')
  }

  fun parse(input: String): JsonValue {
    val clean = if (input.startsWith('\uFEFF')) input.substring(1) else input
    val parser = Parser(clean)
    val value = parser.parseValue(depth = 0)
    parser.skipWhitespace()
    if (!parser.isAtEnd()) {
      throw IllegalArgumentException("Unexpected trailing characters at position ${parser.pos}.")
    }
    return value
  }

  private class Parser(private val src: String) {
    var pos: Int = 0
      private set

    fun isAtEnd(): Boolean = pos >= src.length

    fun skipWhitespace() {
      while (pos < src.length) {
        when (src[pos]) {
          ' ', '\t', '\r', '\n' -> pos++
          else -> return
        }
      }
    }

    fun parseValue(depth: Int): JsonValue {
      if (depth > MAX_DEPTH) {
        throw IllegalArgumentException("JSON nesting exceeds maximum allowed depth ($MAX_DEPTH).")
      }
      skipWhitespace()
      if (isAtEnd()) throw IllegalArgumentException("Unexpected end of JSON input.")
      return when (val c = src[pos]) {
        '{' -> parseObject(depth + 1)
        '[' -> parseArray(depth + 1)
        '"' -> JsonString(parseString())
        't' -> {
          expectLiteral("true")
          JsonBool(true)
        }
        'f' -> {
          expectLiteral("false")
          JsonBool(false)
        }
        'n' -> {
          expectLiteral("null")
          JsonNull
        }
        '-', in '0'..'9' -> JsonLong(parseLong())
        else -> throw IllegalArgumentException("Unexpected character '$c' at position $pos.")
      }
    }

    private fun parseObject(depth: Int): JsonObject {
      pos++ // '{'
      val map = LinkedHashMap<String, JsonValue>()
      skipWhitespace()
      if (!isAtEnd() && src[pos] == '}') {
        pos++
        return JsonObject(map)
      }
      while (true) {
        skipWhitespace()
        if (isAtEnd() || src[pos] != '"') {
          throw IllegalArgumentException("Expected quoted object key at position $pos.")
        }
        val key = parseString()
        skipWhitespace()
        if (isAtEnd() || src[pos] != ':') {
          throw IllegalArgumentException("Expected ':' after key '$key' at position $pos.")
        }
        pos++
        val value = parseValue(depth)
        map[key] = value
        skipWhitespace()
        if (isAtEnd()) throw IllegalArgumentException("Unterminated JSON object.")
        when (src[pos]) {
          ',' -> pos++
          '}' -> {
            pos++
            return JsonObject(map)
          }
          else -> throw IllegalArgumentException("Expected ',' or '}' at position $pos.")
        }
      }
    }

    private fun parseArray(depth: Int): JsonArray {
      pos++ // '['
      val list = mutableListOf<JsonValue>()
      skipWhitespace()
      if (!isAtEnd() && src[pos] == ']') {
        pos++
        return JsonArray(list)
      }
      while (true) {
        list.add(parseValue(depth))
        skipWhitespace()
        if (isAtEnd()) throw IllegalArgumentException("Unterminated JSON array.")
        when (src[pos]) {
          ',' -> pos++
          ']' -> {
            pos++
            return JsonArray(list)
          }
          else -> throw IllegalArgumentException("Expected ',' or ']' at position $pos.")
        }
      }
    }

    private fun parseString(): String {
      pos++ // '"'
      val sb = StringBuilder()
      while (pos < src.length) {
        val ch = src[pos++]
        when (ch) {
          '"' -> return sb.toString()
          '\\' -> {
            if (pos >= src.length) throw IllegalArgumentException("Unterminated escape sequence.")
            when (val esc = src[pos++]) {
              '"' -> sb.append('"')
              '\\' -> sb.append('\\')
              '/' -> sb.append('/')
              'b' -> sb.append('\b')
              'f' -> sb.append('\u000C')
              'n' -> sb.append('\n')
              'r' -> sb.append('\r')
              't' -> sb.append('\t')
              'u' -> {
                if (pos + 4 > src.length) throw IllegalArgumentException("Incomplete unicode escape at position $pos.")
                val hex = src.substring(pos, pos + 4)
                val code = hex.toIntOrNull(16)
                  ?: throw IllegalArgumentException("Invalid unicode escape '\\u$hex' at position $pos.")
                sb.append(code.toChar())
                pos += 4
              }
              else -> throw IllegalArgumentException("Invalid escape '\\$esc' at position $pos.")
            }
          }
          else -> {
            if (ch.code < 0x20) {
              throw IllegalArgumentException("Unescaped control character in string at position $pos.")
            }
            sb.append(ch)
          }
        }
      }
      throw IllegalArgumentException("Unterminated JSON string.")
    }

    private fun parseLong(): Long {
      val start = pos
      if (src[pos] == '-') pos++
      if (isAtEnd() || !src[pos].isDigit()) {
        throw IllegalArgumentException("Invalid number at position $start.")
      }
      while (pos < src.length && src[pos].isDigit()) pos++
      if (pos < src.length && (src[pos] == '.' || src[pos] == 'e' || src[pos] == 'E')) {
        throw IllegalArgumentException("Floating-point numbers are not permitted in backup files (position $start).")
      }
      val token = src.substring(start, pos)
      return token.toLongOrNull()
        ?: throw IllegalArgumentException("Integer out of range: '$token' at position $start.")
    }

    private fun expectLiteral(literal: String) {
      if (!src.startsWith(literal, pos)) {
        throw IllegalArgumentException("Expected '$literal' at position $pos.")
      }
      pos += literal.length
    }
  }

  private const val MAX_DEPTH = 16
}
