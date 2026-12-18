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

@Composable
internal fun DrawerExit(working: Boolean, onExit: (Boolean) -> Unit) {
    var visible by remember { mutableStateOf(false) }
    OutlinedButton(
        onClick = { visible = true }, enabled = !working,
        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Danger.copy(alpha = .4f)),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = Danger, containerColor = Danger.copy(alpha = .08f))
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
