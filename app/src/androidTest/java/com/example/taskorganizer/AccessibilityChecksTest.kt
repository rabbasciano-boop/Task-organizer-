package com.example.taskorganizer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.tryPerformAccessibilityChecks
import androidx.test.platform.app.InstrumentationRegistry
import com.example.taskorganizer.ui.theme.OrganizerTheme
import com.example.taskorganizer.ui.theme.TaskOrganizerTheme
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** Runs the Accessibility Test Framework (touch targets, contrast, labels) on the main screens in every theme. */
class AccessibilityChecksTest {
    @get:Rule val compose = createComposeRule()

    @Before fun enableChecks() = compose.enableAccessibilityChecks()

    private val screens: Map<String, @Composable () -> Unit> = mapOf(
        "privacy consent" to { PrivacyConsentScreen(onContinueAsGuest = {}) },
        "account choice" to { AccountSwitchScreen(working = false, message = null, onGoogle = {}, onGuest = {}) },
        "home" to {
            TodayScreen(
                tasks = listOf(OrganizerTask(id = "a11y", title = "Chiamare il medico", date = java.time.LocalDate.now().toString())), nickname = "Utente",
                signedInAccount = null, onAdd = {}, onQuickAdd = { _, _ -> }, onToggleTask = {}, onCompleteTask = {},
                onDeleteTask = {}, onRestoreTask = {}, onEdit = {}, onOpenActivities = {}, onOpenLists = {},
                onOpenCalendar = {}, onOpenTimeLog = {}, onManageAccount = {}, onOpenPrivacy = {}
            )
        },
        "settings" to { SettingsHubScreen(signedInAccount = null, onOpen = {}, onOpenPrivacy = {}) },
        "information" to { InformationSettingsScreen(onBack = {}, onOpenLicenses = {}) },
        "licenses" to { OpenSourceLicensesScreen(onBack = {}) },
        "how it works" to { HowItWorksScreen(onBack = {}) },
        "support" to { SupportScreen(onBack = {}) },
        "privacy" to { PrivacyInfoScreen(onBack = {}) },
        "notifications onboarding" to { NotificationOnboardingScreen(onEnable = {}) },
    )

    @Test fun mainScreensPassAccessibilityChecksInEveryTheme() {
        var theme by mutableStateOf(OrganizerTheme.entries.first())
        var screen by mutableStateOf(screens.keys.first())
        compose.setContent { TaskOrganizerTheme(theme) { screens.getValue(screen)() } }
        val failures = mutableListOf<String>()
        OrganizerTheme.entries.forEach { t ->
            screens.keys.forEach { s ->
                compose.runOnIdle { theme = t; screen = s }
                compose.waitForIdle()
                runCatching { compose.onRoot().tryPerformAccessibilityChecks() }
                    .onFailure { failures += "$t / $s: ${it.message?.lineSequence()?.take(6)?.joinToString(" ")}" }
            }
        }
        check(failures.isEmpty()) { failures.joinToString("\n") }
    }

    @Test fun homeCompletionExposesItsStateAndNextAction() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        var task by mutableStateOf(OrganizerTask(title = "Studio", date = "2026-12-07"))
        compose.setContent {
            TaskOrganizerTheme(OrganizerTheme.AURORA_NORDIC) {
                HomeAgendaTaskCard(
                    task = task,
                    onToggle = { task = task.copy(completed = !task.completed) },
                    onComplete = {},
                    onDelete = {},
                    onEdit = {},
                    onToggleSubtask = { _, _ -> }
                )
            }
        }

        val complete = compose.onNodeWithContentDescription(context.getString(R.string.home_card_complete_action))
        val reopen = compose.onNodeWithContentDescription(context.getString(R.string.home_card_todo_action))
        complete.assertIsOff().performClick()
        reopen.assertIsOn().performClick()
        complete.assertIsOff()
    }
}
