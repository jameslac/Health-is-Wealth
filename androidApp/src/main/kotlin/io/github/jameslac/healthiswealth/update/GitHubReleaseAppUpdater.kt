package io.github.jameslac.healthiswealth.update

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.content.pm.PackageInfoCompat
import io.github.jameslac.healthiswealth.core.domain.OpenPullRequestInfo
import io.github.jameslac.healthiswealth.core.domain.PreviewCheckResult
import io.github.jameslac.healthiswealth.core.domain.PreviewReleaseParser
import io.github.jameslac.healthiswealth.core.domain.ReleaseCandidate
import io.github.jameslac.healthiswealth.core.domain.ReleaseVersionParser
import io.github.jameslac.healthiswealth.core.domain.UpdateChannel
import io.github.jameslac.healthiswealth.core.domain.UpdateCheckResult
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONException

/**
 * Checks GitHub Releases for newer signed Stable APKs (and, in debug builds only, open-PR `.debug`
 * Preview APKs), downloads them over HTTPS to app cache, and launches Android's package installer
 * via [FileProvider].
 */
class GitHubReleaseAppUpdater(private val context: Context, private val allowPreviewChannel: Boolean = false) :
    AppUpdater {
    override val isSupported: Boolean = true

    override suspend fun checkForUpdate(currentVersionCode: Int): UpdateCheckResult = withContext(Dispatchers.IO) {
        try {
            val installedStableCode = if (context.packageName == STABLE_PACKAGE_ID) {
                currentVersionCode
            } else {
                getInstalledVersionCode(STABLE_PACKAGE_ID)
            }
            when (val response = GitHubHttpTransport.fetchJson(LATEST_RELEASE_API)) {
                is GitHubApiResponse.NotFound ->
                    UpdateCheckResult.Error("No Stable releases published yet on GitHub.")
                is GitHubApiResponse.HttpError ->
                    UpdateCheckResult.Error(response.message)
                is GitHubApiResponse.Success -> {
                    val candidate = GitHubReleaseJsonParser.parseLatestStableRelease(
                        rawJson = response.body,
                        owner = REPO_OWNER,
                        repo = REPO_NAME
                    )
                    when {
                        candidate == null ->
                            UpdateCheckResult.Error("Latest GitHub release has no valid APK asset.")
                        installedStableCode == null ||
                            ReleaseVersionParser.isNewerRelease(installedStableCode, candidate.versionCode) ->
                            UpdateCheckResult.UpdateAvailable(candidate)
                        else -> UpdateCheckResult.UpToDate
                    }
                }
            }
        } catch (e: IOException) {
            UpdateCheckResult.Error("Network error checking updates: ${e.message ?: "unknown"}")
        } catch (e: JSONException) {
            UpdateCheckResult.Error("Unexpected GitHub response: ${e.message ?: "invalid JSON"}")
        }
    }

    override suspend fun checkForPreviewReleases(): PreviewCheckResult = if (!allowPreviewChannel) {
        PreviewCheckResult.Error(PREVIEW_CHANNEL_DISABLED_MESSAGE)
    } else {
        withContext(Dispatchers.IO) {
            try {
                when (val pullsResponse = GitHubHttpTransport.fetchJson(OPEN_PULLS_API)) {
                    is GitHubApiResponse.NotFound -> PreviewCheckResult.NoOpenPullRequests
                    is GitHubApiResponse.HttpError -> PreviewCheckResult.Error(pullsResponse.message)
                    is GitHubApiResponse.Success -> {
                        val openPulls = GitHubReleaseJsonParser.parseOpenPullRequests(pullsResponse.body)
                        if (openPulls.isEmpty()) {
                            PreviewCheckResult.NoOpenPullRequests
                        } else {
                            resolveOpenPullRequestPreviews(openPulls)
                        }
                    }
                }
            } catch (e: IOException) {
                PreviewCheckResult.Error("Network error checking PR previews: ${e.message ?: "unknown"}")
            } catch (e: JSONException) {
                PreviewCheckResult.Error("Unexpected GitHub response: ${e.message ?: "invalid JSON"}")
            }
        }
    }

    override suspend fun downloadAndInstall(release: ReleaseCandidate): AppUpdateUiState = when {
        !allowPreviewChannel && release.channel != UpdateChannel.STABLE ->
            AppUpdateUiState.Error(PREVIEW_CHANNEL_DISABLED_MESSAGE)
        !ReleaseVersionParser.isTrustedApkDownloadUrl(release.apkDownloadUrl, REPO_OWNER, REPO_NAME) ->
            AppUpdateUiState.Error("Blocked untrusted APK download URL.")
        !context.packageManager.canRequestPackageInstalls() ->
            AppUpdateUiState.PermissionRequired
        else -> fetchAndPromptInstall(release.apkDownloadUrl, release.channel)
    }

    override fun openInstallPermissionSettings() {
        context.launchFirstSupportedSettingsIntent(
            listOf(
                Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                    data = Uri.parse("package:${context.packageName}")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                },
                Intent(Settings.ACTION_SECURITY_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                },
                Intent(Settings.ACTION_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        )
    }

    override fun openPreviewAppSettings() {
        if (allowPreviewChannel) {
            context.launchFirstSupportedSettingsIntent(
                listOf(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                        data = Uri.parse("package:$PREVIEW_PACKAGE_ID")
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    },
                    Intent(Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    },
                    Intent(Settings.ACTION_SETTINGS).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
            )
        }
    }

    private fun resolveOpenPullRequestPreviews(openPulls: List<OpenPullRequestInfo>): PreviewCheckResult =
        when (val releasesResponse = GitHubHttpTransport.fetchJson(RELEASES_LIST_API)) {
            is GitHubApiResponse.NotFound -> PreviewCheckResult.NoPreviewBuildsPublished(openPulls.size)
            is GitHubApiResponse.HttpError -> PreviewCheckResult.Error(releasesResponse.message)
            is GitHubApiResponse.Success -> {
                val releases = GitHubReleaseJsonParser.parseReleasesList(releasesResponse.body)
                val previews = PreviewReleaseParser.matchOpenPullRequestPreviews(
                    openPullRequests = openPulls,
                    releases = releases,
                    owner = REPO_OWNER,
                    repo = REPO_NAME
                )
                if (previews.isEmpty()) {
                    PreviewCheckResult.NoPreviewBuildsPublished(openPulls.size)
                } else {
                    PreviewCheckResult.PreviewsAvailable(
                        previews = previews,
                        installedPreviewVersionCode = getInstalledVersionCode(PREVIEW_PACKAGE_ID),
                        pendingPullRequestCount = (openPulls.size - previews.size).coerceAtLeast(0)
                    )
                }
            }
        }

    private suspend fun fetchAndPromptInstall(apkUrl: String, channel: UpdateChannel): AppUpdateUiState {
        val targetFile = File(File(context.cacheDir, UPDATE_CACHE_DIR), UPDATE_APK_NAME)
        return try {
            val downloaded = withContext(Dispatchers.IO) {
                GitHubHttpTransport.downloadToCacheFile(apkUrl, targetFile)
            }
            if (downloaded) {
                launchApkInstaller(targetFile, channel)
            } else {
                AppUpdateUiState.Error("Could not download APK from GitHub Releases.")
            }
        } catch (e: IOException) {
            AppUpdateUiState.Error("Failed to download update: ${e.message ?: "I/O error"}")
        }
    }

    private fun launchApkInstaller(apkFile: File, channel: UpdateChannel): AppUpdateUiState = try {
        val apkUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, APK_MIME_TYPE)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        AppUpdateUiState.InstallPrompted(channel)
    } catch (e: ActivityNotFoundException) {
        AppUpdateUiState.Error("No Android package installer available: ${e.message ?: "not found"}")
    } catch (e: SecurityException) {
        AppUpdateUiState.Error("Installer permission denied: ${e.message ?: "security error"}")
    }

    private fun getInstalledVersionCode(packageName: String): Int? = try {
        val packageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.packageManager.getPackageInfo(
                packageName,
                PackageManager.PackageInfoFlags.of(0)
            )
        } else {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(packageName, 0)
        }
        PackageInfoCompat.getLongVersionCode(packageInfo).toInt()
    } catch (_: PackageManager.NameNotFoundException) {
        null
    }

    internal companion object {
        const val REPO_OWNER = "jameslac"
        const val REPO_NAME = "Health-is-Wealth"
        const val STABLE_PACKAGE_ID = "io.github.jameslac.healthiswealth"
        const val PREVIEW_PACKAGE_ID = "io.github.jameslac.healthiswealth.debug"
        const val PREVIEW_CHANNEL_DISABLED_MESSAGE =
            "PR preview builds are only available in Debug builds."
        const val LATEST_RELEASE_API =
            "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases/latest"
        const val OPEN_PULLS_API =
            "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/pulls?state=open&per_page=30"
        const val RELEASES_LIST_API =
            "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases?per_page=30"
        const val USER_AGENT = "Health-is-Wealth-Android"
        const val UPDATE_CACHE_DIR = "updates"
        const val UPDATE_APK_NAME = "health-is-wealth-update.apk"
        const val APK_MIME_TYPE = "application/vnd.android.package-archive"
        const val HTTP_OK = 200
        const val HTTP_FORBIDDEN = 403
        const val HTTP_NOT_FOUND = 404
        const val HTTP_TOO_MANY_REQUESTS = 429
        const val HTTP_REDIRECT_MIN = 300
        const val HTTP_REDIRECT_MAX = 399
        const val MAX_REDIRECTS = 5
        const val CONNECT_TIMEOUT_MS = 15_000
        const val READ_TIMEOUT_MS = 30_000
        const val COPY_BUFFER_BYTES = 8192
        const val MAX_APK_BYTES = 150L * 1024L * 1024L
    }
}

private fun Context.launchFirstSupportedSettingsIntent(candidateIntents: List<Intent>) {
    for (intent in candidateIntents) {
        try {
            startActivity(intent)
            return
        } catch (_: ActivityNotFoundException) {
            // Fall back to the next settings screen when unsupported on this device.
        } catch (_: SecurityException) {
            // Fall back to the next settings screen when restricted by device policy.
        }
    }
}

private sealed interface GitHubApiResponse {
    data class Success(val body: String) : GitHubApiResponse

    data object NotFound : GitHubApiResponse

    data class HttpError(val message: String) : GitHubApiResponse
}

private object GitHubHttpTransport {
    fun fetchJson(apiUrl: String): GitHubApiResponse {
        val connection = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = GitHubReleaseAppUpdater.CONNECT_TIMEOUT_MS
            readTimeout = GitHubReleaseAppUpdater.READ_TIMEOUT_MS
            setRequestProperty("Accept", "application/vnd.github+json")
            setRequestProperty("User-Agent", GitHubReleaseAppUpdater.USER_AGENT)
        }
        return try {
            when (val code = connection.responseCode) {
                GitHubReleaseAppUpdater.HTTP_OK -> {
                    val body = connection.inputStream.bufferedReader().use { it.readText() }
                    GitHubApiResponse.Success(body)
                }
                GitHubReleaseAppUpdater.HTTP_NOT_FOUND -> GitHubApiResponse.NotFound
                GitHubReleaseAppUpdater.HTTP_FORBIDDEN, GitHubReleaseAppUpdater.HTTP_TOO_MANY_REQUESTS ->
                    GitHubApiResponse.HttpError(
                        "GitHub API rate limit reached. Please try again in a few minutes."
                    )
                else ->
                    GitHubApiResponse.HttpError("GitHub returned HTTP $code while checking for updates.")
            }
        } finally {
            connection.disconnect()
        }
    }

    fun downloadToCacheFile(initialUrl: String, destination: File): Boolean {
        val connection = openHttpsFollowingRedirects(initialUrl) ?: return false
        return try {
            if (connection.responseCode == GitHubReleaseAppUpdater.HTTP_OK) {
                copyStreamToDestination(connection, destination)
            } else {
                false
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun copyStreamToDestination(connection: HttpURLConnection, destination: File): Boolean {
        if (connection.contentLengthLong > GitHubReleaseAppUpdater.MAX_APK_BYTES) {
            throw IOException("Update APK exceeds maximum allowed size.")
        }
        destination.parentFile?.mkdirs()
        val tempFile = File(destination.parentFile, "${destination.name}.tmp")
        var succeeded = false
        try {
            connection.inputStream.use { input ->
                tempFile.outputStream().use { output ->
                    copyBounded(
                        input = input,
                        output = output,
                        maxBytes = GitHubReleaseAppUpdater.MAX_APK_BYTES,
                        bufferSize = GitHubReleaseAppUpdater.COPY_BUFFER_BYTES
                    )
                }
            }
            if (destination.exists()) {
                destination.delete()
            }
            succeeded = tempFile.renameTo(destination)
            return succeeded
        } finally {
            if (!succeeded) {
                tempFile.delete()
            }
        }
    }

    private fun openHttpsFollowingRedirects(initialUrl: String): HttpURLConnection? {
        var currentUrl = initialUrl
        var hops = 0
        var resolved: HttpURLConnection? = null
        while (hops <= GitHubReleaseAppUpdater.MAX_REDIRECTS && resolved == null) {
            if (!ReleaseVersionParser.isTrustedReleaseRedirectUrl(currentUrl)) {
                return null
            }
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = GitHubReleaseAppUpdater.CONNECT_TIMEOUT_MS
                readTimeout = GitHubReleaseAppUpdater.READ_TIMEOUT_MS
                setRequestProperty("User-Agent", GitHubReleaseAppUpdater.USER_AGENT)
            }
            if (conn.responseCode in
                GitHubReleaseAppUpdater.HTTP_REDIRECT_MIN..GitHubReleaseAppUpdater.HTTP_REDIRECT_MAX
            ) {
                val nextUrl = conn.getHeaderField("Location").orEmpty()
                conn.disconnect()
                currentUrl = nextUrl
                hops += 1
            } else {
                resolved = conn
            }
        }
        return resolved
    }

    private fun copyBounded(input: InputStream, output: OutputStream, maxBytes: Long, bufferSize: Int) {
        val buffer = ByteArray(bufferSize)
        var totalBytes = 0L
        var bytesRead = input.read(buffer)
        while (bytesRead >= 0) {
            totalBytes += bytesRead
            if (totalBytes > maxBytes) {
                throw IOException("Update APK exceeds maximum allowed size.")
            }
            output.write(buffer, 0, bytesRead)
            bytesRead = input.read(buffer)
        }
    }
}
