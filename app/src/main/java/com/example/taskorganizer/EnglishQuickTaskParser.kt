package com.example.taskorganizer

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.TemporalAdjusters
import java.util.Locale

private val englishDate = Regex("(?<![\\p{L}\\d/])(\\d{1,2})/(\\d{1,2})(?:/(\\d{4}))?(?![\\d/])")
private val englishRelative = Regex("(?iu)(?<![\\p{L}\\d])(day\\s+after\\s+tomorrow|tomorrow|today)(?![\\p{L}\\d])")
private val englishOffset = Regex("(?iu)(?<![\\p{L}\\d])in\\s+(\\d{1,4})\\s+days?(?![\\p{L}\\d])")
private val englishWeekday = Regex("(?iu)(?<![\\p{L}\\d])(monday|mon|tuesday|tue|wednesday|wed|thursday|thu|friday|fri|saturday|sat|sunday|sun)(?![\\p{L}\\d])")
// Lowercase, these are far more often words ("sun cream") than days.
private val wordLikeShortDays = setOf("sun", "sat", "wed")
private val englishClock = Regex("(?iu)(?<![\\p{L}\\d/])(?:(?:at\\s+)(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?|(\\d{1,2}):(\\d{2})\\s*(am|pm)?|(\\d{1,2})\\s*(am|pm))(?![\\p{L}\\d/])")
private val englishTimeOfDay = Regex("(?iu)(?<![\\p{L}\\d])(tonight|this\\s+evening|this\\s+morning)(?![\\p{L}\\d])")
private val streetSuffix = Regex("(?iu)^\\s*(?:[\\p{L}][\\p{L}'’.-]*\\s+){1,5}(?:street|st\\.?|road|rd\\.?|avenue|ave\\.?|boulevard|blvd\\.?|lane|ln\\.?|drive|dr\\.?)(?!\\p{L})")

internal fun parseEnglishQuickTask(text: String, now: LocalDateTime): QuickTaskDraft {
    val today = now.toLocalDate()
    val consumed = mutableListOf<IntRange>()
    var date: LocalDate? = null
    findDayMonthDate(englishDate, text)?.let { match ->
        val first = match.groupValues[1].toInt()
        val second = match.groupValues[2].toInt()
        val (day, month) = first to second
        val year = match.groupValues[3]
        date = if (year.isNotEmpty()) runCatching { LocalDate.of(year.toInt(), month, day) }.getOrNull()
        else (0..8).asSequence().mapNotNull { runCatching { LocalDate.of(today.year + it, month, day) }.getOrNull() }.firstOrNull { !it.isBefore(today) }
        if (date != null) consumed += match.range
    }
    if (date == null) englishOffset.find(text)?.let { match ->
        date = match.groupValues[1].toLongOrNull()?.let { runCatching { today.plusDays(it) }.getOrNull() }
        if (date != null) consumed += match.range
    }
    if (date == null) englishRelative.find(text)?.let { match ->
        val days = when (match.value.lowercase(Locale.ROOT).replace(Regex("\\s+"), " ")) {
            "tomorrow" -> 1L
            "day after tomorrow" -> 2L
            else -> 0L
        }
        date = today.plusDays(days)
        consumed += match.range
    }
    if (date == null) englishWeekday.findAll(text).firstOrNull { match ->
        match.value !in wordLikeShortDays &&
            (match.value.length > 3 || match.value.first().isLowerCase() || text.substring(0, match.range.first).isBlank())
    }?.let { match ->
        val weekday = when (match.value.lowercase(Locale.ROOT).take(3)) {
            "mon" -> DayOfWeek.MONDAY; "tue" -> DayOfWeek.TUESDAY; "wed" -> DayOfWeek.WEDNESDAY
            "thu" -> DayOfWeek.THURSDAY; "fri" -> DayOfWeek.FRIDAY; "sat" -> DayOfWeek.SATURDAY
            else -> DayOfWeek.SUNDAY
        }
        date = today.with(TemporalAdjusters.next(weekday))
        consumed += match.range
    }

    var time: LocalTime? = null
    var ambiguousHour = false
    englishClock.find(text)?.let { match ->
        val atHour = match.groupValues[1]
        val numericHour = atHour.ifEmpty { match.groupValues[4] }.ifEmpty { match.groupValues[7] }.toInt()
        val minute = match.groupValues[2].ifEmpty { match.groupValues[5] }.ifEmpty { "0" }.toInt()
        val meridiem = match.groupValues[3].ifEmpty { match.groupValues[6] }.ifEmpty { match.groupValues[8] }.lowercase(Locale.ROOT)
        if (atHour.isNotEmpty() && match.groupValues[2].isEmpty() && meridiem.isEmpty() && streetSuffix.containsMatchIn(text.substring(match.range.last + 1))) return@let
        val hour = when {
            meridiem.isNotEmpty() && numericHour !in 1..12 -> null
            meridiem == "am" -> numericHour % 12
            meridiem == "pm" -> numericHour % 12 + 12
            else -> numericHour
        }
        time = hour?.let { runCatching { LocalTime.of(it, minute) }.getOrNull() }
        if (time != null) {
            consumed += match.range
            ambiguousHour = atHour.isNotEmpty() && match.groupValues[2].isEmpty() && meridiem.isEmpty() && numericHour in 1..11
        }
    }
    if (time == null) englishTimeOfDay.find(text)?.let { match ->
        val morning = match.value.lowercase(Locale.ROOT).replace(Regex("\\s+"), " ") == "this morning"
        val candidate = if (morning) LocalTime.of(9, 0) else LocalTime.of(20, 0)
        if (LocalDateTime.of(date ?: today, candidate).isAfter(now)) {
            time = candidate
            consumed += match.range
        }
    }
    val explicitDate = date != null
    var finalDate = date ?: today
    if (!explicitDate && time != null && !LocalDateTime.of(finalDate, time).isAfter(now)) finalDate = finalDate.plusDays(1)
    val title = buildString {
        text.forEachIndexed { index, char -> append(if (consumed.any { index in it }) ' ' else char) }
    }.trim().replace(Regex("\\s+"), " ").replace(Regex("\\s+([,.!?])"), "$1").ifBlank { text.trim() }
    return QuickTaskDraft(title, finalDate, time, ambiguousHour)
}
