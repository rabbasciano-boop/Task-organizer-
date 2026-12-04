package com.example.taskorganizer

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.example.taskorganizer.ui.theme.OrganizerPalette
import com.example.taskorganizer.ui.theme.OrganizerTheme
import com.example.taskorganizer.ui.theme.SunsetDuskColors

private const val SUNSET_GLOW_INTENSITY = 0.65f

/** Accent treatment shared by the gradient themes. */
@Composable
internal fun sunsetPrimaryBrush(): Brush = when {
    OrganizerPalette.agendaReale -> Brush.linearGradient(listOf(Color(0xFFF5F8FC), Color(0xFFFFD6EB), Color(0xFFFF85C8), Color(0xFFFF69B4)))
    OrganizerPalette.currentTheme == OrganizerTheme.SUNSET_GLOW_DARK -> Brush.horizontalGradient(
        listOf(Color(0xFF935478), Color(0xFF6D4674))
    )
    else -> Brush.horizontalGradient(
        listOf(Color(0xFFF28B38), Color(0xFFE5534B), Color(0xFFC83E74)).map(::sunsetLegibleColor)
    )
}

@Composable
internal fun sunsetBorderBrush(): Brush =
    if (OrganizerPalette.currentTheme == OrganizerTheme.SUNSET_GLOW_DARK) {
        Brush.horizontalGradient(listOf(SunsetDuskColors.accent.copy(alpha = .73f), SunsetDuskColors.halo.copy(alpha = .55f)))
    } else {
        sunsetPrimaryBrush()
    }

/** Keep white labels legible even over a translucent card on a light surface. */
internal fun readableSunsetColor(color: Color, alpha: Float): Color {
    var shade = color
    repeat(20) {
        if (shade.copy(alpha = alpha).compositeOver(Color.White).luminance() <= .10f) return shade.copy(alpha = alpha)
        shade = lerp(shade, Color.Black, .12f)
    }
    return shade.copy(alpha = alpha)
}

internal fun softenedSunsetColor(color: Color, isDefault: Boolean): Color =
    readableSunsetColor(lerp(color, Color(0xFF705F59), if (isDefault) .18f else .34f), .88f)

/** Use the prototype hues while preserving 4.5:1 contrast for white task labels. */
internal fun sunsetLegibleColor(color: Color): Color {
    var shade = color
    repeat(40) {
        if (shade.luminance() <= (1.05f / 4.5f - .05f)) return shade
        shade = lerp(shade, Color.Black, .025f)
    }
    return shade
}

internal fun sunsetPaletteColors(cardColor: String, theme: OrganizerTheme): List<Color> = when (cardColor) {
    "miele" -> if (theme == OrganizerTheme.SUNSET_GLOW_DARK) {
        listOf(Color(0xFF9B6167), Color(0xFF804867))
    } else {
        listOf(Color(0xFFE89B32), Color(0xFFC45B33))
    }
    "corallo" -> listOf(Color(0xFFE05378), Color(0xFF9C327A))
    "prugna" -> listOf(Color(0xFF8352AB), Color(0xFF543884))
    "oceano" -> if (theme == OrganizerTheme.SUNSET_GLOW_DARK) {
        listOf(Color(0xFF46617D), Color(0xFF434669))
    } else {
        listOf(Color(0xFF2E8B9A), Color(0xFF255978))
    }
    "salvia" -> listOf(Color(0xFF3A9478), Color(0xFF28635B))
    else -> if (theme == OrganizerTheme.SUNSET_GLOW_DARK) {
        listOf(Color(0xFF965978), Color(0xFF6B426E))
    } else {
        listOf(Color(0xFFE27838), Color(0xFFB83872))
    }
}

/** Lighten royal card colors enough for the dark labels, even on a dark background. */
internal fun readableRoyalColor(color: Color): Color {
    var shade = color
    repeat(20) {
        if (shade.copy(alpha = .88f).compositeOver(Color.Black).luminance() >= .36f) return shade.copy(alpha = .88f)
        shade = lerp(shade, Color.White, .12f)
    }
    return shade.copy(alpha = .88f)
}

@Composable
internal fun sunsetTaskBrush(cardColor: String): Brush {
    if (OrganizerPalette.agendaReale && cardColor == DefaultCardColor) {
        return Brush.horizontalGradient(listOf(Color(0xFFFF69B4), Color(0xFFFF85C8), Color(0xFFFFD6EB), Color(0xFFE8EEF5)))
    }
    if (OrganizerPalette.sunsetGlow) {
        val colors = sunsetPaletteColors(cardColor, OrganizerPalette.currentTheme)
        return Brush.horizontalGradient(colors.map(::sunsetLegibleColor))
    }
    val colors = when (cardColor) {
        "oceano" -> if (OrganizerPalette.agendaReale) listOf(Color(0xFF4B9CC7), Color(0xFF88C7E8), Color(0xFFE8EEF5)) else listOf(Color(0xFF155E8D), Color(0xFF147FB5), Color(0xFF4F63B8))
        "salvia" -> if (OrganizerPalette.agendaReale) listOf(Color(0xFF4AB49B), Color(0xFF8BE0D0), Color(0xFFE8EEF5)) else listOf(Color(0xFF1E634E), Color(0xFF318368), Color(0xFF6AB692))
        "prugna" -> if (OrganizerPalette.agendaReale) listOf(Color(0xFF7C4B9D), Color(0xFFB17AC8), Color(0xFFFFD6EB)) else listOf(Color(0xFF4A3169), Color(0xFF7250A3), Color(0xFFB06CCF))
        "corallo" -> if (OrganizerPalette.agendaReale) listOf(Color(0xFFDA617A), Color(0xFFFB9BAE), Color(0xFFFFD6EB)) else listOf(Color(0xFFC0444C), Color(0xFFE06464), Color(0xFFF08AB0))
        "miele" -> if (OrganizerPalette.agendaReale) listOf(Color(0xFFC59243), Color(0xFFE8C77B), Color(0xFFF5E6BD)) else listOf(Color(0xFF9B650D), Color(0xFFD68B1A), Color(0xFFF0BF57))
        else -> if (OrganizerPalette.currentTheme.isDark) {
            listOf(Color(0xFFFFB347), Color(0xFFFF7B47), Color(0xFFE85D8A))
        } else {
            listOf(Color(0xFFF59E42), Color(0xFFEA6A47), Color(0xFFD94E7A))
        }
    }
    return Brush.linearGradient(colors.map {
        if (OrganizerPalette.sunsetGlow) {
            softenedSunsetColor(it, cardColor == DefaultCardColor)
        } else readableRoyalColor(it)
    })
}

@Composable
internal fun Modifier.sunsetPrimarySurface(shape: Shape = RoundedCornerShape(20.dp)): Modifier =
    if (OrganizerPalette.gradientTaskCards) {
        clip(shape).background(sunsetPrimaryBrush())
    } else {
        background(Gold, shape)
    }

@Composable
internal fun Modifier.sunsetGlow(shape: Shape = RoundedCornerShape(20.dp), strong: Boolean = false): Modifier {
    if (!OrganizerPalette.gradientTaskCards) return this
    val intensity = if (OrganizerPalette.sunsetGlow) SUNSET_GLOW_INTENSITY * if (OrganizerPalette.currentTheme.isDark) .85f else 1f else 1f
    val elevation = with(LocalDensity.current) { (if (strong) 14.dp else 8.dp).toPx() } * intensity
    val silver = Color(0xFFF5F8FC)
    val darkSunset = OrganizerPalette.currentTheme == OrganizerTheme.SUNSET_GLOW_DARK
    val glowColor = if (darkSunset) SunsetDuskColors.accent else Color(0xFFEA6A47)
    val glowSecondary = if (darkSunset) SunsetDuskColors.halo else Color(0xFFF59E42)
    return graphicsLayer {
        this.shape = shape
        clip = false
        shadowElevation = elevation * if (strong) 1.55f else 1.35f
        ambientShadowColor = if (OrganizerPalette.agendaReale) Gold.copy(alpha = if (strong) 0.56f else 0.36f) else Gold.copy(alpha = if (strong) 0.68f else 0.44f)
        spotShadowColor = if (OrganizerPalette.agendaReale) silver.copy(alpha = if (strong) 0.46f else 0.26f) else AccentSecondary.copy(alpha = if (strong) 0.62f else 0.38f)
    }.then(if (OrganizerPalette.sunsetGlow) Modifier.drawWithCache {
        val strokeWidth = (if (strong) 4.dp else 3.dp).toPx() * intensity
        val rounded = shape.createOutline(size, layoutDirection, this)
        val outlinePath = Path().apply {
            when (rounded) {
                is Outline.Rectangle -> addRect(rounded.rect)
                is Outline.Rounded -> addRoundRect(rounded.roundRect)
                is Outline.Generic -> addPath(rounded.path)
            }
        }
        val glowRadius = (if (strong) 24.dp else 16.dp).toPx() * intensity
        onDrawWithContent {
            // Layered translucent outlines make a visible halo, with the centre
            // excluded so no unwanted shapes appear inside transparent cards.
            clipPath(outlinePath, clipOp = ClipOp.Difference) {
                for (layer in 5 downTo 1) {
                    val fraction = layer / 5f
                    drawOutline(
                        rounded,
                        color = (if (layer % 2 == 0) glowSecondary else glowColor)
                            .copy(alpha = ((if (strong) .145f else .105f) * intensity * (1f - fraction * .65f)).coerceIn(0f, 1f)),
                        style = Stroke(width = glowRadius * fraction * 2f)
                    )
                }
            }
            drawContent()
            // A subtle inner highlight follows the existing outline and never paints a rectangle.
            drawOutline(rounded, color = Color.White.copy(alpha = (.10f * intensity).coerceAtMost(.2f)), style = Stroke(width = strokeWidth))
        }
    } else Modifier).border(
        width = if (strong) 1.5.dp else 1.dp,
        brush = sunsetBorderBrush(),
        shape = shape
    )
}

@Composable
internal fun Modifier.sunsetTaskSurface(cardColor: String, shape: Shape = RoundedCornerShape(20.dp)): Modifier =
    if (OrganizerPalette.gradientTaskCards) {
        clip(shape).background(sunsetTaskBrush(cardColor))
    } else {
        background(taskCardBackground(cardColor), shape)
    }
