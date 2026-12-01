package com.example.taskorganizer

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.DocumentsContract
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test

class BackupDestinationDialogTest {
    @get:Rule val compose = createComposeRule()

    @Test fun cloudChoiceShowsGuidanceBeforeOpeningSystemPicker() {
        var pickerOpened = false
        compose.setContent {
            var destination by remember { mutableStateOf("choose") }
            BackupDestinationDialog(destination, { destination = it }, {}, { pickerOpened = true })
        }
        compose.onNodeWithTag("backup_destination_phone").assertExists()
        compose.onNodeWithTag("backup_destination_cloud").performClick()
        compose.onNodeWithTag("backup_destination_guidance").assertExists()
        compose.runOnIdle { assertFalse(pickerOpened) }
        compose.onNodeWithTag("backup_destination_continue").performClick()
        compose.runOnIdle { assertTrue(pickerOpened) }
    }

    @Test fun phoneChoiceRequestsPhoneStorageWithoutBroadAccess() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val intent = BackupDocumentContract().createIntent(context, BackupDocumentRequest("backup.tob", "phone"))
        assertEquals(Intent.ACTION_CREATE_DOCUMENT, intent.action)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            assertNotNull(intent.getParcelableExtra<android.net.Uri>(DocumentsContract.EXTRA_INITIAL_URI))
        }
    }

    @Test fun driveConfirmationRequiresAnExplicitTap() {
        var confirmed = false
        compose.setContent { DriveConfirmationCard { confirmed = true } }
        compose.onNodeWithTag("backup_confirm_drive").assertExists()
        compose.runOnIdle { assertFalse(confirmed) }
        compose.onNodeWithTag("backup_confirm_drive").performClick()
        compose.runOnIdle { assertTrue(confirmed) }
    }
}
