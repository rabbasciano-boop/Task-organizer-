package com.example.taskorganizer

import java.time.LocalDate
import java.time.format.DateTimeParseException
import java.util.UUID

internal data class TaskPostponement(val postponedCopy: OrganizerTask) {
    fun addCopyTo(archive: TaskArchive): TaskArchive? {
        val copyId = postponedCopy.id
        if (archive.tasks.any { it.id == copyId } || archive.deletedTasks.any { it.id == copyId }) return null
        return archive.copy(tasks = archive.tasks + postponedCopy)
    }

    fun undo(archive: TaskArchive): TaskArchive? {
        if (postponedCopy !in archive.tasks) return null
        return archive.copy(tasks = archive.tasks.filterNot { it.id == postponedCopy.id })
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
            val destination = maxOf(date, today).plusDays(1).toString()
            // The same source and destination identify one copy, even if the request is retried.
            val copyId = UUID.nameUUIDFromBytes("task-postponement:${task.id}:$destination".toByteArray(Charsets.UTF_8))
            val postponedCopy = task.copy(
                reminderDeferredTime = null,
                id = copyId.toString(),
                date = destination,
                createdAt = System.currentTimeMillis(),
                recurrence = "none",
                seriesId = null,
                recurrenceAnchorDate = null,
                subtasks = task.subtasks.filterNot { it.done }.map { Subtask(title = it.title) }
            )
            return TaskPostponement(postponedCopy)
        }
    }
}

internal enum class TaskPostponementResult {
    SUCCESS, REMINDER_ERROR, ALREADY_COPIED, FAILED
}
