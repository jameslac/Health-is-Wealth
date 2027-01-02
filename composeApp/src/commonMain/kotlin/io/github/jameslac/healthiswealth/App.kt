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
import io.github.jameslac.healthiswealth.core.designsystem.theme.TodayLayoutPreset
import io.github.jameslac.healthiswealth.core.designsystem.theme.isDarkTheme
import io.github.jameslac.healthiswealth.core.domain.AppBuildInfo
import io.github.jameslac.healthiswealth.core.domain.demo.DemoVendorProfile
import io.github.jameslac.healthiswealth.di.AppContainer
import io.github.jameslac.healthiswealth.di.DefaultAppContainer
import io.github.jameslac.healthiswealth.feature.dashboard.DashboardPreviewMode
import io.github.jameslac.healthiswealth.feature.dashboard.TodayDemoChipUiModel
import io.github.jameslac.healthiswealth.feature.dashboard.TodayViewModel
import io.github.jameslac.healthiswealth.feature.dashboard.drilldown.ui.MetricDetailRouteScreen
import io.github.jameslac.healthiswealth.feature.dashboard.drilldown.ui.TrendsRouteScreen
import io.github.jameslac.healthiswealth.feature.dashboard.drilldown.ui.WorkoutDetailRouteScreen
import io.github.jameslac.healthiswealth.feature.dashboard.ui.TodayRouteScreen
import io.github.jameslac.healthiswealth.navigation.AdaptiveNavigationShell
import io.github.jameslac.healthiswealth.navigation.AppNavigator
import io.github.jameslac.healthiswealth.navigation.ChallengesRoute
import io.github.jameslac.healthiswealth.navigation.CoachRoute
import io.github.jameslac.healthiswealth.navigation.MetricDetailRoute
import io.github.jameslac.healthiswealth.navigation.MoreRoute
import io.github.jameslac.healthiswealth.navigation.MoreSectionId
import io.github.jameslac.healthiswealth.navigation.MoreSectionRoute
import io.github.jameslac.healthiswealth.navigation.OnboardingRoute
import io.github.jameslac.healthiswealth.navigation.QuickStatBadgeItem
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
import io.github.jameslac.healthiswealth.screens.DemoControlsBottomSheet
import io.github.jameslac.healthiswealth.screens.MoreSectionShellScreen
import io.github.jameslac.healthiswealth.screens.MoreShellScreen
import io.github.jameslac.healthiswealth.screens.OnboardingScreen
import io.github.jameslac.healthiswealth.screens.ReservedDestinationShellScreen
import io.github.jameslac.healthiswealth.settings.SettingsAboutScreen
import io.github.jameslac.healthiswealth.settings.SettingsAppearanceRouteScreen
import io.github.jameslac.healthiswealth.settings.SettingsDataOnboardingRouteScreen
import io.github.jameslac.healthiswealth.settings.SettingsRouteScreen
import io.github.jameslac.healthiswealth.settings.SettingsUpdatesScreen
import io.github.jameslac.healthiswealth.settings.shortVendorLabel
import io.github.jameslac.healthiswealth.update.AppUpdater
import io.github.jameslac.healthiswealth.update.UnsupportedAppUpdater
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map

/**
 * Shared Compose Multiplatform entrypoint wiring [AppContainer], [HealthIsWealthTheme],
 * type-safe Navigation 3 per-tab + Settings sub-menu back stacks, `TODAY`-anchored persistent
 * quick-stat badges from `HealthRepository`, `:feature:dashboard`, and the adaptive bar/rail shell.
 */
@Composable
fun App(appContainer: AppContainer, modifier: Modifier = Modifier) {
    val themeSettings by appContainer.themeSettingsRepository.settings.collectAsState()
    val onboardingState by appContainer.onboardingSessionRepository.state.collectAsState()
    val demoVendorProfile by appContainer.demoHealthRepository.vendorProfile.collectAsState()

    SyncSessionWithSaveableState(appContainer = appContainer)

    val navigationState = rememberAppNavigationState()
    val navigator = remember(navigationState) { AppNavigator(navigationState) }
    val jumpToTodayRequests = remember { MutableSharedFlow<Unit>(extraBufferCapacity = 1) }
    val todayScrollToTop = remember(navigator) {
        navigator.reselectEvents
            .filter { it == TopLevelDestination.Today }
            .map {}
    }
    val trendsScrollToTop = remember(navigator) {
        navigator.reselectEvents
            .filter { it == TopLevelDestination.Trends }
            .map {}
    }
    val previewModeFlow = remember(appContainer) {
        appContainer.onboardingSessionRepository.state
            .map { it.dashboardPreviewMode }
            .distinctUntilChanged()
    }
    val liveQuickStatsFlow = remember(appContainer) {
        TodayViewModel.observeTodayQuickStats(appContainer.healthRepository).map { items ->
            items.map { item ->
                QuickStatBadgeItem(
                    metricId = item.metricId,
                    shortLabel = item.shortLabel,
                    value = item.value,
                    category = item.category,
                    status = item.status,
                    spokenSummary = item.spokenSummary
                )
            }
        }
    }
    val liveQuickStats by liveQuickStatsFlow.collectAsState(initial = DEFAULT_DEMO_QUICK_STATS)

    var isViewingPastDate by rememberSaveable { mutableStateOf(false) }
    var showDemoSheet by rememberSaveable { mutableStateOf(false) }
    val activeFeedLabel = shortVendorLabel(demoVendorProfile)

    val navEntryProvider: (NavKey) -> NavEntry<NavKey> = remember(
        appContainer,
        navigator,
        activeFeedLabel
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
                TodayRouteScreen(
                    healthRepository = appContainer.healthRepository,
                    onMetricClick = { metricId ->
                        navigator.navigate(MetricDetailRoute(metricId = metricId))
                    },
                    onMetricClickWithDate = { metricId, anchorDateIso ->
                        navigator.navigate(
                            MetricDetailRoute(
                                metricId = metricId,
                                anchorDateIso = anchorDateIso
                            )
                        )
                    },
                    onWorkoutClick = { workoutId ->
                        navigator.navigate(WorkoutDetailRoute(workoutId = workoutId))
                    },
                    demoChip = TodayDemoChipUiModel(
                        activeFeedLabel = activeFeedLabel,
                        onOpenDemoControls = { showDemoSheet = true }
                    ),
                    previewModeFlow = previewModeFlow,
                    onResetPreviewMode = {
                        appContainer.onboardingSessionRepository.setDashboardPreviewMode(
                            DashboardPreviewMode.Live
                        )
                    },
                    jumpToTodayRequests = jumpToTodayRequests,
                    scrollToTopRequests = todayScrollToTop,
                    onViewingPastDateChange = { isPast -> isViewingPastDate = isPast }
                )
            }
            entry<TrendsRoute> {
                TrendsRouteScreen(
                    healthRepository = appContainer.healthRepository,
                    onMetricClick = { metricId ->
                        navigator.navigate(MetricDetailRoute(metricId = metricId))
                    },
                    onWorkoutClick = { workoutId ->
                        navigator.navigate(WorkoutDetailRoute(workoutId = workoutId))
                    },
                    onOpenWorkoutLog = {
                        navigator.navigate(MoreSectionRoute(sectionId = MoreSectionId.WorkoutLog))
                    },
                    scrollToTopRequests = trendsScrollToTop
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
                    sourcesCountSummary = activeFeedLabel,
                    reselectEvents = navigator.reselectEvents
                )
            }
            entry<MoreSectionRoute> { route ->
                MoreSectionShellScreen(
                    sectionId = route.sectionId,
                    healthRepository = appContainer.healthRepository,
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
                MetricDetailRouteScreen(
                    metricId = route.metricId,
                    anchorDateIso = route.anchorDateIso,
                    healthRepository = appContainer.healthRepository,
                    onBack = { navigator.goBack() }
                )
            }
            entry<WorkoutDetailRoute> { route ->
                WorkoutDetailRouteScreen(
                    workoutId = route.workoutId,
                    healthRepository = appContainer.healthRepository,
                    onBack = { navigator.goBack() }
                )
            }
        }
    }

    HealthIsWealthTheme(
        darkTheme = themeSettings.themeMode.isDarkTheme(),
        surfacePreset = themeSettings.surfacePreset,
        healthPalettePreset = themeSettings.healthPalettePreset,
        todayLayoutPreset = themeSettings.todayLayoutPreset
    ) {
        AdaptiveNavigationShell(
            navigationState = navigationState,
            navigator = navigator,
            quickStats = liveQuickStats,
            entryProvider = navEntryProvider,
            isViewingPastDate = isViewingPastDate,
            onJumpToToday = {
                navigator.selectTab(TopLevelDestination.Today)
                jumpToTodayRequests.tryEmit(Unit)
            },
            modifier = modifier
        )

        if (showDemoSheet) {
            DemoControlsBottomSheet(
                selectedProfile = demoVendorProfile,
                previewMode = onboardingState.dashboardPreviewMode,
                onSelectProfile = appContainer.demoHealthRepository::setVendorProfile,
                onSelectPreviewMode = appContainer.onboardingSessionRepository::setDashboardPreviewMode,
                onDismiss = { showDemoSheet = false }
            )
        }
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
 * Mirrors in-memory [AppContainer.themeSettingsRepository] and Demo feed selections into
 * [rememberSaveable] during Milestone 1 so theme and feed choices survive Android process death
 * prior to Milestone 2 local database persistence.
 */
@Composable
private fun SyncSessionWithSaveableState(appContainer: AppContainer) {
    val current by appContainer.themeSettingsRepository.settings.collectAsState()
    val currentVendor by appContainer.demoHealthRepository.vendorProfile.collectAsState()
    var savedThemeMode by rememberSaveable { mutableStateOf(current.themeMode.name) }
    var savedSurfacePreset by rememberSaveable { mutableStateOf(current.surfacePreset.name) }
    var savedHealthPalette by rememberSaveable { mutableStateOf(current.healthPalettePreset.name) }
    var savedTodayLayout by rememberSaveable { mutableStateOf(current.todayLayoutPreset.name) }
    var savedVendorProfile by rememberSaveable { mutableStateOf(currentVendor.name) }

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
        TodayLayoutPreset.entries.firstOrNull { it.name == savedTodayLayout }
            ?.takeIf { it != current.todayLayoutPreset }
            ?.let(appContainer.themeSettingsRepository::setTodayLayoutPreset)
        DemoVendorProfile.entries.firstOrNull { it.name == savedVendorProfile }
            ?.takeIf { it != currentVendor }
            ?.let(appContainer.demoHealthRepository::setVendorProfile)
    }

    LaunchedEffect(current, currentVendor) {
        savedThemeMode = current.themeMode.name
        savedSurfacePreset = current.surfacePreset.name
        savedHealthPalette = current.healthPalettePreset.name
        savedTodayLayout = current.todayLayoutPreset.name
        savedVendorProfile = currentVendor.name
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
