package com.example.taskorganizer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CategoryNamesTest {
    private val categories = listOf("Lavoro" to "Work", "Studio" to "Study", "Salute" to "Salute", "Città" to "Città")

    @Test fun resolvesStoredOrDisplayedNamesWithoutChangingValues() {
        assertEquals("Lavoro", existingCategoryForName(" work ", categories))
        assertEquals("Lavoro", existingCategoryForName("LAVORO", categories))
        assertEquals("Studio", existingCategoryForName("STUDY", categories))
        assertEquals("Salute", existingCategoryForName("salute", categories))
        assertEquals("Città", existingCategoryForName("CITTA", categories))
        assertNull(existingCategoryForName("Fotografia", categories))
        assertNull(existingCategoryForName("  ", categories))
    }
}
