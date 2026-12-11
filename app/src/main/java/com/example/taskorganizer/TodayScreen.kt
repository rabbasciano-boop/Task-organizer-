package com.example.taskorganizer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import android.content.res.Configuration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.example.taskorganizer.ui.theme.CartaHeadingFont
import com.example.taskorganizer.ui.theme.OrganizerPalette
import com.example.taskorganizer.ui.theme.OrganizerTheme

private enum class HomeTopItem { HEADER, WEEK, QUICK }

@Composable
internal fun TodayScreen(
    tasks: List<OrganizerTask>,
    nickname: String,
    signedInAccount: SignedInAccount?,
    onAdd: () -> Unit,
    onQuickAdd: (OrganizerTask, (QuickTaskSaveResult) -> Unit) -> Unit,
    backupLastAt: Long? = null,
    backupSnoozedUntil: Long? = null,
    onOpenBackup: () -> Unit = {},
    onSnoozeBackup: () -> Unit = {},
    onToggleTask: (String) -> Unit,
    onToggleSubtask: (String, String, Boolean) -> Unit = { _, _, _ -> },
    onCompleteTask: (String) -> Unit,
    onDeleteTask: (String) -> Unit,
    onRestoreTask: (String) -> Unit,
    onEdit: (OrganizerTask) -> Unit,
    onOpenActivities: () -> Unit,
    onOpenLists: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenTimeLog: () -> Unit,
    onManageAccount: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onPostponeTask: ((String, (TaskPostponement?, TaskDateChangeResult) -> Unit) -> Unit)? = null,
    onUndoTaskPostponement: (TaskPostponement, (TaskDateChangeResult) -> Unit) -> Unit = { _, _ -> }
) {
    val resources = LocalResources.current
    val quickExample = stringResource(R.string.first_steps_example)
    val quickFocus = remember { FocusRequester() }
    val homeListState = rememberLazyListState()
    var reminderGuideOpen by rememberSaveable { mutableStateOf(false) }
    val quickLocale = resources.configuration.locales[0] ?: Locale.ITALIAN
    val uiLocale = organizerLocale(quickLocale)
    val snackbar = remember { SnackbarHostState() }
    var deletedId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(deletedId) {
        val taskId = deletedId ?: return@LaunchedEffect
        if (snackbar.showSnackbar(message = resources.getString(R.string.home_task_trashed), actionLabel = resources.getString(R.string.home_undo), duration = SnackbarDuration.Short) == SnackbarResult.ActionPerformed) onRestoreTask(taskId)
        deletedId = null
    }
    var selectedDateValue by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    var currentDate by remember { mutableStateOf(LocalDate.now()) }
    var backupNow by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            backupNow = System.currentTimeMillis()
            LocalDate.now().takeIf { it != currentDate }?.let { today -> currentDate = today; selectedDateValue = today.toString() }
        }
    }
    val selectedDate = LocalDate.parse(selectedDateValue)
    val weekDays = (0L..6L).map { selectedDate.with(DayOfWeek.MONDAY).plusDays(it) }
    var filter by rememberSaveable { mutableStateOf("all") }
    val selectedTasks = tasks.filter { it.date == selectedDateValue }.sortedBy { it.time ?: "99:99" }
    val visibleTasks = selectedTasks.filter {
        when (filter) {
            "scheduled" -> !it.completed
            "alarm" -> it.alarmEnabled
            "completed" -> it.completed
            else -> true
        }
    }
    val completedCount = selectedTasks.count { it.completed }
    val isToday = selectedDate == currentDate
    val nextTask = selectedTasks.firstOrNull { task ->
        !task.completed && !task.time.isNullOrBlank() && (!isToday || task.time >= LocalTime.now().withSecond(0).withNano(0).toString())
    }
    val dateFormatter = remember(uiLocale) { DateTimeFormatter.ofPattern("EEEE d MMMM", uiLocale) }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val keyboardVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    val configuration = LocalConfiguration.current
    val compactLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE && configuration.screenHeightDp < 480
    val homeTopItems = if (compactLandscape) listOf(HomeTopItem.HEADER, HomeTopItem.WEEK, HomeTopItem.QUICK) else listOf(HomeTopItem.QUICK)
    val context = LocalContext.current
    val createTaskDescription = stringResource(R.string.home_create_task_accessibility)
    var quickText by rememberSaveable { mutableStateOf("") }
    var quickId by rememberSaveable { mutableStateOf(java.util.UUID.randomUUID().toString()) }
    var quickSaving by remember { mutableStateOf(false) }
    var confirmPastQuickTask by rememberSaveable { mutableStateOf(false) }
    var confirmQuickReminderAtStart by rememberSaveable { mutableStateOf(false) }
    var quickNow by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(quickText) {
        quickNow = LocalDateTime.now()
        while (quickText.isNotBlank()) { delay(15_000); quickNow = LocalDateTime.now() }
    }
    val quickDraft = remember(quickText, quickNow, quickLocale) { quickText.takeIf { it.isNotBlank() }?.let { parseQuickTask(it, quickNow, quickLocale) } }
    fun postponeTask(task: OrganizerTask) {
        onPostponeTask?.invoke(task.id) { postponement, result ->
            scope.launch {
                if (postponement == null) {
                    snackbar.showSnackbar(resources.getString(R.string.task_postpone_failed))
                    return@launch
                }
                if (selectedDateValue == task.date) selectedDateValue = postponement.postponed.date
                val removedSteps = postponement.original.subtasks.size - postponement.postponed.subtasks.size
                val message = when {
                    result == TaskDateChangeResult.SAVED_WITHOUT_REMINDER -> resources.getString(R.string.task_postponed_reminder_failed)
                    removedSteps > 0 -> resources.getQuantityString(R.plurals.task_postponed_steps_removed, removedSteps, removedSteps)
                    postponement.original.date > currentDate.toString() -> resources.getString(R.string.task_postponed_one_day)
                    else -> resources.getString(R.string.task_postponed_tomorrow)
                }
                if (snackbar.showSnackbar(
                        message,
                        actionLabel = resources.getString(R.string.home_undo),
                        duration = SnackbarDuration.Long
                    ) == SnackbarResult.ActionPerformed
                ) {
                    onUndoTaskPostponement(postponement) { undoResult ->
                        scope.launch {
                            if (undoResult != TaskDateChangeResult.FAILED && selectedDateValue == postponement.postponed.date) {
                                selectedDateValue = postponement.original.date
                            }
                            val undoMessage = when (undoResult) {
                                TaskDateChangeResult.SAVED -> R.string.task_postpone_undone
                                TaskDateChangeResult.SAVED_WITHOUT_REMINDER -> R.string.task_postpone_undone_reminder_failed
                                TaskDateChangeResult.FAILED -> R.string.task_postpone_undo_failed
                            }
                            snackbar.showSnackbar(resources.getString(undoMessage))
                        }
                    }
                }
            }
        }
    }

    fun saveQuickTask(reminderMinutesBefore: Int = 15) {
        if (quickText.isBlank() || quickSaving) return
        val textAtSubmit = quickText
        val idAtSubmit = quickId
        val parsed = parseQuickTask(textAtSubmit, LocalDateTime.now(), quickLocale)
        val task = OrganizerTask(id = idAtSubmit, title = parsed.title, date = parsed.date.toString(), time = parsed.time?.toString(), reminderEnabled = parsed.time != null, reminderMinutesBefore = reminderMinutesBefore)
        quickSaving = true
        onQuickAdd(task) { result ->
            quickSaving = false
            if (result != QuickTaskSaveResult.FAILED) {
                if (quickId == idAtSubmit && quickText == textAtSubmit) {
                    quickText = ""
                    quickId = java.util.UUID.randomUUID().toString()
                }
                scope.launch {
                    val message = resources.getString(if (result == QuickTaskSaveResult.SAVED) R.string.quick_saved else R.string.quick_saved_no_reminder)
                    if (snackbar.showSnackbar(message, actionLabel = resources.getString(R.string.quick_edit), duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) onEdit(task)
                }
            }
        }
    }
    fun submitQuickTask() {
        if (quickText.isBlank() || quickSaving) return
        val now = LocalDateTime.now()
        val draft = parseQuickTask(quickText, now, quickLocale)
        val startAt = draft.time?.let { LocalDateTime.of(draft.date, it).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() }
        when {
            draft.isPast(now) -> confirmPastQuickTask = true
            startAt != null && ReminderTiming.wouldMissAllFutureReminders(startAt, 15, 0, System.currentTimeMillis()) -> confirmQuickReminderAtStart = true
            else -> saveQuickTask()
        }
    }
    if (confirmPastQuickTask) {
        AlertDialog(
            onDismissRequest = { confirmPastQuickTask = false },
            containerColor = CardBlue,
            title = { Text(stringResource(R.string.quick_past_confirm_title), color = MainText) },
            text = { Text(stringResource(R.string.quick_past_confirm_message), color = SoftText) },
            confirmButton = { TextButton(onClick = { confirmPastQuickTask = false; saveQuickTask() }) { Text(stringResource(R.string.quick_past_confirm_save), color = Gold) } },
            dismissButton = { TextButton(onClick = { confirmPastQuickTask = false }) { Text(stringResource(R.string.quick_past_confirm_edit), color = SoftText) } }
        )
    }
    if (confirmQuickReminderAtStart) {
        AlertDialog(
            onDismissRequest = { confirmQuickReminderAtStart = false }, containerColor = CardBlue,
            title = { Text(stringResource(R.string.reminder_advance_passed_title), color = MainText) },
            text = { Text(stringResource(R.string.reminder_advance_passed_message), color = SoftText) },
            confirmButton = { TextButton(onClick = { confirmQuickReminderAtStart = false; saveQuickTask(0) }) { Text(stringResource(R.string.reminder_notify_at_start), color = Gold) } },
            dismissButton = { TextButton(onClick = { confirmQuickReminderAtStart = false }) { Text(stringResource(R.string.reminder_return_to_text), color = SoftText) } }
        )
    }
    if (reminderGuideOpen) {
        AlertDialog(
            onDismissRequest = { reminderGuideOpen = false },
            containerColor = CardBlue,
            title = { Text(stringResource(R.string.first_steps_reminder), color = MainText) },
            text = { Text(stringResource(R.string.first_steps_reminder_guide), color = SoftText) },
            confirmButton = { TextButton(onClick = { reminderGuideOpen = false; onAdd() }, modifier = Modifier.testTag("first_step_reminder_open")) { Text(stringResource(R.string.first_steps_open_editor), color = Gold) } },
            dismissButton = { TextButton(onClick = { reminderGuideOpen = false }) { Text(stringResource(R.string.first_steps_cancel), color = SoftText) } }
        )
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = false,
        drawerContent = {
            HomeAccountDrawer(
                nickname, signedInAccount,
                onOpenActivities = { scope.launch { drawerState.close() }; onOpenActivities() },
                onOpenLists = { scope.launch { drawerState.close() }; onOpenLists() },
                onOpenCalendar = { scope.launch { drawerState.close() }; onOpenCalendar() },
                onOpenTimeLog = { scope.launch { drawerState.close() }; onOpenTimeLog() },
                onOpenSettings = { scope.launch { drawerState.close() }; onManageAccount() },
                onOpenPrivacy = { scope.launch { drawerState.close() }; onOpenPrivacy() },
                onClose = { scope.launch { drawerState.close() } }
            )
        }
    ) {
        Box(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().statusBarsPadding().padding(top = 6.dp, bottom = if (keyboardVisible || compactLandscape) 0.dp else 84.dp)) {
                if (!compactLandscape) {
                    HomeHeader(nickname, signedInAccount, selectedDate, isToday, { scope.launch { drawerState.open() } }, onOpenCalendar, dateFormatter)
                    HomeWeekStrip(weekDays, selectedDate, currentDate, tasks) { selectedDateValue = it.toString() }
                }
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().weight(1f).imePadding().testTag("home_activity_list"),
                    state = homeListState,
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = if (compactLandscape && !keyboardVisible) 84.dp else 20.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    homeTopItems.forEach { topItem ->
                        item(key = "home_top_${topItem.name}") {
                            when (topItem) {
                                HomeTopItem.HEADER -> HomeHeader(nickname, signedInAccount, selectedDate, isToday, { scope.launch { drawerState.open() } }, onOpenCalendar, dateFormatter)
                                HomeTopItem.WEEK -> HomeWeekStrip(weekDays, selectedDate, currentDate, tasks) { selectedDateValue = it.toString() }
                                HomeTopItem.QUICK -> QuickTaskField(quickText, quickDraft, quickNow, quickSaving, { value -> if (quickText != value) { quickText = value; quickId = java.util.UUID.randomUUID().toString() } }, ::submitQuickTask, quickFocus)
                            }
                        }
                    }
                    if (tasks.isEmpty()) item {
                        HomeFirstStepsCard(
                            onAdd = onAdd,
                            onTryQuick = {
                                if (quickText.isBlank()) { quickText = quickExample; quickId = java.util.UUID.randomUUID().toString() }
                                scope.launch { homeListState.animateScrollToItem(homeTopItems.indexOf(HomeTopItem.QUICK)); withFrameNanos { }; runCatching { quickFocus.requestFocus() } }
                            },
                            onReminder = { reminderGuideOpen = true }
                        )
                    }
                    if (shouldSuggestBackup(tasks.size, backupLastAt, backupSnoozedUntil, backupNow)) item { BackupReminderCard(onOpenBackup, onSnoozeBackup) }
                    item { DailySummaryCard(isToday, completedCount, selectedTasks.size, nextTask?.time) }
                    if (com.example.taskorganizer.ui.theme.OrganizerPalette.currentTheme == com.example.taskorganizer.ui.theme.OrganizerTheme.CARTA_DORATA) item { GoldDivider() }
                    item { HomeFilters(filter, selectedTasks, completedCount) { filter = it } }
                    item {
                        Column {
                            Text(if (selectedDate == currentDate) stringResource(R.string.home_today_tasks) else dateFormatter.format(selectedDate).replaceFirstChar { it.titlecase(uiLocale) }, color = MainText, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, fontFamily = if (OrganizerPalette.currentTheme == OrganizerTheme.CARTA_DORATA) CartaHeadingFont else null)
                            Text(stringResource(R.string.today_scorri_una_card_per_completarla_o_eliminarla), color = SoftText, fontSize = 11.sp)
                        }
                    }
                    if (visibleTasks.isEmpty()) item { EmptyState(stringResource(R.string.home_empty_date), stringResource(if (filter == "completed") R.string.home_empty_completed else R.string.home_empty_planned)) }
                    else items(visibleTasks, key = { it.id }) { task ->
                        HomeAgendaTaskCard(
                            task = task,
                            onToggle = { onToggleTask(task.id) },
                            onComplete = { onCompleteTask(task.id) },
                            onDelete = { onDeleteTask(task.id); deletedId = task.id },
                            onEdit = { onEdit(task) },
                            onPostpone = if (onPostponeTask != null && TaskPostponement.canPostpone(task)) {
                                { postponeTask(task) }
                            } else null,
                            postponeByOneDay = selectedDate.isAfter(currentDate),
                            onToggleSubtask = { stepId, checked -> onToggleSubtask(task.id, stepId, checked) }
                        )
                    }
                }
            }
            val addShape = RoundedCornerShape(18.dp)
            if (!keyboardVisible) Box(
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = 18.dp).then(if (compactLandscape) Modifier.size(52.dp) else Modifier.height(52.dp))
                    .then(if (com.example.taskorganizer.ui.theme.OrganizerPalette.gradientTaskCards) Modifier.sunsetGlow(addShape, strong = true).sunsetPrimarySurface(addShape) else Modifier.background(Gold, addShape).sunsetGlow(addShape))
                    .clip(addShape).clickable(onClick = onAdd).semantics { contentDescription = createTaskDescription; role = Role.Button }
                    .then(if (compactLandscape) Modifier else Modifier.padding(horizontal = 18.dp)), contentAlignment = Alignment.Center
            ) { Row(verticalAlignment = Alignment.CenterVertically) { Text("+", color = if (com.example.taskorganizer.ui.theme.OrganizerPalette.sunsetGlow) Color.White else NightBlue, fontSize = 22.sp, fontWeight = FontWeight.Bold); if (!compactLandscape) Text(stringResource(R.string.today_nuova_attivita), Modifier.padding(start = 7.dp), color = if (com.example.taskorganizer.ui.theme.OrganizerPalette.sunsetGlow) Color.White else NightBlue, fontWeight = FontWeight.ExtraBold) } }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(start = 18.dp, end = 18.dp, bottom = 84.dp))
        }
    }
}

@Composable
private fun HomeHeader(nickname: String, account: SignedInAccount?, selectedDate: LocalDate, isToday: Boolean, onOpenDrawer: () -> Unit, onOpenCalendar: () -> Unit, formatter: DateTimeFormatter) {
    val uiLocale = organizerLocale(LocalResources.current.configuration.locales[0] ?: Locale.ITALIAN)
    val openCalendarDescription = stringResource(R.string.editor_open_calendar)
    Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(13.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(contentAlignment = Alignment.BottomEnd) {
            AccountAvatar(account?.photoUrl, account?.email?.firstOrNull()?.uppercase() ?: nickname.firstOrNull()?.uppercase() ?: "U", onOpenDrawer)
            Box(Modifier.size(15.dp).background(Gold, CircleShape).border(1.dp, CardBlue, CircleShape), contentAlignment = Alignment.Center) {
                Icon(androidx.compose.ui.res.painterResource(R.drawable.ic_nav_menu), contentDescription = null, tint = NightBlue, modifier = Modifier.size(10.dp))
            }
        }
        Column(Modifier.weight(1f)) {
            val formattedDate = formatter.format(selectedDate).replaceFirstChar { it.titlecase(uiLocale) }
            Text(if (isToday) stringResource(R.string.home_date_today, formattedDate) else formattedDate, color = Gold, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
            Text(greetingFor(nickname, LocalResources.current), modifier = Modifier.heightIn(max = 120.dp).verticalScroll(rememberScrollState()), color = MainText, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, fontFamily = if (OrganizerPalette.currentTheme == OrganizerTheme.CARTA_DORATA) CartaHeadingFont else null)
        }
        val calendarShape = RoundedCornerShape(16.dp)
        Box(Modifier.size(43.dp).then(if (com.example.taskorganizer.ui.theme.OrganizerPalette.sunsetGlow) Modifier.sunsetGlow(calendarShape) else Modifier).clip(calendarShape).background(CardBlue.copy(alpha = .92f)).border(1.dp, Gold.copy(alpha = .24f), calendarShape).clickable(onClick = onOpenCalendar).semantics { contentDescription = openCalendarDescription; role = Role.Button }, contentAlignment = Alignment.Center) {
            androidx.compose.material3.Icon(androidx.compose.ui.res.painterResource(R.drawable.ic_nav_calendar), null, tint = Gold)
        }
    }
}

@Composable
private fun HomeWeekStrip(weekDays: List<LocalDate>, selectedDate: LocalDate, currentDate: LocalDate, tasks: List<OrganizerTask>, onSelect: (LocalDate) -> Unit) {
    val uiLocale = organizerLocale(LocalResources.current.configuration.locales[0] ?: Locale.ITALIAN)
    var dragDistance by remember { mutableStateOf(0f) }
    val threshold = with(LocalDensity.current) { 80.dp.toPx() }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp).pointerInput(selectedDate) {
            detectHorizontalDragGestures(
                onHorizontalDrag = { _, amount -> dragDistance += amount },
                onDragEnd = { when { dragDistance <= -threshold -> onSelect(selectedDate.plusWeeks(1)); dragDistance >= threshold -> onSelect(selectedDate.minusWeeks(1)) }; dragDistance = 0f },
                onDragCancel = { dragDistance = 0f }
            )
        }, horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        weekDays.forEach { date ->
            val selected = date == selectedDate
            val pendingCount = tasks.count { it.date == date.toString() && !it.completed }
            val completedCount = tasks.count { it.date == date.toString() && it.completed }
            val hasPending = pendingCount > 0
            val hasCompleted = completedCount > 0
            val dayDescription = stringResource(R.string.home_week_day_accessibility, date.dayOfWeek.getDisplayName(TextStyle.FULL, uiLocale), date.dayOfMonth, pendingCount, completedCount)
            val dayShape = RoundedCornerShape(17.dp)
            Column(
                Modifier.weight(1f)
                    .then(if (com.example.taskorganizer.ui.theme.OrganizerPalette.sunsetGlow) Modifier.sunsetGlow(dayShape, strong = selected) else Modifier)
                    .then(if (selected && com.example.taskorganizer.ui.theme.OrganizerPalette.gradientTaskCards) Modifier.sunsetPrimarySurface(dayShape) else Modifier.background(if (selected) Gold else CardBlue.copy(alpha = .88f), dayShape))
                    .then(
                        if (com.example.taskorganizer.ui.theme.OrganizerPalette.sunsetGlow) Modifier.border(1.25.dp, sunsetBorderBrush(), dayShape)
                        else if (date == currentDate && !selected) Modifier.border(1.dp, Gold, dayShape)
                        else Modifier
                    )
                    .semantics {
                        contentDescription = dayDescription
                        role = Role.Button
                    }
                    .clickable { onSelect(date) }.padding(vertical = 9.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(date.dayOfWeek.getDisplayName(TextStyle.SHORT, uiLocale).removeSuffix(".").replaceFirstChar { it.titlecase(uiLocale) }, color = if (selected && com.example.taskorganizer.ui.theme.OrganizerPalette.sunsetGlow) Color.White else if (selected) NightBlue else SoftText, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text(date.dayOfMonth.toString(), color = if (selected && com.example.taskorganizer.ui.theme.OrganizerPalette.sunsetGlow) Color.White else if (selected) NightBlue else MainText, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (hasPending) Box(Modifier.size(4.dp).background(if (selected && com.example.taskorganizer.ui.theme.OrganizerPalette.sunsetGlow) Color.White else if (selected) NightBlue else Gold, CircleShape))
                    if (hasCompleted) Box(Modifier.size(4.dp).background(if (selected) NightBlue else Success, CircleShape))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DailySummaryCard(isToday: Boolean, completed: Int, total: Int, nextTime: String?) {
    val progress = if (total == 0) 0f else completed.toFloat() / total
    val summaryShape = RoundedCornerShape(24.dp)
    Column(
        Modifier.fillMaxWidth().then(if (com.example.taskorganizer.ui.theme.OrganizerPalette.sunsetGlow) Modifier.sunsetGlow(summaryShape) else Modifier).background(CardBlue.copy(alpha = .92f), summaryShape)
            .then(if (com.example.taskorganizer.ui.theme.OrganizerPalette.sunsetGlow) Modifier.border(1.5.dp, sunsetBorderBrush(), summaryShape) else Modifier)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(if (isToday) R.string.home_today_completion else R.string.home_date_completion, completed, total), color = MainText, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
            Text(if (nextTime != null) stringResource(R.string.home_next_time, nextTime) else stringResource(R.string.home_no_next), color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        if (com.example.taskorganizer.ui.theme.OrganizerPalette.currentTheme == com.example.taskorganizer.ui.theme.OrganizerTheme.CARTA_DORATA) {
            Box(Modifier.fillMaxWidth().height(7.dp).clip(CircleShape).background(Color(0xFFE6D8BD)).semantics { progressBarRangeInfo = androidx.compose.ui.semantics.ProgressBarRangeInfo(progress, 0f..1f) }) {
                Box(Modifier.fillMaxWidth(progress.coerceIn(0f, 1f)).height(7.dp).background(goldFoilBrush()))
            }
        } else {
            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth().height(7.dp).clip(CircleShape), color = Gold, trackColor = CardBlueLight)
        }
    }
}

@Composable
private fun HomeFilters(filter: String, tasks: List<OrganizerTask>, completed: Int, onChange: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("all" to stringResource(R.string.home_filter_all, tasks.size), "scheduled" to stringResource(R.string.home_filter_todo, tasks.count { !it.completed }), "alarm" to stringResource(R.string.home_filter_alarms, tasks.count { it.alarmEnabled }), "completed" to stringResource(R.string.home_filter_done, completed)).forEach { (key, label) ->
            val selected = filter == key
            val shape = RoundedCornerShape(50)
            Text(label, color = if (selected && com.example.taskorganizer.ui.theme.OrganizerPalette.sunsetGlow) Color.White else if (selected) NightBlue else MainText, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, modifier = (if (selected) Modifier.sunsetPrimarySurface(shape).sunsetGlow(shape, strong = true) else Modifier.background(CardBlue.copy(alpha = .88f), shape).sunsetGlow(shape)).clickable { onChange(key) }.padding(horizontal = 14.dp, vertical = 9.dp))
        }
    }
}

@Composable
private fun HomeAccountDrawer(
    nickname: String,
    account: SignedInAccount?,
    onOpenActivities: () -> Unit,
    onOpenLists: () -> Unit,
    onOpenCalendar: () -> Unit,
    onOpenTimeLog: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onClose: () -> Unit
) {
    var closeDragDistance by remember { mutableStateOf(0f) }
    val closeThreshold = with(LocalDensity.current) { 80.dp.toPx() }
    ModalDrawerSheet(
        drawerContainerColor = CardBlue,
        modifier = Modifier
            .widthIn(max = 304.dp)
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onHorizontalDrag = { _, amount -> closeDragDistance += amount },
                    onDragEnd = {
                        if (closeDragDistance <= -closeThreshold) onClose()
                        closeDragDistance = 0f
                    },
                    onDragCancel = { closeDragDistance = 0f }
                )
            }
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 22.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                AccountAvatar(account?.photoUrl, account?.email?.firstOrNull()?.uppercase() ?: nickname.firstOrNull()?.uppercase() ?: "U", {})
                Column(Modifier.weight(1f)) {
                    Text(account?.displayName?.ifBlank { nickname } ?: nickname, color = MainText, fontWeight = FontWeight.ExtraBold)
                    Text(if (account == null) stringResource(R.string.today_modalita_ospite) else stringResource(R.string.today_account_collegato), color = Gold, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                TextButton(onClick = onClose) { Text(stringResource(R.string.today_chiudi), color = Gold, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
            }
            HorizontalDivider(color = CardBlueLight, modifier = Modifier.padding(vertical = 10.dp))
            Text(stringResource(R.string.today_menu), color = SoftText, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(start = 12.dp, bottom = 3.dp))
            HomeDrawerItem(R.drawable.ic_nav_activities, stringResource(R.string.home_drawer_activities), onOpenActivities)
            HomeDrawerItem(R.drawable.ic_nav_lists, stringResource(R.string.home_drawer_lists), onOpenLists)
            HomeDrawerItem(R.drawable.ic_nav_calendar, stringResource(R.string.home_drawer_calendar), onOpenCalendar)
            HomeDrawerItem(R.drawable.ic_nav_time_log, stringResource(R.string.home_drawer_timelog), onOpenTimeLog)
            HomeDrawerItem(R.drawable.ic_nav_settings, stringResource(R.string.home_drawer_settings), onOpenSettings)
            HomeDrawerItem(R.drawable.ic_nav_privacy, stringResource(R.string.home_drawer_privacy), onOpenPrivacy)
        }
    }
}

@Composable
private fun HomeDrawerItem(icon: Int, label: String, onClick: () -> Unit) {
    NavigationDrawerItem(
        label = { Text(label, fontWeight = FontWeight.SemiBold) }, selected = false,
        icon = { Icon(androidx.compose.ui.res.painterResource(icon), contentDescription = null, tint = Gold) }, onClick = onClick, shape = RoundedCornerShape(15.dp),
        colors = NavigationDrawerItemDefaults.colors(unselectedContainerColor = CardBlue, unselectedTextColor = MainText, unselectedIconColor = Gold)
    )
}
