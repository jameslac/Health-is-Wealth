package io.github.jameslac.healthiswealth.core.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PreviewReleaseParserTest {
    @Test
    fun parsePullRequestTagNumberAcceptsOnlyPositivePrTags() {
        assertEquals(32, PreviewReleaseParser.parsePullRequestTagNumber("pr-32"))
        assertEquals(1, PreviewReleaseParser.parsePullRequestTagNumber(" pr-1 "))
        assertNull(PreviewReleaseParser.parsePullRequestTagNumber("pr-0"))
        assertNull(PreviewReleaseParser.parsePullRequestTagNumber("pr--5"))
        assertNull(PreviewReleaseParser.parsePullRequestTagNumber("pr-32-rc1"))
        assertNull(PreviewReleaseParser.parsePullRequestTagNumber("v0.1.1"))
    }

    @Test
    fun parsePreviewMetadataExtractsWorkflowCommentFields() {
        val body = """
            Rolling Android PR Preview (`io.github.jameslac.healthiswealth.debug`) for #32.

            - **Pull Request**: #32
            - **Version Code**: `41`

            <!-- hiw-preview-meta: pr=32 version_code=41 version_name=0.1.0-pr32.8f3c1a2-debug sha=8F3C1A2 -->
        """.trimIndent()

        val metadata = PreviewReleaseParser.parsePreviewMetadata(body)
        assertNotNull(metadata)
        assertEquals(32, metadata.pullRequestNumber)
        assertEquals(41, metadata.versionCode)
        assertEquals("0.1.0-pr32.8f3c1a2-debug", metadata.versionName)
        assertEquals("8f3c1a2", metadata.commitSha)
    }

    @Test
    fun parsePreviewMetadataRejectsMissingOrMalformedFields() {
        assertNull(PreviewReleaseParser.parsePreviewMetadata("No marker present"))
        assertNull(
            PreviewReleaseParser.parsePreviewMetadata(
                "<!-- hiw-preview-meta: pr=0 version_code=41 version_name=0.1.0-debug -->"
            )
        )
        assertNull(
            PreviewReleaseParser.parsePreviewMetadata(
                "<!-- hiw-preview-meta: pr=32 version_code=0 version_name=0.1.0-debug -->"
            )
        )
        assertNull(
            PreviewReleaseParser.parsePreviewMetadata(
                "<!-- hiw-preview-meta: pr=32 version_code=41 -->"
            )
        )
    }

    @Test
    fun matchOpenPullRequestPreviewsOrdersOpenPrBuildsNewestFirst() {
        val openPulls = listOf(
            OpenPullRequestInfo(
                number = 32,
                title = "[M1.1] Design system foundation",
                headBranch = "feat/designsystem",
                headSha = "8f3c1a2b"
            ),
            OpenPullRequestInfo(35, "WIP: Garmin Personal API", "feat/garmin", "12345678", isDraft = true)
        )
        val releases = listOf(
            previewRelease(prNumber = 32, metaPrNumber = 32, versionCode = 41, sha = "8f3c1a2"),
            previewRelease(prNumber = 35, metaPrNumber = 35, versionCode = 44, sha = "1234567")
        )

        val matched = PreviewReleaseParser.matchOpenPullRequestPreviews(openPulls, releases, OWNER, REPO)

        assertEquals(2, matched.size)
        val newest = matched[0]
        assertEquals("pr-35", newest.tagName)
        assertEquals(35, newest.pullRequestNumber)
        assertEquals(44, newest.versionCode)
        assertEquals(UpdateChannel.PREVIEW, newest.channel)
        assertTrue(newest.isDraftPr)
        assertEquals("WIP: Garmin Personal API", newest.title)
        assertEquals("feat/garmin", newest.branchName)
        assertEquals("1234567", newest.commitSha)

        val second = matched[1]
        assertEquals("pr-32", second.tagName)
        assertEquals(32, second.pullRequestNumber)
        assertEquals(41, second.versionCode)
        assertEquals("8f3c1a2", second.commitSha)
    }

    @Test
    fun matchOpenPullRequestPreviewsExcludesClosedStableDraftAndUntrustedReleases() {
        val openPulls = listOf(
            OpenPullRequestInfo(36, "Open PR under test", "feat/test", "abcdef12", isDraft = false)
        )
        val untrustedRelease = RawGitHubRelease(
            tagName = "pr-36",
            releaseName = "PR #36",
            releaseBody = "<!-- hiw-preview-meta: pr=36 version_code=60 version_name=0.1.0-pr36-debug -->",
            releasePageUrl = "https://github.com/$OWNER/$REPO/releases/tag/pr-36",
            isDraft = false,
            isPrerelease = true,
            assets = listOf(
                ReleaseAsset("evil.apk", "https://github.com/evil/$REPO/releases/download/pr-36/evil.apk")
            )
        )
        val stableRelease = RawGitHubRelease(
            tagName = "v0.1.1",
            releaseName = "Health is Wealth v0.1.1",
            releaseBody = "",
            releasePageUrl = "https://github.com/$OWNER/$REPO/releases/tag/v0.1.1",
            isDraft = false,
            isPrerelease = false,
            assets = listOf(
                ReleaseAsset("app.apk", "https://github.com/$OWNER/$REPO/releases/download/v0.1.1/app.apk")
            )
        )
        val releases = listOf(
            stableRelease,
            previewRelease(prNumber = 30, metaPrNumber = 30, versionCode = 50, sha = "aaaa111"),
            previewRelease(prNumber = 36, metaPrNumber = 99, versionCode = 55, sha = "bbbb222"),
            previewRelease(prNumber = 36, metaPrNumber = 36, versionCode = 56, sha = "cccc333", isDraft = true),
            untrustedRelease
        )

        val matched = PreviewReleaseParser.matchOpenPullRequestPreviews(openPulls, releases, OWNER, REPO)
        assertTrue(matched.isEmpty())
    }

    private fun previewRelease(
        prNumber: Int,
        metaPrNumber: Int,
        versionCode: Int,
        sha: String,
        isDraft: Boolean = false
    ): RawGitHubRelease = RawGitHubRelease(
        tagName = "pr-$prNumber",
        releaseName = "PR #$prNumber",
        releaseBody = "<!-- hiw-preview-meta: pr=$metaPrNumber version_code=$versionCode " +
            "version_name=0.1.0-pr$prNumber.$sha-debug sha=$sha -->",
        releasePageUrl = "https://github.com/$OWNER/$REPO/releases/tag/pr-$prNumber",
        isDraft = isDraft,
        isPrerelease = true,
        assets = listOf(
            ReleaseAsset(
                name = "SHA256SUMS.txt",
                downloadUrl = "https://github.com/$OWNER/$REPO/releases/download/pr-$prNumber/SHA256SUMS.txt"
            ),
            ReleaseAsset(
                name = "health-is-wealth-pr-$prNumber-debug.apk",
                downloadUrl = "https://github.com/$OWNER/$REPO/releases/download/pr-$prNumber/" +
                    "health-is-wealth-pr-$prNumber-debug.apk"
            )
        )
    )

    private companion object {
        const val OWNER = "jameslac"
        const val REPO = "Health-is-Wealth"
    }
}
