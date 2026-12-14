package com.example.taskorganizer

import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.unit.dp
import com.example.taskorganizer.ui.theme.ObsidianColors
import com.example.taskorganizer.ui.theme.OrganizerPalette
import com.example.taskorganizer.ui.theme.OrganizerTheme
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

internal val obsidianTheme: Boolean get() = OrganizerPalette.currentTheme == OrganizerTheme.ORIGINAL_DARK

internal data class ObsidianTaskStyle(
    @StringRes val label: Int,
    val swatch: Color,
    val start: Color,
    val midpoint: Color,
    val middleStop: Float,
    val end: Color,
    val border: Color
)

// Keep the existing stored keys so activities and backups work across themes.
internal val obsidianCardStyles = linkedMapOf(
    DefaultCardColor to ObsidianTaskStyle(
        R.string.card_color_default, Color(0xFFD4AF37),
        Color(0xFF10192E), Color(0xFF24232A), .56f, Color(0xFFD4AF37).copy(alpha = .42f),
        Color(0xFFD4AF37).copy(alpha = .48f)
    ),
    "oceano" to ObsidianTaskStyle(
        R.string.obsidian_card_cobalt, Color(0xFF1E3A8A),
        Color(0xFF0D162C), Color(0xFF152854), .60f, Color(0xFF1E3A8A).copy(alpha = .65f),
        Color(0xFF60A5FA).copy(alpha = .35f)
    ),
    "salvia" to ObsidianTaskStyle(
        R.string.obsidian_card_emerald, Color(0xFF0F5132),
        Color(0xFF0C1824), Color(0xFF0E2E2B), .58f, Color(0xFF10B981).copy(alpha = .34f),
        Color(0xFF34D399).copy(alpha = .35f)
    ),
    "prugna" to ObsidianTaskStyle(
        R.string.obsidian_card_amethyst, Color(0xFF581C87),
        Color(0xFF11152B), Color(0xFF291845), .58f, Color(0xFF9333EA).copy(alpha = .38f),
        Color(0xFFC084FC).copy(alpha = .35f)
    ),
    "corallo" to ObsidianTaskStyle(
        R.string.obsidian_card_bronze, Color(0xFF9A3412),
        Color(0xFF141729), Color(0xFF331D1E), .58f, Color(0xFFD97706).copy(alpha = .38f),
        Color(0xFFFB923C).copy(alpha = .38f)
    ),
    "miele" to ObsidianTaskStyle(
        R.string.obsidian_card_pearl, Color(0xFFCBD5E1),
        Color(0xFF11192E), Color(0xFF26324A), .58f, Color(0xFFCBD5E1).copy(alpha = .32f),
        Color(0xFFE2E8F0).copy(alpha = .38f)
    )
)

internal fun obsidianCardStyle(color: String): ObsidianTaskStyle =
    obsidianCardStyles[color] ?: obsidianCardStyles.getValue(DefaultCardColor)

internal fun obsidianCardBorder(color: String, completed: Boolean): BorderStroke = BorderStroke(
    1.dp, if (completed) ObsidianColors.gold.copy(alpha = .28f) else obsidianCardStyle(color).border
)

internal fun Modifier.obsidianCardSurface(color: String, shape: Shape): Modifier {
    val style = obsidianCardStyle(color)
    return background(ObsidianColors.background, shape).angledGradient(
        shape, 125.0, 0f to style.start, style.middleStop to style.midpoint, 1f to style.end
    )
}

internal fun Modifier.obsidianGoldSurface(shape: Shape): Modifier =
    angledGradient(shape, 135.0, 0f to ObsidianColors.champagne, .55f to ObsidianColors.gold, 1f to Color(0xFFC29822))

internal fun Modifier.obsidianSurfaceBorder(shape: Shape): Modifier =
    if (obsidianTheme) border(1.dp, ObsidianColors.gold.copy(alpha = .22f), shape) else this

/** CSS angles are measured clockwise from the top; the line spans both corner projections. */
private fun Modifier.angledGradient(shape: Shape, degrees: Double, vararg stops: Pair<Float, Color>): Modifier = drawWithCache {
    val angle = Math.toRadians(degrees)
    val direction = Offset(sin(angle).toFloat(), -cos(angle).toFloat())
    val halfLength = (size.width * abs(direction.x) + size.height * abs(direction.y)) / 2f
    val center = Offset(size.width / 2f, size.height / 2f)
    val brush = Brush.linearGradient(*stops, start = center - direction * halfLength, end = center + direction * halfLength)
    val outline = shape.createOutline(size, layoutDirection, this)
    onDrawBehind { drawOutline(outline, brush) }
}
