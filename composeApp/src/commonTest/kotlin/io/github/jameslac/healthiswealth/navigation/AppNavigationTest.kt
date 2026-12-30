package io.github.jameslac.healthiswealth.navigation

import androidx.compose.runtime.mutableStateOf
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import io.github.jameslac.healthiswealth.core.designsystem.theme.AppThemeMode
import io.github.jameslac.healthiswealth.core.designsystem.theme.HealthPalettePreset
import io.github.jameslac.healthiswealth.core.designsystem.theme.SurfacePalettePreset
import io.github.jameslac.healthiswealth.core.domain.AppBuildInfo
import io.github.jameslac.healthiswealth.di.DataEntryMode
import io.github.jameslac.healthiswealth.di.DefaultAppContainer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.serialization.PolymorphicSerializer
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

class AppNavigationTest {

    @Test
    fun topLevelDestinationsReserveFiveSlotsAndShowActiveMilestoneOneTabs() {
        assertEquals(
            listOf(
                TopLevelDestination.Today,
                TopLevelDestination.Trends,
                TopLevelDestination.Coach,
                TopLevelDestination.Challenges,
                TopLevelDestination.Settings
            ),
            TopLevelDestination.entries
        )
        assertEquals(
            listOf(
                TopLevelDestination.Today,
                TopLevelDestination.Trends,
                TopLevelDestination.Settings
            ),
            TopLevelDestination.visibleDestinations
        )
        assertEquals("Milestone 4", TopLevelDestination.Coach.plannedMilestone)
        assertEquals("Milestone 5", TopLevelDestination.Challenges.plannedMilestone)

        for (destination in TopLevelDestination.entries) {
            assertEquals(destination, TopLevelDestination.fromRoute(destination.rootRoute))
        }
        assertNull(TopLevelDestination.fromRoute(OnboardingRoute))
        assertNull(TopLevelDestination.fromRoute(MetricDetailRoute("overnight_hrv")))
        assertNull(TopLevelDestination.fromRoute(WorkoutDetailRoute("workout_tempo_run")))
    }

    @Test
    fun polymorphicNavKeySerializationRoundTripsAllAppRoutesForIosAndAndroid() {
        val json = Json {
            serializersModule = AppRoutesSerializersModule
        }
        val listSerializer = ListSerializer(PolymorphicSerializer(NavKey::class))
        val allRoutes: List<NavKey> = listOf(
            OnboardingRoute,
            TodayRoute,
            TrendsRoute,
            CoachRoute,
            ChallengesRoute,
            SettingsRoute,
            MetricDetailRoute(metricId = "overnight_hrv"),
            WorkoutDetailRoute(workoutId = "workout_tempo_run")
        )

        val encoded = json.encodeToString(listSerializer, allRoutes)
        val decoded = json.decodeFromString(listSerializer, encoded)

        assertEquals(allRoutes, decoded)
    }

    @Test
    fun perTabBackStacksPreserveDrillDownsReselectToRootAndExitThroughToday() {
        val navState = createTestNavigationState()
        val navigator = AppNavigator(navState)

        assertEquals(TopLevelDestination.Today, navState.selectedDestination)
        assertEquals(TodayRoute, navState.currentRoute)
        assertFalse(navState.canNavigateBack)

        // Drill down on Today
        val recoveryDetail = MetricDetailRoute("daily_recovery")
        navigator.navigate(recoveryDetail)
        assertEquals(recoveryDetail, navState.currentRoute)
        assertTrue(navState.canNavigateBack)

        // Switch to Trends and push a workout detail
        navigator.selectTab(TopLevelDestination.Trends)
        assertEquals(TrendsRoute, navState.currentRoute)
        assertEquals(
            listOf(TopLevelDestination.Today, TopLevelDestination.Trends),
            navState.activeDestinationsInUse()
        )
        val workoutDetail = WorkoutDetailRoute("workout_tempo_run")
        navigator.navigate(workoutDetail)
        assertEquals(workoutDetail, navState.currentRoute)

        // Switch to Settings — both Today and Trends drill-downs stay intact
        navigator.selectTab(TopLevelDestination.Settings)
        assertEquals(SettingsRoute, navState.currentRoute)
        assertEquals(
            listOf<NavKey>(TodayRoute, recoveryDetail),
            navState.backStacks.getValue(TopLevelDestination.Today).toList()
        )
        assertEquals(
            listOf<NavKey>(TrendsRoute, workoutDetail),
            navState.backStacks.getValue(TopLevelDestination.Trends).toList()
        )

        // Return to Trends -> still on workoutDetail; reselecting Trends pops to TrendsRoute root
        navigator.selectTab(TopLevelDestination.Trends)
        assertEquals(workoutDetail, navState.currentRoute)
        navigator.selectTab(TopLevelDestination.Trends)
        assertEquals(TrendsRoute, navState.currentRoute)
        // Today's drill-down remains untouched
        assertEquals(
            listOf<NavKey>(TodayRoute, recoveryDetail),
            navState.backStacks.getValue(TopLevelDestination.Today).toList()
        )

        // Back from Trends root exits through Today (restoring Today's active drill-down)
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
    fun chromelessOnboardingHidesShellChromeAndRestoresUnderlyingTabOnBackOrCompletion() {
        val navState = createTestNavigationState()
        val navigator = AppNavigator(navState)

        navigator.selectTab(TopLevelDestination.Settings)
        assertTrue(navState.shouldShowNavigationChrome)

        navigator.openOnboarding()
        assertTrue(navState.isOnboardingActive)
        assertFalse(navState.shouldShowNavigationChrome)
        assertEquals(OnboardingRoute, navState.currentRoute)
        assertTrue(navState.canNavigateBack)

        // Dismissing via back returns to Settings with chrome restored
        assertTrue(navigator.goBack())
        assertFalse(navState.isOnboardingActive)
        assertTrue(navState.shouldShowNavigationChrome)
        assertEquals(TopLevelDestination.Settings, navState.selectedDestination)

        // Completing onboarding transitions to Today
        navigator.navigate(OnboardingRoute)
        assertTrue(navState.isOnboardingActive)
        navigator.completeOnboarding(TopLevelDestination.Today)
        assertFalse(navState.isOnboardingActive)
        assertTrue(navState.shouldShowNavigationChrome)
        assertEquals(TopLevelDestination.Today, navState.selectedDestination)
    }

    @Test
    fun appContainerRepositoriesUpdateThemeAndOnboardingSessionDeterministically() {
        val container = DefaultAppContainer(
            buildInfo = AppBuildInfo(
                appName = "Health is Wealth",
                versionName = "0.1.0",
                versionCode = 42,
                buildType = "debug"
            ),
            applicationId = "io.github.jameslac.healthiswealth.debug"
        )

        container.themeSettingsRepository.setThemeMode(AppThemeMode.Dark)
        container.themeSettingsRepository.setSurfacePreset(SurfacePalettePreset.Midnight)
        container.themeSettingsRepository.setHealthPalettePreset(HealthPalettePreset.Horizon)

        val updatedTheme = container.themeSettingsRepository.settings.value
        assertEquals(AppThemeMode.Dark, updatedTheme.themeMode)
        assertEquals(SurfacePalettePreset.Midnight, updatedTheme.surfacePreset)
        assertEquals(HealthPalettePreset.Horizon, updatedTheme.healthPalettePreset)

        assertEquals(
            DataEntryMode.DemoData,
            container.onboardingSessionRepository.state.value.entryMode
        )
        container.onboardingSessionRepository.chooseConnectWearablePreview()
        val onboarding = container.onboardingSessionRepository.state.value
        assertEquals(DataEntryMode.WearablePreview, onboarding.entryMode)
        assertTrue(onboarding.hasCompletedWelcomeInSession)
    }

    private fun createTestNavigationState(
        startDestination: TopLevelDestination = TopLevelDestination.Today,
        startInOnboarding: Boolean = false
    ): AppNavigationState = AppNavigationState(
        startDestination = startDestination,
        selectedDestinationNameState = mutableStateOf(startDestination.name),
        isOnboardingActiveState = mutableStateOf(startInOnboarding),
        backStacks = TopLevelDestination.entries.associateWith { destination ->
            NavBackStack(destination.rootRoute)
        },
        onboardingStack = NavBackStack(OnboardingRoute)
    )
}
