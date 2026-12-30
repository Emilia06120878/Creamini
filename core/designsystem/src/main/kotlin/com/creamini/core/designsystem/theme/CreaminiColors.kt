package com.creamini.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.creamini.core.model.CardColorKey
import com.creamini.core.model.DayThemePreference
import com.creamini.core.model.HighlightColorKey
import com.creamini.core.model.ThemeMode
import java.util.Locale

/** Concrete theme after applying system-follow and day-theme preferences. */
enum class ResolvedTheme {
    LIGHT,
    CREAM,
    DARK
}

/** Accent strip and card container tint pair for a [CardColorKey]. */
@Immutable
data class CardMarkerColors(
    val strip: Color,
    val tint: Color
)

/**
 * Adaptive highlight & accent palette for a [HighlightColorKey] tuned per [ResolvedTheme].
 * Ensures comfortable readability for text highlight pills, quote highlights, and optional
 * full-app primary accent override (never illegible white-on-yellow).
 */
@Immutable
data class HighlightColorPalette(
    val key: HighlightColorKey,
    val swatch: Color,
    val softBg: Color,
    val border: Color,
    val ink: Color,
    val accentPrimary: Color,
    val onAccentPrimary: Color,
    val accentContainer: Color,
    val onAccentContainer: Color,
    val cssBgRgba: String,
    val cssBorderRgba: String
)

/** Semantic tokens outside Material's ColorScheme, adapted per [ResolvedTheme]. */
@Immutable
data class CreaminiExtendedColors(
    val resolvedTheme: ResolvedTheme,
    val isDark: Boolean,
    val surfaceElevated: Color,
    val success: Color,
    val warning: Color,
    val codeSurface: Color,
    val codeBorder: Color,
    val holidayRed: Color,
    val workdayBadge: Color,
    val highlightYellow: Color,
    val highlightGreen: Color,
    val highlightBlue: Color,
    val highlightPink: Color,
    val highlightRed: Color = Color(0x6BE8766C),
    val highlightPurple: Color = Color(0x73B298E6),
    val activeHighlightKey: HighlightColorKey = HighlightColorKey.YELLOW,
    val activeHighlight: HighlightColorPalette = resolveHighlightPalette(HighlightColorKey.YELLOW, ResolvedTheme.CREAM)
) {
    fun highlightPalette(key: HighlightColorKey): HighlightColorPalette =
        resolveHighlightPalette(key, resolvedTheme)

    fun cardColors(key: CardColorKey): CardMarkerColors = when (resolvedTheme) {
        ResolvedTheme.CREAM -> when (key) {
            CardColorKey.DEFAULT -> CardMarkerColors(strip = Color(0xFFE8DCBA), tint = Color(0xFFFFFDF5))
            CardColorKey.AMBER -> CardMarkerColors(strip = Color(0xFFD69E3C), tint = Color(0xFFFBF0D2))
            CardColorKey.CORAL -> CardMarkerColors(strip = Color(0xFFD97962), tint = Color(0xFFFBE5DC))
            CardColorKey.SAGE -> CardMarkerColors(strip = Color(0xFF7FA47B), tint = Color(0xFFE8F1E4))
            CardColorKey.SLATE_BLUE -> CardMarkerColors(strip = Color(0xFF6E93B8), tint = Color(0xFFE4EEF7))
            CardColorKey.LAVENDER -> CardMarkerColors(strip = Color(0xFF9B86BD), tint = Color(0xFFF0EAF7))
            CardColorKey.WARM_STONE -> CardMarkerColors(strip = Color(0xFFA69585), tint = Color(0xFFF2ECE4))
        }

        ResolvedTheme.LIGHT -> when (key) {
            CardColorKey.DEFAULT -> CardMarkerColors(strip = Color(0xFFE4E7EC), tint = Color(0xFFFFFFFF))
            CardColorKey.AMBER -> CardMarkerColors(strip = Color(0xFFD99B26), tint = Color(0xFFFEF5DF))
            CardColorKey.CORAL -> CardMarkerColors(strip = Color(0xFFE06C57), tint = Color(0xFFFDECE8))
            CardColorKey.SAGE -> CardMarkerColors(strip = Color(0xFF6B9E6F), tint = Color(0xFFEAF5EC))
            CardColorKey.SLATE_BLUE -> CardMarkerColors(strip = Color(0xFF5B87B0), tint = Color(0xFFE8F1FA))
            CardColorKey.LAVENDER -> CardMarkerColors(strip = Color(0xFF8E7CC3), tint = Color(0xFFF1EEFB))
            CardColorKey.WARM_STONE -> CardMarkerColors(strip = Color(0xFF9E9388), tint = Color(0xFFF5F3F0))
        }

        ResolvedTheme.DARK -> when (key) {
            CardColorKey.DEFAULT -> CardMarkerColors(strip = Color(0xFF3A3A42), tint = Color(0xFF222226))
            CardColorKey.AMBER -> CardMarkerColors(strip = Color(0xFFC48F3D), tint = Color(0xFF2E271B))
            CardColorKey.CORAL -> CardMarkerColors(strip = Color(0xFFD16B5B), tint = Color(0xFF332220))
            CardColorKey.SAGE -> CardMarkerColors(strip = Color(0xFF6FA37C), tint = Color(0xFF202C23))
            CardColorKey.SLATE_BLUE -> CardMarkerColors(strip = Color(0xFF6E97C4), tint = Color(0xFF1F2A38))
            CardColorKey.LAVENDER -> CardMarkerColors(strip = Color(0xFF9D8CCB), tint = Color(0xFF292438))
            CardColorKey.WARM_STONE -> CardMarkerColors(strip = Color(0xFF9C8F82), tint = Color(0xFF2A2724))
        }
    }
}

/**
 * Resolves a contrast-safe [HighlightColorPalette] for any of the 6 highlight colors across
 * Cream, Light, and Dark themes.
 */
fun resolveHighlightPalette(
    key: HighlightColorKey,
    resolved: ResolvedTheme
): HighlightColorPalette {
    val isDark = resolved == ResolvedTheme.DARK
    return when (key) {
        HighlightColorKey.YELLOW -> if (isDark) {
            HighlightColorPalette(
                key = key,
                swatch = Color(0xFFEAB308),
                softBg = Color(0x4DEAB308),
                border = Color(0xFFDCA624),
                ink = Color(0xFFFDE073),
                accentPrimary = Color(0xFFE5B44A),
                onAccentPrimary = Color(0xFF221806),
                accentContainer = Color(0xFF3D3116),
                onAccentContainer = Color(0xFFFCE29E),
                cssBgRgba = "rgba(234, 179, 8, 0.28)",
                cssBorderRgba = "rgba(234, 179, 8, 0.65)"
            )
        } else {
            HighlightColorPalette(
                key = key,
                swatch = Color(0xFFF2C138),
                softBg = Color(0x73F6D365),
                border = Color(0xFFD49A1A),
                ink = Color(0xFF7D5200),
                accentPrimary = Color(0xFFB57800),
                onAccentPrimary = Color(0xFFFFFDF7),
                accentContainer = Color(0xFFFAE8B2),
                onAccentContainer = Color(0xFF4B3000),
                cssBgRgba = "rgba(246, 211, 101, 0.48)",
                cssBorderRgba = "rgba(212, 154, 26, 0.68)"
            )
        }

        HighlightColorKey.PINK -> if (isDark) {
            HighlightColorPalette(
                key = key,
                swatch = Color(0xFFF472B6),
                softBg = Color(0x4AEC4899),
                border = Color(0xFFE86CA8),
                ink = Color(0xFFFBB6CE),
                accentPrimary = Color(0xFFEC72B0),
                onAccentPrimary = Color(0xFF2A0919),
                accentContainer = Color(0xFF421F32),
                onAccentContainer = Color(0xFFFCD0E5),
                cssBgRgba = "rgba(236, 72, 153, 0.28)",
                cssBorderRgba = "rgba(244, 114, 182, 0.65)"
            )
        } else {
            HighlightColorPalette(
                key = key,
                swatch = Color(0xFFE87EA8),
                softBg = Color(0x66F6A6C7),
                border = Color(0xFFD65B8E),
                ink = Color(0xFF8C2855),
                accentPrimary = Color(0xFFC24378),
                onAccentPrimary = Color(0xFFFFFFFF),
                accentContainer = Color(0xFFFBE1EC),
                onAccentContainer = Color(0xFF591433),
                cssBgRgba = "rgba(246, 166, 199, 0.46)",
                cssBorderRgba = "rgba(214, 91, 142, 0.62)"
            )
        }

        HighlightColorKey.RED -> if (isDark) {
            HighlightColorPalette(
                key = key,
                swatch = Color(0xFFEF6461),
                softBg = Color(0x4AEF4444),
                border = Color(0xFFE85D5A),
                ink = Color(0xFFFCA5A5),
                accentPrimary = Color(0xFFF06B63),
                onAccentPrimary = Color(0xFF2F0806),
                accentContainer = Color(0xFF461E1C),
                onAccentContainer = Color(0xFFFCCBC7),
                cssBgRgba = "rgba(239, 68, 68, 0.27)",
                cssBorderRgba = "rgba(248, 113, 113, 0.65)"
            )
        } else {
            HighlightColorPalette(
                key = key,
                swatch = Color(0xFFDF5A4F),
                softBg = Color(0x5CEB847B),
                border = Color(0xFFC9443A),
                ink = Color(0xFF8B221B),
                accentPrimary = Color(0xFFC23B31),
                onAccentPrimary = Color(0xFFFFFFFF),
                accentContainer = Color(0xFFFBE0DD),
                onAccentContainer = Color(0xFF5A140F),
                cssBgRgba = "rgba(235, 132, 123, 0.40)",
                cssBorderRgba = "rgba(201, 68, 58, 0.62)"
            )
        }

        HighlightColorKey.GREEN -> if (isDark) {
            HighlightColorPalette(
                key = key,
                swatch = Color(0xFF4ADE80),
                softBg = Color(0x4522C55E),
                border = Color(0xFF42B872),
                ink = Color(0xFF9AE6B4),
                accentPrimary = Color(0xFF5AC984),
                onAccentPrimary = Color(0xFF072514),
                accentContainer = Color(0xFF1A3826),
                onAccentContainer = Color(0xFFBDF0CE),
                cssBgRgba = "rgba(34, 197, 94, 0.26)",
                cssBorderRgba = "rgba(74, 222, 128, 0.62)"
            )
        } else {
            HighlightColorPalette(
                key = key,
                swatch = Color(0xFF52A86E),
                softBg = Color(0x668ED9A4),
                border = Color(0xFF3E8E58),
                ink = Color(0xFF1F5D35),
                accentPrimary = Color(0xFF2F7D4A),
                onAccentPrimary = Color(0xFFFFFFFF),
                accentContainer = Color(0xFFDDF3E4),
                onAccentContainer = Color(0xFF123E22),
                cssBgRgba = "rgba(142, 217, 164, 0.44)",
                cssBorderRgba = "rgba(62, 142, 88, 0.62)"
            )
        }

        HighlightColorKey.BLUE -> if (isDark) {
            HighlightColorPalette(
                key = key,
                swatch = Color(0xFF60A5FA),
                softBg = Color(0x473B82F6),
                border = Color(0xFF5A9AE8),
                ink = Color(0xFFBAE0FD),
                accentPrimary = Color(0xFF6BA6EE),
                onAccentPrimary = Color(0xFF0A1D36),
                accentContainer = Color(0xFF1C2E45),
                onAccentContainer = Color(0xFFC8E2FC),
                cssBgRgba = "rgba(59, 130, 246, 0.28)",
                cssBorderRgba = "rgba(96, 165, 250, 0.65)"
            )
        } else {
            HighlightColorPalette(
                key = key,
                swatch = Color(0xFF4B89D6),
                softBg = Color(0x6692C0F4),
                border = Color(0xFF3A73BA),
                ink = Color(0xFF1D4B86),
                accentPrimary = Color(0xFF2E68B0),
                onAccentPrimary = Color(0xFFFFFFFF),
                accentContainer = Color(0xFFDBEAFD),
                onAccentContainer = Color(0xFF11315A),
                cssBgRgba = "rgba(146, 192, 244, 0.45)",
                cssBorderRgba = "rgba(58, 115, 186, 0.62)"
            )
        }

        HighlightColorKey.PURPLE -> if (isDark) {
            HighlightColorPalette(
                key = key,
                swatch = Color(0xFFA78BFA),
                softBg = Color(0x4A8B5CF6),
                border = Color(0xFF9C7EE8),
                ink = Color(0xFFDDD6FE),
                accentPrimary = Color(0xFFA78BF0),
                onAccentPrimary = Color(0xFF1D1038),
                accentContainer = Color(0xFF2E224A),
                onAccentContainer = Color(0xFFE0D7FC),
                cssBgRgba = "rgba(139, 92, 246, 0.28)",
                cssBorderRgba = "rgba(167, 139, 250, 0.65)"
            )
        } else {
            HighlightColorPalette(
                key = key,
                swatch = Color(0xFF8B6FD1),
                softBg = Color(0x66BCA6F2),
                border = Color(0xFF7256BA),
                ink = Color(0xFF4C338C),
                accentPrimary = Color(0xFF6B4EB3),
                onAccentPrimary = Color(0xFFFFFFFF),
                accentContainer = Color(0xFFEAE2FA),
                onAccentContainer = Color(0xFF2D1B5E),
                cssBgRgba = "rgba(188, 166, 242, 0.45)",
                cssBorderRgba = "rgba(114, 86, 186, 0.62)"
            )
        }
    }
}

/**
 * Optionally applies the user's chosen highlight color as the Material3 primary accent while
 * preserving the base Cream / Light / Dark canvas and readable contrast ratios.
 */
fun applyHighlightAccent(
    base: ColorScheme,
    resolved: ResolvedTheme,
    highlightKey: HighlightColorKey,
    applyAsAppAccent: Boolean
): ColorScheme {
    if (!applyAsAppAccent) return base
    val hl = resolveHighlightPalette(highlightKey, resolved)
    return base.copy(
        primary = hl.accentPrimary,
        onPrimary = hl.onAccentPrimary,
        primaryContainer = hl.accentContainer,
        onPrimaryContainer = hl.onAccentContainer,
        surfaceTint = hl.accentPrimary
    )
}

val CreamColorScheme: ColorScheme = lightColorScheme(
    primary = Color(0xFFB8791E),
    onPrimary = Color(0xFFFFFDF7),
    primaryContainer = Color(0xFFF3DFA8),
    onPrimaryContainer = Color(0xFF4D3208),
    inversePrimary = Color(0xFFF3DFA8),
    secondary = Color(0xFF8C6A43),
    onSecondary = Color(0xFFFFFDF7),
    secondaryContainer = Color(0xFFEFE2C2),
    onSecondaryContainer = Color(0xFF4A3720),
    tertiary = Color(0xFF6F7D4C),
    onTertiary = Color(0xFFFFFDF7),
    tertiaryContainer = Color(0xFFECE8D5),
    onTertiaryContainer = Color(0xFF2E331A),
    background = Color(0xFFFDF6DF),
    onBackground = Color(0xFF3A2E21),
    surface = Color(0xFFFFFBEF),
    onSurface = Color(0xFF3A2E21),
    surfaceVariant = Color(0xFFF5E9C6),
    onSurfaceVariant = Color(0xFF7A6A56),
    surfaceTint = Color(0xFFB8791E),
    inverseSurface = Color(0xFF3A2E21),
    inverseOnSurface = Color(0xFFFFFBEF),
    error = Color(0xFFC44536),
    onError = Color(0xFFFFFDF7),
    errorContainer = Color(0xFFFADBD6),
    onErrorContainer = Color(0xFF5C1610),
    outline = Color(0xFFB8A88A),
    outlineVariant = Color(0xFFE8DCBA),
    scrim = Color(0x66000000),
    surfaceBright = Color(0xFFFFFBEF),
    surfaceContainer = Color(0xFFFAF1D6),
    surfaceContainerHigh = Color(0xFFF5E9C6),
    surfaceContainerHighest = Color(0xFFEFE2C2),
    surfaceContainerLow = Color(0xFFFFFBEF),
    surfaceContainerLowest = Color(0xFFFFFDF5),
    surfaceDim = Color(0xFFEFE2C2)
)

val LightColorScheme: ColorScheme = lightColorScheme(
    primary = Color(0xFF4A6FA5),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDCE6F5),
    onPrimaryContainer = Color(0xFF1D3557),
    inversePrimary = Color(0xFFA8C4EA),
    secondary = Color(0xFF64748B),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE2E8F0),
    onSecondaryContainer = Color(0xFF1E293B),
    tertiary = Color(0xFF5B7C99),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFE0ECF5),
    onTertiaryContainer = Color(0xFF162E40),
    background = Color(0xFFF7F8FA),
    onBackground = Color(0xFF181C24),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF181C24),
    surfaceVariant = Color(0xFFEEF0F4),
    onSurfaceVariant = Color(0xFF667085),
    surfaceTint = Color(0xFF4A6FA5),
    inverseSurface = Color(0xFF181C24),
    inverseOnSurface = Color(0xFFF7F8FA),
    error = Color(0xFFD92D20),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFEE4E2),
    onErrorContainer = Color(0xFF7A271A),
    outline = Color(0xFFB6BECB),
    outlineVariant = Color(0xFFE4E7EC),
    scrim = Color(0x66000000),
    surfaceBright = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFF7F8FA),
    surfaceContainerHigh = Color(0xFFF2F4F7),
    surfaceContainerHighest = Color(0xFFEEF0F4),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFE4E7EC)
)

val DarkColorScheme: ColorScheme = darkColorScheme(
    primary = Color(0xFFD9A75A),
    onPrimary = Color(0xFF1F170B),
    primaryContainer = Color(0xFF3A2F1D),
    onPrimaryContainer = Color(0xFFF5D89E),
    inversePrimary = Color(0xFFB8791E),
    secondary = Color(0xFF94A3B8),
    onSecondary = Color(0xFF0F172A),
    secondaryContainer = Color(0xFF28303D),
    onSecondaryContainer = Color(0xFFCBD5E1),
    tertiary = Color(0xFF7EA8BE),
    onTertiary = Color(0xFF10222B),
    tertiaryContainer = Color(0xFF1E303B),
    onTertiaryContainer = Color(0xFFC6E2F0),
    background = Color(0xFF121214),
    onBackground = Color(0xFFECEEF2),
    surface = Color(0xFF1C1C1F),
    onSurface = Color(0xFFECEEF2),
    surfaceVariant = Color(0xFF26262B),
    onSurfaceVariant = Color(0xFF9A9FA8),
    surfaceTint = Color(0xFFD9A75A),
    inverseSurface = Color(0xFFECEEF2),
    inverseOnSurface = Color(0xFF1C1C1F),
    error = Color(0xFFF06459),
    onError = Color(0xFF3B0A06),
    errorContainer = Color(0xFF4A1F1C),
    onErrorContainer = Color(0xFFF9C5C0),
    outline = Color(0xFF474750),
    outlineVariant = Color(0xFF2F2F36),
    scrim = Color(0x99000000),
    surfaceBright = Color(0xFF2B2B31),
    surfaceContainer = Color(0xFF1C1C1F),
    surfaceContainerHigh = Color(0xFF222226),
    surfaceContainerHighest = Color(0xFF26262B),
    surfaceContainerLow = Color(0xFF18181B),
    surfaceContainerLowest = Color(0xFF121214),
    surfaceDim = Color(0xFF121214)
)

val CreamExtendedColors: CreaminiExtendedColors = CreaminiExtendedColors(
    resolvedTheme = ResolvedTheme.CREAM,
    isDark = false,
    surfaceElevated = Color(0xFFFFFDF5),
    success = Color(0xFF4F8A5B),
    warning = Color(0xFFC8821B),
    codeSurface = Color(0xFFF6ECCE),
    codeBorder = Color(0xFFE5D6AE),
    holidayRed = Color(0xFFC44536),
    workdayBadge = Color(0xFF5C7893),
    highlightYellow = Color(0x8CF5D061),
    highlightGreen = Color(0x7386CF98),
    highlightBlue = Color(0x7384B6E8),
    highlightPink = Color(0x7AEB9CA8),
    highlightRed = Color(0x66EB847B),
    highlightPurple = Color(0x73BCA6F2),
    activeHighlightKey = HighlightColorKey.YELLOW,
    activeHighlight = resolveHighlightPalette(HighlightColorKey.YELLOW, ResolvedTheme.CREAM)
)

val LightExtendedColors: CreaminiExtendedColors = CreaminiExtendedColors(
    resolvedTheme = ResolvedTheme.LIGHT,
    isDark = false,
    surfaceElevated = Color(0xFFFFFFFF),
    success = Color(0xFF12B76A),
    warning = Color(0xFFD97706),
    codeSurface = Color(0xFFF2F4F8),
    codeBorder = Color(0xFFE0E5EE),
    holidayRed = Color(0xFFD92D20),
    workdayBadge = Color(0xFF64748B),
    highlightYellow = Color(0x8CFDE047),
    highlightGreen = Color(0x7386EFAC),
    highlightBlue = Color(0x7393C5FD),
    highlightPink = Color(0x7AF9A8C9),
    highlightRed = Color(0x66F58B84),
    highlightPurple = Color(0x73C4B5FD),
    activeHighlightKey = HighlightColorKey.YELLOW,
    activeHighlight = resolveHighlightPalette(HighlightColorKey.YELLOW, ResolvedTheme.LIGHT)
)

val DarkExtendedColors: CreaminiExtendedColors = CreaminiExtendedColors(
    resolvedTheme = ResolvedTheme.DARK,
    isDark = true,
    surfaceElevated = Color(0xFF222226),
    success = Color(0xFF52C480),
    warning = Color(0xFFE6A23C),
    codeSurface = Color(0xFF1A1A1E),
    codeBorder = Color(0xFF2F2F36),
    holidayRed = Color(0xFFF06459),
    workdayBadge = Color(0xFF94A3B8),
    highlightYellow = Color(0x52EAB308),
    highlightGreen = Color(0x4A22C55E),
    highlightBlue = Color(0x523B82F6),
    highlightPink = Color(0x52EC4899),
    highlightRed = Color(0x4AEF4444),
    highlightPurple = Color(0x4E8B5CF6),
    activeHighlightKey = HighlightColorKey.YELLOW,
    activeHighlight = resolveHighlightPalette(HighlightColorKey.YELLOW, ResolvedTheme.DARK)
)

/**
 * Resolves the effective theme: explicit modes win; [ThemeMode.SYSTEM] uses Dark when
 * [systemDark] is true, otherwise falls back to [dayThemePreference].
 */
fun resolveTheme(
    themeMode: ThemeMode,
    dayThemePreference: DayThemePreference,
    systemDark: Boolean
): ResolvedTheme = when (themeMode) {
    ThemeMode.LIGHT -> ResolvedTheme.LIGHT
    ThemeMode.CREAM -> ResolvedTheme.CREAM
    ThemeMode.DARK -> ResolvedTheme.DARK
    ThemeMode.SYSTEM -> if (systemDark) {
        ResolvedTheme.DARK
    } else {
        when (dayThemePreference) {
            DayThemePreference.LIGHT -> ResolvedTheme.LIGHT
            DayThemePreference.CREAM -> ResolvedTheme.CREAM
        }
    }
}

/** Pure sRGB ARGB hex extraction (no android.graphics dependency; unit-test safe). */
internal fun Color.toCssHex(): String {
    val argb = (value shr 32).toInt()
    return String.format(Locale.US, "#%06X", argb and 0xFFFFFF)
}

private fun formatCssNumber(value: Float): String {
    if (!value.isFinite()) return "0"
    return if (value % 1f == 0f) {
        value.toInt().toString()
    } else {
        String.format(Locale.US, "%.2f", value).trimEnd('0').trimEnd('.')
    }
}

/**
 * Builds the CSS custom properties consumed by `md_renderer/renderer.js` and `styles.css`.
 * Returns hex strings, rgba highlight tokens, `"<n>px"` font size, unitless line-height, and Boolean `isDark`.
 */
fun toCssThemeVariables(
    resolved: ResolvedTheme,
    bodyFontSizeSp: Float = 16f,
    lineHeightMultiplier: Float = 1.6f,
    highlightColorKey: HighlightColorKey = HighlightColorKey.YELLOW,
    applyHighlightAsAppAccent: Boolean = false
): Map<String, Any> {
    val baseScheme = when (resolved) {
        ResolvedTheme.CREAM -> CreamColorScheme
        ResolvedTheme.LIGHT -> LightColorScheme
        ResolvedTheme.DARK -> DarkColorScheme
    }
    val scheme = applyHighlightAccent(baseScheme, resolved, highlightColorKey, applyHighlightAsAppAccent)
    val ext = when (resolved) {
        ResolvedTheme.CREAM -> CreamExtendedColors
        ResolvedTheme.LIGHT -> LightExtendedColors
        ResolvedTheme.DARK -> DarkExtendedColors
    }
    val activeHl = resolveHighlightPalette(highlightColorKey, resolved)
    val hlYellow = resolveHighlightPalette(HighlightColorKey.YELLOW, resolved)
    val hlPink = resolveHighlightPalette(HighlightColorKey.PINK, resolved)
    val hlRed = resolveHighlightPalette(HighlightColorKey.RED, resolved)
    val hlGreen = resolveHighlightPalette(HighlightColorKey.GREEN, resolved)
    val hlBlue = resolveHighlightPalette(HighlightColorKey.BLUE, resolved)
    val hlPurple = resolveHighlightPalette(HighlightColorKey.PURPLE, resolved)
    return mapOf(
        "--bg" to scheme.background.toCssHex(),
        "--surface" to scheme.surface.toCssHex(),
        "--surface-variant" to scheme.surfaceVariant.toCssHex(),
        "--border" to scheme.outlineVariant.toCssHex(),
        "--text" to scheme.onBackground.toCssHex(),
        "--text-muted" to scheme.onSurfaceVariant.toCssHex(),
        "--primary" to scheme.primary.toCssHex(),
        "--primary-container" to scheme.primaryContainer.toCssHex(),
        "--code-bg" to ext.codeSurface.toCssHex(),
        "--code-border" to ext.codeBorder.toCssHex(),
        "--user-hl-bg" to activeHl.cssBgRgba,
        "--user-hl-border" to activeHl.cssBorderRgba,
        "--user-hl-ink" to activeHl.ink.toCssHex(),
        "--hl-yellow" to hlYellow.cssBgRgba,
        "--hl-pink" to hlPink.cssBgRgba,
        "--hl-red" to hlRed.cssBgRgba,
        "--hl-green" to hlGreen.cssBgRgba,
        "--hl-blue" to hlBlue.cssBgRgba,
        "--hl-purple" to hlPurple.cssBgRgba,
        "--font-size" to "${formatCssNumber(bodyFontSizeSp)}px",
        "--line-height" to formatCssNumber(lineHeightMultiplier),
        "isDark" to ext.isDark
    )
}
