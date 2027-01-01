package io.github.jameslac.healthiswealth.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import io.github.jameslac.healthiswealth.core.designsystem.component.HealthWindowWidthClass
import io.github.jameslac.healthiswealth.core.designsystem.component.buildMetricSpeechSummary
import io.github.jameslac.healthiswealth.core.designsystem.component.normalizeFraction
import io.github.jameslac.healthiswealth.core.designsystem.component.normalizeSparkBars
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthCategory
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthIcons
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthStatus
import io.github.jameslac.healthiswealth.core.designsystem.foundation.SleepStageType
import io.github.jameslac.healthiswealth.core.designsystem.theme.AppThemeMode
import io.github.jameslac.healthiswealth.core.designsystem.theme.DefaultHealthNumericTypography
import io.github.jameslac.healthiswealth.core.designsystem.theme.HealthPalettePreset
import io.github.jameslac.healthiswealth.core.designsystem.theme.HealthThemeConfig
import io.github.jameslac.healthiswealth.core.designsystem.theme.HealthToneColors
import io.github.jameslac.healthiswealth.core.designsystem.theme.SurfacePalettePreset
import io.github.jameslac.healthiswealth.core.designsystem.theme.TABULAR_NUMERALS_FEATURE
import io.github.jameslac.healthiswealth.core.designsystem.theme.TodayLayoutPreset
import io.github.jameslac.healthiswealth.core.designsystem.theme.healthSemanticColors
import io.github.jameslac.healthiswealth.core.designsystem.theme.surfaceColorScheme
import io.github.jameslac.healthiswealth.core.designsystem.theme.withTabularNumerals
import kotlin.math.max
import kotlin.math.min
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class DesignSystemTokensTest {

    @Test
    fun allSurfacePresetsMeetWcagAaTextContrastInLightAndDarkModes() {
        for (preset in SurfacePalettePreset.entries) {
            for (darkTheme in listOf(false, true)) {
                val scheme = surfaceColorScheme(preset = preset, darkTheme = darkTheme)
                val context = "${preset.name} (dark=$darkTheme)"

                assertContrastAtLeast(scheme.onBackground, scheme.background, 4.5, "$context onBackground/background")
                assertContrastAtLeast(scheme.onSurface, scheme.surface, 4.5, "$context onSurface/surface")
                assertContrastAtLeast(
                    scheme.onSurface,
                    scheme.surfaceContainerLow,
                    4.5,
                    "$context onSurface/surfaceContainerLow"
                )
                assertContrastAtLeast(
                    scheme.onSurfaceVariant,
                    scheme.surfaceContainerLow,
                    4.5,
                    "$context onSurfaceVariant/surfaceContainerLow"
                )
                assertContrastAtLeast(scheme.onPrimary, scheme.primary, 4.5, "$context onPrimary/primary")
                assertContrastAtLeast(
                    scheme.onPrimaryContainer,
                    scheme.primaryContainer,
                    4.5,
                    "$context onPrimaryContainer/primaryContainer"
                )
                assertContrastAtLeast(
                    scheme.onErrorContainer,
                    scheme.errorContainer,
                    4.5,
                    "$context onErrorContainer/errorContainer"
                )
            }
        }
    }

    @Test
    fun allSemanticHealthTokensMeetWcagContrastAcrossAllSurfaceAndPaletteCombinations() {
        for (surfacePreset in SurfacePalettePreset.entries) {
            for (healthPreset in HealthPalettePreset.entries) {
                for (darkTheme in listOf(false, true)) {
                    val surfaceScheme = surfaceColorScheme(preset = surfacePreset, darkTheme = darkTheme)
                    val semantic = healthSemanticColors(preset = healthPreset, darkTheme = darkTheme)
                    val tones: Map<String, HealthToneColors> = mapOf(
                        "statusOptimal" to semantic.statusOptimal,
                        "statusModerate" to semantic.statusModerate,
                        "statusAttention" to semantic.statusAttention,
                        "statusNeutral" to semantic.statusNeutral,
                        "recovery" to semantic.recovery,
                        "load" to semantic.load,
                        "sleep" to semantic.sleep,
                        "vitals" to semantic.vitals,
                        "sleepStage.deep" to semantic.sleepStages.deep,
                        "sleepStage.rem" to semantic.sleepStages.rem,
                        "sleepStage.light" to semantic.sleepStages.light,
                        "sleepStage.awake" to semantic.sleepStages.awake
                    )

                    for ((name, tone) in tones) {
                        val label = "${surfacePreset.name}/${healthPreset.name}/dark=$darkTheme/$name"
                        // Badge text on badge container must meet WCAG AA normal text (4.5:1)
                        assertContrastAtLeast(tone.onContainer, tone.container, 4.5, "$label onContainer/container")
                        // Accent strokes/icons on card surfaces must meet WCAG 1.4.11 non-text contrast (3.0:1)
                        assertContrastAtLeast(
                            tone.accent,
                            surfaceScheme.surfaceContainerLow,
                            3.0,
                            "$label accent/surfaceContainerLow"
                        )
                    }
                }
            }
        }
    }

    @Test
    fun healthPalettePresetsAndThemeHelpTextAreDistinctAndDescriptive() {
        val spectrumLight = healthSemanticColors(HealthPalettePreset.Spectrum, darkTheme = false)
        val horizonLight = healthSemanticColors(HealthPalettePreset.Horizon, darkTheme = false)

        assertNotEquals(spectrumLight.statusOptimal.accent, horizonLight.statusOptimal.accent)
        assertNotEquals(spectrumLight.statusAttention.accent, horizonLight.statusAttention.accent)

        for (mode in AppThemeMode.entries) {
            assertTrue(mode.displayName.isNotBlank())
            assertTrue(mode.helpText.isNotBlank())
        }
        for (surface in SurfacePalettePreset.entries) {
            assertTrue(surface.displayName.isNotBlank())
            assertTrue(surface.helpText.isNotBlank())
        }
        for (palette in HealthPalettePreset.entries) {
            assertTrue(palette.displayName.isNotBlank())
            assertTrue(palette.helpText.isNotBlank())
        }
        for (layout in TodayLayoutPreset.entries) {
            assertTrue(layout.displayName.isNotBlank())
            assertTrue(layout.helpText.isNotBlank())
        }
        assertEquals(
            TodayLayoutPreset.Editorial,
            HealthThemeConfig().todayLayoutPreset
        )
        assertTrue(SurfacePalettePreset.Midnight.helpText.contains("OLED"))
    }

    @Test
    fun windowWidthClassesAdaptBetweenFoldedCoverAndUnfoldedInnerDisplays() {
        val foldedCover = HealthWindowWidthClass.fromWidth(390.dp)
        assertEquals(HealthWindowWidthClass.Compact, foldedCover)
        assertFalse(foldedCover.useTwoColumnLayout)
        assertFalse(foldedCover.useNavigationRail)

        val unfoldedInner = HealthWindowWidthClass.fromWidth(720.dp)
        assertEquals(HealthWindowWidthClass.Medium, unfoldedInner)
        assertTrue(unfoldedInner.useTwoColumnLayout)
        assertTrue(unfoldedInner.useNavigationRail)

        val expandedLandscape = HealthWindowWidthClass.fromWidth(900.dp)
        assertEquals(HealthWindowWidthClass.Expanded, expandedLandscape)
        assertTrue(expandedLandscape.useTwoColumnLayout)
        assertTrue(expandedLandscape.useNavigationRail)
    }

    @Test
    fun numericTypographyEnablesTabularNumeralsAcrossAllRoles() {
        val styles = listOf(
            "heroMetric" to DefaultHealthNumericTypography.heroMetric,
            "cardMetric" to DefaultHealthNumericTypography.cardMetric,
            "compactMetric" to DefaultHealthNumericTypography.compactMetric,
            "deltaLabel" to DefaultHealthNumericTypography.deltaLabel,
            "tableValue" to DefaultHealthNumericTypography.tableValue,
            "chartAxis" to DefaultHealthNumericTypography.chartAxis
        )

        for ((name, style) in styles) {
            assertEquals(
                expected = TABULAR_NUMERALS_FEATURE,
                actual = style.fontFeatureSettings,
                message = "Expected $name to enable tabular numerals ($TABULAR_NUMERALS_FEATURE)"
            )
        }

        val custom = TextStyle(fontFeatureSettings = "smcp").withTabularNumerals()
        assertEquals("smcp, tnum", custom.fontFeatureSettings)
        assertEquals("smcp, tnum", custom.withTabularNumerals().fontFeatureSettings)
    }

    @Test
    fun nonColorCuesAndSpeechSummariesAreCompleteAndDistinct() {
        val statusLabels = HealthStatus.entries.map { it.defaultLabel }
        assertEquals(HealthStatus.entries.size, statusLabels.toSet().size)

        val stageCodes = SleepStageType.entries.map { it.shortCode }
        assertEquals(SleepStageType.entries.size, stageCodes.toSet().size)
        assertEquals(
            SleepStageType.entries.size,
            SleepStageType.entries.map { it.patternCue }.toSet().size
        )

        assertEquals(4, HealthCategory.entries.size)

        val summary = buildMetricSpeechSummary(
            title = "Overnight HRV",
            value = "64",
            unit = "ms",
            statusLabel = "Optimal",
            deltaText = "+6 ms vs 7d baseline",
            subtitle = "Garmin"
        )
        assertEquals("Overnight HRV: 64 ms. Status: Optimal. +6 ms vs 7d baseline. Garmin", summary)

        assertEquals(0.5f, normalizeFraction(50f, 0f, 100f))
        assertEquals(0f, normalizeFraction(10f, 20f, 20f))
        val spark = normalizeSparkBars(listOf(50f, 55f, 65f))
        assertEquals(3, spark.size)
        assertEquals(1f, spark.last())
        assertTrue(spark.first() >= 0.20f)
    }

    @Test
    fun navigationIconsBuildDistinct24DpVectors() {
        val navIcons = listOf(
            HealthIcons.NavToday,
            HealthIcons.NavTrends,
            HealthIcons.NavCoach,
            HealthIcons.NavChallenges,
            HealthIcons.NavMore,
            HealthIcons.NavSettings,
            HealthIcons.ArrowBack,
            HealthIcons.ChevronLeft,
            HealthIcons.ChevronRight,
            HealthIcons.Wearable,
            HealthIcons.Palette,
            HealthIcons.DownloadUpdate,
            HealthIcons.AthleteProfile
        )
        assertEquals(navIcons.size, navIcons.map { it.name }.toSet().size)
        for (icon in navIcons) {
            assertEquals(24.dp, icon.defaultWidth)
            assertEquals(24.dp, icon.defaultHeight)
            assertTrue(icon.root.size > 0, "Expected non-empty vector root for ${icon.name}")
        }
    }

    private fun assertContrastAtLeast(foreground: Color, background: Color, minimumRatio: Double, description: String) {
        val ratio = contrastRatio(foreground, background)
        assertTrue(
            actual = ratio >= minimumRatio,
            message = "Expected WCAG contrast >= $minimumRatio for $description, but got $ratio"
        )
    }

    private fun contrastRatio(first: Color, second: Color): Double {
        val lum1 = first.luminance().toDouble()
        val lum2 = second.luminance().toDouble()
        val lighter = max(lum1, lum2)
        val darker = min(lum1, lum2)
        return (lighter + 0.05) / (darker + 0.05)
    }
}
