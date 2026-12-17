package com.example.taskorganizer

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.taskorganizer.ui.theme.OrganizerTheme
import com.example.taskorganizer.ui.theme.TaskOrganizerTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class HomeFiltersUiTest {
    @get:Rule val compose = createComposeRule()

    @Test fun motorolaWidthKeepsAllFourVisible() {
        var selected = ""
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(2f, 1f)) {
                TaskOrganizerTheme(OrganizerTheme.AURORA_NORDIC) {
                    Box(Modifier.width(371.dp)) {
                        HomeFilters("all", emptyList(), 0) { selected = it }
                    }
                }
            }
        }
        val row = compose.onNodeWithTag("home_filters").getUnclippedBoundsInRoot()
        val chips = listOf("Tutte (0)", "Da fare (0)", "Sveglie (0)", "Completate (0)")
        for (label in chips) {
            val bounds = compose.onNodeWithText(label).assertIsDisplayed().getUnclippedBoundsInRoot()
            assertEquals(row.top, bounds.top)
            assertTrue(bounds.left >= row.left && bounds.right <= row.right)
        }
        compose.onNodeWithText(chips.last()).performClick()
        compose.runOnIdle { assertEquals("completed", selected) }
    }

    @Test fun largeTypeAndFourDigitCountsUseTwoRows() {
        val task = OrganizerTask(title = "Test", date = "2026-12-17", completed = true, alarmEnabled = true)
        val items = List(2000) { task }
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(2f, 2f)) {
                TaskOrganizerTheme(OrganizerTheme.CARTA_DORATA) {
                    Box(Modifier.width(280.dp)) {
                        HomeFilters("completed", items, 2000) {}
                    }
                }
            }
        }
        val bounds = listOf("all", "scheduled", "alarm", "completed").map {
            compose.onNodeWithTag("home_filter_$it").assertIsDisplayed().getUnclippedBoundsInRoot()
        }
        assertEquals(bounds[0].top, bounds[1].top)
        assertEquals(bounds[2].top, bounds[3].top)
        assertTrue(bounds[0].bottom < bounds[2].top)
        assertTrue(bounds[2].right < bounds[3].left)
        val container = compose.onNodeWithTag("home_filters").getUnclippedBoundsInRoot()
        assertTrue(bounds.all { it.left >= container.left && it.right <= container.right })
        compose.onNodeWithText("Completate (2000)").assertIsSelected()
    }
}
