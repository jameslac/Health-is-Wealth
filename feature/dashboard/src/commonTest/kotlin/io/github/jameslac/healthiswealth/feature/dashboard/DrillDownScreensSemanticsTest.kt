package io.github.jameslac.healthiswealth.feature.dashboard

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.v2.runComposeUiTest
import io.github.jameslac.healthiswealth.core.designsystem.theme.HealthIsWealthTheme
import io.github.jameslac.healthiswealth.core.domain.demo.FakeHealthRepository
import io.github.jameslac.healthiswealth.core.domain.model.profile.QuickStatMetricIds
import io.github.jameslac.healthiswealth.feature.dashboard.drilldown.MetricDetailMapper
import io.github.jameslac.healthiswealth.feature.dashboard.drilldown.TrendWindow
import io.github.jameslac.healthiswealth.feature.dashboard.drilldown.TrendsMapper
import io.github.jameslac.healthiswealth.feature.dashboard.drilldown.WorkoutDrillDownMapper
import io.github.jameslac.healthiswealth.feature.dashboard.drilldown.ui.MetricDetailScreen
import io.github.jameslac.healthiswealth.feature.dashboard.drilldown.ui.TrendsScreen
import io.github.jameslac.healthiswealth.feature.dashboard.drilldown.ui.WorkoutDetailScreen
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus

@OptIn(ExperimentalTestApi::class)
class DrillDownScreensSemanticsTest : PlatformUiTest() {

    @Test
    fun metricDetailScreenRendersSleepHypnogramSemanticsAndSwitchesTimeframes() = runComposeUiTest {
        val anchor = LocalDate(2027, 1, 1)
        val repo = FakeHealthRepository(anchorDate = anchor)
        val initialUiState = runBlocking {
            MetricDetailMapper.map(
                MetricDetailMapper.MappingInput(
                    metricId = QuickStatMetricIds.SLEEP_DURATION,
                    anchorDate = anchor,
                    latestDate = anchor,
                    window = TrendWindow.THIRTY_DAYS,
                    windowSnapshots = repo.getSnapshotsInRange(anchor.minus(29, DateTimeUnit.DAY), anchor),
                    priorSnapshots = emptyList(),
                    profile = repo.getAthleteProfile()
                )
            )
        }
        var selectedWindow = TrendWindow.THIRTY_DAYS

        setContent {
            HealthIsWealthTheme(darkTheme = true) {
                MetricDetailScreen(
                    uiState = initialUiState,
                    onSelectWindow = { selectedWindow = it },
                    onJumpToLatestDate = {},
                    onBack = {}
                )
            }
        }

        onNodeWithText("Sleep Duration & Stages").assertExists()
        onNodeWithContentDescription("Sleep stage hypnogram:", substring = true).assertExists()
        onNodeWithContentDescription("Sleep Duration & Stages 30D trend chart", substring = true).assertExists()

        onNodeWithText("90D").performClick()
        waitForIdle()
        assertEquals(TrendWindow.NINETY_DAYS, selectedWindow)
    }

    @Test
    fun trendsScreenExposesAccessibleChartSummariesAndCardActions() = runComposeUiTest {
        val anchor = LocalDate(2027, 1, 1)
        val repo = FakeHealthRepository(anchorDate = anchor)
        val trendsState = runBlocking {
            TrendsMapper.map(
                latestDate = anchor,
                window = TrendWindow.SEVEN_DAYS,
                windowSnapshots = repo.getSnapshotsInRange(anchor.minus(6, DateTimeUnit.DAY), anchor),
                priorSnapshots = emptyList(),
                profile = repo.getAthleteProfile(),
                connectedSources = repo.getConnectedSources()
            )
        }

        var clickedMetricId: String? = null
        setContent {
            HealthIsWealthTheme {
                TrendsScreen(
                    uiState = trendsState,
                    onSelectWindow = {},
                    onMetricClick = { clickedMetricId = it },
                    onWorkoutClick = {}
                )
            }
        }

        onNodeWithContentDescription("Recovery (7D):", substring = true)
            .performScrollTo()
            .performClick()
        waitForIdle()
        assertEquals(QuickStatMetricIds.DAILY_RECOVERY, clickedMetricId)
    }

    @Test
    fun workoutDetailScreenExposesHeartRateZoneAndStreamCurveSemantics() = runComposeUiTest {
        val anchor = LocalDate(2027, 1, 1)
        val repo = FakeHealthRepository(anchorDate = anchor)
        val workoutDetailState = runBlocking {
            val workout = repo.getDailySnapshot(anchor).workouts.first()
            WorkoutDrillDownMapper.mapWorkoutDetail(workout, workout.id, repo.getAthleteProfile())
        }

        setContent {
            HealthIsWealthTheme(darkTheme = true) {
                WorkoutDetailScreen(
                    uiState = workoutDetailState,
                    onBack = {}
                )
            }
        }

        onNodeWithText("Threshold Tempo Run").assertExists()
        onNodeWithContentDescription("Workout Heart Rate intraday curve", substring = true).assertExists()
        onNodeWithContentDescription("Heart-rate zone distribution:", substring = true).assertExists()

        // Scroll stream switcher into view and switch from Heart Rate -> Power
        onNodeWithText("Power")
            .performScrollTo()
            .performClick()
        waitForIdle()
        onNodeWithContentDescription("Workout Power intraday curve", substring = true).assertExists()
    }
}
