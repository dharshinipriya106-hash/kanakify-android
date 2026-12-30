package com.example.data

import android.os.Build
import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

data class HashedPin(val salt: String, val hash: String)

/**
 * Local salted PBKDF2 PIN hashing utility. PIN is never stored in plaintext or exported in backups.
 */
object PinSecurityManager {
    private const val SALT_BYTES = 16
    private const val KEY_LENGTH_BITS = 256
    private const val ITERATIONS = 12_000

    fun isValidPinFormat(pin: String): Boolean {
        return pin.length in 4..6 && pin.all { it.isDigit() }
    }

    fun hashPin(pin: String): HashedPin {
        val saltBytes = ByteArray(SALT_BYTES)
        SecureRandom().nextBytes(saltBytes)
        val saltBase64 = Base64.encodeToString(saltBytes, Base64.NO_WRAP)
        val hash = computeHash(pin, saltBytes)
        return HashedPin(salt = saltBase64, hash = hash)
    }

    fun verifyPin(pin: String, storedSalt: String, storedHash: String): Boolean {
        if (pin.isEmpty() || storedSalt.isEmpty() || storedHash.isEmpty()) return false
        return try {
            val saltBytes = Base64.decode(storedSalt, Base64.NO_WRAP)
            val candidate = computeHash(pin, saltBytes, storedAlgoPrefix = storedHash.substringBefore(":", "v1"))
            MessageDigest.isEqual(
                candidate.toByteArray(Charsets.UTF_8),
                storedHash.toByteArray(Charsets.UTF_8)
            )
        } catch (_: Exception) {
            false
        }
    }

    private fun computeHash(pin: String, saltBytes: ByteArray, storedAlgoPrefix: String? = null): String {
        val useSha256 = when (storedAlgoPrefix) {
            "v2" -> Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
            "v1" -> false
            else -> Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
        }
        val algo = if (useSha256) "PBKDF2WithHmacSHA256" else "PBKDF2WithHmacSHA1"
        val prefix = if (useSha256) "v2" else "v1"
        val spec = PBEKeySpec(pin.toCharArray(), saltBytes, ITERATIONS, KEY_LENGTH_BITS)
        val factory = SecretKeyFactory.getInstance(algo)
        val keyBytes = factory.generateSecret(spec).encoded
        return "$prefix:${Base64.encodeToString(keyBytes, Base64.NO_WRAP)}"
    }
}
