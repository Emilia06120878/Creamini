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
import com.creamini.core.designsystem.theme.MARKDOWN_HEADING_COLOR_PRESETS
import com.creamini.core.designsystem.theme.ResolvedTheme
import com.creamini.core.designsystem.theme.applyHighlightAccent
import com.creamini.core.designsystem.theme.defaultMarkdownHeadingColors
import com.creamini.core.designsystem.theme.normalizeHexColor
import com.creamini.core.designsystem.theme.resolveEffectiveUiHighlight
import com.creamini.core.designsystem.theme.resolveHighlightPalette
import com.creamini.core.designsystem.theme.resolveMarkdownHeadingColors
import com.creamini.core.designsystem.theme.resolveTheme
import com.creamini.core.designsystem.theme.resolveThemeDefaultUiHighlight
import com.creamini.core.designsystem.theme.toCssHex
import com.creamini.core.designsystem.theme.toCssThemeVariables
import com.creamini.core.model.AppLanguage
import com.creamini.core.model.CardColorKey
import com.creamini.core.model.DayThemePreference
import com.creamini.core.model.HighlightColorKey
import com.creamini.core.model.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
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
        // v0.1.2 Whipped Vanilla Cream palette.
        val vars = toCssThemeVariables(ResolvedTheme.CREAM)
        assertEquals("#FAF6F0", vars["--bg"])
        assertEquals("#FFFEFA", vars["--surface"])
        assertEquals("#F2EBE1", vars["--surface-variant"])
        assertEquals("#EAE1D5", vars["--border"])
        assertEquals("#2E2620", vars["--text"])
        assertEquals("#7B6F63", vars["--text-muted"])
        assertEquals("#BF7E45", vars["--primary"])
        assertEquals("#F4E2CC", vars["--primary-container"])
        assertEquals("#F4EEE5", vars["--code-bg"])
        assertEquals("#E7DDD0", vars["--code-border"])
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

        // v0.1.2 refined Dark contract.
        val dark = toCssThemeVariables(ResolvedTheme.DARK)
        assertEquals("#131316", dark["--bg"])
        assertEquals("#1C1C21", dark["--surface"])
        assertEquals("#DFB16B", dark["--primary"])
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

        assertEquals(Color(0xFFFAF6F0), CreamColorScheme.background)
        assertEquals(Color(0xFFF7F8FA), LightColorScheme.background)
        assertEquals(Color(0xFF131316), DarkColorScheme.background)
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
                    "onAccentContainer" to palette.onAccentContainer,
                    "solidBg" to palette.solidBg,
                    "quoteInk" to palette.quoteInk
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
        // v0.1.2 adds syntax-highlighting variables sharing the --hl-* prefix, so only require the
        // six highlight-color keys to be present rather than an exact key set.
        val highlightColorCssKeys = setOf(
            "--hl-yellow", "--hl-pink", "--hl-red", "--hl-green", "--hl-blue", "--hl-purple"
        )
        assertTrue(
            "expected all 6 highlight color CSS variables, got ${vars.keys.filter { it.startsWith("--hl-") }}",
            vars.keys.containsAll(highlightColorCssKeys)
        )

        // App accent override updates --primary / --primary-container ...
        assertEquals("--primary", "#C24378", vars["--primary"])
        assertEquals("--primary-container", "#FBE1EC", vars["--primary-container"])
        // ... while the canvas stays untouched.
        assertEquals("--bg", "#FAF6F0", vars["--bg"])
        assertEquals("--surface", "#FFFEFA", vars["--surface"])

        // Baseline (accent override off) keeps the classic primary and YELLOW user highlight.
        val baseline = toCssThemeVariables(ResolvedTheme.CREAM)
        assertEquals("--primary", "#BF7E45", baseline["--primary"])
        assertEquals("--primary-container", "#F4E2CC", baseline["--primary-container"])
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
        assertEquals("#DFB16B", darkBlue["--primary"])
        assertEquals("#3A2F1F", darkBlue["--primary-container"])
    }

    // ---------------------------------------------------------------------------------------------
    // v0.1.2: opaque highlight tokens & syntax highlighting CSS contracts
    // ---------------------------------------------------------------------------------------------

    private val hexColorPattern = Regex("^#[0-9A-Fa-f]{6}$")

    private fun isValidCssColor(value: String): Boolean =
        hexColorPattern.matches(value) || rgbaPattern.matches(value)

    @Test
    fun highlightPalettes_solidBgAndQuoteInkAreFullyOpaqueAcrossAll18Combinations() {
        var combinations = 0
        for (key in HighlightColorKey.entries) {
            for (resolved in ResolvedTheme.entries) {
                combinations++
                val palette = resolveHighlightPalette(key, resolved)
                val label = "$key/$resolved"
                assertTrue("$label solidBg must not be Color.Unspecified", palette.solidBg != Color.Unspecified)
                assertTrue("$label quoteInk must not be Color.Unspecified", palette.quoteInk != Color.Unspecified)
                assertEquals("$label solidBg must be 100% opaque", 1f, palette.solidBg.alpha, 0.0001f)
                assertEquals("$label quoteInk must be 100% opaque", 1f, palette.quoteInk.alpha, 0.0001f)
            }
        }
        assertEquals(18, combinations)
    }

    @Test
    fun cssVariables_emitsUserHlTextHexAndAllEightSyntaxHighlightVarsForEveryTheme() {
        val syntaxKeys = listOf(
            "--hl-kw", "--hl-fn", "--hl-str", "--hl-num",
            "--hl-type", "--hl-var", "--hl-comment", "--hl-meta"
        )
        for (resolved in ResolvedTheme.entries) {
            val vars = toCssThemeVariables(resolved)
            val textColor = vars["--user-hl-text"] as? String
            assertTrue(
                "$resolved --user-hl-text must be a valid 7-char hex color but was ${vars["--user-hl-text"]}",
                textColor != null && textColor.length == 7 && hexColorPattern.matches(textColor)
            )
            for (cssKey in syntaxKeys) {
                val css = vars[cssKey] as? String
                assertTrue("$resolved missing syntax highlight CSS variable $cssKey", css != null && css.isNotBlank())
                assertTrue(
                    "$resolved $cssKey should be a valid CSS color but was $css",
                    isValidCssColor(css!!)
                )
            }
        }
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

    // ---------------------------------------------------------------------------------------------
    // Multi-level Markdown heading colors & hex normalization
    // ---------------------------------------------------------------------------------------------

    @Test
    fun defaultMarkdownHeadingColors_coversAllSixLevelsAcrossAllThemesWithValidHex() {
        for (resolved in ResolvedTheme.entries) {
            val palette = defaultMarkdownHeadingColors(resolved)
            assertEquals("$resolved must define levels 1..6", setOf(1, 2, 3, 4, 5, 6), palette.keys)
            for (level in 1..6) {
                val hex = palette[level]
                assertTrue(
                    "$resolved H$level should be a valid 7-char hex color but was $hex",
                    hex != null && hex.length == 7 && hexColorPattern.matches(hex)
                )
            }
            assertEquals("$resolved H1..H6 should be visually distinct", 6, palette.values.toSet().size)
        }

        // Cream, Light, and Dark each have distinct theme-tuned palettes.
        assertNotEquals(
            defaultMarkdownHeadingColors(ResolvedTheme.CREAM),
            defaultMarkdownHeadingColors(ResolvedTheme.LIGHT)
        )
        assertNotEquals(
            defaultMarkdownHeadingColors(ResolvedTheme.CREAM),
            defaultMarkdownHeadingColors(ResolvedTheme.DARK)
        )
        assertEquals(12, MARKDOWN_HEADING_COLOR_PRESETS.size)
        for (preset in MARKDOWN_HEADING_COLOR_PRESETS) {
            assertEquals(preset.hex, normalizeHexColor(preset.hex))
            assertTrue(preset.labelZh.isNotBlank())
            assertTrue(preset.labelEn.isNotBlank())
        }
    }

    @Test
    fun normalizeHexColor_validatesTrimsAndUppercasesHexValues() {
        assertEquals("#A85D2A", normalizeHexColor("#a85d2a"))
        assertEquals("#445566", normalizeHexColor("  445566  "))
        assertEquals("#112233", normalizeHexColor("#112233"))
        assertNull(normalizeHexColor(null))
        assertNull(normalizeHexColor(""))
        assertNull(normalizeHexColor("   "))
        assertNull(normalizeHexColor("#123"))
        assertNull(normalizeHexColor("##112233"))
        assertNull(normalizeHexColor("#GGGGGG"))
        assertNull(normalizeHexColor("invalid"))
    }

    @Test
    fun toCssThemeVariables_headingColors_supportsDefaultsCustomOverridesAndDisabledFallback() {
        // 1. Default colored headings match defaultMarkdownHeadingColors across all 3 themes
        for (resolved in ResolvedTheme.entries) {
            val vars = toCssThemeVariables(resolved)
            val expectedDefaults = defaultMarkdownHeadingColors(resolved)
            for (level in 1..6) {
                assertEquals(
                    "$resolved default --md-h$level-color",
                    expectedDefaults.getValue(level),
                    vars["--md-h$level-color"]
                )
            }
        }

        // 2. Custom overrides normalize valid hex values, preserve defaults for uncustomized levels,
        //    and safely ignore invalid hex strings.
        val creamDefaults = defaultMarkdownHeadingColors(ResolvedTheme.CREAM)
        val overridden = toCssThemeVariables(
            resolved = ResolvedTheme.CREAM,
            coloredHeadings = true,
            customHeadingColors = mapOf(
                1 to "#112233",
                3 to "445566",
                4 to "not-a-color",
                5 to "  #aBcDeF "
            )
        )
        assertEquals("#112233", overridden["--md-h1-color"])
        assertEquals(creamDefaults.getValue(2), overridden["--md-h2-color"])
        assertEquals("#445566", overridden["--md-h3-color"])
        assertEquals(creamDefaults.getValue(4), overridden["--md-h4-color"])
        assertEquals("#ABCDEF", overridden["--md-h5-color"])
        assertEquals(creamDefaults.getValue(6), overridden["--md-h6-color"])

        // 3. coloredHeadings = false falls back to uniform text color (--text for H1..H5, --text-muted for H6)
        for (resolved in ResolvedTheme.entries) {
            val uniform = toCssThemeVariables(
                resolved = resolved,
                coloredHeadings = false,
                customHeadingColors = mapOf(1 to "#112233", 6 to "#445566")
            )
            for (level in 1..5) {
                assertEquals(
                    "$resolved disabled coloredHeadings H$level should match --text",
                    uniform["--text"],
                    uniform["--md-h$level-color"]
                )
            }
            assertEquals(
                "$resolved disabled coloredHeadings H6 should match --text-muted",
                uniform["--text-muted"],
                uniform["--md-h6-color"]
            )
            assertEquals(
                uniform["--text"],
                resolveMarkdownHeadingColors(resolved, coloredHeadings = false)[1]
            )
            assertEquals(
                uniform["--text-muted"],
                resolveMarkdownHeadingColors(resolved, coloredHeadings = false)[6]
            )
        }
    }

    // ---------------------------------------------------------------------------------------------
    // v0.1.3: decoupled quote highlight vs app UI accent sync toggle
    // ---------------------------------------------------------------------------------------------

    @Test
    fun applyHighlightAccent_toggleFalseTrueFalse_restoresExactBaseAccentTokens() {
        for (resolved in ResolvedTheme.entries) {
            val base = baseSchemeFor(resolved)
            for (key in HighlightColorKey.entries) {
                val off1 = applyHighlightAccent(base, resolved, key, applyAsAppAccent = false)
                val on = applyHighlightAccent(base, resolved, key, applyAsAppAccent = true)
                val off2 = applyHighlightAccent(base, resolved, key, applyAsAppAccent = false)
                val label = "$key/$resolved"

                assertEquals("$label off1 == base", base, off1)
                assertEquals("$label on primary", resolveHighlightPalette(key, resolved).accentPrimary, on.primary)
                assertEquals("$label off2 primary restored", base.primary, off2.primary)
                assertEquals("$label off2 onPrimary restored", base.onPrimary, off2.onPrimary)
                assertEquals("$label off2 primaryContainer restored", base.primaryContainer, off2.primaryContainer)
                assertEquals("$label off2 onPrimaryContainer restored", base.onPrimaryContainer, off2.onPrimaryContainer)
                assertEquals("$label off2 surfaceTint restored", base.surfaceTint, off2.surfaceTint)
                assertSame("$label off2 returns untouched base", base, off2)
            }
        }
    }

    @Test
    fun resolveThemeDefaultUiHighlight_hasOpaqueSolidBgAndContrastSafeColorsAcrossAllThemes() {
        for (resolved in ResolvedTheme.entries) {
            val base = baseSchemeFor(resolved)
            val uiDefault = resolveThemeDefaultUiHighlight(resolved)
            assertEquals("$resolved solidBg must be 100% opaque", 1f, uiDefault.solidBg.alpha, 0.0001f)
            assertEquals("$resolved quoteInk must be 100% opaque", 1f, uiDefault.quoteInk.alpha, 0.0001f)
            assertEquals("$resolved swatch must be 100% opaque", 1f, uiDefault.swatch.alpha, 0.0001f)
            assertEquals("$resolved ink must be 100% opaque", 1f, uiDefault.ink.alpha, 0.0001f)
            assertEquals("$resolved accentPrimary matches base primary", base.primary, uiDefault.accentPrimary)
            assertEquals("$resolved onAccentPrimary matches base onPrimary", base.onPrimary, uiDefault.onAccentPrimary)
            assertEquals("$resolved accentContainer matches base primaryContainer", base.primaryContainer, uiDefault.accentContainer)
            assertEquals("$resolved onAccentContainer matches base onPrimaryContainer", base.onPrimaryContainer, uiDefault.onAccentContainer)
            assertValidRgba("$resolved default cssBgRgba", uiDefault.cssBgRgba)
            assertValidRgba("$resolved default cssBorderRgba", uiDefault.cssBorderRgba)
        }
    }

    @Test
    fun resolveEffectiveUiHighlight_decouplesUiChromeWhenOffAndSyncsWhenOn() {
        for (resolved in ResolvedTheme.entries) {
            val themeDefault = resolveThemeDefaultUiHighlight(resolved)
            for (key in HighlightColorKey.entries) {
                val quotePalette = resolveHighlightPalette(key, resolved)
                val unsynced = resolveEffectiveUiHighlight(key, resolved, applyHighlightAsAppAccent = false)
                val synced = resolveEffectiveUiHighlight(key, resolved, applyHighlightAsAppAccent = true)
                val label = "$key/$resolved"

                // When OFF: UI chrome tokens stay anchored to base theme default, while quoteInk tracks highlightKey
                assertEquals("$label unsynced softBg", themeDefault.softBg, unsynced.softBg)
                assertEquals("$label unsynced border", themeDefault.border, unsynced.border)
                assertEquals("$label unsynced ink", themeDefault.ink, unsynced.ink)
                assertEquals("$label unsynced solidBg", themeDefault.solidBg, unsynced.solidBg)
                assertEquals("$label unsynced accentPrimary", themeDefault.accentPrimary, unsynced.accentPrimary)
                assertEquals("$label unsynced quoteInk tracks selected highlight", quotePalette.quoteInk, unsynced.quoteInk)

                // When ON: every token adopts the selected highlight palette
                assertEquals("$label synced equals quotePalette", quotePalette, synced)
            }
        }
    }

    @Test
    fun cssVariables_decouplesPrimaryFromUserHlTextWhenOffAndSyncsWhenOn() {
        for (resolved in ResolvedTheme.entries) {
            val basePrimaryHex = toCssThemeVariables(resolved)["--primary"]
            val baseContainerHex = toCssThemeVariables(resolved)["--primary-container"]
            for (key in HighlightColorKey.entries) {
                val quotePalette = resolveHighlightPalette(key, resolved)
                val unsyncedVars = toCssThemeVariables(
                    resolved = resolved,
                    highlightColorKey = key,
                    applyHighlightAsAppAccent = false
                )
                val syncedVars = toCssThemeVariables(
                    resolved = resolved,
                    highlightColorKey = key,
                    applyHighlightAsAppAccent = true
                )
                val label = "$key/$resolved"

                // Unsynced: --primary stays at base theme default while --user-hl-text tracks quote highlight color
                assertEquals("$label unsynced --primary", basePrimaryHex, unsyncedVars["--primary"])
                assertEquals("$label unsynced --primary-container", baseContainerHex, unsyncedVars["--primary-container"])
                assertEquals("$label unsynced --user-hl-bg", quotePalette.cssBgRgba, unsyncedVars["--user-hl-bg"])
                assertEquals("$label unsynced --user-hl-text", quotePalette.quoteInk.toCssHex(), unsyncedVars["--user-hl-text"])

                // Synced: --primary adopts highlight accentPrimary AND --user-hl-text still tracks quote highlight color
                assertEquals("$label synced --primary", quotePalette.accentPrimary.toCssHex(), syncedVars["--primary"])
                assertEquals("$label synced --primary-container", quotePalette.accentContainer.toCssHex(), syncedVars["--primary-container"])
                assertEquals("$label synced --user-hl-text", quotePalette.quoteInk.toCssHex(), syncedVars["--user-hl-text"])
            }
        }
    }
}
