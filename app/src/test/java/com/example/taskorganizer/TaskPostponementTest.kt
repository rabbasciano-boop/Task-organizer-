package com.example.taskorganizer

import java.time.LocalDate
import org.junit.Assert.assertEquals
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

    @Test fun moveKeepsTaskAndRemovesOnlyCompletedSteps() {
        val move = requireNotNull(TaskPostponement.create(task, today))
        assertEquals(task.copy(date = "2027-01-01", subtasks = listOf(pending)), move.postponed)
        assertEquals(task, move.undo(move.postponed))
    }

    @Test fun overdueTaskWithoutStepsMovesToTomorrow() {
        val overdue = task.copy(date = "2026-12-01", time = null, endTime = null, subtasks = emptyList())
        val move = requireNotNull(TaskPostponement.create(overdue, today))
        assertEquals(overdue.copy(date = "2027-01-01"), move.postponed)
    }

    @Test fun taskCanBeMovedAgainFromItsNewDate() {
        val firstMove = requireNotNull(TaskPostponement.create(task, today))
        val secondMove = requireNotNull(TaskPostponement.create(firstMove.postponed, today))
        assertEquals(firstMove.postponed.copy(date = "2027-01-02"), secondMove.postponed)
        assertEquals(firstMove.postponed, secondMove.undo(secondMove.postponed))
    }

    @Test fun completedTrashedAndInvalidTasksCannotBeMoved() {
        assertNull(TaskPostponement.create(task.copy(completed = true), today))
        assertNull(TaskPostponement.create(task.copy(deletedAt = 1L), today))
        assertNull(TaskPostponement.create(task.copy(date = "invalid"), today))
    }

    @Test fun undoPreservesUnrelatedEditsAndRejectsAnEditedChecklist() {
        val move = requireNotNull(TaskPostponement.create(task, today))
        assertEquals(task.copy(note = "Nuova nota"), move.undo(move.postponed.copy(note = "Nuova nota")))
        assertNull(move.undo(move.postponed.copy(subtasks = listOf(pending.copy(done = true)))))
        assertNull(move.undo(move.postponed.copy(date = "2027-01-02")))
    }
}
