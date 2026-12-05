package com.example.taskorganizer

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import com.example.taskorganizer.ui.theme.TaskOrganizerTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class TimeLogEntryEditorTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun switchingToTimerKeepsTheManualDraftAndItsSelectedShift() {
        var saved: WorkLogEntry? = null
        val settings = WorkLogSettings(presets = listOf(WorkShiftPreset(
            name = "Pomeriggio", startTime = "14:00", endTime = "18:00", breakMinutes = 0
        )))
        compose.setContent {
            var live by remember { mutableStateOf(false) }
            TaskOrganizerTheme {
                TimeLogEntryEditor(
                    existing = null,
                    resetToken = 0,
                    settings = settings,
                    showLiveTimer = live,
                    onModeSelected = { live = it },
                    activeTimerStartedAt = null,
                    activeTimerAutoStop = null,
                    notificationPermissionAllowed = true,
                    timerSaving = false,
                    savedTimerEntry = null,
                    timerSegmentCount = 0,
                    onEditSavedTimer = {},
                    onStartTimer = { _, _ -> },
                    onTimerDraftChanged = { _, _, _ -> },
                    onStopTimer = { _, _, _ -> },
                    onSave = { saved = it },
                    onCancel = {}
                )
            }
        }
        compose.onNodeWithText("Pomeriggio", substring = true).performClick()
        compose.onNode(hasSetTextAction() and hasText("Note attività svolta"))
            .performScrollTo().performTextReplacement("Nota manuale")
        androidx.test.espresso.Espresso.pressBack()
        compose.onNodeWithText("Timer dal vivo").performScrollTo().performClick()
        compose.onNodeWithText("Timbra entrata").assertExists()
        compose.onNodeWithText("Registra giornata").assertDoesNotExist()
        compose.onNodeWithText("Inserimento manuale").performScrollTo().performClick()
        compose.onNodeWithText("Salva", substring = false).performScrollTo().performClick()
        compose.runOnIdle {
            assertEquals("14:00", saved?.startTime)
            assertEquals("18:00", saved?.endTime)
            assertEquals(0, saved?.breakMinutes)
            assertEquals("Nota manuale", saved?.notes)
        }
    }
}
