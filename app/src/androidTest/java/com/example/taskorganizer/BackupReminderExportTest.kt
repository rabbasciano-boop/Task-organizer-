package com.example.taskorganizer

import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import android.content.Intent
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.platform.app.InstrumentationRegistry
import com.example.taskorganizer.ui.theme.OrganizerTheme
import com.example.taskorganizer.ui.theme.TaskOrganizerTheme
import java.io.File
import java.io.ByteArrayInputStream
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class BackupReminderExportTest {
    @get:Rule val compose = createComposeRule()

    @Test fun manualCopyAsksForDestinationBeforePassword() = withStore { store, _ ->
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        var exportRequested = false
        compose.setContent {
            TaskOrganizerTheme(OrganizerTheme.AURORA_NORDIC) {
                BackupScreen(
                    store = store, onBack = {}, pendingImportUri = null, onChooseImport = {}, onImportUriHandled = {},
                    pendingExportUri = null, onCreateExport = { _, password, destination ->
                        try {
                            assertEquals("phone", destination)
                            assertTrue(password.contentEquals("password-di-prova".toCharArray()))
                            exportRequested = true
                        } finally { password.fill('\u0000') }
                    }, takeExportPassword = { null }, onExportUriHandled = {}, onImported = { _, _ -> }
                )
            }
        }
        val password = compose.onNodeWithTag("backup_export_password")
        val confirmation = compose.onNodeWithTag("backup_export_confirmation")
        password.assertDoesNotExist()
        compose.onNodeWithTag("backup_create_copy").performScrollTo().performClick()
        confirmation.assertDoesNotExist()
        compose.onNodeWithTag("backup_destination_phone").performScrollTo().performClick()
        val save = compose.onNodeWithText(context.getString(R.string.backup_overview_phone_continue))
        save.performScrollTo().assertIsNotEnabled()
        password.performScrollTo().performTextInput("password-di-prova")
        confirmation.performScrollTo().performTextInput("password-di-prova")
        save.performScrollTo().performClick()
        compose.runOnIdle { assertTrue(exportRequested) }
    }

    @Test fun successfulExportRecordsOnlyAfterFileIsWritten() = withStore { store, root ->
        val output = File(root, "test-backup.tob")
        val recorded = AtomicBoolean(false)
        val handled = AtomicBoolean(false)
        compose.setContent {
            TaskOrganizerTheme(OrganizerTheme.CARTA_DORATA) {
                BackupScreen(
                    store = store, onBack = {}, pendingImportUri = null, onChooseImport = {}, onImportUriHandled = {},
                    pendingExportUri = Uri.fromFile(output), onCreateExport = { _, _, _ -> },
                    takeExportPassword = { "password-prova-lunga".toCharArray() }, onExportUriHandled = { handled.set(true) },
                    onExportSucceeded = { recorded.set(output.length() > 0); true }, onImported = { _, _ -> }
                )
            }
        }
        compose.waitUntil(30_000) { handled.get() }
        assertTrue(recorded.get())
        assertTrue(output.length() > 0)
        assertEquals("Prova", store.decodePasswordProtectedBackup(output.readBytes(), "password-prova-lunga".toCharArray()).tasks.single().title)
        assertTrue(output.delete())
    }

    @Test fun failedExportDoesNotRecordBackup() = withStore { store, _ ->
        val recorded = AtomicBoolean(false)
        val handled = AtomicBoolean(false)
        compose.setContent {
            TaskOrganizerTheme(OrganizerTheme.CARTA_DORATA) {
                BackupScreen(
                    store = store, onBack = {}, pendingImportUri = null, onChooseImport = {}, onImportUriHandled = {},
                    pendingExportUri = Uri.parse("content://com.example.taskorganizer.missing/file"), onCreateExport = { _, _, _ -> },
                    takeExportPassword = { "password-prova-lunga".toCharArray() }, onExportUriHandled = { handled.set(true) },
                    onExportSucceeded = { recorded.set(true); true }, onImported = { _, _ -> }
                )
            }
        }
        compose.waitUntil(30_000) { handled.get() }
        assertFalse(recorded.get())
    }

    @Test fun savedBackupIsCheckedWithoutChangingDataAndCorruptionIsRejected() = withStore { store, _ ->
        val password = "password-prova-lunga".toCharArray()
        try {
            val original = store.load()
            val backup = store.exportPasswordProtectedBackup(password)
            verifySavedBackup(ByteArrayInputStream(backup), backup) { store.decodePasswordProtectedBackup(it, password) }
            assertEquals(original, store.load())

            val corrupted = backup.copyOf().apply { this[lastIndex] = (this[lastIndex].toInt() xor 1).toByte() }
            assertTrue(runCatching {
                verifySavedBackup(ByteArrayInputStream(corrupted), backup) { store.decodePasswordProtectedBackup(it, password) }
            }.isFailure)
            assertTrue(runCatching {
                verifySavedBackup(ByteArrayInputStream(corrupted), corrupted) { store.decodePasswordProtectedBackup(it, password) }
            }.isFailure)
            val wrongPassword = "password-errata".toCharArray()
            try {
                assertTrue(runCatching {
                    verifySavedBackup(ByteArrayInputStream(backup), backup) { store.decodePasswordProtectedBackup(it, wrongPassword) }
                }.isFailure)
            } finally { wrongPassword.fill('\u0000') }
            assertEquals(original, store.load())
        } finally { password.fill('\u0000') }
    }

    @Test fun driveShareContainsOnlyVerifiedEncryptedBackupAndTemporaryReadGrant() = withStore { store, _ ->
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val password = "password-prova-lunga".toCharArray()
        var uri: Uri? = null
        try {
            uri = prepareDriveBackup(context, store, password)
            assertTrue(uri.lastPathSegment.orEmpty().contains("task-organizer-backup-${java.time.LocalDate.now()}"))
            val encrypted = context.contentResolver.openInputStream(uri)!!.use { it.readBytes() }
            assertEquals("Prova", store.decodePasswordProtectedBackup(encrypted, password).tasks.single().title)
            val intent = driveBackupIntent(uri)
            assertEquals("com.google.android.apps.docs", intent.`package`)
            assertEquals(Intent.ACTION_SEND, intent.action)
            assertTrue(intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
            assertEquals(0, intent.flags and Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        } finally {
            password.fill('\u0000')
            uri?.let { context.contentResolver.delete(it, null, null) }
        }
    }

    private fun withStore(block: (EncryptedTaskStore, File) -> Unit) {
        val base = InstrumentationRegistry.getInstrumentation().targetContext
        val token = UUID.randomUUID().toString().replace("-", "")
        val root = File(base.cacheDir, "backup-reminder-test-$token")
        check(root.mkdir())
        val isolated = object : ContextWrapper(base) {
            override fun getApplicationContext(): Context = this
            override fun getFilesDir(): File = root
        }
        val store = EncryptedTaskStore(isolated, keyAlias = "backup_reminder_test_$token")
        try {
            store.replaceArchive(TaskArchive(tasks = listOf(OrganizerTask(title = "Prova", date = "2026-11-28"))))
            block(store, root)
        } finally { store.clearAll(); root.delete() }
    }
}
