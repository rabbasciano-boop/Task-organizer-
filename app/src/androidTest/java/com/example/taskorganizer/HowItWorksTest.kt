package com.example.taskorganizer

import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.taskorganizer.ui.theme.OrganizerTheme
import com.example.taskorganizer.ui.theme.TaskOrganizerTheme
import org.junit.Rule
import org.junit.Test

class HowItWorksTest {
    @get:Rule val compose = createComposeRule()

    @Test fun guideIsReachableAndContainsAllSixTopics() {
        var showGuide by mutableStateOf(false)
        var guideTitle = ""
        var topicTitles = emptyList<String>()
        compose.setContent {
            TaskOrganizerTheme(OrganizerTheme.CARTA_DORATA) {
                val title = stringResource(R.string.guide_title)
                val topics = listOf(
                    stringResource(R.string.guide_quick_title), stringResource(R.string.guide_steps_title),
                    stringResource(R.string.guide_alarm_title), stringResource(R.string.guide_repeat_title),
                    stringResource(R.string.guide_backup_title), stringResource(R.string.guide_work_title)
                )
                SideEffect { guideTitle = title; topicTitles = topics }
                if (showGuide) HowItWorksScreen { showGuide = false }
                else SettingsHubScreen(null, { if (it == "howItWorks") showGuide = true }, {})
            }
        }
        compose.onNodeWithText(guideTitle).performScrollTo().performClick()
        topicTitles.forEach { title -> compose.onNodeWithText(title).performScrollTo().assertExists() }
    }
}
