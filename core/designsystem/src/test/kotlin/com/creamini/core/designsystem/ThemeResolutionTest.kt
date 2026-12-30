package com.creamini.core.designsystem

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import com.creamini.core.designsystem.i18n.CreaminiStrings
import com.creamini.core.designsystem.i18n.resolveIsEnglish
import com.creamini.core.designsystem.theme.CreamColorScheme
import com.creamini.core.designsystem.theme.CreamExtendedColors
import com.creamini.core.designsystem.theme.DarkColorScheme
import com.creamini.core.designsystem.theme.DarkExtendedColors
import com.creamini.core.designsystem.theme.LightColorScheme
import com.creamini.core.designsystem.theme.LightExtendedColors
import com.creamini.core.designsystem.theme.ResolvedTheme
import com.creamini.core.designsystem.theme.applyHighlightAccent
import com.creamini.core.designsystem.theme.resolveHighlightPalette
import com.creamini.core.designsystem.theme.resolveTheme
import com.creamini.core.designsystem.theme.toCssThemeVariables
import com.creamini.core.model.AppLanguage
import com.creamini.core.model.CardColorKey
import com.creamini.core.model.DayThemePreference
import com.creamini.core.model.HighlightColorKey
import com.creamini.core.model.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeResolutionTest {

    @Test
    fun explicitThemeModes_ignoreSystemDarkAndDayPreference() {
        for (systemDark in listOf(false, true)) {
            for (dayPref in DayThemePreference.values()) {
                assertEquals(
                    ResolvedTheme.LIGHT,
                    resolveTheme(ThemeMode.LIGHT, dayPref, systemDark)
                )
                assertEquals(
                    ResolvedTheme.CREAM,
                    resolveTheme(ThemeMode.CREAM, dayPref, systemDark)
                )
                assertEquals(
                    ResolvedTheme.DARK,
                    resolveTheme(ThemeMode.DARK, dayPref, systemDark)
                )
            }
        }
    }

    @Test
    fun systemThemeMode_usesDarkAtNightAndDayPreferenceInDaytime() {
        assertEquals(ResolvedTheme.DARK, resolveTheme(ThemeMode.SYSTEM, DayThemePreference.CREAM, true))
        assertEquals(ResolvedTheme.DARK, resolveTheme(ThemeMode.SYSTEM, DayThemePreference.LIGHT, true))

        assertEquals(ResolvedTheme.CREAM, resolveTheme(ThemeMode.SYSTEM, DayThemePreference.CREAM, false))
        assertEquals(ResolvedTheme.LIGHT, resolveTheme(ThemeMode.SYSTEM, DayThemePreference.LIGHT, false))
    }

    @Test
    fun allSixteenResolveThemeCombinations_matchReference() {
        for (mode in ThemeMode.values()) {
            for (dayPref in DayThemePreference.values()) {
                for (systemDark in listOf(false, true)) {
                    val expected = when (mode) {
                        ThemeMode.LIGHT -> ResolvedTheme.LIGHT
                        ThemeMode.CREAM -> ResolvedTheme.CREAM
                        ThemeMode.DARK -> ResolvedTheme.DARK
                        ThemeMode.SYSTEM -> if (systemDark) {
                            ResolvedTheme.DARK
                        } else {
                            if (dayPref == DayThemePreference.CREAM) ResolvedTheme.CREAM else ResolvedTheme.LIGHT
                        }
                    }
                    assertEquals(
                        "mode=$mode, dayPref=$dayPref, systemDark=$systemDark",
                        expected,
                        resolveTheme(mode, dayPref, systemDark)
                    )
                }
            }
        }
    }

    @Test
    fun cssVariables_creamMatchesSpecAndStylesCss() {
        val vars = toCssThemeVariables(ResolvedTheme.CREAM)
        assertEquals("#FDF6DF", vars["--bg"])
        assertEquals("#FFFBEF", vars["--surface"])
        assertEquals("#F5E9C6", vars["--surface-variant"])
        assertEquals("#E8DCBA", vars["--border"])
        assertEquals("#3A2E21", vars["--text"])
        assertEquals("#7A6A56", vars["--text-muted"])
        assertEquals("#B8791E", vars["--primary"])
        assertEquals("#F3DFA8", vars["--primary-container"])
        assertEquals("#F6ECCE", vars["--code-bg"])
        assertEquals("#E5D6AE", vars["--code-border"])
        assertEquals("16px", vars["--font-size"])
        assertEquals("1.6", vars["--line-height"])
        assertEquals(false, vars["isDark"])
    }

    @Test
    fun cssVariables_lightAndDarkHaveExactBackgroundsAndDarkFlag() {
        val light = toCssThemeVariables(ResolvedTheme.LIGHT)
        assertEquals("#F7F8FA", light["--bg"])
        assertEquals("#FFFFFF", light["--surface"])
        assertEquals("#4A6FA5", light["--primary"])
        assertEquals(false, light["isDark"])

        val dark = toCssThemeVariables(ResolvedTheme.DARK)
        assertEquals("#121214", dark["--bg"])
        assertEquals("#1C1C1F", dark["--surface"])
        assertEquals("#D9A75A", dark["--primary"])
        assertEquals(true, dark["isDark"])
    }

    @Test
    fun cssVariables_customTypographyInputsAreFormattedForCss() {
        val vars = toCssThemeVariables(
            resolved = ResolvedTheme.CREAM,
            bodyFontSizeSp = 18.5f,
            lineHeightMultiplier = 1.75f
        )
        assertEquals("18.5px", vars["--font-size"])
        assertEquals("1.75", vars["--line-height"])

        val whole = toCssThemeVariables(ResolvedTheme.DARK, bodyFontSizeSp = 20f, lineHeightMultiplier = 2f)
        assertEquals("20px", whole["--font-size"])
        assertEquals("2", whole["--line-height"])
    }

    @Test
    fun cardMarkerPalettes_coverAllSevenKeysWithMutedThemeAdaptedPairs() {
        val cream = CreamExtendedColors
        val light = LightExtendedColors
        val dark = DarkExtendedColors

        for (key in CardColorKey.values()) {
            val creamPair = cream.cardColors(key)
            val lightPair = light.cardColors(key)
            val darkPair = dark.cardColors(key)

            assertNotEquals(creamPair.tint, lightPair.tint)
            assertNotEquals(lightPair.tint, darkPair.tint)
        }

        assertEquals(Color(0xFFFDF6DF), CreamColorScheme.background)
        assertEquals(Color(0xFFF7F8FA), LightColorScheme.background)
        assertEquals(Color(0xFF121214), DarkColorScheme.background)
        assertEquals(Color(0xFF4F8A5B), cream.success)
        assertEquals(Color(0xFF12B76A), light.success)
        assertEquals(Color(0xFF52C480), dark.success)
        assertFalse(cream.isDark)
        assertFalse(light.isDark)
        assertTrue(dark.isDark)
    }

    // ---------------------------------------------------------------------------------------------
    // v0.1.1: adaptive highlight palettes, app accent override, CSS variables, i18n
    // ---------------------------------------------------------------------------------------------

    private val rgbaPattern = Regex(
        """rgba\(\s*(\d{1,3})\s*,\s*(\d{1,3})\s*,\s*(\d{1,3})\s*,\s*(0(?:\.\d+)?|1(?:\.0+)?)\s*\)"""
    )

    private fun assertValidRgba(label: String, value: Any?) {
        val css = value as? String
        assertTrue("$label should be a String but was $value", css != null)
        val match = rgbaPattern.matchEntire(css!!)
        assertTrue("$label should match rgba(r, g, b, a) but was '$css'", match != null)
        val groups = match!!.groupValues
        for (channelIndex in 1..3) {
            val channel = groups[channelIndex].toInt()
            assertTrue("$label channel out of 0..255 range: $css", channel in 0..255)
        }
        val alpha = groups[4].toDouble()
        assertTrue("$label alpha out of 0..1 range: $css", alpha in 0.0..1.0)
    }

    private fun baseSchemeFor(resolved: ResolvedTheme): ColorScheme = when (resolved) {
        ResolvedTheme.CREAM -> CreamColorScheme
        ResolvedTheme.LIGHT -> LightColorScheme
        ResolvedTheme.DARK -> DarkColorScheme
    }

    @Test
    fun highlightPalettes_coverAll6KeysAcross3ThemesWithNonTransparentSwatchesAndValidRgba() {
        var combinations = 0
        for (key in HighlightColorKey.entries) {
            for (resolved in ResolvedTheme.entries) {
                combinations++
                val label = "$key/$resolved"
                val palette = resolveHighlightPalette(key, resolved)
                assertEquals("$label key", key, palette.key)

                val swatchAndInk = mapOf(
                    "swatch" to palette.swatch,
                    "softBg" to palette.softBg,
                    "border" to palette.border,
                    "ink" to palette.ink,
                    "accentPrimary" to palette.accentPrimary,
                    "onAccentPrimary" to palette.onAccentPrimary,
                    "accentContainer" to palette.accentContainer,
                    "onAccentContainer" to palette.onAccentContainer
                )
                for ((name, color) in swatchAndInk) {
                    assertTrue("$label $name must not be Color.Unspecified", color != Color.Unspecified)
                    assertTrue("$label $name must be non-transparent but alpha=${color.alpha}", color.alpha > 0f)
                }
                assertEquals("$label swatch should be opaque", 1f, palette.swatch.alpha, 0.0001f)
                assertEquals("$label ink should be opaque", 1f, palette.ink.alpha, 0.0001f)

                assertValidRgba("$label cssBgRgba", palette.cssBgRgba)
                assertValidRgba("$label cssBorderRgba", palette.cssBorderRgba)
            }
        }
        assertEquals(18, combinations)
    }

    @Test
    fun highlightPalettes_darkVariantAdaptsTonesForEveryKey() {
        for (key in HighlightColorKey.entries) {
            val cream = resolveHighlightPalette(key, ResolvedTheme.CREAM)
            val light = resolveHighlightPalette(key, ResolvedTheme.LIGHT)
            val dark = resolveHighlightPalette(key, ResolvedTheme.DARK)
            assertNotEquals("$key dark swatch should differ from cream swatch", cream.swatch, dark.swatch)
            assertNotEquals("$key dark swatch should differ from light swatch", light.swatch, dark.swatch)
            assertNotEquals("$key dark ink should differ from cream ink", cream.ink, dark.ink)
            assertNotEquals("$key dark accentPrimary should differ from cream", cream.accentPrimary, dark.accentPrimary)
            assertNotEquals("$key dark cssBgRgba should differ from cream", cream.cssBgRgba, dark.cssBgRgba)
        }
    }

    @Test
    fun applyHighlightAccent_disabledReturnsExactBaseSchemeInstance() {
        for (resolved in ResolvedTheme.entries) {
            val base = baseSchemeFor(resolved)
            for (key in HighlightColorKey.entries) {
                val result = applyHighlightAccent(base, resolved, key, applyAsAppAccent = false)
                assertSame("$key/$resolved must return the untouched base scheme", base, result)
                assertEquals(base, result)
            }
        }
    }

    @Test
    fun applyHighlightAccent_enabledOverridesAccentTokensOnlyAcrossCreamLightDark() {
        for (resolved in ResolvedTheme.entries) {
            for (key in HighlightColorKey.entries) {
                val base = baseSchemeFor(resolved)
                val originalPrimary = base.primary
                val palette = resolveHighlightPalette(key, resolved)
                val accented = applyHighlightAccent(base, resolved, key, applyAsAppAccent = true)
                val label = "$key/$resolved"

                assertEquals("$label primary", palette.accentPrimary, accented.primary)
                assertEquals("$label onPrimary", palette.onAccentPrimary, accented.onPrimary)
                assertEquals("$label primaryContainer", palette.accentContainer, accented.primaryContainer)
                assertEquals("$label onPrimaryContainer", palette.onAccentContainer, accented.onPrimaryContainer)
                assertEquals("$label surfaceTint", palette.accentPrimary, accented.surfaceTint)

                assertEquals("$label background", base.background, accented.background)
                assertEquals("$label surface", base.surface, accented.surface)
                assertEquals("$label onBackground", base.onBackground, accented.onBackground)
                assertEquals("$label onSurface", base.onSurface, accented.onSurface)
                assertEquals("$label surfaceVariant", base.surfaceVariant, accented.surfaceVariant)
                assertEquals("$label secondary", base.secondary, accented.secondary)
                assertEquals("$label tertiary", base.tertiary, accented.tertiary)
                assertEquals("$label error", base.error, accented.error)
                assertEquals("$label outline", base.outline, accented.outline)

                // Applying the accent must never mutate the shared base scheme.
                assertEquals("$label base primary mutated", originalPrimary, base.primary)
            }
        }
    }

    @Test
    fun cssVariables_pinkHighlightAsAppAccent_emitsUserTokensAllSixHlKeysAndUpdatedPrimary() {
        val vars = toCssThemeVariables(
            resolved = ResolvedTheme.CREAM,
            highlightColorKey = HighlightColorKey.PINK,
            applyHighlightAsAppAccent = true
        )
        val pink = resolveHighlightPalette(HighlightColorKey.PINK, ResolvedTheme.CREAM)

        assertEquals("--user-hl-bg", pink.cssBgRgba, vars["--user-hl-bg"])
        assertEquals("--user-hl-bg", "rgba(246, 166, 199, 0.46)", vars["--user-hl-bg"])
        assertEquals("--user-hl-border", pink.cssBorderRgba, vars["--user-hl-border"])
        assertEquals("--user-hl-border", "rgba(214, 91, 142, 0.62)", vars["--user-hl-border"])
        assertEquals("--user-hl-ink", "#8C2855", vars["--user-hl-ink"])

        for (key in HighlightColorKey.entries) {
            val cssVar = "--hl-${key.name.lowercase()}"
            assertTrue("expected CSS variable $cssVar", vars.containsKey(cssVar))
            assertEquals(
                resolveHighlightPalette(key, ResolvedTheme.CREAM).cssBgRgba,
                vars[cssVar]
            )
            assertValidRgba(cssVar, vars[cssVar])
        }
        assertEquals(
            setOf("--hl-yellow", "--hl-pink", "--hl-red", "--hl-green", "--hl-blue", "--hl-purple"),
            vars.keys.filter { it.startsWith("--hl-") }.toSet()
        )

        // App accent override updates --primary / --primary-container ...
        assertEquals("--primary", "#C24378", vars["--primary"])
        assertEquals("--primary-container", "#FBE1EC", vars["--primary-container"])
        // ... while the canvas stays untouched.
        assertEquals("--bg", "#FDF6DF", vars["--bg"])
        assertEquals("--surface", "#FFFBEF", vars["--surface"])

        // Baseline (accent override off) keeps the classic primary and YELLOW user highlight.
        val baseline = toCssThemeVariables(ResolvedTheme.CREAM)
        assertEquals("--primary", "#B8791E", baseline["--primary"])
        assertEquals("--primary-container", "#F3DFA8", baseline["--primary-container"])
        assertEquals("rgba(246, 211, 101, 0.48)", baseline["--user-hl-bg"])
        assertEquals("rgba(212, 154, 26, 0.68)", baseline["--user-hl-border"])
        assertEquals("#7D5200", baseline["--user-hl-ink"])
    }

    @Test
    fun cssVariables_userHighlightFollowsSelectedKeyEvenWithoutAppAccent() {
        val darkBlue = toCssThemeVariables(
            resolved = ResolvedTheme.DARK,
            highlightColorKey = HighlightColorKey.BLUE,
            applyHighlightAsAppAccent = false
        )
        assertEquals("rgba(59, 130, 246, 0.28)", darkBlue["--user-hl-bg"])
        assertEquals("rgba(96, 165, 250, 0.65)", darkBlue["--user-hl-border"])
        assertEquals("#BAE0FD", darkBlue["--user-hl-ink"])
        // Without applyHighlightAsAppAccent the base dark primary remains untouched.
        assertEquals("#D9A75A", darkBlue["--primary"])
        assertEquals("#3A2F1D", darkBlue["--primary-container"])
    }

    @Test
    fun resolveIsEnglish_matchesAppLanguageAndSystemLocale() {
        assertTrue(resolveIsEnglish(AppLanguage.EN, "zh"))
        assertFalse(resolveIsEnglish(AppLanguage.ZH, "en"))
        assertFalse(resolveIsEnglish(AppLanguage.SYSTEM, "zh"))
        assertTrue(resolveIsEnglish(AppLanguage.SYSTEM, "en"))
        assertFalse(resolveIsEnglish(AppLanguage.SYSTEM, "zh-CN"))
        assertFalse(resolveIsEnglish(AppLanguage.SYSTEM, "zh-Hans"))
        assertFalse(resolveIsEnglish(AppLanguage.SYSTEM, "ZH"))
        assertTrue(resolveIsEnglish(AppLanguage.SYSTEM, "en-US"))
        assertTrue(resolveIsEnglish(AppLanguage.SYSTEM, "fr-FR"))
        assertTrue(resolveIsEnglish(AppLanguage.SYSTEM, ""))
    }

    @Test
    fun creaminiStrings_trAndHighlightNames_switchWithIsEn() {
        assertEquals("English", CreaminiStrings(isEn = true).tr("中文", "English"))
        assertEquals("中文", CreaminiStrings(isEn = false).tr("中文", "English"))
        assertEquals("中文", CreaminiStrings().tr("中文", "English"))

        assertEquals("Sakura Pink", CreaminiStrings(isEn = true).highlightColorName(HighlightColorKey.PINK))
        assertEquals("樱花粉", CreaminiStrings(isEn = false).highlightColorName(HighlightColorKey.PINK))
        assertEquals("Cream Yellow", CreaminiStrings(isEn = true).highlightColorName(HighlightColorKey.YELLOW))
        assertEquals("奶油黄", CreaminiStrings(isEn = false).highlightColorName(HighlightColorKey.YELLOW))
        assertEquals("Follow System", CreaminiStrings(isEn = true).themeName(ThemeMode.SYSTEM))
        assertEquals("跟随系统", CreaminiStrings(isEn = false).themeName(ThemeMode.SYSTEM))
    }
}
