package com.example.taskorganizer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.ui.semantics.Role
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal val activityFilterSaver = listSaver<ActivityFilters, String>(
    save = { listOf(it.status.name, it.period.name, it.category, it.priority, it.alerts.toString(),
        it.order.name, it.start, it.end, it.month) },
    restore = { ActivityFilters(ActivityStatus.valueOf(it[0]), ActivityPeriod.valueOf(it[1]), it[2], it[3],
        it[4].toBoolean(), ActivityOrder.valueOf(it[5]), it[6], it[7], it[8]) }
)

@Composable
internal fun ActivityFilterTags(filters: ActivityFilters, update: (ActivityFilters) -> Unit) {
    val resources = LocalResources.current
    val locale = organizerLocale(resources.configuration.locales[0])
    FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        if (filters.status != ActivityStatus.ALL) Tag(stringResource(filters.status.title)) {
            update(filters.copy(status = ActivityStatus.ALL))
        }
        if (filters.period != ActivityPeriod.ALL) {
            val label = when (filters.period) {
                ActivityPeriod.RANGE -> formatDisplayDate(filters.start, locale) + " – " + formatDisplayDate(filters.end, locale)
                ActivityPeriod.MONTH -> formatMonthKey(filters.month, locale)
                else -> stringResource(filters.period.title)
            }
            Tag(label) { update(filters.copy(period = ActivityPeriod.ALL, month = "", start = "", end = "")) }
        }
        if (filters.category.isNotEmpty()) Tag(categoryLabel(resources, filters.category)) { update(filters.copy(category = "")) }
        if (filters.priority.isNotEmpty()) Tag(priorityLabel(resources, filters.priority)) { update(filters.copy(priority = "")) }
        if (filters.alerts) Tag(stringResource(R.string.act_alerts)) { update(filters.copy(alerts = false)) }
        if (filters.order != ActivityOrder.DATE) Tag(stringResource(R.string.act_sort) + " " + stringResource(filters.order.title)) {
            update(filters.copy(order = ActivityOrder.DATE))
        }
    }
}

@Composable
private fun Tag(label: String, remove: () -> Unit) {
    AssistChip(onClick = remove, label = { Text(label, color = Gold) },
        trailingIcon = { Icon(painterResource(R.drawable.ic_search_clear), stringResource(R.string.act_remove, label), Modifier.size(15.dp), tint = Gold) },
        shape = RoundedCornerShape(15.dp), colors = AssistChipDefaults.assistChipColors(containerColor = CardBlue))
}

@Composable
private fun <T> Choices(label: Int, options: List<T>, selected: T, title: @Composable (T) -> String, pick: (T) -> Unit) {
    Text(stringResource(label), Modifier.padding(top = 8.dp), color = MainText, fontWeight = FontWeight.Bold)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { option ->
            FilterChip(selected = option == selected, onClick = { pick(option) }, label = { Text(title(option)) },
                shape = RoundedCornerShape(16.dp),
                colors = FilterChipDefaults.filterChipColors(containerColor = CardBlueLight, labelColor = MainText,
                    selectedContainerColor = Gold, selectedLabelColor = NightBlue))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ActivityFiltersSheet(
    filters: ActivityFilters, entries: List<ActivityEntry>, today: LocalDate, query: String,
    categories: List<String>, months: List<String>, close: () -> Unit, apply: (ActivityFilters) -> Unit
) {
    val resources = LocalResources.current
    val locale = organizerLocale(resources.configuration.locales[0])
    var draft by rememberSaveable(stateSaver = activityFilterSaver) { mutableStateOf(filters) }
    var picking by rememberSaveable { mutableStateOf("") }
    val current = draft
    val count by produceState(0, entries, current, today, query) {
        value = withContext(Dispatchers.Default) { entries.count(activityMatches(current, today, query)) }
    }
    ModalBottomSheet(onDismissRequest = close, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = CardBlue, contentColor = MainText) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp).padding(bottom = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.act_filter_sort), Modifier.weight(1f), fontSize = 21.sp, fontWeight = FontWeight.Bold)
                IconButton(close) { Icon(painterResource(R.drawable.ic_search_clear), stringResource(R.string.activities_chiudi)) }
            }
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
                Choices(R.string.act_period, ActivityPeriod.entries.filter { it != ActivityPeriod.MONTH || months.isNotEmpty() },
                    draft.period, { stringResource(it.title) }) { period ->
                    draft = draft.copy(period = period, month = if (period == ActivityPeriod.MONTH)
                        draft.month.takeIf { it in months } ?: months.first() else "",
                        start = if (period == ActivityPeriod.RANGE) draft.start.ifBlank { today.toString() } else "",
                        end = if (period == ActivityPeriod.RANGE) draft.end.ifBlank { today.plusDays(7).toString() } else "")
                }
                if (draft.period == ActivityPeriod.RANGE) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("from" to draft.start, "to" to draft.end).forEach { (field, date) ->
                            OutlinedButton(onClick = { picking = field }) {
                                Text(stringResource(if (field == "from") R.string.act_from else R.string.act_to) +
                                    " " + formatDisplayDate(date, locale), color = Gold)
                            }
                        }
                    }
                    if (!draft.valid) Text(stringResource(R.string.act_invalid), color = Danger)
                }
                if (draft.period == ActivityPeriod.MONTH) {
                    var open by remember { mutableStateOf(false) }
                    Box {
                        OutlinedButton({ open = true }) { Text(formatMonthKey(draft.month, locale), color = Gold) }
                        DropdownMenu(expanded = open, onDismissRequest = { open = false }, containerColor = CardBlue) {
                            months.forEach { month ->
                                DropdownMenuItem(text = { Text(formatMonthKey(month, locale), color = MainText) },
                                    onClick = { draft = draft.copy(month = month); open = false })
                            }
                        }
                    }
                }
                Choices(R.string.activities_filter_category, listOf("") + categories, draft.category,
                    { if (it.isEmpty()) stringResource(R.string.activities_status_all) else categoryLabel(resources, it) }) {
                    draft = draft.copy(category = it)
                }
                Choices(R.string.activities_filter_status, listOf(ActivityStatus.ALL, ActivityStatus.TODO, ActivityStatus.DONE),
                    draft.status, { stringResource(it.title) }) { draft = draft.copy(status = it) }
                Choices(R.string.act_priority, listOf("") + activityPriorities, draft.priority,
                    { if (it.isEmpty()) stringResource(R.string.act_all_priorities) else priorityLabel(resources, it) }) {
                    draft = draft.copy(priority = it)
                }
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(draft.alerts, role = Role.Checkbox) {
                    draft = draft.copy(alerts = it)
                }, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    Checkbox(draft.alerts, null, colors = CheckboxDefaults.colors(checkedColor = Gold, checkmarkColor = NightBlue, uncheckedColor = SoftText))
                    Icon(painterResource(R.drawable.ic_task_bell), null, Modifier.size(18.dp))
                    Text(stringResource(R.string.act_alerts))
                }
                Choices(R.string.act_sort, ActivityOrder.entries, draft.order, { stringResource(it.title) }) {
                    draft = draft.copy(order = it)
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton({ draft = ActivityFilters() }, Modifier.weight(.42f)) { Text(stringResource(R.string.act_reset), color = Gold) }
                Button(onClick = { apply(draft) }, enabled = draft.valid, modifier = Modifier.weight(.58f),
                    colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = NightBlue)) {
                    Text(stringResource(R.string.act_show, count))
                }
            }
        }
    }
    if (picking.isNotEmpty()) {
        val date = LocalDate.parse(if (picking == "from") draft.start else draft.end)
        val picker = rememberDatePickerState(initialSelectedDateMillis = date.toPickerMillis())
        DatePickerDialog(onDismissRequest = { picking = "" }, colors = DatePickerDefaults.colors(containerColor = CardBlue),
            confirmButton = { TextButton({
                picker.selectedDateMillis?.let { millis ->
                    val value = millis.toPickerDate().toString()
                    draft = if (picking == "from") draft.copy(start = value) else draft.copy(end = value)
                }
                picking = ""
            }) { Text(stringResource(R.string.task_editor_conferma), color = Gold) } },
            dismissButton = { TextButton({ picking = "" }) { Text(stringResource(R.string.activities_annulla), color = SoftText) } }
        ) { DatePicker(state = picker) }
    }
}
