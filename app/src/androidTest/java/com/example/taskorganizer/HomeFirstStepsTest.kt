package com.example.taskorganizer

import androidx.compose.runtime.getValue
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalConfiguration
import android.content.res.Configuration
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.res.stringResource
import com.example.taskorganizer.ui.theme.OrganizerTheme
import com.example.taskorganizer.ui.theme.TaskOrganizerTheme
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class HomeFirstStepsTest {
    @get:Rule val compose = createComposeRule()

    @Test fun quickExampleReachesInputInCompactLandscape() {
        compose.setContent {
            val configuration = Configuration(LocalConfiguration.current).apply {
                orientation = Configuration.ORIENTATION_LANDSCAPE
                screenHeightDp = 360
            }
            CompositionLocalProvider(LocalConfiguration provides configuration) {
                TaskOrganizerTheme(OrganizerTheme.CARTA_DORATA) {
                    TodayScreen(emptyList(), "Utente", null, {}, { _, _ -> },
                        onToggleTask = {}, onCompleteTask = {}, onDeleteTask = {}, onRestoreTask = {}, onEdit = {},
                        onOpenActivities = {}, onOpenLists = {}, onOpenCalendar = {}, onOpenTimeLog = {}, onManageAccount = {}, onOpenPrivacy = {})
                }
            }
        }
        compose.onNodeWithTag("home_activity_list").performScrollToNode(hasTestTag("first_step_quick"))
        compose.onNodeWithTag("first_step_quick").performClick()
        compose.onNodeWithText("Dentista domani alle 18").assertExists()
    }

    @Test fun exampleOnlyFillsDraftAndGuidanceDisappearsWhenTaskExists() {
        var tasks by mutableStateOf(emptyList<OrganizerTask>())
        var saved = false
        var example = ""
        compose.setContent {
            TaskOrganizerTheme(OrganizerTheme.CARTA_DORATA) {
                val localizedExample = stringResource(R.string.first_steps_example)
                SideEffect { example = localizedExample }
                TodayScreen(tasks, "Utente", null, {}, { _, _ -> saved = true },
                    onToggleTask = {}, onCompleteTask = {}, onDeleteTask = {}, onRestoreTask = {}, onEdit = {},
                    onOpenActivities = {}, onOpenLists = {}, onOpenCalendar = {}, onOpenTimeLog = {}, onManageAccount = {}, onOpenPrivacy = {})
            }
        }
        compose.onNodeWithTag("home_activity_list").performScrollToNode(hasTestTag("first_step_quick"))
        val button = compose.onNodeWithTag("first_step_quick")
        val bounds = button.getUnclippedBoundsInRoot()
        assertTrue((bounds.bottom - bounds.top).value >= 48f)
        button.performClick()
        compose.runOnIdle { assertFalse(saved) }
        compose.onNodeWithText(example).assertExists()
        compose.runOnIdle { tasks = listOf(OrganizerTask(title = "Prova", date = "2026-01-01")) }
        compose.onNodeWithTag("first_step_quick").assertDoesNotExist()
    }

    @Test fun quickExampleDoesNotOverwriteExistingDraft() {
        compose.setContent {
            TaskOrganizerTheme(OrganizerTheme.CARTA_DORATA) {
                TodayScreen(emptyList(), "Utente", null, {}, { _, _ -> },
                    onToggleTask = {}, onCompleteTask = {}, onDeleteTask = {}, onRestoreTask = {}, onEdit = {},
                    onOpenActivities = {}, onOpenLists = {}, onOpenCalendar = {}, onOpenTimeLog = {}, onManageAccount = {}, onOpenPrivacy = {})
            }
        }
        compose.onNodeWithTag("quick_add_input").performTextInput("La mia bozza")
        compose.onNodeWithTag("home_activity_list").performScrollToNode(hasTestTag("first_step_quick"))
        compose.onNodeWithTag("first_step_quick").performClick()
        compose.onNodeWithText("La mia bozza").assertExists()
    }

    @Test fun reminderGuidanceOpensEditorOnlyAfterConfirmation() {
        var opened = false
        compose.setContent {
            TaskOrganizerTheme(OrganizerTheme.CARTA_DORATA) {
                TodayScreen(emptyList(), "Utente", null, { opened = true }, { _, _ -> },
                    onToggleTask = {}, onCompleteTask = {}, onDeleteTask = {}, onRestoreTask = {}, onEdit = {},
                    onOpenActivities = {}, onOpenLists = {}, onOpenCalendar = {}, onOpenTimeLog = {}, onManageAccount = {}, onOpenPrivacy = {})
            }
        }
        compose.onNodeWithTag("home_activity_list").performScrollToNode(hasTestTag("first_step_reminder"))
        compose.onNodeWithTag("first_step_reminder").performClick()
        compose.runOnIdle { assertFalse(opened) }
        compose.onNodeWithTag("first_step_reminder_open").performClick()
        compose.runOnIdle { assertTrue(opened) }
    }
}
