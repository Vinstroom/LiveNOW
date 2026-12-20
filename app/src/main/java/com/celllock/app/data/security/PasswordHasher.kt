package com.celllock.app.data.security

import java.security.MessageDigest
import java.security.SecureRandom

object PasswordHasher {
    private const val SALT_LENGTH_BYTES = 16
    private const val HASH_ALGORITHM = "SHA-256"

    private val secureRandom = SecureRandom()

    fun generateSalt(): String {
        val bytes = ByteArray(SALT_LENGTH_BYTES)
        secureRandom.nextBytes(bytes)
        return bytes.toHexString()
    }

    fun hashPassword(rawPassword: String, salt: String): String {
        val digest = MessageDigest.getInstance(HASH_ALGORITHM)
        val inputBytes = "$salt:$rawPassword".toByteArray(Charsets.UTF_8)
        return digest.digest(inputBytes).toHexString()
    }

    fun verify(input: String, salt: String, expectedHash: String): Boolean {
        if (salt.isEmpty() || expectedHash.isEmpty()) return false
        val actualHash = hashPassword(input, salt)
        return MessageDigest.isEqual(
            actualHash.toByteArray(Charsets.UTF_8),
            expectedHash.toByteArray(Charsets.UTF_8)
        )
    }

    private fun ByteArray.toHexString(): String {
        val hexChars = CharArray(size * 2)
        val digits = "0123456789abcdef"
        for (i in indices) {
            val v = this[i].toInt() and 0xFF
            hexChars[i * 2] = digits[v ushr 4]
            hexChars[i * 2 + 1] = digits[v and 0x0F]
        }
        return String(hexChars)
    }
}
