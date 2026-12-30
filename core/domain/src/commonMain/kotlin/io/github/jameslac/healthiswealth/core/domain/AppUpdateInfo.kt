package io.github.jameslac.healthiswealth.core.domain

enum class UpdateChannel {
    STABLE,
    PREVIEW
}

data class ReleaseAsset(val name: String, val downloadUrl: String)

data class OpenPullRequestInfo(
    val number: Int,
    val title: String,
    val headBranch: String,
    val headSha: String,
    val isDraft: Boolean = false
)

data class RawGitHubRelease(
    val tagName: String,
    val releaseName: String,
    val releaseBody: String,
    val releasePageUrl: String,
    val isDraft: Boolean,
    val isPrerelease: Boolean,
    val assets: List<ReleaseAsset>
)

data class PreviewReleaseMetadata(
    val pullRequestNumber: Int,
    val versionCode: Int,
    val versionName: String,
    val commitSha: String?
)

data class ReleaseCandidate(
    val tagName: String,
    val versionName: String,
    val versionCode: Int,
    val apkDownloadUrl: String,
    val releasePageUrl: String,
    val channel: UpdateChannel = UpdateChannel.STABLE,
    val pullRequestNumber: Int? = null,
    val title: String? = null,
    val branchName: String? = null,
    val commitSha: String? = null,
    val isDraftPr: Boolean = false
)

sealed interface UpdateCheckResult {
    data object UpToDate : UpdateCheckResult

    data class UpdateAvailable(val release: ReleaseCandidate) : UpdateCheckResult

    data class Error(val message: String) : UpdateCheckResult
}

sealed interface PreviewCheckResult {
    data object NoOpenPullRequests : PreviewCheckResult

    data class NoPreviewBuildsPublished(val openPullRequestCount: Int) : PreviewCheckResult

    data class PreviewsAvailable(
        val previews: List<ReleaseCandidate>,
        val installedPreviewVersionCode: Int? = null,
        val pendingPullRequestCount: Int = 0
    ) : PreviewCheckResult

    data class Error(val message: String) : PreviewCheckResult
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
                releasePageUrl = releasePageUrl,
                channel = UpdateChannel.STABLE
            )
        } else {
            null
        }
    }
}

/**
 * Parses rolling `pr-<number>` prereleases published by `.github/workflows/android-ci.yml`
 * and matches them against currently open GitHub pull requests.
 */
object PreviewReleaseParser {
    private const val META_MARKER_START = "<!-- hiw-preview-meta:"
    private const val META_MARKER_END = "-->"
    private const val SHORT_SHA_LENGTH = 7
    private val PR_TAG_REGEX = Regex("""^pr-([1-9][0-9]*)$""")
    private val HEX_SHA_REGEX = Regex("""^[0-9a-fA-F]{7,40}$""")

    fun parsePullRequestTagNumber(tagName: String): Int? = PR_TAG_REGEX.matchEntire(tagName.trim())
        ?.groupValues
        ?.getOrNull(1)
        ?.toIntOrNull()
        ?.takeIf { it >= 1 }

    fun parsePreviewMetadata(releaseBody: String): PreviewReleaseMetadata? {
        val startIndex = releaseBody.indexOf(META_MARKER_START)
        val contentStart = startIndex + META_MARKER_START.length
        val endIndex = if (startIndex >= 0) releaseBody.indexOf(META_MARKER_END, contentStart) else -1
        val rawContent = if (startIndex >= 0 && endIndex > contentStart) {
            releaseBody.substring(contentStart, endIndex).trim()
        } else {
            ""
        }
        val entries = rawContent
            .split(Regex("""\s+"""))
            .filter { '=' in it }
            .associate { token ->
                token.substringBefore('=') to token.substringAfter('=')
            }

        val prNumber = entries["pr"]?.toIntOrNull()?.takeIf { it >= 1 }
        val versionCode = entries["version_code"]?.toIntOrNull()?.takeIf { it >= 1 }
        val versionName = entries["version_name"]?.takeIf { name ->
            name.isNotBlank() && name.none { it.isWhitespace() || it.isISOControl() }
        }
        val sha = entries["sha"]?.takeIf { HEX_SHA_REGEX.matches(it) }?.lowercase()

        return if (prNumber != null && versionCode != null && versionName != null) {
            PreviewReleaseMetadata(
                pullRequestNumber = prNumber,
                versionCode = versionCode,
                versionName = versionName,
                commitSha = sha
            )
        } else {
            null
        }
    }

    fun buildPreviewReleaseCandidate(
        pullRequest: OpenPullRequestInfo,
        release: RawGitHubRelease,
        owner: String,
        repo: String
    ): ReleaseCandidate? {
        val tagPrNumber = parsePullRequestTagNumber(release.tagName)
        val validMetadata = parsePreviewMetadata(release.releaseBody)
            ?.takeIf { it.pullRequestNumber == pullRequest.number }
        val apkAsset = ReleaseVersionParser.selectTrustedApkAsset(release.assets, owner, repo)
        val isMatchingTag = !release.isDraft && tagPrNumber == pullRequest.number
        return if (isMatchingTag && validMetadata != null && apkAsset != null) {
            val resolvedSha = validMetadata.commitSha
                ?: pullRequest.headSha.take(SHORT_SHA_LENGTH).takeIf { HEX_SHA_REGEX.matches(it) }?.lowercase()
            ReleaseCandidate(
                tagName = release.tagName.trim(),
                versionName = validMetadata.versionName,
                versionCode = validMetadata.versionCode,
                apkDownloadUrl = apkAsset.downloadUrl,
                releasePageUrl = release.releasePageUrl,
                channel = UpdateChannel.PREVIEW,
                pullRequestNumber = pullRequest.number,
                title = pullRequest.title.trim().ifBlank { release.releaseName.trim() },
                branchName = pullRequest.headBranch.trim().takeIf { it.isNotEmpty() },
                commitSha = resolvedSha,
                isDraftPr = pullRequest.isDraft
            )
        } else {
            null
        }
    }

    fun matchOpenPullRequestPreviews(
        openPullRequests: List<OpenPullRequestInfo>,
        releases: List<RawGitHubRelease>,
        owner: String,
        repo: String
    ): List<ReleaseCandidate> {
        val openByNumber = openPullRequests.associateBy { it.number }
        return releases
            .mapNotNull { release ->
                val prNumber = parsePullRequestTagNumber(release.tagName)
                val openPr = prNumber?.let(openByNumber::get)
                if (openPr != null) {
                    buildPreviewReleaseCandidate(openPr, release, owner, repo)
                } else {
                    null
                }
            }
            .distinctBy { it.pullRequestNumber }
            .sortedWith(
                compareByDescending<ReleaseCandidate> { it.versionCode }
                    .thenByDescending { it.pullRequestNumber ?: 0 }
            )
    }
}
