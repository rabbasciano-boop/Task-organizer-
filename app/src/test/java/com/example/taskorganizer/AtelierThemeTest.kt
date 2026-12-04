package com.example.taskorganizer

import androidx.compose.ui.graphics.Color
import com.example.taskorganizer.ui.theme.OrganizerPalette
import com.example.taskorganizer.ui.theme.OrganizerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class AtelierThemeTest {
    @Test fun themeAndSixCardColorsKeepExistingIdentifiers() {
        assertEquals(OrganizerTheme.ATELIER, OrganizerTheme.fromStorage("atelier", false))
        assertFalse(OrganizerTheme.ATELIER.isDark)
        OrganizerPalette.apply(OrganizerTheme.ATELIER)
        try {
            assertEquals(listOf(Color(0xFF162E4D), Color(0xFF234A78), Color(0xFF376B9E)), defaultTaskGradient(OrganizerTheme.ATELIER))
            assertEquals(Color(0xFF3B6E9C), taskCardBackground("oceano"))
            assertEquals(Color(0xFF3E6B65), taskCardBackground("salvia"))
            assertEquals(Color(0xFFA65A46), taskCardBackground("corallo"))
            assertEquals(Color(0xFFC48F3F), taskCardBackground("miele"))
            assertEquals(Color(0xFF5B4E77), taskCardBackground("prugna"))
            assertEquals(Color(0xFF122338), atelierCardText("miele"))
        } finally { OrganizerPalette.apply(OrganizerTheme.ORIGINAL_DARK) }
    }
}
