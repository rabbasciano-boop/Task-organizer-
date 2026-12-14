package com.example.taskorganizer

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.taskorganizer.ui.theme.OrganizerTheme
import com.example.taskorganizer.ui.theme.SunsetDuskColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun SettingsHubScreen(signedInAccount: SignedInAccount?, onOpen: (String) -> Unit, onOpenPrivacy: () -> Unit) {
    PageColumn {
        Text(stringResource(R.string.settings_title), color = MainText, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(stringResource(R.string.settings_subtitle), color = SoftText)
        Card(colors = CardDefaults.cardColors(containerColor = CardBlue), shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
            Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(modifier = Modifier.size(38.dp).background(Success.copy(alpha = 0.18f), RoundedCornerShape(50)), contentAlignment = Alignment.Center) {
                    Text(signedInAccount?.email?.firstOrNull()?.uppercase() ?: "U", color = Success, fontWeight = FontWeight.Bold)
                }
                Column {
                    Text(signedInAccount?.displayName ?: stringResource(R.string.home_greeting_default_user), color = MainText, fontWeight = FontWeight.Bold)
                    Text(stringResource(if (signedInAccount == null) R.string.settings_guest else R.string.settings_google_connected), color = SoftText, fontSize = 12.sp)
                }
            }
        }
        Text(stringResource(R.string.settings_preferences), color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        SettingsNavigationCard("👤", stringResource(R.string.settings_account_title), stringResource(R.string.settings_account_subtitle)) { onOpen("account") }
        SettingsNavigationCard("✦", stringResource(R.string.settings_pro_title), stringResource(R.string.settings_pro_subtitle)) { onOpen("pro") }
        SettingsNavigationCard("🎨", stringResource(R.string.settings_appearance_title), stringResource(R.string.settings_appearance_subtitle)) { onOpen("appearance") }
        SettingsNavigationCard("⌂", stringResource(R.string.settings_home_title), stringResource(R.string.settings_home_subtitle)) { onOpen("home") }
        SettingsNavigationCard("🔒", stringResource(R.string.settings_security_title), stringResource(R.string.settings_security_subtitle)) { onOpen("security") }
        SettingsNavigationCard("ⓘ", stringResource(R.string.settings_information_title), stringResource(R.string.settings_information_subtitle)) { onOpen("information") }
        Text(stringResource(R.string.settings_help_section), color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        SettingsNavigationCard("ⓘ", stringResource(R.string.guide_title), stringResource(R.string.guide_subtitle)) { onOpen("howItWorks") }
        SettingsNavigationCard("▤", stringResource(R.string.settings_terms_title), stringResource(R.string.settings_content_preparing)) { onOpen("terms") }
        SettingsNavigationCard("▣", stringResource(R.string.settings_privacy_title), stringResource(R.string.settings_privacy_description), onOpenPrivacy)
        SettingsNavigationCard("?", stringResource(R.string.settings_support_title), stringResource(R.string.support_navigation_subtitle)) { onOpen("support") }
    }
}

@Composable
private fun SettingsNavigationCard(icon: String, title: String, subtitle: String, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().sunsetGlow(RoundedCornerShape(20.dp)).clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = CardBlue),
        shape = RoundedCornerShape(20.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(modifier = Modifier.size(38.dp).background(CardBlueLight, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                Text(icon, fontSize = 18.sp)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = MainText, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(subtitle, color = SoftText, fontSize = 12.sp)
            }
            Text("›", color = Gold, fontSize = 25.sp)
        }
    }
}

@Composable
internal fun AccountHubScreen(
    signedInAccount: SignedInAccount?,
    onBack: () -> Unit,
    onOpenProfile: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenPrivacy: () -> Unit,
    accountWorking: Boolean,
    onSignOut: (Boolean) -> Unit,
    onDeleteAccount: (Boolean) -> Unit,
    onDeleteGuestData: () -> Unit
) {
    BackHandler(onBack = onBack)
    PageColumn {
        TextButton(onClick = onBack, modifier = Modifier.align(Alignment.Start)) { Text(stringResource(R.string.back_to_settings), color = Gold) }
        Text(stringResource(R.string.settings_account_title), color = MainText, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(stringResource(R.string.account_subtitle), color = SoftText)
        signedInAccount?.let { account ->
            InfoCard(stringResource(R.string.account_signed_in, account.displayName), account.email, stringResource(R.string.account_google_connected))
        } ?: InfoCard(stringResource(R.string.settings_guest), stringResource(R.string.account_guest_description), stringResource(R.string.account_optional_access))
        Text(stringResource(R.string.account_management), color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        SettingsNavigationCard("👤", stringResource(R.string.account_profile_title), stringResource(R.string.account_profile_subtitle), onOpenProfile)
        SettingsNavigationCard("◈", stringResource(R.string.account_backup_title), stringResource(R.string.account_backup_subtitle), onOpenBackup)
        SettingsNavigationCard("▣", stringResource(R.string.account_privacy_title), stringResource(R.string.account_privacy_subtitle), onOpenPrivacy)
        if (signedInAccount != null) {
            AccountManagementActions(working = accountWorking, onSignOut = onSignOut, onDeleteAccount = onDeleteAccount)
        } else {
            GuestLocalDataDeletion(working = accountWorking, onDelete = onDeleteGuestData)
        }
    }
}

@Composable
internal fun AppearanceSettingsScreen(
    selectedTheme: OrganizerTheme,
    followSystemTheme: Boolean,
    onThemeChanged: (OrganizerTheme) -> Unit,
    onFollowSystemThemeChanged: (Boolean) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var soundsEnabled by remember { mutableStateOf(ThemeCompletionSound.isEnabled(context)) }
    BackHandler(onBack = onBack)
    PageColumn {
        TextButton(onClick = onBack, modifier = Modifier.align(Alignment.Start)) { Text(stringResource(R.string.back_to_settings), color = Gold) }
        Text(stringResource(R.string.settings_appearance_title), color = MainText, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(stringResource(R.string.appearance_subtitle), color = SoftText)
        Card(colors = CardDefaults.cardColors(containerColor = CardBlue), shape = RoundedCornerShape(20.dp)) {
            Row(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(stringResource(R.string.follow_phone_theme), color = MainText, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.follow_phone_theme_description), color = SoftText, fontSize = 13.sp)
                }
                Switch(checked = followSystemTheme, onCheckedChange = onFollowSystemThemeChanged)
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = CardBlue), shape = RoundedCornerShape(20.dp)) {
            Row(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(stringResource(R.string.completion_sounds), color = MainText, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.completion_sounds_description), color = SoftText, fontSize = 13.sp)
                }
                Switch(checked = soundsEnabled, onCheckedChange = { enabled -> soundsEnabled = enabled; ThemeCompletionSound.setEnabled(context, enabled) })
            }
        }
        Text(stringResource(R.string.light_themes), color = SoftText, fontSize = 13.sp)
        ThemeChoiceCard(OrganizerTheme.CARTA_DORATA, stringResource(R.string.theme_golden_paper), stringResource(R.string.theme_golden_paper_description), selectedTheme, onThemeChanged)
        ThemeChoiceCard(OrganizerTheme.AURORA_NORDIC, stringResource(R.string.theme_aurora_nordic), stringResource(R.string.theme_aurora_nordic_description), selectedTheme, onThemeChanged)
        ThemeChoiceCard(OrganizerTheme.ATELIER, stringResource(R.string.theme_atelier), stringResource(R.string.theme_atelier_description), selectedTheme, onThemeChanged)
        ThemeChoiceCard(OrganizerTheme.SUNSET_GLOW, stringResource(R.string.theme_sunset_glow), stringResource(R.string.theme_sunset_glow_description), selectedTheme, onThemeChanged)
        Text(stringResource(R.string.dark_themes), color = SoftText, fontSize = 13.sp)
        ThemeChoiceCard(OrganizerTheme.ORIGINAL_DARK, stringResource(R.string.theme_original_dark), stringResource(R.string.theme_original_dark_description), selectedTheme, onThemeChanged)
        ThemeChoiceCard(OrganizerTheme.AURORA_MIDNIGHT, stringResource(R.string.theme_aurora_midnight), stringResource(R.string.theme_aurora_midnight_description), selectedTheme, onThemeChanged)
        ThemeChoiceCard(OrganizerTheme.SUNSET_GLOW_DARK, stringResource(R.string.theme_sunset_glow_dark), stringResource(R.string.theme_sunset_glow_dark_description), selectedTheme, onThemeChanged)
        ThemeChoiceCard(OrganizerTheme.AGENDA_REALE, stringResource(R.string.theme_agenda_reale), stringResource(R.string.theme_agenda_reale_description), selectedTheme, onThemeChanged)
        Text(stringResource(R.string.theme_pro_testing_note), color = SoftText, fontSize = 13.sp)
    }
}

@Composable
internal fun HomeSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var hideWidgetTitles by remember { mutableStateOf(TaskWidgetUpdater.areTaskTitlesHidden(context)) }
    BackHandler(onBack = onBack)
    PageColumn {
        TextButton(onClick = onBack, modifier = Modifier.align(Alignment.Start)) { Text(stringResource(R.string.back_to_settings), color = Gold) }
        Text(stringResource(R.string.settings_home_title), color = MainText, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(stringResource(R.string.home_settings_subtitle), color = SoftText)
        InfoCard(stringResource(R.string.widget_home_title), stringResource(R.string.widget_home_description), stringResource(R.string.free))
        Card(colors = CardDefaults.cardColors(containerColor = CardBlue), shape = RoundedCornerShape(20.dp)) {
            Row(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(stringResource(R.string.hide_widget_titles), color = MainText, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.hide_widget_titles_description), color = SoftText, fontSize = 13.sp)
                }
                Switch(checked = hideWidgetTitles, onCheckedChange = { hidden ->
                    hideWidgetTitles = hidden
                    TaskWidgetUpdater.setTaskTitlesHidden(context, hidden)
                    scope.launch(Dispatchers.IO) { TaskWidgetUpdater.updateAll(context) }
                })
            }
        }
    }
}

@Composable
private fun ThemeChoiceCard(
    theme: OrganizerTheme,
    title: String,
    subtitle: String,
    selectedTheme: OrganizerTheme,
    onThemeChanged: (OrganizerTheme) -> Unit
) {
    val previewBackground = when (theme) {
        OrganizerTheme.ORIGINAL_DARK -> com.example.taskorganizer.ui.theme.ObsidianColors.surface
        OrganizerTheme.CARTA_DORATA -> Color(0xFFFFFDF8)
        OrganizerTheme.AURORA_MIDNIGHT -> Color(0xFF171E3A)
        OrganizerTheme.AURORA_NORDIC -> Color(0xFFF0F9F8)
        OrganizerTheme.ATELIER -> Color(0xFFF4F7FB)
        OrganizerTheme.SUNSET_GLOW -> Color(0xFFFFFCF9)
        OrganizerTheme.SUNSET_GLOW_DARK -> SunsetDuskColors.surface
        OrganizerTheme.AGENDA_REALE -> Color(0xFF230B2E)
    }
    val previewText = if (theme.isDark) Color(0xFFF8FAFC) else Color(0xFF14243B)
    val isPro = when (theme) {
        OrganizerTheme.ATELIER,
        OrganizerTheme.SUNSET_GLOW,
        OrganizerTheme.SUNSET_GLOW_DARK,
        OrganizerTheme.AGENDA_REALE -> true
        else -> false
    }
    val previewAccent = when (theme) {
        OrganizerTheme.ORIGINAL_DARK -> com.example.taskorganizer.ui.theme.ObsidianColors.gold
        OrganizerTheme.CARTA_DORATA -> Color(0xFF805C1D)
        OrganizerTheme.AURORA_MIDNIGHT -> Color(0xFF38BDF8)
        OrganizerTheme.AURORA_NORDIC -> Color(0xFF08766D)
        OrganizerTheme.ATELIER -> Color(0xFF2F639D)
        OrganizerTheme.SUNSET_GLOW -> Color(0xFFE85D3F)
        OrganizerTheme.SUNSET_GLOW_DARK -> SunsetDuskColors.accent
        OrganizerTheme.AGENDA_REALE -> Color(0xFFFF69B4)
    }
    Card(
        modifier = Modifier.fillMaxWidth().clickable { onThemeChanged(theme) },
        colors = CardDefaults.cardColors(containerColor = previewBackground),
        shape = RoundedCornerShape(20.dp),
        border = if (selectedTheme == theme) BorderStroke(2.dp, previewAccent) else null
    ) {
        Row(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(title, modifier = Modifier.weight(1f, fill = false), color = previewText, fontWeight = FontWeight.Bold)
                    if (isPro) {
                        Surface(color = previewAccent.copy(alpha = 0.18f), shape = RoundedCornerShape(8.dp)) {
                            Text(stringResource(R.string.theme_pro_badge), modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp), color = previewText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                Text(subtitle, color = previewText.copy(alpha = 0.72f), fontSize = 13.sp)
            }
            Switch(
                checked = selectedTheme == theme,
                onCheckedChange = { onThemeChanged(theme) },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = previewBackground,
                    checkedTrackColor = previewAccent,
                    checkedBorderColor = previewAccent,
                    uncheckedThumbColor = previewText.copy(alpha = 0.72f),
                    uncheckedTrackColor = previewBackground,
                    uncheckedBorderColor = previewAccent.copy(alpha = 0.72f)
                )
            )
        }
    }
}

@Composable
internal fun PinSetupDialog(
    security: AppSecurity,
    changing: Boolean,
    onDismiss: () -> Unit,
    onSave: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val resources = LocalResources.current
    var currentPin by remember { mutableStateOf("") }
    var newPin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var working by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardBlue,
        title = { Text(if (changing) stringResource(R.string.settingss_cambia_il_pin) else stringResource(R.string.settingss_crea_il_tuo_pin), color = MainText) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.settingss_usa_almeno_6_cifre_il_pin_non_verra_mai_salva), color = SoftText, fontSize = 13.sp)
                if (changing) {
                    PinField(stringResource(R.string.pin_current_label), currentPin) { currentPin = it }
                }
                PinField(stringResource(R.string.pin_new_label), newPin, showLengthHint = true) { newPin = it }
                PinField(stringResource(R.string.pin_confirm_new_label), confirmPin) { confirmPin = it }
                if (error.isNotBlank()) Text(error, color = Danger, fontSize = 13.sp)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (!newPin.matches(Regex("\\d{6,}"))) {
                    error = resources.getString(R.string.pin_validation_length)
                } else if (newPin != confirmPin) {
                    error = resources.getString(R.string.pin_validation_mismatch)
                } else {
                    working = true
                    scope.launch {
                        val verification = if (changing) withContext(Dispatchers.Default) { security.verifyPinWithRateLimit(currentPin) } else PinVerification.Verified
                        when (verification) {
                            PinVerification.Verified -> {
                                withContext(Dispatchers.Default) { security.setPin(newPin) }
                                working = false
                                onSave()
                            }
                            is PinVerification.Locked -> {
                                working = false
                                error = resources.getString(R.string.pin_validation_wait, formatLockDelay(resources, (verification.untilMillis - System.currentTimeMillis()).coerceAtLeast(0L)))
                            }
                            is PinVerification.Incorrect -> {
                                working = false
                                error = if (verification.delayMillis > 0) resources.getString(R.string.pin_validation_wait, formatLockDelay(resources, verification.delayMillis)) else resources.getString(R.string.pin_validation_current_wrong)
                            }
                        }
                    }
                }
            }, enabled = !working) { Text(if (working) stringResource(R.string.settingss_verifica) else stringResource(R.string.settingss_salva), color = Gold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.settingss_annulla), color = SoftText) } }
    )
}

@Composable
private fun PinField(label: String, value: String, showLengthHint: Boolean = false, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = { entered -> onChange(entered.filter(Char::isDigit).take(12)) },
        label = { Text(label) },
        placeholder = { Text(if (showLengthHint) stringResource(R.string.settingss_almeno_6_cifre) else "••••••") },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        colors = editorFieldColors(),
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
internal fun AppLockScreen(
    security: AppSecurity,
    biometricAvailable: Boolean,
    onUnlocked: () -> Unit,
    onRequestBiometric: ((Boolean, String?) -> Unit) -> Unit
) {
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var working by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val resources = LocalResources.current

    Box(
        modifier = Modifier.fillMaxSize().organizerBackground().clickable(onClick = {}),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            colors = CardDefaults.cardColors(containerColor = CardBlue),
            shape = RoundedCornerShape(28.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("✦", color = Gold, fontSize = 34.sp)
                Text(stringResource(R.string.settingss_task_organizer), color = MainText, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(stringResource(R.string.settingss_inserisci_il_pin_per_accedere_alle_tue_attivi), color = SoftText, textAlign = TextAlign.Center)
                PinField(stringResource(R.string.pin_label), pin) { pin = it }
                if (error.isNotBlank()) Text(error, color = Danger, fontSize = 13.sp, textAlign = TextAlign.Center)
                Button(
                    onClick = {
                        working = true
                        scope.launch {
                        when (val result = withContext(Dispatchers.Default) { security.verifyPinWithRateLimit(pin) }) {
                            PinVerification.Verified -> {
                                pin = ""
                                error = ""
                                onUnlocked()
                            }
                            is PinVerification.Incorrect -> {
                                error = if (result.delayMillis > 0) {
                                    resources.getString(R.string.pin_validation_wait, formatLockDelay(resources, result.delayMillis))
                                } else {
                                    resources.getString(R.string.pin_validation_wrong)
                                }
                            }
                            is PinVerification.Locked -> {
                                error = resources.getString(R.string.pin_validation_wait, formatLockDelay(resources, (result.untilMillis - System.currentTimeMillis()).coerceAtLeast(0L)))
                            }
                        }
                        working = false
                        }
                    },
                    enabled = !working,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = NightBlue)
                ) { Text(if (working) stringResource(R.string.settingss_verifica) else stringResource(R.string.settingss_sblocca), fontWeight = FontWeight.Bold) }
                if (biometricAvailable && security.isBiometricEnabled()) {
                    OutlinedButton(onClick = {
                        onRequestBiometric { success, message ->
                            if (success) onUnlocked() else error = message.orEmpty()
                        }
                    }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                        Text(stringResource(R.string.settingss_usa_impronta), color = Gold, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

private fun formatLockDelay(resources: android.content.res.Resources, milliseconds: Long): String {
    val seconds = ((milliseconds + 999) / 1000).coerceAtLeast(1)
    val value = if (seconds < 60) seconds else (seconds + 59) / 60
    return resources.getQuantityString(if (seconds < 60) R.plurals.pin_delay_seconds else R.plurals.pin_delay_minutes, value.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(), value)
}

