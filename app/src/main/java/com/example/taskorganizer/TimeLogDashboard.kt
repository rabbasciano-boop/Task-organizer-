package com.example.taskorganizer

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.taskorganizer.ui.theme.OrganizerPalette
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@Composable
internal fun TimeLogDashboard(
    entries: List<WorkLogEntry>,
    absences: List<WorkAbsence>,
    revealedAbsenceDate: String?,
    onAbsenceShown: () -> Unit,
    onAddAbsence: (LocalDate) -> Unit,
    onEditAbsence: (WorkAbsence) -> Unit,
    rateCents: Long,
    activeTimerStartedAt: Long?,
    activeTimerAutoStop: WorkTimerAutoStop?,
    newlySavedEntry: WorkLogEntry?,
    onSavedEntryShown: () -> Unit,
    onBack: () -> Unit,
    onAdd: () -> Unit,
    onOpenTimer: () -> Unit,
    onSaveRate: (Long) -> Unit,
    onEdit: (WorkLogEntry) -> Unit,
    onDelete: (WorkLogEntry) -> Unit
) {
    val today = LocalDate.now()
    var monthView by rememberSaveable { mutableStateOf(false) }
    var browseDateText by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedDateText by rememberSaveable { mutableStateOf<String?>(null) }
    var calendarOpen by rememberSaveable { mutableStateOf(false) }
    var rateOpen by rememberSaveable { mutableStateOf(false) }
    val browseDate = browseDateText?.let(LocalDate::parse) ?: today
    val selectedDate = selectedDateText?.let(LocalDate::parse)
    val listState = rememberLazyListState()
    val entryCounts = remember(entries) { entries.groupingBy { it.date }.eachCount() }
    val period = if (selectedDate != null) selectedDate..selectedDate
    else if (monthView) YearMonth.from(browseDate).workLogDateRange()
    else workLogWeek(browseDate)
    val visibleAbsences = remember(absences, period) { absences.filter { it.overlaps(period) }.sortedBy { it.firstDay } }
    val visible = remember(entries, monthView, browseDate, selectedDateText) {
        val scope = if (selectedDateText == null) {
            filterWorkEntries(entries, if (monthView) "month" else "week", browseDate)
        } else entries.filter { it.date == selectedDateText }
        scope.sortedWith(compareByDescending<WorkLogEntry> { it.date }.thenByDescending { it.startTime })
    }

    fun selectDate(date: LocalDate) {
        browseDateText = date.toString()
        selectedDateText = date.takeUnless { it == selectedDate }?.toString()
    }

    fun moveCalendar(amount: Long) {
        val date = if (monthView) browseDate.plusMonths(amount) else browseDate.plusWeeks(amount)
        browseDateText = date.toString()
        selectedDateText = null
    }

    LaunchedEffect(newlySavedEntry?.id, entries) {
        val saved = newlySavedEntry ?: return@LaunchedEffect
        if (entries.none { it.id == saved.id }) return@LaunchedEffect
        browseDateText = saved.date
        selectedDateText = saved.date
            listState.scrollToItem(3)
        onSavedEntryShown()
    }
    LaunchedEffect(revealedAbsenceDate) {
        if (revealedAbsenceDate != null) {
            browseDateText = revealedAbsenceDate
            selectedDateText = null
            listState.scrollToItem(2)
            onAbsenceShown()
        }
    }

    if (calendarOpen) {
        Dialog(onDismissRequest = { calendarOpen = false }) {
            TimeLogCalendar(entries, browseDate, selectedDate, absences) {
                selectDate(it)
                calendarOpen = false
            }
        }
    }
    if (rateOpen) {
        TimeLogRateDialog(rateCents, onDismiss = { rateOpen = false }) {
            onSaveRate(it)
            rateOpen = false
        }
    }

    val accent = timeLogActionColor()
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            Modifier.statusBarsPadding().widthIn(max = 600.dp).fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                DashboardOverview(
                    accent = accent,
                    monthView = monthView,
                    days = visible.map { it.date }.distinct().size,
                    minutes = visible.sumOf(::workMinutes),
                    rateCents = rateCents,
                    activeTimerStartedAt = activeTimerStartedAt,
                    activeTimerAutoStop = activeTimerAutoStop,
                    onBack = onBack,
                    onEditRate = { rateOpen = true },
                    onOpenTimer = onOpenTimer,
                    onPeriodSelected = {
                        monthView = it
                        selectedDateText = null
                    }
                )
            }
            item {
                DashboardCalendar(
                    date = browseDate,
                    selectedDate = selectedDate ?: today,
                    entryCounts = entryCounts,
                    absences = absences,
                    monthView = monthView,
                    accent = accent,
                    onPrevious = { moveCalendar(-1) },
                    onNext = { moveCalendar(1) },
                    onOpenCalendar = { calendarOpen = true },
                    onSelect = ::selectDate
                )
            }
            item(key = "absences") {
                AbsencesCard(visibleAbsences, period, summarized = false, onAdd = { onAddAbsence(selectedDate ?: browseDate) }, onEdit = onEditAbsence)
            }
            item {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        stringResource(R.string.time_log_registrazioni_recenti),
                        Modifier.weight(1f).semantics { heading() },
                        color = MainText,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Button(
                        onClick = onAdd,
                        colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White),
                        contentPadding = PaddingValues(horizontal = 13.dp, vertical = 7.dp)
                    ) {
                        Icon(painterResource(R.drawable.ic_time_add), null, Modifier.size(18.dp))
                        Text(stringResource(R.string.timelog_dashboard_add), Modifier.padding(start = 5.dp))
                    }
                }
            }
            if (visible.isEmpty()) {
                item {
                    EmptyState(
                        stringResource(R.string.time_log_nessun_orario_registrato),
                        stringResource(R.string.time_log_tocca_per_aggiungere_la_tua_prima_giornata_la)
                    )
                }
            } else {
                items(visible, key = { it.id }) { entry ->
                    WorkEntryCard(entry, rateCents, { onEdit(entry) }, { onDelete(entry) })
                }
            }
        }
    }
}

@Composable
private fun DashboardOverview(
    accent: Color,
    monthView: Boolean,
    days: Int,
    minutes: Int,
    rateCents: Long,
    activeTimerStartedAt: Long?,
    activeTimerAutoStop: WorkTimerAutoStop?,
    onBack: () -> Unit,
    onEditRate: () -> Unit,
    onOpenTimer: () -> Unit,
    onPeriodSelected: (Boolean) -> Unit
) {
    val shape = RoundedCornerShape(24.dp)
    val tint = Color.White
    val pill = tint.copy(alpha = .21f)
    Column(
        Modifier.fillMaxWidth().background(
            Brush.linearGradient(listOf(lerp(accent, Color.Black, .11f), accent)), shape
        ).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(11.dp)
    ) {
        val rate = formatHourlyRate(rateCents)
        val rateDescription = stringResource(R.string.timelog_dashboard_rate, rate)
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(painterResource(R.drawable.ic_arrow_left), stringResource(R.string.timelog_back_accessibility), tint = tint)
            }
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.time_log_registro_ore),
                    Modifier.semantics { heading() },
                    color = tint,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(stringResource(R.string.time_log_gestione_ore_e_paga), color = tint, style = MaterialTheme.typography.bodyMedium)
            }
            TextButton(
                onClick = onEditRate,
                modifier = Modifier.semantics { contentDescription = rateDescription },
                colors = ButtonDefaults.textButtonColors(containerColor = pill, contentColor = tint),
                contentPadding = PaddingValues(horizontal = 9.dp, vertical = 5.dp)
            ) {
                Text(rate, textAlign = TextAlign.Center)
            }
        }
        if (activeTimerStartedAt != null) {
            val elapsed = rememberElapsed(activeTimerStartedAt, activeTimerAutoStop)
            TextButton(onClick = onOpenTimer, colors = ButtonDefaults.textButtonColors(contentColor = tint)) {
                Text(stringResource(R.string.time_log_in_corso, formatElapsed(elapsed)), fontWeight = FontWeight.Bold)
            }
        }
        TimeLogPillSelector(
            secondSelected = monthView,
            firstLabel = R.string.timelog_period_week,
            secondLabel = R.string.timelog_period_month,
            track = pill,
            selection = tint,
            selectedText = Color(0xFF131D25),
            unselectedText = tint,
            onSelected = onPeriodSelected
        )
        Text(
            pluralStringResource(R.plurals.time_log_days, days, days),
            Modifier.align(Alignment.End).background(pill, CircleShape).padding(horizontal = 9.dp, vertical = 4.dp),
            color = tint,
            style = MaterialTheme.typography.labelMedium
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DashboardTotal(stringResource(R.string.time_log_ore_totali), formatWorkMinutes(minutes), Modifier.weight(1f))
            DashboardTotal(stringResource(R.string.time_log_guadagno_stimato), localizedCurrency(workEarningsCents(minutes, rateCents)), Modifier.weight(1f))
        }
    }
}

internal fun timeLogActionColor(): Color =
    if (OrganizerPalette.currentTheme.isDark) lerp(NightBlue, Gold, .23f) else lerp(Gold, Color.Black, .35f)

@Composable
private fun DashboardTotal(label: String, value: String, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, color = Color.White, style = MaterialTheme.typography.bodyMedium)
        Text(value, color = Color.White, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun DashboardCalendar(
    date: LocalDate,
    selectedDate: LocalDate,
    entryCounts: Map<String, Int>,
    absences: List<WorkAbsence>,
    monthView: Boolean,
    accent: Color,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onOpenCalendar: () -> Unit,
    onSelect: (LocalDate) -> Unit
) {
    val locale = organizerLocale(LocalResources.current.configuration.locales[0] ?: Locale.ITALIAN)
    val monday = date.minusDays((date.dayOfWeek.value - 1).toLong())
    val month = date.format(DateTimeFormatter.ofPattern("LLLL yyyy", locale)).replaceFirstChar { it.titlecase(locale) }
    val previousLabel = if (monthView) R.string.timelog_previous_month_accessibility else R.string.timelog_dashboard_previous_week
    val nextLabel = if (monthView) R.string.timelog_next_month_accessibility else R.string.timelog_dashboard_next_week
    val iconColor = if (OrganizerPalette.currentTheme.isDark) Gold else accent

    Card(shape = RoundedCornerShape(24.dp), colors = CardDefaults.cardColors(containerColor = CardBlue)) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(month, Modifier.weight(1f).semantics { heading() }, color = MainText, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                IconButton(onClick = onPrevious) {
                    Icon(painterResource(R.drawable.ic_arrow_left), stringResource(previousLabel), tint = iconColor)
                }
                IconButton(onClick = onNext) {
                    Icon(painterResource(R.drawable.ic_arrow_right), stringResource(nextLabel), tint = iconColor)
                }
                IconButton(onClick = onOpenCalendar) {
                    Icon(painterResource(R.drawable.ic_nav_calendar), stringResource(R.string.time_log_calendario), tint = iconColor)
                }
            }
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val gap = 4.dp
                val minimum = if (LocalDensity.current.fontScale > 1.3f) 52.dp else 34.dp
                val cellWidth = ((maxWidth - gap * 6) / 7).coerceAtLeast(minimum)
                Row(Modifier.horizontalScroll(rememberScrollState()).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    repeat(7) { index ->
                        val day = monday.plusDays(index.toLong())
                        val count = entryCounts[day.toString()] ?: 0
                        val hasAbsence = absences.any { day in it.firstDay..it.lastDay }
                        val selected = day == selectedDate
                        val dayLabel = day.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)
                            .trimEnd('.').replaceFirstChar { it.titlecase(locale) }
                        val countLabel = pluralStringResource(R.plurals.timelog_calendar_entries_accessibility, count, count)
                        val description = stringResource(
                            R.string.timelog_calendar_day_accessibility,
                            day.format(DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", locale)),
                            countLabel,
                            if (hasAbsence) stringResource(R.string.timelog_absence_calendar_suffix) else ""
                        )
                        val color = if (selected) Color.White else MainText
                        val cell = RoundedCornerShape(16.dp)
                        Column(
                            Modifier.width(cellWidth).heightIn(min = 60.dp).clip(cell)
                                .background(if (selected) accent else MainText.copy(alpha = .09f))
                                .selectable(selected, role = Role.Button) { onSelect(day) }
                                .semantics { contentDescription = description }
                                .padding(horizontal = 1.dp, vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(dayLabel, color = color, style = MaterialTheme.typography.labelSmall)
                            Text(day.dayOfMonth.toString(), color = color, style = MaterialTheme.typography.titleMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                Box(Modifier.size(4.dp).background(if (count > 0) color else Color.Transparent, CircleShape))
                                if (hasAbsence) AbsenceCalendarMark(color)
                            }
                        }
                    }
                }
            }
        }
    }
}
