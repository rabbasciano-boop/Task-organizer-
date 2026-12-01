package com.example.taskorganizer

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
internal fun SupportScreen(onBack: () -> Unit, launchEmail: ((Intent) -> Boolean)? = null) {
    val context = LocalContext.current
    val resources = LocalResources.current
    var showFallback by remember { mutableStateOf(false) }
    BackHandler(onBack = onBack)

    fun copyAddress() {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(resources.getString(R.string.support_email_label), SUPPORT_EMAIL))
        Toast.makeText(context, R.string.support_email_copied, Toast.LENGTH_SHORT).show()
    }

    PageColumn {
        TextButton(onClick = onBack, modifier = Modifier.align(Alignment.Start)) { Text(stringResource(R.string.back_to_settings), color = Gold) }
        Text(stringResource(R.string.settings_support_title), color = MainText, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Card(colors = CardDefaults.cardColors(containerColor = CardBlue), shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(R.string.support_intro), color = MainText, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.support_prefill_description), color = SoftText)
                Button(onClick = {
                    val intent = supportEmailIntent(resources, supportDiagnostics(context))
                    val opened = launchEmail?.invoke(intent) ?: runCatching { context.startActivity(intent); true }.getOrDefault(false)
                    if (!opened) showFallback = true
                }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("support_email_button"), colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = NightBlue)) {
                    Text(stringResource(R.string.support_write), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
    if (showFallback) {
        AlertDialog(
            onDismissRequest = { showFallback = false },
            modifier = Modifier.testTag("support_fallback_dialog"),
            containerColor = CardBlue,
            title = { Text(stringResource(R.string.support_no_email_title), color = MainText) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(stringResource(R.string.support_no_email_body), color = SoftText)
                    SelectionContainer { Text(SUPPORT_EMAIL, color = MainText, fontWeight = FontWeight.Bold) }
                    OutlinedButton(onClick = ::copyAddress, modifier = Modifier.heightIn(min = 48.dp).testTag("support_copy_address")) {
                        Text(stringResource(R.string.support_copy), color = Gold)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showFallback = false }) { Text(stringResource(R.string.support_close), color = Gold) } }
        )
    }
}
