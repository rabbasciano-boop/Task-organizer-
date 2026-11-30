package com.example.taskorganizer

import android.net.Uri
import android.provider.DocumentsContract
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
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.io.ByteArrayOutputStream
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
    onCreateExport: (String, CharArray) -> Unit,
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
    var importPassword by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    var working by remember { mutableStateOf(false) }
    BackHandler(enabled = working) { }

    LaunchedEffect(pendingImportUri) {
        val uri = pendingImportUri ?: return@LaunchedEffect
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
            message = resources.getString(R.string.backup_message_il_file_non_puo_essere_letto_scegli_un_backup)
        }
        // Clear the hand-off only after the read finishes. Clearing it before this point
        // changes the LaunchedEffect key and cancels the read, leaving the loader visible.
        onImportUriHandled()
    }
    LaunchedEffect(pendingExportUri) {
        val uri = pendingExportUri ?: return@LaunchedEffect
        val password = takeExportPassword()
        if (password == null) {
            val deleted = withContext(Dispatchers.IO) {
                runCatching { DocumentsContract.deleteDocument(context.contentResolver, uri) }.getOrDefault(false)
            }
            message = if (deleted) {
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
                    val savedBytes = context.contentResolver.openInputStream(uri)?.use { input ->
                        val buffer = ByteArray(8 * 1024)
                        var total = 0L
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            total += read
                        }
                        total
                    } ?: 0L
                    check(savedBytes > 0L) { resources.getString(R.string.backup_file_empty_error) }
                } finally {
                    password.fill('\u0000')
                }
            }
        } } finally { password.fill('\u0000') }
        working = false
        result.onSuccess {
            exportPassword = ""
            exportConfirmation = ""
            message = if (onExportSucceeded()) {
                resources.getString(R.string.backup_export_success)
            } else {
                resources.getString(R.string.backup_saved_reminder_not_recorded)
            }
        }.onFailure {
            message = resources.getString(R.string.backup_message_non_e_stato_possibile_creare_il_backup_contro)
        }
        onExportUriHandled()
    }

    Box(modifier = Modifier.fillMaxSize().organizerBackground()) {
        PageColumn(safeBottom = true, safeTop = true) {
            TextButton(onClick = onBack, modifier = Modifier.align(Alignment.Start)) { Text(stringResource(R.string.backup_torna_alle_opzioni), color = Gold) }
            Text(stringResource(R.string.backup_backup_cifrato), color = MainText, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.backup_profile_contents), color = SoftText)
            InfoCard(stringResource(R.string.backup_la_password_e_solo_tua), stringResource(R.string.backup_non_viene_salvata_nell_app_e_non_puo_essere_r), stringResource(R.string.backup_protetto))

            Text(stringResource(R.string.backup_crea_una_copia), color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            OutlinedTextField(
                value = exportPassword,
                onValueChange = { exportPassword = it },
                label = { Text(stringResource(R.string.backup_password_del_backup)) },
                placeholder = { Text(stringResource(R.string.backup_almeno_8_caratteri)) },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                colors = editorFieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = if (exportPassword.length < 8) {
                    stringResource(R.string.backup_password_length, exportPassword.length)
                } else {
                    stringResource(R.string.backup_password_valid)
                },
                color = if (exportPassword.length < 8) SoftText else Success,
                fontSize = 12.sp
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
            Text(
                text = when {
                    exportConfirmation.isEmpty() -> stringResource(R.string.backup_confirm_password_prompt)
                    exportConfirmation != exportPassword -> stringResource(R.string.backup_passwords_differ)
                    else -> stringResource(R.string.backup_passwords_match)
                },
                color = when {
                    exportConfirmation.isEmpty() -> SoftText
                    exportConfirmation != exportPassword -> Danger
                    else -> Success
                },
                fontSize = 12.sp
            )
            Text(stringResource(R.string.backup_per_una_protezione_migliore_scegli_una_frase), color = SoftText, fontSize = 12.sp)
            Button(
                onClick = {
                    when {
                        exportPassword.length < 8 -> message = resources.getString(R.string.backup_message_scegli_una_password_di_almeno_8_caratteri)
                        exportPassword != exportConfirmation -> message = resources.getString(R.string.backup_message_le_due_password_non_coincidono)
                        else -> {
                            onCreateExport("task-organizer-backup-${LocalDate.now()}.tob", exportPassword.toCharArray())
                        }
                    }
                },
                enabled = !working && exportPassword.length >= 8 && exportPassword == exportConfirmation,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = NightBlue)
            ) { Text(stringResource(R.string.backup_crea_backup), fontWeight = FontWeight.Bold) }

            HorizontalDivider(color = CardBlueLight)
            Text(stringResource(R.string.backup_ripristina_una_copia), color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.backup_scegli_un_file_tob_se_hai_il_pin_attivo_al_ri), color = SoftText, fontSize = 13.sp)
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
                    modifier = Modifier.fillMaxWidth()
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
            if (working) CircularProgressIndicator(color = Gold, modifier = Modifier.align(Alignment.CenterHorizontally))
            message?.let { Text(it, color = SoftText, fontSize = 13.sp) }
        }
    }
}

private fun readBackupBytes(input: java.io.InputStream): ByteArray {
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(8 * 1024)
    var total = 0
    while (true) {
        val read = input.read(buffer)
        if (read < 0) break
        total += read
        require(total <= MAX_BACKUP_FILE_BYTES) { "Il file è troppo grande." }
        output.write(buffer, 0, read)
    }
    return output.toByteArray()
}

private const val MAX_BACKUP_FILE_BYTES = 10 * 1024 * 1024

