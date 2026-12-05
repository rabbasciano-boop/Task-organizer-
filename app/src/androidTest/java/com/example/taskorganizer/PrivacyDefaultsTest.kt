package com.example.taskorganizer

import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.util.UUID
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test

class PrivacyDefaultsTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val settings = context.getSharedPreferences("task_organizer_settings", Context.MODE_PRIVATE)
    private var hadPin = false
    private var savedHideTitles: Boolean? = null

    @Before fun setUp() {
        hadPin = AppSecurity(context).hasPin()
        savedHideTitles = if (settings.contains("hide_widget_titles")) settings.getBoolean("hide_widget_titles", false) else null
        settings.edit().remove("hide_widget_titles").commit()
        AppSecurity(context).clear()
    }

    @After fun tearDown() {
        AppSecurity(context).clear()
        if (hadPin) AppSecurity(context).setPin("482915")
        savedHideTitles?.let { settings.edit().putBoolean("hide_widget_titles", it).commit() } ?: settings.edit().remove("hide_widget_titles").commit()
    }

    @Test fun widgetTitlesAreHiddenByDefaultOnlyWithPin() {
        assertFalse(TaskWidgetUpdater.areTaskTitlesHidden(context))
        AppSecurity(context).setPin("482915")
        assertTrue(TaskWidgetUpdater.areTaskTitlesHidden(context))
        TaskWidgetUpdater.setTaskTitlesHidden(context, false)
        settings.edit().commit()
        assertFalse(TaskWidgetUpdater.areTaskTitlesHidden(context))
    }

    @Test fun widgetToggleOpensTheAppWhenPinIsSet() {
        assumeTrue(Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
        val task = OrganizerTask(id = "privacy-toggle", title = "Prova", date = "2026-12-05")
        assertTrue(TaskWidgetUpdater.toggleIntent(context, task, LocalProfiles.GUEST).isBroadcast)
        AppSecurity(context).setPin("482915")
        assertTrue(TaskWidgetUpdater.toggleIntent(context, task, LocalProfiles.GUEST).isActivity)
    }

    @Test fun safetyCopiesExpireAfterThirtyDays() {
        val token = UUID.randomUUID().toString().replace("-", "")
        val root = File(context.cacheDir, "retention-test-$token").apply { check(mkdir()) }
        val isolated = object : ContextWrapper(context) {
            override fun getApplicationContext(): Context = this
            override fun getFilesDir(): File = root
        }
        val store = EncryptedTaskStore(isolated, keyAlias = "retention_test_$token")
        try {
            val now = 100L * 24 * 60 * 60 * 1000
            val day = 24L * 60 * 60 * 1000
            val oldRestore = File(root, "task-organizer-before-restore.enc").apply { writeText("x"); setLastModified(now - 31 * day) }
            val oldUnreadable = File(root, "task-organizer-unreadable-1.enc").apply { writeText("x"); setLastModified(now - 30 * day) }
            val recentUnreadable = File(root, "task-organizer-unreadable-2.enc").apply { writeText("x"); setLastModified(now - 29 * day) }
            val archive = File(root, "task-organizer.enc").apply { writeText("x"); setLastModified(now - 90 * day) }
            store.pruneExpiredSafetyCopies(now)
            assertFalse(oldRestore.exists())
            assertFalse(oldUnreadable.exists())
            assertTrue(recentUnreadable.exists())
            assertTrue("the live archive is never pruned", archive.exists())
        } finally {
            root.deleteRecursively()
        }
    }
}
