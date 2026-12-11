package com.example.taskorganizer

import java.time.LocalDate
import java.time.format.DateTimeParseException

internal data class TaskPostponement(val original: OrganizerTask, val postponed: OrganizerTask) {
    fun undo(current: OrganizerTask): OrganizerTask? {
        if (current.id != postponed.id || current.completed || current.deletedAt != 0L ||
            current.date != postponed.date || current.subtasks != postponed.subtasks
        ) return null
        return current.copy(date = original.date, subtasks = original.subtasks)
    }

    companion object {
        fun canPostpone(task: OrganizerTask): Boolean = dateToPostpone(task) != null

        private fun dateToPostpone(task: OrganizerTask): LocalDate? {
            if (task.completed || task.deletedAt != 0L) return null
            return try {
                LocalDate.parse(task.date).takeUnless { it == LocalDate.MAX }
            } catch (_: DateTimeParseException) {
                null
            }
        }

        fun create(task: OrganizerTask, today: LocalDate): TaskPostponement? {
            val date = dateToPostpone(task) ?: return null
            val postponed = task.copy(
                date = maxOf(date, today).plusDays(1).toString(),
                subtasks = task.subtasks.filterNot { it.done }
            )
            return TaskPostponement(task, postponed)
        }
    }
}

internal enum class TaskDateChangeResult {
    SAVED, SAVED_WITHOUT_REMINDER, FAILED
}
