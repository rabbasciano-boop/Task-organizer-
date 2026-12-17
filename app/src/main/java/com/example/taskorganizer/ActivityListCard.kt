package com.example.taskorganizer

import androidx.compose.animation.animateContentSize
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

@Composable
internal fun ActivityListCard(task: OrganizerTask, onToggle: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit, onDuplicate: () -> Unit) {
    var expanded by rememberSaveable(task.id) { mutableStateOf(false) }
    val resources = LocalResources.current
    val shape = RoundedCornerShape(20.dp)
    val titleColor = taskCardTextColor(task)
    val mutedColor = taskCardMutedColor(task)
    val background = themedTaskContainer(task.cardColor, task.completed)
    val surface = Modifier.themedTaskSurface(task.cardColor, shape, task.completed)
    Card(modifier = Modifier.fillMaxWidth().then(surface).animateContentSize(), shape = shape, border = themedTaskBorder(task.cardColor, task.completed), colors = CardDefaults.cardColors(containerColor = background)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val toggleDescription = stringResource(if (task.completed) R.string.task_card_mark_todo else R.string.task_card_mark_done, task.title)
                IconButton(onClick = onToggle, modifier = Modifier.semantics { contentDescription = toggleDescription }) {
                    TaskCompletionMark(task)
                }
                Column(Modifier.weight(1f)) {
                    Text(task.title, color = if (task.completed) mutedColor else titleColor, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(listOfNotNull(categoryDisplay(resources, task.category, task.categoryIcon), formatDisplayDate(task.date, resources.configuration.locales[0] ?: Locale.ITALIAN), formatTimeRange(task), subtaskCount(task.subtasks)).joinToString(" · "), color = mutedColor, fontSize = 12.sp)
                }
                IconButton(onClick = { expanded = !expanded }) {
                    Icon(painterResource(R.drawable.ic_more_horizontal), contentDescription = stringResource(if (expanded) R.string.activity_hide_actions else R.string.activity_more_actions, task.title), tint = titleColor)
                }
            }
            if (expanded) {
                HorizontalDivider(color = mutedColor.copy(alpha = .3f))
                Text(stringResource(R.string.task_card_priority, priorityLabel(resources, task.priority).lowercase()), color = mutedColor, modifier = Modifier.padding(start = 12.dp, top = 8.dp), fontSize = 12.sp)
                task.examStatus?.let { Text(stringResource(R.string.task_cards_esame, examStatusLabel(resources, it)), color = mutedColor, modifier = Modifier.padding(start = 12.dp), fontSize = 12.sp) }
                if (task.note.isNotBlank()) Text(task.note, color = mutedColor, modifier = Modifier.padding(start = 12.dp, top = 4.dp), fontSize = 13.sp)
                Column(
                    Modifier.align(Alignment.End).padding(top = 8.dp).widthIn(max = 220.dp)
                        .background(CardBlue, RoundedCornerShape(16.dp)).padding(4.dp)
                ) {
                    listOf(
                        Triple(R.drawable.ic_task_edit, R.string.task_cards_modifica, onEdit),
                        Triple(R.drawable.ic_task_copy, R.string.task_duplicate, onDuplicate),
                        Triple(R.drawable.ic_delete, R.string.task_cards_elimina, onDelete)
                    ).forEach { (icon, label, action) ->
                        val duplicate = label == R.string.task_duplicate
                        TextButton(
                            onClick = { expanded = false; action() },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.textButtonColors(
                                containerColor = if (duplicate) Gold.copy(alpha = .14f) else androidx.compose.ui.graphics.Color.Transparent,
                                contentColor = if (label == R.string.task_cards_elimina) Danger else MainText
                            )
                        ) {
                            Icon(painterResource(icon), null, Modifier.size(19.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(stringResource(label), Modifier.weight(1f), fontWeight = if (duplicate) FontWeight.Bold else FontWeight.Medium)
                        }
                    }
                }
            }
        }
    }
}
