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
    val quoteHighlight = resolveHighlightPalette(highlightColorKey, resolved)
    val activeUiHighlight = resolveEffectiveUiHighlight(
        highlightKey = highlightColorKey,
        resolved = resolved,
        applyHighlightAsAppAccent = applyHighlightAsAppAccent
    )
    val baseExt = when (resolved) {
        ResolvedTheme.CREAM -> CreamExtendedColors
        ResolvedTheme.LIGHT -> LightExtendedColors
        ResolvedTheme.DARK -> DarkExtendedColors
    }
    val targetExt = baseExt.copy(
        activeHighlightKey = highlightColorKey,
        activeHighlight = activeUiHighlight,
        quoteHighlight = quoteHighlight,
        isHighlightSyncedToAppAccent = applyHighlightAsAppAccent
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

    val animatedUiSwatch by rememberAnimatedColor(activeUiHighlight.swatch)
    val animatedUiSoftBg by rememberAnimatedColor(activeUiHighlight.softBg)
    val animatedUiBorder by rememberAnimatedColor(activeUiHighlight.border)
    val animatedUiInk by rememberAnimatedColor(activeUiHighlight.ink)
    val animatedUiAccentPrimary by rememberAnimatedColor(activeUiHighlight.accentPrimary)
    val animatedUiOnAccentPrimary by rememberAnimatedColor(activeUiHighlight.onAccentPrimary)
    val animatedUiAccentContainer by rememberAnimatedColor(activeUiHighlight.accentContainer)
    val animatedUiOnAccentContainer by rememberAnimatedColor(activeUiHighlight.onAccentContainer)
    val animatedUiSolidBg by rememberAnimatedColor(activeUiHighlight.solidBg)

    val animatedQuoteSwatch by rememberAnimatedColor(quoteHighlight.swatch)
    val animatedQuoteSoftBg by rememberAnimatedColor(quoteHighlight.softBg)
    val animatedQuoteBorder by rememberAnimatedColor(quoteHighlight.border)
    val animatedQuoteInk by rememberAnimatedColor(quoteHighlight.ink)
    val animatedQuoteSolidBg by rememberAnimatedColor(quoteHighlight.solidBg)
    val animatedQuoteTextInk by rememberAnimatedColor(quoteHighlight.quoteInk)

    val animatedActiveUiHighlight = activeUiHighlight.copy(
        swatch = animatedUiSwatch,
        softBg = animatedUiSoftBg,
        border = animatedUiBorder,
        ink = animatedUiInk,
        accentPrimary = animatedUiAccentPrimary,
        onAccentPrimary = animatedUiOnAccentPrimary,
        accentContainer = animatedUiAccentContainer,
        onAccentContainer = animatedUiOnAccentContainer,
        solidBg = animatedUiSolidBg,
        quoteInk = animatedQuoteTextInk
    )
    val animatedQuoteHighlight = quoteHighlight.copy(
        swatch = animatedQuoteSwatch,
        softBg = animatedQuoteSoftBg,
        border = animatedQuoteBorder,
        ink = animatedQuoteInk,
        solidBg = animatedQuoteSolidBg,
        quoteInk = animatedQuoteTextInk
    )
    val animatedExt = targetExt.copy(
        surfaceElevated = elevatedSurface,
        codeSurface = codeSurface,
        codeBorder = codeBorder,
        activeHighlight = animatedActiveUiHighlight,
        quoteHighlight = animatedQuoteHighlight,
        isHighlightSyncedToAppAccent = applyHighlightAsAppAccent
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
