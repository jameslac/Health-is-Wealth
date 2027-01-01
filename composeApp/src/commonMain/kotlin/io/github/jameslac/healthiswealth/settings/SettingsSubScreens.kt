package io.github.jameslac.healthiswealth.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.jameslac.healthiswealth.core.designsystem.component.AdaptivePageContainer
import io.github.jameslac.healthiswealth.core.designsystem.component.EmptyState
import io.github.jameslac.healthiswealth.core.designsystem.component.GroupedInsetNavRow
import io.github.jameslac.healthiswealth.core.designsystem.component.GroupedInsetSection
import io.github.jameslac.healthiswealth.core.designsystem.component.GroupedInsetValueRow
import io.github.jameslac.healthiswealth.core.designsystem.component.HealthSegmentedControl
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthIcons
import io.github.jameslac.healthiswealth.core.designsystem.theme.AppThemeMode
import io.github.jameslac.healthiswealth.core.designsystem.theme.HealthPalettePreset
import io.github.jameslac.healthiswealth.core.designsystem.theme.SurfacePalettePreset
import io.github.jameslac.healthiswealth.core.designsystem.theme.TodayLayoutPreset
import io.github.jameslac.healthiswealth.core.domain.AppBuildInfo
import io.github.jameslac.healthiswealth.core.domain.demo.DemoVendorProfile
import io.github.jameslac.healthiswealth.di.AppContainer
import io.github.jameslac.healthiswealth.di.DataEntryMode
import io.github.jameslac.healthiswealth.feature.dashboard.DashboardPreviewMode
import io.github.jameslac.healthiswealth.update.AppUpdateCard
import io.github.jameslac.healthiswealth.update.AppUpdater

/**
 * Stateful Navigation 3 route destination for `SettingsAppearanceRoute`.
 */
@Composable
fun SettingsAppearanceRouteScreen(
    appContainer: AppContainer,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = viewModel { appContainer.createSettingsViewModel() }
) {
    val uiState by viewModel.uiState.collectAsState()
    val theme = uiState.themeSettings

    SettingsAppearanceScreen(
        todayLayoutPreset = theme.todayLayoutPreset,
        themeMode = theme.themeMode,
        surfacePreset = theme.surfacePreset,
        healthPalettePreset = theme.healthPalettePreset,
        onTodayLayoutPresetChange = viewModel::onTodayLayoutPresetChange,
        onThemeModeChange = viewModel::onThemeModeChange,
        onSurfacePresetChange = viewModel::onSurfacePresetChange,
        onHealthPalettePresetChange = viewModel::onHealthPalettePresetChange,
        onBack = onBack,
        modifier = modifier
    )
}

@Composable
fun SettingsAppearanceScreen(
    todayLayoutPreset: TodayLayoutPreset,
    themeMode: AppThemeMode,
    surfacePreset: SurfacePalettePreset,
    healthPalettePreset: HealthPalettePreset,
    onTodayLayoutPresetChange: (TodayLayoutPreset) -> Unit,
    onThemeModeChange: (AppThemeMode) -> Unit,
    onSurfacePresetChange: (SurfacePalettePreset) -> Unit,
    onHealthPalettePresetChange: (HealthPalettePreset) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    AdaptivePageContainer(
        verticalPadding = 20.dp,
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) { widthClass ->
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            SettingsSubPageTopBar(
                title = "Appearance",
                onBack = onBack
            )

            GroupedInsetSection(
                title = "Today Dashboard Layout",
                footerText = todayLayoutPreset.helpText
            ) {
                Box(modifier = Modifier.padding(12.dp)) {
                    HealthSegmentedControl(
                        options = TodayLayoutPreset.entries,
                        selectedOption = todayLayoutPreset,
                        optionLabel = { it.displayName },
                        onOptionSelect = onTodayLayoutPresetChange
                    )
                }
            }

            GroupedInsetSection(
                title = "Theme & Color Palettes",
                footerText = "Inner drill-downs, Trends, More, and Settings share a unified layout while " +
                    "inheriting your selected surface theme and colorblind-safe health signal palette."
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    SegmentedThemeAxis(
                        label = "Appearance Mode",
                        helpText = themeMode.helpText,
                        options = AppThemeMode.entries,
                        selected = themeMode,
                        optionLabel = { it.displayName },
                        onSelect = onThemeModeChange
                    )

                    if (widthClass.useTwoColumnLayout) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                SegmentedThemeAxis(
                                    label = "Surface Theme",
                                    helpText = surfacePreset.helpText,
                                    options = SurfacePalettePreset.entries,
                                    selected = surfacePreset,
                                    optionLabel = { it.displayName },
                                    onSelect = onSurfacePresetChange
                                )
                            }
                            Box(modifier = Modifier.weight(1f)) {
                                SegmentedThemeAxis(
                                    label = "Health Signal Palette",
                                    helpText = healthPalettePreset.helpText,
                                    options = HealthPalettePreset.entries,
                                    selected = healthPalettePreset,
                                    optionLabel = { it.displayName },
                                    onSelect = onHealthPalettePresetChange
                                )
                            }
                        }
                    } else {
                        SegmentedThemeAxis(
                            label = "Surface Theme",
                            helpText = surfacePreset.helpText,
                            options = SurfacePalettePreset.entries,
                            selected = surfacePreset,
                            optionLabel = { it.displayName },
                            onSelect = onSurfacePresetChange
                        )
                        SegmentedThemeAxis(
                            label = "Health Signal Palette",
                            helpText = healthPalettePreset.helpText,
                            options = HealthPalettePreset.entries,
                            selected = healthPalettePreset,
                            optionLabel = { it.displayName },
                            onSelect = onHealthPalettePresetChange
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

/**
 * Stateful Navigation 3 route destination for `SettingsDataOnboardingRoute`.
 */
@Composable
fun SettingsDataOnboardingRouteScreen(
    appContainer: AppContainer,
    onOpenOnboarding: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = viewModel { appContainer.createSettingsViewModel() }
) {
    val uiState by viewModel.uiState.collectAsState()

    SettingsDataOnboardingScreen(
        entryMode = uiState.onboardingState.entryMode,
        selectedProfile = uiState.demoVendorProfile,
        previewMode = uiState.onboardingState.dashboardPreviewMode,
        onSelectProfile = viewModel::onDemoVendorProfileChange,
        onSelectPreviewMode = viewModel::onDashboardPreviewModeChange,
        onOpenOnboarding = onOpenOnboarding,
        onBack = onBack,
        modifier = modifier
    )
}

@Composable
fun SettingsDataOnboardingScreen(
    entryMode: DataEntryMode,
    selectedProfile: DemoVendorProfile,
    previewMode: DashboardPreviewMode,
    onSelectProfile: (DemoVendorProfile) -> Unit,
    onSelectPreviewMode: (DashboardPreviewMode) -> Unit,
    onOpenOnboarding: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    AdaptivePageContainer(
        verticalPadding = 20.dp,
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            SettingsSubPageTopBar(
                title = "Data & Demo Feed",
                onBack = onBack
            )

            GroupedInsetSection(
                title = "Synthetic Factor Feed (Demo Mode)",
                footerText = "The dashboard renders whichever physiological factors and capabilities are " +
                    "present—missing sensors or absent vendor scores hide automatically."
            ) {
                DemoVendorProfile.entries.forEachIndexed { index, profile ->
                    DemoProfileSelectionRow(
                        profile = profile,
                        isSelected = profile == selectedProfile,
                        showDivider = index < DemoVendorProfile.entries.lastIndex,
                        onClick = { onSelectProfile(profile) }
                    )
                }
            }

            GroupedInsetSection(
                title = "UI State Simulator",
                footerText = "Preview how Today handles empty days, loading skeletons, and recoverable sync errors."
            ) {
                Box(modifier = Modifier.padding(12.dp)) {
                    HealthSegmentedControl(
                        options = DashboardPreviewMode.entries,
                        selectedOption = previewMode,
                        optionLabel = { it.displayName },
                        onOptionSelect = onSelectPreviewMode
                    )
                }
            }

            GroupedInsetSection(
                title = "First-Run Setup & Roadmap",
                footerText = entryMode.summaryText
            ) {
                GroupedInsetNavRow(
                    title = "Open First-Run Welcome Screen",
                    subtitle = "Compare 'Explore Demo Data' vs. 'Connect a Wearable'",
                    trailingValue = entryMode.displayName,
                    leadingIcon = HealthIcons.Wearable,
                    onClick = onOpenOnboarding
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
internal fun DemoProfileSelectionRow(
    profile: DemoVendorProfile,
    isSelected: Boolean,
    showDivider: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 12.dp)
                .semantics(mergeDescendants = true) {
                    role = Role.RadioButton
                    selected = isSelected
                },
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = profile.displayName,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = profile.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (isSelected) {
                Icon(
                    imageVector = HealthIcons.StatusOptimal,
                    contentDescription = "Selected",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        if (showDivider) {
            HorizontalDivider(
                modifier = Modifier.padding(start = 14.dp),
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            )
        }
    }
}

/**
 * Navigation 3 route destination for `SettingsUpdatesRoute`.
 */
@Composable
fun SettingsUpdatesScreen(
    buildInfo: AppBuildInfo,
    appUpdater: AppUpdater,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    AdaptivePageContainer(
        verticalPadding = 20.dp,
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            SettingsSubPageTopBar(
                title = "Check for Updates",
                onBack = onBack
            )

            if (appUpdater.isSupported) {
                AppUpdateCard(
                    currentVersionCode = buildInfo.versionCode,
                    isRunningDebugBuild = buildInfo.isDebug,
                    appUpdater = appUpdater
                )
            } else {
                EmptyState(
                    icon = HealthIcons.DownloadUpdate,
                    title = "Managed via Xcode / Local Deployment",
                    description = "In-app GitHub Releases APK installation applies to Android " +
                        "builds. On iOS, refresh Personal Team builds via Xcode or Wi-Fi deploy.",
                    actionLabel = "Back to Settings",
                    onActionClick = onBack
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

/**
 * Navigation 3 route destination for `SettingsAboutRoute`.
 */
@Composable
fun SettingsAboutScreen(
    buildInfo: AppBuildInfo,
    applicationId: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    AdaptivePageContainer(
        verticalPadding = 20.dp,
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            SettingsSubPageTopBar(
                title = "About",
                onBack = onBack
            )

            GroupedInsetSection(
                title = "Installed Build Metadata",
                footerText = "When you publish a new release with the same signing key and a higher " +
                    "version code, this build updates in place without losing local SQLite health data."
            ) {
                GroupedInsetValueRow(label = "App Name", value = buildInfo.appName, showDivider = true)
                GroupedInsetValueRow(label = "Version", value = buildInfo.formattedVersion, showDivider = true)
                GroupedInsetValueRow(label = "Build Type", value = buildInfo.buildType, showDivider = true)
                GroupedInsetValueRow(label = "Application ID", value = applicationId, monospace = true)
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun <T> SegmentedThemeAxis(
    label: String,
    helpText: String,
    options: List<T>,
    selected: T,
    optionLabel: (T) -> String,
    onSelect: (T) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        HealthSegmentedControl(
            options = options,
            selectedOption = selected,
            optionLabel = optionLabel,
            onOptionSelect = onSelect
        )
        Text(
            text = helpText,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
