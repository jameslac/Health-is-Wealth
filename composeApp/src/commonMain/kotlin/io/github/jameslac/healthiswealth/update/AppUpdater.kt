package io.github.jameslac.healthiswealth.update

import io.github.jameslac.healthiswealth.core.domain.ReleaseCandidate
import io.github.jameslac.healthiswealth.core.domain.UpdateCheckResult

sealed interface AppUpdateUiState {
    data object Idle : AppUpdateUiState

    data object Checking : AppUpdateUiState

    data object UpToDate : AppUpdateUiState

    data class Available(val release: ReleaseCandidate) : AppUpdateUiState

    data object Downloading : AppUpdateUiState

    data object InstallPrompted : AppUpdateUiState

    data object PermissionRequired : AppUpdateUiState

    data class Error(val message: String) : AppUpdateUiState
}

interface AppUpdater {
    val isSupported: Boolean

    suspend fun checkForUpdate(currentVersionCode: Int): UpdateCheckResult

    suspend fun downloadAndInstall(release: ReleaseCandidate): AppUpdateUiState

    fun openInstallPermissionSettings()
}

object UnsupportedAppUpdater : AppUpdater {
    override val isSupported: Boolean = false

    override suspend fun checkForUpdate(currentVersionCode: Int): UpdateCheckResult =
        UpdateCheckResult.Error("In-app updates are not supported on this platform.")

    override suspend fun downloadAndInstall(release: ReleaseCandidate): AppUpdateUiState =
        AppUpdateUiState.Error("In-app updates are not supported on this platform.")

    override fun openInstallPermissionSettings() = Unit
}
