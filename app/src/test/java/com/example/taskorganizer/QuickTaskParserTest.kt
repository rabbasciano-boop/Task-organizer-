package com.example.taskorganizer

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class QuickTaskParserTest {
    @Test fun invalidNamedDateDoesNotBlockRelativeDateOrBecomeAnotherDay() {
        val now = LocalDateTime.of(2026, 11, 28, 12, 0)
        val relative = parseQuickTask("pagare 31 febbraio domani", now)
        assertEquals(LocalDate.of(2026, 11, 29), relative.date)
        assertEquals("pagare 31 febbraio", relative.title)
        val invalid = parseQuickTask("pagare il 31 febbraio", now)
        assertEquals(now.toLocalDate(), invalid.date)
        assertEquals("pagare il 31 febbraio", invalid.title)
    }
    private val now = LocalDateTime.of(2026, 11, 28, 14, 15)

    @Test fun recognizesItalianNamedMonthsWithOrWithoutArticle() {
        for (text in listOf("Dentista 19 dicembre", "Dentista il 19 dicembre", "Dentista 19 DICEMBRE")) {
            val draft = parseQuickTask(text, now)
            assertEquals(text, "Dentista", draft.title)
            assertEquals(text, LocalDate.of(2026, 12, 19), draft.date)
        }
        val timed = parseQuickTask("Dentista 19 dicembre alle 18", now)
        assertEquals("Dentista", timed.title)
        assertEquals(LocalDate.of(2026, 12, 19), timed.date)
        assertEquals(LocalTime.of(18, 0), timed.time)
        assertEquals(LocalDate.of(2027, 1, 4), parseQuickTask("Visita 4 gennaio", now).date)
        assertEquals(LocalDate.of(2028, 2, 29), parseQuickTask("Visita 29 febbraio", now).date)
        assertEquals(LocalDate.of(2025, 12, 19), parseQuickTask("Visita il 19 dicembre 2025", now).date)
        assertEquals(LocalDate.of(2026, 12, 19), parseQuickTask("Dentista 19 dicembre", now, Locale.UK).date)
        val invalid = parseQuickTask("Visita il 31 febbraio", now)
        assertEquals("Visita il 31 febbraio", invalid.title)
        assertEquals(now.toLocalDate(), invalid.date)
    }

    @Test fun parsesEnglishDatesAndTimesWithoutChangingItalianParsing() {
        data class Case(val text: String, val title: String, val date: String, val time: String?)
        val cases = listOf(
            Case("Dentist tomorrow at 6pm", "Dentist", "2026-11-29", "18:00"),
            Case("Meeting day after tomorrow at 6 am", "Meeting", "2026-11-30", "06:00"),
            Case("Call in 3 days at 18:30", "Call", "2026-12-01", "18:30"),
            Case("Study Monday 9:30", "Study", "2026-11-30", "09:30"),
            Case("Dinner today at 12am", "Dinner", "2026-11-28", "00:00"),
            Case("Lunch tomorrow at 12 pm", "Lunch", "2026-11-29", "12:00"),
            Case("Appointment 15/12/2026 at 6pm", "Appointment", "2026-12-15", "18:00")
        )
        for (case in cases) {
            val actual = parseQuickTask(case.text, now, Locale.US)
            assertEquals(case.text, case.title, actual.title)
            assertEquals(case.text, LocalDate.parse(case.date), actual.date)
            assertEquals(case.text, case.time?.let(LocalTime::parse), actual.time)
            org.junit.Assert.assertFalse(case.text, actual.ambiguousHour)
        }
        assertEquals(LocalDate.of(2026, 12, 15), parseQuickTask("Appointment 15/12/2026", now, Locale.UK).date)
        assertEquals(LocalDate.of(2026, 12, 3), parseQuickTask("Appointment 03/12/2026", now, Locale.US).date)
        org.junit.Assert.assertTrue(parseQuickTask("Dentist tomorrow at 6", now, Locale.UK).ambiguousHour)
        assertEquals("Visit at 25:99", parseQuickTask("Visit at 25:99", now, Locale.UK).title)
    }

    @Test fun englishSupportsTimeOfDayItalianPhrasesAndKeepsStreetAddresses() {
        assertEquals(LocalTime.of(20, 0), parseQuickTask("Dinner tonight", now, Locale.UK).time)
        assertEquals(LocalTime.of(20, 0), parseQuickTask("Dinner this evening", now, Locale.UK).time)
        val morning = parseQuickTask("Call this morning", LocalDateTime.of(2026, 11, 28, 8, 0), Locale.UK)
        assertEquals(LocalTime.of(9, 0), morning.time)
        val italian = parseQuickTask("Dentista domani alle 18", now, Locale.UK)
        assertEquals(LocalDate.of(2026, 11, 29), italian.date)
        assertEquals(LocalTime.of(18, 0), italian.time)
        val address = parseQuickTask("Meet at 5 Main Street", now, Locale.UK)
        assertEquals("Meet at 5 Main Street", address.title)
        assertEquals(null, address.time)
        val named = parseQuickTask("Meet Mar tomorrow at 6pm", now, Locale.UK)
        assertEquals("Meet Mar", named.title)
        assertEquals(LocalTime.of(18, 0), named.time)
    }

    @Test fun recognizesEveryEnglishWeekdayAndExplicitMeridiem() {
        val weekdayCases = listOf(
            "Monday" to "2026-11-30", "Tue" to "2026-12-01",
            "Wednesday" to "2026-12-02", "Thu" to "2026-12-03",
            "Friday" to "2026-12-04", "Sat" to "2026-12-05",
            "Sunday" to "2026-11-29"
        )
        for ((day, expected) in weekdayCases) {
            val draft = parseQuickTask("$day meeting", now, Locale.UK)
            assertEquals(day, LocalDate.parse(expected), draft.date)
            assertEquals(day, "meeting", draft.title)
        }
        val morning = parseQuickTask("Coffee tomorrow 6 am", now, Locale.UK)
        assertEquals(LocalTime.of(6, 0), morning.time)
        org.junit.Assert.assertFalse(morning.ambiguousHour)
        val afternoon = parseQuickTask("Coffee tomorrow 6 pm", now, Locale.UK)
        assertEquals(LocalTime.of(18, 0), afternoon.time)
        org.junit.Assert.assertFalse(afternoon.ambiguousHour)
        assertEquals(LocalDate.of(2026, 11, 29), parseQuickTask("Call in 1 day", now, Locale.UK).date)
    }

    @Test fun parsesItalianDatesAndTimes() {
        data class Case(val text: String, val title: String, val date: String, val time: String? = null)
        val cases = listOf(
            Case("Dentista domani alle 18", "Dentista", "2026-11-29", "18:00"),
            Case("Spesa oggi", "Spesa", "2026-11-28"),
            Case("Lezione dopodomani ore 09:30", "Lezione", "2026-11-30", "09:30"),
            Case("Visita tra 3 giorni alle 18.30", "Visita", "2026-12-01", "18:30"),
            Case("Riunione lunedì h 9", "Riunione", "2026-11-30", "09:00"),
            Case("Riunione lun 9:30", "Riunione", "2026-11-30", "09:30"),
            Case("Compito mar", "Compito", "2026-12-01"),
            Case("Compito mercoledì", "Compito", "2026-12-02"),
            Case("Compito gio", "Compito", "2026-12-03"),
            Case("Compito ven", "Compito", "2026-12-04"),
            Case("Compito sabato", "Compito", "2026-12-05"),
            Case("Compito dom", "Compito", "2026-11-29"),
            Case("Palestra il 15", "Palestra", "2026-12-15"),
            Case("Visita 15/12", "Visita", "2026-12-15"),
            Case("Visita 15/12/2026", "Visita", "2026-12-15"),
            Case("Festa 15/01", "Festa", "2027-01-15"),
            Case("Richiamo 29/02", "Richiamo", "2028-02-29"),
            Case("Pratica 29/02/2024", "Pratica", "2024-02-29"),
            Case("Cinema stasera", "Cinema", "2026-11-28", "20:00"),
            Case("Visita alle 10", "Visita", "2026-11-29", "10:00"),
            Case("Visita 23:59", "Visita", "2026-11-28", "23:59"),
            Case("Visita alle 00:00", "Visita", "2026-11-29", "00:00"),
            Case("Visita domani ore 18", "Visita", "2026-11-29", "18:00"),
            Case("Comprare latte", "Comprare latte", "2026-11-28"),
            Case("Compleanno 31/02", "Compleanno 31/02", "2026-11-28"),
            Case("Prova alle 25:99", "Prova alle 25:99", "2026-11-28"),
            Case("Dose 18", "Dose 18", "2026-11-28"),
            Case("Importo 18.30", "Importo 18.30", "2026-11-28"),
            Case("Appuntamento stamattina", "Appuntamento stamattina", "2026-11-28"),
            Case("domani", "domani", "2026-11-29"),
            Case("Chiama domani Rossi", "Chiama Rossi", "2026-11-29")
        )
        for (case in cases) {
            val actual = parseQuickTask(case.text, now)
            assertEquals(case.text, case.title, actual.title)
            assertEquals(case.text, LocalDate.parse(case.date), actual.date)
            assertEquals(case.text, case.time?.let(LocalTime::parse), actual.time)
        }
    }

    @Test fun recognizesMorningBeforeNineAndHandlesYearEnd() {
        val morning = parseQuickTask("Visita stamattina", LocalDateTime.of(2026, 11, 28, 8, 0))
        assertEquals(LocalTime.of(9, 0), morning.time)
        val next = parseQuickTask("Festa domani alle 00:00", LocalDateTime.of(2026, 12, 31, 23, 59))
        assertEquals(LocalDate.of(2027, 1, 1), next.date)
        assertEquals(LocalTime.MIDNIGHT, next.time)
    }

    @Test fun preservesNamesAndRecognizesPunctuation() {
        val name = parseQuickTask("Chiamare Mar", now)
        assertEquals("Chiamare Mar", name.title)
        assertEquals(now.toLocalDate(), name.date)
        assertEquals("Chiamare Mar", parseQuickTask("Chiamare Mar domani alle 18", now).title)
        val dot = parseQuickTask("Visita domani alle 9.", now)
        assertEquals("Visita.", dot.title)
        assertEquals(LocalTime.of(9, 0), dot.time)
        val comma = parseQuickTask("Visita domani alle 9,30", now)
        assertEquals("Visita", comma.title)
        assertEquals(LocalTime.of(9, 30), comma.time)
        val invalid = parseQuickTask("Visita domani alle 9,3", now)
        assertEquals("Visita alle 9,3", invalid.title)
        assertEquals(null, invalid.time)
    }

    @Test fun recognizesCapitalizedAbbreviationsAtStart() {
        val gym = parseQuickTask("  Gio palestra", now)
        assertEquals("palestra", gym.title)
        assertEquals(LocalDate.of(2026, 12, 3), gym.date)
        val dinner = parseQuickTask("Ven alle 18 cena", now)
        assertEquals("cena", dinner.title)
        assertEquals(LocalDate.of(2026, 12, 4), dinner.date)
        assertEquals(LocalTime.of(18, 0), dinner.time)
        assertEquals("Chiamare Mar", parseQuickTask("Chiamare Mar domani alle 9", now).title)
    }

    @Test fun identifiesAmbiguousAndPastTimes() {
        val ambiguous = parseQuickTask("Visita domani alle 6", now)
        assertEquals(LocalTime.of(6, 0), ambiguous.time)
        org.junit.Assert.assertTrue(ambiguous.ambiguousHour)
        val explicit = parseQuickTask("Visita oggi alle 9", now)
        org.junit.Assert.assertTrue(explicit.isPast(now))
        val withoutDate = parseQuickTask("Visita alle 9", now)
        org.junit.Assert.assertFalse(withoutDate.isPast(now))
    }

    @Test
    fun commonFractionFollowedByATimeIsADate() {
        val cases = listOf(
            "Dentista 1/2 alle 15" to "2027-02-01",
            "Visita 3/4 alle ore 10" to "2027-04-03",
            "Riunione 1/4 h 9" to "2027-04-01"
        )
        for ((text, date) in cases) assertEquals(text, LocalDate.parse(date), parseQuickTask(text, now).date)
        assertEquals(LocalDate.of(2027, 2, 1), parseQuickTask("Dentist 1/2 at 5pm", now, Locale.UK).date)
        // Half an hour, not 1 February: the marker has no number after it.
        assertEquals(now.toLocalDate(), parseQuickTask("Correre 1/2 h", now).date)
        assertEquals(now.toLocalDate(), parseQuickTask("Studiare 1/2 ore", now).date)
    }

    @Test
    fun fractionsStayInTheTitleWhileSingleDigitDatesStillParse() {
        data class Case(val text: String, val title: String, val date: String?)
        val cases = listOf(
            Case("Comprare 1/2 litro di latte", "Comprare 1/2 litro di latte", null),
            Case("Pane 3/4 di kg", "Pane 3/4 di kg", null),
            Case("Latte 1/2", "Latte 1/2", null),
            Case("Comprare 1/2 litro di latte il 3/5", "Comprare 1/2 litro di latte il", "2027-05-03"),
            Case("Riso 2/3 di tazza", "Riso 2/3 di tazza", null),
            Case("Dentista 2/3", "Dentista", "2027-03-02"),
            Case("Dentista 2/3 alle 15", "Dentista", "2027-03-02"),
            Case("Visita 1/2/2027", "Visita", "2027-02-01"),
            Case("Visita 01/02", "Visita", "2027-02-01")
        )
        for (case in cases) {
            val draft = parseQuickTask(case.text, now)
            assertEquals(case.text, case.title, draft.title)
            assertEquals(case.text, case.date?.let(LocalDate::parse) ?: now.toLocalDate(), draft.date)
        }
        val english = parseQuickTask("Buy 1/2 litre of milk", now, Locale.UK)
        assertEquals("Buy 1/2 litre of milk", english.title)
        assertEquals(now.toLocalDate(), english.date)
        assertEquals(LocalDate.of(2027, 5, 3), parseQuickTask("Buy 1/2 litre of milk 3/5", now, Locale.UK).date)
        assertEquals(LocalDate.of(2027, 3, 2), parseQuickTask("Dentist 2/3 at 5pm", now, Locale.UK).date)
    }

    @Test
    fun englishShortDaysThatAreAlsoWordsStayInTheTitle() {
        for (text in listOf("Buy sun cream", "Fix the sat nav", "Plan who to wed")) {
            val draft = parseQuickTask(text, now, Locale.UK)
            assertEquals(text, draft.title)
            assertEquals(text, now.toLocalDate(), draft.date)
        }
    }
}
