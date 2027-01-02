package io.github.jameslac.healthiswealth.feature.dashboard

import io.github.jameslac.healthiswealth.core.domain.demo.DemoVendorProfile
import io.github.jameslac.healthiswealth.core.domain.demo.FakeHealthRepository
import io.github.jameslac.healthiswealth.core.domain.model.profile.AthleteProfile
import io.github.jameslac.healthiswealth.core.domain.model.profile.QuickStatMetricIds
import io.github.jameslac.healthiswealth.core.domain.model.profile.UnitPreferences
import io.github.jameslac.healthiswealth.feature.dashboard.drilldown.MetricCompanionChartUiModel
import io.github.jameslac.healthiswealth.feature.dashboard.drilldown.MetricDetailBodyState
import io.github.jameslac.healthiswealth.feature.dashboard.drilldown.MetricDetailViewModel
import io.github.jameslac.healthiswealth.feature.dashboard.drilldown.TrendWindow
import io.github.jameslac.healthiswealth.feature.dashboard.drilldown.TrendsViewModel
import io.github.jameslac.healthiswealth.feature.dashboard.drilldown.WorkoutDetailUiState
import io.github.jameslac.healthiswealth.feature.dashboard.drilldown.WorkoutDetailViewModel
import io.github.jameslac.healthiswealth.feature.dashboard.drilldown.WorkoutLogViewModel
import io.github.jameslac.healthiswealth.feature.dashboard.drilldown.WorkoutSportFilter
import io.github.jameslac.healthiswealth.feature.dashboard.drilldown.WorkoutStreamKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class DrillDownAndTrendsTest {

    @Test
    fun metricDetailSwitchesAcross7d30d90dAndHandlesPartialThirtyDayBackfillsGracefully() = runTest {
        val anchor = LocalDate(2027, 1, 1)
        val ninetyDayRepo = FakeHealthRepository(
            anchorDate = anchor,
            historyDays = FakeHealthRepository.EXTENDED_HISTORY_DAYS
        )
        val vm = MetricDetailViewModel(
            metricId = QuickStatMetricIds.VO2_MAX,
            healthRepository = ninetyDayRepo,
            initialWindow = TrendWindow.SEVEN_DAYS,
            coroutineScope = backgroundScope
        )
        val job = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.uiState.collect {} }

        val sevenDay = assertIs<MetricDetailBodyState.Ready>(
            vm.uiState.first { it.body is MetricDetailBodyState.Ready }.body
        )
        assertEquals(7, sevenDay.trendPoints.size)
        assertEquals(7, sevenDay.dailyBreakdown.size)

        vm.selectWindow(TrendWindow.THIRTY_DAYS)
        val thirtyDay = assertIs<MetricDetailBodyState.Ready>(
            vm.uiState.first {
                it.selectedWindow == TrendWindow.THIRTY_DAYS &&
                    (it.body as? MetricDetailBodyState.Ready)?.trendPoints?.size == 30
            }.body
        )
        assertEquals(30, thirtyDay.trendPoints.size)

        vm.selectWindow(TrendWindow.NINETY_DAYS)
        val ninetyDay = assertIs<MetricDetailBodyState.Ready>(
            vm.uiState.first {
                it.selectedWindow == TrendWindow.NINETY_DAYS &&
                    (it.body as? MetricDetailBodyState.Ready)?.trendPoints?.size == 90
            }.body
        )
        assertEquals(90, ninetyDay.trendPoints.size)
        assertEquals(90, ninetyDay.dailyBreakdown.size)
        // Macrocycle progression produces distinct 7D vs 90D window averages for VO2max
        assertNotEquals(sevenDay.comparisonCells[1].value, ninetyDay.comparisonCells[1].value)

        // Partial (< 90d) feed reports 30 of 90 days recorded without fabricating readings
        val partialRepo = FakeHealthRepository(anchorDate = anchor, historyDays = 30)
        val partialVm = MetricDetailViewModel(
            metricId = QuickStatMetricIds.OVERNIGHT_HRV,
            healthRepository = partialRepo,
            initialWindow = TrendWindow.NINETY_DAYS,
            coroutineScope = backgroundScope
        )
        val partialJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            partialVm.uiState.collect {}
        }
        val partialBody = assertIs<MetricDetailBodyState.Ready>(
            partialVm.uiState.first { it.body is MetricDetailBodyState.Ready }.body
        )
        assertEquals(90, partialBody.trendPoints.size)
        assertEquals(30, partialBody.trendPoints.count { it.value != null })
        assertEquals(60, partialBody.trendPoints.count { it.value == null })
        assertEquals(30, partialBody.dailyBreakdown.size)
        assertTrue(partialBody.trendCalloutText.contains("30/90d"))

        job.cancel()
        partialJob.cancel()
    }

    @Test
    fun historicalAnchorDatePreservesPastSleepHypnogramAndVendorIntradayCurvesAndJumpsToToday() = runTest {
        val anchor = LocalDate(2027, 1, 1)
        val repo = FakeHealthRepository(
            initialVendorProfile = DemoVendorProfile.GARMIN_AND_APPLE_HEALTH_OVERLAP,
            anchorDate = anchor,
            historyDays = FakeHealthRepository.EXTENDED_HISTORY_DAYS
        )

        // 1. Sleep detail anchored to Dec 28 (nap day) exposes 4-lane hypnogram + nap callout + Merged badge
        val sleepVm = MetricDetailViewModel(
            metricId = QuickStatMetricIds.SLEEP_DURATION,
            healthRepository = repo,
            initialAnchorDateIso = "2026-12-28",
            coroutineScope = backgroundScope
        )
        val sleepJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { sleepVm.uiState.collect {} }
        val pastSleep = assertIs<MetricDetailBodyState.Ready>(
            sleepVm.uiState.first { it.body is MetricDetailBodyState.Ready }.body
        )
        assertTrue(pastSleep.isHistoricalAnchor)
        assertEquals(LocalDate(2026, 12, 28), pastSleep.anchorDate)
        val hypnogram = assertIs<MetricCompanionChartUiModel.SleepHypnogram>(pastSleep.companionChart)
        assertTrue(hypnogram.blocks.size >= 10)
        assertNotNull(hypnogram.napCallout)
        assertTrue(pastSleep.dailyBreakdown.first().sourceBadge.contains("Merged"))

        sleepVm.jumpToLatestDate()
        val latestSleep = assertIs<MetricDetailBodyState.Ready>(
            sleepVm.uiState.first { (it.body as? MetricDetailBodyState.Ready)?.anchorDate == anchor }.body
        )
        assertFalse(latestSleep.isHistoricalAnchor)

        // 2. Date-suffixed Garmin Body Battery ID resolves full 30d series + 24h IntradayCurve
        val bbVm = MetricDetailViewModel(
            metricId = "garmin-bb-2026-12-24",
            healthRepository = repo,
            initialAnchorDateIso = "2026-12-24",
            coroutineScope = backgroundScope
        )
        val bbJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { bbVm.uiState.collect {} }
        val bbBody = assertIs<MetricDetailBodyState.Ready>(
            bbVm.uiState.first { it.body is MetricDetailBodyState.Ready }.body
        )
        assertEquals("Body Battery", bbBody.title)
        assertEquals(30, bbBody.trendPoints.count { it.value != null })
        val curve = assertIs<MetricCompanionChartUiModel.IntradayCurve>(bbBody.companionChart)
        assertEquals(25, curve.points.size)

        sleepJob.cancel()
        bbJob.cancel()
    }

    @Test
    fun trendsWorkoutLogAndWorkoutDetailAdaptAcrossVendorProfilesAndImperialUnits() = runTest {
        val anchor = LocalDate(2027, 1, 1)
        val repo = FakeHealthRepository(
            initialVendorProfile = DemoVendorProfile.GARMIN,
            initialAthleteProfile = AthleteProfile(unitPreferences = UnitPreferences.IMPERIAL),
            anchorDate = anchor,
            historyDays = FakeHealthRepository.EXTENDED_HISTORY_DAYS
        )

        val trendsVm = TrendsViewModel(healthRepository = repo, coroutineScope = backgroundScope)
        val trendsJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { trendsVm.uiState.collect {} }

        val garminTrends = trendsVm.uiState.first { !it.isLoading }
        assertEquals(3, garminTrends.groups.size)
        assertTrue(garminTrends.trainingVolumeSummary.contains("mi"))

        // Switch to Apple Health raw-only -> Vendor-Native group disappears cleanly
        repo.setVendorProfile(DemoVendorProfile.APPLE_HEALTH)
        val appleTrends = trendsVm.uiState.first { state ->
            !state.isLoading && state.groups.none { it.sectionTitle.contains("Vendor-Native") }
        }
        assertEquals(2, appleTrends.groups.size)

        // Workout Log filters by sport category
        val logVm = WorkoutLogViewModel(healthRepository = repo, coroutineScope = backgroundScope)
        val logJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { logVm.uiState.collect {} }
        val allLog = logVm.uiState.first { !it.isLoading }
        assertTrue(allLog.workouts.size > 20)
        assertTrue(allLog.availableFilters.contains(WorkoutSportFilter.CYCLING))

        logVm.selectFilter(WorkoutSportFilter.CYCLING)
        val rideLog = logVm.uiState.first { it.selectedFilter == WorkoutSportFilter.CYCLING }
        assertTrue(rideLog.workouts.isNotEmpty())
        assertTrue(rideLog.workouts.all { it.sportTag == "RIDE" })

        // Workout Detail exposes multi-stream IntradayCurve data, 5 HR zones, Imperial elevation/pace, & provenance
        val todayWorkoutId = repo.getDailySnapshot(anchor).workouts.first().id
        val detailVm = WorkoutDetailViewModel(
            workoutId = todayWorkoutId,
            healthRepository = repo,
            coroutineScope = backgroundScope
        )
        val detailJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { detailVm.uiState.collect {} }
        val detailReady = assertIs<WorkoutDetailUiState.Ready>(
            detailVm.uiState.first { it is WorkoutDetailUiState.Ready }
        )
        assertEquals(5, detailReady.zoneRows.size)
        assertTrue(detailReady.streams.any { it.kind == WorkoutStreamKind.HEART_RATE })
        assertTrue(detailReady.streams.any { it.kind == WorkoutStreamKind.POWER })
        assertTrue(detailReady.streams.any { it.kind == WorkoutStreamKind.CADENCE })
        assertTrue(detailReady.streams.any { it.kind == WorkoutStreamKind.ELEVATION })
        assertTrue(
            detailReady.summaryStats.any {
                it.value.endsWith("mi") && it.supportingText?.contains("/mi") == true
            }
        )
        assertTrue(detailReady.summaryStats.any { it.value.endsWith("ft") })
        assertTrue(detailReady.provenanceItems.isNotEmpty())

        trendsJob.cancel()
        logJob.cancel()
        detailJob.cancel()
    }
}
