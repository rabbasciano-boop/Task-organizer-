package com.example.taskorganizer

import kotlin.math.max

internal interface ReminderText {
    fun now(): String
    fun days(value: Long): String
    fun minutes(value: Long): String
    fun hours(value: Long): String
    fun hoursMinutes(hours: Long, minutes: Long): String
    fun late(title: String): String
    fun due(title: String): String
    fun tomorrow(title: String): String
    fun upcoming(label: String, title: String): String
}

/** Pure reminder calculations, kept separate so they can be tested without Android services. */
internal object ReminderTiming {
    private const val MAX_SCHEDULED_REMINDERS = 48
    private const val MINUTE_MILLIS = 60_000L

    internal fun useExactForReminder(index: Int, lastIndex: Int, exactAllowed: Boolean): Boolean =
        exactAllowed && index == lastIndex

    internal fun wouldMissAllFutureReminders(startAt: Long, minutesBefore: Int, repeatMinutes: Int, now: Long): Boolean =
        startAt > now && plannedTriggerTimes(startAt, minutesBefore, repeatMinutes).none { it > now }

    fun plannedTriggerTimes(startAt: Long, minutesBefore: Int, repeatMinutes: Int): List<Long> {
        val firstTrigger = startAt - minutesBefore.coerceAtLeast(0) * MINUTE_MILLIS
        if (repeatMinutes <= 0) return listOf(firstTrigger)

        val allTriggers = mutableListOf<Long>()
        var trigger = firstTrigger
        while (trigger <= startAt) {
            allTriggers += trigger
            trigger += repeatMinutes * MINUTE_MILLIS
        }
        if (allTriggers.lastOrNull() != startAt) allTriggers += startAt
        return if (allTriggers.size <= MAX_SCHEDULED_REMINDERS) allTriggers
        else allTriggers.take(MAX_SCHEDULED_REMINDERS - 1) + startAt
    }

    /**
     * Registers the future reminders from the nearest one and stops at the first alarm Android
     * refuses, so the ones already registered are the closest.
     */
    internal fun registerNearestFirst(triggerTimes: List<Long>, now: Long, register: (index: Int, triggerAt: Long) -> Boolean): Boolean {
        triggerTimes.forEachIndexed { index, triggerAt ->
            if (triggerAt > now && !register(index, triggerAt)) return false
        }
        return true
    }

    fun remainingLabel(startAt: Long, now: Long, text: ReminderText): String {
        val remaining = max(0L, startAt - now)
        if (remaining < MINUTE_MILLIS) return text.now()
        val minutes = (remaining + MINUTE_MILLIS - 1) / MINUTE_MILLIS
        return when {
            minutes >= 1_440L && minutes % 1_440L == 0L -> text.days(minutes / 1_440)
            minutes < 60 -> text.minutes(minutes)
            minutes % 60L == 0L -> text.hours(minutes / 60)
            else -> text.hoursMinutes(minutes / 60, minutes % 60)
        }
    }

    fun notificationText(startAt: Long, now: Long, title: String, text: ReminderText): String {
        val remaining = max(0L, startAt - now)
        val minutes = if (remaining < MINUTE_MILLIS) 0 else (remaining + MINUTE_MILLIS - 1) / MINUTE_MILLIS
        return when {
            startAt > 0 && now - startAt >= MINUTE_MILLIS -> text.late(title)
            minutes == 0L -> text.due(title)
            minutes == 1_440L -> text.tomorrow(title)
            else -> text.upcoming(remainingLabel(startAt, now, text), title)
        }
    }
}
