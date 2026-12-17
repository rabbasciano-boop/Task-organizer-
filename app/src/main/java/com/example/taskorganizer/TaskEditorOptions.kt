package com.example.taskorganizer

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate

internal enum class EditorPanel { DATE, TIME, REMINDER, REPEAT, PRIORITY, CATEGORY }

@Composable
internal fun reminderLeadLabel(minutes: Int) = when (minutes) {
    0 -> stringResource(R.string.editor_at_time)
    60 -> stringResource(R.string.editor_before_one_hour)
    120 -> stringResource(R.string.editor_before_two_hours)
    1440 -> stringResource(R.string.editor_before_one_day)
    else -> pluralStringResource(R.plurals.editor_before_minutes, minutes, minutes)
}

@Composable
private fun Modifier.expandPanel(panel: EditorPanel, expanded: Boolean, toggle: (EditorPanel) -> Unit): Modifier {
    val state = stringResource(if (expanded) R.string.task_editor_expanded else R.string.task_editor_collapsed)
    return testTag("editor_${panel.name}").semantics { stateDescription = state }
        .clickable(role = Role.Button) { toggle(panel) }.heightIn(min = 48.dp)
}

@Composable
internal fun EditorOption(
    panel: EditorPanel, openPanel: EditorPanel?, toggle: (EditorPanel) -> Unit,
    icon: Int, label: String, value: String, content: @Composable ColumnScope.() -> Unit
) {
    val expanded = panel == openPanel
    if (panel != EditorPanel.REMINDER) HorizontalDivider(color = SoftText.copy(alpha = .2f))
    Row(Modifier.fillMaxWidth().expandPanel(panel, expanded, toggle).padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(icon), null, Modifier.size(19.dp), tint = Gold)
        Text(label, Modifier.weight(1f), color = MainText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Text(value, Modifier.weight(1f), color = Gold, fontWeight = FontWeight.SemiBold,
            textAlign = androidx.compose.ui.text.style.TextAlign.End, fontSize = 13.sp)
        Icon(painterResource(R.drawable.ic_task_chevron), null, Modifier.size(16.dp).rotate(if (expanded) 90f else 0f), tint = Gold)
    }
    if (expanded) Column(Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
}

@Composable
internal fun EditorSchedule(
    date: String, time: String, endTime: String, openPanel: EditorPanel?, toggle: (EditorPanel) -> Unit
) {
    val parsed = parseItalianDate(date)
    val today = LocalDate.now()
    val locale = LocalResources.current.configuration.locales[0]
    val day = parsed?.let { taskDayLabel(it, locale, today) }
        ?: date.ifBlank { stringResource(R.string.task_duplicate_date) }
    val relative = when (parsed) {
        today -> stringResource(R.string.editor_today)
        today.plusDays(1) -> stringResource(R.string.editor_tomorrow)
        else -> null
    }
    val start = normalizeTime(time)
    val end = normalizeTime(endTime)
    val minutes = taskDurationMinutes(time, endTime)
    val range = when {
        time.isBlank() && endTime.isBlank() -> stringResource(R.string.home_card_no_time_titlecase)
        start == null || (endTime.isNotBlank() && minutes == null) -> stringResource(R.string.task_editor_invalid_time)
        else -> listOfNotNull(start, end).joinToString("–")
    }
    val duration = minutes?.let { stringResource(R.string.task_editor_duration, taskDurationText(it)) }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val stack = maxWidth < 255.dp || LocalDensity.current.fontScale > 1.28f
        val dateCell: @Composable (Modifier) -> Unit = {
            ScheduleCell(it, EditorPanel.DATE, openPanel, toggle, R.drawable.ic_nav_calendar,
                stringResource(R.string.task_editor_data), day, relative)
        }
        val timeCell: @Composable (Modifier) -> Unit = {
            ScheduleCell(it, EditorPanel.TIME, openPanel, toggle, R.drawable.ic_nav_time_log,
                stringResource(R.string.task_editor_time_label), range, duration)
        }
        if (stack) Column {
            dateCell(Modifier.fillMaxWidth())
            HorizontalDivider(color = SoftText.copy(alpha = .2f))
            timeCell(Modifier.fillMaxWidth())
        } else Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            dateCell(Modifier.weight(1f))
            androidx.compose.material3.VerticalDivider(Modifier.height(52.dp), color = SoftText.copy(alpha = .25f))
            timeCell(Modifier.weight(1.12f).padding(start = 11.dp))
        }
    }
}

@Composable
private fun ScheduleCell(
    modifier: Modifier, panel: EditorPanel, openPanel: EditorPanel?, toggle: (EditorPanel) -> Unit,
    icon: Int, label: String, value: String, detail: String?
) {
    Column(modifier.expandPanel(panel, openPanel == panel, toggle).padding(vertical = 5.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Icon(painterResource(icon), null, Modifier.size(17.dp), tint = Gold)
            Text(label, color = Gold, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
        Text(value, color = MainText, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        if (detail != null) Text(detail, color = SoftText, fontSize = 12.sp)
    }
}
