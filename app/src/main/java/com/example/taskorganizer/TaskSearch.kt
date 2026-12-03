package com.example.taskorganizer

import java.text.Normalizer
import java.util.Locale

private val combiningMarks = Regex("\\p{M}+")
private val searchWhitespace = Regex("\\s+")

internal fun normalizeSearchText(value: String): String =
    Normalizer.normalize(value, Normalizer.Form.NFD)
        .replace(combiningMarks, "")
        .lowercase(Locale.ROOT)
        .trim()

internal fun searchWords(query: String): List<String> = normalizeSearchText(query).split(searchWhitespace).filter(String::isNotEmpty)

internal fun searchableTaskFields(task: OrganizerTask, displayedCategory: String = task.category): List<String> =
    listOf(task.title, task.note, task.category, displayedCategory).map(::normalizeSearchText)

internal fun taskMatchesWords(fields: List<String>, words: List<String>): Boolean =
    words.all { word -> fields.any { it.contains(word) } }

internal fun taskMatchesQuery(task: OrganizerTask, query: String, displayedCategory: String = task.category): Boolean {
    val words = searchWords(query)
    if (words.isEmpty()) return true
    return taskMatchesWords(searchableTaskFields(task, displayedCategory), words)
}
