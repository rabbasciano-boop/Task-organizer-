package com.example.taskorganizer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun HomeFirstStepsCard(onAdd: () -> Unit, onTryQuick: () -> Unit, onReminder: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().testTag("home_first_steps"),
        colors = CardDefaults.cardColors(containerColor = CardBlue),
        shape = RoundedCornerShape(22.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.first_steps_title), color = MainText, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.first_steps_subtitle), color = SoftText, fontSize = 14.sp)
            OutlinedButton(onClick = onAdd, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("first_step_add")) {
                Text(stringResource(R.string.first_steps_add), color = Gold)
            }
            OutlinedButton(onClick = onTryQuick, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("first_step_quick")) {
                Text(stringResource(R.string.first_steps_quick), color = Gold)
            }
            Text(stringResource(R.string.first_steps_example_description, stringResource(R.string.first_steps_example)), color = SoftText, fontSize = 13.sp)
            OutlinedButton(onClick = onReminder, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("first_step_reminder")) {
                Text(stringResource(R.string.first_steps_reminder), color = Gold)
            }
        }
    }
}
