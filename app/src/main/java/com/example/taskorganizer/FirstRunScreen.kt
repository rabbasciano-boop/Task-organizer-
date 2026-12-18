package com.example.taskorganizer

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun FirstRunProgress(step: Int, back: (() -> Unit)? = null) {
    Box(Modifier.fillMaxWidth().height(48.dp), contentAlignment = Alignment.Center) {
        if (back != null) IconButton(back, Modifier.align(Alignment.CenterStart)) {
            Icon(painterResource(R.drawable.ic_arrow_right), stringResource(R.string.settings_back), Modifier.rotate(180f), tint = MainText)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (i in 1..4) Box(Modifier.size(if (i == step) 25.dp else 7.dp, 7.dp)
                .background(Gold.copy(alpha = if (i == step) 1f else .24f), RoundedCornerShape(8.dp)))
        }
    }
}

@Composable
private fun FirstRunPage(content: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize().organizerBackground().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 480.dp).fillMaxSize().verticalScroll(rememberScrollState()).padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(15.dp), content = content)
    }
}

@Composable
private fun Heading(title: Int, subtitle: Int) {
    Text(stringResource(title), color = MainText, fontWeight = FontWeight.Bold,
        style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
    Text(stringResource(subtitle), color = SoftText, textAlign = TextAlign.Center)
}

@Composable
private fun PrimaryAction(text: Int, enabled: Boolean = true, click: () -> Unit) {
    Button(click, Modifier.fillMaxWidth().heightIn(min = 52.dp), enabled = enabled,
        shape = RoundedCornerShape(16.dp), colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = NightBlue)) {
        Text(stringResource(text), fontWeight = FontWeight.Bold)
    }
}

@Composable
internal fun FirstRunScreen(working: Boolean, message: String?, signedIn: Boolean, onGoogle: () -> Unit, onFinish: () -> Unit, resumeGoogle: Boolean = false) {
    var step by rememberSaveable { mutableIntStateOf(1) }
    val back: () -> Unit = { if (!working && step > 1) step-- }
    BackHandler(step > 1, back)
    LaunchedEffect(step, signedIn, working) {
        if ((step == 3 || resumeGoogle) && signedIn && !working) onFinish()
    }
    if (step == 2) {
        PrivacyConsentScreen(onContinueAsGuest = { step = 3 }, onBack = back)
        return
    }
    key(step) {
        FirstRunPage {
            FirstRunProgress(step, if (step == 3 && !working) back else null)
            if (step == 1) Text(stringResource(R.string.onboardings_task_organizer).uppercase(),
                color = Gold, fontWeight = FontWeight.Bold, letterSpacing = 2.sp, fontSize = 12.sp)
            Spacer(Modifier.weight(1f))
            Image(painterResource(R.drawable.ic_launcher_artwork_transparent), null,
                Modifier.size(if (step == 1) 185.dp else 108.dp))
            if (step == 1) {
                Heading(R.string.first_run_title, R.string.first_run_body)
                Spacer(Modifier.weight(1f))
                PrimaryAction(R.string.first_run_begin) { step = 2 }
                Text(stringResource(R.string.first_run_optional), color = SoftText, fontSize = 13.sp)
            } else {
                Heading(R.string.first_run_choose, R.string.first_run_profile)
                OutlinedButton(onGoogle, Modifier.fillMaxWidth().heightIn(min = 52.dp), enabled = !working && !signedIn,
                    shape = RoundedCornerShape(16.dp), colors = ButtonDefaults.outlinedButtonColors(containerColor = CardBlue, contentColor = MainText)) {
                    Text(stringResource(R.string.accounts_accedi_con_google), fontWeight = FontWeight.Bold)
                }
                PrimaryAction(R.string.onboardings_continua_come_ospite, !working && !signedIn, onFinish)
                if (working) CircularProgressIndicator(color = Gold, modifier = Modifier.size(24.dp))
                if (message != null && !working) Text(message, color = SoftText)
                Text(stringResource(R.string.first_run_later), color = SoftText, fontSize = 13.sp, textAlign = TextAlign.Center)
                Spacer(Modifier.weight(1f))
                Card(colors = CardDefaults.cardColors(containerColor = CardBlue), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.padding(16.dp)) {
                        Text(stringResource(R.string.first_run_separate), color = MainText, fontWeight = FontWeight.Bold)
                        Text(stringResource(R.string.first_run_guest), color = SoftText, fontSize = 14.sp)
                    }
                }
            }
        }
    }
}

@Composable
internal fun FirstRunNotifications(onEnable: () -> Unit) {
    FirstRunPage {
        FirstRunProgress(4)
        Heading(R.string.notification_setup_title, R.string.notification_setup_description)
        Spacer(Modifier.weight(1f))
        InfoCard(stringResource(R.string.notification_setup_reminders_title),
            stringResource(R.string.notification_setup_reminders_description), stringResource(R.string.notification_setup_reminders_note))
        InfoCard(stringResource(R.string.notification_setup_control_title),
            stringResource(R.string.notification_setup_control_description), stringResource(R.string.notification_setup_control_note))
        Spacer(Modifier.weight(1f))
        PrimaryAction(R.string.notification_setup_button, click = onEnable)
    }
}
