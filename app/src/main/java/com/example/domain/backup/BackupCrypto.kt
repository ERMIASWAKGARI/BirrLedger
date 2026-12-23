package com.example.domain.backup

import java.security.NoSuchAlgorithmException
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Optional password-based AES-256-GCM encryption for BirrLedger JSON backups.
 * Uses pure Kotlin Base64 so it works on Android API 24+ and JVM unit tests identically.
 */
object BackupCrypto {
  const val ENCRYPTED_FORMAT = "birrledger-backup-encrypted"
  const val ENCRYPTED_VERSION = 1L
  private const val SALT_BYTES = 16
  private const val IV_BYTES = 12
  private const val TAG_BITS = 128
  private const val KEY_BITS = 256
  private const val DEFAULT_ITERATIONS = 120_000
  private const val MIN_ITERATIONS = 10_000
  private const val MAX_ITERATIONS = 1_000_000
  private const val MAX_ENCRYPTED_BASE64_CHARS = 35_000_000
  const val MIN_PASSWORD_LENGTH = 6

  fun isEncryptedEnvelope(json: MinimalJson.JsonObject): Boolean {
    val fmt = (json.fields["format"] as? MinimalJson.JsonString)?.value
    return fmt == ENCRYPTED_FORMAT
  }

  fun encryptJson(plainJson: String, password: String): String {
    require(password.length >= MIN_PASSWORD_LENGTH) {
      "Password must be at least $MIN_PASSWORD_LENGTH characters."
    }
    val rng = SecureRandom()
    val salt = ByteArray(SALT_BYTES).also { rng.nextBytes(it) }
    val iv = ByteArray(IV_BYTES).also { rng.nextBytes(it) }

    val (kdfName, keyBytes) = deriveKeyWithPreferredKdf(password, salt, DEFAULT_ITERATIONS)
    return try {
      val cipher = Cipher.getInstance("AES/GCM/NoPadding")
      cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(TAG_BITS, iv))
      val ciphertext = cipher.doFinal(plainJson.toByteArray(Charsets.UTF_8))

      val envelope =
        MinimalJson.obj {
          put("format", MinimalJson.JsonString(ENCRYPTED_FORMAT))
          put("version", MinimalJson.JsonLong(ENCRYPTED_VERSION))
          put("kdf", MinimalJson.JsonString(kdfName))
          put("iterations", MinimalJson.JsonLong(DEFAULT_ITERATIONS.toLong()))
          put("salt", MinimalJson.JsonString(encodeBase64(salt)))
          put("iv", MinimalJson.JsonString(encodeBase64(iv)))
          put("ciphertext", MinimalJson.JsonString(encodeBase64(ciphertext)))
        }
      MinimalJson.stringify(envelope, pretty = true)
    } finally {
      keyBytes.fill(0)
    }
  }

  fun decryptEnvelope(envelope: MinimalJson.JsonObject, password: String): String {
    if (password.isEmpty()) {
      throw BackupValidationException("Enter the backup password to decrypt this file.")
    }
    val version = (envelope.fields["version"] as? MinimalJson.JsonLong)?.value
      ?: throw BackupValidationException("Encrypted backup is missing version.")
    if (version != ENCRYPTED_VERSION) {
      throw BackupValidationException("Unsupported encrypted backup version: $version.")
    }
    val kdfName = (envelope.fields["kdf"] as? MinimalJson.JsonString)?.value
      ?: throw BackupValidationException("Encrypted backup is missing KDF metadata.")
    if (kdfName != "PBKDF2WithHmacSHA256" && kdfName != "PBKDF2WithHmacSHA1") {
      throw BackupValidationException("Unsupported key derivation algorithm: $kdfName.")
    }
    val iterationsLong = (envelope.fields["iterations"] as? MinimalJson.JsonLong)?.value
      ?: throw BackupValidationException("Encrypted backup is missing iteration count.")
    if (iterationsLong < MIN_ITERATIONS || iterationsLong > MAX_ITERATIONS) {
      throw BackupValidationException("Invalid iteration count in encrypted backup.")
    }
    val saltB64 = (envelope.fields["salt"] as? MinimalJson.JsonString)?.value
      ?: throw BackupValidationException("Encrypted backup is missing salt.")
    val ivB64 = (envelope.fields["iv"] as? MinimalJson.JsonString)?.value
      ?: throw BackupValidationException("Encrypted backup is missing IV.")
    val ctB64 = (envelope.fields["ciphertext"] as? MinimalJson.JsonString)?.value
      ?: throw BackupValidationException("Encrypted backup is missing ciphertext.")

    val salt = decodeBase64(saltB64)
    val iv = decodeBase64(ivB64)
    val ciphertext = decodeBase64(ctB64)
    if (salt.size < 8 || iv.size != IV_BYTES || ciphertext.size < 16) {
      throw BackupValidationException("Encrypted backup header or payload is corrupted.")
    }

    val keyBytes = deriveKey(kdfName, password, salt, iterationsLong.toInt())
    return try {
      val cipher = Cipher.getInstance("AES/GCM/NoPadding")
      cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(TAG_BITS, iv))
      val plain = cipher.doFinal(ciphertext)
      plain.toString(Charsets.UTF_8)
    } catch (_: Exception) {
      throw BackupValidationException("Wrong password or corrupted encrypted backup.")
    } finally {
      keyBytes.fill(0)
    }
  }

  private fun deriveKeyWithPreferredKdf(
    password: String,
    salt: ByteArray,
    iterations: Int,
  ): Pair<String, ByteArray> {
    return try {
      "PBKDF2WithHmacSHA256" to deriveKey("PBKDF2WithHmacSHA256", password, salt, iterations)
    } catch (_: NoSuchAlgorithmException) {
      // Fallback for Android API 24–25 where PBKDF2WithHmacSHA256 is unavailable
      "PBKDF2WithHmacSHA1" to deriveKey("PBKDF2WithHmacSHA1", password, salt, iterations)
    }
  }

  private fun deriveKey(algorithm: String, password: String, salt: ByteArray, iterations: Int): ByteArray {
    val chars = password.toCharArray()
    val spec = PBEKeySpec(chars, salt, iterations, KEY_BITS)
    return try {
      SecretKeyFactory.getInstance(algorithm).generateSecret(spec).encoded
    } finally {
      spec.clearPassword()
      chars.fill('\u0000')
    }
  }

  // --- RFC 4648 pure Kotlin Base64 (API 24+ safe) ---
  private const val B64_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"

  internal fun encodeBase64(data: ByteArray): String {
    val sb = StringBuilder(((data.size + 2) / 3) * 4)
    var i = 0
    while (i < data.size) {
      val b0 = data[i].toInt() and 0xFF
      val b1 = if (i + 1 < data.size) data[i + 1].toInt() and 0xFF else 0
      val b2 = if (i + 2 < data.size) data[i + 2].toInt() and 0xFF else 0
      val n = (b0 shl 16) or (b1 shl 8) or b2
      sb.append(B64_ALPHABET[(n ushr 18) and 0x3F])
      sb.append(B64_ALPHABET[(n ushr 12) and 0x3F])
      sb.append(if (i + 1 < data.size) B64_ALPHABET[(n ushr 6) and 0x3F] else '=')
      sb.append(if (i + 2 < data.size) B64_ALPHABET[n and 0x3F] else '=')
      i += 3
    }
    return sb.toString()
  }

  internal fun decodeBase64(raw: String): ByteArray {
    if (raw.length > MAX_ENCRYPTED_BASE64_CHARS) {
      throw BackupValidationException("Encrypted backup file is too large to decode safely.")
    }
    val clean = raw.filterNot { it == '\n' || it == '\r' || it == ' ' || it == '\t' }
    if (clean.isEmpty()) return ByteArray(0)
    if (clean.length % 4 != 0) throw BackupValidationException("Corrupted base64 data in backup.")
    val padCount =
      (if (clean[clean.length - 1] == '=') 1 else 0) +
        (if (clean[clean.length - 2] == '=') 1 else 0)
    val outSize = ((clean.length / 4) * 3) - padCount
    val out = ByteArray(outSize)
    var outIdx = 0
    var i = 0
    while (i < clean.length) {
      val c0 = decodeChar(clean[i])
      val c1 = decodeChar(clean[i + 1])
      val pad2 = clean[i + 2] == '='
      val pad3 = clean[i + 3] == '='
      if ((pad2 && !pad3) || ((pad2 || pad3) && i + 4 < clean.length)) {
        throw BackupValidationException("Corrupted base64 padding in backup.")
      }
      val c2 = if (pad2) 0 else decodeChar(clean[i + 2])
      val c3 = if (pad3) 0 else decodeChar(clean[i + 3])
      val n = (c0 shl 18) or (c1 shl 12) or (c2 shl 6) or c3
      out[outIdx++] = ((n ushr 16) and 0xFF).toByte()
      if (!pad2) out[outIdx++] = ((n ushr 8) and 0xFF).toByte()
      if (!pad3) out[outIdx++] = (n and 0xFF).toByte()
      i += 4
    }
    return out
  }

  private fun decodeChar(ch: Char): Int {
    val idx = B64_ALPHABET.indexOf(ch)
    if (idx < 0) throw BackupValidationException("Invalid base64 character in backup.")
    return idx
  }
}
