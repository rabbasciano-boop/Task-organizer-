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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    onExportSucceeded: suspend () -> Boolean = { true },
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
    var backupDestination by remember { mutableStateOf<String?>(null) }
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
        working = true
        val result = withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use(::readBackupBytes)
                    ?: error(resources.getString(R.string.backup_file_read_error))
            }
        }
        working = false
        result.onSuccess {
            importedBytes = it
            importPassword = ""
            message = resources.getString(R.string.backup_message_file_selezionato_inserisci_la_password_del_ba)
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
            val reminderMessage = if (onExportSucceeded()) {
                resources.getString(R.string.backup_verified_success)
            } else {
                resources.getString(R.string.backup_saved_reminder_not_recorded)
            }
            exportResult = resources.getString(R.string.backup_verified_details, reminderMessage, name, location)
            showDriveBrowser = browserAfterSave
            browserAfterSave = false
        }.onFailure { error ->
            exportResult = resources.getString(if (error is BackupReadbackException) R.string.backup_verify_failed else R.string.backup_write_failed)
            browserAfterSave = false
        }
        onExportUriHandled()
    }

    Box(modifier = Modifier.fillMaxSize().organizerBackground()) {
        PageColumn(safeBottom = true, safeTop = true) {
            TextButton(onClick = onBack, modifier = Modifier.align(Alignment.Start)) { Text(stringResource(R.string.backup_torna_alle_opzioni), color = Gold) }
            Text(stringResource(R.string.backup_backup_cifrato), color = MainText, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.backup_simple_intro), color = SoftText)
            TextButton(onClick = { showTransferHelp = true }) { Text(stringResource(R.string.backup_change_phone_help), color = Gold) }
            exportResult?.takeUnless { awaitingDriveConfirmation }?.let { result ->
                Card(colors = CardDefaults.cardColors(containerColor = CardBlueLight), shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(result, color = MainText, modifier = Modifier.padding(16.dp))
                }
            }
            if (showDriveBrowser) {
                OutlinedButton(onClick = {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://drive.google.com/drive/my-drive"))) }
                        .onFailure { exportResult = resources.getString(R.string.backup_drive_browser_failed) }
                }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.backup_drive_open_browser), color = Gold) }
            }
            if (awaitingDriveConfirmation) {
                DriveConfirmationCard(onConfirm = {
                    scope.launch {
                        val recorded = if (LocalProfiles.mayAccess(driveConfirmProfile, LocalProfiles.currentId(), LocalProfiles.isSwitching())) onExportSucceeded() else false
                        awaitingDriveConfirmation = false
                        driveConfirmProfile = null
                        exportResult = resources.getString(if (recorded) R.string.backup_drive_confirmed else R.string.backup_saved_reminder_not_recorded)
                    }
                })
            }

            Card(colors = CardDefaults.cardColors(containerColor = CardBlue), shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
              Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.backup_crea_una_copia), color = Gold, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            OutlinedTextField(
                value = exportPassword,
                onValueChange = { exportPassword = it },
                label = { Text(stringResource(R.string.backup_password_del_backup)) },
                placeholder = { Text(stringResource(R.string.backup_password_min_hint)) },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                colors = editorFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = exportConfirmation,
                onValueChange = { exportConfirmation = it },
                label = { Text(stringResource(R.string.backup_ripeti_la_password)) },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                colors = editorFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            if (exportConfirmation.isNotEmpty() && exportConfirmation != exportPassword) {
                Text(stringResource(R.string.backup_passwords_differ), color = Danger, fontSize = 12.sp)
            }
            Text(stringResource(R.string.backup_password_no_recovery), color = MainText, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Button(
                onClick = {
                    when {
                        exportPassword.length < MIN_NEW_BACKUP_PASSWORD_LENGTH -> message = resources.getString(R.string.backup_message_password_too_short)
                        exportPassword != exportConfirmation -> message = resources.getString(R.string.backup_message_le_due_password_non_coincidono)
                        else -> {
                            exportResult = null
                            showDriveBrowser = false
                            awaitingDriveConfirmation = false
                            driveConfirmProfile = null
                            browserAfterSave = false
                            backupDestination = "choose"
                        }
                    }
                },
                enabled = !working && exportPassword.length >= MIN_NEW_BACKUP_PASSWORD_LENGTH && exportPassword == exportConfirmation,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = NightBlue)
            ) { Text(stringResource(R.string.backup_choose_location_button), fontWeight = FontWeight.Bold) }
              }
            }

            Card(colors = CardDefaults.cardColors(containerColor = CardBlue), shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
              Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.backup_ripristina_una_copia), color = Gold, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.backup_restore_short), color = SoftText, fontSize = 13.sp)
            OutlinedButton(
                onClick = onChooseImport,
                enabled = !working,
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(16.dp)
            ) { Text(stringResource(R.string.backup_scegli_il_backup_da_ripristinare), color = Gold, fontWeight = FontWeight.Bold) }
            if (importedBytes != null) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = CardBlueLight),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(stringResource(R.string.backup_backup_selezionato), color = MainText, fontWeight = FontWeight.Bold)
                        Text(stringResource(R.string.backup_inserisci_la_password_scelta_al_momento_della), color = SoftText, fontSize = 13.sp)
                    }
                }
                OutlinedTextField(
                    value = importPassword,
                    onValueChange = { importPassword = it },
                    label = { Text(stringResource(R.string.backup_password_del_backup)) },
                    placeholder = { Text(stringResource(R.string.backup_la_password_scelta_durante_la_creazione)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    colors = editorFieldColors(),
                    modifier = Modifier.fillMaxWidth().testTag("backup_import_password")
                )
                Text(
                    text = if (importPassword.length < 8) {
                        stringResource(R.string.backup_import_password_length, importPassword.length)
                    } else {
                        stringResource(R.string.backup_import_password_ready)
                    },
                    color = if (importPassword.length < 8) SoftText else Success,
                    fontSize = 12.sp
                )
                Button(
                    onClick = {
                        val data = importedBytes
                        if (importPassword.length < 8 || data == null) {
                            message = resources.getString(R.string.backup_message_inserisci_la_password_usata_per_creare_il_bac)
                        } else {
                            working = true
                            scope.launch {
                                val result = withContext(Dispatchers.IO) {
                                    runCatching {
                                        val passwordChars = importPassword.toCharArray()
                                        try {
                                            store.decodePasswordProtectedBackup(data, passwordChars)
                                        } finally {
                                            passwordChars.fill('\u0000')
                                        }
                                    }
                                }
                                result.onSuccess { archive ->
                                    importPassword = ""
                                    importedBytes = null
                                    selectedImportUri = null
                                    onImported(archive) { applied ->
                                        working = false
                                        message = if (applied.isSuccess) {
                                            if (applied.getOrThrow().safetyCopyCreated) {
                                                resources.getString(R.string.backup_restored_safety_copy)
                                            } else {
                                                resources.getString(R.string.backup_restored_success)
                                            }
                                        } else {
                                            resources.getString(R.string.backup_restore_error)
                                        }
                                    }
                                }.onFailure {
                                    working = false
                                    message = resources.getString(R.string.backup_message_password_errata_oppure_backup_non_valido_i_da)
                                }
                            }
                        }
                    },
                    enabled = !working && importPassword.length >= 8,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Danger, contentColor = MainText)
                ) { Text(stringResource(R.string.backup_ripristina_e_sostituisci_i_dati), fontWeight = FontWeight.Bold) }
            }
              }
            }
            if (working) CircularProgressIndicator(color = Gold, modifier = Modifier.align(Alignment.CenterHorizontally))
            message?.let { Text(it, color = SoftText, fontSize = 13.sp) }
        }
    }
    if (showTransferHelp) {
        AlertDialog(
            onDismissRequest = { showTransferHelp = false },
            title = { Text(stringResource(R.string.backup_change_phone_help)) },
            text = { Text(stringResource(R.string.backup_change_phone_steps)) },
            confirmButton = { TextButton(onClick = { showTransferHelp = false }) { Text(stringResource(R.string.backup_help_close)) } }
        )
    }
    backupDestination?.let { destination ->
        BackupDestinationDialog(
            destination = destination,
            onSelect = {
                if (it == "phone") {
                    backupDestination = null
                    browserAfterSave = false
                    onCreateExport("task-organizer-backup-${LocalDate.now()}.tob", exportPassword.toCharArray(), "phone")
                } else if (it == "cloud" && driveCanReceiveBackup(context)) {
                    backupDestination = null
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
                                        driveConfirmProfile = expectedProfile
                                        awaitingDriveConfirmation = true
                                        exportResult = resources.getString(R.string.backup_drive_share_ready)
                                    }
                                    .onFailure { exportResult = resources.getString(R.string.backup_drive_share_failed) }
                            }
                        }.onFailure { exportResult = resources.getString(R.string.backup_drive_share_failed) }
                    }
                } else if (it == "cloud") {
                    backupDestination = "browser"
                } else backupDestination = it
            },
            onDismiss = { backupDestination = null },
            onOpenPicker = {
                backupDestination = null
                browserAfterSave = destination == "browser"
                onCreateExport("task-organizer-backup-${LocalDate.now()}.tob", exportPassword.toCharArray(), "phone")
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
                    Button(onClick = { onSelect("phone") }, modifier = Modifier.fillMaxWidth().testTag("backup_destination_phone")) {
                        Text(stringResource(R.string.backup_destination_phone))
                    }
                    OutlinedButton(onClick = { onSelect("cloud") }, modifier = Modifier.fillMaxWidth().testTag("backup_destination_cloud")) {
                        Text(stringResource(R.string.backup_destination_cloud))
                    }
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

