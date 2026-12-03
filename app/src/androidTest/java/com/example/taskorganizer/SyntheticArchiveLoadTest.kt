package com.example.taskorganizer

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import android.os.SystemClock
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.util.UUID
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith

/** Run only on a dedicated test device or emulator, never on a personal installation. */
@RunWith(AndroidJUnit4::class)
class SyntheticArchiveLoadTest {
    @Test fun encryptedArchiveWithFiveHundredAndOneThousandTasks() {
        val base = InstrumentationRegistry.getInstrumentation().targetContext
        val token = UUID.randomUUID().toString().replace("-", "")
        val root = File(base.cacheDir, "synthetic-load-$token")
        check(root.mkdir())
        val isolated = object : ContextWrapper(base) {
            override fun getApplicationContext(): Context = this
            override fun getFilesDir(): File = root
        }
        val store = EncryptedTaskStore(isolated, keyAlias = "synthetic_load_$token")
        try {
            for (count in listOf(500, 1000, 2000)) {
                val tasks = List(count) { index ->
                    OrganizerTask(id = "synthetic-$index", title = "Attività di prova $index", date = "2026-12-01", reminderEnabled = false)
                }
                val saveStart = SystemClock.elapsedRealtime()
                store.replaceArchive(TaskArchive(tasks = tasks))
                val saveMs = SystemClock.elapsedRealtime() - saveStart
                val loadStart = SystemClock.elapsedRealtime()
                val loaded = store.load()
                val loadMs = SystemClock.elapsedRealtime() - loadStart
                assertEquals(tasks, loaded.tasks)
                val bytes = root.walkTopDown().filter { it.isFile }.sumOf { it.length() }
                Log.i("SyntheticArchiveLoad", "tasks=$count saveMs=$saveMs loadMs=$loadMs bytes=$bytes")
            }
        } finally {
            store.clearAll()
            root.deleteRecursively()
        }
    }

    @Test fun oldSmallArchiveAndBackupsRemainReadableAndTamperingFails() {
        val base = InstrumentationRegistry.getInstrumentation().targetContext
        val token = UUID.randomUUID().toString().replace("-", "")
        val root = File(base.cacheDir, "synthetic-compat-$token")
        check(root.mkdir())
        val isolated = object : ContextWrapper(base) {
            override fun getApplicationContext(): Context = this
            override fun getFilesDir(): File = root
        }
        val alias = "synthetic_compat_$token"
        val store = EncryptedTaskStore(isolated, keyAlias = alias)
        val archive = TaskArchive(tasks = listOf(OrganizerTask(id = "one", title = "Prova", date = "2026-12-01", reminderEnabled = false)))
        try {
            store.replaceArchive(archive)
            val file = File(root, "task-organizer.enc")
            val current = file.readBytes()
            val key = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.getKey(alias, null) as SecretKey
            val size = current[0].toInt() and 0xff
            val iv = current.copyOfRange(1, size + 1)
            val plain = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv)) }.doFinal(current.copyOfRange(size + 1, current.size))
            val legacyCipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key) }
            file.writeBytes(byteArrayOf(legacyCipher.iv.size.toByte()) + legacyCipher.iv + legacyCipher.doFinal(plain))
            assertEquals(archive.tasks, store.load().tasks)
            val password = "password di prova".toCharArray()
            val backup = store.exportPasswordProtectedBackup(password)
            assertEquals(archive.tasks, store.decodePasswordProtectedBackup(backup, password).tasks)
            assertThrows(Exception::class.java) { store.decodePasswordProtectedBackup(backup, "password sbagliata".toCharArray()) }
            val encrypted = file.readBytes()
            encrypted[encrypted.lastIndex] = (encrypted.last().toInt() xor 1).toByte()
            file.writeBytes(encrypted)
            assertThrows(Exception::class.java) { store.load() }
            assertArrayEquals(encrypted, file.readBytes())
        } finally {
            store.clearAll()
            root.deleteRecursively()
        }
    }

    @Test fun pinCanBeCreatedAndVerifiedInAnIsolatedProfile() {
        val base = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "synthetic_pin_${UUID.randomUUID().toString().replace("-", "")}"
        val isolated = object : ContextWrapper(base) {
            override fun getApplicationContext(): Context = this
            override fun getSharedPreferences(ignored: String, mode: Int): SharedPreferences = base.getSharedPreferences(name, mode)
        }
        val security = AppSecurity(isolated)
        try {
            security.setPin("123456")
            assertTrue(security.verifyPin("123456"))
            assertFalse(security.verifyPin("654321"))
            assertTrue(security.verifyPin("123456"))
        } finally {
            security.clear()
            base.deleteSharedPreferences(name)
        }
    }

    @Test fun passwordDerivationMatchesCrossPlatformVectors() {
        val salt = ByteArray(16) { it.toByte() }
        fun hex(bytes: ByteArray) = bytes.joinToString("") { "%02x".format(it.toInt() and 0xff) }
        assertEquals("628af2c3cec8ff04f2239092e4439260fe68a1952722958203c2ef9f617fd370", hex(derivePasswordKey("città e caffè".toCharArray(), salt, 310_000, 256)))
        assertEquals("f7ceaac6731b326cee1f24b730af45ee0cf811722e84c8c0b9b525c0b1691d3a", hex(derivePasswordKey("123456".toCharArray(), salt, 210_000, 256)))
    }
}
