package com.example.taskorganizer

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

internal fun workEntriesByMonth(entries: List<WorkLogEntry>): Map<YearMonth, List<WorkLogEntry>> =
    filterWorkEntries(entries, "all")
        .groupBy { YearMonth.from(LocalDate.parse(it.date)) }
        .toSortedMap(compareByDescending { it })

internal fun selectWorkMonth(months: Collection<YearMonth>, preferred: YearMonth): YearMonth? =
    if (preferred in months) preferred else months.maxOrNull()

@Composable
internal fun TimeLogMonthPicker(
    months: Collection<YearMonth>,
    selected: YearMonth,
    locale: Locale,
    onSelected: (YearMonth) -> Unit
) {
    val byYear = remember(months) { months.groupBy { it.year } }
    val monthsInYear = byYear.getValue(selected.year)
    fun monthLabel(value: YearMonth): String =
        value.month.getDisplayName(TextStyle.FULL_STANDALONE, locale).replaceFirstChar { it.titlecase(locale) }

    EntryFieldsRow(
        firstWeight = .75f,
        first = { modifier ->
            TimeLogPeriodField(
                title = stringResource(R.string.timelog_filter_year),
                selected = selected.year,
                options = byYear.keys.toList(),
                label = Int::toString,
                modifier = modifier,
                onSelected = { year ->
                    selectWorkMonth(byYear.getValue(year), selected.withYear(year))?.let(onSelected)
                }
            )
        },
        second = { modifier ->
            TimeLogPeriodField(
                title = stringResource(R.string.timelog_period_month),
                selected = selected,
                options = monthsInYear,
                label = ::monthLabel,
                modifier = modifier,
                onSelected = onSelected
            )
        }
    )
}

@Composable
internal fun <T> TimeLogPeriodField(
    title: String,
    selected: T,
    options: List<T>,
    label: (T) -> String,
    modifier: Modifier,
    onSelected: (T) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(title, color = MainText, style = MaterialTheme.typography.labelLarge)
        Box {
            OutlinedButton(
                onClick = { expanded = true },
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 7.dp),
                colors = ButtonDefaults.outlinedButtonColors(containerColor = CardBlue, contentColor = MainText)
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(label(selected), Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    Icon(painterResource(R.drawable.ic_arrow_right), null, Modifier.size(16.dp).rotate(90f), tint = Gold)
                }
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }, containerColor = CardBlue) {
                for (value in options) {
                    DropdownMenuItem(
                        text = { Text(label(value), color = MainText) },
                        onClick = { expanded = false; onSelected(value) }
                    )
                }
            }
        }
    }
}
