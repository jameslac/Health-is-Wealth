package io.github.jameslac.healthiswealth

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import io.github.jameslac.healthiswealth.core.designsystem.theme.AppThemeMode
import io.github.jameslac.healthiswealth.core.designsystem.theme.HealthIsWealthTheme
import io.github.jameslac.healthiswealth.core.designsystem.theme.HealthPalettePreset
import io.github.jameslac.healthiswealth.core.designsystem.theme.SurfacePalettePreset
import io.github.jameslac.healthiswealth.core.designsystem.theme.isDarkTheme
import io.github.jameslac.healthiswealth.core.domain.AppBuildInfo
import io.github.jameslac.healthiswealth.di.AppContainer
import io.github.jameslac.healthiswealth.di.DefaultAppContainer
import io.github.jameslac.healthiswealth.navigation.AdaptiveNavigationShell
import io.github.jameslac.healthiswealth.navigation.AppNavigator
import io.github.jameslac.healthiswealth.navigation.ChallengesRoute
import io.github.jameslac.healthiswealth.navigation.CoachRoute
import io.github.jameslac.healthiswealth.navigation.MetricDetailRoute
import io.github.jameslac.healthiswealth.navigation.MoreRoute
import io.github.jameslac.healthiswealth.navigation.MoreSectionRoute
import io.github.jameslac.healthiswealth.navigation.OnboardingRoute
import io.github.jameslac.healthiswealth.navigation.SettingsAboutRoute
import io.github.jameslac.healthiswealth.navigation.SettingsAppearanceRoute
import io.github.jameslac.healthiswealth.navigation.SettingsDataOnboardingRoute
import io.github.jameslac.healthiswealth.navigation.SettingsRoute
import io.github.jameslac.healthiswealth.navigation.SettingsUpdatesRoute
import io.github.jameslac.healthiswealth.navigation.TodayRoute
import io.github.jameslac.healthiswealth.navigation.TopLevelDestination
import io.github.jameslac.healthiswealth.navigation.TrendsRoute
import io.github.jameslac.healthiswealth.navigation.WorkoutDetailRoute
import io.github.jameslac.healthiswealth.navigation.rememberAppNavigationState
import io.github.jameslac.healthiswealth.screens.DEFAULT_DEMO_QUICK_STATS
import io.github.jameslac.healthiswealth.screens.MetricDetailShellScreen
import io.github.jameslac.healthiswealth.screens.MoreSectionShellScreen
import io.github.jameslac.healthiswealth.screens.MoreShellScreen
import io.github.jameslac.healthiswealth.screens.OnboardingScreen
import io.github.jameslac.healthiswealth.screens.ReservedDestinationShellScreen
import io.github.jameslac.healthiswealth.screens.TodayShellScreen
import io.github.jameslac.healthiswealth.screens.TrendsShellScreen
import io.github.jameslac.healthiswealth.screens.WorkoutDetailShellScreen
import io.github.jameslac.healthiswealth.settings.SettingsAboutScreen
import io.github.jameslac.healthiswealth.settings.SettingsAppearanceRouteScreen
import io.github.jameslac.healthiswealth.settings.SettingsDataOnboardingRouteScreen
import io.github.jameslac.healthiswealth.settings.SettingsRouteScreen
import io.github.jameslac.healthiswealth.settings.SettingsUpdatesScreen
import io.github.jameslac.healthiswealth.update.AppUpdater
import io.github.jameslac.healthiswealth.update.UnsupportedAppUpdater

/**
 * Shared Compose Multiplatform entrypoint wiring [AppContainer], [HealthIsWealthTheme],
 * type-safe Navigation 3 per-tab + Settings sub-menu back stacks, persistent quick-stat badges,
 * and the adaptive foldable bar/rail shell.
 */
@Composable
fun App(appContainer: AppContainer, modifier: Modifier = Modifier) {
    val themeSettings by appContainer.themeSettingsRepository.settings.collectAsState()
    val onboardingState by appContainer.onboardingSessionRepository.state.collectAsState()

    SyncThemeWithSaveableState(appContainer = appContainer)

    val navigationState = rememberAppNavigationState()
    val navigator = remember(navigationState) { AppNavigator(navigationState) }

    val navEntryProvider: (NavKey) -> NavEntry<NavKey> = remember(
        appContainer,
        navigator,
        onboardingState.entryMode
    ) {
        entryProvider {
            entry<OnboardingRoute> {
                OnboardingScreen(
                    appName = appContainer.buildInfo.appName,
                    onExploreDemoData = {
                        appContainer.onboardingSessionRepository.chooseDemoData()
                        navigator.completeOnboarding(TopLevelDestination.Today)
                    },
                    onConnectWearable = {
                        appContainer.onboardingSessionRepository.chooseConnectWearablePreview()
                        navigator.completeOnboarding(TopLevelDestination.Today)
                    },
                    onBack = { navigator.goBack() }
                )
            }
            entry<TodayRoute> {
                TodayShellScreen(
                    appName = appContainer.buildInfo.appName,
                    entryMode = onboardingState.entryMode,
                    onMetricClick = { metricId ->
                        navigator.navigate(MetricDetailRoute(metricId = metricId))
                    },
                    onOpenOnboarding = navigator::openOnboarding,
                    reselectEvents = navigator.reselectEvents
                )
            }
            entry<TrendsRoute> {
                TrendsShellScreen(
                    onMetricClick = { metricId ->
                        navigator.navigate(MetricDetailRoute(metricId = metricId))
                    },
                    onWorkoutClick = { workoutId ->
                        navigator.navigate(WorkoutDetailRoute(workoutId = workoutId))
                    },
                    reselectEvents = navigator.reselectEvents
                )
            }
            entry<CoachRoute> {
                ReservedDestinationShellScreen(
                    destination = TopLevelDestination.Coach,
                    onReturnToToday = { navigator.selectTab(TopLevelDestination.Today) }
                )
            }
            entry<ChallengesRoute> {
                ReservedDestinationShellScreen(
                    destination = TopLevelDestination.Challenges,
                    onReturnToToday = { navigator.selectTab(TopLevelDestination.Today) }
                )
            }
            entry<MoreRoute> {
                MoreShellScreen(
                    onSelectSection = { sectionId ->
                        navigator.navigate(MoreSectionRoute(sectionId = sectionId))
                    },
                    reselectEvents = navigator.reselectEvents
                )
            }
            entry<MoreSectionRoute> { route ->
                MoreSectionShellScreen(
                    sectionId = route.sectionId,
                    onMetricClick = { metricId ->
                        navigator.navigate(MetricDetailRoute(metricId = metricId))
                    },
                    onWorkoutClick = { workoutId ->
                        navigator.navigate(WorkoutDetailRoute(workoutId = workoutId))
                    },
                    onOpenOnboarding = navigator::openOnboarding,
                    onBack = { navigator.goBack() }
                )
            }
            entry<SettingsRoute> {
                SettingsRouteScreen(
                    appContainer = appContainer,
                    onSelectSubMenu = navigator::navigate,
                    onCloseSettings = { navigator.goBack() }
                )
            }
            entry<SettingsAppearanceRoute> {
                SettingsAppearanceRouteScreen(
                    appContainer = appContainer,
                    onBack = { navigator.goBack() }
                )
            }
            entry<SettingsDataOnboardingRoute> {
                SettingsDataOnboardingRouteScreen(
                    appContainer = appContainer,
                    onOpenOnboarding = navigator::openOnboarding,
                    onBack = { navigator.goBack() }
                )
            }
            entry<SettingsUpdatesRoute> {
                SettingsUpdatesScreen(
                    buildInfo = appContainer.buildInfo,
                    appUpdater = appContainer.appUpdater,
                    onBack = { navigator.goBack() }
                )
            }
            entry<SettingsAboutRoute> {
                SettingsAboutScreen(
                    buildInfo = appContainer.buildInfo,
                    applicationId = appContainer.applicationId,
                    onBack = { navigator.goBack() }
                )
            }
            entry<MetricDetailRoute> { route ->
                MetricDetailShellScreen(
                    metricId = route.metricId,
                    onBack = { navigator.goBack() }
                )
            }
            entry<WorkoutDetailRoute> { route ->
                WorkoutDetailShellScreen(
                    workoutId = route.workoutId,
                    onBack = { navigator.goBack() }
                )
            }
        }
    }

    HealthIsWealthTheme(
        darkTheme = themeSettings.themeMode.isDarkTheme(),
        surfacePreset = themeSettings.surfacePreset,
        healthPalettePreset = themeSettings.healthPalettePreset
    ) {
        AdaptiveNavigationShell(
            navigationState = navigationState,
            navigator = navigator,
            quickStats = DEFAULT_DEMO_QUICK_STATS,
            entryProvider = navEntryProvider,
            modifier = modifier
        )
    }
}

/**
 * Convenience overload constructing a [DefaultAppContainer] for previews and lightweight callers.
 */
@Composable
fun App(
    buildInfo: AppBuildInfo,
    applicationId: String,
    modifier: Modifier = Modifier,
    appUpdater: AppUpdater = UnsupportedAppUpdater
) {
    val container = remember(buildInfo, applicationId, appUpdater) {
        DefaultAppContainer(
            buildInfo = buildInfo,
            applicationId = applicationId,
            appUpdater = appUpdater
        )
    }
    App(
        appContainer = container,
        modifier = modifier
    )
}

/**
 * Mirrors in-memory [AppContainer.themeSettingsRepository] selections into [rememberSaveable]
 * during Milestone 1 so theme choices survive Android process death prior to Milestone 2 local
 * database persistence.
 */
@Composable
private fun SyncThemeWithSaveableState(appContainer: AppContainer) {
    val current by appContainer.themeSettingsRepository.settings.collectAsState()
    var savedThemeMode by rememberSaveable { mutableStateOf(current.themeMode.name) }
    var savedSurfacePreset by rememberSaveable { mutableStateOf(current.surfacePreset.name) }
    var savedHealthPalette by rememberSaveable { mutableStateOf(current.healthPalettePreset.name) }

    LaunchedEffect(appContainer) {
        AppThemeMode.entries.firstOrNull { it.name == savedThemeMode }
            ?.takeIf { it != current.themeMode }
            ?.let(appContainer.themeSettingsRepository::setThemeMode)
        SurfacePalettePreset.entries.firstOrNull { it.name == savedSurfacePreset }
            ?.takeIf { it != current.surfacePreset }
            ?.let(appContainer.themeSettingsRepository::setSurfacePreset)
        HealthPalettePreset.entries.firstOrNull { it.name == savedHealthPalette }
            ?.takeIf { it != current.healthPalettePreset }
            ?.let(appContainer.themeSettingsRepository::setHealthPalettePreset)
    }

    LaunchedEffect(current) {
        savedThemeMode = current.themeMode.name
        savedSurfacePreset = current.surfacePreset.name
        savedHealthPalette = current.healthPalettePreset.name
    }
}

@Preview
@Composable
private fun AppCompactPreview() {
    App(
        buildInfo = AppBuildInfo(
            appName = "Health is Wealth",
            versionName = "0.1.0",
            versionCode = 100,
            buildType = "release"
        ),
        applicationId = "io.github.jameslac.healthiswealth"
    )
}

@Preview(widthDp = 760, heightDp = 720)
@Composable
private fun AppFoldableUnfoldedPreview() {
    App(
        buildInfo = AppBuildInfo(
            appName = "Health is Wealth",
            versionName = "0.1.0",
            versionCode = 100,
            buildType = "debug"
        ),
        applicationId = "io.github.jameslac.healthiswealth.debug"
    )
}
