package com.example.taskorganizer

import androidx.test.core.app.ApplicationProvider
import android.content.Context
import android.content.res.Configuration
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class ReminderTextResourcesTest {
    @Test fun italianReminderTextKeepsExistingWording() {
        val app = ApplicationProvider.getApplicationContext<Context>()
        val configuration = Configuration(app.resources.configuration).apply { setLocale(Locale.ITALIAN) }
        val text = AndroidReminderText(app.createConfigurationContext(configuration))
        assertEquals("Ora", text.now())
        assertEquals("Tra 1 giorno", text.days(1))
        assertEquals("Tra 2 giorni", text.days(2))
        assertEquals("Tra 10 min", text.minutes(10))
        assertEquals("Tra 1 ora", text.hours(1))
        assertEquals("Tra 2 ore", text.hours(2))
        assertEquals("Tra 1 h e 5 min", text.hoursMinutes(1, 5))
        assertEquals("Manca un giorno a: Visita", text.tomorrow("Visita"))
        assertEquals("È il momento di: Visita", text.due("Visita"))
        assertEquals("Promemoria: Visita", text.late("Visita"))
        assertEquals(
            "Data;Ora inizio;Ora fine;Pausa (min);Ore nette;Tariffa oraria (€);Guadagno (€);Note",
            app.createConfigurationContext(configuration).getString(R.string.timelog_csv_header)
        )
    }
}
