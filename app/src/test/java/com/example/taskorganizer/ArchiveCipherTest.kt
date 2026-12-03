package com.example.taskorganizer

import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.fail
import org.junit.Test

class ArchiveCipherTest {
    private val key = SecretKeySpec(ByteArray(32) { it.toByte() }, "AES")
    private val iv = ByteArray(12) { (it + 30).toByte() }
    private fun cipher(mode: Int) = Cipher.getInstance("AES/GCM/NoPadding").apply {
        init(mode, key, GCMParameterSpec(128, this@ArchiveCipherTest.iv))
    }

    @Test fun compatibleWithExistingOneShotFormatInBothDirections() {
        for (size in listOf(0, 1, 16_383, 16_384, 16_385, 131_072, 524_288)) {
            val input = ByteArray(size) { (it * 31).toByte() }
            val old = cipher(Cipher.ENCRYPT_MODE).doFinal(input)
            val updated = archiveCipherFinal(cipher(Cipher.ENCRYPT_MODE), input)
            assertArrayEquals(old, updated)
            assertArrayEquals(input, archiveCipherFinal(cipher(Cipher.DECRYPT_MODE), old))
            assertArrayEquals(input, cipher(Cipher.DECRYPT_MODE).doFinal(updated))
        }
    }

    @Test fun rejectsAlteredCiphertextWithoutReturningPlaintext() {
        val encrypted = cipher(Cipher.ENCRYPT_MODE).doFinal(ByteArray(100_000) { it.toByte() })
        encrypted[encrypted.size - 1] = (encrypted.last().toInt() xor 1).toByte()
        try {
            archiveCipherFinal(cipher(Cipher.DECRYPT_MODE), encrypted)
            fail("Corrupted data must fail authentication")
        } catch (_: AEADBadTagException) { }
    }
}
