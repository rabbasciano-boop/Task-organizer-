package com.example.taskorganizer

import androidx.test.platform.app.InstrumentationRegistry
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Test

class WorkAbsenceStorageTest {
    @Test fun encryptedArchiveAndBackupKeepAbsencesSeparateFromShifts() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val profile = "absence_test_" + UUID.randomUUID().toString().replace("-", "")
        val store = EncryptedTaskStore(context, profileId = profile)
        val password = "Frase di prova per il backup".toCharArray()
        val day = LocalDate.of(2026, 12, 14)
        val shift = WorkLogEntry(date = day.toString(), startTime = "09:00", endTime = "13:00")
        val original = TaskArchive(workLogEntries = listOf(shift))
        val absences = listOf(
            WorkAbsence(WorkAbsenceKind.HOLIDAY, day.plusDays(2), day.plusDays(4)),
            WorkAbsence(WorkAbsenceKind.LEAVE, day, fromTime = LocalTime.of(14, 30), toTime = LocalTime.of(16, 0), notes = "Nota di prova")
        )
        try {
            store.replaceArchive(original)
            assertEquals(emptyList<WorkAbsence>(), store.load().workAbsences)
            val updated = store.update { it.copy(workAbsences = absences) }
            assertEquals(original.copy(workAbsences = absences), updated)
            assertEquals(updated, store.load())
            val backup = store.exportPasswordProtectedBackup(password)
            assertEquals(updated, store.decodePasswordProtectedBackup(backup, password))
        } finally {
            password.fill('\u0000')
            store.clearAll()
        }
    }
}
