package com.example.taskorganizer

import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TomorrowReminderTimingTest {
    private val zone = ZoneId.of("Europe/Rome")
    private val task = OrganizerTask(
        title = "Dentista", date = "2026-12-15", time = "15:00",
        reminderMinutesBefore = TomorrowReminderTiming.DAY_BEFORE_MINUTES, reminderDeferredTime = "10:00"
    )

    @Test fun tomorrowMeansNextCalendarDayAcrossClockChange() {
        val now = millis("2026-03-28T15:00")
        val event = millis("2026-03-29T15:00")
        assertTrue(TomorrowReminderTiming.beginsTomorrow(event, now, zone))
        assertFalse(TomorrowReminderTiming.beginsTomorrow(event, millis("2026-03-29T08:00"), zone))
    }

    @Test fun chosenTimeMustExistAndCanBeAtTheStart() {
        val start = LocalDateTime.parse("2026-03-29T10:00")
        assertNull(TomorrowReminderTiming.triggerAt(start, LocalTime.of(2, 30), zone))
        assertNull(TomorrowReminderTiming.triggerAt(start, LocalTime.of(10, 1), zone))
        assertEquals(millis("2026-03-29T10:00"), TomorrowReminderTiming.triggerAt(start, LocalTime.of(10, 0), zone))
    }

    @Test fun reschedulingKeepsLaterRepetitionsWithoutDuplicatingTheChosenTime() {
        val start = LocalDateTime.parse("2026-12-15T15:00")
        val deferred = TomorrowReminderTiming.savedTriggerAt(task, start, zone)
        assertEquals(millis("2026-12-15T10:00"), deferred)
        val startAt = millis("2026-12-15T15:00")
        assertEquals(emptyList<Long>(), TomorrowReminderTiming.regularTriggers(startAt, deferred, 1440, 0))
        val repetitions = (11..15).map { hour -> millis("2026-12-15T$hour:00") }
        assertEquals(repetitions, TomorrowReminderTiming.regularTriggers(startAt, deferred, 1440, 60))
        assertEquals(listOf(millis("2026-12-14T15:00")), TomorrowReminderTiming.regularTriggers(startAt, null, 1440, 0))
    }

    @Test fun nearestReminderFirstSoAnAlarmLimitDropsTheFarthestOnes() {
        fun task(title: String, date: String, time: String?, advance: Int = 15) =
            OrganizerTask(title = title, date = date, time = time, reminderMinutesBefore = advance)
        val later = task("Dopo", "2026-12-20", "10:00")
        val sooner = task("Prima", "2026-12-19", "08:00")
        val dayBefore = task("La vigilia", "2026-12-19", "09:00", TomorrowReminderTiming.DAY_BEFORE_MINUTES)
        val withoutTime = task("Senza ora", "2026-12-01", null)
        val sameMoment = task("Stesso momento", "2026-12-20", "10:00")

        val ordered = TomorrowReminderTiming.byFirstReminder(listOf(later, withoutTime, dayBefore, sameMoment, sooner), zone)

        assertEquals(listOf("La vigilia", "Prima", "Dopo", "Stesso momento", "Senza ora"), ordered.map { it.title })
    }

    @Test fun changingTheAppointmentOrReminderClearsTheDeferredTime() {
        assertEquals("10:00", TomorrowReminderTiming.retainDeferredTime(task, task.copy(title = "Visita")))
        assertNull(TomorrowReminderTiming.retainDeferredTime(task, task.copy(time = "16:00")))
        assertNull(TomorrowReminderTiming.retainDeferredTime(task, task.copy(reminderMinutesBefore = 15)))
        assertNull(TomorrowReminderTiming.retainDeferredTime(task, task.copy(completed = true)))
        assertNull(TomorrowReminderTiming.retainDeferredTime(task, task.copy(reminderEnabled = false)))
    }

    private fun millis(value: String): Long = LocalDateTime.parse(value).atZone(zone).toInstant().toEpochMilli()
}
