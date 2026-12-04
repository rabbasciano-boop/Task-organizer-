package com.example.taskorganizer

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import com.example.taskorganizer.ui.theme.OrganizerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SunsetPaletteTest {
    @Test fun prototypeColorsUseTheExistingStoredIdentifiers() {
        val light = OrganizerTheme.SUNSET_GLOW
        val dark = OrganizerTheme.SUNSET_GLOW_DARK
        assertEquals(listOf(Color(0xFFE27838), Color(0xFFB83872)), sunsetPaletteColors(DefaultCardColor, light))
        assertEquals(listOf(Color(0xFFE89B32), Color(0xFFC45B33)), sunsetPaletteColors("miele", light))
        assertEquals(listOf(Color(0xFF9B6167), Color(0xFF804867)), sunsetPaletteColors("miele", dark))
        assertEquals(listOf(Color(0xFF965978), Color(0xFF6B426E)), sunsetPaletteColors(DefaultCardColor, dark))
        assertEquals(listOf(Color(0xFF46617D), Color(0xFF434669)), sunsetPaletteColors("oceano", dark))
        for (id in listOf("corallo", "prugna", "salvia")) {
            assertEquals(sunsetPaletteColors(id, light), sunsetPaletteColors(id, dark))
        }
    }

    @Test fun whiteTextHasReadableContrastAcrossEveryGradient() {
        for (theme in listOf(OrganizerTheme.SUNSET_GLOW, OrganizerTheme.SUNSET_GLOW_DARK)) {
            for (id in listOf(DefaultCardColor, "miele", "corallo", "prugna", "oceano", "salvia")) {
                val colors = sunsetPaletteColors(id, theme).map(::sunsetLegibleColor)
                for (step in 0..100) {
                    val color = lerp(colors[0], colors[1], step / 100f)
                    val contrast = 1.05f / (color.luminance() + .05f)
                    assertTrue("$theme $id at $step: $contrast", contrast >= 4.5f)
                }
            }
        }
    }
}
