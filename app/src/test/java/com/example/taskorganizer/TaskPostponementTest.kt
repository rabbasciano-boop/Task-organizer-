package com.example.taskorganizer

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TaskPostponementTest {
    private val today = LocalDate.of(2026, 12, 31)
    private val checked = Subtask(id = "one", title = "Leggere", done = true)
    private val pending = Subtask(id = "two", title = "Ripassare")
    private val task = OrganizerTask(
        title = "Studio", date = today.toString(), time = "14:00", endTime = "15:00",
        note = "Capitolo 4", reminderMinutesBefore = 30, alarmEnabled = true, subtasks = listOf(checked, pending)
    )

    @Test fun copyKeepsOriginalAndIncludesOnlyPendingSteps() {
        val archive = TaskArchive(tasks = listOf(task))
        val postponement = requireNotNull(TaskPostponement.create(task, today))
        val copy = postponement.postponedCopy
        assertNotEquals(task.id, copy.id)
        assertNotEquals(pending.id, copy.subtasks.single().id)
        assertEquals(
            task.copy(id = copy.id, date = "2027-01-01", createdAt = copy.createdAt, subtasks = listOf(pending.copy(id = copy.subtasks.single().id))),
            copy
        )
        val updated = requireNotNull(postponement.addCopyTo(archive))
        assertEquals(listOf(task, copy), updated.tasks)
        assertEquals(archive, postponement.undo(updated))
    }

    @Test fun overdueTaskWithoutStepsIsCopiedToTomorrow() {
        val overdue = task.copy(date = "2026-12-01", time = null, endTime = null, subtasks = emptyList())
        val copy = requireNotNull(TaskPostponement.create(overdue, today)).postponedCopy
        assertEquals(overdue.copy(id = copy.id, date = "2027-01-01", createdAt = copy.createdAt), copy)
    }

    @Test fun copyCanBePostponedAgainFromItsOwnDate() {
        val first = requireNotNull(TaskPostponement.create(task, today))
        val second = requireNotNull(TaskPostponement.create(first.postponedCopy, today))
        assertEquals("2027-01-02", second.postponedCopy.date)
        assertNotEquals(first.postponedCopy.id, second.postponedCopy.id)
        val archive = TaskArchive(tasks = listOf(task, first.postponedCopy))
        val updated = requireNotNull(second.addCopyTo(archive))
        assertEquals(listOf(task, first.postponedCopy, second.postponedCopy), updated.tasks)
        assertEquals(archive, second.undo(updated))
    }

    @Test fun completedTrashedAndInvalidTasksCannotBeCopied() {
        assertNull(TaskPostponement.create(task.copy(completed = true), today))
        assertNull(TaskPostponement.create(task.copy(deletedAt = 1L), today))
        assertNull(TaskPostponement.create(task.copy(date = "invalid"), today))
    }

    @Test fun undoPreservesAnEditedOriginalAndProtectsAnEditedCopy() {
        val postponement = requireNotNull(TaskPostponement.create(task, today))
        val changedOriginal = TaskArchive(tasks = listOf(task.copy(note = "Nuova nota")))
        val updated = requireNotNull(postponement.addCopyTo(changedOriginal))
        assertEquals(changedOriginal, postponement.undo(updated))
        val editedCopy = postponement.postponedCopy.copy(note = "Appunti sulla copia")
        assertNull(postponement.undo(changedOriginal.copy(tasks = changedOriginal.tasks + editedCopy)))
    }

    @Test fun retryCannotCreateDuplicateCopy() {
        val postponement = requireNotNull(TaskPostponement.create(task, today))
        val retry = requireNotNull(TaskPostponement.create(task, today))
        val archive = TaskArchive(tasks = listOf(task, postponement.postponedCopy))
        assertNull(retry.addCopyTo(archive))
        assertNull(retry.addCopyTo(TaskArchive(tasks = listOf(task), deletedTasks = listOf(postponement.postponedCopy.copy(deletedAt = 1)))))
    }

    @Test fun copyOfRecurringTaskIsOneOffAndOriginalKeepsItsSeries() {
        val recurring = task.copy(recurrence = "weekly", seriesId = "series", recurrenceAnchorDate = task.date)
        val postponement = requireNotNull(TaskPostponement.create(recurring, today))
        val updated = requireNotNull(postponement.addCopyTo(TaskArchive(tasks = listOf(recurring))))
        assertEquals(recurring, updated.tasks.first())
        assertEquals("none", postponement.postponedCopy.recurrence)
        assertNull(postponement.postponedCopy.seriesId)
        assertNull(postponement.postponedCopy.recurrenceAnchorDate)
    }
}
