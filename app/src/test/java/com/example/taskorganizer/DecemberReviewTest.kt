package com.example.taskorganizer

import java.time.*
import org.junit.Assert.*
import org.junit.Test

class DecemberReviewTest {
    private val date = LocalDate.of(2026, 12, 18)
    private val leave = WorkAbsence(WorkAbsenceKind.LEAVE, date, fromTime = LocalTime.of(22,0), toTime = LocalTime.MIDNIGHT)

    @Test fun midnightEndsTheDayAndIntervalsAreHalfOpen() {
        assertTrue(leave.isValid())
        assertEquals(120, leave.minutes)
        assertFalse(leave.copy(fromTime = LocalTime.MIDNIGHT).isValid())
        assertFalse(leave.conflicts(listOf(leave), listOf(WorkLogEntry(date = date.toString(), startTime = "20:00", endTime = "22:00"))))
        assertTrue(leave.conflicts(emptyList(), listOf(WorkLogEntry(date = date.toString(), startTime = "23:00", endTime = "06:00"))))
        assertTrue(leave.conflicts(listOf(WorkAbsence(WorkAbsenceKind.HOLIDAY, date)), emptyList()))
    }

    @Test fun editingLimitsDoNotInvalidateHistoricalRecords() {
        val old = WorkAbsence(WorkAbsenceKind.HOLIDAY, date.minusYears(7))
        assertTrue(old.isValid())
        assertFalse(old.withinEditorLimits(date))
        assertTrue(WorkAbsence(WorkAbsenceKind.HOLIDAY,date,date.plusDays(365)).withinEditorLimits(date))
        assertFalse(WorkAbsence(WorkAbsenceKind.HOLIDAY,date,date.plusDays(366)).withinEditorLimits(date))
        assertFalse(leave.copy(firstDay = date.withYear(3027), lastDay = date.withYear(3027)).withinEditorLimits(date))
    }

    @Test fun retentionOnlyRemovesOwnedOldFilesAfterVerification() {
        val base = "TaskOrganizer-auto-owner-20261218-090000-00000000-0000-0000-0000-00000000000"
        val copies = (0..9).map { AutoFile("$it", "$base$it.tob", it.toLong()) }
        val files = copies + listOf(AutoFile("manual", "manual.tob", 1), AutoFile("other", base.replace("owner","different")+"0.tob", 2),
            AutoFile("stale", base+"4.partial", 3), AutoFile("new", base+"5.partial", 90000000))
        assertTrue(expiredCopies(files, "owner", "missing", 90000001).isEmpty())
        assertEquals(setOf("stale","0","1"), expiredCopies(files,"owner",copies.last().name,90000001).map { it.id }.toSet())
    }

    @Test fun localReminderKeySurvivesTravelButNotEdits() {
        val task = OrganizerTask(title="Test", date=date.toString(), time="18:00", reminderMinutesBefore=1440, reminderDeferredTime="09:00")
        val start = TomorrowReminderTiming.taskStart(task)!!
        assertNotEquals(TomorrowReminderTiming.savedTriggerAt(task,start,ZoneId.of("Europe/Rome")),
            TomorrowReminderTiming.savedTriggerAt(task,start,ZoneId.of("America/New_York")))
        assertNotEquals(TomorrowReminderTiming.localKey(task), TomorrowReminderTiming.localKey(task.copy(reminderDeferredTime="10:00")))
    }

    @Test fun learnedSectionsAreBounded() {
        val group = OrganizerListGroup(name="Spesa", template="shopping", assignments=(1..500).associate { "item$it" to "care" })
        val result = TaskArchive(listGroups=listOf(group)).rememberAisle(group,"nuovo","dairy").listGroups.single()
        assertEquals(500, result.assignments.size)
        assertEquals("dairy", result.assignments["nuovo"])
    }
}
