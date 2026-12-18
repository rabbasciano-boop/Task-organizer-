package com.example.taskorganizer

import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.temporal.ChronoUnit
import java.util.UUID

enum class WorkAbsenceKind(val storageKey: String) {
    HOLIDAY("holiday"), LEAVE("leave"), SICK("sick"), OTHER("other")
}

data class WorkAbsence(
    val kind: WorkAbsenceKind,
    val firstDay: LocalDate,
    val lastDay: LocalDate = firstDay,
    val fromTime: LocalTime? = null,
    val toTime: LocalTime? = null,
    val notes: String = "",
    val id: String = UUID.randomUUID().toString()
) {
    internal val isHourly: Boolean get() = fromTime != null
    internal val minutes: Int get() = if (fromTime != null && toTime != null) {
        ChronoUnit.MINUTES.between(fromTime, toTime).toInt() +
            if (toTime == LocalTime.MIDNIGHT && fromTime != toTime) 1440 else 0
    } else 0

    internal fun withinEditorLimits(today: LocalDate): Boolean =
        firstDay >= today.minusYears(5) && lastDay <= today.plusYears(5) &&
            ChronoUnit.DAYS.between(firstDay, lastDay) in 0L..365L

    internal fun isValid(): Boolean {
        if (firstDay.year !in 1..9999 || lastDay.year !in 1..9999 || lastDay < firstDay) return false
        if (fromTime == null && toTime == null) return true
        return firstDay == lastDay && fromTime != null && toTime != null && minutes > 0
    }

    internal fun overlaps(period: ClosedRange<LocalDate>): Boolean = firstDay <= period.endInclusive && lastDay >= period.start

    internal fun daysIn(period: ClosedRange<LocalDate>): Long = if (overlaps(period) && !isHourly) {
        ChronoUnit.DAYS.between(maxOf(firstDay, period.start), minOf(lastDay, period.endInclusive)) + 1
    } else 0
}

internal fun WorkAbsence.conflicts(absences: List<WorkAbsence>, entries: List<WorkLogEntry>): Boolean {
    val start = firstDay.atTime(fromTime ?: LocalTime.MIDNIGHT)
    val end = if (toTime == null || toTime == LocalTime.MIDNIGHT) lastDay.plusDays(1).atStartOfDay()
        else lastDay.atTime(toTime)
    return absences.any { other ->
        other.id != id && other.firstDay.atTime(other.fromTime ?: LocalTime.MIDNIGHT) < end &&
            (if (other.toTime == null || other.toTime == LocalTime.MIDNIGHT) other.lastDay.plusDays(1).atStartOfDay()
             else other.lastDay.atTime(other.toTime)) > start
    } || entries.any { row ->
        runCatching {
            val date = LocalDate.parse(row.date)
            val a = date.atTime(LocalTime.parse(row.startTime))
            val b = date.atTime(LocalTime.parse(row.endTime))
            a < end && (if (b < a) b.plusDays(1) else b) > start
        }.getOrDefault(false)
    }
}

internal fun workLogWeek(day: LocalDate): ClosedRange<LocalDate> {
    val monday = day.minusDays((day.dayOfWeek.value - 1).toLong())
    return monday..monday.plusDays(6)
}

internal fun YearMonth.workLogDateRange(): ClosedRange<LocalDate> = atDay(1)..atEndOfMonth()

internal fun workAbsenceMonths(absences: List<WorkAbsence>): Set<YearMonth> = buildSet {
    for (absence in absences) {
        val lastMonth = YearMonth.from(absence.lastDay)
        var month = YearMonth.from(absence.firstDay)
        // Keep legacy outliers editable without enumerating thousands of months.
        if (ChronoUnit.DAYS.between(absence.firstDay, absence.lastDay) > 365) {
            add(month)
            add(lastMonth)
            continue
        }
        while (month <= lastMonth) {
            add(month)
            month = month.plusMonths(1)
        }
    }
}
