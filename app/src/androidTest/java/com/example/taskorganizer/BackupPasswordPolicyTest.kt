package com.example.taskorganizer

import android.content.Context
import android.content.ContextWrapper
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class BackupPasswordPolicyTest {
    private val archive = TaskArchive(tasks = listOf(OrganizerTask(id = "t", title = "Prova", date = "2026-12-05")))

    @Test fun benchmarkV2WithSyntheticTasks() = withStore { store ->
        val password = UUID.randomUUID().toString().toCharArray()
        for (size in listOf(500, 1000)) {
            val sample = TaskArchive(tasks = List(size) { OrganizerTask(title = "Test $it", date = "2026-12-18") })
            store.update { sample }
            repeat(3) {
                val start = android.os.SystemClock.elapsedRealtime()
                val bytes = store.exportPasswordProtectedBackup(password)
                val saved = android.os.SystemClock.elapsedRealtime()
                assertEquals(2, bytes[4].toInt())
                verifySavedBackup(bytes.inputStream(), bytes) { data ->
                    assertEquals(sample.tasks, store.decodePasswordProtectedBackup(data, password).tasks)
                }
                val checked = android.os.SystemClock.elapsedRealtime()
                store.update { TaskArchive() }
                val restore = android.os.SystemClock.elapsedRealtime()
                store.importPasswordProtectedBackup(bytes, password)
                val end = android.os.SystemClock.elapsedRealtime()
                assertEquals(sample.tasks, store.load().tasks)
                val timing = "v2 $size exportMs=${saved-start} verifyMs=${checked-saved} restoreMs=${end-restore}"
                android.util.Log.i("OrganizerQA", timing)
                InstrumentationRegistry.getInstrumentation().sendStatus(2, android.os.Bundle().apply {
                    putString("stream", "\n$timing\n")
                })
            }
        }
    }

    @Test fun newBackupsRejectPasswordsShorterThanFifteenCharacters() = withStore { store ->
        store.update { archive }
        assertThrows(IllegalArgumentException::class.java) { store.exportPasswordProtectedBackup("abcdefghijklmn".toCharArray()) }
        assertThrows(IllegalArgumentException::class.java) { store.exportPasswordProtectedBackup(CharArray(0)) }
    }

    @Test fun newBackupsUseVersionTwoAndRoundTrip() = withStore { store ->
        store.update { archive }
        val password = "gatto blu sul tetto 🐈".toCharArray()
        val backup = store.exportPasswordProtectedBackup(password)
        assertEquals(2, backup[4].toInt())
        assertEquals(archive.tasks, store.decodePasswordProtectedBackup(backup, password).tasks)
    }

    @Test fun unknownBackupVersionIsRejected() = withStore { store ->
        store.update { archive }
        val password = "gatto blu sul tetto".toCharArray()
        val backup = store.exportPasswordProtectedBackup(password).also { it[4] = 3 }
        assertThrows(IllegalArgumentException::class.java) { store.decodePasswordProtectedBackup(backup, password) }
    }

    private fun withStore(block: (EncryptedTaskStore) -> Unit) {
        val base = InstrumentationRegistry.getInstrumentation().targetContext
        val token = UUID.randomUUID().toString().replace("-", "")
        val root = File(base.cacheDir, "backup-policy-test-$token")
        check(root.mkdir())
        val isolated = object : ContextWrapper(base) {
            override fun getApplicationContext(): Context = this
            override fun getFilesDir(): File = root
        }
        val store = EncryptedTaskStore(isolated, keyAlias = "backup_policy_test_$token")
        try { block(store) } finally { store.clearAll(); root.deleteRecursively() }
    }
}
