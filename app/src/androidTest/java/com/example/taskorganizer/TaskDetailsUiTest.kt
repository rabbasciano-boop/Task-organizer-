package com.example.taskorganizer

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.taskorganizer.ui.theme.OrganizerTheme
import com.example.taskorganizer.ui.theme.TaskOrganizerTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

class TaskDetailsUiTest {
    @get:Rule val compose = createComposeRule()

    private val source = OrganizerTask(title = "Dentista", date = LocalDate.now().plusDays(3).toString(),
        time = "15:00", endTime = "15:45", subtasks = listOf(Subtask("1", "Prenotare", true)))

    @Test fun bothSwipeDirectionsStillWorkWhenExpandedAndCollapsed() {
        var right = 0
        var left = 0
        compose.setContent {
            TaskOrganizerTheme(OrganizerTheme.AURORA_NORDIC) {
                HomeAgendaTaskCard(source, {}, { right++ }, { left++ }, {}) { _, _ -> }
            }
        }
        val card = compose.onNodeWithText("Dentista")
        card.performTouchInput { swipeRight() }
        card.performTouchInput { swipeLeft() }
        compose.onNodeWithTag("home_step_edit").assertDoesNotExist()
        card.performClick()
        compose.onNodeWithText("45 min", useUnmergedTree = true).assertExists()
        card.performTouchInput { swipeRight() }
        card.performTouchInput { swipeLeft() }
        compose.onNodeWithTag("home_step_edit").assertExists()
        compose.runOnIdle { assertEquals(2, right); assertEquals(2, left) }
    }

    @Test fun duplicateRequiresDateAndSavesANewUncheckedCopy() {
        var saved: OrganizerTask? = null
        compose.setContent {
            TaskOrganizerTheme(OrganizerTheme.AURORA_NORDIC) {
                TaskEditorScreen(source, emptyList(), emptyMap(), { _, _ -> }, {}, {}, { saved = it },
                    true, {}, duplicating = true)
            }
        }
        compose.onNodeWithText("Salva").performClick()
        compose.runOnIdle { assertNull(saved) }
        compose.onNodeWithText("Domani").performScrollTo().performClick()
        compose.onNodeWithText("Salva").performClick()
        compose.runOnIdle {
            val copy = checkNotNull(saved)
            assertNotEquals(source.id, copy.id)
            assertEquals(LocalDate.now().plusDays(1).toString(), copy.date)
            assertFalse(copy.subtasks.single().done)
            assertTrue(source.subtasks.single().done)
        }
    }

    @Test fun changingReminderDoesNotChangeRecurrence() {
        var saved: OrganizerTask? = null
        compose.setContent {
            TaskOrganizerTheme(OrganizerTheme.ORIGINAL_DARK) {
                TaskEditorScreen(source.copy(recurrence = "daily"), emptyList(), emptyMap(),
                    { _, _ -> }, {}, {}, { saved = it }, true, {})
            }
        }
        compose.onNodeWithTag("editor_REMINDER").performScrollTo().performClick()
        compose.onNodeWithText("30 min").performScrollTo().performClick()
        compose.onNodeWithTag("editor_PRIORITY").performScrollTo().performClick()
        compose.onNodeWithText("30 min").assertDoesNotExist()
        compose.onNodeWithText("Salva").performClick()
        compose.runOnIdle {
            assertEquals(30, saved?.reminderMinutesBefore)
            assertEquals("daily", saved?.recurrence)
            assertEquals(source.id, saved?.id)
        }
    }
}
