package com.example.taskorganizer

import java.text.Normalizer
import java.util.Locale

private fun normalizedCategoryName(value: String): String =
    Normalizer.normalize(value, Normalizer.Form.NFD)
        .replace(Regex("\\p{M}+"), "")
        .lowercase(Locale.ROOT)
        .trim()
        .replace(Regex("\\s+"), " ")

/** Returns the stored value; display names and existing user values are never written back. */
internal fun existingCategoryForName(input: String, candidates: List<Pair<String, String>>): String? {
    val normalized = normalizedCategoryName(input)
    if (normalized.isEmpty()) return null
    return candidates.firstOrNull { (stored, label) ->
        normalizedCategoryName(stored) == normalized || normalizedCategoryName(label) == normalized
    }?.first
}
