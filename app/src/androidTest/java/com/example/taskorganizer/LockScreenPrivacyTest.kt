package com.example.taskorganizer

import android.Manifest
import android.content.Context
import android.os.Build
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class LockScreenPrivacyTest {
    @get:Rule val compose = createEmptyComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val strings = italianContext(context)
    private val settings = context.getSharedPreferences("task_organizer_settings", Context.MODE_PRIVATE)
    private var hadPin = false
    private var previousSettings: Map<String, *> = emptyMap<String, Any>()

    @Before fun setUp() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            InstrumentationRegistry.getInstrumentation().uiAutomation
                .grantRuntimePermission(context.packageName, Manifest.permission.POST_NOTIFICATIONS)
        }
        hadPin = AppSecurity(context).hasPin()
        previousSettings = settings.all
        settings.edit().putBoolean("privacy_acknowledged", true).putBoolean("notification_onboarding_pending", false).commit()
        AppSecurity(context).setPin(PIN)
    }

    @After fun tearDown() {
        if (!hadPin) AppSecurity(context).clear()
        val editor = settings.edit().clear()
        previousSettings.forEach { (key, value) ->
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

    @Test fun lockingHidesOpenDialogsAndAppContent() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            unlock()
            val yesterday = LocalDate.now().minusDays(1).format(DateTimeFormatter.ofPattern("dd/MM/uuuu"))
            val draft = "Prova blocco $yesterday alle 09:00"
            compose.onNodeWithTag("quick_add_input").performTextInput(draft)
            compose.onNodeWithContentDescription(strings.getString(R.string.quick_add_action)).performClick()
            compose.onNodeWithText(strings.getString(R.string.quick_past_confirm_title)).assertExists()

            scenario.moveToState(Lifecycle.State.CREATED)
            scenario.moveToState(Lifecycle.State.RESUMED)

            compose.onNodeWithText(strings.getString(R.string.settingss_sblocca)).assertExists()
            compose.onNodeWithText(strings.getString(R.string.quick_past_confirm_title)).assertDoesNotExist()
            compose.onNodeWithTag("quick_add_input", useUnmergedTree = true).assertDoesNotExist()

            unlock()
            compose.onNodeWithTag("quick_add_input").assert(hasText(draft))
        }
    }

    private fun unlock() {
        val unlockLabel = strings.getString(R.string.settingss_sblocca)
        val guestLabel = strings.getString(R.string.switch_account_guest)
        compose.waitUntil(LAUNCH_TIMEOUT_MS) { compose.onAllNodes(hasText(unlockLabel)).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText(strings.getString(R.string.pin_label)).performTextInput(PIN)
        compose.onNodeWithText(unlockLabel).performClick()
        compose.waitUntil(LAUNCH_TIMEOUT_MS) {
            compose.onAllNodes(hasTestTag("quick_add_input")).fetchSemanticsNodes().isNotEmpty() ||
                compose.onAllNodes(hasText(guestLabel)).fetchSemanticsNodes().isNotEmpty()
        }
        // A guest archive left by other tests shows the account choice first.
        if (compose.onAllNodes(hasText(guestLabel)).fetchSemanticsNodes().isNotEmpty()) {
            compose.onNodeWithText(guestLabel).performClick()
            compose.waitUntil(LAUNCH_TIMEOUT_MS) { compose.onAllNodes(hasTestTag("quick_add_input")).fetchSemanticsNodes().isNotEmpty() }
        }
    }

    private companion object {
        const val PIN = "482915"
        const val LAUNCH_TIMEOUT_MS = 10_000L
    }
}
