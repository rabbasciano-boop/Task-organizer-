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
        assertEquals("03-12-2026", formatDisplayDate("2026-12-03", Locale.ITALY))
        assertEquals("3 Dec 2026", formatDisplayDate("2026-12-03", Locale.US))
        assertEquals("03-12-2026", formatDisplayDate("2026-12-03", Locale.FRENCH))
        assertEquals("2026-12-03", parseItalianDate("03/12/2026").toString())
    }

    @Test fun parsesAmountsByLanguageWithoutSilentlyChangingTheirValue() {
        assertEquals(1_250L, parseAmountCents("12.50", Locale.US))
        assertEquals(125_050L, parseAmountCents("1,250.50", Locale.US))
        assertEquals(null, parseAmountCents("1.250", Locale.US))
        assertEquals(null, parseAmountCents("12.345", Locale.UK))
        assertEquals(125_050L, parseAmountCents("1.250,50", Locale.ITALY))
        assertEquals(125_000L, parseAmountCents("1.250", Locale.ITALY))
        assertEquals(1_250L, parseAmountCents("12,50", Locale.ITALY))
        assertEquals(null, parseAmountCents("1,250.50", Locale.ITALY))
    }
}
