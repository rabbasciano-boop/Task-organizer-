package com.example.taskorganizer

import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** A draft is independent of its source, including the recurrence chain and reminder actions. */
internal fun OrganizerTask.duplicateDraft() = OrganizerTask(
    title = title, note = note, date = "", time = time, endTime = endTime,
    category = category, categoryIcon = categoryIcon, priority = priority, cardColor = cardColor,
    reminderEnabled = reminderEnabled, reminderMinutesBefore = reminderMinutesBefore,
    reminderRepeatMinutes = reminderRepeatMinutes, alarmEnabled = alarmEnabled,
    subtasks = subtasks.map { Subtask(title = it.title) }
)

internal fun taskDurationMinutes(start: String?, end: String?): Int? {
    val from = normalizeTime(start.orEmpty()) ?: return null
    val to = normalizeTime(end.orEmpty()) ?: return null
    return Duration.between(LocalTime.parse(from), LocalTime.parse(to)).toMinutes().toInt().takeIf { it > 0 }
}

internal fun taskDayLabel(date: LocalDate, locale: Locale, today: LocalDate = LocalDate.now()): String {
    val pattern = if (date.year == today.year) "EEE d MMM" else "EEE d MMM yyyy"
    return date.format(DateTimeFormatter.ofPattern(pattern, organizerLocale(locale)))
}

internal fun OrganizerTask.nextTaskReminder(now: Long, zone: ZoneId, snoozedAt: Long? = null): Long? {
    if (!reminderEnabled || completed || deletedAt != 0L) return null
    val start = TomorrowReminderTiming.taskStart(this) ?: return null
    val deferred = TomorrowReminderTiming.savedTriggerAt(this, start, zone)
    val regular = TomorrowReminderTiming.regularTriggers(
        start.atZone(zone).toInstant().toEpochMilli(), deferred, reminderMinutesBefore, reminderRepeatMinutes
    )
    return (regular + listOfNotNull(deferred, snoozedAt)).filter { it > now }.minOrNull()
}
