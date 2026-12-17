package com.example.taskorganizer

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import java.util.Locale

internal enum class ActivityGroup(val title: Int, val icon: Int) {
    LATE(R.string.act_late, R.drawable.act_late),
    TODAY(R.string.act_today, R.drawable.act_sun),
    TOMORROW(R.string.act_tomorrow, R.drawable.act_sunrise),
    WEEK(R.string.act_week, R.drawable.ic_nav_calendar),
    LATER(R.string.act_later, R.drawable.ic_arrow_right),
    DONE(R.string.activities_status_done, R.drawable.ic_nav_activities)
}

internal enum class ActivityStatus(val title: Int) {
    ALL(R.string.activities_status_all), DONE(R.string.activities_status_done), TODO(R.string.activities_status_todo)
}

internal enum class ActivityPeriod(val title: Int) {
    ALL(R.string.act_always), TODAY(R.string.act_today), TOMORROW(R.string.act_tomorrow),
    WEEK(R.string.act_week), RANGE(R.string.act_range), MONTH(R.string.activities_filter_month)
}

internal enum class ActivityOrder(val title: Int) {
    DATE(R.string.act_date), PRIORITY(R.string.act_priority), NAME(R.string.act_name)
}

internal val activityPriorities = listOf("Alta", "Media", "Bassa")

internal data class ActivityFilters(
    val status: ActivityStatus = ActivityStatus.ALL,
    val period: ActivityPeriod = ActivityPeriod.ALL,
    val category: String = "",
    val priority: String = "",
    val alerts: Boolean = false,
    val order: ActivityOrder = ActivityOrder.DATE,
    val start: String = "",
    val end: String = "",
    val month: String = ""
) {
    val valid: Boolean get() = when (period) {
        ActivityPeriod.RANGE -> start.isNotBlank() && end.isNotBlank() && start <= end
        ActivityPeriod.MONTH -> month.isNotBlank()
        else -> true
    }
}

internal data class ActivityEntry(val task: OrganizerTask, val fields: List<String>, val group: ActivityGroup)

internal fun groupActivity(task: OrganizerTask, today: LocalDate): ActivityGroup {
    if (task.completed) return ActivityGroup.DONE
    val date = runCatching { LocalDate.parse(task.date) }.getOrNull() ?: return ActivityGroup.LATER
    return when {
        date < today -> ActivityGroup.LATE
        date == today -> ActivityGroup.TODAY
        date == today.plusDays(1) -> ActivityGroup.TOMORROW
        date <= today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY)) -> ActivityGroup.WEEK
        else -> ActivityGroup.LATER
    }
}

internal fun activityMatches(filters: ActivityFilters, today: LocalDate, query: String): (ActivityEntry) -> Boolean {
    val words = searchWords(query)
    val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val first = monday.toString()
    val last = monday.plusDays(6).toString()
    val now = today.toString()
    val tomorrow = today.plusDays(1).toString()
    return { entry ->
        val task = entry.task
        (filters.category.isBlank() || task.category == filters.category) &&
            (filters.priority.isBlank() || task.priority == filters.priority) &&
            (!filters.alerts || task.reminderEnabled && task.time != null) &&
            (filters.status == ActivityStatus.ALL || task.completed == (filters.status == ActivityStatus.DONE)) &&
            when (filters.period) {
                ActivityPeriod.ALL -> true
                ActivityPeriod.TODAY -> task.date == now
                ActivityPeriod.TOMORROW -> task.date == tomorrow
                ActivityPeriod.WEEK -> task.date in first..last
                ActivityPeriod.RANGE -> task.date in filters.start..filters.end
                ActivityPeriod.MONTH -> task.date.startsWith(filters.month)
            } && taskMatchesWords(entry.fields, words)
    }
}

internal fun activityOrder(order: ActivityOrder, locale: Locale): Comparator<OrganizerTask> {
    val date = compareBy<OrganizerTask> { it.date }.thenBy { it.time ?: "99:99" }
    return when (order) {
        ActivityOrder.DATE -> Comparator { a, b -> if (a.completed && b.completed) date.compare(b, a) else date.compare(a, b) }
        ActivityOrder.PRIORITY -> compareBy<OrganizerTask> { activityPriorities.indexOf(it.priority) }.then(date)
        ActivityOrder.NAME -> {
            val collator = java.text.Collator.getInstance(locale)
            Comparator<OrganizerTask> { a, b -> collator.compare(a.title, b.title) }.then(date)
        }
    }
}
