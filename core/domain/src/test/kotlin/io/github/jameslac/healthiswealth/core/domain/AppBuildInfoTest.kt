package io.github.jameslac.healthiswealth.core.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppBuildInfoTest {
    @Test
    fun `formattedVersion includes versionName and versionCode`() {
        val info = AppBuildInfo(
            appName = "Health is Wealth",
            versionName = "0.1.0",
            versionCode = 100,
            buildType = "release",
        )

        assertEquals("v0.1.0 (build 100)", info.formattedVersion)
        assertFalse(info.isDebug)
    }

    @Test
    fun `isDebug detects debug build types case-insensitively`() {
        val debugLower = AppBuildInfo("Health is Wealth", "0.1.0-debug", 1, "debug")
        val debugUpper = AppBuildInfo("Health is Wealth", "0.1.0-debug", 1, "DEBUG")

        assertTrue(debugLower.isDebug)
        assertTrue(debugUpper.isDebug)
    }
}
