package com.creamini.core.data.sync

import java.nio.ByteBuffer
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Optional end-to-end encryption for WebDAV sync payloads.
 * Wire format: [4-byte magic "CRMN"] [1-byte version=1] [16-byte salt] [12-byte IV] [ciphertext+16-byte GCM tag]
 */
object SyncCrypto {
    private val MAGIC = byteArrayOf('C'.code.toByte(), 'R'.code.toByte(), 'M'.code.toByte(), 'N'.code.toByte())
    private const val VERSION: Byte = 1
    private const val SALT_LEN = 16
    private const val IV_LEN = 12
    private const val PBKDF2_ITERATIONS = 100_000
    private val secureRandom = SecureRandom()

    fun encrypt(plainBytes: ByteArray, passphrase: String): ByteArray {
        require(passphrase.isNotEmpty()) { "Passphrase must not be empty" }
        val salt = ByteArray(SALT_LEN).also { secureRandom.nextBytes(it) }
        val iv = ByteArray(IV_LEN).also { secureRandom.nextBytes(it) }
        val key = deriveKey(passphrase, salt)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        val cipherBytes = cipher.doFinal(plainBytes)

        return ByteBuffer.allocate(MAGIC.size + 1 + SALT_LEN + IV_LEN + cipherBytes.size)
            .put(MAGIC)
            .put(VERSION)
            .put(salt)
            .put(iv)
            .put(cipherBytes)
            .array()
    }

    fun decrypt(payload: ByteArray, passphrase: String): ByteArray {
        require(payload.size > MAGIC.size + 1 + SALT_LEN + IV_LEN + 16) { "Encrypted payload too short" }
        val buf = ByteBuffer.wrap(payload)
        val magic = ByteArray(4).also { buf.get(it) }
        require(magic.contentEquals(MAGIC)) { "Invalid Creamini E2E header" }
        val version = buf.get()
        require(version == VERSION) { "Unsupported E2E encryption version: $version" }

        val salt = ByteArray(SALT_LEN).also { buf.get(it) }
        val iv = ByteArray(IV_LEN).also { buf.get(it) }
        val cipherBytes = ByteArray(buf.remaining()).also { buf.get(it) }

        val key = deriveKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        return cipher.doFinal(cipherBytes)
    }

    private fun deriveKey(passphrase: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, PBKDF2_ITERATIONS, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val raw = factory.generateSecret(spec).encoded
        return SecretKeySpec(raw, "AES")
    }
}
