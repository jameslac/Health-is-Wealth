package io.github.jameslac.healthiswealth.update

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.jameslac.healthiswealth.core.designsystem.component.ErrorBanner
import io.github.jameslac.healthiswealth.core.designsystem.component.SectionHeader
import io.github.jameslac.healthiswealth.core.domain.PreviewCheckResult
import io.github.jameslac.healthiswealth.core.domain.ReleaseCandidate
import io.github.jameslac.healthiswealth.core.domain.UpdateChannel
import io.github.jameslac.healthiswealth.core.domain.UpdateCheckResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

private const val PREVIEW_CHANNEL_DISABLED_ERROR =
    "PR preview builds are only available in Debug builds."

@Stable
internal class AppUpdateCardController(
    private val scope: CoroutineScope,
    private val currentVersionCode: Int,
    val appUpdater: AppUpdater,
    val allowPreviewChannel: Boolean,
    initialChannel: UpdateChannel
) {
    var selectedChannel by mutableStateOf(
        if (allowPreviewChannel) initialChannel else UpdateChannel.STABLE
    )
        private set
    var updateState by mutableStateOf<AppUpdateUiState>(AppUpdateUiState.Idle)
        private set
    var pendingRelease by mutableStateOf<ReleaseCandidate?>(null)
        private set
    var cachedPreviews by mutableStateOf<AppUpdateUiState.PreviewsLoaded?>(null)
        private set
    var selectedPreviewTag by mutableStateOf<String?>(null)

    val isBusy: Boolean
        get() = updateState is AppUpdateUiState.Checking || updateState is AppUpdateUiState.Downloading

    fun switchChannel(channel: UpdateChannel) {
        val isAllowedChannel = channel == UpdateChannel.STABLE || allowPreviewChannel
        if (!isBusy && isAllowedChannel && channel != selectedChannel) {
            selectedChannel = channel
            pendingRelease = null
            val existingPreviews = cachedPreviews
            updateState = if (channel == UpdateChannel.PREVIEW && existingPreviews != null) {
                existingPreviews
            } else {
                AppUpdateUiState.Idle
            }
        }
    }

    fun dismissError() {
        val existingPreviews = cachedPreviews
        updateState = if (allowPreviewChannel && selectedChannel == UpdateChannel.PREVIEW && existingPreviews != null) {
            existingPreviews
        } else {
            AppUpdateUiState.Idle
        }
    }

    fun checkStableUpdates() {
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

    fun checkPreviewUpdates() {
        if (!allowPreviewChannel) {
            updateState = AppUpdateUiState.Error(PREVIEW_CHANNEL_DISABLED_ERROR)
        } else {
            scope.launch {
                updateState = AppUpdateUiState.Checking
                updateState = mapPreviewResult(appUpdater.checkForPreviewReleases())
            }
        }
    }

    fun installRelease(release: ReleaseCandidate) {
        if (!allowPreviewChannel && release.channel != UpdateChannel.STABLE) {
            updateState = AppUpdateUiState.Error(PREVIEW_CHANNEL_DISABLED_ERROR)
        } else {
            scope.launch {
                pendingRelease = release
                updateState = AppUpdateUiState.Downloading(release.tagName)
                updateState = appUpdater.downloadAndInstall(release)
            }
        }
    }

    private fun mapPreviewResult(result: PreviewCheckResult): AppUpdateUiState = when (result) {
        PreviewCheckResult.NoOpenPullRequests -> {
            cachedPreviews = null
            AppUpdateUiState.NoOpenPullRequests
        }
        is PreviewCheckResult.NoPreviewBuildsPublished -> {
            cachedPreviews = null
            AppUpdateUiState.NoPreviewBuildsPublished(result.openPullRequestCount)
        }
        is PreviewCheckResult.PreviewsAvailable -> {
            val loaded = AppUpdateUiState.PreviewsLoaded(
                previews = result.previews,
                installedPreviewVersionCode = result.installedPreviewVersionCode,
                pendingPullRequestCount = result.pendingPullRequestCount
            )
            cachedPreviews = loaded
            if (result.previews.none { it.tagName == selectedPreviewTag }) {
                selectedPreviewTag = result.previews.firstOrNull()?.tagName
            }
            loaded
        }
        is PreviewCheckResult.Error -> AppUpdateUiState.Error(result.message)
    }
}

@Composable
fun AppUpdateCard(
    currentVersionCode: Int,
    isRunningDebugBuild: Boolean,
    appUpdater: AppUpdater,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val defaultChannel = if (isRunningDebugBuild) UpdateChannel.PREVIEW else UpdateChannel.STABLE
    var savedChannelName by rememberSaveable(isRunningDebugBuild) { mutableStateOf(defaultChannel.name) }
    val resolvedChannel = if (isRunningDebugBuild) {
        UpdateChannel.entries.firstOrNull { it.name == savedChannelName } ?: defaultChannel
    } else {
        UpdateChannel.STABLE
    }
    val controller = remember(currentVersionCode, isRunningDebugBuild, appUpdater) {
        AppUpdateCardController(
            scope = scope,
            currentVersionCode = currentVersionCode,
            appUpdater = appUpdater,
            allowPreviewChannel = isRunningDebugBuild,
            initialChannel = resolvedChannel
        )
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SectionHeader(
            title = "App Updates",
            subtitle = if (controller.allowPreviewChannel) {
                "Stable releases & side-by-side PR preview builds via GitHub Releases"
            } else {
                "Signed in-place updates via GitHub Releases"
            }
        )
        val errorState = controller.updateState as? AppUpdateUiState.Error
        if (errorState != null) {
            ErrorBanner(
                title = "Update check failed",
                message = errorState.message,
                onRetry = if (controller.allowPreviewChannel && controller.selectedChannel == UpdateChannel.PREVIEW) {
                    controller::checkPreviewUpdates
                } else {
                    controller::checkStableUpdates
                },
                onDismiss = controller::dismissError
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
                if (controller.allowPreviewChannel) {
                    UpdateChannelSelector(
                        selectedChannel = controller.selectedChannel,
                        enabled = !controller.isBusy,
                        onSelectChannel = { channel ->
                            savedChannelName = channel.name
                            controller.switchChannel(channel)
                        }
                    )
                }
                Text(
                    text = AppUpdateStatusFormatter.format(controller.updateState, controller.selectedChannel),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (controller.allowPreviewChannel && controller.selectedChannel == UpdateChannel.PREVIEW) {
                    PreviewChannelSection(controller = controller)
                } else {
                    StableChannelActions(controller = controller)
                }
            }
        }
    }
}

@Composable
private fun UpdateChannelSelector(
    selectedChannel: UpdateChannel,
    enabled: Boolean,
    onSelectChannel: (UpdateChannel) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FilterChip(
            selected = selectedChannel == UpdateChannel.STABLE,
            onClick = { onSelectChannel(UpdateChannel.STABLE) },
            enabled = enabled,
            label = { Text("Stable") },
            modifier = Modifier.weight(1f)
        )
        FilterChip(
            selected = selectedChannel == UpdateChannel.PREVIEW,
            onClick = { onSelectChannel(UpdateChannel.PREVIEW) },
            enabled = enabled,
            label = { Text("Preview (Open PRs)") },
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun StableChannelActions(controller: AppUpdateCardController) {
    when (val state = controller.updateState) {
        AppUpdateUiState.Checking -> BusyActionButton(label = "Checking...")
        is AppUpdateUiState.Downloading -> BusyActionButton(label = "Downloading ${state.tagName}...")
        is AppUpdateUiState.Available -> {
            Button(
                onClick = { controller.installRelease(state.release) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Download & Install ${state.release.tagName}")
            }
        }
        AppUpdateUiState.PermissionRequired -> {
            PermissionRequiredActions(
                pendingRelease = controller.pendingRelease,
                onOpenSettings = controller.appUpdater::openInstallPermissionSettings,
                onRetryInstall = controller::installRelease
            )
        }
        else -> {
            OutlinedButton(onClick = controller::checkStableUpdates, modifier = Modifier.fillMaxWidth()) {
                Text("Check for Updates")
            }
        }
    }
}

@Composable
private fun PreviewChannelSection(controller: AppUpdateCardController) {
    val state = controller.updateState
    val activePreviewsState = (state as? AppUpdateUiState.PreviewsLoaded) ?: controller.cachedPreviews

    if (activePreviewsState != null && activePreviewsState.previews.isNotEmpty()) {
        val selectedCandidate = activePreviewsState.previews.firstOrNull {
            it.tagName == controller.selectedPreviewTag
        } ?: activePreviewsState.previews.first()
        val installedCode = activePreviewsState.installedPreviewVersionCode

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                activePreviewsState.previews.forEach { candidate ->
                    PreviewPullRequestItem(
                        candidate = candidate,
                        isSelected = candidate.tagName == selectedCandidate.tagName,
                        installedPreviewVersionCode = installedCode,
                        enabled = !controller.isBusy,
                        onSelect = { controller.selectedPreviewTag = candidate.tagName }
                    )
                }
                if (activePreviewsState.pendingPullRequestCount > 0) {
                    Text(
                        text = "${activePreviewsState.pendingPullRequestCount} other open PR(s) do not have " +
                            "a published preview APK yet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            PreviewInstallControls(
                controller = controller,
                selectedCandidate = selectedCandidate,
                installedPreviewVersionCode = installedCode
            )
        }
    } else {
        when (state) {
            AppUpdateUiState.Checking -> BusyActionButton(label = "Checking Open PRs...")
            is AppUpdateUiState.Downloading -> BusyActionButton(label = "Downloading ${state.tagName}...")
            AppUpdateUiState.PermissionRequired -> {
                PermissionRequiredActions(
                    pendingRelease = controller.pendingRelease,
                    onOpenSettings = controller.appUpdater::openInstallPermissionSettings,
                    onRetryInstall = controller::installRelease
                )
            }
            else -> {
                OutlinedButton(onClick = controller::checkPreviewUpdates, modifier = Modifier.fillMaxWidth()) {
                    Text("Load Open PR Previews")
                }
            }
        }
    }
}

@Composable
private fun PreviewInstallControls(
    controller: AppUpdateCardController,
    selectedCandidate: ReleaseCandidate,
    installedPreviewVersionCode: Int?
) {
    val requiresDowngradeUninstall =
        installedPreviewVersionCode != null && selectedCandidate.versionCode < installedPreviewVersionCode

    when (val state = controller.updateState) {
        AppUpdateUiState.Checking -> BusyActionButton(label = "Refreshing Open PRs...")
        is AppUpdateUiState.Downloading -> BusyActionButton(label = "Downloading ${state.tagName}...")
        AppUpdateUiState.PermissionRequired -> {
            PermissionRequiredActions(
                pendingRelease = controller.pendingRelease,
                onOpenSettings = controller.appUpdater::openInstallPermissionSettings,
                onRetryInstall = controller::installRelease
            )
        }
        else -> {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (requiresDowngradeUninstall) {
                    Text(
                        text = "Installed .debug preview is build $installedPreviewVersionCode, which is higher " +
                            "than this PR's build ${selectedCandidate.versionCode}. Uninstall Health is Wealth " +
                            "(Debug) first (your Stable app data is unaffected) or re-run CI on this PR.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                    OutlinedButton(
                        onClick = controller.appUpdater::openPreviewAppSettings,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Open Debug App Info to Uninstall")
                    }
                }
                val labelTarget = selectedCandidate.pullRequestNumber?.let { "PR #$it" } ?: selectedCandidate.tagName
                val installLabel = when {
                    installedPreviewVersionCode == null -> "Download & Install $labelTarget (.debug)"
                    installedPreviewVersionCode == selectedCandidate.versionCode -> "Reinstall $labelTarget (.debug)"
                    selectedCandidate.versionCode > installedPreviewVersionCode -> "Update .debug to $labelTarget"
                    else -> "Download & Install $labelTarget (.debug)"
                }
                Button(
                    onClick = { controller.installRelease(selectedCandidate) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(installLabel)
                }
                OutlinedButton(
                    onClick = controller::checkPreviewUpdates,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Refresh Open PRs")
                }
            }
        }
    }
}

@Composable
private fun PreviewPullRequestItem(
    candidate: ReleaseCandidate,
    isSelected: Boolean,
    installedPreviewVersionCode: Int?,
    enabled: Boolean,
    onSelect: () -> Unit
) {
    val borderColor = if (isSelected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }
    val containerColor = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onSelect),
        shape = MaterialTheme.shapes.medium,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(
                selected = isSelected,
                onClick = onSelect,
                enabled = enabled
            )
            Spacer(modifier = Modifier.width(4.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                val prPrefix = candidate.pullRequestNumber?.let { "PR #$it" } ?: candidate.tagName
                val draftTag = if (candidate.isDraftPr) " [Draft]" else ""
                val headline = candidate.title?.takeIf { it.isNotBlank() }
                    ?.let { "$prPrefix$draftTag: $it" }
                    ?: "$prPrefix$draftTag"
                Text(
                    text = headline,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                val sublineParts = buildList {
                    candidate.branchName?.let(::add)
                    candidate.commitSha?.let(::add)
                    add("build ${candidate.versionCode}")
                    if (installedPreviewVersionCode != null && installedPreviewVersionCode == candidate.versionCode) {
                        add("installed")
                    }
                }
                Text(
                    text = sublineParts.joinToString(" • "),
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun BusyActionButton(label: String) {
    Button(onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth()) {
        CircularProgressIndicator(
            modifier = Modifier.size(16.dp),
            strokeWidth = 2.dp
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(label)
    }
}

@Composable
private fun PermissionRequiredActions(
    pendingRelease: ReleaseCandidate?,
    onOpenSettings: () -> Unit,
    onRetryInstall: (ReleaseCandidate) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = onOpenSettings, modifier = Modifier.fillMaxWidth()) {
            Text("Allow App Installs in Settings")
        }
        if (pendingRelease != null) {
            OutlinedButton(
                onClick = { onRetryInstall(pendingRelease) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Retry Install (${pendingRelease.tagName})")
            }
        }
    }
}

private object AppUpdateStatusFormatter {
    fun format(state: AppUpdateUiState, channel: UpdateChannel): String = when (state) {
        AppUpdateUiState.Idle -> idleMessage(channel)
        AppUpdateUiState.Checking -> checkingMessage(channel)
        AppUpdateUiState.UpToDate -> "You are running the latest published Stable release."
        is AppUpdateUiState.Available ->
            "Update available: ${state.release.tagName} (build ${state.release.versionCode})."
        AppUpdateUiState.NoOpenPullRequests -> "No open pull requests found on GitHub."
        is AppUpdateUiState.NoPreviewBuildsPublished ->
            "Found ${state.openPullRequestCount} open PR(s), but none have a published pr-<number> preview APK yet."
        is AppUpdateUiState.PreviewsLoaded -> previewsLoadedMessage(state.installedPreviewVersionCode)
        is AppUpdateUiState.Downloading -> "Downloading ${state.tagName} APK from GitHub Releases..."
        is AppUpdateUiState.InstallPrompted -> installPromptedMessage(state.channel)
        AppUpdateUiState.PermissionRequired ->
            "Enable \"Install unknown apps\" for this app, then tap Retry Install."
        is AppUpdateUiState.Error -> state.message
    }

    private fun idleMessage(channel: UpdateChannel): String = if (channel == UpdateChannel.STABLE) {
        "Check GitHub Releases directly to download and install newer signed builds."
    } else {
        "Browse open pull requests and install side-by-side .debug preview builds without touching Stable data."
    }

    private fun checkingMessage(channel: UpdateChannel): String = if (channel == UpdateChannel.STABLE) {
        "Checking GitHub Releases for a newer version..."
    } else {
        "Checking GitHub for open PR preview builds..."
    }

    private fun previewsLoadedMessage(installedPreviewCode: Int?): String {
        val installedNote = installedPreviewCode?.let { " Installed .debug: build $it." }.orEmpty()
        return "Select an open PR below to install its side-by-side .debug preview.$installedNote"
    }

    private fun installPromptedMessage(channel: UpdateChannel): String = if (channel == UpdateChannel.STABLE) {
        "Android installer opened. Confirm the prompt to update Health is Wealth in place."
    } else {
        "Android installer opened. Confirm the prompt to install Health is Wealth (Debug) side-by-side."
    }
}
