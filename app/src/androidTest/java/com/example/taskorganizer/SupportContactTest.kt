package com.example.taskorganizer

import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.taskorganizer.ui.theme.OrganizerTheme
import com.example.taskorganizer.ui.theme.TaskOrganizerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SupportContactTest {
    @get:Rule val compose = createComposeRule()

    @Test fun draftContainsOnlyTheSpecifiedDiagnostics() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val intent = supportEmailIntent(context.resources, SupportDiagnostics("1.2.3", "17", "Test model", "it-IT"))
        assertEquals(Intent.ACTION_SENDTO, intent.action)
        assertEquals("mailto", intent.data?.scheme)
        assertEquals(SUPPORT_EMAIL, intent.data?.schemeSpecificPart)
        val body = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
        listOf("1.2.3", "17", "Test model", "it-IT").forEach { assertTrue(body.contains(it)) }
        assertFalse(body.contains("private-task-canary"))
        assertFalse(intent.hasExtra(Intent.EXTRA_STREAM))
    }

    @Test fun unavailableEmailAppShowsCopyableAddress() {
        compose.setContent {
            TaskOrganizerTheme(OrganizerTheme.CARTA_DORATA) {
                SupportScreen(onBack = {}, launchEmail = { false })
            }
        }
        compose.onNodeWithTag("support_email_button").performClick()
        compose.onNodeWithTag("support_fallback_dialog").assertExists()
        compose.onNodeWithText(SUPPORT_EMAIL, useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("support_copy_address").assertExists()
    }
}
