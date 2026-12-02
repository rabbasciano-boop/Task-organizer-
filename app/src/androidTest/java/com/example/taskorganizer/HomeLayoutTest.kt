package com.example.taskorganizer

import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.taskorganizer.ui.theme.OrganizerTheme
import com.example.taskorganizer.ui.theme.TaskOrganizerTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class HomeLayoutTest {
    @get:Rule val compose = createComposeRule()

    @Test fun summaryLabelsDoNotOverlapWithLargeText() {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 1.3f)) {
                TaskOrganizerTheme(OrganizerTheme.CARTA_DORATA) {
                    Box(Modifier.width(280.dp)) { DailySummaryCard(true, 9, 9, null) }
                }
            }
        }
        val completion = compose.onNodeWithText("Oggi: 9/9 completate").getUnclippedBoundsInRoot()
        val next = compose.onNodeWithText("Nessuna in programma").getUnclippedBoundsInRoot()
        assertTrue("Le etichette non devono sovrapporsi", completion.right <= next.left || completion.bottom <= next.top)
    }

    @Test fun activityListDoesNotOverlapNewTaskButton() {
        compose.setContent {
            TaskOrganizerTheme(OrganizerTheme.CARTA_DORATA) {
                TodayScreen(
                    tasks = emptyList(), nickname = "Utente", signedInAccount = null, onAdd = {},
                    onQuickAdd = { _, _ -> }, onToggleTask = {}, onCompleteTask = {}, onDeleteTask = {},
                    onRestoreTask = {}, onEdit = {}, onOpenActivities = {}, onOpenLists = {}, onOpenCalendar = {},
                    onOpenTimeLog = {}, onManageAccount = {}, onOpenPrivacy = {}
                )
            }
        }
        val listBounds = compose.onNodeWithTag("home_activity_list").getUnclippedBoundsInRoot()
        val buttonBounds = compose.onNodeWithContentDescription("Crea una nuova attività").getUnclippedBoundsInRoot()
        assertTrue("La lista deve finire sopra il pulsante", listBounds.bottom <= buttonBounds.top)
        compose.onNodeWithTag("home_activity_list").performScrollToNode(hasText("Nessuna attività in questa data"))
        val emptyBounds = compose.onNodeWithText("Nessuna attività in questa data").getUnclippedBoundsInRoot()
        assertTrue("La card vuota deve restare sopra il pulsante", emptyBounds.bottom <= buttonBounds.top)
    }
}
