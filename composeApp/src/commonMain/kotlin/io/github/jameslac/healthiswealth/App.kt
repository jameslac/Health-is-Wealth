package io.github.jameslac.healthiswealth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.jameslac.healthiswealth.core.designsystem.component.ErrorBanner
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
import io.github.jameslac.healthiswealth.core.domain.ReleaseCandidate
import io.github.jameslac.healthiswealth.core.domain.UpdateCheckResult
import io.github.jameslac.healthiswealth.update.AppUpdateUiState
import io.github.jameslac.healthiswealth.update.AppUpdater
import io.github.jameslac.healthiswealth.update.UnsupportedAppUpdater
import kotlinx.coroutines.launch

/**
 * Shared Compose Multiplatform root screen confirming device installation, build metadata,
 * design system tokens/primitives, and in-place updates across Android and iOS.
 */
@Composable
fun App(
    buildInfo: AppBuildInfo,
    applicationId: String,
    modifier: Modifier = Modifier,
    appUpdater: AppUpdater = UnsupportedAppUpdater
) {
    var themeMode by remember { mutableStateOf(AppThemeMode.System) }
    var surfacePreset by remember { mutableStateOf(SurfacePalettePreset.NeutralSlate) }
    var healthPalettePreset by remember { mutableStateOf(HealthPalettePreset.TealAmberCoral) }

    HealthIsWealthTheme(
        darkTheme = themeMode.isDarkTheme(),
        surfacePreset = surfacePreset,
        healthPalettePreset = healthPalettePreset
    ) {
        Scaffold(modifier = modifier.fillMaxSize()) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 28.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                StatusBadge(
                    status = if (buildInfo.isDebug) HealthStatus.Moderate else HealthStatus.Optimal,
                    label = if (buildInfo.isDebug) "DEBUG BUILD" else "RELEASE BUILD"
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
                    onThemeModeChange = { themeMode = it },
                    onSurfacePresetChange = { surfacePreset = it },
                    onHealthPalettePresetChange = { healthPalettePreset = it }
                )

                SampleHealthMetricsSection()

                BuildMetadataSection(
                    buildInfo = buildInfo,
                    applicationId = applicationId
                )

                if (appUpdater.isSupported) {
                    AppUpdateCard(
                        currentVersionCode = buildInfo.versionCode,
                        appUpdater = appUpdater
                    )
                }

                LocalFirstArchitectureCard()

                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ThemeCustomizerCard(
    themeMode: AppThemeMode,
    surfacePreset: SurfacePalettePreset,
    healthPalettePreset: HealthPalettePreset,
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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionHeader(
                title = "Appearance & Health Palettes",
                subtitle = "Preview the two independent theme sections before Settings lands in Step 2"
            )

            Text(
                text = "Mode",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                for (mode in AppThemeMode.entries) {
                    FilterChip(
                        selected = mode == themeMode,
                        onClick = { onThemeModeChange(mode) },
                        label = { Text(mode.displayName) }
                    )
                }
            }

            Text(
                text = "Surface Theme",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                for (preset in SurfacePalettePreset.entries) {
                    FilterChip(
                        selected = preset == surfacePreset,
                        onClick = { onSurfacePresetChange(preset) },
                        label = { Text(preset.displayName) }
                    )
                }
            }

            Text(
                text = "Health Signal Palette (Colorblind-Safe)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                for (palette in HealthPalettePreset.entries) {
                    FilterChip(
                        selected = palette == healthPalettePreset,
                        onClick = { onHealthPalettePresetChange(palette) },
                        label = { Text(palette.displayName) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SampleHealthMetricsSection() {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeader(
            title = "Design System Preview (Synthetic Sample)",
            subtitle = "Tabular numerals (tnum) + non-color status icons and labels"
        )
        HealthMetricCard(
            title = "Daily Recovery",
            value = "84",
            unit = "/ 100",
            category = HealthCategory.Recovery,
            status = HealthStatus.Optimal,
            deltaText = "+9 pts vs 30d rolling baseline",
            subtitle = "Synthesized from overnight HRV, RHR, and sleep"
        )
        HealthMetricCard(
            title = "Overnight HRV (RMSSD)",
            value = "62",
            unit = "ms",
            category = HealthCategory.Vitals,
            status = HealthStatus.Moderate,
            deltaText = "Within 7d normal range (58–66 ms)",
            subtitle = "Demo preview · Zero personal data"
        )
        HealthMetricCard(
            title = "Sleep Duration",
            value = "6h 18m",
            category = HealthCategory.Sleep,
            status = HealthStatus.Attention,
            statusLabel = "Below target",
            deltaText = "-1h 12m vs 7h 30m sleep need"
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
private fun AppUpdateCard(currentVersionCode: Int, appUpdater: AppUpdater) {
    val scope = rememberCoroutineScope()
    var updateState by remember { mutableStateOf<AppUpdateUiState>(AppUpdateUiState.Idle) }
    var pendingRelease by remember { mutableStateOf<ReleaseCandidate?>(null) }

    fun checkUpdates() {
        scope.launch {
            updateState = AppUpdateUiState.Checking
            updateState = when (val result = appUpdater.checkForUpdate(currentVersionCode)) {
                UpdateCheckResult.UpToDate -> AppUpdateUiState.UpToDate
                is UpdateCheckResult.UpdateAvailable -> {
                    pendingRelease = result.release
                    AppUpdateUiState.Available(result.release)
                }
                is UpdateCheckResult.Error -> AppUpdateUiState.Error(result.message)
            }
        }
    }

    fun installRelease(release: ReleaseCandidate) {
        scope.launch {
            pendingRelease = release
            updateState = AppUpdateUiState.Downloading
            updateState = appUpdater.downloadAndInstall(release)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeader(
            title = "App Updates",
            subtitle = "In-place signed APK updates via GitHub Releases"
        )
        val errorState = updateState as? AppUpdateUiState.Error
        if (errorState != null) {
            ErrorBanner(
                title = "Update check failed",
                message = errorState.message,
                onRetry = ::checkUpdates,
                onDismiss = { updateState = AppUpdateUiState.Idle }
            )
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
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = updateStatusMessage(updateState),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                AppUpdateActions(
                    state = updateState,
                    pendingRelease = pendingRelease,
                    onCheck = ::checkUpdates,
                    onInstall = ::installRelease,
                    onOpenSettings = appUpdater::openInstallPermissionSettings
                )
            }
        }
    }
}

@Composable
private fun AppUpdateActions(
    state: AppUpdateUiState,
    pendingRelease: ReleaseCandidate?,
    onCheck: () -> Unit,
    onInstall: (ReleaseCandidate) -> Unit,
    onOpenSettings: () -> Unit
) {
    when (state) {
        AppUpdateUiState.Checking, AppUpdateUiState.Downloading -> {
            Button(onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth()) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (state == AppUpdateUiState.Checking) "Checking..." else "Downloading...")
            }
        }
        is AppUpdateUiState.Available -> {
            Button(
                onClick = { onInstall(state.release) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Download & Install ${state.release.tagName}")
            }
        }
        AppUpdateUiState.PermissionRequired -> {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onOpenSettings, modifier = Modifier.fillMaxWidth()) {
                    Text("Allow App Installs in Settings")
                }
                if (pendingRelease != null) {
                    OutlinedButton(
                        onClick = { onInstall(pendingRelease) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Retry Install (${pendingRelease.tagName})")
                    }
                }
            }
        }
        else -> {
            OutlinedButton(onClick = onCheck, modifier = Modifier.fillMaxWidth()) {
                Text("Check for Updates")
            }
        }
    }
}

private fun updateStatusMessage(state: AppUpdateUiState): String = when (state) {
    AppUpdateUiState.Idle ->
        "Check GitHub Releases directly to download and install newer signed builds."
    AppUpdateUiState.Checking ->
        "Checking GitHub Releases for a newer version..."
    AppUpdateUiState.UpToDate ->
        "You are running the latest published release."
    is AppUpdateUiState.Available ->
        "Update available: ${state.release.tagName} (build ${state.release.versionCode})."
    AppUpdateUiState.Downloading ->
        "Downloading signed APK from GitHub Releases..."
    AppUpdateUiState.InstallPrompted ->
        "Android installer opened. Confirm the prompt to update in place."
    AppUpdateUiState.PermissionRequired ->
        "Enable \"Install unknown apps\" for Health is Wealth, then tap Retry Install."
    is AppUpdateUiState.Error ->
        "Last check encountered an error. Use Retry above or Check for Updates below."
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
