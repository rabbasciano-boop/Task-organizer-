package com.example.taskorganizer

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale

private val summaryPeriods = listOf("week", "month", "all")
private val summaryPeriodLabels = listOf(R.string.timelog_period_week, R.string.timelog_period_month, R.string.timelog_period_all)

@Composable
internal fun TimeLogSummary(entries: List<WorkLogEntry>, rateCents: Long, onExportCsv: (String, String) -> Unit, absences: List<WorkAbsence> = emptyList()) {
    val header = stringResource(R.string.timelog_csv_header)
    val locale = organizerLocale(LocalResources.current.configuration.locales[0] ?: Locale.ITALIAN)
    var period by rememberSaveable { mutableStateOf("month") }
    var monthKey by rememberSaveable { mutableStateOf<String?>(null) }
    val today = LocalDate.now()
    val months = remember(entries) { workEntriesByMonth(entries) }
    val availableMonths = remember(months, absences) { (months.keys + workAbsenceMonths(absences)).sortedDescending() }
    val preferredMonth = monthKey?.let(YearMonth::parse) ?: YearMonth.from(today)
    val selectedMonth = selectWorkMonth(availableMonths, preferredMonth)
    val absencePeriod = when (period) {
        "week" -> workLogWeek(today)
        "month" -> (selectedMonth ?: preferredMonth).workLogDateRange()
        else -> LocalDate.MIN..LocalDate.MAX
    }
    val matchingAbsences = remember(absences, absencePeriod) { absences.filter { it.overlaps(absencePeriod) }.sortedBy { it.firstDay } }
    val filtered = remember(entries, months, period, today, selectedMonth) {
        val matching = if (period == "month") selectedMonth?.let(months::get).orEmpty()
        else filterWorkEntries(entries, period, today)
        matching.sortedByDescending { it.date }
    }
    val minutes = filtered.sumOf(::workMinutes)
    val days = filtered.distinctBy { it.date }.size
    val accent = timeLogActionColor()
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            Modifier.widthIn(max = 600.dp).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "period") {
                TimeLogPillSelector(
                    selectedIndex = summaryPeriods.indexOf(period),
                    labels = summaryPeriodLabels,
                    track = CardBlue,
                    selection = accent,
                    selectedText = Color.White,
                    unselectedText = MainText,
                    onSelected = { period = summaryPeriods[it] }
                )
            }
            if (period == "month" && selectedMonth != null) {
                item(key = "month") {
                    TimeLogMonthPicker(availableMonths, selectedMonth, locale) { monthKey = it.toString() }
                }
            }
            item(key = "totals") { SummaryTotals(minutes, days, rateCents, accent) }
            item(key = "absences") { AbsencesCard(matchingAbsences, absencePeriod, summarized = true) }
            item(key = "details") {
                SummaryDetailsHeader(filtered.size, accent) {
                    val exportPeriod = selectedMonth?.takeIf { period == "month" }?.toString() ?: "${period}_${today}"
                    onExportCsv("TimeLog_Report_${exportPeriod}.csv", workCsv(filtered, rateCents, header, locale))
                }
            }
            if (filtered.isEmpty()) {
                item {
                    EmptyState(
                        stringResource(R.string.time_log_nessun_dato_per_questo_periodo),
                        stringResource(R.string.time_log_aggiungi_una_registrazione_per_visualizzare_l)
                    )
                }
            } else {
                items(filtered, key = { it.id }) { entry ->
                    SummaryEntryRow(entry, rateCents, locale)
                }
            }
        }
    }
}

@Composable
private fun SummaryDetailsHeader(count: Int, accent: Color, onExport: () -> Unit) {
    val title: @Composable (Modifier) -> Unit = { modifier ->
        Text(
            pluralStringResource(R.plurals.timelog_detail_entries, count, count),
            modifier.semantics { heading() },
            color = MainText,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
    }
    val export: @Composable () -> Unit = {
        Button(
            onClick = onExport,
            enabled = count > 0,
            shape = CircleShape,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
            colors = ButtonDefaults.buttonColors(containerColor = accent, contentColor = Color.White)
        ) {
            Icon(painterResource(R.drawable.ic_download), null, Modifier.size(18.dp))
            Text(stringResource(R.string.timelog_export_csv), Modifier.padding(start = 5.dp))
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth < 250.dp || LocalDensity.current.fontScale > 1.3f) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                title(Modifier)
                export()
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                title(Modifier.weight(1f))
                export()
            }
        }
    }
}

@Composable
private fun SummaryTotals(minutes: Int, days: Int, rateCents: Long, accent: Color) {
    Column(
        Modifier.fillMaxWidth()
            .background(Brush.linearGradient(listOf(lerp(accent, Color.Black, .11f), accent)), RoundedCornerShape(24.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        EntryFieldsRow(
            first = { modifier -> SummaryMetric(R.drawable.ic_nav_time_log, R.string.timelog_worked_hours, formatWorkMinutes(minutes), modifier, primary = true) },
            second = { modifier -> SummaryMetric(R.drawable.ic_time_rate, R.string.timelog_total_income, localizedCurrency(workEarningsCents(minutes, rateCents)), modifier, primary = true) }
        )
        HorizontalDivider(color = Color.White.copy(alpha = .30f))
        EntryFieldsRow(
            first = { modifier -> SummaryMetric(R.drawable.ic_nav_calendar, R.string.timelog_worked_days, days.toString(), modifier) },
            second = { modifier -> SummaryMetric(R.drawable.ic_time_summary, R.string.timelog_daily_average, formatWorkMinutes(if (days == 0) 0 else minutes / days), modifier) }
        )
    }
}

@Composable
private fun SummaryMetric(
    @DrawableRes icon: Int,
    @StringRes label: Int,
    value: String,
    modifier: Modifier,
    primary: Boolean = false
) {
    val text = MaterialTheme.typography
    val metrics: @Composable () -> Unit = {
        Text(stringResource(label), color = Color.White, style = text.bodyMedium)
        Text(value, color = Color.White, style = if (primary) text.headlineSmall else text.titleMedium, fontWeight = FontWeight.Bold)
    }
    if (primary) {
        Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Icon(painterResource(icon), null, Modifier.size(20.dp), tint = Color.White)
            metrics()
        }
    } else {
        Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(painterResource(icon), null, Modifier.size(18.dp), tint = Color.White)
            Column { metrics() }
        }
    }
}

@Composable
private fun SummaryEntryRow(entry: WorkLogEntry, rateCents: Long, locale: Locale) {
    val minutes = workMinutes(entry)
    Box(Modifier.fillMaxWidth().background(CardBlue, RoundedCornerShape(16.dp)).padding(12.dp)) {
        EntryFieldsRow(
            first = { modifier ->
                Column(modifier) {
                    Text(formatDisplayDate(entry.date, locale), color = MainText, fontWeight = FontWeight.Bold)
                    Text("${entry.startTime} – ${entry.endTime}", color = SoftText, style = MaterialTheme.typography.bodySmall)
                }
            },
            second = { modifier ->
                Column(modifier, horizontalAlignment = Alignment.End) {
                    Text(formatWorkMinutes(minutes), color = MainText, fontWeight = FontWeight.Bold)
                    Text(localizedCurrency(workEarningsCents(minutes, rateCents)), color = Success, fontWeight = FontWeight.Bold)
                }
            }
        )
    }
}
