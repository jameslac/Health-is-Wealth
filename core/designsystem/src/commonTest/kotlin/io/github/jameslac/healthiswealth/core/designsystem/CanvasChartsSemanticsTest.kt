package io.github.jameslac.healthiswealth.core.designsystem

import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertContentDescriptionContains
import androidx.compose.ui.test.click
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import io.github.jameslac.healthiswealth.core.designsystem.component.BaselineBandSpec
import io.github.jameslac.healthiswealth.core.designsystem.component.IntradayCurveChart
import io.github.jameslac.healthiswealth.core.designsystem.component.IntradayCurveChartOptions
import io.github.jameslac.healthiswealth.core.designsystem.component.IntradayCurvePoint
import io.github.jameslac.healthiswealth.core.designsystem.component.IntradayReferenceLine
import io.github.jameslac.healthiswealth.core.designsystem.component.LineTrendChart
import io.github.jameslac.healthiswealth.core.designsystem.component.LineTrendPoint
import io.github.jameslac.healthiswealth.core.designsystem.component.SleepStageBlock
import io.github.jameslac.healthiswealth.core.designsystem.component.SleepStageTimeline
import io.github.jameslac.healthiswealth.core.designsystem.component.SleepStageTimelineOptions
import io.github.jameslac.healthiswealth.core.designsystem.component.SleepStageTotalSummary
import io.github.jameslac.healthiswealth.core.designsystem.component.buildIntradayCurveSpeechSummary
import io.github.jameslac.healthiswealth.core.designsystem.component.buildLineTrendSpeechSummary
import io.github.jameslac.healthiswealth.core.designsystem.component.buildSleepTimelineSpeechSummary
import io.github.jameslac.healthiswealth.core.designsystem.component.computeChartScaleBounds
import io.github.jameslac.healthiswealth.core.designsystem.component.resolveNearestChartIndex
import io.github.jameslac.healthiswealth.core.designsystem.component.resolveNearestCurvePointIndex
import io.github.jameslac.healthiswealth.core.designsystem.component.resolveSleepStageBlockIndex
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthStatus
import io.github.jameslac.healthiswealth.core.designsystem.foundation.SleepStageType
import io.github.jameslac.healthiswealth.core.designsystem.foundation.StrokePatternCue
import io.github.jameslac.healthiswealth.core.designsystem.theme.HealthIsWealthTheme
import io.github.jameslac.healthiswealth.core.designsystem.theme.HealthTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class CanvasChartsSemanticsTest : PlatformUiTest() {

    @Test
    fun lineTrendChartExposesTalkBackVoiceOverSemanticsAndUpdatesStateOnTouchScrub() = runComposeUiTest {
        val points = listOf(
            LineTrendPoint("Dec 26", 51f, "51 ms", HealthStatus.Attention, "-11 ms vs 7d"),
            LineTrendPoint("Dec 27", 59f, "59 ms", HealthStatus.Optimal, "-3 ms vs 7d"),
            LineTrendPoint("Dec 28", null, "No record", HealthStatus.Neutral, "Unrecorded day"),
            LineTrendPoint("Dec 29", 63f, "63 ms", HealthStatus.Optimal, "+1 ms vs 7d"),
            LineTrendPoint("Jan 1", 66f, "66 ms", HealthStatus.Optimal, "+4 ms vs 7d", isHighlightedAnchor = true)
        )
        val band = BaselineBandSpec(low = 57f, high = 68f, label = "Personal band 57–68 ms")
        val summary = buildLineTrendSpeechSummary(
            metricTitle = "Overnight HRV",
            windowLabel = "7D",
            points = points,
            baselineBand = band
        )

        setContent {
            HealthIsWealthTheme(darkTheme = true) {
                LineTrendChart(
                    points = points,
                    accentColor = HealthTheme.colors.vitals.accent,
                    baselineBand = band,
                    accessibilitySummary = summary,
                    modifier = Modifier
                        .width(360.dp)
                        .testTag("hrv_trend_chart")
                )
            }
        }

        val chartNode = onNodeWithTag("hrv_trend_chart")
        chartNode.assertContentDescriptionContains(
            "Overnight HRV 7D trend chart (4 of 5 days recorded)",
            substring = true
        )
        chartNode.assertContentDescriptionContains("Anchor Jan 1: 66 ms", substring = true)
        chartNode.assertContentDescriptionContains("Personal band 57–68 ms (1 outside band)", substring = true)
        assertNull(chartNode.fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription))

        // Tap center of chart to inspect a data point and verify stateDescription populates
        chartNode.performTouchInput { click(center) }
        waitForIdle()
        val inspectedState = chartNode.fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription)
        assertNotNull(inspectedState)
        assertTrue(inspectedState.startsWith("Selected "))

        // Tap Reset in callout bar to clear inspection state
        onNodeWithText("Reset", useUnmergedTree = true).performClick()
        waitForIdle()
        assertNull(chartNode.fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription))
    }

    @Test
    fun sleepStageTimelineExposesHypnogramSemanticsNonColorLaneCodesAndTouchInspection() = runComposeUiTest {
        val blocks = listOf(
            SleepStageBlock(SleepStageType.Light, 0L, 3_600L, "22:45", "23:45", "1h 00m"),
            SleepStageBlock(SleepStageType.Deep, 3_600L, 9_000L, "23:45", "01:15", "1h 30m"),
            SleepStageBlock(SleepStageType.Awake, 9_000L, 10_200L, "01:15", "01:35", "20m"),
            SleepStageBlock(SleepStageType.Rem, 10_200L, 16_200L, "01:35", "03:15", "1h 40m"),
            SleepStageBlock(SleepStageType.Light, 16_200L, 28_800L, "03:15", "06:45", "3h 30m")
        )
        val totals = listOf(
            SleepStageTotalSummary(SleepStageType.Deep, "1h 30m"),
            SleepStageTotalSummary(SleepStageType.Rem, "1h 40m"),
            SleepStageTotalSummary(SleepStageType.Light, "4h 30m"),
            SleepStageTotalSummary(SleepStageType.Awake, "20m")
        )
        val summary = buildSleepTimelineSpeechSummary(
            sleepStartLabel = "22:45",
            wakeTimeLabel = "06:45",
            totalAsleepLabel = "7h 40m",
            stageTotals = totals,
            intervalCount = blocks.size
        )

        setContent {
            HealthIsWealthTheme(darkTheme = false) {
                SleepStageTimeline(
                    blocks = blocks,
                    sleepStartLabel = "22:45",
                    midSleepLabel = "02:45",
                    wakeTimeLabel = "06:45",
                    accessibilitySummary = summary,
                    options = SleepStageTimelineOptions(stageTotals = totals),
                    modifier = Modifier
                        .width(360.dp)
                        .testTag("sleep_hypnogram")
                )
            }
        }

        val timelineNode = onNodeWithTag("sleep_hypnogram")
        timelineNode.assertContentDescriptionContains("Sleep stage hypnogram: 7h 40m asleep", substring = true)
        timelineNode.assertContentDescriptionContains("Deep 1h 30m, REM 1h 40m", substring = true)

        // Verify all 4 non-color vertical lane short codes exist in the unmerged UI tree
        for (stage in SleepStageType.entries) {
            onNodeWithText(stage.shortCode, useUnmergedTree = true).assertExists()
        }

        timelineNode.performTouchInput { click(center) }
        waitForIdle()
        val stateDesc = timelineNode.fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription)
        assertNotNull(stateDesc)
        assertTrue(stateDesc.contains("Selected "))
    }

    @Test
    fun intradayCurveChartExposesExtremaAndReferenceLineSemantics() = runComposeUiTest {
        val points = listOf(
            IntradayCurvePoint(0.0f, "00:00", 60f, "60 / 100", "Sleep charge"),
            IntradayCurvePoint(0.3f, "07:00", 90f, "90 / 100", "Morning peak"),
            IntradayCurvePoint(0.7f, "17:00", 52f, "52 / 100", "Afternoon"),
            IntradayCurvePoint(1.0f, "24:00", 38f, "38 / 100", "End of day")
        )
        val refs = listOf(IntradayReferenceLine(50f, "Midpoint 50", StrokePatternCue.Dashed))
        val summary = buildIntradayCurveSpeechSummary("Body Battery", points, refs)

        setContent {
            HealthIsWealthTheme(darkTheme = true) {
                IntradayCurveChart(
                    points = points,
                    accentColor = HealthTheme.colors.recovery.accent,
                    accessibilitySummary = summary,
                    options = IntradayCurveChartOptions(
                        fixedScaleMin = 0f,
                        fixedScaleMax = 100f,
                        referenceLines = refs
                    ),
                    modifier = Modifier
                        .width(360.dp)
                        .testTag("intraday_curve")
                )
            }
        }

        val curveNode = onNodeWithTag("intraday_curve")
        curveNode.assertContentDescriptionContains("Peak 90 / 100 at 07:00", substring = true)
        curveNode.assertContentDescriptionContains("Low 38 / 100 at 24:00", substring = true)
        curveNode.assertContentDescriptionContains("Reference: Midpoint 50", substring = true)

        curveNode.performTouchInput { click(center) }
        waitForIdle()
        assertNotNull(curveNode.fetchSemanticsNode().config.getOrNull(SemanticsProperties.StateDescription))
    }

    @Test
    fun chartGeometryNormalizationAndBlankSummaryValidationHandleEdgeCases() {
        // Flat and empty series never divide by zero
        val emptyBounds = computeChartScaleBounds(emptyList())
        assertTrue(emptyBounds.span > 0f)
        assertEquals(0.5f, emptyBounds.normalize(50f))

        val flatBounds = computeChartScaleBounds(listOf(62f, 62f, 62f))
        assertTrue(flatBounds.max > 62f && flatBounds.min < 62f)
        assertEquals(0.5f, flatBounds.normalize(62f), 0.01f)

        // Index mapping clamps safely
        assertEquals(-1, resolveNearestChartIndex(0.5f, 0))
        assertEquals(0, resolveNearestChartIndex(0.8f, 1))
        assertEquals(0, resolveNearestChartIndex(-0.4f, 7))
        assertEquals(6, resolveNearestChartIndex(1.4f, 7))

        val blocks = listOf(
            SleepStageBlock(SleepStageType.Light, 0L, 1_000L, "22:00", "22:16", "16m"),
            SleepStageBlock(SleepStageType.Deep, 1_000L, 3_000L, "22:16", "22:50", "34m")
        )
        assertEquals(0, resolveSleepStageBlockIndex(0.2f, blocks, 3_000L))
        assertEquals(1, resolveSleepStageBlockIndex(0.8f, blocks, 3_000L))
        assertEquals(-1, resolveSleepStageBlockIndex(0.5f, emptyList(), 0L))

        val curvePts = listOf(
            IntradayCurvePoint(0.0f, "0:00", 120f, "120 bpm"),
            IntradayCurvePoint(0.8f, "38:00", 171f, "171 bpm")
        )
        assertEquals(1, resolveNearestCurvePointIndex(0.75f, curvePts))
        assertEquals(-1, resolveNearestCurvePointIndex(0.5f, emptyList()))

        // Blank accessibilitySummary is rejected
        assertFailsWith<IllegalArgumentException> {
            runComposeUiTest {
                setContent {
                    HealthIsWealthTheme {
                        LineTrendChart(
                            points = emptyList(),
                            accentColor = HealthTheme.colors.vitals.accent,
                            accessibilitySummary = "   "
                        )
                    }
                }
            }
        }
    }
}
