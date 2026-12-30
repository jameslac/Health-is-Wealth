package io.github.jameslac.healthiswealth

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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.jameslac.healthiswealth.core.designsystem.component.AdaptiveCardGrid
import io.github.jameslac.healthiswealth.core.designsystem.component.AdaptivePageContainer
import io.github.jameslac.healthiswealth.core.designsystem.component.HealthMetricCard
import io.github.jameslac.healthiswealth.core.designsystem.component.SectionHeader
import io.github.jameslac.healthiswealth.core.designsystem.component.StatusBadge
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthCategory
import io.github.jameslac.healthiswealth.core.designsystem.foundation.HealthStatus
import io.github.jameslac.healthiswealth.core.designsystem.theme.AppThemeMode
import io.github.jameslac.healthiswealth.core.designsystem.theme.HealthIsWealthTheme
import io.github.jameslac.healthiswealth.core.designsystem.theme.HealthPalettePreset
import io.github.jameslac.healthiswealth.core.designsystem.theme.HealthTheme
import io.github.jameslac.healthiswealth.core.designsystem.theme.SurfacePalettePreset
import io.github.jameslac.healthiswealth.core.designsystem.theme.isDarkTheme
import io.github.jameslac.healthiswealth.core.domain.AppBuildInfo
import io.github.jameslac.healthiswealth.update.AppUpdateCard
import io.github.jameslac.healthiswealth.update.AppUpdater
import io.github.jameslac.healthiswealth.update.UnsupportedAppUpdater

/**
 * Shared Compose Multiplatform root screen confirming device installation, build metadata,
 * design system tokens/primitives, and Stable / PR Preview updates across Android and iOS.
 */
@Composable
fun App(
    buildInfo: AppBuildInfo,
    applicationId: String,
    modifier: Modifier = Modifier,
    appUpdater: AppUpdater = UnsupportedAppUpdater
) {
    var themeModeName by rememberSaveable { mutableStateOf(AppThemeMode.System.name) }
    var surfacePresetName by rememberSaveable { mutableStateOf(SurfacePalettePreset.Slate.name) }
    var healthPaletteName by rememberSaveable { mutableStateOf(HealthPalettePreset.Spectrum.name) }

    val themeMode = AppThemeMode.entries.firstOrNull { it.name == themeModeName } ?: AppThemeMode.System
    val surfacePreset = SurfacePalettePreset.entries.firstOrNull { it.name == surfacePresetName }
        ?: SurfacePalettePreset.Slate
    val healthPalettePreset = HealthPalettePreset.entries.firstOrNull { it.name == healthPaletteName }
        ?: HealthPalettePreset.Spectrum

    HealthIsWealthTheme(
        darkTheme = themeMode.isDarkTheme(),
        surfacePreset = surfacePreset,
        healthPalettePreset = healthPalettePreset
    ) {
        Scaffold(modifier = modifier.fillMaxSize()) { innerPadding ->
            AdaptivePageContainer(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
            ) { widthClass ->
                val useTwoColumns = widthClass.useTwoColumnLayout

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(20.dp)
                ) {
                    StatusBadge(
                        status = if (buildInfo.isDebug) HealthStatus.Moderate else HealthStatus.Optimal,
                        label = if (buildInfo.isDebug) "DEBUG PREVIEW BUILD" else "RELEASE BUILD"
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = buildInfo.appName,
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Local-First KMP & Accessible Design System Ready",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    ThemeCustomizerCard(
                        themeMode = themeMode,
                        surfacePreset = surfacePreset,
                        healthPalettePreset = healthPalettePreset,
                        useTwoColumns = useTwoColumns,
                        onThemeModeChange = { themeModeName = it.name },
                        onSurfacePresetChange = { surfacePresetName = it.name },
                        onHealthPalettePresetChange = { healthPaletteName = it.name }
                    )

                    SampleHealthMetricsSection(useTwoColumns = useTwoColumns)

                    UtilitySectionsLayout(
                        buildInfo = buildInfo,
                        applicationId = applicationId,
                        appUpdater = appUpdater,
                        useTwoColumns = useTwoColumns
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    }
}

@Composable
private fun UtilitySectionsLayout(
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
            BuildMetadataSection(
                buildInfo = buildInfo,
                applicationId = applicationId
            )
            if (appUpdater.isSupported) {
                AppUpdateCard(
                    currentVersionCode = buildInfo.versionCode,
                    isRunningDebugBuild = buildInfo.isDebug,
                    appUpdater = appUpdater
                )
            }
            LocalFirstArchitectureCard()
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
            SectionHeader(
                title = "Appearance & Health Palettes",
                subtitle = "Moves into Settings in Step 2 (#23)"
            )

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
private fun SampleHealthMetricsSection(useTwoColumns: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeader(
            title = "Design System Preview (Synthetic Sample)",
            subtitle = "Tabular numerals (tnum) + non-color status icons and labels"
        )
        AdaptiveCardGrid(
            useTwoColumns = useTwoColumns,
            cards = listOf(
                {
                    HealthMetricCard(
                        title = "Daily Recovery",
                        value = "84",
                        unit = "/ 100",
                        category = HealthCategory.Recovery,
                        status = HealthStatus.Optimal,
                        deltaText = "+9 pts vs 30d rolling baseline",
                        subtitle = "Synthesized from overnight HRV, RHR, and sleep"
                    )
                },
                {
                    HealthMetricCard(
                        title = "Overnight HRV (RMSSD)",
                        value = "62",
                        unit = "ms",
                        category = HealthCategory.Vitals,
                        status = HealthStatus.Moderate,
                        deltaText = "Within 7d normal range (58–66 ms)",
                        subtitle = "Demo preview · Zero personal data"
                    )
                },
                {
                    HealthMetricCard(
                        title = "Sleep Duration",
                        value = "6h 18m",
                        category = HealthCategory.Sleep,
                        status = HealthStatus.Attention,
                        statusLabel = "Below target",
                        deltaText = "-1h 12m vs 7h 30m sleep need"
                    )
                }
            )
        )
    }
}

@Composable
private fun BuildMetadataSection(buildInfo: AppBuildInfo, applicationId: String) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeader(
            title = "Installed Build Metadata",
            subtitle = "Moves to Settings / App Info in Step 2"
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
private fun AppPreview() {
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
