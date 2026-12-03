package com.example.taskorganizer

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test

class OrganizerNavigationTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun selectingAnotherTabChangesTheSelectedDestination() {
        var selected by mutableStateOf<OrganizerScreen>(OrganizerScreen.Today)
        compose.setContent {
            OrganizerNavigationBar(
                selected = selected,
                onSelected = { selected = it },
                barColor = Color.DarkGray,
                mutedColor = Color.LightGray,
                selectedColor = Color.Yellow,
                indicatorColor = Color.Gray
            )
        }

        compose.onNodeWithText("Home").assertIsSelected()
        compose.onNodeWithText("Attività").performClick().assertIsSelected()
        compose.onNodeWithText("Registro").performClick().assertIsSelected()
    }

    @Test fun selectedSettingsLabelRemainsAvailableWithLargerText() {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 1.3f)) {
                OrganizerNavigationBar(OrganizerScreen.Options, {}, Color.DarkGray, Color.LightGray, Color.Yellow, Color.Gray)
            }
        }
        compose.onNodeWithText("Impostazioni").assertExists().assertIsSelected()
    }
}
