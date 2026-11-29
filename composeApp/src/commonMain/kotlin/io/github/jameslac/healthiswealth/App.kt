package io.github.jameslac.healthiswealth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.unit.dp
import io.github.jameslac.healthiswealth.core.domain.AppBuildInfo
import io.github.jameslac.healthiswealth.core.domain.ReleaseCandidate
import io.github.jameslac.healthiswealth.core.domain.UpdateCheckResult
import io.github.jameslac.healthiswealth.ui.theme.HealthIsWealthTheme
import io.github.jameslac.healthiswealth.update.AppUpdateUiState
import io.github.jameslac.healthiswealth.update.AppUpdater
import io.github.jameslac.healthiswealth.update.UnsupportedAppUpdater
import kotlinx.coroutines.launch
import org.jetbrains.compose.ui.tooling.preview.Preview

private const val METADATA_CARD_ALPHA = 0.55f

/**
 * Shared Compose Multiplatform root screen confirming device installation, build metadata,
 * and in-place updates across Android and iOS.
 */
@Composable
fun App(
    buildInfo: AppBuildInfo,
    applicationId: String,
    modifier: Modifier = Modifier,
    appUpdater: AppUpdater = UnsupportedAppUpdater
) {
    HealthIsWealthTheme {
        Scaffold(modifier = modifier.fillMaxSize()) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 32.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(
                        text = if (buildInfo.isDebug) "DEBUG BUILD" else "RELEASE BUILD",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = buildInfo.appName,
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Hello World — KMP & Compose Multiplatform Ready",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(
                            alpha = METADATA_CARD_ALPHA
                        )
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Installed Build Metadata",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        HorizontalDivider()
                        BuildMetadataRow(label = "Version", value = buildInfo.formattedVersion)
                        BuildMetadataRow(label = "Build Type", value = buildInfo.buildType)
                        BuildMetadataRow(label = "App ID", value = applicationId)
                    }
                }

                if (appUpdater.isSupported) {
                    AppUpdateCard(
                        currentVersionCode = buildInfo.versionCode,
                        appUpdater = appUpdater
                    )
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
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
                                "version code, this screen will update in place without losing local data.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
            }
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

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "App Updates (GitHub Releases)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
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

private fun updateStatusMessage(state: AppUpdateUiState): String =
    when (state) {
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
            state.message
    }

@Composable
private fun BuildMetadataRow(label: String, value: String) {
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
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Medium,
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
