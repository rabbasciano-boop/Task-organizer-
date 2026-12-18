package com.example.taskorganizer

import android.os.Build
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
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
    onRequestNotificationPermission: () -> Unit,
    duplicating: Boolean = false
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val draftId = rememberSaveable(task?.id, duplicating) { java.util.UUID.randomUUID().toString() }
    val draft = remember(task, duplicating, draftId) {
        if (duplicating) task?.duplicateDraft()?.copy(id = draftId) else task
    }
    var panel by rememberSaveable(draft?.id) { mutableStateOf(if (duplicating) EditorPanel.DATE else null) }
    val togglePanel: (EditorPanel) -> Unit = { panel = if (panel == it) null else it }
    var title by rememberSaveable(draft?.id) { mutableStateOf(draft?.title.orEmpty()) }
    var date by rememberSaveable(draft?.id) { mutableStateOf(draft?.date?.let(::formatItalianDate) ?: LocalDate.now().format(ItalianDateFormatter)) }
    var time by rememberSaveable(draft?.id) { mutableStateOf(draft?.time.orEmpty()) }
    var endTime by rememberSaveable(draft?.id) { mutableStateOf(draft?.endTime.orEmpty()) }
    var category by rememberSaveable(draft?.id) { mutableStateOf(draft?.category ?: "Personale") }
    var categoryIcon by rememberSaveable(draft?.id) { mutableStateOf(draft?.categoryIcon ?: customCategoryIcons[draft?.category]) }
    var priority by rememberSaveable(draft?.id) { mutableStateOf(draft?.priority ?: "Media") }
    var note by rememberSaveable(draft?.id) { mutableStateOf(draft?.note.orEmpty()) }
    var examStatus by rememberSaveable(draft?.id) { mutableStateOf(draft?.examStatus ?: "Da prenotare") }
    var reminderEnabled by rememberSaveable(draft?.id) { mutableStateOf(draft?.reminderEnabled ?: true) }
    var reminderMinutesBefore by rememberSaveable(draft?.id) { mutableStateOf(draft?.reminderMinutesBefore ?: 15) }
    var reminderRepeatMinutes by rememberSaveable(draft?.id) { mutableStateOf(draft?.reminderRepeatMinutes ?: 0) }
    var alarmEnabled by rememberSaveable(draft?.id) { mutableStateOf(draft?.alarmEnabled ?: false) }
    var cardColor by rememberSaveable(draft?.id) { mutableStateOf(draft?.cardColor ?: DefaultCardColor) }
    var recurrence by rememberSaveable(draft?.id) { mutableStateOf(draft?.recurrence ?: "none") }
    var subtasks by rememberSaveable(draft?.id, stateSaver = SubtaskListSaver) { mutableStateOf(draft?.subtasks.orEmpty()) }
    var subtaskDraft by rememberSaveable(draft?.id) { mutableStateOf("") }
    var error by rememberSaveable(draft?.id) { mutableStateOf("") }
    var discardDialogOpen by rememberSaveable(draft?.id) { mutableStateOf(false) }
    var reminderAdvanceDialogOpen by rememberSaveable(draft?.id) { mutableStateOf(false) }
    var datePickerOpen by rememberSaveable(draft?.id) { mutableStateOf(false) }
    val initialDate = remember(draft?.id) { draft?.date?.let(::formatItalianDate) ?: LocalDate.now().format(ItalianDateFormatter) }
    val hasUnsavedChanges = title != draft?.title.orEmpty() ||
        date != initialDate ||
        time != draft?.time.orEmpty() ||
        endTime != draft?.endTime.orEmpty() ||
        category != (draft?.category ?: "Personale") ||
        categoryIcon != (draft?.categoryIcon ?: customCategoryIcons[draft?.category]) ||
        priority != (draft?.priority ?: "Media") ||
        note != draft?.note.orEmpty() ||
        examStatus != (draft?.examStatus ?: "Da prenotare") ||
        reminderEnabled != (draft?.reminderEnabled ?: true) ||
        reminderMinutesBefore != (draft?.reminderMinutesBefore ?: 15) ||
        reminderRepeatMinutes != (draft?.reminderRepeatMinutes ?: 0) ||
        alarmEnabled != (draft?.alarmEnabled ?: false) ||
        cardColor != (draft?.cardColor ?: DefaultCardColor) ||
        recurrence != (draft?.recurrence ?: "none") ||
        subtasks != draft?.subtasks.orEmpty() || subtaskDraft.isNotBlank()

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
        if (parsedDate == null) {
            panel = EditorPanel.DATE
            if (duplicating && date.isBlank()) error = resources.getString(R.string.task_duplicate_date)
        } else if (!validTime || !validEndTime || (normalizedEndTime != null && (normalizedTime == null || normalizedEndTime <= normalizedTime))) {
            panel = EditorPanel.TIME
        }
        if (error.isBlank()) {
            val selectedAdvance = reminderOverride ?: reminderMinutesBefore
            val retainedAlert = if (!duplicating && task != null && reminderEnabled && normalizedTime != null) {
                val edited = task.copy(date = parsedDate.toString(), time = normalizedTime,
                    reminderMinutesBefore = selectedAdvance, reminderRepeatMinutes = reminderRepeatMinutes)
                val start = TomorrowReminderTiming.taskStart(edited)
                start != null && TomorrowReminderTiming.retainDeferredTime(task, edited) != null &&
                    (TomorrowReminderTiming.savedTriggerAt(edited, start, ZoneId.systemDefault()) ?: 0L) > System.currentTimeMillis()
            } else false
            if (!retainedAlert && reminderEnabled && normalizedTime != null) {
                val startAt = LocalDateTime.of(parsedDate, LocalTime.parse(normalizedTime)).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                if (ReminderTiming.wouldMissAllFutureReminders(startAt, selectedAdvance, reminderRepeatMinutes, System.currentTimeMillis())) {
                    reminderAdvanceDialogOpen = true
                    return
                }
            }
            val recurrenceScheduleChanged = draft != null &&
                (draft.date != parsedDate.toString() || draft.recurrence != recurrence)
            onSave(
                OrganizerTask(
                    id = draft?.id ?: draftId, title = title.trim(), date = parsedDate.toString(),
                    time = normalizedTime, endTime = normalizedEndTime, category = category, categoryIcon = categoryIcon, priority = priority, note = note.trim(),
                    completed = draft?.completed ?: false, reminderEnabled = reminderEnabled && normalizedTime != null, reminderMinutesBefore = selectedAdvance, reminderRepeatMinutes = reminderRepeatMinutes, alarmEnabled = alarmEnabled && reminderEnabled && normalizedTime != null, cardColor = cardColor, examStatus = if (category == "Esami") examStatus else null,
                    createdAt = if (duplicating) System.currentTimeMillis() else draft?.createdAt ?: System.currentTimeMillis(), deletedAt = draft?.deletedAt ?: 0L, recurrence = recurrence,
                    seriesId = if (recurrence == "none") null else draft?.seriesId,
                    recurrenceAnchorDate = if (recurrence == "none" || recurrenceScheduleChanged) null else draft?.recurrenceAnchorDate,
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
            dismissButton = { TextButton(onClick = { reminderAdvanceDialogOpen = false; panel = EditorPanel.REMINDER }) { Text(stringResource(R.string.reminder_change_advance), color = SoftText) } }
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
            Text(stringResource(when {
                duplicating -> R.string.task_duplicate
                task == null -> R.string.task_editor_nuova_attivita
                else -> R.string.task_editor_modifica_attivita
            }), modifier = Modifier.weight(1f), textAlign = TextAlign.Center, color = MainText, fontSize = 18.sp,
                fontWeight = FontWeight.Bold, fontFamily = if (obsidianTheme) com.example.taskorganizer.ui.theme.ObsidianHeadingFont else null)
            Button(onClick = { attemptSave() }, shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = NightBlue)) {
                Text(stringResource(R.string.task_editor_salva), fontWeight = FontWeight.Bold)
            }
        }
        if (obsidianTheme) HorizontalDivider(color = com.example.taskorganizer.ui.theme.ObsidianColors.border.copy(alpha = .80f))
        if (error.isNotBlank()) {
            Text(error, modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp), color = Danger, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        }
        val config = LocalConfiguration.current
        val pinned = config.screenHeightDp >= 650 && config.fontScale <= 1.25f && title.length <= 70
        val preview: @Composable () -> Unit = {
            Column(modifier = Modifier.padding(horizontal = if (pinned) 20.dp else 0.dp, vertical = 4.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(stringResource(R.string.task_editor_anteprima_card_live), color = SoftText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.size(5.dp))
                TaskEditorPreview(
                    title = title,
                    note = note,
                    date = date.ifBlank { stringResource(R.string.task_duplicate_date) },
                    time = time,
                    endTime = endTime,
                    category = category,
                    categoryIcon = categoryIcon,
                    priority = priority,
                    reminderEnabled = reminderEnabled,
                    reminderMinutesBefore = reminderMinutesBefore,
                    alarmEnabled = alarmEnabled && reminderEnabled && time.isNotBlank(),
                    cardColor = cardColor,
                    subtasks = subtasks
                )
            }
        }
        val fields: @Composable () -> Unit = {
            Card(modifier = Modifier.editorSunsetGlow(), colors = CardDefaults.cardColors(containerColor = CardBlue), shape = RoundedCornerShape(22.dp)) {
                Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.task_editor_titolo_attivita), color = SoftText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = title, onValueChange = { title = it }, placeholder = { Text(stringResource(R.string.task_editor_es_ripasso_capitolo_3)) }, modifier = Modifier.fillMaxWidth(), singleLine = true, shape = RoundedCornerShape(18.dp), colors = compactEditorFieldColors())
                    Text(stringResource(R.string.task_editor_note_facoltative), color = SoftText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    OutlinedTextField(value = note, onValueChange = { note = it }, placeholder = { Text(stringResource(R.string.task_editor_aggiungi_dettagli_o_cose_da_ricordare)) }, modifier = Modifier.fillMaxWidth(), minLines = 2, shape = RoundedCornerShape(18.dp), colors = compactEditorFieldColors())
                    TaskColorPicker(selectedColor = cardColor, onSelected = { cardColor = it })
                }
            }
        }
        if (pinned) preview()
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
        if (!pinned) preview()
        if (duplicating && task != null) {
            Text(stringResource(R.string.task_editor_original, formatItalianDate(task.date)) +
                if (task.subtasks.isEmpty()) "" else " · " + stringResource(R.string.task_editor_original_steps, task.subtasks.count { it.done }, task.subtasks.size),
                color = SoftText, fontSize = 13.sp)
        }
        if (task == null || duplicating) fields()
        Card(modifier = Modifier.editorSunsetGlow(), colors = CardDefaults.cardColors(containerColor = CardBlue), shape = RoundedCornerShape(22.dp)) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                EditorSchedule(date, time, endTime, panel, togglePanel)
                if (panel == EditorPanel.DATE) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CompactEditorChip(stringResource(R.string.editor_today), date == LocalDate.now().format(ItalianDateFormatter), { date = LocalDate.now().format(ItalianDateFormatter); panel = null }, Modifier.weight(1f))
                        CompactEditorChip(stringResource(R.string.editor_tomorrow), date == LocalDate.now().plusDays(1).format(ItalianDateFormatter), { date = LocalDate.now().plusDays(1).format(ItalianDateFormatter); panel = null }, Modifier.weight(1f))
                        CompactEditorChip(stringResource(R.string.nav_calendar), false, { datePickerOpen = true }, Modifier.weight(1f))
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
                }
                if (panel == EditorPanel.TIME) {
                    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        TimeField(label = stringResource(R.string.editor_start_time), value = time, onValueChange = { time = it })
                        TimeField(label = stringResource(R.string.editor_end_time), value = endTime, optional = true, onValueChange = { endTime = it })
                    }
                }
            }
        }
        Card(modifier = Modifier.editorSunsetGlow(), colors = CardDefaults.cardColors(containerColor = CardBlue), shape = RoundedCornerShape(22.dp)) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 3.dp)) {
                val alertLabel = when {
                    time.isBlank() -> stringResource(R.string.task_editor_set_time)
                    !reminderEnabled -> stringResource(R.string.task_editor_off)
                    else -> reminderLeadLabel(reminderMinutesBefore)
                }
                EditorOption(EditorPanel.REMINDER, panel, togglePanel, R.drawable.ic_task_bell,
                    stringResource(if (alarmEnabled && reminderEnabled && time.isNotBlank()) R.string.task_editor_modalita_sveglia else R.string.task_editor_promemoria),
                    alertLabel) {
                    if (time.isBlank()) {
                        TextButton(onClick = { panel = EditorPanel.TIME }) {
                            Text(stringResource(R.string.task_editor_set_time), color = Gold)
                        }
                    } else {
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1f)) {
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
                val frequencies = listOf(
                    "none" to stringResource(R.string.task_editor_never),
                    "daily" to stringResource(R.string.editor_every_day),
                    "weekly" to stringResource(R.string.editor_every_week),
                    "monthly" to stringResource(R.string.editor_every_month)
                )
                EditorOption(EditorPanel.REPEAT, panel, togglePanel, R.drawable.ic_task_repeat,
                    stringResource(R.string.task_editor_repeat_label), frequencies.firstOrNull { it.first == recurrence }?.second ?: frequencies.first().second) {
                    EditorChoiceChips(frequencies, recurrence, { recurrence = it; panel = null },
                        columns = 2, proKeys = setOf("weekly", "monthly"))
                }
                EditorOption(EditorPanel.PRIORITY, panel, togglePanel, R.drawable.ic_task_priority,
                    stringResource(R.string.task_editor_priorita), priorityLabel(resources, priority)) {
                    EditorChoiceChips(
                        options = listOf("Bassa" to stringResource(R.string.editor_priority_low), "Media" to stringResource(R.string.editor_priority_medium), "Alta" to stringResource(R.string.editor_priority_high)),
                        selectedKey = priority,
                        onSelected = { priority = it; panel = null }
                    )
                }
                EditorOption(EditorPanel.CATEGORY, panel, togglePanel, R.drawable.ic_task_tag,
                    stringResource(R.string.task_editor_categoria), categoryLabel(resources, category)) {
                    CategoryField(
                        value = category,
                        icon = categoryIcon,
                        customCategories = customCategories,
                        customCategoryIcons = customCategoryIcons,
                        onSelected = {
                            category = it
                            panel = null
                            categoryIcon = customCategoryIcons[it]
                        },
                        onAddCustomCategory = { newCategory, icon ->
                            onAddCustomCategory(newCategory, icon)
                            category = newCategory
                            categoryIcon = icon
                        },
                        onDeleteCustomCategory = onDeleteCustomCategory
                    )
                }
                if (category == "Esami") {
                    OptionField(stringResource(R.string.editor_exam_status), examStatus, listOf(
                        "Da prenotare" to stringResource(R.string.exam_status_to_book),
                        "Prenotato" to stringResource(R.string.exam_status_booked),
                        "Fatto" to stringResource(R.string.exam_status_done)
                    )) { examStatus = it }
                }
            }
        }
        if (task != null && !duplicating) fields()
        SubtaskEditor(subtasks, subtaskDraft, { subtaskDraft = it }, { subtasks = it })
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
    val reminderText = reminderLeadLabel(reminderMinutesBefore)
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
            FlowRow(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("📅 $dateTime", color = previewMuted, fontSize = 12.sp)
                if (reminderEnabled && time.isNotBlank()) Text("🔔 $reminderText", color = previewMuted, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun CompactEditorChip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.heightIn(min = 48.dp).background(if (selected) Gold else CardBlueLight, RoundedCornerShape(12.dp)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = if (selected) NightBlue else MainText, fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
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
    var pickerOpen by rememberSaveable { mutableStateOf(false) }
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
    var customDialogOpen by rememberSaveable { mutableStateOf(false) }
    var customName by rememberSaveable { mutableStateOf("") }
    var customIcon by rememberSaveable { mutableStateOf(CustomCategoryIconOptions.first()) }
    var categoryToDelete by rememberSaveable { mutableStateOf<String?>(null) }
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
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).background(if (selected) Gold else CardBlueLight, RoundedCornerShape(12.dp)).combinedClickable(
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

