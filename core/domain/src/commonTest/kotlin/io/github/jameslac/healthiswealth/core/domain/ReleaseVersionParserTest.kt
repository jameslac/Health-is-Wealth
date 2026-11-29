package io.github.jameslac.healthiswealth.core.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReleaseVersionParserTest {
    @Test
    fun parseSemVerToVersionCodeMatchesReleaseWorkflowFormula() {
        assertEquals(1, ReleaseVersionParser.parseSemVerToVersionCode("v0.0.1"))
        assertEquals(100, ReleaseVersionParser.parseSemVerToVersionCode("v0.1.0"))
        assertEquals(101, ReleaseVersionParser.parseSemVerToVersionCode("0.1.1"))
        assertEquals(10203, ReleaseVersionParser.parseSemVerToVersionCode("v1.2.3"))
    }

    @Test
    fun parseSemVerToVersionCodeRejectsInvalidTags() {
        assertNull(ReleaseVersionParser.parseSemVerToVersionCode("v0.0.0"))
        assertNull(ReleaseVersionParser.parseSemVerToVersionCode("v0.100.0"))
        assertNull(ReleaseVersionParser.parseSemVerToVersionCode("v1.0.0-rc1"))
        assertNull(ReleaseVersionParser.parseSemVerToVersionCode("latest"))
    }

    @Test
    fun isNewerReleaseComparesVersionCodes() {
        assertTrue(ReleaseVersionParser.isNewerRelease(currentVersionCode = 100, candidateVersionCode = 101))
        assertFalse(ReleaseVersionParser.isNewerRelease(currentVersionCode = 100, candidateVersionCode = 100))
        assertFalse(ReleaseVersionParser.isNewerRelease(currentVersionCode = 101, candidateVersionCode = 100))
    }

    @Test
    fun isTrustedApkDownloadUrlAllowsOnlyExpectedGitHubReleaseApks() {
        val validUrl =
            "https://github.com/jameslac/Health-is-Wealth/releases/download/v0.1.0/health-is-wealth-v0.1.0.apk"
        assertTrue(ReleaseVersionParser.isTrustedApkDownloadUrl(validUrl, "jameslac", "Health-is-Wealth"))

        assertFalse(
            ReleaseVersionParser.isTrustedApkDownloadUrl(
                "http://github.com/jameslac/Health-is-Wealth/releases/download/v0.1.0/app.apk",
                "jameslac",
                "Health-is-Wealth"
            )
        )
        assertFalse(
            ReleaseVersionParser.isTrustedApkDownloadUrl(
                "https://github.com/other/Health-is-Wealth/releases/download/v0.1.0/app.apk",
                "jameslac",
                "Health-is-Wealth"
            )
        )
        assertFalse(
            ReleaseVersionParser.isTrustedApkDownloadUrl(
                "https://github.com/jameslac/Health-is-Wealth/releases/download/v0.1.0/notes.txt",
                "jameslac",
                "Health-is-Wealth"
            )
        )
    }

    @Test
    fun buildReleaseCandidateSelectsFirstTrustedApkAsset() {
        val candidate = ReleaseVersionParser.buildReleaseCandidate(
            tagName = "v0.1.1",
            releasePageUrl = "https://github.com/jameslac/Health-is-Wealth/releases/tag/v0.1.1",
            assets = listOf(
                ReleaseAsset(
                    name = "checksums.txt",
                    downloadUrl = "https://github.com/jameslac/Health-is-Wealth/releases/download/v0.1.1/checksums.txt"
                ),
                ReleaseAsset(
                    name = "health-is-wealth-v0.1.1.apk",
                    downloadUrl = "https://github.com/jameslac/Health-is-Wealth/releases/download/v0.1.1/" +
                        "health-is-wealth-v0.1.1.apk"
                )
            ),
            owner = "jameslac",
            repo = "Health-is-Wealth"
        )

        assertNotNull(candidate)
        assertEquals("0.1.1", candidate.versionName)
        assertEquals(101, candidate.versionCode)
        assertTrue(candidate.apkDownloadUrl.endsWith("health-is-wealth-v0.1.1.apk"))
    }
}
