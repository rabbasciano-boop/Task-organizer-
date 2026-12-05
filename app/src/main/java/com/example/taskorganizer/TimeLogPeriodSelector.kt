package com.example.taskorganizer

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

@Composable
internal fun TimeLogPillSelector(
    secondSelected: Boolean,
    @StringRes firstLabel: Int,
    @StringRes secondLabel: Int,
    track: Color,
    selection: Color,
    selectedText: Color,
    unselectedText: Color,
    onSelected: (Boolean) -> Unit
) = TimeLogPillSelector(
    selectedIndex = if (secondSelected) 1 else 0,
    labels = listOf(firstLabel, secondLabel),
    track = track,
    selection = selection,
    selectedText = selectedText,
    unselectedText = unselectedText,
    onSelected = { onSelected(it == 1) }
)

@Composable
internal fun TimeLogPillSelector(
    selectedIndex: Int,
    labels: List<Int>,
    track: Color,
    selection: Color,
    selectedText: Color,
    unselectedText: Color,
    onSelected: (Int) -> Unit
) {
    Row(
        Modifier.fillMaxWidth().background(track, CircleShape).padding(3.dp).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        labels.forEachIndexed { index, label ->
            val selected = selectedIndex == index
            Text(
                stringResource(label),
                Modifier.weight(1f).clip(CircleShape)
                    .background(if (selected) selection else Color.Transparent)
                    .selectable(selected, role = Role.Tab) { onSelected(index) }
                    .padding(vertical = 9.dp, horizontal = 5.dp),
                color = if (selected) selectedText else unselectedText,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
        }
    }
}
