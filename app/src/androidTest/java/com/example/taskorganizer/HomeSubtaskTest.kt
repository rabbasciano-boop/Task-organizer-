package com.example.taskorganizer

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.example.taskorganizer.ui.theme.OrganizerTheme
import com.example.taskorganizer.ui.theme.TaskOrganizerTheme
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class HomeSubtaskTest {
    @get:Rule val compose = createComposeRule()

    @Test fun expandAndCheckStepWithoutOpeningEditor() {
        var task by mutableStateOf(OrganizerTask(title = "Studio", date = "2026-12-01", subtasks = listOf(
            Subtask(id = "one", title = "Leggere"), Subtask(id = "two", title = "Ripassare")
        )))
        var editorOpened = false
        compose.setContent {
            TaskOrganizerTheme(OrganizerTheme.CARTA_DORATA) {
                HomeAgendaTaskCard(task, {}, {}, {}, { editorOpened = true }) { id, checked ->
                    task = task.copy(subtasks = task.subtasks.map { if (it.id == id) it.copy(done = checked) else it })
                }
            }
        }
        compose.onNodeWithTag("home_step_one", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithText("Studio", useUnmergedTree = true).performClick()
        compose.onNodeWithTag("home_step_one", useUnmergedTree = true).performClick()
        compose.runOnIdle {
            assertTrue(task.subtasks.first().done)
            assertFalse(task.subtasks.last().done)
            assertFalse(editorOpened)
        }
        compose.onNodeWithText("1/2", substring = true, useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("home_step_edit", useUnmergedTree = true).performClick()
        compose.runOnIdle { assertTrue(editorOpened) }
    }

    @Test fun editAndPostponeAreSeparateActionsOnAnExpandedCardWithoutSteps() {
        val task = OrganizerTask(title = "Dentista", date = "2026-12-01")
        var editorOpened = false
        var postponed = false
        compose.setContent {
            TaskOrganizerTheme(OrganizerTheme.AURORA_NORDIC) {
                HomeAgendaTaskCard(task, {}, {}, {}, { editorOpened = true }, onPostpone = { postponed = true }) { _, _ -> }
            }
        }
        compose.onNodeWithTag("home_task_postpone", useUnmergedTree = true).assertDoesNotExist()
        compose.onNodeWithText("Dentista", useUnmergedTree = true).performClick()
        compose.onNodeWithTag("home_task_postpone", useUnmergedTree = true).performClick()
        compose.runOnIdle {
            assertTrue(postponed)
            assertFalse(editorOpened)
        }
        compose.onNodeWithTag("home_step_edit", useUnmergedTree = true).performClick()
        compose.runOnIdle { assertTrue(editorOpened) }
    }
}
