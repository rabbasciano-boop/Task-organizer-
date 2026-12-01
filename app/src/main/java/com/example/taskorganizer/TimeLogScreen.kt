package com.example.taskorganizer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale
import kotlinx.coroutines.delay
import androidx.lifecycle.ViewModelProvider
import androidx.fragment.app.FragmentActivity
import android.os.SystemClock

private enum class TimeLogTab(val label: Int, val icon: Int) {
    DASHBOARD(R.string.time_log_tab_dashboard, R.drawable.ic_time_dashboard),
    INSERT(R.string.time_log_tab_insert, R.drawable.ic_time_add),
    SUMMARY(R.string.time_log_tab_summary, R.drawable.ic_time_summary),
    SETTINGS(R.string.time_log_tab_settings, R.drawable.ic_time_rate)
}

/** Independent work-hours area. It deliberately keeps its own bottom navigation, like the supplied TimeLog Pro design. */
@Composable
internal fun TimeLogScreen(
    profileId: String,
    entries: List<WorkLogEntry>,
    settings: WorkLogSettings,
    activeTimerStartedAt: Long?,
    activeTimerAutoStop: WorkTimerAutoStop?,
    notificationPermissionAllowed: Boolean,
    timerStartPending: Boolean,
    onSaveEntry: (WorkLogEntry, (Boolean) -> Unit) -> Unit,
    onDeleteEntry: (String, (Boolean) -> Unit) -> Unit,
    onSaveSettings: (WorkLogSettings) -> Unit,
    onStartTimer: (Int, String) -> Unit,
    onTimerDraftChanged: (Long, Int, String) -> Unit,
    onStopTimer: (Long, List<WorkLogEntry>, (Boolean) -> Unit) -> Unit,
    onExportCsv: (String, String) -> Unit,
    onBack: () -> Unit
) {
    val addEntryDescription = stringResource(R.string.timelog_add_entry_accessibility)
    var tabName by rememberSaveable { mutableStateOf(TimeLogTab.DASHBOARD.name) }
    val tab = TimeLogTab.valueOf(tabName)
    var editor by remember { mutableStateOf<WorkLogEntry?>(null) }
    var resetEditorToken by rememberSaveable { mutableIntStateOf(0) }
    var timerSaving by remember { mutableStateOf(false) }
    var timerSaved by remember { mutableStateOf(false) }
    var timerSegmentCount by remember { mutableIntStateOf(0) }
    var newlySavedEntry by remember { mutableStateOf<WorkLogEntry?>(null) }
    var timerStopError by remember { mutableStateOf<String?>(null) }
    val activity = LocalActivity.current as FragmentActivity
    val undoState = remember(activity, profileId) { ViewModelProvider(activity)["time_log_undo_$profileId", TimeLogUndoViewModel::class.java] }
    val pendingDeletions = undoState.pendingDeletions
    val pendingRestores = undoState.pendingRestores
    LaunchedEffect(undoState) {
        // A configuration change can consume the whole undo window while the UI is rebuilding.
        val minimumExpiry = SystemClock.elapsedRealtime() + 6_000L
        pendingDeletions.indices.forEach { index ->
            val pending = pendingDeletions[index]
            if (pending.expiresAtElapsed < minimumExpiry) pendingDeletions[index] = pending.copy(expiresAtElapsed = minimumExpiry)
        }
    }
    pendingDeletions.forEach { deleted ->
        key(deleted.entry.id) {
            val restoring = deleted.entry.id in pendingRestores
            LaunchedEffect(deleted.entry.id, deleted.expiresAtElapsed, restoring) {
                if (restoring) return@LaunchedEffect
                delay((deleted.expiresAtElapsed - SystemClock.elapsedRealtime()).coerceAtLeast(0L))
                pendingDeletions.removeAll { it.entry.id == deleted.entry.id }
            }
        }
    }
    fun openNewEntry() { editor = null; timerSaved = false; resetEditorToken++; tabName = TimeLogTab.INSERT.name }
    var observedTimerStart by remember { mutableStateOf(activeTimerStartedAt) }
    LaunchedEffect(activeTimerStartedAt, entries) {
        val previous = observedTimerStart
        if (previous != null && activeTimerStartedAt == null) {
            val automaticEntries = (0..3).mapNotNull { index -> entries.firstOrNull { it.id == autoStoppedWorkEntryId(previous, index) && it.autoStopped } }
            automaticEntries.lastOrNull()?.let { saved ->
                editor = saved
                timerSaved = true
                timerSegmentCount = automaticEntries.size
            }
        }
        observedTimerStart = activeTimerStartedAt
    }
    fun saveStoppedTimer(startedAt: Long, recorded: List<WorkLogEntry>) {
        timerSaving = true
        onStopTimer(startedAt, recorded) { saved ->
            if (saved) {
                timerSegmentCount = recorded.size
                editor = recorded.last()
                newlySavedEntry = recorded.last()
            }
            timerSaving = false
            timerSaved = saved
        }
    }
    BackHandler {
        if (tab != TimeLogTab.DASHBOARD) tabName = TimeLogTab.DASHBOARD.name else onBack()
    }
    Scaffold(
        containerColor = NightBlue,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TimeLogHeader(
                hourlyRateCents = settings.hourlyRateCents,
                activeTimerStartedAt = activeTimerStartedAt,
                activeTimerAutoStop = activeTimerAutoStop,
                onBack = onBack,
                onOpenTimer = { tabName = TimeLogTab.INSERT.name },
                onSaveRate = { cents -> onSaveSettings(settings.copy(hourlyRateCents = cents)) }
            )
        },
        bottomBar = {
            Column {
            if (pendingDeletions.isNotEmpty()) {
                Column(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 180.dp).verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    pendingDeletions.forEach { deleted ->
                        key(deleted.entry.id) {
                            TimeLogUndoCard(onUndo = {
                                if (deleted.entry.id !in pendingRestores) {
                                    pendingRestores += deleted.entry.id
                                    onSaveEntry(deleted.entry) { saved ->
                                        if (saved) pendingDeletions.removeAll { it.entry.id == deleted.entry.id }
                                        pendingRestores.remove(deleted.entry.id)
                                    }
                                }
                            })
                        }
                    }
                }
            }
            NavigationBar(containerColor = CardBlue) {
                TimeLogTab.entries.forEach { item ->
                    NavigationBarItem(
                        selected = tab == item,
                        onClick = { tabName = item.name },
                        icon = { Icon(painterResource(item.icon), contentDescription = null) },
                        label = { Text(stringResource(item.label), maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 11.sp) },
                        alwaysShowLabel = false,
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Gold, selectedTextColor = Gold, indicatorColor = CardBlueLight,
                            unselectedIconColor = SoftText, unselectedTextColor = SoftText
                        )
                    )
                }
            }
            }
        },
        floatingActionButton = {
            if (tab == TimeLogTab.DASHBOARD) FloatingActionButton(
                onClick = ::openNewEntry, containerColor = Gold, contentColor = NightBlue,
                shape = CircleShape, modifier = Modifier.semantics { contentDescription = addEntryDescription }
            ) { Text("+", fontSize = 28.sp, fontWeight = FontWeight.Bold) }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding).organizerBackground()) {
            when (tab) {
                TimeLogTab.DASHBOARD -> TimeLogDashboard(entries.filterNot { candidate -> pendingDeletions.any { it.entry.id == candidate.id } }, settings.hourlyRateCents, newlySavedEntry, { newlySavedEntry = null }, { editor = it; timerSaved = false; resetEditorToken++; tabName = TimeLogTab.INSERT.name }) { entry ->
                    if (pendingDeletions.none { it.entry.id == entry.id }) {
                        pendingDeletions += PendingWorkDeletion(entry, SystemClock.elapsedRealtime() + 6_000L)
                        onDeleteEntry(entry.id) { saved ->
                            if (!saved) pendingDeletions.removeAll { it.entry.id == entry.id }
                        }
                    }
                }
                TimeLogTab.INSERT -> TimeLogEntryEditor(
                    existing = editor, resetToken = resetEditorToken, settings = settings,
                    activeTimerStartedAt = activeTimerStartedAt, activeTimerAutoStop = activeTimerAutoStop, notificationPermissionAllowed = notificationPermissionAllowed,
                    timerSaving = timerSaving || timerStartPending, timerSaved = timerSaved, timerSegmentCount = timerSegmentCount,
                    onStartTimer = { breakMinutes, notes -> timerSaved = false; onStartTimer(breakMinutes, notes) },
                    onTimerDraftChanged = onTimerDraftChanged,
                    onStopTimer = { startedAt, breakMinutes, notes ->
                        val start = LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(startedAt), java.time.ZoneId.systemDefault())
                        val now = LocalDateTime.now()
                        val timer = activeTimerAutoStop
                        val elapsed = android.os.SystemClock.elapsedRealtime()
                        val boot = WorkTimerAutoStopScheduler.currentBootCount(activity)
                        val recorded = if (timer != null && workTimerRemaining(timer, System.currentTimeMillis(), elapsed, boot) == 0L) {
                            autoStoppedWorkEntries(startedAt, timer.copy(breakMinutes = breakMinutes, notes = notes), java.time.ZoneId.systemDefault())
                        } else timerWorkEntries(start, now, breakMinutes, notes)
                        if (recorded.isEmpty()) timerStopError = activity.getString(R.string.timer_stop_too_short)
                        else saveStoppedTimer(startedAt, recorded)
                    },
                    onSave = { entry -> onSaveEntry(entry) { saved -> if (saved) { editor = null; tabName = TimeLogTab.DASHBOARD.name } } },
                    onCancel = { editor = null; tabName = TimeLogTab.DASHBOARD.name }
                )
                TimeLogTab.SUMMARY -> TimeLogSummary(entries.filterNot { candidate -> pendingDeletions.any { it.entry.id == candidate.id } }, settings.hourlyRateCents, onExportCsv)
                TimeLogTab.SETTINGS -> TimeLogSettingsPage(settings, onSaveSettings)
            }
        }
    }
    timerStopError?.let { message ->
        AlertDialog(
            onDismissRequest = { timerStopError = null },
            containerColor = CardBlue,
            title = { Text(stringResource(R.string.time_log_timer_ancora_attivo), color = MainText) },
            text = { Text(message, color = SoftText) },
            confirmButton = { TextButton(onClick = { timerStopError = null }) { Text(stringResource(R.string.time_log_va_bene), color = Gold) } }
        )
    }
}

@Composable
private fun TimeLogHeader(hourlyRateCents: Long, activeTimerStartedAt: Long?, activeTimerAutoStop: WorkTimerAutoStop?, onBack: () -> Unit, onOpenTimer: () -> Unit, onSaveRate: (Long) -> Unit) {
    val backDescription = stringResource(R.string.timelog_back_accessibility)
    val rateDescription = stringResource(R.string.timelog_change_rate_accessibility)
    val elapsed = rememberElapsed(activeTimerStartedAt, activeTimerAutoStop)
    var editRate by remember { mutableStateOf(false) }
    Surface(color = CardBlue.copy(alpha = .97f), shadowElevation = 2.dp) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 20.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp).semantics { contentDescription = backDescription }) { Icon(painterResource(R.drawable.ic_arrow_left), contentDescription = null, tint = MainText) }
            Box(Modifier.size(38.dp).background(Gold, RoundedCornerShape(13.dp)), contentAlignment = Alignment.Center) { Icon(painterResource(R.drawable.ic_nav_time_log), contentDescription = null, tint = NightBlue) }
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.time_log_registro_ore), color = MainText, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                Text(stringResource(R.string.time_log_gestione_ore_e_paga), color = SoftText, fontSize = 11.sp, fontWeight = FontWeight.Medium)
            }
            if (activeTimerStartedAt != null) TextButton(onClick = onOpenTimer, colors = ButtonDefaults.textButtonColors(contentColor = Danger)) { Text(stringResource(R.string.time_log_in_corso, formatElapsed(elapsed)), fontWeight = FontWeight.ExtraBold, fontSize = 11.sp) }
            else Text(
                formatHourlyRate(hourlyRateCents), color = Gold, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.background(CardBlueLight, RoundedCornerShape(50)).clickable { editRate = true }.semantics { contentDescription = rateDescription }.padding(horizontal = 10.dp, vertical = 7.dp)
            )
        }
    }
    if (editRate) TimeLogRateDialog(hourlyRateCents, onDismiss = { editRate = false }) { cents ->
        onSaveRate(cents)
        editRate = false
    }
}

@Composable
private fun TimeLogDashboard(entries: List<WorkLogEntry>, rateCents: Long, newlySavedEntry: WorkLogEntry?, onSavedEntryShown: () -> Unit, onEdit: (WorkLogEntry) -> Unit, onDelete: (WorkLogEntry) -> Unit) {
    val uiLocale = organizerLocale(LocalResources.current.configuration.locales[0] ?: Locale.ITALIAN)
    var period by rememberSaveable { mutableStateOf("week") }
    var selectedDateText by rememberSaveable { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()
    LaunchedEffect(newlySavedEntry?.id, entries) {
        val saved = newlySavedEntry ?: return@LaunchedEffect
        if (entries.none { it.id == saved.id }) return@LaunchedEffect
        selectedDateText = saved.date
        listState.scrollToItem(3)
        onSavedEntryShown()
    }
    val selectedDate = selectedDateText?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    val filtered = remember(entries, period, selectedDateText) {
        (if (selectedDate == null) filterWorkEntries(entries, period) else entries.filter { it.date == selectedDate.toString() })
            .sortedWith(compareByDescending<WorkLogEntry> { it.date }.thenByDescending { it.startTime })
    }
    val minutes = filtered.sumOf(::workMinutes)
    val days = filtered.map { it.date }.distinct().size
    LazyColumn(
        Modifier.fillMaxSize().widthIn(max = 600.dp), state = listState, contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item { TimeLogPeriodTabs(period, listOf("week" to stringResource(R.string.timelog_period_week_current), "month" to stringResource(R.string.timelog_period_month_current))) { period = it } }
        item {
            TimeLogCalendar(entries = entries, selectedDate = selectedDate) { date ->
                selectedDateText = if (date == selectedDate) null else date.toString()
            }
        }
        item { WorkOverviewCard(selectedDate?.format(DateTimeFormatter.ofPattern("d MMMM", uiLocale))?.replaceFirstChar { it.titlecase(uiLocale) } ?: stringResource(if (period == "week") R.string.timelog_period_week_in_progress else R.string.timelog_period_month_in_progress), days, minutes, rateCents) }
        item { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text(stringResource(R.string.time_log_registrazioni_recenti), color = MainText, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp); Text(stringResource(R.string.time_log_tocca_per_modificare), color = SoftText, fontSize = 11.sp) } }
        if (filtered.isEmpty()) item { EmptyState(stringResource(R.string.time_log_nessun_orario_registrato), stringResource(R.string.time_log_tocca_per_aggiungere_la_tua_prima_giornata_la)) }
        else items(filtered, key = { it.id }) { entry -> WorkEntryCard(entry, rateCents, { onEdit(entry) }, { onDelete(entry) }) }
        item { Spacer(Modifier.height(70.dp)) }
    }
}

@Composable
private fun WorkOverviewCard(label: String, days: Int, minutes: Int, rateCents: Long) {
    Column(Modifier.fillMaxWidth().background(CardBlue, RoundedCornerShape(28.dp)).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text(label, color = SoftText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold); Text(pluralStringResource(R.plurals.time_log_days, days, days), color = MainText, fontSize = 11.sp, modifier = Modifier.background(CardBlueLight, RoundedCornerShape(50)).padding(horizontal = 9.dp, vertical = 3.dp)) }
        Row(Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) { Text(stringResource(R.string.time_log_ore_totali), color = SoftText, fontSize = 12.sp); Text(formatWorkMinutes(minutes), color = MainText, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold) }
            Column(Modifier.weight(1f).padding(start = 16.dp).border(1.dp, Gold.copy(alpha = .25f), RoundedCornerShape(1.dp)).padding(start = 16.dp)) { Text(stringResource(R.string.time_log_guadagno_stimato), color = SoftText, fontSize = 12.sp); Text(localizedCurrency(workEarningsCents(minutes, rateCents)), color = Success, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold) }
        }
    }
}

@Composable
private fun WorkEntryCard(entry: WorkLogEntry, rateCents: Long, onEdit: () -> Unit, onDelete: () -> Unit) {
    val uiLocale = organizerLocale(LocalResources.current.configuration.locales[0] ?: Locale.ITALIAN)
    var deleteArmed by remember(entry.id) { mutableStateOf(false) }
    val date = remember(entry.date) { runCatching { LocalDate.parse(entry.date) }.getOrNull() }
    if (LocalDensity.current.fontScale > 1.3f) {
        Card(Modifier.fillMaxWidth().clickable(onClick = onEdit), shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = CardBlue)) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(date?.format(DateTimeFormatter.ofPattern("EEEE d MMMM", uiLocale))?.replaceFirstChar { it.titlecase(uiLocale) } ?: entry.date, color = MainText, fontWeight = FontWeight.ExtraBold)
                Text(stringResource(R.string.timelog_time_range, entry.startTime, entry.endTime, if (isOvernightWorkShift(entry.startTime, entry.endTime)) stringResource(R.string.timelog_overnight_suffix) else ""), color = SoftText, fontSize = 12.sp)
                Text(if (entry.notes.isBlank()) stringResource(R.string.timelog_no_notes) else entry.notes, color = if (entry.notes.isBlank()) SoftText else MainText, fontSize = 12.sp)
                if (entry.breakMinutes > 0) Text(stringResource(R.string.time_log_pausa_min_2, entry.breakMinutes), color = SoftText, fontSize = 11.sp)
                Text(formatWorkMinutes(workMinutes(entry)), color = MainText, fontWeight = FontWeight.ExtraBold)
                Text(localizedCurrency(workEarningsCents(workMinutes(entry), rateCents)), color = Success, fontWeight = FontWeight.Bold)
                TextButton(onClick = onEdit) { Text(stringResource(R.string.time_log_modifica), color = Gold) }
                TextButton(onClick = { if (deleteArmed) onDelete() else deleteArmed = true }) { Text(if (deleteArmed) stringResource(R.string.time_log_conferma_2) else stringResource(R.string.time_log_elimina_2), color = Danger) }
            }
        }
        return
    }
    Card(Modifier.fillMaxWidth().clickable(onClick = onEdit), shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = CardBlue)) {
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.width(4.dp).height(92.dp).background(Success, CircleShape))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { Text(date?.format(DateTimeFormatter.ofPattern("MMM d", uiLocale))?.replaceFirstChar { it.titlecase(uiLocale) } ?: entry.date, color = MainText, fontWeight = FontWeight.ExtraBold); date?.let { safeDate -> Text(safeDate.dayOfWeek.getDisplayName(TextStyle.SHORT, uiLocale).replaceFirstChar { it.titlecase(uiLocale) }, color = Success, fontSize = 11.sp, modifier = Modifier.background(Success.copy(alpha = .13f), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 3.dp)) }; Text(stringResource(R.string.timelog_time_range, entry.startTime, entry.endTime, if (isOvernightWorkShift(entry.startTime, entry.endTime)) stringResource(R.string.timelog_overnight_suffix) else ""), color = SoftText, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                Text(if (entry.notes.isBlank()) stringResource(R.string.timelog_no_notes) else entry.notes, color = if (entry.notes.isBlank()) SoftText else MainText, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 9.dp))
                if (entry.autoStopped) Text(stringResource(R.string.work_timer_auto_entry), color = Gold, fontSize = 11.sp)
                Row(Modifier.fillMaxWidth().padding(top = 9.dp), horizontalArrangement = Arrangement.End) { if (entry.breakMinutes > 0) Text(stringResource(R.string.time_log_pausa_min_3, entry.breakMinutes), color = SoftText, fontSize = 10.sp, modifier = Modifier.weight(1f)); TextButton(onClick = onEdit, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) { Text(stringResource(R.string.time_log_modifica), color = Gold, fontSize = 11.sp) }; TextButton(onClick = { if (deleteArmed) onDelete() else deleteArmed = true }, contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)) { Text(if (deleteArmed) stringResource(R.string.time_log_conferma_2) else stringResource(R.string.time_log_elimina_2), color = Danger, fontSize = 11.sp) } }
            }
            Column(horizontalAlignment = Alignment.End) { Text(formatWorkMinutes(workMinutes(entry)), color = MainText, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold); Text(localizedCurrency(workEarningsCents(workMinutes(entry), rateCents)), color = Success, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun TimeLogEntryEditor(existing: WorkLogEntry?, resetToken: Int, settings: WorkLogSettings, activeTimerStartedAt: Long?, activeTimerAutoStop: WorkTimerAutoStop?, notificationPermissionAllowed: Boolean, timerSaving: Boolean, timerSaved: Boolean, timerSegmentCount: Int, onStartTimer: (Int, String) -> Unit, onTimerDraftChanged: (Long, Int, String) -> Unit, onStopTimer: (Long, Int, String) -> Unit, onSave: (WorkLogEntry) -> Unit, onCancel: () -> Unit) {
    val invalidDateTime = stringResource(R.string.timelog_validation_date_time)
    val seed = remember(existing?.id, resetToken) { existing ?: WorkLogEntry(date = LocalDate.now().toString(), startTime = "09:00", endTime = "18:00", breakMinutes = activeTimerAutoStop?.breakMinutes ?: 60, notes = activeTimerAutoStop?.notes.orEmpty()) }
    var dateText by rememberSaveable(resetToken) { mutableStateOf(formatItalianDate(seed.date)) }
    var startText by rememberSaveable(resetToken) { mutableStateOf(seed.startTime) }
    var endText by rememberSaveable(resetToken) { mutableStateOf(seed.endTime) }
    var breakText by rememberSaveable(resetToken) { mutableStateOf(seed.breakMinutes.toString()) }
    var notes by rememberSaveable(resetToken) { mutableStateOf(seed.notes) }
    var error by rememberSaveable(resetToken) { mutableStateOf<String?>(null) }
    LaunchedEffect(existing?.id, timerSaved) {
        if (timerSaved && existing != null) {
            dateText = formatItalianDate(existing.date)
            startText = existing.startTime
            endText = existing.endTime
        }
    }
    val elapsed = rememberElapsed(activeTimerStartedAt, activeTimerAutoStop)
    val parsedDate = parseItalianDate(dateText)
    val start = normalizeTime(startText)
    val end = normalizeTime(endText)
    val minutes = if (start != null && end != null) workMinutes(start, end, breakText.toIntOrNull() ?: 0) else 0
    LazyColumn(Modifier.fillMaxSize().widthIn(max = 600.dp), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            Column(Modifier.fillMaxWidth().background(CardBlue, RoundedCornerShape(26.dp)).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.size(35.dp).background(Gold.copy(alpha = .15f), CircleShape), contentAlignment = Alignment.Center) { Icon(painterResource(R.drawable.ic_nav_time_log), contentDescription = null, tint = Gold, modifier = Modifier.size(18.dp)) }; Column(Modifier.padding(start = 10.dp).weight(1f)) { Text(stringResource(R.string.time_log_timer_dal_vivo), color = MainText, fontWeight = FontWeight.ExtraBold); Text(stringResource(R.string.time_log_timbra_entrata_e_uscita_in_tempo_reale), color = SoftText, fontSize = 11.sp) }; Text(if (activeTimerStartedAt == null) stringResource(R.string.time_log_in_attesa) else stringResource(R.string.time_log_in_corso_2), color = if (activeTimerStartedAt == null) SoftText else Success, fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                Text(formatElapsed(elapsed), color = MainText, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().background(NightBlue.copy(alpha = .25f), RoundedCornerShape(18.dp)).padding(13.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) { Button(onClick = { onStartTimer((breakText.toIntOrNull() ?: 0).coerceIn(0, 480), notes.trim()) }, enabled = activeTimerStartedAt == null && !timerSaving, modifier = Modifier.weight(1f), shape = RoundedCornerShape(16.dp), colors = ButtonDefaults.buttonColors(containerColor = Success, contentColor = NightBlue)) { Text(stringResource(R.string.time_log_timbra_entrata), fontSize = 12.sp) }; Button(onClick = { activeTimerStartedAt?.let { onStopTimer(it, (breakText.toIntOrNull() ?: 0).coerceIn(0, 480), notes.trim()) } }, enabled = activeTimerStartedAt != null && !timerSaving, modifier = Modifier.weight(1f), shape = RoundedCornerShape(16.dp), colors = ButtonDefaults.buttonColors(containerColor = Danger, contentColor = MainText)) { Text(if (timerSaving) stringResource(R.string.time_log_salvataggio) else stringResource(R.string.time_log_timbra_uscita), fontSize = 12.sp) } }
                Text(stringResource(if (activeTimerStartedAt != null && activeTimerAutoStop == null) R.string.work_timer_legacy_explanation else R.string.work_timer_auto_explanation), color = SoftText, fontSize = 12.sp)
                if (!notificationPermissionAllowed) Text(stringResource(R.string.work_timer_notifications_disabled), color = SoftText, fontSize = 12.sp)
                if (timerSaved) Text(if (timerSegmentCount > 1) pluralStringResource(R.plurals.timelog_saved_entries_message, timerSegmentCount, timerSegmentCount) else stringResource(R.string.timelog_saved_entry_message), color = Success, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
        item { TimeLogSectionTitle(stringResource(R.string.time_log_turni_preimpostati), stringResource(R.string.time_log_tocca_un_turno_per_compilare_gli_orari)) }
        item { Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { settings.presets.forEach { preset -> AssistChip(onClick = { startText = preset.startTime; endText = preset.endTime; breakText = preset.breakMinutes.toString(); activeTimerStartedAt?.let { onTimerDraftChanged(it, preset.breakMinutes.coerceIn(0, 480), notes) } }, label = { Text("${preset.name} (${preset.startTime}-${preset.endTime})", maxLines = 1) }, colors = AssistChipDefaults.assistChipColors(containerColor = CardBlueLight, labelColor = MainText), border = null) } } }
        item {
            Column(Modifier.fillMaxWidth().background(CardBlue, RoundedCornerShape(26.dp)).padding(18.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text(if (existing == null) stringResource(R.string.time_log_registra_giornata) else stringResource(R.string.time_log_modifica_giornata), color = MainText, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp); if (existing != null) TextButton(onClick = onCancel) { Text(stringResource(R.string.time_log_chiudi), color = SoftText) } }
                if (existing != null) Text(stringResource(R.string.time_log_voce_gia_salvata_puoi_aggiungere_o_modificare), color = SoftText, fontSize = 11.sp)
                OutlinedTextField(value = dateText, onValueChange = { dateText = it; error = null }, label = { Text(stringResource(R.string.time_log_data_lavorativa_gg_mm_aaaa)) }, modifier = Modifier.fillMaxWidth(), singleLine = true, colors = editorFieldColors())
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TimeLogTimeField(value = startText, label = stringResource(R.string.editor_start_time), onValueChange = { startText = it; error = null }, modifier = Modifier.weight(1f))
                    TimeLogTimeField(value = endText, label = stringResource(R.string.editor_end_time), onValueChange = { endText = it; error = null }, modifier = Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) { OutlinedTextField(value = breakText, onValueChange = { breakText = it.filter(Char::isDigit); error = null; activeTimerStartedAt?.let { started -> onTimerDraftChanged(started, (breakText.toIntOrNull() ?: 0).coerceIn(0, 480), notes) } }, label = { Text(stringResource(R.string.time_log_pausa_min)) }, modifier = Modifier.weight(1f), singleLine = true, colors = compactEditorFieldColors()); Column(Modifier.weight(1f).background(Gold.copy(alpha = .12f), RoundedCornerShape(16.dp)).padding(10.dp), horizontalAlignment = Alignment.End) { Text(stringResource(R.string.time_log_totale_netto), color = SoftText, fontSize = 10.sp); Text(if (start != null && end != null && isOvernightWorkShift(start, end)) stringResource(R.string.timelog_work_minutes_overnight, formatWorkMinutes(minutes)) else formatWorkMinutes(minutes), color = MainText, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold); Text(localizedCurrency(workEarningsCents(minutes, settings.hourlyRateCents)), color = MainText, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold) } }
                OutlinedTextField(value = notes, onValueChange = { notes = it; activeTimerStartedAt?.let { started -> onTimerDraftChanged(started, (breakText.toIntOrNull() ?: 0).coerceIn(0, 480), notes) } }, label = { Text(stringResource(R.string.time_log_note_attivita_svolta)) }, placeholder = { Text(stringResource(R.string.time_log_es_riunione_progetto_consegna)) }, modifier = Modifier.fillMaxWidth().heightIn(min = 112.dp), colors = editorFieldColors())
                error?.let { Text(it, color = Danger, fontSize = 12.sp) }
                Button(onClick = {
                    val safeDate = parsedDate
                    if (safeDate == null || start == null || end == null || start == end) error = invalidDateTime
                    else onSave(seed.copy(date = safeDate.toString(), startTime = start, endTime = end, breakMinutes = (breakText.toIntOrNull() ?: 0).coerceIn(0, 480), notes = notes.trim()))
                }, modifier = Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(16.dp), colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = NightBlue)) { Text(if (existing == null) stringResource(R.string.time_log_salva_registrazione) else stringResource(R.string.time_log_aggiorna_registrazione), fontWeight = FontWeight.ExtraBold) }
            }
        }
    }
}

@Composable
private fun TimeLogRateDialog(hourlyRateCents: Long, onDismiss: () -> Unit, onSave: (Long) -> Unit) {
    val invalidRate = stringResource(R.string.timelog_validation_rate)
    val uiLocale = organizerLocale(LocalResources.current.configuration.locales[0] ?: Locale.ITALIAN)
    var value by remember(hourlyRateCents, uiLocale) { mutableStateOf(formatAmountForInput(hourlyRateCents, uiLocale)) }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CardBlue,
        title = { Text(stringResource(R.string.time_log_tariffa_oraria), color = MainText, fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.time_log_inserisci_solo_il_valore_in_euro_ad_esempio_1), color = SoftText, fontSize = 12.sp)
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it; error = null },
                    label = { Text(stringResource(R.string.time_log_ora)) },
                    singleLine = true,
                    isError = error != null,
                    colors = editorFieldColors()
                )
                error?.let { Text(it, color = Danger, fontSize = 12.sp) }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.time_log_annulla), color = SoftText) } },
        confirmButton = {
            TextButton(onClick = {
                val cents = parseAmountCents(value, uiLocale)
                if (cents == null) error = invalidRate
                else onSave(cents)
            }) { Text(stringResource(R.string.time_log_salva), color = Gold, fontWeight = FontWeight.ExtraBold) }
        }
    )
}

@Composable
private fun TimeLogCalendar(entries: List<WorkLogEntry>, selectedDate: LocalDate?, onSelected: (LocalDate) -> Unit) {
    val uiLocale = organizerLocale(LocalResources.current.configuration.locales[0] ?: Locale.ITALIAN)
    var shownMonthText by rememberSaveable { mutableStateOf(YearMonth.from(selectedDate ?: LocalDate.now()).toString()) }
    val shownMonth = runCatching { YearMonth.parse(shownMonthText) }.getOrDefault(YearMonth.now())
    val entriesByDate = remember(entries, shownMonth) {
        entries.mapNotNull { entry -> runCatching { LocalDate.parse(entry.date) }.getOrNull() }
            .filter { YearMonth.from(it) == shownMonth }
            .groupingBy { it }
            .eachCount()
    }
    val firstOffset = shownMonth.atDay(1).dayOfWeek.value - 1
    val totalSlots = ((firstOffset + shownMonth.lengthOfMonth() + 6) / 7) * 7
    Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = CardBlue)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.time_log_calendario), color = MainText, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
                IconButton(onClick = { shownMonthText = shownMonth.minusMonths(1).toString() }) { Icon(painterResource(R.drawable.ic_arrow_left), contentDescription = stringResource(R.string.timelog_previous_month_accessibility), tint = Gold) }
                Text(
                    shownMonth.month.getDisplayName(TextStyle.FULL, uiLocale).replaceFirstChar { it.titlecase(uiLocale) } + " ${shownMonth.year}",
                    color = MainText, fontSize = 12.sp, fontWeight = FontWeight.Bold
                )
                IconButton(onClick = { shownMonthText = shownMonth.plusMonths(1).toString() }) { Icon(painterResource(R.drawable.ic_arrow_right), contentDescription = stringResource(R.string.timelog_next_month_accessibility), tint = Gold) }
            }
            Row(Modifier.fillMaxWidth()) {
                listOf(R.string.weekday_mon_short, R.string.weekday_tue_short, R.string.weekday_wed_short, R.string.weekday_thu_short, R.string.weekday_fri_short, R.string.weekday_sat_short, R.string.weekday_sun_short).forEach { day ->
                    Text(stringResource(day), color = SoftText, fontSize = 10.sp, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
                }
            }
            repeat(totalSlots / 7) { row ->
                Row(Modifier.fillMaxWidth()) {
                    repeat(7) { column ->
                        val day = row * 7 + column - firstOffset + 1
                        if (day !in 1..shownMonth.lengthOfMonth()) Spacer(Modifier.weight(1f).height(38.dp))
                        else {
                            val date = shownMonth.atDay(day)
                            val count = entriesByDate[date] ?: 0
                            val isSelected = date == selectedDate
                            val entryCountDescription = pluralStringResource(R.plurals.timelog_calendar_entries_accessibility, count, count)
                            val selectedSuffix = if (isSelected) stringResource(R.string.timelog_calendar_selected_suffix) else ""
                            val dayDescription = stringResource(R.string.timelog_calendar_day_accessibility, date.format(DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", uiLocale)), entryCountDescription, selectedSuffix)
                            Column(
                                modifier = Modifier.weight(1f).height(38.dp).padding(horizontal = 2.dp)
                                    .background(if (isSelected) Gold else if (count > 0) CardBlueLight else CardBlue, RoundedCornerShape(10.dp))
                                    .clickable { onSelected(date) }.semantics {
                                        contentDescription = dayDescription
                                    },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(day.toString(), color = if (isSelected) NightBlue else MainText, fontWeight = if (isSelected || count > 0) FontWeight.ExtraBold else FontWeight.Normal, fontSize = 11.sp)
                                if (count > 0) Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) { repeat(count.coerceAtMost(3)) { Box(Modifier.size(3.dp).background(if (isSelected) NightBlue else Gold, CircleShape)) } }
                            }
                        }
                    }
                }
            }
            Text(if (selectedDate == null) stringResource(R.string.time_log_tocca_un_giorno_per_vedere_le_registrazioni) else stringResource(R.string.time_log_tocca_di_nuovo_il_giorno_selezionato_per_torn), color = SoftText, fontSize = 10.sp)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeLogTimeField(value: String, label: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier) {
    var pickerOpen by remember { mutableStateOf(false) }
    val normalized = normalizeTime(value)
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = { Text("00:00") },
        trailingIcon = { TextButton(onClick = { pickerOpen = true }) { Text(stringResource(R.string.time_log_scegli), color = Gold, fontSize = 10.sp) } },
        modifier = modifier,
        singleLine = true,
        colors = compactEditorFieldColors()
    )
    if (pickerOpen) {
        val now = LocalTime.now()
        val initialHour = normalized?.substringBefore(':')?.toIntOrNull() ?: now.hour
        val initialMinute = normalized?.substringAfter(':')?.toIntOrNull() ?: now.minute
        val pickerState = rememberTimePickerState(initialHour = initialHour, initialMinute = initialMinute, is24Hour = true)
        AlertDialog(
            onDismissRequest = { pickerOpen = false },
            containerColor = CardBlue,
            title = { Text(stringResource(R.string.time_log_scegli_l_orario), color = MainText) },
            text = { TimePicker(state = pickerState) },
            dismissButton = { TextButton(onClick = { pickerOpen = false }) { Text(stringResource(R.string.time_log_annulla), color = SoftText) } },
            confirmButton = { TextButton(onClick = { onValueChange(String.format(Locale.ROOT, "%02d:%02d", pickerState.hour, pickerState.minute)); pickerOpen = false }) { Text(stringResource(R.string.time_log_conferma), color = Gold) } }
        )
    }
}

@Composable
private fun TimeLogSummary(entries: List<WorkLogEntry>, rateCents: Long, onExportCsv: (String, String) -> Unit) {
    val csvHeader = stringResource(R.string.timelog_csv_header)
    val csvLocale = organizerLocale(LocalResources.current.configuration.locales[0] ?: Locale.ITALIAN)
    var period by rememberSaveable { mutableStateOf("month") }
    val filtered = remember(entries, period) { filterWorkEntries(entries, period).sortedByDescending { it.date } }
    val minutes = filtered.sumOf(::workMinutes)
    val days = filtered.map { it.date }.distinct().size
    LazyColumn(Modifier.fillMaxSize().widthIn(max = 600.dp), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { TimeLogPeriodTabs(period, listOf("week" to stringResource(R.string.timelog_period_week), "month" to stringResource(R.string.timelog_period_month), "all" to stringResource(R.string.timelog_period_all))) { period = it } }
        item { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) { TimeLogStat(R.drawable.ic_nav_time_log, stringResource(R.string.timelog_worked_hours), formatWorkMinutes(minutes), Modifier.weight(1f)); TimeLogStat(R.drawable.ic_time_rate, stringResource(R.string.timelog_total_income), localizedCurrency(workEarningsCents(minutes, rateCents)), Modifier.weight(1f)) } }
        item { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) { TimeLogStat(R.drawable.ic_nav_calendar, stringResource(R.string.timelog_worked_days), "$days", Modifier.weight(1f)); TimeLogStat(R.drawable.ic_time_summary, stringResource(R.string.timelog_daily_average), formatWorkMinutes(if (days == 0) 0 else minutes / days), Modifier.weight(1f)) } }
        item { Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = CardBlue)) { Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(stringResource(R.string.time_log_esporta_report), color = MainText, fontWeight = FontWeight.ExtraBold); Text(stringResource(R.string.time_log_scarica_il_foglio_csv_del_periodo), color = SoftText, fontSize = 12.sp) }; Button(onClick = { onExportCsv("TimeLog_Report_${period}_${LocalDate.now()}.csv", workCsv(filtered, rateCents, csvHeader, csvLocale)) }, shape = RoundedCornerShape(15.dp), colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = NightBlue), enabled = filtered.isNotEmpty()) { Text(stringResource(R.string.time_log_csv)) } } } }
        item { Text(pluralStringResource(R.plurals.timelog_detail_entries, filtered.size, filtered.size), color = MainText, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp) }
        if (filtered.isEmpty()) item { EmptyState(stringResource(R.string.time_log_nessun_dato_per_questo_periodo), stringResource(R.string.time_log_aggiungi_una_registrazione_per_visualizzare_l)) }
        else items(filtered, key = { it.id }) { entry -> Row(Modifier.fillMaxWidth().background(CardBlue, RoundedCornerShape(16.dp)).padding(14.dp), verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(formatDisplayDate(entry.date, csvLocale), color = MainText, fontWeight = FontWeight.Bold, fontSize = 13.sp); Text("${entry.startTime} – ${entry.endTime}", color = SoftText, fontSize = 11.sp) }; Text(formatWorkMinutes(workMinutes(entry)), color = MainText, fontSize = 12.sp, fontWeight = FontWeight.Bold); Text(localizedCurrency(workEarningsCents(workMinutes(entry), rateCents)), color = Success, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.width(82.dp), textAlign = TextAlign.End) } }
    }
}

@Composable
private fun TimeLogSettingsPage(settings: WorkLogSettings, onSaveSettings: (WorkLogSettings) -> Unit) {
    val invalidRate = stringResource(R.string.timelog_validation_rate)
    val uiLocale = organizerLocale(LocalResources.current.configuration.locales[0] ?: Locale.ITALIAN)
    var rate by rememberSaveable(settings.hourlyRateCents, uiLocale.toLanguageTag()) { mutableStateOf(formatAmountForInput(settings.hourlyRateCents, uiLocale)) }
    var rateError by rememberSaveable { mutableStateOf<String?>(null) }
    var newName by rememberSaveable { mutableStateOf("") }
    var newStart by rememberSaveable { mutableStateOf("09:00") }
    var newEnd by rememberSaveable { mutableStateOf("18:00") }
    var newBreak by rememberSaveable { mutableStateOf("0") }
    var presetPendingDelete by remember { mutableStateOf<WorkShiftPreset?>(null) }
    LazyColumn(Modifier.fillMaxSize().widthIn(max = 600.dp), contentPadding = PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item { TimeLogSectionTitle(stringResource(R.string.time_log_tariffa_oraria_2), stringResource(R.string.time_log_usata_per_calcolare_automaticamente_i_guadagn)) }
        item {
            Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = CardBlue)) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(value = rate, onValueChange = { rate = it; rateError = null }, label = { Text(stringResource(R.string.time_log_tariffa_ora)) }, modifier = Modifier.weight(1f), singleLine = true, isError = rateError != null, colors = editorFieldColors())
                        Button(onClick = {
                            val cents = parseAmountCents(rate, uiLocale)
                            if (cents == null) rateError = invalidRate
                            else onSaveSettings(settings.copy(hourlyRateCents = cents))
                        }, shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = NightBlue)) { Text(stringResource(R.string.time_log_salva)) }
                    }
                    rateError?.let { Text(it, color = Danger, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp)) }
                }
            }
        }
        item { TimeLogSectionTitle(stringResource(R.string.time_log_turni_preimpostati), stringResource(R.string.time_log_crea_fasce_rapide_per_l_inserimento_con_un_to)) }
        items(settings.presets, key = { it.id }) { preset ->
            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = CardBlue)) {
                Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) { Text(preset.name, color = MainText, fontWeight = FontWeight.Bold); Text(stringResource(R.string.timelog_time_range, preset.startTime, preset.endTime, if (preset.breakMinutes > 0) stringResource(R.string.timelog_preset_break_suffix, preset.breakMinutes) else ""), color = SoftText, fontSize = 12.sp) }
                    IconButton(onClick = { presetPendingDelete = preset }) { Icon(painterResource(R.drawable.ic_delete), contentDescription = stringResource(R.string.timelog_delete_shift_accessibility, preset.name), tint = Danger) }
                }
            }
        }
        item {
            Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = CardBlueLight.copy(alpha = .85f))) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.time_log_aggiungi_nuovo_turno_rapido), color = MainText, fontWeight = FontWeight.ExtraBold)
                    OutlinedTextField(value = newName, onValueChange = { newName = it }, label = { Text(stringResource(R.string.time_log_nome_turno)) }, modifier = Modifier.fillMaxWidth(), singleLine = true, colors = compactEditorFieldColors())
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TimeLogTimeField(value = newStart, label = stringResource(R.string.timelog_shift_start), onValueChange = { newStart = it }, modifier = Modifier.weight(1f))
                        TimeLogTimeField(value = newEnd, label = stringResource(R.string.timelog_shift_end), onValueChange = { newEnd = it }, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = newBreak, onValueChange = { newBreak = it.filter(Char::isDigit) }, label = { Text(stringResource(R.string.time_log_pausa_minuti)) }, modifier = Modifier.fillMaxWidth(), singleLine = true, colors = compactEditorFieldColors())
                    Button(onClick = { val start = normalizeTime(newStart); val end = normalizeTime(newEnd); if (newName.isNotBlank() && start != null && end != null) { onSaveSettings(settings.copy(presets = settings.presets + WorkShiftPreset(name = newName.trim(), startTime = start, endTime = end, breakMinutes = (newBreak.toIntOrNull() ?: 0).coerceIn(0, 480)))); newName = "" } }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = NightBlue)) { Text(stringResource(R.string.time_log_aggiungi_turno)) }
                }
            }
        }
        item { Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = CardBlue)) { Column(Modifier.fillMaxWidth().padding(16.dp)) { Text(stringResource(R.string.time_log_dati_protetti), color = MainText, fontWeight = FontWeight.ExtraBold); Text(stringResource(R.string.time_log_le_registrazioni_del_registro_ore_sono_gia_in), color = SoftText, fontSize = 12.sp, modifier = Modifier.padding(top = 5.dp)) } } }
    }
    presetPendingDelete?.let { preset ->
        AlertDialog(
            onDismissRequest = { presetPendingDelete = null },
            containerColor = CardBlue,
            title = { Text(stringResource(R.string.time_log_eliminare, preset.name), color = MainText) },
            text = { Text(stringResource(R.string.time_log_il_turno_rapido_non_sara_piu_disponibile_nell), color = SoftText) },
            dismissButton = { TextButton(onClick = { presetPendingDelete = null }) { Text(stringResource(R.string.time_log_annulla), color = SoftText) } },
            confirmButton = { TextButton(onClick = { onSaveSettings(settings.copy(presets = settings.presets.filterNot { it.id == preset.id })); presetPendingDelete = null }) { Text(stringResource(R.string.time_log_elimina), color = Danger) } }
        )
    }
}

@Composable private fun TimeLogPeriodTabs(selected: String, choices: List<Pair<String, String>>, onSelected: (String) -> Unit) = Row(Modifier.fillMaxWidth().background(CardBlue, RoundedCornerShape(18.dp)).padding(5.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) { choices.forEach { (key, label) -> Text(label, color = if (selected == key) NightBlue else SoftText, fontSize = 11.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.weight(1f).background(if (selected == key) Gold else CardBlue, RoundedCornerShape(14.dp)).clickable { onSelected(key) }.padding(vertical = 10.dp)) } }
@Composable private fun TimeLogStat(icon: Int, label: String, value: String, modifier: Modifier) = Card(modifier, shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = CardBlue)) { Column(Modifier.padding(15.dp)) { Icon(painterResource(icon), contentDescription = null, tint = Gold, modifier = Modifier.size(20.dp)); Text(label, color = SoftText, fontSize = 11.sp, modifier = Modifier.padding(top = 8.dp)); Text(value, color = MainText, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis) } }
@Composable private fun TimeLogSectionTitle(title: String, subtitle: String) = Column { Text(title, color = MainText, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp); Text(subtitle, color = SoftText, fontSize = 11.sp) }
@Composable private fun TimeLogUndoCard(onUndo: () -> Unit) = Card(colors = CardDefaults.cardColors(containerColor = CardBlueLight), shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()) { Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) { Text(stringResource(R.string.time_log_voce_eliminata), color = MainText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f)); TextButton(onClick = onUndo) { Text(stringResource(R.string.time_log_annulla), color = Gold, fontWeight = FontWeight.ExtraBold) } } }

private val HourFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
internal fun timerWorkEntry(start: LocalDateTime, end: LocalTime, breakMinutes: Int, notes: String): WorkLogEntry =
    WorkLogEntry(date = start.toLocalDate().toString(), startTime = start.toLocalTime().format(HourFormat), endTime = end.format(HourFormat), breakMinutes = breakMinutes.coerceIn(0, 480), notes = notes.trim())
/** Split a long interval into existing-format entries, preserving every represented minute. */
internal fun timerWorkEntries(start: LocalDateTime, end: LocalDateTime, breakMinutes: Int, notes: String): List<WorkLogEntry> {
    if (java.time.Duration.between(start, end).seconds < 60) return emptyList()
    var cursor = start.truncatedTo(java.time.temporal.ChronoUnit.MINUTES)
    val finish = end.truncatedTo(java.time.temporal.ChronoUnit.MINUTES)
    if (!finish.isAfter(cursor) || java.time.Duration.between(cursor, finish).toDays() > 365) return emptyList()
    var remainingBreak = breakMinutes.coerceIn(0, 480)
    val entries = mutableListOf<WorkLogEntry>()
    while (cursor.isBefore(finish)) {
        val next = minOf(cursor.plusHours(12), finish)
        val duration = java.time.Duration.between(cursor, next).toMinutes().toInt()
        val allocatedBreak = minOf(remainingBreak, duration)
        remainingBreak -= allocatedBreak
        entries += timerWorkEntry(cursor, next.toLocalTime(), allocatedBreak, notes)
        cursor = next
    }
    if (remainingBreak > 0) entries[entries.lastIndex] = entries.last().copy(breakMinutes = entries.last().breakMinutes + remainingBreak)
    return entries
}
internal fun workTimerExceedsOneDay(startedAt: Long, now: Long): Boolean = now >= startedAt && now - startedAt >= 24L * 60 * 60 * 1_000
internal fun workMinutes(entry: WorkLogEntry): Int = workMinutes(entry.startTime, entry.endTime, entry.breakMinutes)
internal fun isOvernightWorkShift(start: String, end: String): Boolean = runCatching { LocalTime.parse(end, HourFormat).isBefore(LocalTime.parse(start, HourFormat)) }.getOrDefault(false)
internal fun workMinutes(start: String, end: String, breakMinutes: Int): Int = runCatching { var result = java.time.Duration.between(LocalTime.parse(start, HourFormat), LocalTime.parse(end, HourFormat)).toMinutes(); if (result < 0) result += 24 * 60; (result - breakMinutes.coerceAtLeast(0)).coerceAtLeast(0).toInt() }.getOrDefault(0)
internal fun workEarningsCents(minutes: Int, hourlyRateCents: Long): Long = (minutes.coerceAtLeast(0).toLong() * hourlyRateCents.coerceAtLeast(0) + 30L) / 60L
private fun formatWorkMinutes(minutes: Int) = "${minutes / 60}h ${(minutes % 60).toString().padStart(2, '0')}m"
@Composable private fun localizedCurrency(cents: Long): String = formatCurrency(cents, LocalResources.current.configuration.locales[0] ?: Locale.ITALIAN)
@Composable private fun formatHourlyRate(cents: Long) = "${localizedCurrency(cents)}/h"
private fun formatElapsed(milliseconds: Long) = "%02d:%02d:%02d".format(milliseconds / 3_600_000, (milliseconds / 60_000) % 60, (milliseconds / 1_000) % 60)
@Composable
private fun rememberElapsed(startedAt: Long?, timer: WorkTimerAutoStop?): Long {
    val context = LocalContext.current
    val boot = remember(context) { WorkTimerAutoStopScheduler.currentBootCount(context) }
    var now by remember(startedAt) { mutableLongStateOf(System.currentTimeMillis()) }
    var elapsedNow by remember(startedAt) { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(startedAt) {
        while (startedAt != null) { now = System.currentTimeMillis(); elapsedNow = SystemClock.elapsedRealtime(); delay(1_000) }
    }
    return if (startedAt == null) 0L else if (timer != null) WORK_TIMER_LIMIT_MILLIS - workTimerRemaining(timer, now, elapsedNow, boot) else (now - startedAt).coerceAtLeast(0)
}
internal fun filterWorkEntries(entries: List<WorkLogEntry>, period: String, today: LocalDate = LocalDate.now()): List<WorkLogEntry> = when (period) { "week" -> { val monday = today.minusDays((today.dayOfWeek.value - 1).toLong()); entries.filter { runCatching { val date = LocalDate.parse(it.date); !date.isBefore(monday) && !date.isAfter(monday.plusDays(6)) }.getOrDefault(false) } }; "month" -> entries.filter { runCatching { val date = LocalDate.parse(it.date); date.year == today.year && date.month == today.month }.getOrDefault(false) }; else -> entries.filter { validWorkLogEntry(it.date, it.startTime, it.endTime) } }
private fun csvText(value: String): String { val safe = if (value.trimStart().firstOrNull() in setOf('=', '+', '-', '@')) "'$value" else value; return "\"${safe.replace("\"", "\"\"")}\"" }
internal fun workCsv(entries: List<WorkLogEntry>, rateCents: Long, header: String, locale: Locale = Locale.ITALY): String = buildString {
    val english = organizerLocale(locale).language == "en"
    val separator = if (english) "," else ";"
    fun number(value: Double): String = String.format(Locale.ROOT, "%.2f", value).let { if (english) it else it.replace('.', ',') }
    append(header).append('\n')
    entries.filter { validWorkLogEntry(it.date, it.startTime, it.endTime) }.sortedBy { it.date }.forEach { entry ->
        val minutes = workMinutes(entry)
        append(listOf(entry.date, entry.startTime, entry.endTime, entry.breakMinutes.toString(), number(minutes / 60.0), number(rateCents / 100.0), number(workEarningsCents(minutes, rateCents) / 100.0), csvText(entry.notes)).joinToString(separator)).append('\n')
    }
}
