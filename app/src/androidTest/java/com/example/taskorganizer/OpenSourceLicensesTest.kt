package com.example.taskorganizer

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.example.taskorganizer.ui.theme.OrganizerTheme
import com.example.taskorganizer.ui.theme.TaskOrganizerTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class OpenSourceLicensesTest {
    @get:Rule val compose = createComposeRule()

    @Test fun informationLinksToLicenses() {
        var opened = false
        compose.setContent {
            TaskOrganizerTheme(OrganizerTheme.CARTA_DORATA) { InformationSettingsScreen(onBack = {}, onOpenLicenses = { opened = true }) }
        }
        compose.onNodeWithText("Licenze open source").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(true, opened) }
    }

    @Test fun listsBundledLibrariesAndFonts() {
        compose.setContent {
            TaskOrganizerTheme(OrganizerTheme.CARTA_DORATA) { OpenSourceLicensesScreen(onBack = {}) }
        }
        compose.onNodeWithText("Inter", substring = true).assertExists()
        // The list loads asynchronously and only composes visible rows, so wait for any row, then scroll.
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("Apache", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithTag("licenses_list").performScrollToNode(hasText("Bouncy Castle", substring = true))
        compose.onNodeWithTag("licenses_list").performScrollToNode(hasText("firebase-auth"))
    }
}
