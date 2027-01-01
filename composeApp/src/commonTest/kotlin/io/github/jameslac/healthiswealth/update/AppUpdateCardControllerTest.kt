package io.github.jameslac.healthiswealth.update

import io.github.jameslac.healthiswealth.core.domain.AppBuildInfo
import io.github.jameslac.healthiswealth.core.domain.PreviewCheckResult
import io.github.jameslac.healthiswealth.core.domain.ReleaseCandidate
import io.github.jameslac.healthiswealth.core.domain.UpdateChannel
import io.github.jameslac.healthiswealth.core.domain.UpdateCheckResult
import io.github.jameslac.healthiswealth.settings.SettingsUiState
import io.github.jameslac.healthiswealth.settings.buildSettingsMenuItems
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest

@OptIn(ExperimentalCoroutinesApi::class)
class AppUpdateCardControllerTest {

    @Test
    fun releaseBuildLocksChannelToStableAndBlocksPreviewChecksAndInstalls() = runTest {
        val fakeUpdater = FakeAppUpdater()
        val controller = AppUpdateCardController(
            scope = this,
            currentVersionCode = 100,
            appUpdater = fakeUpdater,
            allowPreviewChannel = false,
            initialChannel = UpdateChannel.PREVIEW
        )

        assertFalse(controller.allowPreviewChannel)
        assertEquals(UpdateChannel.STABLE, controller.selectedChannel)

        controller.switchChannel(UpdateChannel.PREVIEW)
        assertEquals(UpdateChannel.STABLE, controller.selectedChannel)

        controller.checkPreviewUpdates()
        advanceUntilIdle()
        assertEquals(0, fakeUpdater.previewCheckCount)
        assertIs<AppUpdateUiState.Error>(controller.updateState)

        controller.dismissError()
        assertEquals(AppUpdateUiState.Idle, controller.updateState)

        controller.installRelease(SAMPLE_PREVIEW_CANDIDATE)
        advanceUntilIdle()
        assertTrue(fakeUpdater.installedReleases.isEmpty())
        assertIs<AppUpdateUiState.Error>(controller.updateState)

        controller.checkStableUpdates()
        advanceUntilIdle()
        assertEquals(1, fakeUpdater.stableCheckCount)
        val available = assertIs<AppUpdateUiState.Available>(controller.updateState)
        assertEquals(SAMPLE_STABLE_CANDIDATE, available.release)

        controller.installRelease(SAMPLE_STABLE_CANDIDATE)
        advanceUntilIdle()
        assertEquals(listOf(SAMPLE_STABLE_CANDIDATE), fakeUpdater.installedReleases)
        assertEquals(
            AppUpdateUiState.InstallPrompted(UpdateChannel.STABLE),
            controller.updateState
        )
    }

    @Test
    fun debugBuildSupportsPreviewChannelLoadingCachingAndChannelSwitching() = runTest {
        val fakeUpdater = FakeAppUpdater()
        val controller = AppUpdateCardController(
            scope = this,
            currentVersionCode = 42,
            appUpdater = fakeUpdater,
            allowPreviewChannel = true,
            initialChannel = UpdateChannel.PREVIEW
        )

        assertTrue(controller.allowPreviewChannel)
        assertEquals(UpdateChannel.PREVIEW, controller.selectedChannel)

        controller.checkPreviewUpdates()
        advanceUntilIdle()
        assertEquals(1, fakeUpdater.previewCheckCount)
        val loaded = assertIs<AppUpdateUiState.PreviewsLoaded>(controller.updateState)
        assertEquals(listOf(SAMPLE_PREVIEW_CANDIDATE), loaded.previews)
        assertEquals(SAMPLE_PREVIEW_CANDIDATE.tagName, controller.selectedPreviewTag)

        controller.switchChannel(UpdateChannel.STABLE)
        assertEquals(UpdateChannel.STABLE, controller.selectedChannel)
        assertEquals(AppUpdateUiState.Idle, controller.updateState)

        controller.switchChannel(UpdateChannel.PREVIEW)
        assertEquals(UpdateChannel.PREVIEW, controller.selectedChannel)
        assertEquals(loaded, controller.updateState)

        controller.installRelease(SAMPLE_PREVIEW_CANDIDATE)
        advanceUntilIdle()
        assertEquals(listOf(SAMPLE_PREVIEW_CANDIDATE), fakeUpdater.installedReleases)
        assertEquals(
            AppUpdateUiState.InstallPrompted(UpdateChannel.PREVIEW),
            controller.updateState
        )
    }

    @Test
    fun settingsMenuCheckForUpdatesSubtitleReflectsReleaseVsDebugBuild() {
        val releaseBuild = AppBuildInfo(
            appName = "Health is Wealth",
            versionName = "0.1.0",
            versionCode = 100,
            buildType = "release"
        )
        val debugBuild = AppBuildInfo(
            appName = "Health is Wealth (Debug)",
            versionName = "0.1.0-pr36.abc1234-debug",
            versionCode = 48,
            buildType = "debug"
        )

        val releaseItems = buildSettingsMenuItems(
            uiState = SettingsUiState(),
            buildInfo = releaseBuild,
            isAppUpdaterSupported = true
        )
        val releaseUpdatesItem = releaseItems.single { it.title == "Check for Updates" }
        assertEquals("Signed in-place updates via GitHub Releases", releaseUpdatesItem.subtitle)
        assertFalse(releaseUpdatesItem.subtitle.contains("PR", ignoreCase = true))
        assertFalse(releaseUpdatesItem.subtitle.contains("preview", ignoreCase = true))

        val debugItems = buildSettingsMenuItems(
            uiState = SettingsUiState(),
            buildInfo = debugBuild,
            isAppUpdaterSupported = true
        )
        val debugUpdatesItem = debugItems.single { it.title == "Check for Updates" }
        assertEquals(
            "Stable releases & side-by-side PR preview builds",
            debugUpdatesItem.subtitle
        )
    }

    private class FakeAppUpdater : AppUpdater {
        override val isSupported: Boolean = true
        var stableCheckCount: Int = 0
            private set
        var previewCheckCount: Int = 0
            private set
        val installedReleases = mutableListOf<ReleaseCandidate>()

        override suspend fun checkForUpdate(currentVersionCode: Int): UpdateCheckResult {
            stableCheckCount += 1
            return UpdateCheckResult.UpdateAvailable(SAMPLE_STABLE_CANDIDATE)
        }

        override suspend fun checkForPreviewReleases(): PreviewCheckResult {
            previewCheckCount += 1
            return PreviewCheckResult.PreviewsAvailable(
                previews = listOf(SAMPLE_PREVIEW_CANDIDATE),
                installedPreviewVersionCode = 42,
                pendingPullRequestCount = 0
            )
        }

        override suspend fun downloadAndInstall(release: ReleaseCandidate): AppUpdateUiState {
            installedReleases += release
            return AppUpdateUiState.InstallPrompted(release.channel)
        }

        override fun openInstallPermissionSettings() = Unit

        override fun openPreviewAppSettings() = Unit
    }

    private companion object {
        val SAMPLE_STABLE_CANDIDATE = ReleaseCandidate(
            tagName = "v0.1.1",
            versionName = "0.1.1",
            versionCode = 101,
            apkDownloadUrl = "https://github.com/jameslac/Health-is-Wealth/releases/download/v0.1.1/app.apk",
            releasePageUrl = "https://github.com/jameslac/Health-is-Wealth/releases/tag/v0.1.1",
            channel = UpdateChannel.STABLE
        )

        val SAMPLE_PREVIEW_CANDIDATE = ReleaseCandidate(
            tagName = "pr-36",
            versionName = "0.1.0-pr36.abc1234-debug",
            versionCode = 48,
            apkDownloadUrl = "https://github.com/jameslac/Health-is-Wealth/releases/download/pr-36/app-debug.apk",
            releasePageUrl = "https://github.com/jameslac/Health-is-Wealth/releases/tag/pr-36",
            channel = UpdateChannel.PREVIEW,
            pullRequestNumber = 36,
            title = "Restrict PR previews to debug app",
            branchName = "fix/prod-stable-only-updater",
            commitSha = "abc1234"
        )
    }
}
