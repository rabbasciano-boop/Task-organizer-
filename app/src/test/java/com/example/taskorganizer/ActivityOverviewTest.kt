package com.example.taskorganizer

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class ActivityOverviewTest {
    private val today = LocalDate.parse("2026-12-17")
    private fun task(id: String, date: String = "2026-12-17") = OrganizerTask(id = id, title = id, date = date)

    @Test fun groupingCoversDaysAndCompleted() {
        assertEquals(ActivityGroup.LATE, groupActivity(task("a", "2026-12-16"), today))
        assertEquals(ActivityGroup.TODAY, groupActivity(task("a"), today))
        assertEquals(ActivityGroup.TOMORROW, groupActivity(task("a", "2026-12-18"), today))
        assertEquals(ActivityGroup.WEEK, groupActivity(task("a", "2026-12-19"), today))
        assertEquals(ActivityGroup.LATER, groupActivity(task("a", "2026-12-21"), today))
        assertEquals(ActivityGroup.DONE, groupActivity(task("a").copy(completed = true), today))
    }

    @Test fun bulkTrashAndUndoPreserveOtherChanges() {
        val a = task("a")
        val b = task("b")
        val original = TaskArchive(tasks = listOf(a, b))
        val trashed = original.applyActivityBatch(ActivityBatch.Trash(setOf("a")), today)!!
        assertEquals(listOf("b"), trashed.tasks.map { it.id })
        assertEquals(listOf("a"), trashed.deletedTasks.map { it.id })
        val delta = ActivityDelta.between(original, trashed)
        val changed = trashed.copy(tasks = listOf(b.copy(title = "new")))
        val restored = delta.undo(changed)!!
        assertEquals("new", restored.tasks.first { it.id == "b" }.title)
        assertTrue(restored.tasks.any { it.id == "a" })
        assertTrue(restored.deletedTasks.isEmpty())
        assertNull(delta.undo(trashed.copy(deletedTasks = listOf(trashed.deletedTasks.first().copy(title = "edited")))))
    }

    @Test fun undoingARecurringCompletionCancelsTheRemovedOccurrenceReminders() {
        val original = TaskArchive(tasks = listOf(task("a").copy(recurrence = "daily")))
        val completed = original.applyActivityBatch(ActivityBatch.Complete(setOf("a")), today)!!
        val generated = completed.tasks.first { it.id != "a" }.id
        val done = ActivityDelta.between(original, completed)
        assertEquals(ReminderChange.SCHEDULE, done.reminderChange(generated))
        val undone = ActivityDelta.between(completed, done.undo(completed)!!)
        assertEquals(ReminderChange.CANCEL, undone.reminderChange(generated))
        assertEquals(ReminderChange.SCHEDULE, undone.reminderChange("a"))
    }

    @Test fun aCategoryMoveLeavesRemindersAlone() {
        val original = TaskArchive(tasks = listOf(task("a")))
        val moved = original.applyActivityBatch(ActivityBatch.Move(setOf("a"), "Lavoro"), today)!!
        assertEquals(ReminderChange.NONE, ActivityDelta.between(original, moved).reminderChange("a"))
    }
}
