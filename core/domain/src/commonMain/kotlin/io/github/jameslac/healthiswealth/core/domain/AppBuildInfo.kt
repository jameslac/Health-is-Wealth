package io.github.jameslac.healthiswealth.core.domain

/**
 * Platform-agnostic representation of the running application's build and release metadata.
 *
 * Kept in `:core:domain` (`commonMain`) without UI or OS framework dependencies so version
 * formatting and update-verification rules stay shared across Android and iOS.
 */
data class AppBuildInfo(
    val appName: String,
    val versionName: String,
    val versionCode: Int,
    val buildType: String
) {
    val formattedVersion: String
        get() = "v$versionName (build $versionCode)"

    val isDebug: Boolean
        get() = buildType.equals("debug", ignoreCase = true)
}
