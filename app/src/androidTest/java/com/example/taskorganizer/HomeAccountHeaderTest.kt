package com.example.taskorganizer

import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.example.taskorganizer.ui.theme.OrganizerTheme
import com.example.taskorganizer.ui.theme.TaskOrganizerTheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class HomeAccountHeaderTest {
    @get:Rule val compose = createComposeRule()

    @Test fun homeAvatarOpensTheDrawerAndGreetingIsStatic() {
        var menus = 0
        val account = SignedInAccount("Ada Rossi", "test@example.com")
        compose.setContent {
            TaskOrganizerTheme(OrganizerTheme.AURORA_NORDIC) {
                HomeAccountHeader("", account, LocalDate.now(), true, DateTimeFormatter.ISO_LOCAL_DATE, { menus++ }, {})
            }
        }
        compose.onNodeWithText("Ada Rossi", substring = true, useUnmergedTree = true)
            .assertHasNoClickAction().performTouchInput { click() }
        compose.runOnIdle { assertEquals(0, menus) }
        compose.onNodeWithTag("home_drawer_avatar").performClick()
        compose.runOnIdle { assertEquals(1, menus) }
    }

    @Test fun drawerAvatarChoosesGoogleAccountAndProfileNameIsStatic() {
        var signIns = 0
        val account = SignedInAccount("Ada Rossi", "test@example.com")
        compose.setContent {
            TaskOrganizerTheme(OrganizerTheme.AURORA_NORDIC) {
                androidx.compose.foundation.layout.Column { HomeDrawerProfile("", account, false, { signIns++ }, {}) }
            }
        }
        compose.onNodeWithText("Ada Rossi").assertHasNoClickAction().performTouchInput { click() }
        compose.runOnIdle { assertEquals(0, signIns) }
        compose.onNodeWithTag("drawer_google_avatar").performClick()
        compose.runOnIdle { assertEquals(1, signIns) }
        compose.onNodeWithText("Account collegato").assertHasNoClickAction()
        compose.onNodeWithText("Cambia account").performClick()
        compose.runOnIdle { assertEquals(2, signIns) }
    }

    @Test fun guestDrawerAvatarStartsGoogleSignIn() {
        var signIns = 0
        compose.setContent {
            TaskOrganizerTheme(OrganizerTheme.AURORA_NORDIC) {
                androidx.compose.foundation.layout.Column { HomeDrawerProfile("", null, false, { signIns++ }, {}) }
            }
        }
        compose.onNodeWithContentDescription("Accedi con Google").performClick()
        compose.runOnIdle { assertEquals(1, signIns) }
    }
}
