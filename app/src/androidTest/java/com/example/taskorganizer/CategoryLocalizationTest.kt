package com.example.taskorganizer

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import androidx.test.core.app.ApplicationProvider
import java.io.File
import java.util.Locale
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertSame
import org.junit.Test

class CategoryLocalizationTest {
    @Test fun categoriesAreTranslatedOnlyForDisplay() {
        val app = ApplicationProvider.getApplicationContext<Context>()
        fun resources(locale: Locale) = app.createConfigurationContext(
            Configuration(app.resources.configuration).apply { setLocale(locale) }
        ).resources
        val task = OrganizerTask(title = "Test", date = "2026-11-30", category = "Lavoro")
        assertEquals("Lavoro", categoryLabel(resources(Locale.ITALIAN), task.category))
        assertEquals("Work", categoryLabel(resources(Locale.ENGLISH), task.category))
        assertEquals("Lavoro", task.category)
        assertEquals("Fotografia", categoryLabel(resources(Locale.ENGLISH), "Fotografia"))
        assertEquals("Study", categoryLabel(resources(Locale.ENGLISH), "Studio"))
        assertEquals("Personal", categoryLabel(resources(Locale.ENGLISH), "Personale"))
        assertEquals("Exams", categoryLabel(resources(Locale.ENGLISH), "Esami"))
        assertEquals("Birthday", categoryLabel(resources(Locale.ENGLISH), "Compleanni"))
        assertEquals("Compleanni", categoryLabel(resources(Locale.ITALIAN), "Compleanni"))
        for ((saved, query) in listOf("Lavoro" to "work", "Studio" to "study", "Personale" to "personal", "Esami" to "exams", "Compleanni" to "birthday")) {
            val item = task.copy(category = saved)
            assertTrue(taskMatchesQuery(item, query, categoryLabel(resources(Locale.ENGLISH), item.category)))
            assertEquals(saved, item.category)
        }
    }

    @Test fun archiveAndEncryptedBackupKeepTheStoredCategory() {
        val base = ApplicationProvider.getApplicationContext<Context>()
        val token = UUID.randomUUID().toString().replace("-", "")
        val directory = File(base.cacheDir, "category-test-$token")
        check(directory.mkdir())
        val isolated = object : ContextWrapper(base) {
            override fun getApplicationContext(): Context = this
            override fun getFilesDir(): File = directory
        }
        val store = EncryptedTaskStore(isolated, keyAlias = "category_test_$token")
        try {
            val task = OrganizerTask(title = "Test", date = "2026-11-30", category = "Lavoro")
            store.replaceArchive(TaskArchive(tasks = listOf(task)))
            assertEquals("Lavoro", store.load().tasks.single().category)
            val password = "test-password-lunga".toCharArray()
            val backup = store.exportPasswordProtectedBackup(password)
            assertEquals("Lavoro", store.decodePasswordProtectedBackup(backup, password).tasks.single().category)
        } finally {
            store.clearAll()
            directory.delete()
        }
    }

    @Test fun freshProfileGetsLocalizedShiftsButSavedShiftsRemainUnchanged() {
        val base = ApplicationProvider.getApplicationContext<Context>()
        val token = UUID.randomUUID().toString().replace("-", "")
        val directory = File(base.cacheDir, "shift-language-$token")
        check(directory.mkdir())
        val english = base.createConfigurationContext(Configuration(base.resources.configuration).apply { setLocale(Locale.ENGLISH) })
        val italian = base.createConfigurationContext(Configuration(base.resources.configuration).apply { setLocale(Locale.ITALIAN) })
        fun isolated(context: Context): Context = object : ContextWrapper(context) {
            override fun getApplicationContext(): Context = this
            override fun getFilesDir(): File = directory
        }
        val alias = "shift_language_$token"
        val store = EncryptedTaskStore(isolated(english), keyAlias = alias)
        try {
            val fresh = store.load()
            assertEquals(listOf("Morning", "Afternoon", "Full day"), fresh.workLogSettings.presets.map { it.name })
            store.replaceArchive(fresh)
            assertEquals(listOf("Morning", "Afternoon", "Full day"), EncryptedTaskStore(isolated(italian), keyAlias = alias).load().workLogSettings.presets.map { it.name })
            store.replaceArchive(TaskArchive())
            assertEquals(listOf("Mattina", "Pomeriggio", "Giornata intera"), store.load().workLogSettings.presets.map { it.name })
        } finally {
            store.clearAll()
            directory.delete()
        }
    }

    @Test fun cachedArchiveIsOnlyUsedWhileItMatchesTheLatestSave() {
        val base = ApplicationProvider.getApplicationContext<Context>()
        val token = UUID.randomUUID().toString().replace("-", "")
        val directory = File(base.cacheDir, "snapshot-test-$token")
        check(directory.mkdir())
        val isolated = object : ContextWrapper(base) {
            override fun getApplicationContext(): Context = this
            override fun getFilesDir(): File = directory
        }
        val store = EncryptedTaskStore(isolated, keyAlias = "snapshot_test_$token")
        try {
            val first = OrganizerTask(title = "First", date = "2026-12-01")
            val snapshot = store.updateWithSnapshot { it.copy(tasks = listOf(first)) }
            assertSame(snapshot.archive, store.withSnapshotOrReload(snapshot) { it })
            val second = OrganizerTask(title = "Second", date = "2026-12-02")
            store.update { it.copy(tasks = it.tasks + second) }
            assertEquals(listOf("First", "Second"), store.withSnapshotOrReload(snapshot) { it.tasks.map(OrganizerTask::title) })
            store.clear()
            assertTrue(store.withSnapshotOrReload(snapshot) { it.tasks.isEmpty() })
        } finally {
            store.clearAll()
            directory.delete()
        }
    }
}
