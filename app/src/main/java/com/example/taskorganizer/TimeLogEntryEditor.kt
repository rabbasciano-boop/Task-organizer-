package com.example.taskorganizer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.time.LocalDate

@Composable
internal fun TimeLogEntryEditor(
    existing: WorkLogEntry?,
    resetToken: Int,
    settings: WorkLogSettings,
    showLiveTimer: Boolean,
    onModeSelected: (Boolean) -> Unit,
    activeTimerStartedAt: Long?,
    activeTimerAutoStop: WorkTimerAutoStop?,
    notificationPermissionAllowed: Boolean,
    timerSaving: Boolean,
    savedTimerEntry: WorkLogEntry?,
    timerSegmentCount: Int,
    onEditSavedTimer: (WorkLogEntry) -> Unit,
    onStartTimer: (Int, String) -> Unit,
    onTimerDraftChanged: (Long, Int, String) -> Unit,
    onStopTimer: (Long, Int, String) -> Unit,
    onSave: (WorkLogEntry) -> Unit,
    onCancel: () -> Unit,
    showAbsence: Boolean = false,
    onAbsenceSelected: () -> Unit = {},
    absenceEditor: (@Composable () -> Unit)? = null
) {
    val seed = remember(existing?.id, resetToken) {
        existing ?: WorkLogEntry(date = LocalDate.now().toString(), startTime = "09:00", endTime = "18:00", breakMinutes = 60)
    }
    var date by rememberSaveable(seed.id, resetToken) { mutableStateOf(formatItalianDate(seed.date)) }
    var start by rememberSaveable(seed.id, resetToken) { mutableStateOf(seed.startTime) }
    var end by rememberSaveable(seed.id, resetToken) { mutableStateOf(seed.endTime) }
    var pause by rememberSaveable(seed.id, resetToken) { mutableStateOf(seed.breakMinutes.toString()) }
    var notes by rememberSaveable(seed.id, resetToken) { mutableStateOf(seed.notes) }
    var invalid by rememberSaveable(resetToken) { mutableStateOf(false) }
    var timerPause by rememberSaveable(activeTimerStartedAt) {
        mutableStateOf((activeTimerAutoStop?.breakMinutes ?: 60).toString())
    }
    var timerNotes by rememberSaveable(activeTimerStartedAt) { mutableStateOf(activeTimerAutoStop?.notes.orEmpty()) }
    val timerBreakMinutes = timerPause.workBreakMinutes()
    val parsedDate = parseItalianDate(date)
    val normalizedStart = normalizeTime(start)
    val normalizedEnd = normalizeTime(end)
    val minutes = if (normalizedStart != null && normalizedEnd != null) {
        workMinutes(normalizedStart, normalizedEnd, pause.workBreakMinutes())
    } else 0
    val actionColor = timeLogActionColor()
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            Modifier.widthIn(max = 600.dp).fillMaxSize().imePadding(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "mode") {
                TimeLogPillSelector(
                    selectedIndex = if (showAbsence) 2 else if (showLiveTimer) 1 else 0,
                    labels = if (absenceEditor == null) listOf(R.string.timelog_entry_manual, R.string.time_log_timer_dal_vivo)
                    else listOf(R.string.timelog_entry_manual, R.string.time_log_timer_dal_vivo, R.string.timelog_absence_mode),
                    track = CardBlue,
                    selection = actionColor,
                    selectedText = Color.White,
                    unselectedText = MainText,
                    onSelected = { if (it == 2) onAbsenceSelected() else onModeSelected(it == 1) }
                )
            }
            if (showAbsence && absenceEditor != null) {
                item(key = "absence") { absenceEditor() }
            } else if (showLiveTimer) {
                item(key = "timer") {
                    LiveTimerCard(
                        startedAt = activeTimerStartedAt,
                        autoStop = activeTimerAutoStop,
                        permissionAllowed = notificationPermissionAllowed,
                        saving = timerSaving,
                        pause = timerPause,
                        notes = timerNotes,
                        onPauseChange = {
                            timerPause = it
                            activeTimerStartedAt?.let { started -> onTimerDraftChanged(started, it.workBreakMinutes(), timerNotes) }
                        },
                        onNotesChange = {
                            timerNotes = it
                            activeTimerStartedAt?.let { started -> onTimerDraftChanged(started, timerBreakMinutes, it) }
                        },
                        onStart = { onStartTimer(timerBreakMinutes, timerNotes.trim()) },
                        onStop = { activeTimerStartedAt?.let { onStopTimer(it, timerBreakMinutes, timerNotes.trim()) } }
                    )
                }
                if (savedTimerEntry != null) item(key = "saved-timer") {
                    Card(colors = CardDefaults.cardColors(containerColor = CardBlue)) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            val message = if (timerSegmentCount > 1) {
                                pluralStringResource(R.plurals.timelog_entry_timer_saved_segments, timerSegmentCount, timerSegmentCount)
                            } else stringResource(R.string.timelog_entry_timer_saved)
                            Text(message, color = Success, fontWeight = FontWeight.Bold)
                            TextButton(onClick = { onEditSavedTimer(savedTimerEntry) }) {
                                Text(stringResource(R.string.time_log_modifica), color = Gold)
                            }
                        }
                    }
                }
            } else {
                if (settings.presets.isNotEmpty()) item(key = "presets") {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(stringResource(R.string.time_log_turni_preimpostati), fontWeight = FontWeight.SemiBold, color = MainText)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            settings.presets.forEach { preset ->
                                AssistChip(
                                    onClick = {
                                        start = preset.startTime
                                        end = preset.endTime
                                        pause = preset.breakMinutes.toString()
                                        invalid = false
                                    },
                                    label = {
                                        Text(
                                            stringResource(R.string.timelog_entry_shift, preset.name, preset.startTime, preset.endTime),
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    },
                                    shape = CircleShape,
                                    colors = AssistChipDefaults.assistChipColors(containerColor = CardBlue, labelColor = MainText),
                                    border = null
                                )
                            }
                        }
                    }
                }
                item(key = "manual") {
                    Card(shape = RoundedCornerShape(26.dp), colors = CardDefaults.cardColors(containerColor = CardBlue)) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    stringResource(if (existing == null) R.string.time_log_registra_giornata else R.string.time_log_modifica_giornata),
                                    Modifier.weight(1f), color = MainText, style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                if (existing != null) TextButton(onClick = onCancel) {
                                    Text(stringResource(R.string.time_log_chiudi), color = SoftText)
                                }
                            }
                            val timeLabel = stringResource(R.string.time_log_totale_netto)
                            val duration = formatWorkMinutes(minutes)
                            val isOvernight = normalizedStart != null && normalizedEnd != null && isOvernightWorkShift(normalizedStart, normalizedEnd)
                            val total = stringResource(
                                R.string.timelog_entry_total,
                                timeLabel,
                                if (isOvernight) stringResource(R.string.timelog_work_minutes_overnight, duration) else duration,
                                localizedCurrency(workEarningsCents(minutes, settings.hourlyRateCents))
                            )
                            EntryFieldsRow(firstWeight = 1.65f,
                                first = { modifier ->
                                    OutlinedTextField(
                                        value = date, onValueChange = { date = it; invalid = false },
                                        label = { Text(stringResource(R.string.timelog_entry_date)) },
                                        placeholder = { Text(stringResource(R.string.timelog_entry_date_format)) },
                                        modifier = modifier, singleLine = true, colors = editorFieldColors()
                                    )
                                },
                                second = { modifier ->
                                    WorkPauseField(pause, { pause = it; invalid = false }, modifier)
                                }
                            )
                            EntryFieldsRow(
                                first = { modifier ->
                                    TimeLogTimeField(start, stringResource(R.string.editor_start_time), { start = it; invalid = false }, modifier, compactPicker = true)
                                },
                                second = { modifier ->
                                    TimeLogTimeField(end, stringResource(R.string.editor_end_time), { end = it; invalid = false }, modifier, compactPicker = true)
                                }
                            )
                            WorkNotesField(notes, { notes = it })
                            if (invalid) {
                                Text(stringResource(R.string.timelog_validation_date_time), color = Danger, style = MaterialTheme.typography.bodySmall)
                            }
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(total, Modifier.weight(1f), color = MainText, fontWeight = FontWeight.Bold)
                                Button(
                                    onClick = {
                                        if (parsedDate == null || normalizedStart == null || normalizedEnd == null || normalizedStart == normalizedEnd) {
                                            invalid = true
                                        } else onSave(seed.copy(
                                            date = parsedDate.toString(), startTime = normalizedStart, endTime = normalizedEnd,
                                            breakMinutes = pause.workBreakMinutes(), notes = notes.trim()
                                        ))
                                    },
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = actionColor, contentColor = Color.White)
                                ) { Text(stringResource(R.string.time_log_salva)) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun EntryFieldsRow(
    firstWeight: Float = 1f,
    first: @Composable (Modifier) -> Unit,
    second: @Composable (Modifier) -> Unit
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth < 250.dp || LocalDensity.current.fontScale > 1.3f) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                first(Modifier.fillMaxWidth())
                second(Modifier.fillMaxWidth())
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                first(Modifier.weight(firstWeight))
                second(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun LiveTimerCard(
    startedAt: Long?,
    autoStop: WorkTimerAutoStop?,
    permissionAllowed: Boolean,
    saving: Boolean,
    pause: String,
    notes: String,
    onPauseChange: (String) -> Unit,
    onNotesChange: (String) -> Unit,
    onStart: () -> Unit,
    onStop: () -> Unit
) {
    val elapsed = rememberElapsed(startedAt, autoStop)
    Card(shape = RoundedCornerShape(26.dp), colors = CardDefaults.cardColors(containerColor = CardBlue)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(stringResource(R.string.time_log_timbra_entrata_e_uscita_in_tempo_reale), color = SoftText)
            Text(
                stringResource(if (startedAt == null) R.string.time_log_in_attesa else R.string.time_log_in_corso_2),
                color = if (startedAt == null) SoftText else Success,
                fontWeight = FontWeight.Bold
            )
            Text(
                formatElapsed(elapsed),
                Modifier.fillMaxWidth().background(CardBlueLight, RoundedCornerShape(16.dp)).padding(12.dp),
                color = MainText, style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center, fontWeight = FontWeight.Bold
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onStart, enabled = startedAt == null && !saving, modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Success, contentColor = NightBlue)
                ) { Text(stringResource(R.string.time_log_timbra_entrata), textAlign = TextAlign.Center) }
                Button(
                    onClick = onStop, enabled = startedAt != null && !saving, modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(containerColor = Danger, contentColor = MainText)
                ) { Text(stringResource(if (saving) R.string.time_log_salvataggio else R.string.time_log_timbra_uscita), textAlign = TextAlign.Center) }
            }
            WorkPauseField(pause, onPauseChange, Modifier.fillMaxWidth())
            WorkNotesField(notes, onNotesChange)
            Text(
                stringResource(if (startedAt != null && autoStop == null) R.string.work_timer_legacy_explanation else R.string.work_timer_auto_explanation),
                color = SoftText, style = MaterialTheme.typography.bodySmall
            )
            if (!permissionAllowed) {
                Text(stringResource(R.string.work_timer_notifications_disabled), color = SoftText, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun WorkPauseField(value: String, onChange: (String) -> Unit, modifier: Modifier) {
    OutlinedTextField(
        value = value, onValueChange = { onChange(it.filter(Char::isDigit)) },
        label = { Text(stringResource(R.string.time_log_pausa_min)) },
        modifier = modifier, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        colors = editorFieldColors()
    )
}

@Composable
private fun WorkNotesField(value: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value, onValueChange = onChange,
        label = { Text(stringResource(R.string.time_log_note_attivita_svolta)) },
        placeholder = { Text(stringResource(R.string.time_log_es_riunione_progetto_consegna)) },
        modifier = Modifier.fillMaxWidth(), minLines = 2, maxLines = 4,
        colors = editorFieldColors()
    )
}

private fun String.workBreakMinutes(): Int = (toIntOrNull() ?: 0).coerceIn(0, 480)
