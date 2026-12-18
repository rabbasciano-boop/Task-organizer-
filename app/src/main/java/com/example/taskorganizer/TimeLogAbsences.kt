package com.example.taskorganizer

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID

@StringRes
private fun WorkAbsenceKind.label(): Int = when (this) {
    WorkAbsenceKind.HOLIDAY -> R.string.timelog_absence_holiday
    WorkAbsenceKind.LEAVE -> R.string.timelog_absence_leave
    WorkAbsenceKind.SICK -> R.string.timelog_absence_sick
    WorkAbsenceKind.OTHER -> R.string.timelog_absence_other
}

@Composable
internal fun AbsenceEditor(
    absences: List<WorkAbsence>, entries: List<WorkLogEntry>,
    existing: WorkAbsence?,
    referenceDate: LocalDate,
    onSave: (WorkAbsence, (Boolean) -> Unit) -> Unit,
    onDelete: (String, (Boolean) -> Unit) -> Unit
) {
    val id = rememberSaveable { existing?.id ?: UUID.randomUUID().toString() }
    val initialKind = existing?.kind ?: WorkAbsenceKind.HOLIDAY
    var kind by rememberSaveable { mutableStateOf(initialKind.name) }
    var hourly by rememberSaveable { mutableStateOf(existing?.isHourly ?: false) }
    var start by rememberSaveable { mutableStateOf(formatItalianDate((existing?.firstDay ?: referenceDate).toString())) }
    var end by rememberSaveable { mutableStateOf(formatItalianDate((existing?.lastDay ?: referenceDate).toString())) }
    var from by rememberSaveable { mutableStateOf(existing?.fromTime?.toString() ?: "14:00") }
    var to by rememberSaveable { mutableStateOf(existing?.toTime?.toString() ?: "16:00") }
    var notes by rememberSaveable { mutableStateOf(existing?.notes.orEmpty()) }
    var showErrors by rememberSaveable { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }

    val firstDay = parseItalianDate(start)
    val lastDay = if (hourly) firstDay else parseItalianDate(end)
    val fromTime = if (hourly) normalizeTime(from)?.let(LocalTime::parse) else null
    val toTime = if (hourly) normalizeTime(to)?.let(LocalTime::parse) else null
    val dateInvalid = firstDay == null || lastDay == null || lastDay < firstDay || firstDay.year !in 1..9999 || lastDay.year !in 1..9999
    val timeInvalid = hourly && (fromTime == null || toTime == null || fromTime == toTime ||
        (toTime < fromTime && toTime != LocalTime.MIDNIGHT))
    val candidate = if (firstDay != null && lastDay != null && !dateInvalid && !timeInvalid) {
        WorkAbsence(WorkAbsenceKind.valueOf(kind), firstDay, lastDay, fromTime, toTime, notes.trim(), id)
    } else null
    val outsideLimits = candidate != null && !candidate.withinEditorLimits(LocalDate.now())
    var pending by remember { mutableStateOf<WorkAbsence?>(null) }
    pending?.let { item ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { pending = null }, containerColor = CardBlue,
            text = { Text(stringResource(R.string.absence_overlap), color = MainText) },
            confirmButton = { androidx.compose.material3.TextButton({
                pending = null
                saving = true
                onSave(item) { saving = false }
            }) { Text(stringResource(R.string.task_editor_conferma), color = Gold) } },
            dismissButton = { androidx.compose.material3.TextButton({ pending = null }) {
                Text(stringResource(R.string.activities_annulla), color = MainText)
            } }
        )
    }

    Card(shape = RoundedCornerShape(26.dp), colors = CardDefaults.cardColors(containerColor = CardBlue)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                stringResource(if (existing == null) R.string.timelog_absence_new else R.string.timelog_absence_edit),
                Modifier.semantics { heading() }, color = MainText, style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            val daysLabel = stringResource(R.string.timelog_absence_days_unit)
            val hoursLabel = stringResource(R.string.timelog_absence_hours_unit)
            val kindLabels = WorkAbsenceKind.entries.associateWith { stringResource(it.label()) }
            EntryFieldsRow(
                first = { modifier ->
                    TimeLogPeriodField(
                        stringResource(R.string.timelog_absence_kind), WorkAbsenceKind.valueOf(kind), WorkAbsenceKind.entries,
                        { kindLabels.getValue(it) }, modifier
                    ) { selected ->
                        if (selected.name != kind) {
                            kind = selected.name
                            hourly = selected == WorkAbsenceKind.LEAVE
                        }
                    }
                },
                second = { modifier ->
                    TimeLogPeriodField(
                        stringResource(R.string.timelog_absence_duration), hourly, listOf(false, true),
                        { if (it) hoursLabel else daysLabel }, modifier
                    ) { hourly = it }
                }
            )
            val changeStart: (String) -> Unit = { value ->
                start = value
                val entered = parseItalianDate(value)
                val currentEnd = parseItalianDate(end)
                if (entered != null && (currentEnd == null || entered > currentEnd)) end = value
            }
            if (hourly) {
                AbsenceDateField(start, stringResource(R.string.task_editor_data), changeStart, Modifier.fillMaxWidth())
                EntryFieldsRow(
                    first = { TimeLogTimeField(from, stringResource(R.string.timelog_absence_from_time), { from = it }, it, compactPicker = true) },
                    second = { TimeLogTimeField(to, stringResource(R.string.timelog_absence_to_time), { to = it }, it, compactPicker = true) }
                )
            } else {
                EntryFieldsRow(
                    first = { AbsenceDateField(start, stringResource(R.string.timelog_absence_from_day), changeStart, it) },
                    second = { AbsenceDateField(end, stringResource(R.string.timelog_absence_to_day), { end = it }, it, minimum = firstDay) }
                )
            }
            OutlinedTextField(
                value = notes, onValueChange = { notes = it },
                label = { Text(stringResource(R.string.timelog_absence_notes)) },
                modifier = Modifier.fillMaxWidth(), minLines = 2,
                shape = RoundedCornerShape(16.dp), colors = compactEditorFieldColors()
            )
            if (outsideLimits) Text(stringResource(R.string.absence_limits), color = Danger)
            if (showErrors && candidate == null) {
                Text(stringResource(if (dateInvalid) R.string.timelog_absence_bad_dates else R.string.timelog_absence_bad_hours), color = Danger)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.Center) {
                if (candidate != null) {
                    Text(
                        absenceDuration(candidate), Modifier.align(Alignment.CenterVertically),
                        color = MainText, fontWeight = FontWeight.SemiBold
                    )
                }
                Button(
                    onClick = {
                        if (candidate == null || outsideLimits) showErrors = true
                        else if (candidate.conflicts(absences, entries)) pending = candidate
                        else {
                            saving = true
                            onSave(candidate) { saving = false }
                        }
                    },
                    enabled = !saving,
                    colors = ButtonDefaults.buttonColors(containerColor = timeLogActionColor(), contentColor = Color.White)
                ) { Text(stringResource(if (saving) R.string.time_log_salvataggio else R.string.timelog_absence_save)) }
            }
            if (existing != null) TextButton(onClick = { confirmDelete = true }, enabled = !saving) {
                Text(stringResource(R.string.time_log_elimina), color = Danger)
            }
        }
    }

    if (confirmDelete && existing != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false }, containerColor = CardBlue,
            title = { Text(stringResource(R.string.timelog_absence_delete), color = MainText) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    saving = true
                    onDelete(existing.id) { saving = false }
                }) { Text(stringResource(R.string.time_log_elimina), color = Danger) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.time_log_annulla), color = Gold) } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AbsenceDateField(
    value: String, label: String, onChange: (String) -> Unit, modifier: Modifier, minimum: LocalDate? = null
) {
    var pickerOpen by rememberSaveable { mutableStateOf(false) }
    OutlinedTextField(
        value = value, onValueChange = onChange, modifier = modifier, singleLine = true,
        label = { Text(label) }, placeholder = { Text(stringResource(R.string.task_editor_gg_mm_aaaa_oppure_gg_mm_aaaa)) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
        trailingIcon = {
            IconButton(onClick = { pickerOpen = true }) {
                Icon(painterResource(R.drawable.ic_nav_calendar), stringResource(R.string.timelog_absence_pick_date, label), tint = Gold)
            }
        },
        shape = RoundedCornerShape(16.dp), colors = compactEditorFieldColors()
    )
    if (pickerOpen) {
        val initial = (parseItalianDate(value) ?: LocalDate.now()).let { if (minimum == null) it else maxOf(it, minimum) }
        val selectable = remember(minimum) {
            object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                    minimum == null || utcTimeMillis.toPickerDate() >= minimum
            }
        }
        val picker = rememberDatePickerState(
            initialSelectedDateMillis = initial.toPickerMillis(), yearRange = minOf(1900, initial.year)..maxOf(2100, initial.year),
            selectableDates = selectable
        )
        DatePickerDialog(
            onDismissRequest = { pickerOpen = false }, colors = DatePickerDefaults.colors(containerColor = CardBlue),
            confirmButton = {
                TextButton(onClick = {
                    picker.selectedDateMillis?.let { onChange(it.toPickerDate().format(ItalianDateFormatter)) }
                    pickerOpen = false
                }) { Text(stringResource(R.string.time_log_conferma), color = Gold) }
            },
            dismissButton = { TextButton(onClick = { pickerOpen = false }) { Text(stringResource(R.string.time_log_annulla), color = SoftText) } }
        ) { DatePicker(state = picker) }
    }
}

@Composable
internal fun AbsencesCard(
    absences: List<WorkAbsence>,
    period: ClosedRange<LocalDate>,
    summarized: Boolean,
    onAdd: (() -> Unit)? = null,
    onEdit: ((WorkAbsence) -> Unit)? = null
) {
    val locale = organizerLocale(LocalResources.current.configuration.locales[0])
    val accent = timeLogActionColor()
    Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = CardBlue)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.Center) {
                Text(
                    stringResource(if (summarized) R.string.timelog_absence_summary else R.string.timelog_absences),
                    Modifier.align(Alignment.CenterVertically).semantics { heading() },
                    color = MainText, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold
                )
                if (onAdd != null) Button(
                    onClick = onAdd, colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Icon(painterResource(R.drawable.ic_time_add), null, Modifier.size(18.dp))
                    Text(stringResource(R.string.timelog_absence_mode), Modifier.padding(start = 4.dp))
                }
            }
            if (absences.isEmpty()) Text(stringResource(R.string.timelog_absence_empty), color = SoftText)

            if (summarized && absences.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for ((kind, entries) in absences.groupBy { it.kind }) {
                        val days = entries.sumOf { it.daysIn(period) }
                        val minutes = entries.filter { it.isHourly }.sumOf { it.minutes }
                        val durations = listOfNotNull(
                            if (days > 0) absenceDays(days) else null,
                            if (minutes > 0) formatWorkMinutes(minutes) else null
                        )
                        Column(Modifier.background(CardBlueLight, RoundedCornerShape(13.dp)).padding(9.dp)) {
                            Text(stringResource(kind.label()), color = MainText)
                            Text(durations.joinToString(" · "), fontWeight = FontWeight.Bold, color = MainText)
                        }
                    }
                }
            }
            for (absence in absences) {
                HorizontalDivider(color = SoftText.copy(alpha = .22f))
                val date = formatDisplayDate(absence.firstDay.toString(), locale)
                val detail = when {
                    absence.isHourly -> stringResource(R.string.timelog_absence_hour_range, date, absence.fromTime.toString(), absence.toTime.toString())
                    absence.lastDay != absence.firstDay -> stringResource(R.string.timelog_absence_date_range, date, formatDisplayDate(absence.lastDay.toString(), locale))
                    else -> date
                }
                val label = stringResource(absence.kind.label())
                Row(
                    Modifier.fillMaxWidth().then(if (onEdit != null) Modifier.clickable(
                        onClickLabel = stringResource(R.string.timelog_absence_edit_named, label),
                        onClick = { onEdit(absence) }
                    ) else Modifier).heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Box(Modifier.size(32.dp).background(CardBlueLight, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(painterResource(if (absence.isHourly) R.drawable.ic_nav_time_log else R.drawable.ic_nav_calendar), null, Modifier.size(18.dp), tint = Gold)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(label, color = MainText, fontWeight = FontWeight.SemiBold)
                        Text(detail, color = SoftText, style = MaterialTheme.typography.bodySmall)
                        if (absence.notes.isNotBlank()) Text(absence.notes, color = SoftText, style = MaterialTheme.typography.bodySmall)
                        Text(absenceDuration(absence), color = MainText, style = MaterialTheme.typography.labelMedium)
                    }
                    if (onEdit != null) Icon(painterResource(R.drawable.ic_arrow_right), null, Modifier.size(16.dp), tint = Gold)
                }
            }
        }
    }
}

@Composable
private fun absenceDays(days: Long): String =
    pluralStringResource(R.plurals.timelog_absence_day_count, days.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(), days)

@Composable
private fun absenceDuration(absence: WorkAbsence): String =
    if (absence.isHourly) formatWorkMinutes(absence.minutes) else absenceDays(absence.daysIn(absence.firstDay..absence.lastDay))

@Composable
internal fun AbsenceCalendarMark(color: Color) {
    Box(Modifier.width(7.dp).height(4.dp).background(color, RoundedCornerShape(1.dp)))
}
