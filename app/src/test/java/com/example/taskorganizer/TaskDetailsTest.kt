package com.example.taskorganizer

import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class TaskDetailsTest {
    private val zone = ZoneId.of("Europe/Rome")
    private val task = OrganizerTask(title = "Dentista", date = "2026-12-18", time = "15:00", endTime = "15:45",
        note = "Controllo", category = "Salute", cardColor = "ocean", reminderMinutesBefore = 1440)
    private fun at(day: Int, hour: Int, minute: Int = 0) =
        LocalDateTime.of(2026, 12, day, hour, minute).atZone(zone).toInstant().toEpochMilli()

    @Test fun copyHasNewIdentityAndNoScheduleOrProgressFromSource() {
        val source = task.copy(completed = true, recurrence = "weekly", seriesId = "series",
            recurrenceAnchorDate = task.date, reminderDeferredTime = "09:00", examStatus = "Fatto",
            subtasks = listOf(Subtask("1", "Prenotare", true), Subtask("2", "Radiografia")))
        val copy = source.duplicateDraft()
        assertNotEquals(source.id, copy.id)
        assertNotEquals(source.duplicateDraft().id, copy.id)
        assertEquals("", copy.date)
        assertEquals(source.title, copy.title)
        assertEquals(source.note, copy.note)
        assertEquals(source.category, copy.category)
        assertEquals(source.cardColor, copy.cardColor)
        assertEquals(source.time, copy.time)
        assertEquals(source.endTime, copy.endTime)
        assertEquals(source.reminderMinutesBefore, copy.reminderMinutesBefore)
        assertEquals(source.subtasks.map { it.title }, copy.subtasks.map { it.title })
        assertTrue(copy.subtasks.none { it.done })
        assertTrue(copy.subtasks.none { step -> source.subtasks.any { it.id == step.id } })
        assertTrue(source.subtasks.first().done)
        assertTrue(source.completed)
        assertFalse(copy.completed)
        assertNull(copy.reminderDeferredTime)
        assertNull(copy.examStatus)
        assertNull(copy.seriesId)
        assertNull(copy.recurrenceAnchorDate)
        assertEquals("none", copy.recurrence)
    }

    @Test fun durationsRespectTheEditorRules() {
        assertEquals(45, taskDurationMinutes("15", "15:45"))
        assertEquals(90, taskDurationMinutes("9:30", "11"))
        assertNull(taskDurationMinutes(null, "15:00"))
        assertNull(taskDurationMinutes("15:00", null))
        assertNull(taskDurationMinutes("15:00", "15"))
        assertNull(taskDurationMinutes("15:00", "12:00"))
        assertNull(taskDurationMinutes("xyz", "15:45"))
    }

    @Test fun noReminderWhenDisabledCompletedDeletedOrUntimed() {
        val now = at(16, 8)
        assertNull(task.copy(completed = true).nextTaskReminder(now, zone, at(16, 9)))
        assertNull(task.copy(deletedAt = 123).nextTaskReminder(now, zone))
        assertNull(task.copy(reminderEnabled = false).nextTaskReminder(now, zone))
        assertNull(task.copy(time = null).nextTaskReminder(now, zone))
        assertNull(task.copy(date = "bad").nextTaskReminder(now, zone))
    }

    @Test fun showsRegularOrDeferredAlertAndSkipsElapsedTriggers() {
        assertEquals(at(17, 15), task.nextTaskReminder(at(17, 10), zone))
        assertNull(task.nextTaskReminder(at(17, 15), zone))
        val moved = task.copy(reminderDeferredTime = "09:00", reminderRepeatMinutes = 60)
        assertEquals(at(18, 9), moved.nextTaskReminder(at(17, 16), zone))
        assertEquals(at(18, 10), moved.nextTaskReminder(at(18, 9), zone))
        assertNull(moved.nextTaskReminder(at(18, 15), zone))
    }

    @Test fun earliestBetweenSnoozeAndRepeatWins() {
        val repeating = task.copy(reminderMinutesBefore = 30, reminderRepeatMinutes = 15)
        assertEquals(at(18, 14, 40), repeating.nextTaskReminder(at(18, 14, 31), zone, at(18, 14, 40)))
        assertEquals(at(18, 14, 45), repeating.nextTaskReminder(at(18, 14, 41), zone, at(18, 14, 51)))
        assertEquals(at(18, 15, 10), repeating.nextTaskReminder(at(18, 15), zone, at(18, 15, 10)))
    }
}
