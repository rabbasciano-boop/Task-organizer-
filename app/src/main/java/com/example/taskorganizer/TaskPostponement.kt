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
        fun canPostpone(task: OrganizerTask, today: LocalDate): Boolean {
            if (task.completed || task.deletedAt != 0L) return false
            return try {
                !LocalDate.parse(task.date).isAfter(today)
            } catch (_: DateTimeParseException) {
                false
            }
        }

        fun create(task: OrganizerTask, today: LocalDate): TaskPostponement? {
            if (!canPostpone(task, today)) return null
            val postponed = task.copy(
                date = today.plusDays(1).toString(),
                subtasks = task.subtasks.filterNot { it.done }
            )
            return TaskPostponement(task, postponed)
        }
    }
}

internal enum class TaskDateChangeResult {
    SAVED, SAVED_WITHOUT_REMINDER, FAILED
}
