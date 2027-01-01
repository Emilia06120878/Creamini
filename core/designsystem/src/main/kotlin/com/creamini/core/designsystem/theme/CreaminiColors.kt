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
    val cssBorderRgba: String,
    /** 100% opaque pastel background for floating bubbles (never translucent). */
    val solidBg: Color = Color(0xFFFDF0BE),
    /** 100% opaque text-only ink color for Markdown quote highlights. */
    val quoteInk: Color = Color(0xFF9A6300)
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
    val activeHighlight: HighlightColorPalette = resolveThemeDefaultUiHighlight(ResolvedTheme.CREAM),
    val quoteHighlight: HighlightColorPalette = resolveHighlightPalette(HighlightColorKey.YELLOW, ResolvedTheme.CREAM),
    val isHighlightSyncedToAppAccent: Boolean = false
) {
    fun highlightPalette(key: HighlightColorKey): HighlightColorPalette =
        resolveHighlightPalette(key, resolvedTheme)

    fun cardColors(key: CardColorKey): CardMarkerColors = when (resolvedTheme) {
        ResolvedTheme.CREAM -> when (key) {
            CardColorKey.DEFAULT -> CardMarkerColors(strip = Color(0xFFEAE1D5), tint = Color(0xFFFFFEFA))
            CardColorKey.AMBER -> CardMarkerColors(strip = Color(0xFFD7A15B), tint = Color(0xFFFBF1E0))
            CardColorKey.CORAL -> CardMarkerColors(strip = Color(0xFFDE8A74), tint = Color(0xFFFBECE7))
            CardColorKey.SAGE -> CardMarkerColors(strip = Color(0xFF8BB086), tint = Color(0xFFECF3EA))
            CardColorKey.SLATE_BLUE -> CardMarkerColors(strip = Color(0xFF7D9EC4), tint = Color(0xFFEAF2FA))
            CardColorKey.LAVENDER -> CardMarkerColors(strip = Color(0xFFA793C8), tint = Color(0xFFF2EEF9))
            CardColorKey.WARM_STONE -> CardMarkerColors(strip = Color(0xFFAEA091), tint = Color(0xFFF5F0EA))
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
                cssBorderRgba = "rgba(234, 179, 8, 0.65)",
                solidBg = Color(0xFF3A3117),
                quoteInk = Color(0xFFF5CA5C)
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
                cssBorderRgba = "rgba(212, 154, 26, 0.68)",
                solidBg = Color(0xFFFDF0BE),
                quoteInk = Color(0xFF9A6300)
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
                cssBorderRgba = "rgba(244, 114, 182, 0.65)",
                solidBg = Color(0xFF3D1F30),
                quoteInk = Color(0xFFF48FB8)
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
                cssBorderRgba = "rgba(214, 91, 142, 0.62)",
                solidBg = Color(0xFFFDE2EE),
                quoteInk = Color(0xFFB83B72)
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
                cssBorderRgba = "rgba(248, 113, 113, 0.65)",
                solidBg = Color(0xFF3F1F1D),
                quoteInk = Color(0xFFF48882)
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
                cssBorderRgba = "rgba(201, 68, 58, 0.62)",
                solidBg = Color(0xFFFCE0DC),
                quoteInk = Color(0xFFBF3A30)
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
                cssBorderRgba = "rgba(74, 222, 128, 0.62)",
                solidBg = Color(0xFF1B3424),
                quoteInk = Color(0xFF7AD99E)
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
                cssBorderRgba = "rgba(62, 142, 88, 0.62)",
                solidBg = Color(0xFFDEF4E4),
                quoteInk = Color(0xFF297343)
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
                cssBorderRgba = "rgba(96, 165, 250, 0.65)",
                solidBg = Color(0xFF1C2C42),
                quoteInk = Color(0xFF83BDF8)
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
                cssBorderRgba = "rgba(58, 115, 186, 0.62)",
                solidBg = Color(0xFFDCECFD),
                quoteInk = Color(0xFF2862A8)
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
                cssBorderRgba = "rgba(167, 139, 250, 0.65)",
                solidBg = Color(0xFF2D2245),
                quoteInk = Color(0xFFC0A9FA)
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
                cssBorderRgba = "rgba(114, 86, 186, 0.62)",
                solidBg = Color(0xFFECE3FB),
                quoteInk = Color(0xFF6A4BB0)
            )
        }
    }
}

/**
 * Native, calm UI highlight & badge palette for each base [ResolvedTheme] used when
 * "Sync highlight color to all app accents" (`applyHighlightAsAppAccent`) is OFF.
 * Keeps app UI chrome anchored to the selected theme's natural caramel / slate-blue /
 * champagne-gold accent instead of leaking the quote highlight color into badges and tabs.
 */
fun resolveThemeDefaultUiHighlight(resolved: ResolvedTheme): HighlightColorPalette = when (resolved) {
    ResolvedTheme.CREAM -> HighlightColorPalette(
        key = HighlightColorKey.YELLOW,
        swatch = Color(0xFFBF7E45),
        softBg = Color(0xFFF4E2CC),
        border = Color(0xFFBF7E45),
        ink = Color(0xFF6B4118),
        accentPrimary = Color(0xFFBF7E45),
        onAccentPrimary = Color(0xFFFFFDF9),
        accentContainer = Color(0xFFF4E2CC),
        onAccentContainer = Color(0xFF4E2F12),
        cssBgRgba = "rgba(191, 126, 69, 0.18)",
        cssBorderRgba = "rgba(191, 126, 69, 0.50)",
        solidBg = Color(0xFFF7E8D4),
        quoteInk = Color(0xFF9A6300)
    )

    ResolvedTheme.LIGHT -> HighlightColorPalette(
        key = HighlightColorKey.BLUE,
        swatch = Color(0xFF4A6FA5),
        softBg = Color(0xFFDCE6F5),
        border = Color(0xFF4A6FA5),
        ink = Color(0xFF1D3557),
        accentPrimary = Color(0xFF4A6FA5),
        onAccentPrimary = Color(0xFFFFFFFF),
        accentContainer = Color(0xFFDCE6F5),
        onAccentContainer = Color(0xFF1D3557),
        cssBgRgba = "rgba(74, 111, 165, 0.16)",
        cssBorderRgba = "rgba(74, 111, 165, 0.48)",
        solidBg = Color(0xFFE3ECF9),
        quoteInk = Color(0xFF2862A8)
    )

    ResolvedTheme.DARK -> HighlightColorPalette(
        key = HighlightColorKey.YELLOW,
        swatch = Color(0xFFDFB16B),
        softBg = Color(0xFF3A2F1F),
        border = Color(0xFFDFB16B),
        ink = Color(0xFFF5D89E),
        accentPrimary = Color(0xFFDFB16B),
        onAccentPrimary = Color(0xFF1F170B),
        accentContainer = Color(0xFF3A2F1F),
        onAccentContainer = Color(0xFFF5D89E),
        cssBgRgba = "rgba(223, 177, 107, 0.22)",
        cssBorderRgba = "rgba(223, 177, 107, 0.55)",
        solidBg = Color(0xFF332A1C),
        quoteInk = Color(0xFFF5CA5C)
    )
}

/**
 * Resolves the effective UI highlight palette exposed via [CreaminiExtendedColors.activeHighlight]:
 * - When [applyHighlightAsAppAccent] is true, adopts [resolveHighlightPalette] for [highlightKey].
 * - When [applyHighlightAsAppAccent] is false, uses the theme's native calm UI accent
 *   ([resolveThemeDefaultUiHighlight]) while preserving [quoteInk] from [highlightKey] so quote
 *   previews always reflect the user's quote highlight color.
 */
fun resolveEffectiveUiHighlight(
    highlightKey: HighlightColorKey,
    resolved: ResolvedTheme,
    applyHighlightAsAppAccent: Boolean
): HighlightColorPalette {
    val quotePalette = resolveHighlightPalette(highlightKey, resolved)
    return if (applyHighlightAsAppAccent) {
        quotePalette
    } else {
        resolveThemeDefaultUiHighlight(resolved).copy(quoteInk = quotePalette.quoteInk)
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
    primary = Color(0xFFBF7E45),
    onPrimary = Color(0xFFFFFDF9),
    primaryContainer = Color(0xFFF4E2CC),
    onPrimaryContainer = Color(0xFF4E2F12),
    inversePrimary = Color(0xFFE9C396),
    secondary = Color(0xFF8A7460),
    onSecondary = Color(0xFFFFFDF9),
    secondaryContainer = Color(0xFFEEE5D9),
    onSecondaryContainer = Color(0xFF43362A),
    tertiary = Color(0xFF6B8366),
    onTertiary = Color(0xFFFFFDF9),
    tertiaryContainer = Color(0xFFE5EDE2),
    onTertiaryContainer = Color(0xFF283525),
    background = Color(0xFFFAF6F0),
    onBackground = Color(0xFF2E2620),
    surface = Color(0xFFFFFEFA),
    onSurface = Color(0xFF2E2620),
    surfaceVariant = Color(0xFFF2EBE1),
    onSurfaceVariant = Color(0xFF7B6F63),
    surfaceTint = Color(0xFFBF7E45),
    inverseSurface = Color(0xFF2E2620),
    inverseOnSurface = Color(0xFFFFFEFA),
    error = Color(0xFFC74A3D),
    onError = Color(0xFFFFFDF9),
    errorContainer = Color(0xFFFAE0DC),
    onErrorContainer = Color(0xFF5D1913),
    outline = Color(0xFFC9BCAD),
    outlineVariant = Color(0xFFEAE1D5),
    scrim = Color(0x55000000),
    surfaceBright = Color(0xFFFFFEFA),
    surfaceContainer = Color(0xFFF5EFE6),
    surfaceContainerHigh = Color(0xFFEFE7DC),
    surfaceContainerHighest = Color(0xFFE8DFD1),
    surfaceContainerLow = Color(0xFFFFFDFA),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFECE4D8)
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
    surfaceVariant = Color(0xFFEEF1F5),
    onSurfaceVariant = Color(0xFF647084),
    surfaceTint = Color(0xFF4A6FA5),
    inverseSurface = Color(0xFF181C24),
    inverseOnSurface = Color(0xFFF7F8FA),
    error = Color(0xFFD92D20),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFEE4E2),
    onErrorContainer = Color(0xFF7A271A),
    outline = Color(0xFFB6BECB),
    outlineVariant = Color(0xFFE5E9F0),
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
    primary = Color(0xFFDFB16B),
    onPrimary = Color(0xFF1F170B),
    primaryContainer = Color(0xFF3A2F1F),
    onPrimaryContainer = Color(0xFFF5D89E),
    inversePrimary = Color(0xFFBF7E45),
    secondary = Color(0xFF94A3B8),
    onSecondary = Color(0xFF0F172A),
    secondaryContainer = Color(0xFF28303D),
    onSecondaryContainer = Color(0xFFCBD5E1),
    tertiary = Color(0xFF7EA8BE),
    onTertiary = Color(0xFF10222B),
    tertiaryContainer = Color(0xFF1E303B),
    onTertiaryContainer = Color(0xFFC6E2F0),
    background = Color(0xFF131316),
    onBackground = Color(0xFFECEEF2),
    surface = Color(0xFF1C1C21),
    onSurface = Color(0xFFECEEF2),
    surfaceVariant = Color(0xFF26262D),
    onSurfaceVariant = Color(0xFF9B9FA9),
    surfaceTint = Color(0xFFDFB16B),
    inverseSurface = Color(0xFFECEEF2),
    inverseOnSurface = Color(0xFF1C1C21),
    error = Color(0xFFF06459),
    onError = Color(0xFF3B0A06),
    errorContainer = Color(0xFF4A1F1C),
    onErrorContainer = Color(0xFFF9C5C0),
    outline = Color(0xFF474750),
    outlineVariant = Color(0xFF2E2E37),
    scrim = Color(0x99000000),
    surfaceBright = Color(0xFF2B2B32),
    surfaceContainer = Color(0xFF1C1C21),
    surfaceContainerHigh = Color(0xFF222228),
    surfaceContainerHighest = Color(0xFF26262D),
    surfaceContainerLow = Color(0xFF17171B),
    surfaceContainerLowest = Color(0xFF131316),
    surfaceDim = Color(0xFF131316)
)

val CreamExtendedColors: CreaminiExtendedColors = CreaminiExtendedColors(
    resolvedTheme = ResolvedTheme.CREAM,
    isDark = false,
    surfaceElevated = Color(0xFFFFFFFF),
    success = Color(0xFF4F8A5B),
    warning = Color(0xFFC8821B),
    codeSurface = Color(0xFFF4EEE5),
    codeBorder = Color(0xFFE7DDD0),
    holidayRed = Color(0xFFC74A3D),
    workdayBadge = Color(0xFF607B94),
    highlightYellow = Color(0x8CF5D061),
    highlightGreen = Color(0x7386CF98),
    highlightBlue = Color(0x7384B6E8),
    highlightPink = Color(0x7AEB9CA8),
    highlightRed = Color(0x66EB847B),
    highlightPurple = Color(0x73BCA6F2),
    activeHighlightKey = HighlightColorKey.YELLOW,
    activeHighlight = resolveThemeDefaultUiHighlight(ResolvedTheme.CREAM),
    quoteHighlight = resolveHighlightPalette(HighlightColorKey.YELLOW, ResolvedTheme.CREAM),
    isHighlightSyncedToAppAccent = false
)

val LightExtendedColors: CreaminiExtendedColors = CreaminiExtendedColors(
    resolvedTheme = ResolvedTheme.LIGHT,
    isDark = false,
    surfaceElevated = Color(0xFFFFFFFF),
    success = Color(0xFF12B76A),
    warning = Color(0xFFD97706),
    codeSurface = Color(0xFFF3F5F9),
    codeBorder = Color(0xFFE2E7F0),
    holidayRed = Color(0xFFD92D20),
    workdayBadge = Color(0xFF64748B),
    highlightYellow = Color(0x8CFDE047),
    highlightGreen = Color(0x7386EFAC),
    highlightBlue = Color(0x7393C5FD),
    highlightPink = Color(0x7AF9A8C9),
    highlightRed = Color(0x66F58B84),
    highlightPurple = Color(0x73C4B5FD),
    activeHighlightKey = HighlightColorKey.YELLOW,
    activeHighlight = resolveThemeDefaultUiHighlight(ResolvedTheme.LIGHT),
    quoteHighlight = resolveHighlightPalette(HighlightColorKey.YELLOW, ResolvedTheme.LIGHT),
    isHighlightSyncedToAppAccent = false
)

val DarkExtendedColors: CreaminiExtendedColors = CreaminiExtendedColors(
    resolvedTheme = ResolvedTheme.DARK,
    isDark = true,
    surfaceElevated = Color(0xFF222228),
    success = Color(0xFF52C480),
    warning = Color(0xFFE6A23C),
    codeSurface = Color(0xFF18181D),
    codeBorder = Color(0xFF2C2C35),
    holidayRed = Color(0xFFF06459),
    workdayBadge = Color(0xFF94A3B8),
    highlightYellow = Color(0x52EAB308),
    highlightGreen = Color(0x4A22C55E),
    highlightBlue = Color(0x523B82F6),
    highlightPink = Color(0x52EC4899),
    highlightRed = Color(0x4AEF4444),
    highlightPurple = Color(0x4E8B5CF6),
    activeHighlightKey = HighlightColorKey.YELLOW,
    activeHighlight = resolveThemeDefaultUiHighlight(ResolvedTheme.DARK),
    quoteHighlight = resolveHighlightPalette(HighlightColorKey.YELLOW, ResolvedTheme.DARK),
    isHighlightSyncedToAppAccent = false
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

/** Curated heading accent color swatch shown in the Settings heading color picker. */
@Immutable
data class NamedHeadingColorPreset(
    val hex: String,
    val labelZh: String,
    val labelEn: String
)

/** Twelve refined heading color presets suitable across Cream, Light, and Dark themes. */
val MARKDOWN_HEADING_COLOR_PRESETS: List<NamedHeadingColorPreset> = listOf(
    NamedHeadingColorPreset("#A85D2A", "焦糖棕", "Caramel"),
    NamedHeadingColorPreset("#D99B38", "蜂蜜金", "Honey Gold"),
    NamedHeadingColorPreset("#3B6E8C", "湖畔蓝", "Lake Blue"),
    NamedHeadingColorPreset("#6EA8E5", "晴空蓝", "Sky Mist"),
    NamedHeadingColorPreset("#4D7C5B", "抹茶绿", "Sage"),
    NamedHeadingColorPreset("#6CC58D", "薄荷绿", "Mint"),
    NamedHeadingColorPreset("#8C5378", "梅子粉", "Plum Rose"),
    NamedHeadingColorPreset("#DC7EA8", "樱花粉", "Sakura"),
    NamedHeadingColorPreset("#C45548", "赤陶红", "Terracotta"),
    NamedHeadingColorPreset("#8E6FD1", "丁香紫", "Lilac"),
    NamedHeadingColorPreset("#556680", "岩板灰", "Slate"),
    NamedHeadingColorPreset("#2E2620", "浓缩黑", "Espresso")
)

private val HEX_COLOR_6_REGEX = Regex("^#[0-9A-Fa-f]{6}$")

/**
 * Validates and normalizes a 6-digit hex color string into uppercase `#RRGGBB`,
 * or returns `null` if invalid.
 */
fun normalizeHexColor(raw: String?): String? {
    val trimmed = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val prefixed = if (trimmed.startsWith("#")) trimmed else "#$trimmed"
    if (!HEX_COLOR_6_REGEX.matches(prefixed)) return null
    return prefixed.uppercase(Locale.US)
}

/**
 * Default per-level Markdown heading accent colors (H1..H6) tuned for each theme.
 */
fun defaultMarkdownHeadingColors(resolved: ResolvedTheme): Map<Int, String> = when (resolved) {
    ResolvedTheme.CREAM -> mapOf(
        1 to "#A85D2A", // Warm roasted caramel
        2 to "#3B6E8C", // Calm muted slate-lake blue
        3 to "#4D7C5B", // Soft sage matcha green
        4 to "#8C5378", // Dusty plum rose
        5 to "#9C6B30", // Warm honey amber
        6 to "#7B6F63"  // Latte warm gray
    )

    ResolvedTheme.LIGHT -> mapOf(
        1 to "#2B538C", // Deep calm cobalt
        2 to "#2E7D6B", // Muted pine teal
        3 to "#8C4B6E", // Refined berry mauve
        4 to "#B56224", // Warm terracotta amber
        5 to "#556680", // Cool slate blue
        6 to "#647084"  // Soft muted gray
    )

    ResolvedTheme.DARK -> mapOf(
        1 to "#E6B973", // Champagne gold
        2 to "#82B9E8", // Soft mist sky blue
        3 to "#8AD1A0", // Tender sprout green
        4 to "#E09AC2", // Misty sakura rose
        5 to "#C2A6F2", // Soft lilac
        6 to "#9B9FA9"  // Silver muted gray
    )
}

/**
 * Resolves effective H1..H6 CSS hex colors for Markdown headings.
 * When [coloredHeadings] is enabled, valid entries in [customHeadingColors] override the theme
 * defaults per level; when disabled, H1..H5 use primary text and H6 uses muted text.
 */
fun resolveMarkdownHeadingColors(
    resolved: ResolvedTheme,
    coloredHeadings: Boolean = true,
    customHeadingColors: Map<Int, String> = emptyMap()
): Map<Int, String> {
    val baseScheme = when (resolved) {
        ResolvedTheme.CREAM -> CreamColorScheme
        ResolvedTheme.LIGHT -> LightColorScheme
        ResolvedTheme.DARK -> DarkColorScheme
    }
    if (!coloredHeadings) {
        val textHex = baseScheme.onBackground.toCssHex()
        val mutedHex = baseScheme.onSurfaceVariant.toCssHex()
        return mapOf(
            1 to textHex,
            2 to textHex,
            3 to textHex,
            4 to textHex,
            5 to textHex,
            6 to mutedHex
        )
    }
    val defaults = defaultMarkdownHeadingColors(resolved)
    return (1..6).associateWith { level ->
        normalizeHexColor(customHeadingColors[level]) ?: defaults.getValue(level)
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
    applyHighlightAsAppAccent: Boolean = false,
    coloredHeadings: Boolean = true,
    customHeadingColors: Map<Int, String> = emptyMap()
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
    val headingColors = resolveMarkdownHeadingColors(
        resolved = resolved,
        coloredHeadings = coloredHeadings,
        customHeadingColors = customHeadingColors
    )
    val headingCssVars = (1..6).associate { level ->
        "--md-h$level-color" to headingColors.getValue(level)
    }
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
        "--user-hl-text" to activeHl.quoteInk.toCssHex(),
        "--hl-yellow" to hlYellow.cssBgRgba,
        "--hl-pink" to hlPink.cssBgRgba,
        "--hl-red" to hlRed.cssBgRgba,
        "--hl-green" to hlGreen.cssBgRgba,
        "--hl-blue" to hlBlue.cssBgRgba,
        "--hl-purple" to hlPurple.cssBgRgba,
        "--font-size" to "${formatCssNumber(bodyFontSizeSp)}px",
        "--line-height" to formatCssNumber(lineHeightMultiplier),
        "isDark" to ext.isDark
    ) + syntaxHighlightCssVariables(resolved) + headingCssVars
}

private fun syntaxHighlightCssVariables(resolved: ResolvedTheme): Map<String, String> = when (resolved) {
    ResolvedTheme.CREAM -> mapOf(
        "--hl-kw" to "#9E563B",
        "--hl-fn" to "#3B6B99",
        "--hl-str" to "#3F7A52",
        "--hl-num" to "#B56422",
        "--hl-type" to "#7E5999",
        "--hl-var" to "#9E5056",
        "--hl-comment" to "#95887B",
        "--hl-meta" to "#7A6752"
    )

    ResolvedTheme.LIGHT -> mapOf(
        "--hl-kw" to "#8839EF",
        "--hl-fn" to "#2864A8",
        "--hl-str" to "#2F7D4A",
        "--hl-num" to "#C05A14",
        "--hl-type" to "#9F4B7C",
        "--hl-var" to "#B8424D",
        "--hl-comment" to "#8590A2",
        "--hl-meta" to "#5B6B82"
    )

    ResolvedTheme.DARK -> mapOf(
        "--hl-kw" to "#CFA4F7",
        "--hl-fn" to "#82B6F2",
        "--hl-str" to "#8ED4A3",
        "--hl-num" to "#EBB072",
        "--hl-type" to "#E3A0C2",
        "--hl-var" to "#EC9A9E",
        "--hl-comment" to "#7F8596",
        "--hl-meta" to "#9BA5B8"
    )
}
