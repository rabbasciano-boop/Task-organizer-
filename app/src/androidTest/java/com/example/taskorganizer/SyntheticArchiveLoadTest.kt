package com.example.taskorganizer

import android.content.Context
import android.content.ContextWrapper
import android.os.SystemClock
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Run only on a dedicated test device or emulator, never on a personal installation. */
@RunWith(AndroidJUnit4::class)
class SyntheticArchiveLoadTest {
    @Test fun encryptedArchiveWithFiveHundredAndOneThousandTasks() {
        val base = InstrumentationRegistry.getInstrumentation().targetContext
        val token = UUID.randomUUID().toString().replace("-", "")
        val root = File(base.cacheDir, "synthetic-load-$token")
        check(root.mkdir())
        val isolated = object : ContextWrapper(base) {
            override fun getApplicationContext(): Context = this
            override fun getFilesDir(): File = root
        }
        val store = EncryptedTaskStore(isolated, keyAlias = "synthetic_load_$token")
        try {
            for (count in listOf(500, 1000)) {
                val tasks = List(count) { index ->
                    OrganizerTask(id = "synthetic-$index", title = "Attività di prova $index", date = "2026-12-01", reminderEnabled = false)
                }
                val saveStart = SystemClock.elapsedRealtime()
                store.replaceArchive(TaskArchive(tasks = tasks))
                val saveMs = SystemClock.elapsedRealtime() - saveStart
                val loadStart = SystemClock.elapsedRealtime()
                val loaded = store.load()
                val loadMs = SystemClock.elapsedRealtime() - loadStart
                assertEquals(count, loaded.tasks.size)
                assertEquals(tasks.map { it.id }.toSet(), loaded.tasks.map { it.id }.toSet())
                val bytes = root.walkTopDown().filter { it.isFile }.sumOf { it.length() }
                Log.i("SyntheticArchiveLoad", "tasks=$count saveMs=$saveMs loadMs=$loadMs bytes=$bytes")
            }
        } finally {
            store.clearAll()
            root.deleteRecursively()
        }
    }
}
