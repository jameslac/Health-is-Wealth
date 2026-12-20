package io.github.jameslac.healthiswealth.core.domain

data class ReleaseAsset(val name: String, val downloadUrl: String)

data class ReleaseCandidate(
    val tagName: String,
    val versionName: String,
    val versionCode: Int,
    val apkDownloadUrl: String,
    val releasePageUrl: String
)

sealed interface UpdateCheckResult {
    data object UpToDate : UpdateCheckResult

    data class UpdateAvailable(val release: ReleaseCandidate) : UpdateCheckResult

    data class Error(val message: String) : UpdateCheckResult
}

/**
 * Parses release tags produced by `.github/workflows/release.yml` and validates trusted
 * GitHub Release APK download URLs.
 */
object ReleaseVersionParser {
    private const val MINOR_MULTIPLIER = 100
    private const val MAJOR_MULTIPLIER = 10_000
    private const val MAX_MINOR_OR_PATCH = 99
    private const val HTTPS_SCHEME = "https://"
    private val SEMVER_REGEX = Regex("""^(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)$""")
    private val TRUSTED_RELEASE_HOSTS = setOf(
        "github.com",
        "objects.githubusercontent.com",
        "release-assets.githubusercontent.com",
        "github-releases.githubusercontent.com"
    )

    fun normalizeVersionName(tagOrVersion: String): String = tagOrVersion.trim().removePrefix("v").removePrefix("V")

    fun parseSemVerToVersionCode(tagOrVersion: String): Int? {
        val normalized = normalizeVersionName(tagOrVersion)
        val match = SEMVER_REGEX.matchEntire(normalized) ?: return null
        val (majorText, minorText, patchText) = match.destructured
        val major = majorText.toIntOrNull()
        val minor = minorText.toIntOrNull()
        val patch = patchText.toIntOrNull()
        val parsed = if (major != null && minor != null && patch != null) {
            Triple(major, minor, patch)
        } else {
            null
        }
        return parsed
            ?.takeIf { (_, minorVal, patchVal) ->
                minorVal <= MAX_MINOR_OR_PATCH && patchVal <= MAX_MINOR_OR_PATCH
            }
            ?.let { (majorVal, minorVal, patchVal) ->
                (majorVal * MAJOR_MULTIPLIER + minorVal * MINOR_MULTIPLIER + patchVal).takeIf { it >= 1 }
            }
    }

    fun isNewerRelease(currentVersionCode: Int, candidateVersionCode: Int): Boolean =
        candidateVersionCode > currentVersionCode

    fun isTrustedHttpsUrl(url: String): Boolean =
        url.startsWith(HTTPS_SCHEME) && url.none { it.isWhitespace() || it.isISOControl() }

    fun isTrustedReleaseRedirectUrl(url: String): Boolean {
        if (!isTrustedHttpsUrl(url)) return false
        val authority = url.removePrefix(HTTPS_SCHEME)
            .substringBefore('/')
            .substringBefore('?')
            .substringBefore('#')
        val host = authority.substringBefore(':').lowercase()
        val port = authority.substringAfter(':', missingDelimiterValue = "")
        val hasValidPort = port.isEmpty() || port == "443"
        return '@' !in authority && '\\' !in url && hasValidPort && host in TRUSTED_RELEASE_HOSTS
    }

    fun isTrustedApkDownloadUrl(url: String, owner: String, repo: String): Boolean {
        val expectedPrefix = "${HTTPS_SCHEME}github.com/$owner/$repo/releases/download/"
        val pathOnly = url.substringBefore('?').substringBefore('#')
        val relativePath = pathOnly.removePrefix(expectedPrefix)
        val segments = relativePath.split('/')
        val hasSafePathSegments = segments.size >= 2 &&
            segments.all { segment -> segment.isNotEmpty() && segment != "." && segment != ".." }
        return isTrustedHttpsUrl(url) &&
            '@' !in pathOnly &&
            '\\' !in url &&
            pathOnly.startsWith(expectedPrefix) &&
            hasSafePathSegments &&
            pathOnly.endsWith(".apk", ignoreCase = true)
    }

    fun selectTrustedApkAsset(assets: List<ReleaseAsset>, owner: String, repo: String): ReleaseAsset? =
        assets.firstOrNull { asset ->
            asset.name.endsWith(".apk", ignoreCase = true) &&
                isTrustedApkDownloadUrl(asset.downloadUrl, owner, repo)
        }

    fun buildReleaseCandidate(
        tagName: String,
        releasePageUrl: String,
        assets: List<ReleaseAsset>,
        owner: String,
        repo: String
    ): ReleaseCandidate? {
        val versionCode = parseSemVerToVersionCode(tagName)
        val apkAsset = selectTrustedApkAsset(assets, owner, repo)
        return if (versionCode != null && apkAsset != null) {
            ReleaseCandidate(
                tagName = tagName.trim(),
                versionName = normalizeVersionName(tagName),
                versionCode = versionCode,
                apkDownloadUrl = apkAsset.downloadUrl,
                releasePageUrl = releasePageUrl
            )
        } else {
            null
        }
    }
}
