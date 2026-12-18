package com.example.taskorganizer

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.foundation.layout.Column
import com.example.taskorganizer.ui.theme.OrganizerTheme
import com.example.taskorganizer.ui.theme.TaskOrganizerTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class AccountManagementActionsTest {
    @get:Rule val compose = createComposeRule()

    @Test fun cancelDoesNothingAndSignOutKeepsDataByDefault() {
        var choice: Boolean? = null
        compose.setContent {
            TaskOrganizerTheme(OrganizerTheme.CARTA_DORATA) {
                Column { AccountManagementActions(working = false, onSignOut = { choice = it }, onDeleteAccount = {}) }
            }
        }
        compose.onNodeWithText("Esci dall’account").performClick()
        compose.onNodeWithText("Annulla").performClick()
        compose.runOnIdle { assertNull(choice) }
        compose.onNodeWithText("Esci dall’account").performClick()
        compose.onNodeWithText("Esci e mantieni i dati").performClick()
        compose.runOnIdle { assertEquals(false, choice) }
    }

    @Test fun deleteAccountIsNotTriggeredByCancel() {
        var deleted: Boolean? = null
        compose.setContent {
            TaskOrganizerTheme(OrganizerTheme.CARTA_DORATA) {
                Column { AccountManagementActions(working = false, onSignOut = {}, onDeleteAccount = { deleted = it }) }
            }
        }
        compose.onNodeWithText("Elimina account").performClick()
        compose.onNodeWithText("Annulla").performClick()
        compose.runOnIdle { assertNull(deleted) }
    }

    @Test fun localDataIsOnlyDeletedWhenExplicitlySelected() {
        var choice: Boolean? = null
        compose.setContent {
            TaskOrganizerTheme(OrganizerTheme.CARTA_DORATA) {
                Column { AccountManagementActions(working = false, onSignOut = { choice = it }, onDeleteAccount = {}) }
            }
        }
        compose.onNodeWithText("Esci dall’account").performClick()
        compose.onNodeWithText("Elimina i dati dal dispositivo").performClick()
        compose.runOnIdle { assertNull(choice) }
        compose.onNodeWithText("Esci ed elimina i dati locali").performClick()
        compose.runOnIdle { assertEquals(true, choice) }
    }

    @Test fun drawerCanCancelLocalRemoval() {
        var choice: Boolean? = null
        compose.setContent {
            TaskOrganizerTheme(OrganizerTheme.AURORA_NORDIC) {
                DrawerExit(false) { choice = it }
            }
        }
        compose.onNodeWithText("Esci dall’account").performClick()
        compose.onNodeWithText("Elimina i dati dal dispositivo").performClick()
        compose.onNodeWithText("Annulla").performClick()
        compose.runOnIdle { assertNull(choice) }
    }

    @Test fun guestDeletionAsksFirstAndRunsOnce() {
        var deletions = 0
        compose.setContent {
            TaskOrganizerTheme(OrganizerTheme.CARTA_DORATA) {
                Column { GuestLocalDataDeletion(working = false, onDelete = { deletions++ }) }
            }
        }
        compose.onNodeWithText("Elimina i dati dal telefono").performClick()
        compose.onNodeWithText("Annulla").performClick()
        compose.runOnIdle { assertEquals(0, deletions) }
        compose.onNodeWithText("Elimina i dati dal telefono").performClick()
        compose.onNodeWithText("Elimina", substring = false).performClick()
        compose.onNodeWithText("Elimina", substring = false).assertDoesNotExist()
        compose.runOnIdle { assertEquals(1, deletions) }
    }
}
