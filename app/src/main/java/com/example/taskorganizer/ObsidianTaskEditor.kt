package com.example.taskorganizer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.taskorganizer.ui.theme.ObsidianColors
import com.example.taskorganizer.ui.theme.ObsidianHeadingFont

@Composable
internal fun ObsidianColorPicker(selected: String, onSelected: (String) -> Unit) {
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(stringResource(R.string.task_editor_colore_della_card), color = ObsidianColors.ivory, fontWeight = FontWeight.Bold)
        Text(stringResource(obsidianCardStyle(selected).label), color = ObsidianColors.gold, fontSize = 12.sp)
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        FlowRow(
            Modifier.fillMaxWidth().selectableGroup(),
            horizontalArrangement = Arrangement.SpaceBetween,
            maxItemsInEachRow = if (maxWidth < 270.dp) 3 else obsidianCardStyles.size
        ) {
            for ((key, style) in obsidianCardStyles) {
                val checked = key == selected
                val label = stringResource(style.label)
                Box(
                    Modifier.weight(1f).heightIn(min = 48.dp)
                        .selectable(selected = checked, role = Role.RadioButton) { onSelected(key) }
                        .semantics { contentDescription = label },
                    contentAlignment = Alignment.Center
                ) {
                    if (checked) Box(Modifier.size(44.dp).border(2.dp, ObsidianColors.champagne, CircleShape))
                    val fill = if (checked) style.swatch else style.swatch.copy(alpha = .85f)
                    Box(
                        Modifier.size(36.dp).background(fill, CircleShape)
                            .then(if (checked) Modifier else Modifier.border(1.dp, Color.White.copy(alpha = .25f), CircleShape)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (checked) Text(
                            "✓", fontSize = 17.sp, fontWeight = FontWeight.ExtraBold,
                            color = if (key == DefaultCardColor || key == "miele") ObsidianColors.background else Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun ObsidianEditorPreview(
    title: String, note: String, dateTime: String, category: String, categoryIcon: String?,
    priority: String, reminder: String?, alarm: Boolean, cardColor: String, subtasks: List<Subtask>
) {
    val shape = RoundedCornerShape(24.dp)
    val resources = LocalResources.current
    Card(
        modifier = Modifier.fillMaxWidth().obsidianCardSurface(cardColor, shape),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = shape, border = obsidianCardBorder(cardColor, completed = false)
    ) {
        Column(Modifier.fillMaxWidth().padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FlowRow(
                Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    Modifier.background(ObsidianColors.background.copy(alpha = .55f), CircleShape)
                        .border(1.dp, Color.White.copy(alpha = .10f), CircleShape).padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically
                ) {
                    ObsidianCategoryIcon(category, categoryIcon, 14.dp)
                    Text(categoryLabel(resources, category), color = ObsidianColors.ivory, fontSize = 12.sp, fontFamily = ObsidianHeadingFont, fontWeight = FontWeight.SemiBold)
                }
                ObsidianBadge(priorityLabel(resources, priority))
            }
            Text(
                title.ifBlank { stringResource(R.string.editor_preview_title) },
                color = ObsidianColors.ivory, fontFamily = ObsidianHeadingFont, fontWeight = FontWeight.Bold,
                fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
            )
            if (note.isNotBlank()) Text(note, color = ObsidianColors.ivory.copy(alpha = .80f), fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            HorizontalDivider(color = Color.White.copy(alpha = .15f))
            FlowRow(
                Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.ic_nav_calendar), null, Modifier.size(14.dp), tint = ObsidianColors.champagne)
                    Text(dateTime, color = ObsidianColors.ivory.copy(alpha = .90f), fontSize = 12.sp)
                }
                if (subtasks.isNotEmpty()) ObsidianBadge(stringResource(R.string.obsidian_steps_count, subtasks.count { it.done }, subtasks.size))
            }
            if (alarm || reminder != null) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    if (alarm) ObsidianBadge(stringResource(R.string.task_editor_sveglia))
                    if (reminder != null) ObsidianBadge(reminder)
                }
            }
        }
    }
}

@Composable
private fun ObsidianBadge(label: String) {
    Text(
        label,
        Modifier.background(ObsidianColors.background.copy(alpha = .50f), CircleShape)
            .obsidianSurfaceBorder(CircleShape).padding(horizontal = 9.dp, vertical = 3.dp),
        color = ObsidianColors.champagne, fontFamily = ObsidianHeadingFont,
        fontWeight = FontWeight.Bold, fontSize = 11.sp
    )
}

@Composable
internal fun ObsidianCategoryIcon(category: String, customIcon: String?, size: Dp) {
    if (customIcon != null) {
        Text(customIcon, fontSize = (size.value - 1).sp)
    } else {
        val icon = when (category) {
            "Personale" -> R.drawable.ic_nav_home
            "Lavoro" -> R.drawable.ic_time_rate
            else -> R.drawable.ic_nav_activities
        }
        Icon(painterResource(icon), null, Modifier.size(size), tint = ObsidianColors.champagne)
    }
}
