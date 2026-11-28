package io.github.jameslac.healthiswealth.core.domain

/**
 * Pure-Kotlin representation of the running application's build and release metadata.
 *
 * Kept in `:core:domain` without Android framework dependencies so version formatting and
 * update-verification rules stay platform-agnostic and unit-testable.
 */
data class AppBuildInfo(
    val appName: String,
    val versionName: String,
    val versionCode: Int,
    val buildType: String,
) {
    val formattedVersion: String
        get() = "v$versionName (build $versionCode)"

    val isDebug: Boolean
        get() = buildType.equals("debug", ignoreCase = true)
}
