package com.example.taskorganizer

import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.runtime.mutableStateListOf
import com.example.taskorganizer.ui.theme.OrganizerTheme
import com.example.taskorganizer.ui.theme.TaskOrganizerTheme
import org.junit.Rule
import org.junit.Test

class ActivitySearchTest {
    @get:Rule val compose = createComposeRule()

    private fun awaitSearch() = compose.waitUntil(10_000) {
        compose.onAllNodesWithTag("activity_search_loading").fetchSemanticsNodes().isEmpty()
    }

    private fun awaitText(text: String) = compose.waitUntil(10_000) {
        compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }

    private val tasks = listOf(
        OrganizerTask(id = "one", title = "Visita in Città", date = "2026-11-28", note = "Portare gli esami", category = "Salute"),
        OrganizerTask(id = "two", title = "Comprare pane", date = "2026-11-29", category = "Personale")
    )

    @Test fun searchFiltersResultsClearsAndSurvivesRestoration() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            TaskOrganizerTheme(OrganizerTheme.CARTA_DORATA) {
                ActivitiesScreen(
                    tasks = tasks, deletedTasks = emptyList(), onAdd = {}, onToggle = {}, onEdit = {}, onDelete = {},
                    onRestore = {}, onPermanentlyDelete = {}, onRestoreMany = {}, onPermanentlyDeleteMany = {}
                )
            }
        }
        compose.onNodeWithText("Cerca attività").performTextInput("CITTA esami")
        awaitText("Visita in Città")
        compose.onNodeWithText("Visita in Città").assertExists()
        compose.onNodeWithText("Comprare pane").assertDoesNotExist()
        restoration.emulateSavedInstanceStateRestore()
        awaitText("Visita in Città")
        compose.onNodeWithText("CITTA esami").assertExists()
        compose.onNodeWithText("Visita in Città").assertExists()
        compose.onNodeWithContentDescription("Cancella ricerca").performClick()
        compose.onNodeWithText("CITTA esami").assertDoesNotExist()
        compose.onNodeWithText("Cerca attività").performTextInput("inesistente")
        awaitSearch()
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Nessuna attività trovata per «inesistente»"))
        compose.onNodeWithText("Nessuna attività trovata per «inesistente»").assertExists()
    }

    @Test fun updatingTheTaskListRefreshesSearchResults() {
        val items = mutableStateListOf(tasks.first())
        compose.setContent {
            TaskOrganizerTheme(OrganizerTheme.CARTA_DORATA) {
                ActivitiesScreen(items, emptyList(), {}, {}, {}, {}, {}, {}, {}, {})
            }
        }
        compose.onNodeWithText("Cerca attività").performTextInput("visita")
        awaitText("Visita in Città")
        compose.onNodeWithText("Visita in Città").assertExists()
        compose.runOnIdle { items[0] = items[0].copy(title = "Appuntamento") }
        awaitSearch()
        compose.onNodeWithText("Visita in Città").assertDoesNotExist()
        compose.onNodeWithText("Nessuna attività trovata per «visita»").performScrollTo().assertExists()
    }
}
