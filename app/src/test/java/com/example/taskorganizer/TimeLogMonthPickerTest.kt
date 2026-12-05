package com.example.taskorganizer

import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TimeLogMonthPickerTest {
    @Test
    fun showsOnlyMonthsWithValidEntriesInReverseChronologicalOrder() {
        val entries = listOf(
            entry("2025-11-10"),
            entry("2026-10-12").copy(startTime = "invalid"),
            entry("2026-11-30"),
            entry("2026-12-01"),
            entry("2026-11-05"),
            entry("2026-02-31")
        )
        val months = workEntriesByMonth(entries)
        assertEquals(
            listOf(YearMonth.of(2026, 12), YearMonth.of(2026, 11), YearMonth.of(2025, 11)),
            months.keys.toList()
        )
    }

    @Test
    fun changingYearKeepsTheSameMonthWhenAvailableAndFallsBackToTheLatestMonthOtherwise() {
        val november = YearMonth.of(2025, 11)
        val december = YearMonth.of(2025, 12)
        val available = listOf(december, november)
        assertEquals(november, selectWorkMonth(available, november))
        assertEquals(december, selectWorkMonth(available, YearMonth.of(2025, 10)))
        assertNull(selectWorkMonth(emptyList(), november))
    }

    @Test
    fun exportingNovemberFromDecemberIncludesOnlyTheSelectedYearAndMonth() {
        val november = YearMonth.of(2026, 11)
        val groups = workEntriesByMonth(
            listOf(entry("2026-12-01"), entry("2026-11-25"), entry("2025-11-25"), entry("2026-11-08"))
        )
        val selected = selectWorkMonth(groups.keys, november)
        val csv = workCsv(groups.getValue(checkNotNull(selected)), rateCents = 700, header = "Data")
        assertEquals(
            listOf("2026-11-08", "2026-11-25"),
            csv.lineSequence().drop(1).filter(String::isNotBlank).map { it.substringBefore(';') }.toList()
        )
    }

    private fun entry(date: String) = WorkLogEntry(date = date, startTime = "09:00", endTime = "13:00")
}
