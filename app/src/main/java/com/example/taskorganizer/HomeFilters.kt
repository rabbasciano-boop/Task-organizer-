package com.example.taskorganizer

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.taskorganizer.ui.theme.OrganizerPalette

internal data class HomeFilterLayout(val widths: List<Int>, val gap: Int, val columns: Int)

/** All measurements are in pixels. Each intrinsic width already includes the minimum inset. */
internal fun homeFilterLayout(
    available: Int, widths: List<Int>, minGap: Int, normalGap: Int, extraInset: Int
): HomeFilterLayout {
    val free = available - widths.sum()
    if (free >= 3 * minGap) {
        val gap = minOf(normalGap, free / 3)
        val extra = minOf(extraInset * 2, (free - 3 * gap) / 4)
        return HomeFilterLayout(widths.map { it + extra }, gap, 4)
    }
    val gap = minOf(normalGap, available)
    val left = (available - gap) / 2
    val right = available - gap - left
    return HomeFilterLayout(listOf(left, right, left, right), gap, 2)
}

@Composable
internal fun HomeFilters(filter: String, tasks: List<OrganizerTask>, completed: Int, onChange: (String) -> Unit) {
    val filters = listOf(
        "all" to stringResource(R.string.home_filter_all, tasks.size),
        "scheduled" to stringResource(R.string.home_filter_todo, tasks.size - completed),
        "alarm" to stringResource(R.string.home_filter_alarms, tasks.count { it.alarmEnabled }),
        "completed" to stringResource(R.string.home_filter_done, completed)
    )
    Layout(
        modifier = Modifier.fillMaxWidth().selectableGroup().testTag("home_filters"),
        content = {
            filters.forEach { (key, label) ->
                val selected = filter == key
                val surface = when {
                    selected && obsidianTheme -> Modifier.obsidianGoldSurface(CircleShape)
                    selected -> Modifier.sunsetPrimarySurface(CircleShape).sunsetGlow(CircleShape, strong = true)
                    else -> Modifier.background(CardBlue.copy(alpha = .88f), CircleShape)
                        .obsidianSurfaceBorder(CircleShape).sunsetGlow(CircleShape)
                }
                Box(
                    modifier = surface.testTag("home_filter_$key")
                        .selectable(selected, role = Role.Tab, onClick = { onChange(key) })
                        .heightIn(min = 48.dp).padding(horizontal = 5.dp, vertical = 9.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = when {
                            selected && OrganizerPalette.sunsetGlow -> Color.White
                            selected -> NightBlue
                            else -> MainText
                        },
                        fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center
                    )
                }
            }
        }
    ) { children, constraints ->
        // Measure the actual themed labels, including localized counts and the system font scale.
        val spec = homeFilterLayout(
            constraints.maxWidth, children.map { it.maxIntrinsicWidth(Constraints.Infinity) },
            minGap = 4.dp.roundToPx(), normalGap = 8.dp.roundToPx(),
            extraInset = 14.dp.roundToPx() - 5.dp.roundToPx()
        )
        val rows = children.indices.chunked(spec.columns).map { indices ->
            val height = indices.maxOf { children[it].minIntrinsicHeight(spec.widths[it]) }
            indices.map { children[it].measure(Constraints.fixed(spec.widths[it], height)) }
        }
        val rowGap = 6.dp.roundToPx()
        layout(constraints.maxWidth, rows.sumOf { it.first().height } + rowGap * (rows.size - 1)) {
            var y = 0
            rows.forEach { row ->
                var x = 0
                row.forEach { item ->
                    item.placeRelative(x, y)
                    x += item.width + spec.gap
                }
                y += row.first().height + rowGap
            }
        }
    }
}
