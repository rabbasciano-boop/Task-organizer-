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
