package com.example.taskorganizer

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.taskorganizer.ui.theme.OrganizerPalette
import java.util.Locale

@Composable
internal fun ActivityListCard(task: OrganizerTask, onToggle: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    var expanded by rememberSaveable(task.id) { mutableStateOf(false) }
    val resources = LocalResources.current
    val shape = RoundedCornerShape(20.dp)
    val gradient = OrganizerPalette.gradientTaskCards
    val titleColor = taskCardTextColor(task)
    val mutedColor = taskCardMutedColor(task)
    val background = if (gradient || (nordicCards && task.cardColor == DefaultCardColor)) Color.Transparent else taskCardBackground(task.cardColor)
    val surface = if (OrganizerPalette.sunsetGlow) Modifier.sunsetGlow(shape, strong = true).sunsetTaskSurface(task.cardColor, shape)
        else Modifier.then(if (gradient) Modifier.sunsetTaskSurface(task.cardColor, shape) else Modifier).nordicTaskSurface(task.cardColor, shape).sunsetGlow(shape, strong = gradient)
    Card(modifier = Modifier.fillMaxWidth().then(surface).animateContentSize(), shape = shape, border = nordicTaskBorder, colors = CardDefaults.cardColors(containerColor = background)) {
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
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onEdit) { Text(stringResource(R.string.task_cards_modifica), color = titleColor) }
                    TextButton(onClick = onDelete) { Text(stringResource(R.string.task_cards_elimina), color = titleColor) }
                }
            }
        }
    }
}
