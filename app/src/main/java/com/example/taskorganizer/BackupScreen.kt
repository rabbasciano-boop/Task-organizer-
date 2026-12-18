package com.example.taskorganizer

import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
@Composable
internal fun BackupScreen(
    store: EncryptedTaskStore,
    onBack: () -> Unit,
    pendingImportUri: Uri?,
    onChooseImport: () -> Unit,
    onImportUriHandled: () -> Unit,
    pendingExportUri: Uri?,
    onCreateExport: (String, CharArray, String) -> Unit,
    takeExportPassword: () -> CharArray?,
    onExportUriHandled: () -> Unit,
    onExportSucceeded: suspend (BackupCopySource) -> Boolean = { true },
    automaticBackupProfile: String? = null,
    lastVerifiedAt: Long? = null,
    lastVerifiedSource: BackupCopySource? = null,
    onImported: (TaskArchive, (Result<ArchiveRestoreOutcome>) -> Unit) -> Unit
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    var exportPassword by remember { mutableStateOf("") }
    var exportConfirmation by remember { mutableStateOf("") }
    var importedBytes by remember { mutableStateOf<ByteArray?>(null) }
    // Keep only the document reference across rotation; encrypted bytes are reread and passwords are not saved.
    var selectedImportUri by rememberSaveable { mutableStateOf<String?>(null) }
    var importPassword by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var exportResult by remember { mutableStateOf<String?>(null) }
    var showTransferHelp by remember { mutableStateOf(false) }
    var activeSection by rememberSaveable { mutableStateOf<String?>(null) }
    var manualDestination by rememberSaveable { mutableStateOf<String?>(null) }
    var showBrowserGuidance by rememberSaveable { mutableStateOf(false) }
    var selectedImportName by remember { mutableStateOf<String?>(null) }
    var browserAfterSave by rememberSaveable { mutableStateOf(false) }
    var showDriveBrowser by rememberSaveable { mutableStateOf(false) }
    var awaitingDriveConfirmation by rememberSaveable { mutableStateOf(false) }
    var driveConfirmProfile by rememberSaveable { mutableStateOf<String?>(null) }
    var working by remember { mutableStateOf(false) }
    BackHandler(enabled = working) { }

    val importUriKey = pendingImportUri?.toString() ?: selectedImportUri
    LaunchedEffect(importUriKey) {
        val uri = importUriKey?.let(Uri::parse) ?: return@LaunchedEffect
        selectedImportUri = importUriKey
        activeSection = "restore"
        working = true
        val result = withContext(Dispatchers.IO) {
            runCatching {
                val bytes = context.contentResolver.openInputStream(uri)?.use(::readBackupBytes)
                    ?: error(resources.getString(R.string.backup_file_read_error))
                bytes to backupDisplayName(context, uri)
            }
        }
        working = false
        result.onSuccess { (bytes, name) ->
            importedBytes = bytes
            selectedImportName = name
            importPassword = ""
            message = null
        }.onFailure {
            importedBytes = null
            selectedImportUri = null
            message = resources.getString(R.string.backup_message_il_file_non_puo_essere_letto_scegli_un_backup)
        }
        // Clear the hand-off only after the read finishes. Clearing it before this point
        // changes the LaunchedEffect key and cancels the read, leaving the loader visible.
        if (pendingImportUri != null) onImportUriHandled()
    }
    LaunchedEffect(pendingExportUri) {
        val uri = pendingExportUri ?: return@LaunchedEffect
        val password = takeExportPassword()
        if (password == null) {
            val deleted = withContext(Dispatchers.IO) {
                runCatching { DocumentsContract.deleteDocument(context.contentResolver, uri) }.getOrDefault(false)
            }
            exportResult = if (deleted) {
                resources.getString(R.string.backup_export_interrupted_removed)
            } else {
                resources.getString(R.string.backup_export_interrupted_keep)
            }
            onExportUriHandled()
            return@LaunchedEffect
        }
        working = true
        val result = try { withContext(Dispatchers.IO) {
            runCatching {
                try {
                    val encrypted = store.exportPasswordProtectedBackup(password)
                    context.contentResolver.openOutputStream(uri)?.use { output ->
                        output.write(encrypted)
                        output.flush()
                    } ?: error(resources.getString(R.string.backup_file_create_error))
                    try {
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            verifySavedBackup(input, encrypted) { saved ->
                                store.decodePasswordProtectedBackup(saved, password)
                            }
                        } ?: error("Cannot read saved backup")
                    } catch (error: Exception) {
                        throw BackupReadbackException(error)
                    }
                    backupDisplayName(context, uri) to backupProviderName(context, uri)
                } finally {
                    password.fill('\u0000')
                }
            }
        } } finally { password.fill('\u0000') }
        working = false
        result.onSuccess { (displayName, providerName) ->
            exportPassword = ""
            exportConfirmation = ""
            val name = displayName ?: resources.getString(R.string.backup_name_unavailable)
            val location = providerName ?: resources.getString(R.string.backup_location_selected)
            val reminderMessage = if (onExportSucceeded(BackupCopySource.MANUAL)) {
                resources.getString(R.string.backup_verified_success)
            } else {
                resources.getString(R.string.backup_saved_reminder_not_recorded)
            }
            exportResult = resources.getString(R.string.backup_verified_details, reminderMessage, name, location)
            manualDestination = null
            activeSection = null
            showDriveBrowser = browserAfterSave
            browserAfterSave = false
        }.onFailure { error ->
            exportResult = resources.getString(if (error is BackupReadbackException) R.string.backup_verify_failed else R.string.backup_write_failed)
            browserAfterSave = false
        }
        onExportUriHandled()
    }

    fun saveOnPhone(openDriveAfterwards: Boolean) {
        browserAfterSave = openDriveAfterwards
        onCreateExport("task-organizer-backup-${LocalDate.now()}.tob", exportPassword.toCharArray(), "phone")
        exportPassword = ""
        exportConfirmation = ""
    }

    fun saveOnDrive() {
        if (!driveCanReceiveBackup(context)) {
            showBrowserGuidance = true
            return
        }
        val password = exportPassword.toCharArray()
        val expectedProfile = LocalProfiles.currentId()
        working = true
        scope.launch {
            val result = try {
                withContext(Dispatchers.IO) { runCatching { prepareDriveBackup(context, store, password) } }
            } finally { password.fill('\u0000') }
            working = false
            result.onSuccess { uri ->
                if (!LocalProfiles.mayAccess(expectedProfile, LocalProfiles.currentId(), LocalProfiles.isSwitching())) {
                    exportResult = resources.getString(R.string.profile_export_interrupted)
                } else {
                    runCatching { context.startActivity(driveBackupIntent(uri)) }
                        .onSuccess {
                            exportPassword = ""
                            exportConfirmation = ""
                            manualDestination = null
                            activeSection = null
                            driveConfirmProfile = expectedProfile
                            awaitingDriveConfirmation = true
                        }
                        .onFailure { exportResult = resources.getString(R.string.backup_drive_share_failed) }
                }
            }.onFailure { exportResult = resources.getString(R.string.backup_drive_share_failed) }
        }
    }

    fun restoreSelectedBackup() {
        val data = importedBytes ?: return
        val password = importPassword.toCharArray()
        working = true
        scope.launch {
            val decoded = try {
                withContext(Dispatchers.IO) { runCatching { store.decodePasswordProtectedBackup(data, password) } }
            } finally { password.fill('\u0000') }
            decoded.onSuccess { archive ->
                importPassword = ""
                importedBytes = null
                selectedImportUri = null
                selectedImportName = null
                onImported(archive) { applied ->
                    working = false
                    message = resources.getString(
                        when {
                            applied.isFailure -> R.string.backup_restore_error
                            applied.getOrThrow().refreshFailed -> R.string.backup_restored_refresh_error
                            applied.getOrThrow().safetyCopyCreated -> R.string.backup_restored_safety_copy
                            else -> R.string.backup_restored_success
                        }
                    )
                }
            }.onFailure {
                working = false
                message = resources.getString(R.string.backup_message_password_errata_oppure_backup_non_valido_i_da)
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize().organizerBackground()) {
        PageColumn(safeBottom = true, safeTop = true) {
            Column {
                TextButton(onClick = onBack, enabled = !working) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Icon(painterResource(R.drawable.ic_arrow_left), contentDescription = null, tint = Gold)
                        Text(stringResource(R.string.backup_overview_back), color = Gold)
                    }
                }
                Text(stringResource(R.string.backup_backup_cifrato), color = MainText, style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
            }
            BackupStatusCard(lastVerifiedAt, lastVerifiedSource)
            if (awaitingDriveConfirmation) {
                DriveConfirmationCard(onConfirm = {
                    scope.launch {
                        val recorded = LocalProfiles.mayAccess(driveConfirmProfile, LocalProfiles.currentId(), LocalProfiles.isSwitching()) &&
                            onExportSucceeded(BackupCopySource.DRIVE)
                        awaitingDriveConfirmation = false
                        driveConfirmProfile = null
                        exportResult = resources.getString(if (recorded) R.string.backup_drive_confirmed else R.string.backup_saved_reminder_not_recorded)
                    }
                })
            }
            exportResult?.let {
                Card(colors = CardDefaults.cardColors(containerColor = CardBlueLight), shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }) {
                    Text(it, color = MainText, modifier = Modifier.padding(14.dp))
                }
            }
            if (showDriveBrowser) {
                BackupActionButton(stringResource(R.string.backup_drive_open_browser), onClick = {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://drive.google.com/drive/my-drive"))) }
                        .onFailure { exportResult = resources.getString(R.string.backup_drive_browser_failed) }
                })
            }
            BackupActionCard(R.drawable.ic_download, R.string.backup_overview_create, stringResource(R.string.backup_overview_create_description)) {
                if (activeSection == "manual") {
                    HorizontalDivider(color = Gold.copy(alpha = 0.18f))
                    if (manualDestination == null) {
                        BackupDestinationChoices(enabled = !working) { destination ->
                            exportResult = null
                            showDriveBrowser = false
                            manualDestination = destination
                        }
                    } else {
                        val drive = manualDestination == "cloud"
                        Text(stringResource(if (drive) R.string.backup_destination_cloud else R.string.backup_destination_phone), color = MainText, fontWeight = FontWeight.SemiBold)
                        BackupPasswordField(exportPassword, { exportPassword = it }, showMinimum = true, modifier = Modifier.testTag("backup_export_password"))
                        BackupPasswordField(exportConfirmation, { exportConfirmation = it }, confirm = true, modifier = Modifier.testTag("backup_export_confirmation"))
                        if (exportConfirmation.isNotEmpty() && exportConfirmation != exportPassword) {
                            Text(stringResource(R.string.backup_passwords_differ), color = Danger, style = MaterialTheme.typography.bodySmall)
                        }
                        Text(stringResource(R.string.backup_password_no_recovery), color = SoftText, style = MaterialTheme.typography.bodySmall)
                        BackupActionButton(stringResource(if (drive) R.string.backup_overview_drive_continue else R.string.backup_overview_phone_continue),
                            onClick = { if (drive) saveOnDrive() else saveOnPhone(false) },
                            enabled = !working && exportPassword.length >= MIN_NEW_BACKUP_PASSWORD_LENGTH && exportPassword == exportConfirmation, primary = true)
                    }
                    TextButton(onClick = {
                        if (manualDestination == null) activeSection = null
                        manualDestination = null
                        exportPassword = ""
                        exportConfirmation = ""
                    }, enabled = !working) { Text(stringResource(R.string.cancel), color = Gold) }
                } else {
                    BackupActionButton(stringResource(R.string.backup_choose_location_button), onClick = { activeSection = "manual" },
                        modifier = Modifier.testTag("backup_create_copy"), enabled = !working, primary = true)
                }
            }

            BackupActionCard(R.drawable.ic_backup_restore, R.string.backup_overview_restore, stringResource(R.string.backup_restore_short)) {
                val hasSelection = selectedImportUri != null
                BackupActionButton(stringResource(if (hasSelection) R.string.backup_overview_change_file else R.string.backup_overview_choose_file),
                    onClick = {
                        activeSection = "restore"
                        exportPassword = ""
                        exportConfirmation = ""
                        manualDestination = null
                        onChooseImport()
                    }, enabled = !working)
                if (activeSection == "restore" && importedBytes != null) {
                    HorizontalDivider(color = Gold.copy(alpha = 0.18f))
                    Text(selectedImportName ?: stringResource(R.string.backup_backup_selezionato), color = MainText, fontWeight = FontWeight.SemiBold)
                    BackupPasswordField(importPassword, { importPassword = it }, modifier = Modifier.testTag("backup_import_password"))
                    Text(stringResource(R.string.backup_inserisci_la_password_scelta_al_momento_della), color = SoftText, style = MaterialTheme.typography.bodySmall)
                    BackupActionButton(stringResource(R.string.backup_ripristina_e_sostituisci_i_dati), ::restoreSelectedBackup,
                    enabled = !working && importPassword.length >= MIN_BACKUP_PASSWORD_LENGTH)
                }
                if (activeSection == "restore") message?.let {
                    Text(it, color = MainText, style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                }
            }
            if (working) CircularProgressIndicator(color = Gold, modifier = Modifier.align(Alignment.CenterHorizontally))
            if (automaticBackupProfile != null && AutomaticBackup.hasAccess(context)) {
                key(automaticBackupProfile) {
                    AutomaticBackupCard(automaticBackupProfile, expanded = activeSection == "auto", enabled = !working, onExpandedChange = { expanded ->
                        activeSection = if (expanded) "auto" else null
                        manualDestination = null
                        exportPassword = ""
                        exportConfirmation = ""
                    })
                }
            }
            Column {
                TextButton(onClick = { showTransferHelp = !showTransferHelp }) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        Icon(painterResource(R.drawable.ic_backup_help), contentDescription = null, tint = Gold)
                        Text(stringResource(R.string.backup_change_phone_help), color = Gold)
                    }
                }
                if (showTransferHelp) Text(stringResource(R.string.backup_change_phone_steps), color = SoftText,
                    style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 12.dp))
            }
        }
    }
    if (showBrowserGuidance) {
        BackupDestinationDialog(
            destination = "browser",
            onSelect = { showBrowserGuidance = false },
            onDismiss = { showBrowserGuidance = false },
            onOpenPicker = {
                showBrowserGuidance = false
                if (exportPassword.length >= MIN_NEW_BACKUP_PASSWORD_LENGTH && exportPassword == exportConfirmation) saveOnPhone(true)
            }
        )
    }
}

@Composable
internal fun BackupDestinationDialog(
    destination: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
    onOpenPicker: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (destination == "choose") R.string.backup_destination_title else R.string.backup_destination_next)) },
        text = {
            if (destination == "choose") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.backup_destination_explanation))
                    BackupDestinationChoices(onSelect = onSelect)
                }
            } else {
                Text(stringResource(if (destination == "browser") R.string.backup_drive_browser_steps else R.string.backup_destination_cloud_steps), modifier = Modifier.testTag("backup_destination_guidance"))
            }
        },
        confirmButton = {
            if (destination != "choose") {
                TextButton(onClick = onOpenPicker, modifier = Modifier.testTag("backup_destination_continue")) { Text(stringResource(R.string.backup_destination_open_picker)) }
            }
        },
        dismissButton = {
            TextButton(onClick = if (destination == "choose") onDismiss else ({ onSelect("choose") })) {
                Text(stringResource(if (destination == "choose") R.string.backup_destination_cancel else R.string.backup_destination_back))
            }
        }
    )
}

private class BackupReadbackException(cause: Throwable) : Exception(cause)

private fun backupDisplayName(context: Context, uri: Uri): String? = runCatching {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0)?.takeIf { it.isNotBlank() } else null
    }
}.getOrNull()

private fun backupProviderName(context: Context, uri: Uri): String? = runCatching {
    val authority = uri.authority ?: return@runCatching null
    if (authority == "com.android.externalstorage.documents") {
        val documentId = DocumentsContract.getDocumentId(uri)
        if (documentId.startsWith("primary:")) {
            val folder = documentId.removePrefix("primary:").substringBeforeLast('/', "")
            return@runCatching if (folder.isBlank()) context.getString(R.string.backup_internal_storage)
                else context.getString(R.string.backup_internal_folder, folder)
        }
    }
    val provider = context.packageManager.resolveContentProvider(authority, 0) ?: return@runCatching null
    provider.loadLabel(context.packageManager).toString().takeIf { it.isNotBlank() }
}.getOrNull()

