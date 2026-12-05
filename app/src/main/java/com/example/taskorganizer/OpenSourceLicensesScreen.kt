package com.example.taskorganizer

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mikepenz.aboutlibraries.ui.compose.android.produceLibraries
import com.mikepenz.aboutlibraries.ui.compose.m3.LibrariesContainer

/** Notices the bundled libraries' licenses require (e.g. Apache-2.0 section 4); the list is generated at build time. */
@Composable
internal fun OpenSourceLicensesScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val libraries by produceLibraries(R.raw.aboutlibraries)
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LibrariesContainer(
            libraries,
            Modifier.fillMaxWidth().widthIn(max = 600.dp).testTag("licenses_list"),
            contentPadding = PaddingValues(20.dp),
            header = {
                item {
                    Column(Modifier.padding(bottom = 8.dp)) {
                        TextButton(onClick = onBack) { Text(stringResource(R.string.back_to_settings), color = Gold) }
                        Text(stringResource(R.string.licenses_title), color = MainText, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                        Text(stringResource(R.string.licenses_fonts), color = SoftText, modifier = Modifier.padding(top = 8.dp))
                    }
                }
            }
        )
    }
}
