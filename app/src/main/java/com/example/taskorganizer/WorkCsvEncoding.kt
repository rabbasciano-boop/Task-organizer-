package com.example.taskorganizer

import java.nio.charset.Charset

internal data class EncodedWorkCsv(val bytes: ByteArray, val needsUtf8: Boolean)

/** Use the encoding accepted by Sheets on Android without replacing unsupported characters. */
internal fun encodeWorkCsv(content: String): EncodedWorkCsv {
    val windowsEncoding = Charset.forName("windows-1252")
    return if (windowsEncoding.newEncoder().canEncode(content)) {
        EncodedWorkCsv(content.toByteArray(windowsEncoding), needsUtf8 = false)
    } else {
        // Keep every character rather than silently replacing unsupported text with '?'.
        EncodedWorkCsv("\uFEFF$content".toByteArray(Charsets.UTF_8), needsUtf8 = true)
    }
}
