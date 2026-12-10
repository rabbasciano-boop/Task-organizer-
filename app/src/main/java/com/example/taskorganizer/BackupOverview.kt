package com.example.taskorganizer

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import java.text.DateFormat
import java.util.Date

@Composable
internal fun BackupStatusCard(lastVerifiedAt: Long?, source: BackupCopySource?) {
    val accent = Gold
    val foreground = if (accent.luminance() > 0.179f) Color(0xFF0F172A) else Color.White
    val shape = RoundedCornerShape(20.dp)
    Row(
        Modifier.fillMaxWidth()
            .background(Brush.linearGradient(listOf(accent, lerp(accent, foreground, 0.05f))), shape)
            .padding(14.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        BackupIcon(R.drawable.ic_nav_privacy, foreground, foreground.copy(alpha = 0.14f))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(R.string.backup_overview_last_copy), color = foreground, style = MaterialTheme.typography.labelLarge)
            val date = lastVerifiedAt?.let {
                DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, LocalResources.current.configuration.locales[0])
                    .format(Date(it))
            }
            Text(date ?: stringResource(R.string.backup_overview_no_copy), color = foreground,
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            if (date != null && source != null) {
                val label = when (source) {
                    BackupCopySource.MANUAL -> R.string.backup_overview_manual_source
                    BackupCopySource.DRIVE -> R.string.backup_overview_drive_source
                    BackupCopySource.AUTOMATIC -> R.string.backup_overview_automatic_source
                }
                Text(stringResource(label), color = foreground, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
internal fun BackupActionCard(
    @DrawableRes icon: Int,
    @StringRes title: Int,
    description: String,
    pro: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = CardBlue),
        border = BorderStroke(1.dp, Gold.copy(alpha = 0.24f))
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Top) {
                BackupIcon(icon, Gold, Gold.copy(alpha = 0.12f))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(stringResource(title), color = MainText, style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
                        if (pro) Text(
                            stringResource(R.string.backup_overview_pro), color = Gold,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.background(Gold.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 8.dp, vertical = 3.dp).align(Alignment.CenterVertically)
                        )
                    }
                    Text(description, color = SoftText, style = MaterialTheme.typography.bodySmall)
                }
            }
            content()
        }
    }
}

@Composable
private fun BackupIcon(@DrawableRes icon: Int, tint: Color, fill: Color) {
    Box(Modifier.size(38.dp).background(fill, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
        Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(20.dp), tint = tint)
    }
}

@Composable
internal fun BackupActionButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    primary: Boolean = false
) {
    val size = modifier.fillMaxWidth().heightIn(min = 48.dp)
    val shape = RoundedCornerShape(14.dp)
    if (primary) {
        val foreground = if (Gold.luminance() > 0.179f) Color(0xFF0F172A) else Color.White
        Button(onClick, size, enabled = enabled, shape = shape,
            colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = foreground)) {
            Text(label, fontWeight = FontWeight.SemiBold)
        }
    } else {
        OutlinedButton(onClick, size, enabled = enabled, shape = shape,
            border = BorderStroke(1.dp, Gold.copy(alpha = if (enabled) 0.34f else 0.16f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = Gold)) {
            Text(label, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
internal fun BackupPasswordField(value: String, onChange: (String) -> Unit, confirm: Boolean = false,
    showMinimum: Boolean = false, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = value, onValueChange = onChange,
        label = { Text(stringResource(if (confirm) R.string.backup_ripeti_la_password else R.string.backup_password_del_backup)) },
        placeholder = if (showMinimum) ({ Text(stringResource(R.string.backup_password_min_hint)) }) else null,
        singleLine = true, shape = RoundedCornerShape(14.dp), modifier = modifier.fillMaxWidth(),
        visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        colors = editorFieldColors()
    )
}

@Composable
internal fun BackupDestinationChoices(enabled: Boolean = true, onSelect: (String) -> Unit) {
    BackupActionButton(stringResource(R.string.backup_destination_phone), { onSelect("phone") },
        Modifier.testTag("backup_destination_phone"), enabled = enabled)
    BackupActionButton(stringResource(R.string.backup_destination_cloud), { onSelect("cloud") },
        Modifier.testTag("backup_destination_cloud"), enabled = enabled)
}
