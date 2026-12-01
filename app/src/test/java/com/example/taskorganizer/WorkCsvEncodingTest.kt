package com.example.taskorganizer

import java.nio.charset.Charset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkCsvEncodingTest {
    @Test fun italianAccentsAndEuroRemainReadableInSheetsEncoding() {
        val content = "Data;Tariffa (€);Note\n2026-12-01;7,00;Attività già conclusa\n"
        val encoded = encodeWorkCsv(content)
        assertFalse(encoded.needsUtf8)
        assertEquals(content, encoded.bytes.toString(Charset.forName("windows-1252")))
    }

    @Test fun unsupportedCharactersArePreservedWithoutSilentReplacement() {
        val content = "Date,Notes\n2026-12-01,仕事 ✅\n"
        val encoded = encodeWorkCsv(content)
        assertTrue(encoded.needsUtf8)
        assertEquals("\uFEFF$content", encoded.bytes.toString(Charsets.UTF_8))
    }
}
