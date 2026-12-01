package com.example.taskorganizer

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
internal fun HowItWorksScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val topics = listOf(
        R.string.guide_quick_title to R.string.guide_quick_body,
        R.string.guide_steps_title to R.string.guide_steps_body,
        R.string.guide_alarm_title to R.string.guide_alarm_body,
        R.string.guide_repeat_title to R.string.guide_repeat_body,
        R.string.guide_backup_title to R.string.guide_backup_body,
        R.string.guide_work_title to R.string.guide_work_body
    )
    PageColumn {
        TextButton(onClick = onBack, modifier = Modifier.align(Alignment.Start)) { Text(stringResource(R.string.back_to_settings), color = Gold) }
        Text(stringResource(R.string.guide_title), color = MainText, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        topics.forEach { (title, body) ->
            Card(colors = CardDefaults.cardColors(containerColor = CardBlue), shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(stringResource(title), color = MainText, fontWeight = FontWeight.Bold)
                    Text(stringResource(body), color = SoftText)
                }
            }
        }
    }
}
