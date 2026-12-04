package com.example.taskorganizer

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.taskorganizer.ui.theme.OrganizerTheme
import com.example.taskorganizer.ui.theme.TaskOrganizerTheme
import org.junit.Rule
import org.junit.Test

class SunsetPaletteScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test fun sixSunsetColorsAreNamedAndSelectable() {
        val task = OrganizerTask(title = "Prova", date = "2026-12-03")
        compose.setContent {
            TaskOrganizerTheme(OrganizerTheme.SUNSET_GLOW_DARK) {
                TaskEditorScreen(task, emptyList(), emptyMap(), { _, _ -> }, {}, {}, {}, true, {})
            }
        }
        listOf("Predefinito", "Rosa del tramonto", "Ibisco", "Ametista", "Blu della sera", "Giada").forEach { name ->
            compose.onNodeWithContentDescription(name).assertExists()
        }
        compose.onNodeWithContentDescription("Rosa del tramonto").performScrollTo().performClick()
        compose.onNodeWithText("Rosa del tramonto").assertExists()
    }
}
