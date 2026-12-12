package com.example.taskorganizer

import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import org.junit.Assert.*
import org.junit.Test

class WorkAbsenceTest {
    private val firstDay = LocalDate.of(2026, 12, 31)
    private val lastDay = firstDay.plusDays(2)
    private val holiday = WorkAbsence(WorkAbsenceKind.HOLIDAY, firstDay, lastDay)
    private val permission = WorkAbsence(
        WorkAbsenceKind.LEAVE, lastDay, fromTime = LocalTime.of(14, 0), toTime = LocalTime.of(15, 30)
    )

    @Test fun daysAreInclusiveAndCountOnlyWithinSelectedPeriod() {
        assertTrue(holiday.isValid())
        assertEquals(3L, holiday.daysIn(firstDay..lastDay))
        assertEquals(1L, holiday.daysIn(YearMonth.of(2026, 12).workLogDateRange()))
        assertEquals(2L, holiday.daysIn(YearMonth.of(2027, 1).workLogDateRange()))
        assertEquals(0L, holiday.daysIn(YearMonth.of(2027, 2).workLogDateRange()))
    }

    @Test fun rangeMakesBothMonthsAvailableEvenWithoutShifts() {
        assertEquals(setOf(YearMonth.of(2026, 12), YearMonth.of(2027, 1)), workAbsenceMonths(listOf(holiday)))
        assertTrue(permission.overlaps(workLogWeek(firstDay)))
        assertFalse(permission.overlaps(YearMonth.of(2026, 12).workLogDateRange()))
    }

    @Test fun hourlyPermissionsAreSeparateFromWholeDays() {
        assertTrue(permission.isValid())
        assertEquals(90, permission.minutes)
        assertEquals(0L, permission.daysIn(firstDay..lastDay))
        assertFalse(permission.copy(toTime = null).isValid())
        assertFalse(permission.copy(toTime = LocalTime.of(13, 30)).isValid())
        assertFalse(permission.copy(firstDay = firstDay).isValid())
        assertFalse(holiday.copy(lastDay = firstDay.minusDays(1)).isValid())
    }
}
