package com.creamini.core.designsystem.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import com.creamini.core.designsystem.i18n.CreaminiStrings
import com.creamini.core.designsystem.i18n.LocalCreaminiStrings
import com.creamini.core.designsystem.i18n.resolveIsEnglish
import com.creamini.core.model.AppLanguage
import com.creamini.core.model.DayThemePreference
import com.creamini.core.model.FontPreset
import com.creamini.core.model.HighlightColorKey
import com.creamini.core.model.ThemeMode
import java.util.Locale

val CreaminiCardShape = RoundedCornerShape(16.dp)
val CreaminiInputShape = RoundedCornerShape(12.dp)
val CreaminiPillShape = RoundedCornerShape(12.dp)
val CreaminiSheetShape = RoundedCornerShape(24.dp)

/**
 * Material3 shape slots tuned for Creamini:
 * - 12dp extra-small / small (inputs, chips, compact controls)
 * - 16dp medium (cards)
 * - 24dp large / extra-large (bottom sheets, dialogs)
 */
val CreaminiShapes: Shapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

val LocalCreaminiColors: ProvidableCompositionLocal<CreaminiExtendedColors> =
    staticCompositionLocalOf { CreamExtendedColors }

object CreaminiThemeTokens {
    val colors: CreaminiExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalCreaminiColors.current

    val strings: CreaminiStrings
        @Composable
        @ReadOnlyComposable
        get() = LocalCreaminiStrings.current

    val isEnglish: Boolean
        @Composable
        @ReadOnlyComposable
        get() = LocalCreaminiStrings.current.isEn
}

@Composable
private fun rememberAnimatedColor(target: Color) =
    animateColorAsState(targetValue = target, animationSpec = tween(durationMillis = 240))

@Composable
fun CreaminiTheme(
    themeMode: ThemeMode = ThemeMode.CREAM,
    dayThemePreference: DayThemePreference = DayThemePreference.CREAM,
    highlightColorKey: HighlightColorKey = HighlightColorKey.YELLOW,
    applyHighlightAsAppAccent: Boolean = false,
    language: AppLanguage = AppLanguage.SYSTEM,
    fontPreset: FontPreset = FontPreset.SYSTEM_SANS,
    customFontFilePath: String? = null,
    bodyFontSizeSp: Float = 16f,
    lineHeightMultiplier: Float = 1.6f,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val resolved = resolveTheme(
        themeMode = themeMode,
        dayThemePreference = dayThemePreference,
        systemDark = systemDark
    )

    val baseScheme = when (resolved) {
        ResolvedTheme.CREAM -> CreamColorScheme
        ResolvedTheme.LIGHT -> LightColorScheme
        ResolvedTheme.DARK -> DarkColorScheme
    }
    val targetScheme = applyHighlightAccent(
        base = baseScheme,
        resolved = resolved,
        highlightKey = highlightColorKey,
        applyAsAppAccent = applyHighlightAsAppAccent
    )
    val activeHighlight = resolveHighlightPalette(highlightColorKey, resolved)
    val baseExt = when (resolved) {
        ResolvedTheme.CREAM -> CreamExtendedColors
        ResolvedTheme.LIGHT -> LightExtendedColors
        ResolvedTheme.DARK -> DarkExtendedColors
    }
    val targetExt = baseExt.copy(
        activeHighlightKey = highlightColorKey,
        activeHighlight = activeHighlight
    )

    val primary by rememberAnimatedColor(targetScheme.primary)
    val onPrimary by rememberAnimatedColor(targetScheme.onPrimary)
    val primaryContainer by rememberAnimatedColor(targetScheme.primaryContainer)
    val onPrimaryContainer by rememberAnimatedColor(targetScheme.onPrimaryContainer)
    val secondary by rememberAnimatedColor(targetScheme.secondary)
    val onSecondary by rememberAnimatedColor(targetScheme.onSecondary)
    val secondaryContainer by rememberAnimatedColor(targetScheme.secondaryContainer)
    val onSecondaryContainer by rememberAnimatedColor(targetScheme.onSecondaryContainer)
    val background by rememberAnimatedColor(targetScheme.background)
    val onBackground by rememberAnimatedColor(targetScheme.onBackground)
    val surface by rememberAnimatedColor(targetScheme.surface)
    val onSurface by rememberAnimatedColor(targetScheme.onSurface)
    val surfaceVariant by rememberAnimatedColor(targetScheme.surfaceVariant)
    val onSurfaceVariant by rememberAnimatedColor(targetScheme.onSurfaceVariant)
    val error by rememberAnimatedColor(targetScheme.error)
    val outline by rememberAnimatedColor(targetScheme.outline)
    val outlineVariant by rememberAnimatedColor(targetScheme.outlineVariant)
    val surfaceContainer by rememberAnimatedColor(targetScheme.surfaceContainer)
    val surfaceContainerHigh by rememberAnimatedColor(targetScheme.surfaceContainerHigh)

    val animatedScheme = targetScheme.copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = secondary,
        onSecondary = onSecondary,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        background = background,
        onBackground = onBackground,
        surface = surface,
        onSurface = onSurface,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = onSurfaceVariant,
        error = error,
        outline = outline,
        outlineVariant = outlineVariant,
        surfaceContainer = surfaceContainer,
        surfaceContainerHigh = surfaceContainerHigh,
        surfaceTint = primary
    )

    val elevatedSurface by rememberAnimatedColor(targetExt.surfaceElevated)
    val codeSurface by rememberAnimatedColor(targetExt.codeSurface)
    val codeBorder by rememberAnimatedColor(targetExt.codeBorder)
    val animatedHlSoftBg by rememberAnimatedColor(activeHighlight.softBg)
    val animatedHlBorder by rememberAnimatedColor(activeHighlight.border)
    val animatedHlInk by rememberAnimatedColor(activeHighlight.ink)
    val animatedHlSolidBg by rememberAnimatedColor(activeHighlight.solidBg)
    val animatedHlQuoteInk by rememberAnimatedColor(activeHighlight.quoteInk)
    val animatedExt = targetExt.copy(
        surfaceElevated = elevatedSurface,
        codeSurface = codeSurface,
        codeBorder = codeBorder,
        activeHighlight = activeHighlight.copy(
            softBg = animatedHlSoftBg,
            border = animatedHlBorder,
            ink = animatedHlInk,
            solidBg = animatedHlSolidBg,
            quoteInk = animatedHlQuoteInk
        )
    )

    val typography = remember(fontPreset, customFontFilePath, bodyFontSizeSp, lineHeightMultiplier) {
        buildCreaminiTypography(
            fontPreset = fontPreset,
            customFontFilePath = customFontFilePath,
            bodyFontSizeSp = bodyFontSizeSp,
            lineHeightMultiplier = lineHeightMultiplier
        )
    }

    val config = LocalConfiguration.current
    val systemLangCode = remember(config) {
        config.locales.takeIf { !it.isEmpty }?.get(0)?.language ?: Locale.getDefault().language
    }
    val strings = remember(language, systemLangCode) {
        CreaminiStrings(isEn = resolveIsEnglish(language, systemLangCode))
    }

    CompositionLocalProvider(
        LocalCreaminiColors provides animatedExt,
        LocalCreaminiStrings provides strings
    ) {
        MaterialTheme(
            colorScheme = animatedScheme,
            typography = typography,
            shapes = CreaminiShapes,
            content = content
        )
    }
}
