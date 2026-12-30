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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.jameslac.healthiswealth.core.designsystem.component.AdaptivePageContainer
import io.github.jameslac.healthiswealth.core.designsystem.component.SectionHeader
import io.github.jameslac.healthiswealth.core.designsystem.component.StatusBadge
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthStatus
import io.github.jameslac.healthiswealth.core.designsystem.theme.AppThemeMode
import io.github.jameslac.healthiswealth.core.designsystem.theme.HealthIsWealthTheme
import io.github.jameslac.healthiswealth.core.designsystem.theme.HealthPalettePreset
import io.github.jameslac.healthiswealth.core.designsystem.theme.HealthTheme
import io.github.jameslac.healthiswealth.core.designsystem.theme.SurfacePalettePreset
import io.github.jameslac.healthiswealth.core.domain.AppBuildInfo
import io.github.jameslac.healthiswealth.di.AppContainer
import io.github.jameslac.healthiswealth.di.DataEntryMode
import io.github.jameslac.healthiswealth.update.AppUpdateCard
import io.github.jameslac.healthiswealth.update.AppUpdater
import io.github.jameslac.healthiswealth.update.UnsupportedAppUpdater

/**
 * Stateful Navigation 3 route destination for `SettingsRoute`.
 */
@Composable
fun SettingsRouteScreen(
    appContainer: AppContainer,
    onOpenOnboarding: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = viewModel { appContainer.createSettingsViewModel() }
) {
    val uiState by viewModel.uiState.collectAsState()

    SettingsScreen(
        uiState = uiState,
        buildInfo = appContainer.buildInfo,
        applicationId = appContainer.applicationId,
        appUpdater = appContainer.appUpdater,
        onThemeModeChange = viewModel::onThemeModeChange,
        onSurfacePresetChange = viewModel::onSurfacePresetChange,
        onHealthPalettePresetChange = viewModel::onHealthPalettePresetChange,
        onOpenOnboarding = onOpenOnboarding,
        modifier = modifier
    )
}

/**
 * Stateless Settings & App Info screen hosting Appearance & Health Palette selectors (with
 * descriptive [SurfacePalettePreset.helpText] / [HealthPalettePreset.helpText]), first-run welcome
 * access, installed build metadata, and Android GitHub Releases `AppUpdateCard` (`Stable` &
 * `Preview (Open PRs)` channels).
 */
@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    buildInfo: AppBuildInfo,
    applicationId: String,
    appUpdater: AppUpdater,
    onThemeModeChange: (AppThemeMode) -> Unit,
    onSurfacePresetChange: (SurfacePalettePreset) -> Unit,
    onHealthPalettePresetChange: (HealthPalettePreset) -> Unit,
    onOpenOnboarding: () -> Unit,
    modifier: Modifier = Modifier
) {
    AdaptivePageContainer(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) { widthClass ->
        val useTwoColumns = widthClass.useTwoColumnLayout

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            SettingsPageHeader(buildInfo = buildInfo)

            DataSourceAndWelcomeCard(
                entryMode = uiState.onboardingState.entryMode,
                onOpenOnboarding = onOpenOnboarding
            )

            ThemeCustomizerCard(
                themeMode = uiState.themeSettings.themeMode,
                surfacePreset = uiState.themeSettings.surfacePreset,
                healthPalettePreset = uiState.themeSettings.healthPalettePreset,
                useTwoColumns = useTwoColumns,
                onThemeModeChange = onThemeModeChange,
                onSurfacePresetChange = onSurfacePresetChange,
                onHealthPalettePresetChange = onHealthPalettePresetChange
            )

            AppInfoAndUpdatesLayout(
                buildInfo = buildInfo,
                applicationId = applicationId,
                appUpdater = appUpdater,
                useTwoColumns = useTwoColumns
            )

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun SettingsPageHeader(buildInfo: AppBuildInfo) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        StatusBadge(
            status = if (buildInfo.isDebug) HealthStatus.Moderate else HealthStatus.Optimal,
            label = if (buildInfo.isDebug) "DEBUG PREVIEW BUILD" else "RELEASE BUILD"
        )
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Settings",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Appearance, local-first data controls, build metadata, and updates",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DataSourceAndWelcomeCard(entryMode: DataEntryMode, onOpenOnboarding: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeader(
            title = "Data Source & Onboarding",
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
            title = "Appearance & Health Palettes",
            subtitle = "Independent surface themes and colorblind-safe health signal palettes"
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
private fun AppInfoAndUpdatesLayout(
    buildInfo: AppBuildInfo,
    applicationId: String,
    appUpdater: AppUpdater,
    useTwoColumns: Boolean
) {
    if (useTwoColumns && appUpdater.isSupported) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(modifier = Modifier.weight(1f)) {
                AppUpdateCard(
                    currentVersionCode = buildInfo.versionCode,
                    isRunningDebugBuild = buildInfo.isDebug,
                    appUpdater = appUpdater
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                BuildMetadataSection(
                    buildInfo = buildInfo,
                    applicationId = applicationId
                )
                LocalFirstArchitectureCard()
            }
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
            if (appUpdater.isSupported) {
                AppUpdateCard(
                    currentVersionCode = buildInfo.versionCode,
                    isRunningDebugBuild = buildInfo.isDebug,
                    appUpdater = appUpdater
                )
            }
            BuildMetadataSection(
                buildInfo = buildInfo,
                applicationId = applicationId
            )
            LocalFirstArchitectureCard()
        }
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

@Preview
@Composable
private fun SettingsScreenPreview() {
    HealthIsWealthTheme {
        Surface {
            SettingsScreen(
                uiState = SettingsUiState(),
                buildInfo = AppBuildInfo(
                    appName = "Health is Wealth",
                    versionName = "0.1.0",
                    versionCode = 100,
                    buildType = "release"
                ),
                applicationId = "io.github.jameslac.healthiswealth",
                appUpdater = UnsupportedAppUpdater,
                onThemeModeChange = {},
                onSurfacePresetChange = {},
                onHealthPalettePresetChange = {},
                onOpenOnboarding = {}
            )
        }
    }
}
