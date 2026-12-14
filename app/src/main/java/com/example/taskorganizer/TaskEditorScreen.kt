package com.example.taskorganizer

import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.util.Locale
@Composable
internal fun TaskEditorScreen(
    task: OrganizerTask?,
    customCategories: List<String>,
    customCategoryIcons: Map<String, String>,
    onAddCustomCategory: (String, String) -> Unit,
    onDeleteCustomCategory: (String) -> Unit,
    onCancel: () -> Unit,
    onSave: (OrganizerTask) -> Unit,
    notificationPermissionAllowed: Boolean,
    onRequestNotificationPermission: () -> Unit
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    var title by rememberSaveable(task?.id) { mutableStateOf(task?.title.orEmpty()) }
    var date by rememberSaveable(task?.id) { mutableStateOf(task?.date?.let(::formatItalianDate) ?: LocalDate.now().format(ItalianDateFormatter)) }
    var time by rememberSaveable(task?.id) { mutableStateOf(task?.time.orEmpty()) }
    var endTime by rememberSaveable(task?.id) { mutableStateOf(task?.endTime.orEmpty()) }
    var category by rememberSaveable(task?.id) { mutableStateOf(task?.category ?: "Personale") }
    var categoryIcon by rememberSaveable(task?.id) { mutableStateOf(task?.categoryIcon ?: customCategoryIcons[task?.category]) }
    var priority by rememberSaveable(task?.id) { mutableStateOf(task?.priority ?: "Media") }
    var note by rememberSaveable(task?.id) { mutableStateOf(task?.note.orEmpty()) }
    var examStatus by rememberSaveable(task?.id) { mutableStateOf(task?.examStatus ?: "Da prenotare") }
    var reminderEnabled by rememberSaveable(task?.id) { mutableStateOf(task?.reminderEnabled ?: true) }
    var reminderMinutesBefore by rememberSaveable(task?.id) { mutableStateOf(task?.reminderMinutesBefore ?: 15) }
    var reminderRepeatMinutes by rememberSaveable(task?.id) { mutableStateOf(task?.reminderRepeatMinutes ?: 0) }
    var alarmEnabled by rememberSaveable(task?.id) { mutableStateOf(task?.alarmEnabled ?: false) }
    var cardColor by rememberSaveable(task?.id) { mutableStateOf(task?.cardColor ?: DefaultCardColor) }
    var recurrence by rememberSaveable(task?.id) { mutableStateOf(task?.recurrence ?: "none") }
    var subtasks by rememberSaveable(task?.id, stateSaver = SubtaskListSaver) { mutableStateOf(task?.subtasks.orEmpty()) }
    var subtaskDraft by rememberSaveable(task?.id) { mutableStateOf("") }
    var error by rememberSaveable(task?.id) { mutableStateOf("") }
    var discardDialogOpen by rememberSaveable(task?.id) { mutableStateOf(false) }
    var reminderAdvanceDialogOpen by rememberSaveable(task?.id) { mutableStateOf(false) }
    var datePickerOpen by rememberSaveable(task?.id) { mutableStateOf(false) }
    val initialDate = remember(task?.id) { task?.date?.let(::formatItalianDate) ?: LocalDate.now().format(ItalianDateFormatter) }
    val hasUnsavedChanges = title != task?.title.orEmpty() ||
        date != initialDate ||
        time != task?.time.orEmpty() ||
        endTime != task?.endTime.orEmpty() ||
        category != (task?.category ?: "Personale") ||
        categoryIcon != (task?.categoryIcon ?: customCategoryIcons[task?.category]) ||
        priority != (task?.priority ?: "Media") ||
        note != task?.note.orEmpty() ||
        examStatus != (task?.examStatus ?: "Da prenotare") ||
        reminderEnabled != (task?.reminderEnabled ?: true) ||
        reminderMinutesBefore != (task?.reminderMinutesBefore ?: 15) ||
        reminderRepeatMinutes != (task?.reminderRepeatMinutes ?: 0) ||
        alarmEnabled != (task?.alarmEnabled ?: false) ||
        cardColor != (task?.cardColor ?: DefaultCardColor) ||
        recurrence != (task?.recurrence ?: "none") ||
        subtasks != task?.subtasks.orEmpty() || subtaskDraft.isNotBlank()

    fun requestClose() {
        if (hasUnsavedChanges) discardDialogOpen = true else onCancel()
    }

    fun attemptSave(reminderOverride: Int? = null) {
        val parsedDate = parseItalianDate(date)
        val normalizedTime = normalizeTime(time)
        val normalizedEndTime = normalizeTime(endTime)
        val validTime = time.isBlank() || normalizedTime != null
        val validEndTime = endTime.isBlank() || normalizedEndTime != null
        error = when {
            title.isBlank() -> resources.getString(R.string.editor_validation_title)
            subtaskDraft.isNotBlank() -> resources.getString(R.string.subtasks_pending)
            parsedDate == null -> resources.getString(R.string.editor_validation_date)
            !validTime -> resources.getString(R.string.editor_validation_start_time)
            !validEndTime -> resources.getString(R.string.editor_validation_end_time)
            normalizedTime == null && normalizedEndTime != null -> resources.getString(R.string.editor_validation_start_required)
            normalizedTime != null && normalizedEndTime != null && normalizedEndTime <= normalizedTime -> resources.getString(R.string.editor_validation_end_after_start)
            else -> ""
        }
        if (error.isBlank()) {
            val selectedAdvance = reminderOverride ?: reminderMinutesBefore
            if (reminderEnabled && normalizedTime != null) {
                val startAt = LocalDateTime.of(parsedDate, LocalTime.parse(normalizedTime)).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                if (ReminderTiming.wouldMissAllFutureReminders(startAt, selectedAdvance, reminderRepeatMinutes, System.currentTimeMillis())) {
                    reminderAdvanceDialogOpen = true
                    return
                }
            }
            val recurrenceScheduleChanged = task != null &&
                (task.date != parsedDate.toString() || task.recurrence != recurrence)
            onSave(
                OrganizerTask(
                    id = task?.id ?: java.util.UUID.randomUUID().toString(), title = title.trim(), date = parsedDate.toString(),
                    time = normalizedTime, endTime = normalizedEndTime, category = category, categoryIcon = categoryIcon, priority = priority, note = note.trim(),
                    completed = task?.completed ?: false, reminderEnabled = reminderEnabled && normalizedTime != null, reminderMinutesBefore = selectedAdvance, reminderRepeatMinutes = reminderRepeatMinutes, alarmEnabled = alarmEnabled && reminderEnabled && normalizedTime != null, cardColor = cardColor, examStatus = if (category == "Esami") examStatus else null,
                    createdAt = task?.createdAt ?: System.currentTimeMillis(), deletedAt = task?.deletedAt ?: 0L, recurrence = recurrence,
                    seriesId = if (recurrence == "none") null else task?.seriesId,
                    recurrenceAnchorDate = if (recurrence == "none" || recurrenceScheduleChanged) null else task?.recurrenceAnchorDate,
                    subtasks = subtasks
                )
            )
        }
    }
    BackHandler(onBack = ::requestClose)

    if (reminderAdvanceDialogOpen) {
        AlertDialog(
            onDismissRequest = { reminderAdvanceDialogOpen = false }, containerColor = CardBlue,
            title = { Text(stringResource(R.string.reminder_advance_passed_title), color = MainText) },
            text = { Text(stringResource(R.string.reminder_advance_passed_message), color = SoftText) },
            confirmButton = { TextButton(onClick = { reminderAdvanceDialogOpen = false; reminderMinutesBefore = 0; attemptSave(0) }) { Text(stringResource(R.string.reminder_notify_at_start), color = Gold) } },
            dismissButton = { TextButton(onClick = { reminderAdvanceDialogOpen = false }) { Text(stringResource(R.string.reminder_change_advance), color = SoftText) } }
        )
    }

    Box(modifier = Modifier.fillMaxSize().organizerBackground()) {
    Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            IconButton(onClick = ::requestClose) { Text(stringResource(R.string.task_editor_label), color = MainText, fontSize = 26.sp) }
            Text(if (task == null) stringResource(R.string.task_editor_nuova_attivita) else stringResource(R.string.task_editor_modifica_attivita), color = MainText, fontSize = 18.sp, fontWeight = FontWeight.Bold, fontFamily = if (obsidianTheme) com.example.taskorganizer.ui.theme.ObsidianHeadingFont else null)
            TextButton(onClick = { attemptSave() }) { Text(stringResource(R.string.task_editor_salva), color = Gold, fontWeight = FontWeight.Bold) }
        }
        if (obsidianTheme) HorizontalDivider(color = com.example.taskorganizer.ui.theme.ObsidianColors.border.copy(alpha = .80f))
        if (error.isNotBlank()) {
            Text(error, modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp), color = Danger, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.task_editor_anteprima_card_live), color = SoftText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.size(5.dp))
            TaskEditorPreview(
                title = title,
                note = note,
                date = date,
                time = time,
                endTime = endTime,
                category = category,
                categoryIcon = categoryIcon,
                priority = priority,
                reminderEnabled = reminderEnabled,
                reminderMinutesBefore = reminderMinutesBefore,
                alarmEnabled = alarmEnabled,
                cardColor = cardColor,
                subtasks = subtasks
            )
        }
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
        Card(modifier = Modifier.editorSunsetGlow(), colors = CardDefaults.cardColors(containerColor = CardBlue), shape = RoundedCornerShape(22.dp)) {
            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.task_editor_titolo_attivita), color = SoftText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        OutlinedTextField(value = title, onValueChange = { title = it }, placeholder = { Text(stringResource(R.string.task_editor_es_ripasso_capitolo_3)) }, modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(18.dp), colors = compactEditorFieldColors())
                Text(stringResource(R.string.task_editor_note_facoltative), color = SoftText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                OutlinedTextField(value = note, onValueChange = { note = it }, placeholder = { Text(stringResource(R.string.task_editor_aggiungi_dettagli_o_cose_da_ricordare)) }, modifier = Modifier.fillMaxWidth(), minLines = 2, shape = RoundedCornerShape(18.dp), colors = compactEditorFieldColors())
                TaskColorPicker(selectedColor = cardColor, onSelected = { cardColor = it })
            }
        }
        SubtaskEditor(subtasks, subtaskDraft, { subtaskDraft = it }, { subtasks = it })
        Card(modifier = Modifier.editorSunsetGlow(), colors = CardDefaults.cardColors(containerColor = CardBlue), shape = RoundedCornerShape(22.dp)) {
            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.task_editor_data_e_fascia_oraria), color = SoftText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CompactEditorChip(stringResource(R.string.editor_today), date == LocalDate.now().format(ItalianDateFormatter), { date = LocalDate.now().format(ItalianDateFormatter) }, Modifier.weight(1f))
                    CompactEditorChip(stringResource(R.string.editor_tomorrow), date == LocalDate.now().plusDays(1).format(ItalianDateFormatter), { date = LocalDate.now().plusDays(1).format(ItalianDateFormatter) }, Modifier.weight(1f))
                    CompactEditorChip("📅 $date", false, { datePickerOpen = true }, Modifier.weight(1f))
                }
        OutlinedTextField(
            value = date,
            onValueChange = { date = it },
            label = { Text(stringResource(R.string.task_editor_data)) },
            placeholder = { Text(stringResource(R.string.task_editor_gg_mm_aaaa_oppure_gg_mm_aaaa)) },
            trailingIcon = {
                IconButton(onClick = { datePickerOpen = true }) {
                    Icon(
                        painter = painterResource(R.drawable.ic_nav_calendar),
                        contentDescription = stringResource(R.string.editor_open_calendar),
                        tint = Gold
                    )
                }
            },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            colors = compactEditorFieldColors()
        )
        if (datePickerOpen) {
            val initialDateMillis = remember(date) { parseItalianDate(date)?.toPickerMillis() }
            val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialDateMillis)
            DatePickerDialog(
                onDismissRequest = { datePickerOpen = false },
                confirmButton = {
                    TextButton(onClick = {
                        datePickerState.selectedDateMillis?.let { selectedMillis ->
                            date = selectedMillis.toPickerDate().format(ItalianDateFormatter)
                        }
                        datePickerOpen = false
                    }) { Text(stringResource(R.string.task_editor_conferma), color = Gold) }
                },
                dismissButton = { TextButton(onClick = { datePickerOpen = false }) { Text(stringResource(R.string.task_editor_annulla), color = SoftText) } },
                colors = androidx.compose.material3.DatePickerDefaults.colors(containerColor = CardBlue)
            ) {
                DatePicker(state = datePickerState)
            }
        }
                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    TimeField(label = stringResource(R.string.editor_start_time), value = time, onValueChange = { time = it })
                    TimeField(label = stringResource(R.string.editor_end_time), value = endTime, optional = true, onValueChange = { endTime = it })
                }
            }
        }
        Card(modifier = Modifier.editorSunsetGlow(), colors = CardDefaults.cardColors(containerColor = CardBlue), shape = RoundedCornerShape(22.dp)) {
            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.task_editor_promemoria_e_sveglia), color = SoftText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text(stringResource(R.string.task_editor_promemoria), color = MainText, fontWeight = FontWeight.SemiBold)
                Text(stringResource(R.string.task_editor_scegli_quando_ricevere_l_avviso), color = SoftText, fontSize = 13.sp)
            }
            Switch(checked = reminderEnabled && time.isNotBlank(), onCheckedChange = { reminderEnabled = it }, enabled = time.isNotBlank())
        }
        if (reminderEnabled && time.isNotBlank()) {
            if (!notificationPermissionAllowed) {
                Text(stringResource(R.string.task_editor_le_notifiche_sono_disattivate_puoi_comunque_s), color = Danger, fontSize = 13.sp)
                OutlinedButton(
                    onClick = onRequestNotificationPermission,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) { Text(stringResource(R.string.task_editor_attiva_notifiche), color = Gold, fontWeight = FontWeight.SemiBold) }
            }
            val advanceOptions = listOf(0 to stringResource(R.string.editor_at_time), 5 to stringResource(R.string.editor_five_minutes), 10 to stringResource(R.string.editor_ten_minutes), 15 to stringResource(R.string.editor_fifteen_minutes), 30 to stringResource(R.string.editor_thirty_minutes), 60 to stringResource(R.string.editor_one_hour), 120 to stringResource(R.string.editor_two_hours), 1440 to stringResource(R.string.editor_one_day))
            Text(stringResource(R.string.task_editor_avvisami), color = MainText, fontWeight = FontWeight.SemiBold)
            EditorChoiceChips(
                options = advanceOptions.map { (minutes, label) -> minutes.toString() to label },
                selectedKey = reminderMinutesBefore.toString(),
                onSelected = { reminderMinutesBefore = it.toIntOrNull() ?: 15 }
            )
            val repeatOptions = listOf(0 to stringResource(R.string.editor_no_repeat), 5 to stringResource(R.string.editor_every_five_minutes), 10 to stringResource(R.string.editor_every_ten_minutes), 15 to stringResource(R.string.editor_every_fifteen_minutes), 30 to stringResource(R.string.editor_every_thirty_minutes), 60 to stringResource(R.string.editor_every_hour))
            Text(stringResource(R.string.task_editor_ripeti_avviso), color = MainText, fontWeight = FontWeight.SemiBold)
            EditorChoiceChips(
                options = repeatOptions.map { (minutes, label) -> minutes.toString() to label },
                selectedKey = reminderRepeatMinutes.toString(),
                onSelected = { reminderRepeatMinutes = it.toIntOrNull() ?: 0 }
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.task_editor_modalita_sveglia), color = MainText, fontWeight = FontWeight.SemiBold)
                Text(stringResource(R.string.task_editor_suono_e_vibrazione_per_gli_impegni_importanti), color = SoftText, fontSize = 13.sp)
            }
            Switch(
                checked = alarmEnabled && reminderEnabled && time.isNotBlank(),
                onCheckedChange = { alarmEnabled = it },
                enabled = reminderEnabled && time.isNotBlank()
            )
        }
        if (reminderEnabled && time.isNotBlank() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !TaskReminderScheduler.canUseExactAlarms(context)) {
            Text(stringResource(R.string.reminder_exact_permission_message), color = SoftText, fontSize = 13.sp)
            OutlinedButton(
                onClick = {
                    context.startActivity(
                        android.content.Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                            .setData(android.net.Uri.parse("package:${context.packageName}"))
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) { Text(stringResource(R.string.task_editor_consenti_sveglie_precise), color = Gold, fontWeight = FontWeight.SemiBold) }
        }
            }
        }
        Card(modifier = Modifier.editorSunsetGlow(), colors = CardDefaults.cardColors(containerColor = CardBlue), shape = RoundedCornerShape(22.dp)) {
            Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(stringResource(R.string.task_editor_organizzazione), color = SoftText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        CategoryField(
            value = category,
            icon = categoryIcon,
            customCategories = customCategories,
            customCategoryIcons = customCategoryIcons,
            onSelected = {
                category = it
                categoryIcon = customCategoryIcons[it]
            },
            onAddCustomCategory = { newCategory, icon ->
                onAddCustomCategory(newCategory, icon)
                category = newCategory
                categoryIcon = icon
            },
            onDeleteCustomCategory = onDeleteCustomCategory
        )
        Text(stringResource(R.string.task_editor_priorita), color = MainText, fontWeight = FontWeight.SemiBold)
        EditorChoiceChips(
            options = listOf("Bassa" to stringResource(R.string.editor_priority_low), "Media" to stringResource(R.string.editor_priority_medium), "Alta" to stringResource(R.string.editor_priority_high)),
            selectedKey = priority,
            onSelected = { priority = it }
        )
        Text(stringResource(R.string.task_editor_ripetizione), color = MainText, fontWeight = FontWeight.SemiBold)
        EditorChoiceChips(
            options = listOf(
                "none" to stringResource(R.string.editor_no_repeat),
                "daily" to stringResource(R.string.editor_every_day),
                "weekly" to stringResource(R.string.editor_every_week),
                "monthly" to stringResource(R.string.editor_every_month)
            ),
            selectedKey = recurrence,
            onSelected = { recurrence = it },
            columns = 2,
            proKeys = setOf("weekly", "monthly")
        )
        if (category == "Esami") {
            OptionField(stringResource(R.string.editor_exam_status), examStatus, listOf(
                "Da prenotare" to stringResource(R.string.exam_status_to_book),
                "Prenotato" to stringResource(R.string.exam_status_booked),
                "Fatto" to stringResource(R.string.exam_status_done)
            )) { examStatus = it }
        }
            }
        }
        if (error.isNotBlank()) Text(error, color = Danger, fontSize = 13.sp)
        Button(
            onClick = { attemptSave() },
            modifier = Modifier.fillMaxWidth().height(54.dp).editorSunsetGlow(RoundedCornerShape(16.dp), strong = true), shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = NightBlue)
        ) { Text(stringResource(R.string.task_editor_salva_attivita), fontWeight = FontWeight.Bold) }
        TextButton(onClick = ::requestClose, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.task_editor_annulla), color = SoftText) }
        }
    }
    }
    if (discardDialogOpen) {
        AlertDialog(
            onDismissRequest = { discardDialogOpen = false },
            containerColor = CardBlue,
            title = { Text(stringResource(R.string.task_editor_scartare_le_modifiche), color = MainText) },
            text = { Text(stringResource(R.string.task_editor_le_modifiche_non_salvate_a_questa_attivita_an), color = SoftText) },
            confirmButton = {
                TextButton(onClick = {
                    discardDialogOpen = false
                    onCancel()
                }) { Text(stringResource(R.string.task_editor_scarta), color = Danger) }
            },
            dismissButton = { TextButton(onClick = { discardDialogOpen = false }) { Text(stringResource(R.string.task_editor_continua_a_modificare), color = Gold) } }
        )
    }
}

@Composable
private fun Modifier.editorSunsetGlow(shape: RoundedCornerShape = RoundedCornerShape(22.dp), strong: Boolean = false): Modifier =
    if (com.example.taskorganizer.ui.theme.OrganizerPalette.sunsetGlow) sunsetGlow(shape, strong) else obsidianSurfaceBorder(shape)

@Composable
private fun TaskEditorPreview(
    title: String,
    note: String,
    date: String,
    time: String,
    endTime: String,
    category: String,
    categoryIcon: String?,
    priority: String,
    reminderEnabled: Boolean,
    reminderMinutesBefore: Int,
    alarmEnabled: Boolean,
    cardColor: String,
    subtasks: List<Subtask>
) {
    val useSunsetGradient = com.example.taskorganizer.ui.theme.OrganizerPalette.gradientTaskCards
    val previewShape = RoundedCornerShape(22.dp)
    val previewBackground = themedTaskContainer(cardColor)
    val previewText = if (atelierCards) atelierCardText(cardColor) else if (lightPastelCards) if (nordicCards) Color(0xFF183538) else Color(0xFF24312E) else if (useSunsetGradient) {
        if (com.example.taskorganizer.ui.theme.OrganizerPalette.agendaReale) Color(0xFF240833) else Color.White
    } else if (cardColor == DefaultCardColor) MainText else Color(0xFFF7F9FC)
    val previewMuted = if (atelierCards) atelierCardText(cardColor).copy(alpha = .9f) else if (lightPastelCards) if (nordicCards) Color(0xFF304A4C) else Color(0xFF394C49) else if (useSunsetGradient) {
        if (com.example.taskorganizer.ui.theme.OrganizerPalette.agendaReale) Color(0xFF240833).copy(alpha = 0.78f) else Color.White
    } else if (cardColor == DefaultCardColor) SoftText else Color(0xFFD8E1EC)
    val reminderText = when (reminderMinutesBefore) {
        0 -> stringResource(R.string.editor_at_time)
        60 -> stringResource(R.string.editor_before_one_hour)
        120 -> stringResource(R.string.editor_before_two_hours)
        1440 -> stringResource(R.string.editor_before_one_day)
        else -> pluralStringResource(R.plurals.editor_before_minutes, reminderMinutesBefore, reminderMinutesBefore)
    }
    val dateTime = "$date${if (time.isNotBlank()) " · $time${if (endTime.isNotBlank()) "–$endTime" else ""}" else ""}"
    if (obsidianTheme) {
        ObsidianEditorPreview(
            title, note, dateTime, category, categoryIcon, priority,
            reminderText.takeIf { reminderEnabled && time.isNotBlank() }, alarmEnabled, cardColor, subtasks
        )
        return
    }
    Card(modifier = Modifier.themedTaskSurface(cardColor, previewShape), colors = CardDefaults.cardColors(containerColor = previewBackground), shape = previewShape, border = nordicTaskBorder) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(listOfNotNull(categoryDisplay(LocalResources.current, category, categoryIcon), subtaskCount(subtasks)).joinToString(" · "), color = previewText, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    if (alarmEnabled) Text(stringResource(R.string.task_editor_sveglia), color = previewText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Text(priorityLabel(LocalResources.current, priority), color = previewText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
            Text(if (title.isBlank()) stringResource(R.string.editor_preview_title) else title, color = previewText, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            if (note.isNotBlank()) Text("📝 $note", color = previewMuted, fontSize = 12.sp, maxLines = 1)
            HorizontalDivider(color = previewMuted.copy(alpha = 0.25f))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("📅 $dateTime", color = previewMuted, fontSize = 12.sp)
                if (reminderEnabled && time.isNotBlank()) Text("🔔 $reminderText", color = previewMuted, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun CompactEditorChip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.height(40.dp).background(if (selected) Gold else CardBlueLight, RoundedCornerShape(12.dp)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = if (selected) NightBlue else MainText, fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 1)
    }
}

@Composable
private fun EditorChoiceChips(
    options: List<Pair<String, String>>,
    selectedKey: String,
    onSelected: (String) -> Unit,
    columns: Int = 3,
    proKeys: Set<String> = emptySet()
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        options.chunked(columns).forEach { row ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { (key, label) ->
                    val selected = key == selectedKey
                    val contentColor = if (selected) NightBlue else MainText
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .background(if (selected) Gold else CardBlueLight, RoundedCornerShape(12.dp))
                            .clickable { onSelected(key) }
                            .heightIn(min = if (proKeys.isEmpty()) 40.dp else 48.dp)
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)
                    ) {
                        Text(label, color = contentColor, fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                        if (key in proKeys) {
                            Text(
                                stringResource(R.string.theme_pro_badge),
                                modifier = Modifier
                                    .background(contentColor.copy(alpha = 0.12f), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 6.dp),
                                color = contentColor,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeField(label: String, value: String, optional: Boolean = false, onValueChange: (String) -> Unit, modifier: Modifier = Modifier) {
    var pickerOpen by remember { mutableStateOf(false) }
    val normalized = normalizeTime(value)

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = { Text(if (optional) stringResource(R.string.task_editor_00_00_facoltativo) else stringResource(R.string.task_editor_00_00_formato_24_ore)) },
        trailingIcon = { TextButton(onClick = { pickerOpen = true }) { Text(stringResource(R.string.task_editor_scegli), color = Gold) } },
        modifier = modifier.fillMaxWidth(),
        singleLine = true,
        shape = RoundedCornerShape(16.dp),
        colors = compactEditorFieldColors()
    )
    if (pickerOpen) {
        val currentTime = LocalTime.now().withSecond(0).withNano(0)
        val initialHour = normalized?.substringBefore(":")?.toIntOrNull() ?: currentTime.hour
        val initialMinute = normalized?.substringAfter(":")?.toIntOrNull() ?: currentTime.minute
        key(value, pickerOpen) {
            val pickerState = rememberTimePickerState(initialHour = initialHour, initialMinute = initialMinute, is24Hour = true)
            AlertDialog(
            onDismissRequest = { pickerOpen = false },
            containerColor = CardBlue,
            title = { Text(stringResource(R.string.task_editor_scegli_l_orario), color = MainText) },
            text = { TimePicker(state = pickerState) },
            confirmButton = {
                TextButton(onClick = {
                    onValueChange(String.format(Locale.ROOT, "%02d:%02d", pickerState.hour, pickerState.minute))
                    pickerOpen = false
                }) { Text(stringResource(R.string.task_editor_conferma), color = Gold) }
            },
            dismissButton = { TextButton(onClick = { pickerOpen = false }) { Text(stringResource(R.string.task_editor_annulla), color = SoftText) } }
            )
        }
    }
}

@Composable
private fun TaskColorPicker(selectedColor: String, onSelected: (String) -> Unit) {
    if (obsidianTheme) {
        ObsidianColorPicker(selectedColor, onSelected)
        return
    }
    val options = when {
        atelierCards -> listOf(DefaultCardColor to R.string.atelier_china, "oceano" to R.string.atelier_blue, "salvia" to R.string.atelier_sage, "corallo" to R.string.atelier_terracotta, "miele" to R.string.atelier_ochre, "prugna" to R.string.atelier_wisteria)
        com.example.taskorganizer.ui.theme.OrganizerPalette.sunsetGlow -> {
            val isDark = com.example.taskorganizer.ui.theme.OrganizerPalette.currentTheme.isDark
            listOf(
                DefaultCardColor to R.string.sunset_color_default,
                "miele" to if (isDark) R.string.sunset_color_dusk_rose else R.string.sunset_color_gold,
                "corallo" to R.string.sunset_color_hibiscus,
                "prugna" to R.string.sunset_color_amethyst,
                "oceano" to if (isDark) R.string.sunset_color_evening_blue else R.string.sunset_color_teal,
                "salvia" to R.string.sunset_color_jade
            )
        }
        else -> TaskCardColorOptions
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.task_editor_colore_della_card), color = MainText, fontWeight = FontWeight.SemiBold)
        Text(stringResource(options.firstOrNull { it.first == selectedColor }?.second ?: R.string.card_color_default), color = SoftText, fontSize = 12.sp)
    }
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        options.forEach { (color, label) ->
            val colorName = stringResource(label)
            Card(
                modifier = Modifier.size(34.dp).defaultTaskSurface(color, RoundedCornerShape(50)).then(if (com.example.taskorganizer.ui.theme.OrganizerPalette.sunsetGlow) Modifier.sunsetTaskSurface(color, RoundedCornerShape(50)) else Modifier).border(if (selectedColor == color) 2.dp else 0.dp, Gold, RoundedCornerShape(50)).clickable { onSelected(color) }.semantics { contentDescription = colorName; selected = selectedColor == color; role = Role.RadioButton },
                colors = CardDefaults.cardColors(containerColor = if (usesDefaultTaskGradient(color) || com.example.taskorganizer.ui.theme.OrganizerPalette.sunsetGlow) Color.Transparent else taskCardBackground(color)),
                shape = RoundedCornerShape(50)
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(if (selectedColor == color) "✓" else "", color = if (atelierCards) atelierCardText(color) else if (lightPastelCards) Color(0xFF183538) else Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun CustomCategoryIconPicker(selectedIcon: String, onSelected: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        CustomCategoryIconOptions.chunked(6).forEach { row ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                row.forEach { icon ->
                    Card(
                        modifier = Modifier.size(38.dp).clickable { onSelected(icon) },
                        colors = CardDefaults.cardColors(containerColor = if (icon == selectedIcon) Gold else CardBlueLight),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(icon, fontSize = 18.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryField(
    value: String,
    icon: String?,
    customCategories: List<String>,
    customCategoryIcons: Map<String, String>,
    onSelected: (String) -> Unit,
    onAddCustomCategory: (String, String) -> Unit,
    onDeleteCustomCategory: (String) -> Unit
) {
    val resources = LocalResources.current
    var customDialogOpen by remember { mutableStateOf(false) }
    var customName by remember { mutableStateOf("") }
    var customIcon by remember { mutableStateOf(CustomCategoryIconOptions.first()) }
    var categoryToDelete by remember { mutableStateOf<String?>(null) }
    val standardCategories = listOf("Studio", "Personale", "Lavoro", "Esami")
    val categories = standardCategories + customCategories.filter { it !in standardCategories }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.task_editor_categoria), color = MainText, fontWeight = FontWeight.SemiBold)
        TextButton(onClick = { customDialogOpen = true }) { Text(stringResource(R.string.task_editor_nuova_categoria), color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
    }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        categories.chunked(2).forEach { row ->
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { category ->
                    val selected = category == value
                    val isCustomCategory = category in customCategories
                    Box(
                        modifier = Modifier.weight(1f).height(40.dp).background(if (selected) Gold else CardBlueLight, RoundedCornerShape(12.dp)).combinedClickable(
                            onClick = { onSelected(category) },
                            onLongClick = if (isCustomCategory) { { categoryToDelete = category } } else null
                        ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(categoryDisplay(LocalResources.current, category, customCategoryIcons[category]), color = if (selected) NightBlue else MainText, fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    }
                }
                repeat(2 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
    if (customDialogOpen) {
        AlertDialog(
            onDismissRequest = { customDialogOpen = false },
            containerColor = CardBlue,
            title = { Text(stringResource(R.string.task_editor_nuova_categoria_2), color = MainText) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = customName,
                        onValueChange = { customName = it },
                        label = { Text(stringResource(R.string.task_editor_nome_della_categoria)) },
                        placeholder = { Text(stringResource(R.string.task_editor_es_salute)) },
                        singleLine = true,
                        colors = editorFieldColors()
                    )
                    Text(stringResource(R.string.task_editor_scegli_un_icona), color = SoftText, fontSize = 13.sp)
                    CustomCategoryIconPicker(selectedIcon = customIcon, onSelected = { customIcon = it })
                    OutlinedTextField(
                        value = customIcon,
                        onValueChange = { customIcon = it },
                        label = { Text(stringResource(R.string.task_editor_oppure_usa_una_tua_emoji)) },
                        placeholder = { Text(stringResource(R.string.task_editor_es)) },
                        singleLine = true,
                        colors = editorFieldColors()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val category = customName.trim()
                    if (category.isNotBlank()) {
                        val existing = existingCategoryForName(category, categories.map { it to categoryLabel(resources, it) })
                        if (existing != null) onSelected(existing)
                        else onAddCustomCategory(category, customIcon.ifBlank { CustomCategoryIconOptions.first() })
                        customName = ""
                        customIcon = CustomCategoryIconOptions.first()
                        customDialogOpen = false
                    }
                }) { Text(stringResource(R.string.task_editor_aggiungi), color = Gold) }
            },
            dismissButton = { TextButton(onClick = { customDialogOpen = false }) { Text(stringResource(R.string.task_editor_annulla), color = SoftText) } }
        )
    }
    categoryToDelete?.let { category ->
        AlertDialog(
            onDismissRequest = { categoryToDelete = null },
            containerColor = CardBlue,
            title = { Text(stringResource(R.string.task_editor_eliminare, categoryLabel(LocalResources.current, category)), color = MainText) },
            text = { Text(stringResource(R.string.task_editor_la_categoria_sparira_dall_elenco_ma_le_attivi), color = SoftText) },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteCustomCategory(category)
                    categoryToDelete = null
                }) { Text(stringResource(R.string.task_editor_elimina), color = Danger) }
            },
            dismissButton = { TextButton(onClick = { categoryToDelete = null }) { Text(stringResource(R.string.task_editor_annulla), color = SoftText) } }
        )
    }
}

