package com.example.taskorganizer

import java.time.LocalDate

internal sealed interface ActivityBatch {
    data class Complete(val ids: Set<String>) : ActivityBatch
    data class Move(val ids: Set<String>, val category: String) : ActivityBatch
    data class Trash(val ids: Set<String>) : ActivityBatch
    data class Toggle(val id: String) : ActivityBatch
    data class Undo(val delta: ActivityDelta) : ActivityBatch
}

internal enum class ReminderChange { NONE, SCHEDULE, CANCEL }

// Keep just the rows touched by one transaction, including generated occurrences.
// A stale undo must not overwrite edits made after the operation.
internal class ActivityDelta private constructor(
    val before: Map<String, OrganizerTask>, val after: Map<String, OrganizerTask>
) {
    val ids = before.keys + after.keys

    fun reminderChange(id: String): ReminderChange {
        val old = before[id]
        val new = after[id]
        // A category change must not reset an already snoozed notification.
        return when {
            old?.completed == new?.completed && old?.deletedAt == new?.deletedAt -> ReminderChange.NONE
            // Undo drops a generated occurrence altogether, so nothing is left to reschedule from.
            new == null -> ReminderChange.CANCEL
            else -> ReminderChange.SCHEDULE
        }
    }

    fun undo(current: TaskArchive): TaskArchive? {
        val existing = (current.tasks + current.deletedTasks).filter { it.id in ids }.associateBy { it.id }
        if (existing != after) return null
        fun restore(rows: List<OrganizerTask>, deleted: Boolean): List<OrganizerTask> {
            val originals = before.filterValues { (it.deletedAt != 0L) == deleted }
            val retained = rows.mapNotNull { if (it.id in ids) originals[it.id] else it }
            val present = retained.mapTo(hashSetOf()) { it.id }
            return retained + originals.values.filterNot { it.id in present }
        }
        return current.copy(tasks = restore(current.tasks, false), deletedTasks = restore(current.deletedTasks, true))
    }

    companion object {
        fun between(old: TaskArchive, new: TaskArchive): ActivityDelta {
            val a = (old.tasks + old.deletedTasks).associateBy { it.id }
            val b = (new.tasks + new.deletedTasks).associateBy { it.id }
            return ActivityDelta(a.filterValues { b[it.id] != it }, b.filterValues { a[it.id] != it })
        }
    }
}

internal fun TaskArchive.applyActivityBatch(action: ActivityBatch, today: LocalDate = LocalDate.now()): TaskArchive? =
    when (action) {
        is ActivityBatch.Toggle -> RecurrenceTiming.toggleTask(this, action.id, today)
        is ActivityBatch.Undo -> action.delta.undo(this)
        is ActivityBatch.Trash -> {
            val now = System.currentTimeMillis()
            val (removed, retained) = tasks.partition { it.id in action.ids }
            copy(tasks = retained, deletedTasks = deletedTasks + removed.map { it.copy(deletedAt = now) })
        }
        is ActivityBatch.Move -> copy(tasks = tasks.map { task ->
            if (task.id !in action.ids || task.category == action.category) task
            else task.copy(category = action.category, categoryIcon = customCategoryIcons[action.category],
                examStatus = if (action.category == "Esami") "Da prenotare" else null)
        })
        is ActivityBatch.Complete -> {
            // Complete ordinary rows in one pass. Recurrences also have to generate the next occurrence.
            val plain = copy(tasks = tasks.map {
                if (it.id in action.ids && !it.completed && it.recurrence == "none") it.copy(completed = true) else it
            })
            tasks.filter { it.id in action.ids && !it.completed && it.recurrence != "none" }.fold(plain) { archive, task ->
                val row = archive.tasks.find { it.id == task.id && !it.completed }
                if (row == null) archive else RecurrenceTiming.updateTask(archive, row.copy(completed = true), today)
            }
        }
    }
