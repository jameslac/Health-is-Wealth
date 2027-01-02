package io.github.jameslac.healthiswealth.feature.dashboard

import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthStatus
import io.github.jameslac.healthiswealth.core.domain.demo.DemoVendorProfile
import io.github.jameslac.healthiswealth.core.domain.demo.FakeHealthRepository
import io.github.jameslac.healthiswealth.core.domain.model.profile.AthleteProfile
import io.github.jameslac.healthiswealth.core.domain.model.profile.QuickStatMetricIds
import io.github.jameslac.healthiswealth.core.domain.model.profile.UnitPreferences
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus

@OptIn(ExperimentalCoroutinesApi::class)
class TodayDashboardTest {

    @Test
    fun switchingAcrossAllFiveSyntheticProfilesAdaptsVendorSignalsSecondaryVitalsAndOverlapCleanly() = runTest {
        val anchorDate = LocalDate(2027, 1, 1)
        val repo = FakeHealthRepository(anchorDate = anchorDate)

        // 1. Garmin: Body Battery intraday sparkline + Stress bounded bar + Skin Temp present
        val garminState = mapForDate(repo, anchorDate)
        val garminReady = assertIs<TodayBodyState.Ready>(garminState.body)
        val garminVendor = assertNotNull(garminReady.vendorSignals)
        assertEquals(2, garminVendor.items.size)
        assertIs<VendorSignalVisualUiModel.IntradaySparkline>(garminVendor.items[0].visual)
        assertIs<VendorSignalVisualUiModel.BoundedBar>(garminVendor.items[1].visual)
        assertTrue(garminReady.secondaryVitals.any { it.label == "Skin Temp" })
        assertTrue(garminReady.hero.contributors.isNotEmpty())
        assertTrue(
            garminReady.hero.contributors.none {
                it.label.contains("vs. Baseline") || it.value.contains("vs need")
            }
        )
        assertNull(garminState.header?.overlapSummary)

        // 2. Polar: Nightly Recharge + zero-centered ANS Charge bar; Skin Temp automatically omitted
        repo.setVendorProfile(DemoVendorProfile.POLAR)
        val polarState = mapForDate(repo, anchorDate)
        val polarReady = assertIs<TodayBodyState.Ready>(polarState.body)
        val polarVendor = assertNotNull(polarReady.vendorSignals)
        assertEquals(4, polarVendor.items.size)
        assertTrue(polarVendor.items.any { it.visual is VendorSignalVisualUiModel.ZeroCenteredBar })
        assertFalse(
            polarReady.secondaryVitals.any { it.label == "Skin Temp" },
            "Expected Polar profile without skin-temp sensor data to omit Skin Temp chip."
        )

        // 3. Google Health: Daily Readiness + Weekly Cardio Load target bracket + Sleep Score + Resilience
        repo.setVendorProfile(DemoVendorProfile.GOOGLE_HEALTH)
        val googleState = mapForDate(repo, anchorDate)
        val googleReady = assertIs<TodayBodyState.Ready>(googleState.body)
        val googleVendor = assertNotNull(googleReady.vendorSignals)
        assertEquals(4, googleVendor.items.size)
        assertTrue(googleVendor.items.any { it.visual is VendorSignalVisualUiModel.TargetBracketBar })

        // 4. Apple Health (Raw Only): Vendor-Native Signals section is omitted cleanly while pillars synthesize
        repo.setVendorProfile(DemoVendorProfile.APPLE_HEALTH)
        val appleState = mapForDate(repo, anchorDate)
        val appleReady = assertIs<TodayBodyState.Ready>(appleState.body)
        assertNull(
            appleReady.vendorSignals,
            "Expected raw-only Apple Health profile to hide Vendor-Native Signals section cleanly."
        )
        assertNotNull(appleReady.hero.recovery.score)
        assertEquals(4, appleReady.coreVitals.size)

        // 5. Garmin + Apple Health Multi-Source Overlap: surfaces deduplicated overlap indicator
        repo.setVendorProfile(DemoVendorProfile.GARMIN_AND_APPLE_HEALTH_OVERLAP)
        val overlapState = mapForDate(repo, anchorDate)
        val overlapHeader = assertNotNull(overlapState.header)
        assertNotNull(overlapHeader.overlapSummary)
        assertTrue(overlapHeader.provenanceText.contains("overlaps merged"))
    }

    @Test
    fun dateNavigationUpdatesTodayBodyWhileTopBarQuickStatsRemainPinnedToLatestToday() = runTest {
        val anchorDate = LocalDate(2027, 1, 1)
        val repo = FakeHealthRepository(anchorDate = anchorDate)
        val previewMode = MutableStateFlow(DashboardPreviewMode.Live)
        val viewModel = TodayViewModel(
            healthRepository = repo,
            previewModeFlow = previewMode,
            coroutineScope = backgroundScope
        )

        val collectJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect {}
        }

        val initialTodayStats = TodayViewModel.observeTodayQuickStats(repo).first()
        val initialTodayState = viewModel.uiState.first { it.body is TodayBodyState.Ready }
        val initialHeader = assertNotNull(initialTodayState.header)
        assertEquals(anchorDate, initialHeader.selectedDate)
        assertFalse(initialHeader.canStepForward)
        assertFalse(initialHeader.isViewingPastDate)

        // Step back to Dec 24 (overreached training block in synthetic dataset)
        val overreachedDate = LocalDate(2026, 12, 24)
        viewModel.selectDate(overreachedDate)
        val pastState = viewModel.uiState.first { it.header?.selectedDate == overreachedDate }
        val pastHeader = assertNotNull(pastState.header)
        assertTrue(pastHeader.canStepForward)
        assertTrue(pastHeader.isViewingPastDate)
        val pastReady = assertIs<TodayBodyState.Ready>(pastState.body)
        val todayReady = assertIs<TodayBodyState.Ready>(initialTodayState.body)
        assertTrue(
            (pastReady.hero.recovery.score ?: 100) < (todayReady.hero.recovery.score ?: 0),
            "Expected Dec 24 overreached recovery score to be lower than Jan 1 peak recovery."
        )

        // Persistent top-bar Quick-Stats remain anchored to Today's (Jan 1) values!
        val topBarStatsDuringPastBrowse = TodayViewModel.observeTodayQuickStats(repo).first()
        assertEquals(initialTodayStats, topBarStatsDuringPastBrowse)

        // Step forward 1 day to Dec 25, then jump directly back to Today
        viewModel.stepNextDay()
        val dec25State = viewModel.uiState.first { it.header?.selectedDate == LocalDate(2026, 12, 25) }
        assertEquals(LocalDate(2026, 12, 25), dec25State.header?.selectedDate)

        viewModel.jumpToToday()
        val jumpedBackState = viewModel.uiState.first { it.header?.selectedDate == anchorDate }
        assertFalse(jumpedBackState.header!!.isViewingPastDate)

        collectJob.cancel()
    }

    @Test
    fun napDayEmptyOutOfRangeDatePreviewModesAndImperialUnitsRenderDeterministically() = runTest {
        val anchorDate = LocalDate(2027, 1, 1)
        val repo = FakeHealthRepository(
            anchorDate = anchorDate,
            initialAthleteProfile = AthleteProfile(
                unitPreferences = UnitPreferences.IMPERIAL,
                pinnedQuickStatMetricIds = QuickStatMetricIds.DEFAULT_PINNED_ORDER + listOf(
                    QuickStatMetricIds.SKIN_TEMP_DELTA,
                    QuickStatMetricIds.SPO2
                )
            )
        )

        // Dec 28 (index 25 in 30-day window) logs an afternoon recovery nap
        val napDate = LocalDate(2026, 12, 28)
        val napState = mapForDate(repo, napDate)
        val napReady = assertIs<TodayBodyState.Ready>(napState.body)
        assertTrue(napReady.secondaryVitals.any { it.value.contains("Nap") && it.isHighlighted })
        assertTrue(napReady.secondaryVitals.any { it.value.endsWith("°F") })
        assertTrue(napReady.coreVitals.any { it.deltaOrSubtext.contains("mi") })

        // QuickStatsMapper honors expanded pinned IDs and Fahrenheit unit preference
        val quickStats = QuickStatsMapper.mapTodayQuickStats(
            todaySnapshot = repo.getDailySnapshot(anchorDate),
            profile = repo.getAthleteProfile()
        )
        assertEquals(6, quickStats.size)
        assertTrue(quickStats.any { it.metricId == QuickStatMetricIds.SKIN_TEMP_DELTA && it.value.endsWith("°F") })

        // Out-of-window date (Dec 2, prior to 30d window) degrades gracefully to EmptyDay
        val outOfRangeDate = LocalDate(2026, 12, 2)
        val emptyState = mapForDate(repo, outOfRangeDate)
        assertIs<TodayBodyState.EmptyDay>(emptyState.body)

        // Loading and SyncError preview modes render expected states
        val loadingState = mapForDate(repo, anchorDate, previewMode = DashboardPreviewMode.Loading)
        assertIs<TodayBodyState.Loading>(loadingState.body)

        val errorState = mapForDate(repo, anchorDate, previewMode = DashboardPreviewMode.SyncError)
        val errorReady = assertIs<TodayBodyState.Ready>(errorState.body)
        assertNotNull(errorReady.syncErrorMessage)
        assertTrue(errorReady.coreVitals.all { it.status != HealthStatus.Neutral || it.value.isNotBlank() })
    }

    private suspend fun mapForDate(
        repo: FakeHealthRepository,
        date: LocalDate,
        previewMode: DashboardPreviewMode = DashboardPreviewMode.Live
    ): TodayUiState {
        val latest = repo.getLatestDate()
        val current = repo.getDailySnapshot(date)
        val trailing = repo.getSnapshotsInRange(date.minus(6, DateTimeUnit.DAY), date)
        return TodaySnapshotMapper.map(
            TodaySnapshotMapper.MappingInput(
                selectedDate = date,
                latestDate = latest,
                currentSnapshot = current,
                trailingSnapshots = trailing,
                profile = repo.getAthleteProfile(),
                connectedSources = repo.getConnectedSources(),
                previewMode = previewMode
            )
        )
    }
}
