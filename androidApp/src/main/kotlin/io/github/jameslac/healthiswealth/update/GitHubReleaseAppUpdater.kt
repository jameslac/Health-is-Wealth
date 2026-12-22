package io.github.jameslac.healthiswealth.update

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import io.github.jameslac.healthiswealth.core.domain.ReleaseAsset
import io.github.jameslac.healthiswealth.core.domain.ReleaseCandidate
import io.github.jameslac.healthiswealth.core.domain.ReleaseVersionParser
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
import org.json.JSONObject

/**
 * Checks GitHub Releases for newer signed APKs, downloads them over HTTPS to app cache,
 * and launches Android's package installer via [FileProvider].
 */
class GitHubReleaseAppUpdater(private val context: Context) : AppUpdater {
    override val isSupported: Boolean = true

    override suspend fun checkForUpdate(currentVersionCode: Int): UpdateCheckResult = withContext(Dispatchers.IO) {
        try {
            val connection = (URL(LATEST_RELEASE_API).openConnection() as HttpURLConnection).apply {
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", USER_AGENT)
            }
            try {
                handleLatestReleaseResponse(connection, currentVersionCode)
            } finally {
                connection.disconnect()
            }
        } catch (e: IOException) {
            UpdateCheckResult.Error("Network error checking updates: ${e.message ?: "unknown"}")
        } catch (e: JSONException) {
            UpdateCheckResult.Error("Unexpected GitHub response: ${e.message ?: "invalid JSON"}")
        }
    }

    override suspend fun downloadAndInstall(release: ReleaseCandidate): AppUpdateUiState = when {
        !ReleaseVersionParser.isTrustedApkDownloadUrl(release.apkDownloadUrl, REPO_OWNER, REPO_NAME) ->
            AppUpdateUiState.Error("Blocked untrusted APK download URL.")
        !context.packageManager.canRequestPackageInstalls() ->
            AppUpdateUiState.PermissionRequired
        else -> fetchAndPromptInstall(release.apkDownloadUrl)
    }

    override fun openInstallPermissionSettings() {
        val candidateIntents = listOf(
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
        for (intent in candidateIntents) {
            try {
                context.startActivity(intent)
                return
            } catch (_: ActivityNotFoundException) {
                // Fall back to the next settings screen when unsupported on this device.
            } catch (_: SecurityException) {
                // Fall back to the next settings screen when restricted by device policy.
            }
        }
    }

    private suspend fun fetchAndPromptInstall(apkUrl: String): AppUpdateUiState {
        val targetFile = File(File(context.cacheDir, UPDATE_CACHE_DIR), UPDATE_APK_NAME)
        return try {
            val downloaded = withContext(Dispatchers.IO) {
                downloadToCacheFile(apkUrl, targetFile)
            }
            if (downloaded) {
                launchApkInstaller(targetFile)
            } else {
                AppUpdateUiState.Error("Could not download APK from GitHub Releases.")
            }
        } catch (e: IOException) {
            AppUpdateUiState.Error("Failed to download update: ${e.message ?: "I/O error"}")
        }
    }

    private fun launchApkInstaller(apkFile: File): AppUpdateUiState = try {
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
        AppUpdateUiState.InstallPrompted
    } catch (e: ActivityNotFoundException) {
        AppUpdateUiState.Error("No Android package installer available: ${e.message ?: "not found"}")
    } catch (e: SecurityException) {
        AppUpdateUiState.Error("Installer permission denied: ${e.message ?: "security error"}")
    }

    private fun handleLatestReleaseResponse(connection: HttpURLConnection, currentVersionCode: Int): UpdateCheckResult =
        when (val code = connection.responseCode) {
            HTTP_NOT_FOUND -> UpdateCheckResult.Error("No releases published yet on GitHub.")
            HTTP_OK -> {
                val body = connection.inputStream.bufferedReader().use { it.readText() }
                val candidate = parseLatestReleaseJson(body)
                when {
                    candidate == null ->
                        UpdateCheckResult.Error("Latest GitHub release has no valid APK asset.")
                    ReleaseVersionParser.isNewerRelease(currentVersionCode, candidate.versionCode) ->
                        UpdateCheckResult.UpdateAvailable(candidate)
                    else -> UpdateCheckResult.UpToDate
                }
            }
            else -> UpdateCheckResult.Error("GitHub returned HTTP $code while checking for updates.")
        }

    private fun parseLatestReleaseJson(rawJson: String): ReleaseCandidate? {
        val root = JSONObject(rawJson)
        val tagName = root.optString("tag_name")
        val releasePageUrl = root.optString("html_url")
        val assetsJson = root.optJSONArray("assets")
        val assets = buildList {
            if (assetsJson != null) {
                for (index in 0 until assetsJson.length()) {
                    val item = assetsJson.optJSONObject(index)
                    if (item != null) {
                        add(
                            ReleaseAsset(
                                name = item.optString("name"),
                                downloadUrl = item.optString("browser_download_url")
                            )
                        )
                    }
                }
            }
        }
        return ReleaseVersionParser.buildReleaseCandidate(
            tagName = tagName,
            releasePageUrl = releasePageUrl,
            assets = assets,
            owner = REPO_OWNER,
            repo = REPO_NAME
        )
    }

    private fun downloadToCacheFile(initialUrl: String, destination: File): Boolean {
        val connection = openHttpsFollowingRedirects(initialUrl) ?: return false
        return try {
            if (connection.responseCode == HTTP_OK) {
                copyStreamToDestination(connection, destination)
            } else {
                false
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun copyStreamToDestination(connection: HttpURLConnection, destination: File): Boolean {
        if (connection.contentLengthLong > MAX_APK_BYTES) {
            throw IOException("Update APK exceeds maximum allowed size.")
        }
        destination.parentFile?.mkdirs()
        val tempFile = File(destination.parentFile, "${destination.name}.tmp")
        var succeeded = false
        try {
            connection.inputStream.use { input ->
                tempFile.outputStream().use { output ->
                    copyBounded(input, output, MAX_APK_BYTES, COPY_BUFFER_BYTES)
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
        while (hops <= MAX_REDIRECTS && resolved == null) {
            if (!ReleaseVersionParser.isTrustedReleaseRedirectUrl(currentUrl)) {
                return null
            }
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = false
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("User-Agent", USER_AGENT)
            }
            if (conn.responseCode in HTTP_REDIRECT_MIN..HTTP_REDIRECT_MAX) {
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

    private companion object {
        const val REPO_OWNER = "jameslac"
        const val REPO_NAME = "Health-is-Wealth"
        const val LATEST_RELEASE_API =
            "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases/latest"
        const val USER_AGENT = "Health-is-Wealth-Android"
        const val UPDATE_CACHE_DIR = "updates"
        const val UPDATE_APK_NAME = "health-is-wealth-update.apk"
        const val APK_MIME_TYPE = "application/vnd.android.package-archive"
        const val HTTP_OK = 200
        const val HTTP_NOT_FOUND = 404
        const val HTTP_REDIRECT_MIN = 300
        const val HTTP_REDIRECT_MAX = 399
        const val MAX_REDIRECTS = 5
        const val CONNECT_TIMEOUT_MS = 15_000
        const val READ_TIMEOUT_MS = 30_000
        const val COPY_BUFFER_BYTES = 8192
        const val MAX_APK_BYTES = 150L * 1024L * 1024L
    }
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
