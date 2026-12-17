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
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import java.time.format.DateTimeFormatter

@Composable
internal fun ActivityListCard(
    task: OrganizerTask, today: LocalDate, selecting: Boolean, selected: Boolean, onSelect: () -> Unit,
    onToggle: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit, onDuplicate: () -> Unit,
    onPostpone: () -> Unit, onStep: (String, Boolean) -> Unit
) {
    var expanded by rememberSaveable(task.id) { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    val resources = LocalResources.current
    val locale = organizerLocale(resources.configuration.locales[0])
    val shape = RoundedCornerShape(20.dp)
    val title = taskCardTextColor(task)
    val muted = taskCardMutedColor(task)
    val open = expanded && !selecting
    val future = task.date > today.toString()
    val canPostpone = TaskPostponement.canPostpone(task)
    val postponeTitle = stringResource(if (future) R.string.task_postpone_one_day else R.string.task_postpone_tomorrow)
    val selectLabel = stringResource(R.string.act_select)
    val date = remember(task.date, today, locale, task.completed) {
        runCatching {
            val day = LocalDate.parse(task.date)
            if (!task.completed && (day == today || day == today.plusDays(1))) null
            else day.format(DateTimeFormatter.ofPattern(if (day.year == today.year) "d MMM" else "d MMM yyyy", locale))
        }.getOrElse { task.date }
    }
    val time = listOfNotNull(date, formatTimeRange(task)).joinToString(" · ")
    Card(modifier = Modifier.fillMaxWidth().themedTaskSurface(task.cardColor, shape, task.completed).animateContentSize(),
        shape = shape, border = if (selected) androidx.compose.foundation.BorderStroke(2.dp, Gold) else themedTaskBorder(task.cardColor, task.completed),
        colors = CardDefaults.cardColors(containerColor = themedTaskContainer(task.cardColor, task.completed))) {
        Row(Modifier.fillMaxWidth().heightIn(min = 77.dp).combinedClickable(
            onClickLabel = stringResource(if (selecting) R.string.act_select else if (open) R.string.act_hide else R.string.act_details),
            onLongClickLabel = selectLabel, onLongClick = onSelect,
            onClick = { if (selecting) onSelect() else expanded = !expanded }
        ), verticalAlignment = Alignment.CenterVertically) {
            if (selecting) {
                val label = stringResource(R.string.act_pick, task.title)
                Checkbox(selected, { onSelect() }, Modifier.semantics { contentDescription = label },
                    colors = CheckboxDefaults.colors(checkedColor = title, uncheckedColor = muted,
                        checkmarkColor = if (title.luminance() > .18f) Color.Black else Color.White))
            } else {
                val label = stringResource(if (task.completed) R.string.task_card_mark_todo else R.string.task_card_mark_done, task.title)
                Box(Modifier.size(48.dp).toggleable(task.completed, role = Role.Checkbox) { onToggle() }
                    .semantics { contentDescription = label }, contentAlignment = Alignment.Center) {
                    TaskCompletionMark(task)
                }
            }
            Column(Modifier.weight(1f).padding(vertical = 11.dp).padding(end = if (selecting) 12.dp else 0.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(task.title, color = if (task.completed) muted else title, fontWeight = FontWeight.Bold, fontSize = 16.sp,
                    textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (time.isNotBlank()) MetaText(R.drawable.act_clock, time, muted)
                    Text(categoryDisplay(resources, task.category, task.categoryIcon), color = muted, fontSize = 12.sp)
                    val flag = if (!nordicCards) title else when (task.priority) {
                        "Alta" -> Color(0xFFA52D46)
                        "Media" -> Color(0xFF784609)
                        else -> Color(0xFF20604F)
                    }
                    MetaText(R.drawable.act_flag, priorityLabel(resources, task.priority), flag)
                    if (task.reminderEnabled && !task.completed && task.time != null) {
                        Icon(painterResource(R.drawable.ic_task_bell), stringResource(R.string.act_bell),
                            Modifier.size(16.dp), tint = if (nordicCards) Gold else title)
                    }
                }
                if (task.subtasks.isNotEmpty()) {
                    val progress = task.subtasks.count { it.done }.toFloat() / task.subtasks.size
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ActivityProgress(progress, Modifier.width(70.dp).height(5.dp), if (nordicCards) Gold else title)
                        Text(subtaskCount(task.subtasks).orEmpty(), color = muted, fontSize = 12.sp)
                    }
                }
            }
            if (!selecting) Box {
                IconButton({ menu = true }) {
                    Icon(painterResource(R.drawable.ic_more_horizontal), stringResource(R.string.activity_more_actions, task.title), tint = title)
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, containerColor = CardBlue) {
                    val actions = buildList<Triple<Int, String, () -> Unit>> {
                        add(Triple(R.drawable.ic_task_edit, stringResource(R.string.task_cards_modifica), onEdit))
                        add(Triple(R.drawable.ic_task_copy, stringResource(R.string.task_duplicate), onDuplicate))
                        if (canPostpone) add(Triple(R.drawable.act_sunrise, postponeTitle, onPostpone))
                        add(Triple(R.drawable.act_select, selectLabel, onSelect))
                        add(Triple(R.drawable.ic_delete, stringResource(R.string.act_trash), onDelete))
                    }
                    actions.forEach { (icon, label, action) ->
                        val color = if (icon == R.drawable.ic_delete) Danger else MainText
                        DropdownMenuItem(text = { Text(label, color = color) }, onClick = { menu = false; action() },
                            leadingIcon = { Icon(painterResource(icon), null, Modifier.size(19.dp), tint = color) })
                    }
                }
            }
        }
        if (open) {
            if (task.note.isNotBlank()) Text(task.note, Modifier.padding(horizontal = 16.dp).padding(bottom = 9.dp), color = muted, fontSize = 14.sp)
            task.examStatus?.let { Text(stringResource(R.string.task_cards_esame, examStatusLabel(resources, it)),
                Modifier.padding(horizontal = 16.dp).padding(bottom = 8.dp), color = muted, fontSize = 13.sp) }
            ExpandedTaskDetails(task, title, muted, onStep)
            FlowRow(Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                val colors = ButtonDefaults.textButtonColors(containerColor = title.copy(alpha = .09f), contentColor = title)
                TextButton(onClick = onEdit, colors = colors) {
                    Icon(painterResource(R.drawable.ic_task_edit), null, Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(stringResource(R.string.task_cards_modifica))
                }
                if (canPostpone) TextButton(onClick = onPostpone, colors = colors) {
                    Icon(painterResource(R.drawable.act_sunrise), null, Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(postponeTitle)
                }
            }
        }
    }
}

@Composable
private fun MetaText(icon: Int, label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Icon(painterResource(icon), null, Modifier.size(14.dp), tint = color)
        Text(label, color = color, fontSize = 12.sp)
    }
}
