package com.example.taskorganizer

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

internal object TomorrowReminderTiming {
    const val DAY_BEFORE_MINUTES = 24 * 60

    fun localKey(task: OrganizerTask): String = "${task.date}|${task.time}|${task.reminderDeferredTime}"

    fun beginsTomorrow(startAt: Long, now: Long, zone: ZoneId): Boolean =
        startAt > now && Instant.ofEpochMilli(startAt).atZone(zone).toLocalDate() ==
            Instant.ofEpochMilli(now).atZone(zone).toLocalDate().plusDays(1)

    fun taskStart(task: OrganizerTask): LocalDateTime? {
        val time = task.time ?: return null
        return runCatching { LocalDateTime.of(LocalDate.parse(task.date), LocalTime.parse(time)) }.getOrNull()
    }

    fun triggerAt(start: LocalDateTime, chosenTime: LocalTime, zone: ZoneId): Long? {
        val chosen = start.toLocalDate().atTime(chosenTime)
        if (chosen > start || zone.rules.getValidOffsets(chosen).isEmpty()) return null
        return chosen.atZone(zone).toInstant().toEpochMilli()
    }

    fun savedTriggerAt(task: OrganizerTask, start: LocalDateTime, zone: ZoneId): Long? {
        if (task.reminderMinutesBefore != DAY_BEFORE_MINUTES) return null
        val saved = task.reminderDeferredTime ?: return null
        val chosenTime = runCatching { LocalTime.parse(saved) }.getOrNull() ?: return null
        return triggerAt(start, chosenTime, zone)
    }

    fun regularTriggers(startAt: Long, deferredAt: Long?, advance: Int, repeat: Int): List<Long> =
        ReminderTiming.plannedTriggerTimes(startAt, advance, repeat).filter { deferredAt == null || it > deferredAt }

    /** Tasks whose reminder rings soonest come first, so an Android alarm limit leaves out the farthest reminders. */
    fun byFirstReminder(tasks: List<OrganizerTask>, zone: ZoneId): List<OrganizerTask> =
        tasks.sortedBy { task ->
            val start = taskStart(task)?.atZone(zone)?.toInstant()?.toEpochMilli()
            start?.let { ReminderTiming.plannedTriggerTimes(it, task.reminderMinutesBefore, task.reminderRepeatMinutes).first() } ?: Long.MAX_VALUE
        }

    fun retainDeferredTime(previous: OrganizerTask, updated: OrganizerTask): String? =
        previous.reminderDeferredTime.takeIf {
            !updated.completed && updated.reminderEnabled &&
                updated.date == previous.date && updated.time == previous.time &&
                updated.reminderMinutesBefore == previous.reminderMinutesBefore &&
                updated.reminderRepeatMinutes == previous.reminderRepeatMinutes
        }
}
