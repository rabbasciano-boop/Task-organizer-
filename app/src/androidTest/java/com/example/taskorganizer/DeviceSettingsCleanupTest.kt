package com.example.taskorganizer

import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.util.UUID
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class DeviceSettingsCleanupTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val prefNames = listOf("task_organizer_security", "task_organizer_settings", "task_organizer_widget", "task_organizer_locale_refresh", "task_organizer_account_results")
    private var saved: Map<String, Map<String, *>> = emptyMap()
    private lateinit var profilesDir: File

    @Before fun setUp() {
        saved = prefNames.associateWith { prefs(it).all.toMap() }
        profilesDir = File(context.cacheDir, "profiles-" + UUID.randomUUID())
        check(profilesDir.mkdir())
        AppSecurity(context).setPin("482915")
        prefs("task_organizer_settings").edit().putLong("inactivity_last_used", 123L).commit()
    }

    @After fun tearDown() {
        if (::profilesDir.isInitialized) profilesDir.deleteRecursively()
        saved.forEach { (name, values) ->
            val editor = prefs(name).edit().clear()
            values.forEach { (key, value) ->
                when (value) {
                    is Boolean -> editor.putBoolean(key, value)
                    is Int -> editor.putInt(key, value)
                    is Long -> editor.putLong(key, value)
                    is Float -> editor.putFloat(key, value)
                    is String -> editor.putString(key, value)
                }
            }
            editor.commit()
        }
    }

    @Test fun settingsStayWhileAnotherProfileStillHasData() {
        File(File(profilesDir, "guest").apply { mkdirs() }, "task-organizer.enc").writeText("x")
        assertFalse(clearDeviceSettingsIfNoProfilesLeft(context, profilesDir, legacyArchiveExists = false))
        assertTrue(AppSecurity(context).hasPin())
        assertTrue(prefs("task_organizer_settings").contains("inactivity_last_used"))
    }

    @Test fun lastProfileRemovalErasesPinAndSettings() {
        File(profilesDir, "guest").mkdirs()
        assertTrue(clearDeviceSettingsIfNoProfilesLeft(context, profilesDir, legacyArchiveExists = false))
        assertFalse(AppSecurity(context).hasPin())
        prefNames.forEach { assertTrue("$it not empty", prefs(it).all.isEmpty()) }
    }

    private fun prefs(name: String) = context.getSharedPreferences(name, Context.MODE_PRIVATE)
}
