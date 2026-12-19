package com.example.taskorganizer

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class WorkTimerAutoStopTest {
    private val start = Instant.parse("2026-01-10T08:00:00Z").toEpochMilli()
    private val timer = WorkTimerAutoStop(start + WORK_TIMER_LIMIT_MILLIS, 60, "Appunti", 1000L, 4)

    @Test fun notificationStopSavesOnceAndRetainsNotesAndPause() {
        val current = timer.copy(breakMinutes = 10, notes = "Nota")
        val archive = TaskArchive(activeWorkTimerStartedAt = start, activeWorkTimerAutoStop = current)
        val zone = ZoneId.of("UTC")
        assertNull(stopWorkTimerFromNotification(archive, start, start + 59_000L, 60_000L, 4, zone))
        assertNull(stopWorkTimerFromNotification(archive, start + 1, start + 3_600_000L, 3_601_000L, 4, zone))
        val saved = stopWorkTimerFromNotification(archive, start, start + 3_600_000L, 3_601_000L, 4, zone)!!
        assertNull(saved.activeWorkTimerStartedAt)
        assertEquals(1, saved.workLogEntries.size)
        assertEquals("Nota", saved.workLogEntries.single().notes)
        assertEquals(50, saved.workLogEntries.sumOf { workMinutes(it.startTime, it.endTime, it.breakMinutes) })
        assertFalse(saved.workLogEntries.single().autoStopped)
        assertNull(stopWorkTimerFromNotification(saved, start, start + 3_600_000L, 3_601_000L, 4, zone))
        val lateDraft = applyWorkTimerDraft(saved, start, 5, "Nota aggiornata")!!
        assertEquals("Nota aggiornata", lateDraft.workLogEntries.single().notes)
        assertEquals(5, lateDraft.workLogEntries.single().breakMinutes)
    }

    @Test fun notificationStopAtDeadlineRecordsAtMostEightHours() {
        val archive = TaskArchive(activeWorkTimerStartedAt = start, activeWorkTimerAutoStop = timer)
        val saved = stopWorkTimerFromNotification(archive, start, start + WORK_TIMER_LIMIT_MILLIS * 2, 1000 + WORK_TIMER_LIMIT_MILLIS * 2, 4, ZoneId.of("UTC"))!!
        assertEquals(420, saved.workLogEntries.sumOf { workMinutes(it.startTime, it.endTime, it.breakMinutes) })
        assertTrue(saved.workLogEntries.all { it.autoStopped })
    }

    @Test fun notificationClockUsesElapsedTimeAndRespectsTimerLimit() {
        assertEquals(3_600_000L, liveTimerElapsed(start, timer, start + 2 * WORK_TIMER_LIMIT_MILLIS, 1000L + 3_600_000L, 4))
        assertEquals(WORK_TIMER_LIMIT_MILLIS, liveTimerElapsed(start, timer, start + 2 * WORK_TIMER_LIMIT_MILLIS, 0L, 5))
        assertEquals(0L, liveTimerElapsed(start, null, start - 1000L, 0L, null))
        assertEquals(5000L, liveTimerElapsed(start, null, start + 5000L, 0L, null))
    }

    @Test fun stopsOnceAndPreservesExistingEntriesAndDraft() {
        val existing = WorkLogEntry(date = "2026-01-09", startTime = "09:00", endTime = "10:00")
        val archive = TaskArchive(workLogEntries = listOf(existing), activeWorkTimerStartedAt = start, activeWorkTimerAutoStop = timer)
        assertNull(stopWorkTimerIfDue(archive, start, start + WORK_TIMER_LIMIT_MILLIS - 1, 1000L + WORK_TIMER_LIMIT_MILLIS - 1, 4, ZoneId.of("UTC")))
        val saved = stopWorkTimerIfDue(archive, start, start + WORK_TIMER_LIMIT_MILLIS, 1000L + WORK_TIMER_LIMIT_MILLIS, 4, ZoneId.of("UTC"))!!
        assertNull(saved.activeWorkTimerStartedAt)
        assertEquals(2, saved.workLogEntries.size)
        assertEquals(existing, saved.workLogEntries.first())
        assertEquals(420, saved.workLogEntries.drop(1).sumOf { workMinutes(it.startTime, it.endTime, it.breakMinutes) })
        assertEquals("Appunti", saved.workLogEntries.last().notes)
        assertTrue(saved.workLogEntries.last().autoStopped)
        assertNull(stopWorkTimerIfDue(saved, start, start + WORK_TIMER_LIMIT_MILLIS, 1000L + WORK_TIMER_LIMIT_MILLIS, 4, ZoneId.of("UTC")))
        val duplicate = archive.copy(workLogEntries = saved.workLogEntries)
        assertEquals(2, stopWorkTimerIfDue(duplicate, start, start + WORK_TIMER_LIMIT_MILLIS, 1000L + WORK_TIMER_LIMIT_MILLIS, 4, ZoneId.of("UTC"))!!.workLogEntries.size)
    }

    @Test fun usesMonotonicClockAndFallsBackAfterReboot() {
        assertEquals(WORK_TIMER_LIMIT_MILLIS - 3_600_000, workTimerRemaining(timer, start + WORK_TIMER_LIMIT_MILLIS * 2, 1000 + 3_600_000, 4))
        assertEquals(0L, workTimerRemaining(timer, start + WORK_TIMER_LIMIT_MILLIS * 2, 0, 5))
    }

    @Test fun savesActualElapsedHoursAcrossDaylightSavingChanges() {
        val zone = ZoneId.of("Europe/Rome")
        for (date in listOf("2026-03-29T00:00:00", "2026-10-25T00:00:00")) {
            val started = LocalDateTime.parse(date).atZone(zone).toInstant().toEpochMilli()
            val parts = autoStoppedWorkEntries(started, WorkTimerAutoStop(started + WORK_TIMER_LIMIT_MILLIS, 60, "Nota"), zone)
            assertEquals(420, parts.sumOf { workMinutes(it.startTime, it.endTime, it.breakMinutes) })
            assertTrue(parts.all { it.autoStopped && it.notes == "Nota" })
        }
    }

    @Test fun queuedDraftIsSavedEvenIfTimerHasJustStopped() {
        val archive = TaskArchive(activeWorkTimerStartedAt = start, activeWorkTimerAutoStop = timer)
        val saved = stopWorkTimerIfDue(archive, start, start + WORK_TIMER_LIMIT_MILLIS, 1000 + WORK_TIMER_LIMIT_MILLIS, 4, ZoneId.of("UTC"))!!
        val updated = applyWorkTimerDraft(saved, start, 20, "Nota aggiornata")!!
        assertEquals(20, updated.workLogEntries.sumOf { it.breakMinutes })
        assertTrue(updated.workLogEntries.all { it.notes == "Nota aggiornata" })
        assertNull(applyWorkTimerDraft(saved, start + 1, 0, "Altro"))
        assertNull(stopWorkTimerIfDue(TaskArchive(activeWorkTimerStartedAt = start), start, start + WORK_TIMER_LIMIT_MILLIS, 0, null, ZoneId.of("UTC")))
    }

    @Test fun stoppingFromTheAppCountsRealHoursAcrossAClockChange() {
        val zone = ZoneId.of("Europe/Rome")
        // Spring forward and fall back: 22:00 to 05:00 on the wall is six and eight real hours.
        for ((from, to, expected) in listOf(
            Triple("2027-03-27T22:00:00", "2027-03-28T05:00:00", 360),
            Triple("2027-10-30T22:00:00", "2027-10-31T04:00:00", 420)
        )) {
            val start = LocalDateTime.parse(from).atZone(zone).toInstant().toEpochMilli()
            val now = LocalDateTime.parse(to).atZone(zone).toInstant().toEpochMilli()
            val timer = WorkTimerAutoStop(start + WORK_TIMER_LIMIT_MILLIS)
            val entries = timerEntriesOnStop(start, timer, now, 0L, null, zone, 0, "")
            assertEquals(from, expected, entries.sumOf { workMinutes(it) })
        }
    }
}
