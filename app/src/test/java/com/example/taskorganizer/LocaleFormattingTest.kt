package com.example.taskorganizer

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocaleFormattingTest {
    @Test fun formatsNumbersWithoutChangingTheCurrencyOrSavedValue() {
        assertEquals("1234,50", formatAmountForInput(123_450, Locale.ITALY))
        assertEquals("1234.50", formatAmountForInput(123_450, Locale.US))
        assertEquals(123_450L, parseAmountCents(formatAmountForInput(123_450, Locale.US)))
        assertTrue(formatCurrency(1_500, Locale.US).contains("€"))
        assertTrue(formatCurrency(1_500, Locale.US).contains("15.00"))
    }

    @Test fun unsupportedLanguagesUseTheItalianFallback() {
        assertEquals("dicembre 2026", formatMonthKey("2026-12", Locale.FRENCH))
        assertEquals("December 2026", formatMonthKey("2026-12", Locale.US))
    }
}
