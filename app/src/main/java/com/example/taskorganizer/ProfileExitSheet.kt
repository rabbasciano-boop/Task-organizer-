package com.example.taskorganizer

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import com.example.taskorganizer.ui.theme.OrganizerPalette
import com.example.taskorganizer.ui.theme.OrganizerTheme

@Composable
internal fun DrawerExit(working: Boolean, onExit: (Boolean) -> Unit) {
    var visible by remember { mutableStateOf(false) }
    val (fill, text, outline) = when (OrganizerPalette.currentTheme) {
        OrganizerTheme.AURORA_NORDIC -> Triple(Color(0xFFFFE4E7), Color(0xFF991B35), Color(0xFFC35A6C))
        OrganizerTheme.AURORA_MIDNIGHT -> Triple(Color(0xFF52263D), Color(0xFFFFD1D8), Color(0xFFE88AA3))
        else -> Triple(Danger.copy(alpha = .08f), Danger, Danger.copy(alpha = .4f))
    }
    OutlinedButton(
        onClick = { visible = true }, enabled = !working,
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, outline),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = text, containerColor = fill)
    ) {
        Icon(painterResource(R.drawable.ic_profile_exit), null)
        Spacer(Modifier.width(12.dp))
        Text(stringResource(R.string.account_sign_out), Modifier.weight(1f), fontWeight = FontWeight.Bold)
    }
    if (visible) ProfileExitSheet(working, { visible = false }) {
        visible = false
        onExit(it)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ProfileExitSheet(working: Boolean, dismiss: () -> Unit, exit: (Boolean) -> Unit) {
    var confirm by remember { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = dismiss, containerColor = CardBlue,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(if (confirm) R.string.exit_remove_title else R.string.account_sign_out_title),
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MainText)
            Text(stringResource(if (confirm) R.string.exit_remove_info else R.string.exit_keep_info), color = SoftText)
            if (!confirm) Button(onClick = { exit(false) }, enabled = !working,
                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = if (Gold.luminance() > .179f) androidx.compose.ui.graphics.Color.Black else androidx.compose.ui.graphics.Color.White)
            ) { Text(stringResource(R.string.exit_keep)) }
            key(confirm) {
                OutlinedButton(onClick = { if (confirm) exit(true) else confirm = true }, enabled = !working,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
                    border = BorderStroke(1.dp, Danger.copy(alpha = .45f))) {
                    Text(stringResource(if (confirm) R.string.exit_remove_confirm else R.string.exit_remove), color = Danger)
                }
            }
            TextButton(onClick = dismiss, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.cancel), color = MainText)
            }
        }
    }
}
