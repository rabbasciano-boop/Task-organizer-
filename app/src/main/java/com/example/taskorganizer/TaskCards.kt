package com.example.taskorganizer

import androidx.compose.ui.res.stringResource

import androidx.compose.foundation.layout.*

import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.taskorganizer.ui.theme.OrganizerPalette
import com.example.taskorganizer.ui.theme.OrganizerTheme
import java.util.Locale
@Composable
fun CompactTaskCard(task: OrganizerTask, onToggle: () -> Unit, onEdit: () -> Unit) {
    val toggleDescription = stringResource(if (task.completed) R.string.task_card_mark_todo else R.string.task_card_mark_done, task.title)
    val shape = RoundedCornerShape(18.dp)
    val useSunsetGradient = OrganizerPalette.gradientTaskCards
    Card(modifier = (if (OrganizerPalette.sunsetGlow) Modifier.sunsetGlow(shape).sunsetTaskSurface(task.cardColor, shape) else Modifier.then(if (useSunsetGradient) Modifier.sunsetTaskSurface(task.cardColor, shape) else Modifier).defaultTaskSurface(task.cardColor, shape).sunsetGlow(shape)).atelierFoldedCorner(), colors = CardDefaults.cardColors(containerColor = if (useSunsetGradient || usesDefaultTaskGradient(task.cardColor)) Color.Transparent else taskCardBackground(task.cardColor)), shape = shape, border = nordicTaskBorder) {
        Row(modifier = Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(48.dp).clickable(onClick = onToggle).semantics {
                    contentDescription = toggleDescription
                    role = Role.Button
                },
                contentAlignment = Alignment.Center
            ) {
                TaskCompletionMark(task)
            }
            Spacer(Modifier.size(4.dp))
            Column(modifier = Modifier.weight(1f).clickable(onClick = onEdit)) {
                Text(task.title, color = if (task.completed) taskCardMutedColor(task) else taskCardTextColor(task), fontWeight = FontWeight.Bold)
                Text(listOfNotNull(formatTimeRange(task), categoryDisplay(LocalResources.current, task.category, task.categoryIcon), subtaskCount(task.subtasks)).joinToString(" · "), color = taskCardMutedColor(task), fontSize = 13.sp)
            }
        }
    }
}

@Composable
fun TaskCard(task: OrganizerTask, onToggle: () -> Unit, onEdit: () -> Unit, onDelete: () -> Unit) {
    val toggleDescription = stringResource(if (task.completed) R.string.task_card_mark_todo else R.string.task_card_mark_done, task.title)
    val titleColor = taskCardTextColor(task)
    val mutedColor = taskCardMutedColor(task)
    val shape = RoundedCornerShape(20.dp)
    val useSunsetGradient = OrganizerPalette.gradientTaskCards
    val cardActionColor = when {
        atelierCards -> atelierCardText(task.cardColor)
        originalChampagne(task.cardColor) -> Color(0xFF24312E)
        lightPastelCards -> if (nordicCards) Color(0xFF183538) else Color(0xFF24312E)
        OrganizerPalette.agendaReale -> Color(0xFF240833)
        OrganizerPalette.sunsetGlow -> Color.White
        else -> null
    }
    Card(modifier = (if (OrganizerPalette.sunsetGlow) Modifier.sunsetGlow(shape, strong = true).sunsetTaskSurface(task.cardColor, shape) else Modifier.then(if (useSunsetGradient) Modifier.sunsetTaskSurface(task.cardColor, shape) else Modifier).defaultTaskSurface(task.cardColor, shape).sunsetGlow(shape, strong = useSunsetGradient)).atelierFoldedCorner(), colors = CardDefaults.cardColors(containerColor = if (useSunsetGradient || usesDefaultTaskGradient(task.cardColor)) Color.Transparent else taskCardBackground(task.cardColor)), shape = shape, border = nordicTaskBorder) {
        Column(modifier = Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.size(48.dp).clickable(onClick = onToggle).semantics {
                        contentDescription = toggleDescription
                        role = Role.Button
                    },
                    contentAlignment = Alignment.Center
                ) {
                    TaskCompletionMark(task)
                }
                Spacer(Modifier.size(2.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(task.title, color = if (task.completed) mutedColor else titleColor, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("${formatDisplayDate(task.date, LocalResources.current.configuration.locales[0] ?: Locale.ITALIAN)}${formatTimeRange(task)?.let { " · $it" } ?: ""}", color = mutedColor, fontSize = 13.sp)
                }
            }
            Text(listOfNotNull(categoryDisplay(LocalResources.current, task.category, task.categoryIcon), subtaskCount(task.subtasks), stringResource(R.string.task_card_priority, priorityLabel(LocalResources.current, task.priority).lowercase())).joinToString(" · "), color = cardActionColor ?: Gold, fontSize = 13.sp)
            task.examStatus?.let { Text(stringResource(R.string.task_cards_esame, examStatusLabel(LocalResources.current, it)), color = cardActionColor ?: Gold, fontSize = 13.sp) }
            if (task.note.isNotBlank()) Text(task.note, color = mutedColor, fontSize = 14.sp)
            HorizontalDivider(color = if (task.cardColor == DefaultCardColor) CardBlueLight else mutedColor.copy(alpha = 0.25f))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton(onClick = onToggle) { Text(if (task.completed) stringResource(R.string.task_cards_riapri) else stringResource(R.string.task_cards_completa), color = cardActionColor ?: Success) }
                TextButton(onClick = onEdit) { Text(stringResource(R.string.task_cards_modifica), color = cardActionColor ?: Gold) }
                TextButton(onClick = onDelete) { Text(stringResource(R.string.task_cards_elimina), color = cardActionColor ?: Danger) }
            }
        }
    }
}

@Composable
internal fun TaskCompletionMark(task: OrganizerTask) {
    if (task.completed && OrganizerPalette.currentTheme == OrganizerTheme.CARTA_DORATA) {
        Box(Modifier.size(28.dp).background(goldFoilBrush(), CircleShape).border(1.5.dp, Color(0xFF8F6A22), CircleShape), contentAlignment = Alignment.Center) {
            Text("✓", color = NightBlue, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
    } else {
        Text(if (task.completed) "✓" else "○", color = taskCompletionColor(task), fontSize = 24.sp)
    }
}
