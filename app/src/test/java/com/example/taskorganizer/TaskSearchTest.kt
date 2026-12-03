package com.example.taskorganizer

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskSearchTest {
    private val task = OrganizerTask(title = "Visita in Città", date = "2026-11-28", note = "Portare gli esami", category = "Salute")

    @Test fun ignoresAccentsAndCapitalization() {
        assertTrue(taskMatchesQuery(task, "CITTA"))
        assertTrue(taskMatchesQuery(task, "visiTa"))
    }

    @Test fun matchesNoteAndCategory() {
        assertTrue(taskMatchesQuery(task, "esami"))
        assertTrue(taskMatchesQuery(task, "salute"))
    }

    @Test fun allWordsMustMatchAcrossFields() {
        assertTrue(taskMatchesQuery(task, "  città   ESAMI  salute "))
        assertFalse(taskMatchesQuery(task, "citta dentista"))
    }

    @Test fun blankQueryMatchesAll() {
        assertTrue(taskMatchesQuery(task, ""))
        assertTrue(taskMatchesQuery(task, "  \t "))
    }

    @Test fun missingTextDoesNotMatch() {
        assertFalse(taskMatchesQuery(task, "inesistente"))
    }

    @Test fun searchesDisplayedAndStoredCategoryWithoutChangingTheTask() {
        val work = OrganizerTask(title = "Project review", date = "2026-11-28", category = "Lavoro")
        assertTrue(taskMatchesQuery(work, "work", "Work"))
        assertTrue(taskMatchesQuery(work, "LAVORO", "Work"))
        assertTrue(taskMatchesQuery(work, "project work", "Work"))
        assertFalse(taskMatchesQuery(work, "study", "Work"))
        assertTrue(work.category == "Lavoro")
        val birthday = OrganizerTask(title = "Party", date = "2026-11-28", category = "Compleanni")
        assertTrue(taskMatchesQuery(birthday, "birthday", "Birthday"))
        assertTrue(taskMatchesQuery(birthday, "compleanni", "Birthday"))
    }

    @Test fun indexedSearchMatchesOriginalForAllFields() {
        val work = OrganizerTask(title = "Città", note = "Rapporto mensile", date = "2026-11-28", category = "Lavoro")
        val fields = searchableTaskFields(work, "Work")
        for (query in listOf("", "citta", "work", "LAVORO", "rapporto city", "mensile work", "  CITTA   lavoro ")) {
            assertTrue(taskMatchesQuery(work, query, "Work") == taskMatchesWords(fields, searchWords(query)))
        }
    }
}
