package io.github.jameslac.healthiswealth

import io.github.jameslac.healthiswealth.core.domain.AppBuildInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BuildInfoMappingTest {
    @Test
    fun buildConfigPopulatesDomainAppBuildInfoCleanly() {
        val info = AppBuildInfo(
            appName = "Health is Wealth",
            versionName = BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE,
            buildType = BuildConfig.BUILD_TYPE
        )

        assertTrue(BuildConfig.APPLICATION_ID.startsWith("io.github.jameslac.healthiswealth"))
        assertTrue(info.versionCode >= 1)
        assertEquals(BuildConfig.DEBUG, info.isDebug)
        assertEquals(
            "v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
            info.formattedVersion
        )
    }
}
