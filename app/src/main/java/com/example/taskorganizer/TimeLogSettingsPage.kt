package com.example.taskorganizer

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import java.util.Locale

@Composable
internal fun TimeLogSettingsPage(settings: WorkLogSettings, onSaveSettings: (WorkLogSettings) -> Unit) {
    val accent = timeLogActionColor()
    var pendingDeleteId by rememberSaveable { mutableStateOf<String?>(null) }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            Modifier.widthIn(max = 600.dp).fillMaxSize().imePadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "hourly-rate") {
                HourlyRateCard(settings.hourlyRateCents, accent) { cents ->
                    onSaveSettings(settings.copy(hourlyRateCents = cents))
                }
            }
            item(key = "presets-title") {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SettingsHeading(stringResource(R.string.time_log_turni_preimpostati))
                    Text(stringResource(R.string.time_log_crea_fasce_rapide_per_l_inserimento_con_un_to), color = SoftText, style = MaterialTheme.typography.bodySmall)
                }
            }
            if (settings.presets.isNotEmpty()) {
                item(key = "presets") {
                    Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = CardBlue)) {
                        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                            settings.presets.forEachIndexed { index, preset ->
                                if (index > 0) HorizontalDivider(color = SoftText.copy(alpha = .23f))
                                Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(preset.name, color = MainText, fontWeight = FontWeight.Bold)
                                        val pause = if (preset.breakMinutes > 0) stringResource(R.string.timelog_preset_break_suffix, preset.breakMinutes) else ""
                                        Text(
                                            stringResource(R.string.timelog_time_range, preset.startTime, preset.endTime, pause),
                                            color = SoftText,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                    IconButton(onClick = { pendingDeleteId = preset.id }) {
                                        Icon(
                                            painterResource(R.drawable.ic_delete),
                                            stringResource(R.string.timelog_delete_shift_accessibility, preset.name),
                                            tint = Danger
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item(key = "new-shift") { NewShiftCard(accent) { preset -> onSaveSettings(settings.copy(presets = settings.presets + preset)) } }
            item(key = "backup-note") { ProtectedDataNote() }
        }
    }

    settings.presets.firstOrNull { it.id == pendingDeleteId }?.let { preset ->
        AlertDialog(
            onDismissRequest = { pendingDeleteId = null },
            containerColor = CardBlue,
            title = { Text(stringResource(R.string.time_log_eliminare, preset.name), color = MainText) },
            text = { Text(stringResource(R.string.time_log_il_turno_rapido_non_sara_piu_disponibile_nell), color = SoftText) },
            dismissButton = { TextButton(onClick = { pendingDeleteId = null }) { Text(stringResource(R.string.time_log_annulla), color = SoftText) } },
            confirmButton = {
                TextButton(onClick = {
                    onSaveSettings(settings.copy(presets = settings.presets.filterNot { it.id == preset.id }))
                    pendingDeleteId = null
                }) { Text(stringResource(R.string.time_log_elimina), color = Danger) }
            }
        )
    }
}

@Composable
private fun HourlyRateCard(hourlyRateCents: Long, accent: Color, onSave: (Long) -> Unit) {
    val locale = organizerLocale(LocalResources.current.configuration.locales[0] ?: Locale.ITALIAN)
    var rate by rememberSaveable(hourlyRateCents, locale.toLanguageTag()) { mutableStateOf(formatAmountForInput(hourlyRateCents, locale)) }
    var invalid by rememberSaveable { mutableStateOf(false) }
    Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = CardBlue)) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val title: @Composable (Modifier) -> Unit = { modifier ->
                Column(modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    SettingsHeading(stringResource(R.string.time_log_tariffa_oraria_2))
                    Text(stringResource(R.string.time_log_usata_per_calcolare_automaticamente_i_guadagn), color = SoftText, style = MaterialTheme.typography.bodySmall)
                }
            }
            val form: @Composable (Modifier) -> Unit = { modifier ->
                Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = rate,
                        onValueChange = { rate = it; invalid = false },
                        label = { Text(stringResource(R.string.time_log_tariffa_ora)) },
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        isError = invalid,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        colors = editorFieldColors()
                    )
                    Button(
                        onClick = {
                            val cents = parseAmountCents(rate, locale)
                            invalid = cents == null
                            if (cents != null) onSave(cents)
                        },
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White)
                    ) { Text(stringResource(R.string.time_log_salva)) }
                }
            }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                if (maxWidth < 300.dp || LocalDensity.current.fontScale > 1.25f) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        title(Modifier.fillMaxWidth())
                        form(Modifier.fillMaxWidth())
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        title(Modifier.weight(1f))
                        form(Modifier.weight(1.25f))
                    }
                }
            }
            if (invalid) Text(stringResource(R.string.timelog_validation_rate), color = Danger, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun NewShiftCard(accent: Color, onAdd: (WorkShiftPreset) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var start by rememberSaveable { mutableStateOf("09:00") }
    var end by rememberSaveable { mutableStateOf("18:00") }
    var pause by rememberSaveable { mutableStateOf("0") }
    Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = CardBlue)) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsHeading(stringResource(R.string.time_log_aggiungi_nuovo_turno_rapido))
            EntryFieldsRow(
                firstWeight = 1.9f,
                first = { modifier ->
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(stringResource(R.string.time_log_nome_turno)) },
                        modifier = modifier,
                        singleLine = true,
                        colors = compactEditorFieldColors()
                    )
                },
                second = { modifier ->
                    OutlinedTextField(
                        value = pause,
                        onValueChange = { pause = it.filter(Char::isDigit) },
                        label = { Text(stringResource(R.string.time_log_pausa_min)) },
                        modifier = modifier,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        colors = compactEditorFieldColors()
                    )
                }
            )
            EntryFieldsRow(
                first = { modifier -> TimeLogTimeField(start, stringResource(R.string.timelog_shift_start), { start = it }, modifier, compactPicker = true) },
                second = { modifier -> TimeLogTimeField(end, stringResource(R.string.timelog_shift_end), { end = it }, modifier, compactPicker = true) }
            )
            val startTime = normalizeTime(start)
            val endTime = normalizeTime(end)
            Button(
                onClick = {
                    if (name.isNotBlank() && startTime != null && endTime != null) {
                        onAdd(WorkShiftPreset(name = name.trim(), startTime = startTime, endTime = endTime, breakMinutes = (pause.toIntOrNull() ?: 0).coerceIn(0, 480)))
                        name = ""
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White)
            ) { Text(stringResource(R.string.time_log_aggiungi_turno)) }
        }
    }
}

@Composable
private fun SettingsHeading(title: String) {
    Text(title, Modifier.semantics { heading() }, color = MainText, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
}

@Composable
private fun ProtectedDataNote() {
    val title = stringResource(R.string.time_log_dati_protetti)
    val body = stringResource(R.string.time_log_le_registrazioni_del_registro_ore_sono_gia_in)
    Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(painterResource(R.drawable.ic_nav_privacy), null, Modifier.size(16.dp), tint = Gold)
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(color = Gold, fontWeight = FontWeight.SemiBold)) { append(title) }
                append(" • ")
                append(body)
            },
            color = SoftText,
            style = MaterialTheme.typography.bodySmall
        )
    }
}
