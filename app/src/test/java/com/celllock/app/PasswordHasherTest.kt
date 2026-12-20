package com.celllock.app

import com.celllock.app.data.security.PasswordHasher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PasswordHasherTest {

    @Test
    fun generateSalt_returnsDistinctNonEmptyHexStrings() {
        val salt1 = PasswordHasher.generateSalt()
        val salt2 = PasswordHasher.generateSalt()

        assertEquals(32, salt1.length)
        assertEquals(32, salt2.length)
        assertNotEquals(salt1, salt2)
        assertTrue(salt1.all { it in '0'..'9' || it in 'a'..'f' })
    }

    @Test
    fun hashPassword_isDeterministicForSamePasswordAndSalt() {
        val salt = "0123456789abcdef0123456789abcdef"
        val hash1 = PasswordHasher.hashPassword("MiClaveSegura123", salt)
        val hash2 = PasswordHasher.hashPassword("MiClaveSegura123", salt)

        assertEquals(64, hash1.length)
        assertEquals(hash1, hash2)
    }

    @Test
    fun hashPassword_differsForDifferentSalts() {
        val hash1 = PasswordHasher.hashPassword("samePassword", PasswordHasher.generateSalt())
        val hash2 = PasswordHasher.hashPassword("samePassword", PasswordHasher.generateSalt())

        assertNotEquals(hash1, hash2)
    }

    @Test
    fun verify_returnsTrueForMatchingPassword() {
        val salt = PasswordHasher.generateSalt()
        val expectedHash = PasswordHasher.hashPassword("EnfoqueTotal!", salt)

        assertTrue(PasswordHasher.verify("EnfoqueTotal!", salt, expectedHash))
    }

    @Test
    fun verify_returnsFalseForWrongOrEmptyPasswordOrMissingMetadata() {
        val salt = PasswordHasher.generateSalt()
        val expectedHash = PasswordHasher.hashPassword("EnfoqueTotal!", salt)

        assertFalse(PasswordHasher.verify("otraClave", salt, expectedHash))
        assertFalse(PasswordHasher.verify("", salt, expectedHash))
        assertFalse(PasswordHasher.verify("EnfoqueTotal!", "", expectedHash))
        assertFalse(PasswordHasher.verify("EnfoqueTotal!", salt, ""))
    }
}
