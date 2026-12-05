package com.example.taskorganizer

import androidx.annotation.StringRes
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
internal fun ProSettingsScreen(onBack: () -> Unit) {
    PageColumn {
        TextButton(onClick = onBack, modifier = Modifier.align(Alignment.Start)) {
            Text(stringResource(R.string.back_to_settings), color = Gold)
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                stringResource(R.string.settings_pro_title),
                color = MainText,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() }
            )
            Text(stringResource(R.string.pro_annual_preview), color = SoftText)
        }
        PlanFeatures(
            R.string.pro_plan_title,
            R.string.pro_themes,
            R.string.pro_widgets,
            R.string.pro_recurrence,
            R.string.pro_backup,
            R.string.pro_worklog
        )
        PlanFeatures(
            R.string.pro_free_title,
            R.string.pro_free_tasks,
            R.string.pro_free_recurrence,
            R.string.pro_free_widgets,
            R.string.pro_free_backup,
            R.string.pro_free_worklog
        )
        Text(stringResource(R.string.pro_data_after_expiry), color = SoftText)
    }
}

@Composable
private fun PlanFeatures(@StringRes title: Int, @StringRes vararg features: Int) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = CardBlue),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text(
                stringResource(title),
                color = Gold,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.semantics { heading() }
            )
            for (feature in features) {
                Text(stringResource(feature), color = MainText, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}
