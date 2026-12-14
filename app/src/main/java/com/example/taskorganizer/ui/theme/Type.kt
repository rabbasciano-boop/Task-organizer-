package com.example.taskorganizer.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.unit.sp
import com.example.taskorganizer.R

val CartaHeadingFont = FontFamily(
    Font(R.font.cormorant_garamond_600, FontWeight.SemiBold),
    Font(R.font.cormorant_garamond_700, FontWeight.Bold)
)
val CartaBodyFont = FontFamily(
    Font(R.font.hanken_grotesk_400, FontWeight.Normal),
    Font(R.font.hanken_grotesk_500, FontWeight.Medium),
    Font(R.font.hanken_grotesk_600, FontWeight.SemiBold),
    Font(R.font.hanken_grotesk_700, FontWeight.Bold)
)

val AtelierFont = FontFamily(
    Font(R.font.inter_400, FontWeight.Normal),
    Font(R.font.inter_500, FontWeight.Medium),
    Font(R.font.inter_600, FontWeight.SemiBold),
    Font(R.font.inter_700, FontWeight.Bold),
    Font(R.font.inter_800, FontWeight.ExtraBold)
)
val AtelierTypography: Typography = Typography().let { base ->
    base.copy(
        displayLarge = base.displayLarge.copy(fontFamily = AtelierFont),
        displayMedium = base.displayMedium.copy(fontFamily = AtelierFont),
        displaySmall = base.displaySmall.copy(fontFamily = AtelierFont),
        headlineLarge = base.headlineLarge.copy(fontFamily = AtelierFont),
        headlineMedium = base.headlineMedium.copy(fontFamily = AtelierFont),
        headlineSmall = base.headlineSmall.copy(fontFamily = AtelierFont),
        titleLarge = base.titleLarge.copy(fontFamily = AtelierFont),
        titleMedium = base.titleMedium.copy(fontFamily = AtelierFont),
        titleSmall = base.titleSmall.copy(fontFamily = AtelierFont),
        bodyLarge = base.bodyLarge.copy(fontFamily = AtelierFont),
        bodyMedium = base.bodyMedium.copy(fontFamily = AtelierFont),
        bodySmall = base.bodySmall.copy(fontFamily = AtelierFont),
        labelLarge = base.labelLarge.copy(fontFamily = AtelierFont),
        labelMedium = base.labelMedium.copy(fontFamily = AtelierFont),
        labelSmall = base.labelSmall.copy(fontFamily = AtelierFont)
    )
}

internal val ObsidianHeadingFont = FontFamily(
    listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold, FontWeight.ExtraBold).map { weight ->
        Font(R.font.plus_jakarta_sans, weight, variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)))
    }
)

internal val ObsidianTypography = AtelierTypography.let { base ->
    base.copy(
        displayLarge = base.displayLarge.copy(fontFamily = ObsidianHeadingFont),
        displayMedium = base.displayMedium.copy(fontFamily = ObsidianHeadingFont),
        displaySmall = base.displaySmall.copy(fontFamily = ObsidianHeadingFont),
        headlineLarge = base.headlineLarge.copy(fontFamily = ObsidianHeadingFont),
        headlineMedium = base.headlineMedium.copy(fontFamily = ObsidianHeadingFont),
        headlineSmall = base.headlineSmall.copy(fontFamily = ObsidianHeadingFont),
        titleLarge = base.titleLarge.copy(fontFamily = ObsidianHeadingFont),
        titleMedium = base.titleMedium.copy(fontFamily = ObsidianHeadingFont),
        titleSmall = base.titleSmall.copy(fontFamily = ObsidianHeadingFont),
        labelLarge = base.labelLarge.copy(fontFamily = ObsidianHeadingFont),
        labelMedium = base.labelMedium.copy(fontFamily = ObsidianHeadingFont),
        labelSmall = base.labelSmall.copy(fontFamily = ObsidianHeadingFont)
    )
}

val CartaTypography: Typography = Typography().let { base ->
    base.copy(
        displayLarge = base.displayLarge.copy(fontFamily = CartaHeadingFont, fontSynthesis = FontSynthesis.None),
        displayMedium = base.displayMedium.copy(fontFamily = CartaHeadingFont, fontSynthesis = FontSynthesis.None),
        displaySmall = base.displaySmall.copy(fontFamily = CartaHeadingFont, fontSynthesis = FontSynthesis.None),
        headlineLarge = base.headlineLarge.copy(fontFamily = CartaHeadingFont, fontSynthesis = FontSynthesis.None),
        headlineMedium = base.headlineMedium.copy(fontFamily = CartaHeadingFont, fontSynthesis = FontSynthesis.None),
        headlineSmall = base.headlineSmall.copy(fontFamily = CartaHeadingFont, fontSynthesis = FontSynthesis.None),
        titleLarge = base.titleLarge.copy(fontFamily = CartaHeadingFont, fontSynthesis = FontSynthesis.None),
        titleMedium = base.titleMedium.copy(fontFamily = CartaBodyFont),
        titleSmall = base.titleSmall.copy(fontFamily = CartaBodyFont),
        bodyLarge = base.bodyLarge.copy(fontFamily = CartaBodyFont),
        bodyMedium = base.bodyMedium.copy(fontFamily = CartaBodyFont),
        bodySmall = base.bodySmall.copy(fontFamily = CartaBodyFont),
        labelLarge = base.labelLarge.copy(fontFamily = CartaBodyFont),
        labelMedium = base.labelMedium.copy(fontFamily = CartaBodyFont),
        labelSmall = base.labelSmall.copy(fontFamily = CartaBodyFont)
    )
}

// Set of Material typography styles to start with
val Typography = Typography(
    bodyLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.5.sp
    )
    /* Other default text styles to override
    titleLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = 0.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.5.sp
    )
    */
)
