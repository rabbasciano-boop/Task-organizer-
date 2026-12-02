package com.example.taskorganizer

import android.content.res.Resources
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.example.taskorganizer.ui.theme.OrganizerPalette
import com.example.taskorganizer.ui.theme.OrganizerTheme
internal val nordicCards: Boolean get() = OrganizerPalette.currentTheme == OrganizerTheme.AURORA_NORDIC
internal val lightPastelCards: Boolean get() = nordicCards || OrganizerPalette.currentTheme == OrganizerTheme.CARTA_DORATA
internal fun originalChampagne(color: String): Boolean = OrganizerPalette.currentTheme == OrganizerTheme.ORIGINAL_DARK && color == "miele"
internal val nordicTaskBorder: BorderStroke? get() = if (nordicCards) BorderStroke(1.dp, Color(0xFF8BBDB5)) else null
internal fun defaultTaskGradient(theme: OrganizerTheme): List<Color>? = when (theme) {
    OrganizerTheme.AURORA_NORDIC -> listOf(Color(0xFFDBF1E8), Color(0xFFF7E8EE))
    OrganizerTheme.ORIGINAL_DARK -> listOf(Color(0xFF203B5A), Color(0xFF303C45), Color(0xFF6D5427))
    OrganizerTheme.CARTA_DORATA -> listOf(Color(0xFFFFFDF8), Color(0xFFF4E4BD))
    OrganizerTheme.AURORA_MIDNIGHT -> listOf(Color(0xFF302248), Color(0xFF233443), Color(0xFF184346))
    else -> null
}
internal fun usesDefaultTaskGradient(color: String): Boolean = color == DefaultCardColor && defaultTaskGradient(OrganizerPalette.currentTheme) != null
internal fun Modifier.defaultTaskSurface(color: String, shape: Shape): Modifier =
    if (usesDefaultTaskGradient(color)) background(Brush.linearGradient(defaultTaskGradient(OrganizerPalette.currentTheme)!!), shape) else this
internal fun taskCardBackground(color: String): Color = if (originalChampagne(color)) Color(0xFFE6D6B2) else if (lightPastelCards) when (color) {
    "oceano" -> Color(0xFFDAE9F4)
    "salvia" -> Color(0xFFD8EEE4)
    "prugna" -> Color(0xFFEAE1F1)
    "corallo" -> Color(0xFFF5DFDF)
    "miele" -> Color(0xFFF3EACF)
    else -> Color(0xFFDBF1E8)
} else if (OrganizerPalette.currentTheme in setOf(OrganizerTheme.ORIGINAL_DARK, OrganizerTheme.AURORA_MIDNIGHT, OrganizerTheme.SUNSET_GLOW, OrganizerTheme.SUNSET_GLOW_DARK)) when (color) {
    "oceano" -> Color(0xFF293F4B)
    "salvia" -> Color(0xFF2E463D)
    "prugna" -> Color(0xFF443749)
    "corallo" -> Color(0xFF503A3B)
    "miele" -> Color(0xFF4A422F)
    else -> CardBlue
} else when (color) {
    "oceano" -> Color(0xFF23456E)
    "salvia" -> Color(0xFF245548)
    "prugna" -> Color(0xFF4A345D)
    "corallo" -> Color(0xFF6B3940)
    "miele" -> Color(0xFF635021)
    else -> CardBlue
}

internal fun taskCardTextColor(task: OrganizerTask): Color = when {
    nordicCards -> Color(0xFF183538)
    originalChampagne(task.cardColor) -> Color(0xFF24312E)
    lightPastelCards -> Color(0xFF24312E)
    OrganizerPalette.gradientTaskCards -> if (OrganizerPalette.agendaReale) Color(0xFF240833) else Color.White
    task.cardColor == DefaultCardColor -> MainText
    else -> Color(0xFFF7F9FC)
}
internal fun taskCardMutedColor(task: OrganizerTask): Color = when {
    nordicCards -> Color(0xFF304A4C)
    originalChampagne(task.cardColor) -> Color(0xFF394C49)
    lightPastelCards -> Color(0xFF394C49)
    OrganizerPalette.gradientTaskCards -> if (OrganizerPalette.agendaReale) Color(0xFF240833).copy(alpha = 0.78f) else Color.White
    task.cardColor == DefaultCardColor -> SoftText
    else -> Color(0xFFD8E1EC)
}
internal fun taskCompletionColor(task: OrganizerTask): Color = when {
    nordicCards -> Color(0xFF08766D)
    originalChampagne(task.cardColor) -> Color(0xFF514319)
    lightPastelCards -> Color(0xFF635021)
    OrganizerPalette.agendaReale -> Color(0xFF240833)
    OrganizerPalette.sunsetGlow -> Color.White
    task.cardColor == DefaultCardColor && task.completed -> Success
    task.cardColor == DefaultCardColor -> Gold
    task.completed -> Color(0xFF7EE2B1)
    else -> Color(0xFFE8C877)
}
internal val CustomCategoryIconOptions = listOf("🏷️", "📌", "❤️", "🏃", "💊", "✈️", "🎨", "💰", "🛒", "🐾", "🏡", "🎯")

internal fun categoryIcon(category: String, iconOverride: String? = null): String = iconOverride ?: when (category) {
    "Studio" -> "📚"
    "Personale" -> "🏠"
    "Lavoro" -> "💼"
    "Esami" -> "🎓"
    else -> "🏷️"
}

internal fun categoryLabelId(category: String): Int? = when (category) {
    "Studio" -> R.string.category_study
    "Personale" -> R.string.category_personal
    "Lavoro" -> R.string.category_work
    "Esami" -> R.string.category_exams
    "Compleanni" -> R.string.category_birthdays
    else -> null
}

internal fun categoryLabel(resources: Resources, category: String): String =
    categoryLabelId(category)?.let(resources::getString) ?: category

internal fun categoryDisplay(resources: Resources, category: String, iconOverride: String? = null): String =
    "${categoryIcon(category, iconOverride)}  ${categoryLabel(resources, category)}"

internal fun priorityLabel(resources: Resources, priority: String): String = when (priority) {
    "Bassa" -> resources.getString(R.string.priority_low)
    "Media" -> resources.getString(R.string.priority_medium)
    "Alta" -> resources.getString(R.string.priority_high)
    else -> priority
}

internal fun examStatusLabel(resources: Resources, status: String): String = when (status) {
    "Da prenotare" -> resources.getString(R.string.exam_status_to_book)
    "Prenotato" -> resources.getString(R.string.exam_status_booked)
    "Fatto" -> resources.getString(R.string.exam_status_done)
    else -> status
}

private fun themedBackgroundBrush(): Brush? = when (OrganizerPalette.currentTheme) {
    OrganizerTheme.AURORA_MIDNIGHT -> Brush.linearGradient(
        colors = listOf(Color(0xFF4C1D95), Color(0xFF241344), Color(0xFF123842), Color(0xFF0F766E))
    )
    OrganizerTheme.AURORA_NORDIC -> Brush.linearGradient(
        colors = listOf(Color(0xFFDDF5F0), Color(0xFFDCE8FF), Color(0xFFF4E4F5), Color(0xFFE1F6F1))
    )
    OrganizerTheme.SUNSET_GLOW -> Brush.radialGradient(
        colors = listOf(Color(0xFFFFE4CC), Color(0xFFFFF7F0), Color(0xFFFDE8EC))
    )
    OrganizerTheme.SUNSET_GLOW_DARK -> Brush.radialGradient(
        colors = listOf(Color(0xFF3B1938), Color(0xFF191024), Color(0xFF110B1A))
    )
    OrganizerTheme.AGENDA_REALE -> Brush.verticalGradient(
        colors = listOf(Color(0xFF3A124B), Color(0xFF290C38), Color(0xFF1D0728))
    )
    else -> null
}

internal fun Modifier.organizerBackground(): Modifier = when (OrganizerPalette.currentTheme) {
    OrganizerTheme.SUNSET_GLOW -> drawWithCache {
        val brush = Brush.radialGradient(
            colors = listOf(Color(0xFFFFE4CC), Color(0xFFFFF7F0), Color(0xFFFDE8EC)),
            center = Offset(size.width * 0.12f, 0f),
            radius = size.height * 1.10f
        )
        onDrawBehind { drawRect(brush) }
    }
    OrganizerTheme.SUNSET_GLOW_DARK -> drawWithCache {
        val brush = Brush.radialGradient(
            colors = listOf(Color(0xFF3B1938), Color(0xFF191024), Color(0xFF110B1A)),
            center = Offset(size.width * 0.15f, 0f),
            radius = size.height * 1.10f
        )
        onDrawBehind { drawRect(brush) }
    }
    OrganizerTheme.AGENDA_REALE -> drawWithCache {
        val brush = Brush.verticalGradient(
            colors = listOf(Color(0xFF3A124B), Color(0xFF290C38), Color(0xFF1D0728)),
            endY = size.height
        )
        onDrawBehind { drawRect(brush) }
    }
    else -> themedBackgroundBrush()?.let { background(it) } ?: background(NightBlue)
}

internal fun openingHaloBrush(): Brush = when (OrganizerPalette.currentTheme) {
    OrganizerTheme.ORIGINAL_DARK -> Brush.radialGradient(listOf(Gold.copy(alpha = 0.20f), Color.Transparent))
    OrganizerTheme.CARTA_DORATA -> Brush.radialGradient(listOf(Gold.copy(alpha = 0.24f), Color.Transparent))
    OrganizerTheme.AURORA_MIDNIGHT -> Brush.radialGradient(listOf(AccentSecondary.copy(alpha = 0.28f), Gold.copy(alpha = 0.10f), Color.Transparent))
    OrganizerTheme.AURORA_NORDIC -> Brush.radialGradient(listOf(Gold.copy(alpha = 0.18f), AccentSecondary.copy(alpha = 0.10f), Color.Transparent))
    OrganizerTheme.SUNSET_GLOW -> Brush.radialGradient(listOf(Gold.copy(alpha = 0.30f), AccentSecondary.copy(alpha = 0.13f), Color.Transparent))
    OrganizerTheme.SUNSET_GLOW_DARK -> Brush.radialGradient(listOf(Gold.copy(alpha = 0.32f), AccentSecondary.copy(alpha = 0.22f), Color.Transparent))
    OrganizerTheme.AGENDA_REALE -> Brush.radialGradient(listOf(Color(0xFFFF85C8).copy(alpha = 0.30f), Color(0xFFF5F8FC).copy(alpha = 0.12f), Color.Transparent))
}
