package io.github.jameslac.healthiswealth.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.jameslac.healthiswealth.core.designsystem.component.AdaptivePageContainer
import io.github.jameslac.healthiswealth.core.designsystem.component.EmptyState
import io.github.jameslac.healthiswealth.core.designsystem.component.SectionHeader
import io.github.jameslac.healthiswealth.core.designsystem.component.StatusBadge
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthIcons
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthStatus
import io.github.jameslac.healthiswealth.core.designsystem.theme.AppThemeMode
import io.github.jameslac.healthiswealth.core.designsystem.theme.HealthPalettePreset
import io.github.jameslac.healthiswealth.core.designsystem.theme.HealthTheme
import io.github.jameslac.healthiswealth.core.designsystem.theme.SurfacePalettePreset
import io.github.jameslac.healthiswealth.core.domain.AppBuildInfo
import io.github.jameslac.healthiswealth.di.AppContainer
import io.github.jameslac.healthiswealth.di.DataEntryMode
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

    SettingsAppearanceScreen(
        themeMode = uiState.themeSettings.themeMode,
        surfacePreset = uiState.themeSettings.surfacePreset,
        healthPalettePreset = uiState.themeSettings.healthPalettePreset,
        onThemeModeChange = viewModel::onThemeModeChange,
        onSurfacePresetChange = viewModel::onSurfacePresetChange,
        onHealthPalettePresetChange = viewModel::onHealthPalettePresetChange,
        onBack = onBack,
        modifier = modifier
    )
}

@Composable
fun SettingsAppearanceScreen(
    themeMode: AppThemeMode,
    surfacePreset: SurfacePalettePreset,
    healthPalettePreset: HealthPalettePreset,
    onThemeModeChange: (AppThemeMode) -> Unit,
    onSurfacePresetChange: (SurfacePalettePreset) -> Unit,
    onHealthPalettePresetChange: (HealthPalettePreset) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    AdaptivePageContainer(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) { widthClass ->
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            SettingsSubPageTopBar(
                title = "Appearance",
                onBack = onBack
            )

            ThemeCustomizerCard(
                themeMode = themeMode,
                surfacePreset = surfacePreset,
                healthPalettePreset = healthPalettePreset,
                useTwoColumns = widthClass.useTwoColumnLayout,
                onThemeModeChange = onThemeModeChange,
                onSurfacePresetChange = onSurfacePresetChange,
                onHealthPalettePresetChange = onHealthPalettePresetChange
            )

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
        onOpenOnboarding = onOpenOnboarding,
        onBack = onBack,
        modifier = modifier
    )
}

@Composable
fun SettingsDataOnboardingScreen(
    entryMode: DataEntryMode,
    onOpenOnboarding: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    AdaptivePageContainer(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            SettingsSubPageTopBar(
                title = "Data & Onboarding",
                onBack = onBack
            )

            SectionHeader(
                title = "Active Data Source",
                subtitle = "Wearable connections & encrypted local backups expand here in Milestone 2"
            )
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StatusBadge(
                        status = HealthStatus.Neutral,
                        label = entryMode.badgeLabel
                    )
                    Text(
                        text = entryMode.summaryText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = onOpenOnboarding,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Open First-Run Welcome Screen")
                    }
                }
            }

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Pinned Top-Bar Quick Stats (Planned Customization)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "The persistent top bar currently pins synthetic demo badges " +
                            "(Recovery, HRV, Sleep, Load). As domain models and local preferences " +
                            "land, you will be able to pick and reorder which data points stay " +
                            "pinned across screens.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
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
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(18.dp)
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
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            SettingsSubPageTopBar(
                title = "About",
                onBack = onBack
            )

            BuildMetadataSection(
                buildInfo = buildInfo,
                applicationId = applicationId
            )

            LocalFirstArchitectureCard()

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun ThemeCustomizerCard(
    themeMode: AppThemeMode,
    surfacePreset: SurfacePalettePreset,
    healthPalettePreset: HealthPalettePreset,
    useTwoColumns: Boolean,
    onThemeModeChange: (AppThemeMode) -> Unit,
    onSurfacePresetChange: (SurfacePalettePreset) -> Unit,
    onHealthPalettePresetChange: (HealthPalettePreset) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeader(
            title = "Themes & Health Signal Palettes",
            subtitle = "Independent surface themes and colorblind-safe semantic palettes"
        )
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            ),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                ThemeOptionGroup(
                    label = "Appearance",
                    helpText = themeMode.helpText,
                    options = AppThemeMode.entries,
                    selected = themeMode,
                    optionLabel = { it.displayName },
                    onSelect = onThemeModeChange
                )

                if (useTwoColumns) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            ThemeOptionGroup(
                                label = "Surface Theme",
                                helpText = surfacePreset.helpText,
                                options = SurfacePalettePreset.entries,
                                selected = surfacePreset,
                                optionLabel = { it.displayName },
                                onSelect = onSurfacePresetChange
                            )
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            ThemeOptionGroup(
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
                    ThemeOptionGroup(
                        label = "Surface Theme",
                        helpText = surfacePreset.helpText,
                        options = SurfacePalettePreset.entries,
                        selected = surfacePreset,
                        optionLabel = { it.displayName },
                        onSelect = onSurfacePresetChange
                    )
                    ThemeOptionGroup(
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
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> ThemeOptionGroup(
    label: String,
    helpText: String,
    options: List<T>,
    selected: T,
    optionLabel: (T) -> String,
    onSelect: (T) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            for (option in options) {
                FilterChip(
                    selected = option == selected,
                    onClick = { onSelect(option) },
                    label = { Text(optionLabel(option)) }
                )
            }
        }
        Text(
            text = helpText,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun BuildMetadataSection(buildInfo: AppBuildInfo, applicationId: String) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeader(
            title = "Installed Build Metadata",
            subtitle = "Package identity and version code used for signed in-place updates"
        )
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerLow
            ),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                BuildMetadataRow(label = "App Name", value = buildInfo.appName)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                BuildMetadataRow(label = "Version", value = buildInfo.formattedVersion)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                BuildMetadataRow(label = "Build Type", value = buildInfo.buildType)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                BuildMetadataRow(label = "App ID", value = applicationId, monospace = true)
            }
        }
    }
}

@Composable
private fun LocalFirstArchitectureCard() {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Local-First Architecture",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "All health metrics and personal API keys stay on your device. " +
                    "When you publish a new release with the same signing key and a higher " +
                    "version code, this build updates in place without losing local data.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun BuildMetadataRow(label: String, value: String, monospace: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = HealthTheme.numericTypography.tableValue,
            fontFamily = if (monospace) FontFamily.Monospace else FontFamily.Default,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
