package com.example.taskorganizer

import org.junit.Assert.assertArrayEquals
import org.junit.Test

class PasswordDerivationTest {
    @Test fun fallbackMatchesPlatformForUnicodeAndPin() {
        val salt = ByteArray(16) { it.toByte() }
        for (password in listOf("123456", "città e caffè", "sicura 🔒")) {
            assertArrayEquals(
                derivePasswordKey(password.toCharArray(), salt, 2000, 256),
                derivePasswordKeyFallback(password.toCharArray(), salt, 2000, 256)
            )
        }
    }
}
