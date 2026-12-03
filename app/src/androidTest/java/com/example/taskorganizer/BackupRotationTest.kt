package com.example.taskorganizer

import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.core.content.FileProvider
import androidx.test.core.app.ApplicationProvider
import com.example.taskorganizer.ui.theme.OrganizerTheme
import com.example.taskorganizer.ui.theme.TaskOrganizerTheme
import java.io.File
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class BackupRotationTest {
    @get:Rule val compose = createComposeRule()

    @Test fun selectedDocumentSurvivesRecreationWithoutSavingPassword() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val token = UUID.randomUUID().toString().replace("-", "")
        val root = File(context.cacheDir, "rotation-$token").apply { check(mkdir()) }
        val isolated = object : ContextWrapper(context) {
            override fun getApplicationContext(): Context = this
            override fun getFilesDir(): File = root
        }
        val store = EncryptedTaskStore(isolated, keyAlias = "rotation_$token")
        val shareDir = File(context.cacheDir, "backup-share").apply { check(isDirectory || mkdirs()) }
        val file = File(shareDir, "rotation-$token.tob").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.backupshare", file)
        var pending: Uri? by mutableStateOf(uri)
        val restoration = StateRestorationTester(compose)
        try {
            restoration.setContent {
                TaskOrganizerTheme(OrganizerTheme.CARTA_DORATA) {
                    BackupScreen(store, {}, pending, {}, { pending = null }, null, { _, p, _ -> p.fill('\u0000') }, { null }, {}) { _, _ -> }
                }
            }
            fun awaitPasswordField() = compose.waitUntil(10_000) {
                compose.onAllNodesWithTag("backup_import_password").fetchSemanticsNodes().isNotEmpty()
            }
            awaitPasswordField()
            compose.onNodeWithTag("backup_import_password").performScrollTo().performTextInput("password-prova")
            restoration.emulateSavedInstanceStateRestore()
            awaitPasswordField()
            val text = compose.onNodeWithTag("backup_import_password").fetchSemanticsNode().config[SemanticsProperties.EditableText].text
            assertEquals("", text)
        } finally {
            file.delete()
            store.clearAll()
            root.delete()
        }
    }
}
