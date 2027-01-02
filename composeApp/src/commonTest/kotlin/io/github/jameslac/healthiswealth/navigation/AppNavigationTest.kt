package io.github.jameslac.healthiswealth.navigation

import androidx.compose.runtime.mutableStateOf
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import io.github.jameslac.healthiswealth.core.designsystem.theme.AppThemeMode
import io.github.jameslac.healthiswealth.core.designsystem.theme.HealthPalettePreset
import io.github.jameslac.healthiswealth.core.designsystem.theme.SurfacePalettePreset
import io.github.jameslac.healthiswealth.core.designsystem.theme.TodayLayoutPreset
import io.github.jameslac.healthiswealth.core.domain.AppBuildInfo
import io.github.jameslac.healthiswealth.core.domain.model.profile.QuickStatMetricIds
import io.github.jameslac.healthiswealth.di.DataEntryMode
import io.github.jameslac.healthiswealth.di.DefaultAppContainer
import io.github.jameslac.healthiswealth.feature.dashboard.DashboardPreviewMode
import io.github.jameslac.healthiswealth.screens.DEFAULT_DEMO_QUICK_STATS
import io.github.jameslac.healthiswealth.screens.LiveRepositoryDrillDownResolver
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.serialization.PolymorphicSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

class AppNavigationTest {

    @Test
    fun topLevelDestinationsReserveFiveSlotsWithTodayTrendsAndMoreVisible() {
        assertEquals(
            listOf(
                TopLevelDestination.Today,
                TopLevelDestination.Trends,
                TopLevelDestination.Coach,
                TopLevelDestination.Challenges,
                TopLevelDestination.More
            ),
            TopLevelDestination.entries
        )
        assertEquals(
            listOf(
                TopLevelDestination.Today,
                TopLevelDestination.Trends,
                TopLevelDestination.More
            ),
            TopLevelDestination.visibleDestinations
        )
        assertEquals("Milestone 4", TopLevelDestination.Coach.plannedMilestone)
        assertEquals("Milestone 5", TopLevelDestination.Challenges.plannedMilestone)

        for (destination in TopLevelDestination.entries) {
            assertEquals(destination, TopLevelDestination.fromRoute(destination.rootRoute))
        }
        assertNull(TopLevelDestination.fromRoute(OnboardingRoute))
        assertNull(TopLevelDestination.fromRoute(SettingsRoute))
        assertNull(TopLevelDestination.fromRoute(SettingsAppearanceRoute))
        assertNull(TopLevelDestination.fromRoute(MoreSectionRoute(MoreSectionId.WorkoutLog)))
        assertNull(TopLevelDestination.fromRoute(MetricDetailRoute("overnight_hrv")))
        assertNull(TopLevelDestination.fromRoute(WorkoutDetailRoute("workout_tempo_run")))
    }

    @Test
    fun polymorphicNavKeySerializationRoundTripsAllAppRoutesForIosAndAndroid() {
        val json = Json {
            serializersModule = AppRoutesSerializersModule
        }
        val listSerializer = ListSerializer(PolymorphicSerializer(NavKey::class))
        val allRoutes: List<NavKey> = buildList {
            add(OnboardingRoute)
            add(TodayRoute)
            add(TrendsRoute)
            add(CoachRoute)
            add(ChallengesRoute)
            add(MoreRoute)
            for (section in MoreSectionId.entries) {
                add(MoreSectionRoute(sectionId = section))
            }
            add(SettingsRoute)
            add(SettingsAppearanceRoute)
            add(SettingsDataOnboardingRoute)
            add(SettingsUpdatesRoute)
            add(SettingsAboutRoute)
            add(MetricDetailRoute(metricId = "overnight_hrv"))
            add(WorkoutDetailRoute(workoutId = "workout_tempo_run"))
        }

        val encoded = json.encodeToString(listSerializer, allRoutes)
        val decoded = json.decodeFromString(listSerializer, encoded)

        assertEquals(allRoutes, decoded)
    }

    @Test
    fun perTabBackStacksPreserveThreeLevelMoreDrillDownsReselectToRootAndExitThroughToday() {
        val navState = createTestNavigationState()
        val navigator = AppNavigator(navState)

        assertEquals(TopLevelDestination.Today, navState.selectedDestination)
        assertEquals(TodayRoute, navState.currentRoute)
        assertFalse(navState.canNavigateBack)

        // Drill down on Today (e.g. from tapping a metric card or top-bar quick-stat pill)
        val recoveryDetail = MetricDetailRoute("daily_recovery")
        navigator.navigate(recoveryDetail)
        assertEquals(recoveryDetail, navState.currentRoute)
        assertTrue(navState.canNavigateBack)

        // Switch to More and drill 2 levels deep: MoreRoute -> WorkoutLog -> WorkoutDetailRoute
        navigator.selectTab(TopLevelDestination.More)
        assertEquals(MoreRoute, navState.currentRoute)
        assertEquals(
            listOf(TopLevelDestination.Today, TopLevelDestination.More),
            navState.activeDestinationsInUse()
        )
        val workoutLogSection = MoreSectionRoute(MoreSectionId.WorkoutLog)
        val workoutDetail = WorkoutDetailRoute("workout_tempo_run")
        navigator.navigate(workoutLogSection)
        navigator.navigate(workoutDetail)
        assertEquals(
            listOf<NavKey>(MoreRoute, workoutLogSection, workoutDetail),
            navState.backStacks.getValue(TopLevelDestination.More).toList()
        )

        // Switch to Trends — both Today and More drill-downs stay intact
        navigator.selectTab(TopLevelDestination.Trends)
        assertEquals(TrendsRoute, navState.currentRoute)
        assertEquals(
            listOf<NavKey>(TodayRoute, recoveryDetail),
            navState.backStacks.getValue(TopLevelDestination.Today).toList()
        )
        assertEquals(
            listOf<NavKey>(MoreRoute, workoutLogSection, workoutDetail),
            navState.backStacks.getValue(TopLevelDestination.More).toList()
        )

        // Return to More -> still on workoutDetail; reselecting More pops all the way to MoreRoute
        navigator.selectTab(TopLevelDestination.More)
        assertEquals(workoutDetail, navState.currentRoute)
        navigator.selectTab(TopLevelDestination.More)
        assertEquals(MoreRoute, navState.currentRoute)

        // Back from More root exits through Today (restoring Today's active drill-down)
        assertTrue(navigator.goBack())
        assertEquals(TopLevelDestination.Today, navState.selectedDestination)
        assertEquals(recoveryDetail, navState.currentRoute)

        // Back on Today pops recoveryDetail -> TodayRoute -> false at root
        assertTrue(navigator.goBack())
        assertEquals(TodayRoute, navState.currentRoute)
        assertFalse(navState.canNavigateBack)
        assertFalse(navigator.goBack())
    }

    @Test
    fun topBarSettingsFlowSupportsSubMenusAndReturnsCleanlyToUnderlyingTab() {
        val navState = createTestNavigationState()
        val navigator = AppNavigator(navState)

        navigator.selectTab(TopLevelDestination.More)
        val vitalsSection = MoreSectionRoute(MoreSectionId.VitalsCatalog)
        navigator.navigate(vitalsSection)
        assertTrue(navState.shouldShowPersistentTopBar)
        assertEquals(TopLevelDestination.More, navState.highlightedTabDestination)

        // Tap top-right Settings icon
        navigator.openSettings()
        assertTrue(navState.isSettingsActive)
        assertFalse(navState.shouldShowPersistentTopBar)
        assertTrue(navState.shouldShowNavigationChrome)
        assertNull(navState.highlightedTabDestination)
        assertEquals(SettingsRoute, navState.currentRoute)

        // Drill into Appearance sub-menu, then pop back to Settings index
        navigator.navigate(SettingsAppearanceRoute)
        assertEquals(SettingsAppearanceRoute, navState.currentRoute)
        assertTrue(navigator.goBack())
        assertEquals(SettingsRoute, navState.currentRoute)
        assertTrue(navState.isSettingsActive)

        // Drill into Data & Onboarding -> open chromeless Onboarding -> Back returns to sub-menu
        navigator.navigate(SettingsDataOnboardingRoute)
        assertEquals(SettingsDataOnboardingRoute, navState.currentRoute)
        navigator.openOnboarding()
        assertTrue(navState.isOnboardingActive)
        assertFalse(navState.shouldShowNavigationChrome)
        assertFalse(navState.shouldShowPersistentTopBar)
        assertEquals(OnboardingRoute, navState.currentRoute)
        assertTrue(navigator.goBack())
        assertFalse(navState.isOnboardingActive)
        assertTrue(navState.isSettingsActive)
        assertEquals(SettingsDataOnboardingRoute, navState.currentRoute)

        // Tapping More tab on the bar/rail while inside Settings exits Settings back to More's state
        navigator.selectTab(TopLevelDestination.More)
        assertFalse(navState.isSettingsActive)
        assertTrue(navState.shouldShowPersistentTopBar)
        assertEquals(TopLevelDestination.More, navState.highlightedTabDestination)
        assertEquals(vitalsSection, navState.currentRoute)
        assertEquals(listOf<NavKey>(SettingsRoute), navState.settingsStack.toList())

        // Re-open Settings -> Back from SettingsRoute root also returns directly to More
        navigator.openSettings()
        assertEquals(SettingsRoute, navState.currentRoute)
        assertTrue(navigator.goBack())
        assertFalse(navState.isSettingsActive)
        assertEquals(vitalsSection, navState.currentRoute)
    }

    @Test
    fun completingOnboardingClosesSettingsOverlayAndLandsOnTargetTab() {
        val navState = createTestNavigationState()
        val navigator = AppNavigator(navState)

        navigator.selectTab(TopLevelDestination.Trends)
        navigator.openSettings()
        navigator.navigate(SettingsDataOnboardingRoute)
        navigator.openOnboarding()

        navigator.completeOnboarding(TopLevelDestination.Today)
        assertFalse(navState.isOnboardingActive)
        assertFalse(navState.isSettingsActive)
        assertTrue(navState.shouldShowNavigationChrome)
        assertTrue(navState.shouldShowPersistentTopBar)
        assertEquals(TopLevelDestination.Today, navState.selectedDestination)
    }

    @Test
    fun defaultDemoQuickStatsAndAppContainerRepositoriesBehaveDeterministically() {
        assertEquals(4, DEFAULT_DEMO_QUICK_STATS.size)
        assertEquals(
            DEFAULT_DEMO_QUICK_STATS.size,
            DEFAULT_DEMO_QUICK_STATS.map { it.metricId }.toSet().size
        )
        for (badge in DEFAULT_DEMO_QUICK_STATS) {
            assertTrue(badge.shortLabel.isNotBlank())
            assertTrue(badge.value.isNotBlank())
        }

        val container = DefaultAppContainer(
            buildInfo = AppBuildInfo(
                appName = "Health is Wealth",
                versionName = "0.1.0",
                versionCode = 42,
                buildType = "debug"
            ),
            applicationId = "io.github.jameslac.healthiswealth.debug"
        )

        assertEquals(
            TodayLayoutPreset.Chrono,
            container.themeSettingsRepository.settings.value.todayLayoutPreset
        )

        container.themeSettingsRepository.setThemeMode(AppThemeMode.Dark)
        container.themeSettingsRepository.setSurfacePreset(SurfacePalettePreset.Midnight)
        container.themeSettingsRepository.setHealthPalettePreset(HealthPalettePreset.Horizon)
        container.themeSettingsRepository.setTodayLayoutPreset(TodayLayoutPreset.Editorial)

        val updatedTheme = container.themeSettingsRepository.settings.value
        assertEquals(AppThemeMode.Dark, updatedTheme.themeMode)
        assertEquals(SurfacePalettePreset.Midnight, updatedTheme.surfacePreset)
        assertEquals(HealthPalettePreset.Horizon, updatedTheme.healthPalettePreset)
        assertEquals(TodayLayoutPreset.Editorial, updatedTheme.todayLayoutPreset)

        assertEquals(
            DataEntryMode.DemoData,
            container.onboardingSessionRepository.state.value.entryMode
        )
        container.onboardingSessionRepository.chooseConnectWearablePreview()
        container.onboardingSessionRepository.setDashboardPreviewMode(DashboardPreviewMode.SyncError)
        val onboarding = container.onboardingSessionRepository.state.value
        assertEquals(DataEntryMode.WearablePreview, onboarding.entryMode)
        assertTrue(onboarding.hasCompletedWelcomeInSession)
        assertEquals(DashboardPreviewMode.SyncError, onboarding.dashboardPreviewMode)
    }

    @Test
    fun liveRepositoryDrillDownResolverResolvesCanonicalVendorAndWorkoutIds() = runTest {
        val container = DefaultAppContainer(
            buildInfo = AppBuildInfo(
                appName = "Health is Wealth",
                versionName = "0.1.0",
                versionCode = 42,
                buildType = "debug"
            ),
            applicationId = "io.github.jameslac.healthiswealth.debug"
        )
        val repo = container.demoHealthRepository
        val profile = repo.athleteProfile.value
        val snapshot = repo.getDailySnapshot(LocalDate(2027, 1, 1))

        val catalog = LiveRepositoryDrillDownResolver.buildCatalogMetrics(snapshot, profile)
        assertTrue(catalog.any { it.id == QuickStatMetricIds.DAILY_RECOVERY })
        assertTrue(catalog.any { it.id == QuickStatMetricIds.OVERNIGHT_HRV })

        val vendorId = snapshot.vendorMetrics.first().id
        val resolvedVendor = LiveRepositoryDrillDownResolver.resolveMetricById(vendorId, snapshot, profile)
        assertNotNull(resolvedVendor)
        assertEquals(vendorId, resolvedVendor.id)

        val workout = snapshot.workouts.first()
        val mappedWorkout = LiveRepositoryDrillDownResolver.mapWorkoutSample(workout, profile)
        assertEquals(workout.id, mappedWorkout.id)
        assertTrue(mappedWorkout.detailNotes.contains("HR Zones"))
    }

    private fun createTestNavigationState(
        startDestination: TopLevelDestination = TopLevelDestination.Today,
        startInOnboarding: Boolean = false
    ): AppNavigationState = AppNavigationState(
        startDestination = startDestination,
        selectedDestinationNameState = mutableStateOf(startDestination.name),
        isSettingsActiveState = mutableStateOf(false),
        isOnboardingActiveState = mutableStateOf(startInOnboarding),
        backStacks = TopLevelDestination.entries.associateWith { destination ->
            NavBackStack(destination.rootRoute)
        },
        settingsStack = NavBackStack(SettingsRoute),
        onboardingStack = NavBackStack(OnboardingRoute)
    )
}
