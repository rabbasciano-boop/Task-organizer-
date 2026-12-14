package com.example.taskorganizer

import android.content.res.Resources
import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.dp
import com.example.taskorganizer.ui.theme.OrganizerPalette
import com.example.taskorganizer.ui.theme.OrganizerTheme
import com.example.taskorganizer.ui.theme.ObsidianColors
import com.example.taskorganizer.ui.theme.SunsetDuskColors
internal val nordicCards: Boolean get() = OrganizerPalette.currentTheme == OrganizerTheme.AURORA_NORDIC
internal val atelierCards: Boolean get() = OrganizerPalette.currentTheme == OrganizerTheme.ATELIER
internal fun atelierCardText(color: String): Color = if (color == "miele") Color(0xFF122338) else Color.White
internal val lightPastelCards: Boolean get() = nordicCards || OrganizerPalette.currentTheme == OrganizerTheme.CARTA_DORATA
internal val nordicTaskBorder: BorderStroke? get() = if (nordicCards) BorderStroke(1.dp, Color(0xFF8BBDB5)) else null
internal fun defaultTaskGradient(theme: OrganizerTheme): List<Color>? = when (theme) {
    OrganizerTheme.ATELIER -> listOf(Color(0xFF162E4D), Color(0xFF234A78), Color(0xFF376B9E))
    OrganizerTheme.AURORA_NORDIC -> listOf(Color(0xFFDBF1E8), Color(0xFFF7E8EE))
    OrganizerTheme.CARTA_DORATA -> listOf(Color(0xFFFFFDF8), Color(0xFFF4E4BD))
    OrganizerTheme.AURORA_MIDNIGHT -> listOf(Color(0xFF302248), Color(0xFF233443), Color(0xFF184346))
    else -> null
}
internal fun usesDefaultTaskGradient(color: String): Boolean = color == DefaultCardColor && defaultTaskGradient(OrganizerPalette.currentTheme) != null
internal fun Modifier.defaultTaskSurface(color: String, shape: Shape): Modifier =
    if (usesDefaultTaskGradient(color)) background(if (atelierCards) Brush.linearGradient(0f to Color(0xFF162E4D), 0.55f to Color(0xFF234A78), 1f to Color(0xFF376B9E)) else Brush.linearGradient(defaultTaskGradient(OrganizerPalette.currentTheme)!!), shape) else this

internal fun themedTaskBorder(color: String, completed: Boolean = false): BorderStroke? =
    if (obsidianTheme) obsidianCardBorder(color, completed) else nordicTaskBorder

internal fun themedTaskContainer(color: String, completed: Boolean = false): Color = when {
    obsidianTheme && completed -> ObsidianColors.completedCard
    obsidianTheme || OrganizerPalette.gradientTaskCards || usesDefaultTaskGradient(color) -> Color.Transparent
    else -> taskCardBackground(color)
}

@androidx.compose.runtime.Composable
internal fun Modifier.themedTaskSurface(color: String, shape: Shape, completed: Boolean = false, strongGlow: Boolean = true): Modifier =
    when {
        obsidianTheme -> if (completed) this else obsidianCardSurface(color, shape)
        OrganizerPalette.sunsetGlow -> sunsetGlow(shape, strong = strongGlow).sunsetTaskSurface(color, shape)
        OrganizerPalette.agendaReale -> sunsetTaskSurface(color, shape).sunsetGlow(shape, strong = strongGlow)
        else -> defaultTaskSurface(color, shape)
    }
internal fun Modifier.atelierFoldedCorner(): Modifier = if (!atelierCards) this else drawWithContent {
    drawContent()
    val edge = 13.dp.toPx()
    val top = Path().apply { moveTo(size.width - edge, 0f); lineTo(size.width, 0f); lineTo(size.width, edge); close() }
    val bottom = Path().apply { moveTo(size.width - edge, 0f); lineTo(size.width - edge, edge); lineTo(size.width, edge); close() }
    drawPath(top, Color.White.copy(alpha = .26f))
    drawPath(bottom, Color.Black.copy(alpha = .20f))
}
internal fun taskCardBackground(color: String): Color = if (atelierCards) when (color) {
    "oceano" -> Color(0xFF3B6E9C)
    "salvia" -> Color(0xFF3E6B65)
    "corallo" -> Color(0xFFA65A46)
    "miele" -> Color(0xFFC48F3F)
    "prugna" -> Color(0xFF5B4E77)
    else -> Color(0xFF162E4D)
} else if (lightPastelCards) when (color) {
    "oceano" -> Color(0xFFDAE9F4)
    "salvia" -> Color(0xFFD8EEE4)
    "prugna" -> Color(0xFFEAE1F1)
    "corallo" -> Color(0xFFF5DFDF)
    "miele" -> Color(0xFFF3EACF)
    else -> Color(0xFFDBF1E8)
} else if (OrganizerPalette.currentTheme in setOf(OrganizerTheme.AURORA_MIDNIGHT, OrganizerTheme.SUNSET_GLOW, OrganizerTheme.SUNSET_GLOW_DARK)) when (color) {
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
    atelierCards -> atelierCardText(task.cardColor)
    nordicCards -> Color(0xFF183538)
    obsidianTheme -> ObsidianColors.ivory
    lightPastelCards -> Color(0xFF24312E)
    OrganizerPalette.gradientTaskCards -> if (OrganizerPalette.agendaReale) Color(0xFF240833) else Color.White
    task.cardColor == DefaultCardColor -> MainText
    else -> Color(0xFFF7F9FC)
}
internal fun taskCardMutedColor(task: OrganizerTask): Color = when {
    atelierCards -> atelierCardText(task.cardColor).copy(alpha = .90f)
    nordicCards -> Color(0xFF304A4C)
    obsidianTheme -> if (task.completed) ObsidianColors.silver else ObsidianColors.ivory.copy(alpha = .90f)
    lightPastelCards -> Color(0xFF394C49)
    OrganizerPalette.gradientTaskCards -> if (OrganizerPalette.agendaReale) Color(0xFF240833).copy(alpha = 0.78f) else Color.White
    task.cardColor == DefaultCardColor -> SoftText
    else -> Color(0xFFD8E1EC)
}
internal fun taskCompletionColor(task: OrganizerTask): Color = when {
    atelierCards -> atelierCardText(task.cardColor)
    nordicCards -> Color(0xFF08766D)
    obsidianTheme -> ObsidianColors.gold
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
    OrganizerTheme.SUNSET_GLOW -> Brush.verticalGradient(0f to Color(0xFFFFEDE0), .52f to Color(0xFFFFF6EE), 1f to Color(0xFFFDE6EC))
    OrganizerTheme.SUNSET_GLOW_DARK -> Brush.verticalGradient(
        0f to SunsetDuskColors.sky,
        .36f to Color(0xFF23223C),
        .73f to Color(0xFF3B2B44),
        1f to SunsetDuskColors.background
    )
    OrganizerTheme.AGENDA_REALE -> Brush.verticalGradient(
        colors = listOf(Color(0xFF3A124B), Color(0xFF290C38), Color(0xFF1D0728))
    )
    else -> null
}

internal fun Modifier.organizerBackground(): Modifier = when (OrganizerPalette.currentTheme) {
    OrganizerTheme.ATELIER -> drawWithCache {
        val gradient = Brush.verticalGradient(0f to Color(0xFFF4F7FB), .58f to Color(0xFFEBF1F9), 1f to Color(0xFFF0EEF5), endY = size.height)
        val cell = 14.dp.toPx()
        val xOffset = 16.dp.toPx()
        val yOffset = 10.dp.toPx()
        val stroke = 1.dp.toPx()
        onDrawBehind {
            drawRect(gradient)
            var x = xOffset; var column = 0
            while (x <= size.width) { drawLine(Color(0xFF2F639D).copy(alpha = if (column % 4 == 0) .16f else .085f), Offset(x, 0f), Offset(x, size.height), stroke); x += cell; column++ }
            var y = yOffset; var row = 0
            while (y <= size.height) { drawLine(Color(0xFF2F639D).copy(alpha = if (row % 4 == 0) .16f else .085f), Offset(0f, y), Offset(size.width, y), stroke); y += cell; row++ }
            drawLine(Color(0xFF2F639D).copy(alpha = .19f), Offset(xOffset, 0f), Offset(xOffset, size.height), stroke)
        }
    }
    OrganizerTheme.SUNSET_GLOW -> background(themedBackgroundBrush()!!)
    OrganizerTheme.SUNSET_GLOW_DARK -> background(themedBackgroundBrush()!!)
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
    OrganizerTheme.ATELIER -> Brush.radialGradient(listOf(Gold.copy(alpha = 0.18f), Color.Transparent))
    OrganizerTheme.SUNSET_GLOW -> Brush.radialGradient(listOf(Gold.copy(alpha = 0.30f), AccentSecondary.copy(alpha = 0.13f), Color.Transparent))
    OrganizerTheme.SUNSET_GLOW_DARK -> Brush.radialGradient(listOf(Gold.copy(alpha = 0.32f), AccentSecondary.copy(alpha = 0.22f), Color.Transparent))
    OrganizerTheme.AGENDA_REALE -> Brush.radialGradient(listOf(Color(0xFFFF85C8).copy(alpha = 0.30f), Color(0xFFF5F8FC).copy(alpha = 0.12f), Color.Transparent))
}
