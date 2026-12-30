package com.creamini.core.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.unit.sp
import com.creamini.core.model.FontPreset

/**
 * Builds a Material3 [Typography] scaled to [bodyFontSizeSp] and [lineHeightMultiplier],
 * resolving the requested [FontPreset] font family safely.
 */
fun buildCreaminiTypography(
    fontPreset: FontPreset,
    customFontFilePath: String?,
    bodyFontSizeSp: Float,
    lineHeightMultiplier: Float
): Typography {
    val fontFamily = resolveFontFamily(fontPreset, customFontFilePath)
    val base = Typography()

    val scale = (bodyFontSizeSp / 16f).takeIf { it.isFinite() && it > 0f } ?: 1f
    val safeLineHeight = lineHeightMultiplier.takeIf { it.isFinite() && it >= 1f } ?: 1.6f
    val headingLineHeight = safeLineHeight.coerceIn(1.15f, 1.4f)

    fun scaled(style: TextStyle, lineHeightFactor: Float): TextStyle {
        val baseSp = if (style.fontSize.isSpecified) style.fontSize.value else 14f
        val fontSize = (baseSp * scale).sp
        return style.copy(
            fontFamily = fontFamily,
            fontSize = fontSize,
            lineHeight = (fontSize.value * lineHeightFactor).sp
        )
    }

    return base.copy(
        displayLarge = scaled(base.displayLarge, headingLineHeight),
        displayMedium = scaled(base.displayMedium, headingLineHeight),
        displaySmall = scaled(base.displaySmall, headingLineHeight),
        headlineLarge = scaled(base.headlineLarge, headingLineHeight),
        headlineMedium = scaled(base.headlineMedium, headingLineHeight),
        headlineSmall = scaled(base.headlineSmall, headingLineHeight),
        titleLarge = scaled(base.titleLarge, headingLineHeight),
        titleMedium = scaled(base.titleMedium, safeLineHeight),
        titleSmall = scaled(base.titleSmall, safeLineHeight),
        bodyLarge = scaled(base.bodyLarge, safeLineHeight),
        bodyMedium = scaled(base.bodyMedium, safeLineHeight),
        bodySmall = scaled(base.bodySmall, safeLineHeight),
        labelLarge = scaled(base.labelLarge, safeLineHeight),
        labelMedium = scaled(base.labelMedium, safeLineHeight),
        labelSmall = scaled(base.labelSmall, safeLineHeight)
    )
}

private fun resolveFontFamily(
    fontPreset: FontPreset,
    customFontFilePath: String?
): FontFamily = when (fontPreset) {
    FontPreset.SYSTEM_SANS -> FontFamily.SansSerif
    FontPreset.SYSTEM_SERIF -> FontFamily.Serif
    FontPreset.BUNDLED_LITERARY -> FontFamily.Serif
    FontPreset.CUSTOM -> loadCustomFontFamily(customFontFilePath) ?: FontFamily.Serif
}

private fun loadCustomFontFamily(path: String?): FontFamily? {
    if (path.isNullOrBlank()) return null
    return runCatching {
        val nativeTypeface = android.graphics.Typeface.createFromFile(path)
        FontFamily(nativeTypeface)
    }.getOrNull()
}
