package com.example.taskorganizer

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.taskorganizer.ui.theme.OrganizerTheme
import com.example.taskorganizer.ui.theme.TaskOrganizerTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class AtelierThemeScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test fun atelierIsSelectableAmongLightThemes() {
        var theme by mutableStateOf(OrganizerTheme.AURORA_NORDIC)
        compose.setContent {
            TaskOrganizerTheme(theme) {
                AppearanceSettingsScreen(theme, false, { theme = it }, {}, {})
            }
        }
        compose.onNodeWithText("Atelier a quadretti").performScrollTo().performClick()
        compose.runOnIdle { assertEquals(OrganizerTheme.ATELIER, theme) }
    }

    @Test fun atelierTaskCardsRenderDefaultAndOchre() {
        compose.setContent {
            TaskOrganizerTheme(OrganizerTheme.ATELIER) {
                androidx.compose.foundation.layout.Column {
                    CompactTaskCard(OrganizerTask(title = "Blu China", date = "2026-12-03"), {}, {})
                    CompactTaskCard(OrganizerTask(title = "Ocra Sabbia", date = "2026-12-03", cardColor = "miele"), {}, {})
                }
            }
        }
        compose.onNodeWithText("Blu China").assertExists()
        compose.onNodeWithText("Ocra Sabbia").assertExists()
    }
}
