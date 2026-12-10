package io.github.jameslac.healthiswealth.core.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppBuildInfoTest {
    @Test
    fun formattedVersionIncludesVersionNameAndCode() {
        val info = AppBuildInfo(
            appName = "Health is Wealth",
            versionName = "0.1.0",
            versionCode = SAMPLE_VERSION_CODE,
            buildType = "release"
        )

        assertEquals("v0.1.0 (build 100)", info.formattedVersion)
        assertFalse(info.isDebug)
    }

    @Test
    fun isDebugDetectsDebugBuildTypesCaseInsensitively() {
        val debugLower = AppBuildInfo("Health is Wealth", "0.1.0-debug", 1, "debug")
        val debugUpper = AppBuildInfo("Health is Wealth", "0.1.0-debug", 1, "DEBUG")

        assertTrue(debugLower.isDebug)
        assertTrue(debugUpper.isDebug)
    }

    private companion object {
        const val SAMPLE_VERSION_CODE = 100
    }
}
