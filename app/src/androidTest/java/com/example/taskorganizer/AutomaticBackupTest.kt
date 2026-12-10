package com.example.taskorganizer

import android.net.Uri
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AutomaticBackupTest {
    @Test fun automaticCopiesCanBeRestoredWithTheManualBackupReader() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val store = EncryptedTaskStore(context, profileId = "automatic_backup_test")
        val password = "Passphrase di verifica 🍂".toCharArray()
        val archive = TaskArchive(tasks = listOf(OrganizerTask(title = "Verifica", date = "2026-12-07")))
        try {
            store.clearAll()
            assertNull(store.exportAutomaticBackup(password))
            store.replaceArchive(archive)
            val copy = checkNotNull(store.exportAutomaticBackup(password))
            assertEquals(archive.tasks, store.decodePasswordProtectedBackup(copy, password).tasks)
            val wrongPassword = "Password di prova errata".toCharArray()
            try {
                assertTrue(runCatching { store.decodePasswordProtectedBackup(copy, wrongPassword) }.isFailure)
            } finally {
                wrongPassword.fill('\u0000')
            }
            assertEquals(archive.tasks, store.load().tasks)
        } finally {
            password.fill('\u0000')
            store.clearAll()
        }
    }

    @Test fun backgroundPasswordUsesAnIndependentKeystoreKeyForEachProfile() {
        val profile = "automatic_backup_key_test"
        val otherProfile = "automatic_backup_other_key_test"
        val password = "Passphrase con accenti à 🍂".toCharArray()
        try {
            val sealed = AutomaticBackupPassword.seal(profile, password)
            val duplicate = AutomaticBackupPassword.seal(profile, password)
            assertNotEquals(sealed, duplicate)
            val unsealed = AutomaticBackupPassword.open(profile, sealed)
            try {
                assertArrayEquals(password, unsealed)
            } finally {
                unsealed.fill('\u0000')
            }
            AutomaticBackupPassword.seal(otherProfile, password)
            assertTrue(runCatching { AutomaticBackupPassword.open(otherProfile, sealed) }.isFailure)
            AutomaticBackupPassword.remove(profile)
            assertTrue(runCatching { AutomaticBackupPassword.open(profile, sealed) }.isFailure)
        } finally {
            password.fill('\u0000')
            AutomaticBackupPassword.remove(profile)
            AutomaticBackupPassword.remove(otherProfile)
        }
    }

    @Test fun acceptsLocalStorageTreesOnly() {
        val local = Uri.parse("content://com.android.externalstorage.documents/tree/primary%3ADocuments%2FBackups")
        assertTrue(AutomaticBackup.isLocalFolder(local))
        assertEquals("Backups", AutomaticBackup.folderName(local))
        assertFalse(AutomaticBackup.isLocalFolder(Uri.parse("content://cloud.example/tree/Backups")))
        assertFalse(
            AutomaticBackup.isLocalFolder(Uri.parse("content://com.android.externalstorage.documents/document/primary%3ADocuments"))
        )
    }
}
