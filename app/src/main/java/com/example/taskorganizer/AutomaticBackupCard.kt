package com.example.taskorganizer

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private object OpenLocalBackupFolder : ActivityResultContracts.OpenDocumentTree() {
    override fun createIntent(context: Context, input: Uri?): Intent =
        super.createIntent(context, input).putExtra(Intent.EXTRA_LOCAL_ONLY, true)
}

@Composable
internal fun AutomaticBackupCard(profile: String, expanded: Boolean, enabled: Boolean, onExpandedChange: (Boolean) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember(profile) { mutableStateOf(AutomaticBackup.status(context, profile)) }
    var folder by remember(profile) { mutableStateOf<Uri?>(null) }
    var working by remember(profile) { mutableStateOf(false) }
    var actionFailed by remember(profile) { mutableStateOf(false) }
    var schedulingFailed by remember(profile) { mutableStateOf(false) }

    DisposableEffect(context, profile) {
        val prefs = AutomaticBackup.settings(context)
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
            status = AutomaticBackup.status(context, profile)
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        status = AutomaticBackup.status(context, profile)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    val chooseFolder = rememberLauncherForActivityResult(OpenLocalBackupFolder) { picked ->
        if (picked != null) {
            actionFailed = !AutomaticBackup.isLocalFolder(picked)
            folder = picked.takeUnless { actionFailed }
        }
    }

    fun runAction(action: suspend () -> Unit) {
        working = true
        actionFailed = false
        schedulingFailed = false
        scope.launch {
            try {
                withContext(Dispatchers.IO) { action() }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                actionFailed = true
            } finally {
                status = AutomaticBackup.status(context, profile)
                working = false
            }
        }
    }

    val configuredFolder = status.folder
    val hasError = actionFailed || status.lastResult == AutomaticBackupResult.FAILED
    val label = when {
        working -> R.string.auto_backup_working
        schedulingFailed -> R.string.auto_backup_rejected
        hasError -> R.string.auto_backup_error
        configuredFolder == null -> R.string.backup_overview_automatic_off
        status.lastResult == AutomaticBackupResult.EMPTY -> R.string.auto_backup_empty
        else -> R.string.auto_backup_scheduled
    }
    BackupActionCard(R.drawable.ic_nav_calendar, R.string.backup_overview_automatic, stringResource(label), pro = true) {
        if (expanded) {
            Text(stringResource(R.string.auto_backup_retention), color = SoftText)
            if (configuredFolder != null) {
                Text(stringResource(R.string.auto_backup_folder, AutomaticBackup.folderName(configuredFolder)), color = MainText)
                BackupActionButton(stringResource(R.string.auto_backup_run_now), onClick = {
                    runAction {
                        if (!AutomaticBackupJob.sync(context, profile)) {
                            schedulingFailed = true
                            return@runAction
                        }
                        AutomaticBackup.copy(context, profile)
                    }
                }, enabled = enabled && !working)
            }
            BackupActionButton(
                stringResource(if (configuredFolder == null) R.string.auto_backup_choose_folder else R.string.auto_backup_reconfigure),
                onClick = { runCatching { chooseFolder.launch(null) }.onFailure { actionFailed = true } },
                enabled = enabled && !working
            )
            if (configuredFolder != null) {
                TextButton(onClick = { runAction { AutomaticBackup.disable(context, profile) } }, enabled = enabled && !working) {
                    Text(stringResource(R.string.auto_backup_disable), color = Gold)
                }
            }
            TextButton(onClick = { onExpandedChange(false) }, enabled = enabled && !working) {
                Text(stringResource(R.string.backup_help_close), color = Gold)
            }
        } else {
            BackupActionButton(
                stringResource(if (configuredFolder == null) R.string.backup_overview_configure else R.string.backup_overview_manage),
                onClick = { onExpandedChange(true) }, enabled = enabled && !working
            )
        }
    }

    folder?.let { destination ->
        AutomaticBackupPasswordDialog(folder = destination, onDismiss = { folder = null }) { password ->
            folder = null
            runAction {
                try {
                    if (!AutomaticBackup.configure(context, profile, destination, password)) {
                        schedulingFailed = true
                        return@runAction
                    }
                    AutomaticBackup.copy(context, profile)
                } finally {
                    password.fill('\u0000')
                }
            }
        }
    }
}

@Composable
private fun AutomaticBackupPasswordDialog(folder: Uri, onDismiss: () -> Unit, onConfirm: (CharArray) -> Unit) {
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    val valid = password.length >= MIN_NEW_BACKUP_PASSWORD_LENGTH && password == confirmation
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardBlue,
        title = { Text(stringResource(R.string.auto_backup_title), color = MainText) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.auto_backup_folder, AutomaticBackup.folderName(folder)), color = MainText)
                Text(stringResource(R.string.auto_backup_password_storage), color = SoftText)
                BackupPasswordField(password, { password = it }, showMinimum = true)
                BackupPasswordField(confirmation, { confirmation = it }, confirm = true)
                if (confirmation.isNotEmpty() && confirmation != password) {
                    Text(stringResource(R.string.backup_passwords_differ), color = Danger)
                }
                Text(stringResource(R.string.backup_password_no_recovery), color = MainText)
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(password.toCharArray()) }, enabled = valid) {
                Text(stringResource(R.string.auto_backup_enable))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), color = Gold) } }
    )
}
