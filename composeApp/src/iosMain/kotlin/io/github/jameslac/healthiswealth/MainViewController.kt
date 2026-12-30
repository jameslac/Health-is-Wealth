package io.github.jameslac.healthiswealth

import androidx.compose.ui.window.ComposeUIViewController
import io.github.jameslac.healthiswealth.core.domain.AppBuildInfo
import io.github.jameslac.healthiswealth.di.DefaultAppContainer
import platform.Foundation.NSBundle
import platform.UIKit.UIViewController

/**
 * Exposes the shared Compose Multiplatform root UI to the Swift/Xcode `iosApp` host.
 */
fun mainViewController(): UIViewController {
    val info = NSBundle.mainBundle.infoDictionary
    val appName = info?.get("CFBundleDisplayName")?.toString()
        ?: info?.get("CFBundleName")?.toString()
        ?: "Health is Wealth"
    val versionName = info?.get("CFBundleShortVersionString")?.toString() ?: "0.1.0"
    val versionCode = info?.get("CFBundleVersion")?.toString()?.toIntOrNull() ?: 1
    val bundleId = NSBundle.mainBundle.bundleIdentifier ?: "io.github.jameslac.healthiswealth"

    val appContainer = DefaultAppContainer(
        buildInfo = AppBuildInfo(
            appName = appName,
            versionName = versionName,
            versionCode = versionCode,
            buildType = "ios"
        ),
        applicationId = bundleId
    )

    return ComposeUIViewController {
        App(appContainer = appContainer)
    }
}
