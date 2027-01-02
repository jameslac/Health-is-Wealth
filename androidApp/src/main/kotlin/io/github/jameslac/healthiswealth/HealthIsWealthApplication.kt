package io.github.jameslac.healthiswealth

import android.app.Application
import io.github.jameslac.healthiswealth.core.domain.AppBuildInfo
import io.github.jameslac.healthiswealth.di.AppContainer
import io.github.jameslac.healthiswealth.di.DefaultAppContainer
import io.github.jameslac.healthiswealth.update.GitHubReleaseAppUpdater

class HealthIsWealthApplication : Application() {
    val appContainer: AppContainer by lazy {
        DefaultAppContainer(
            buildInfo = AppBuildInfo(
                appName = getString(R.string.app_name),
                versionName = BuildConfig.VERSION_NAME,
                versionCode = BuildConfig.VERSION_CODE,
                buildType = BuildConfig.BUILD_TYPE
            ),
            applicationId = BuildConfig.APPLICATION_ID,
            appUpdater = GitHubReleaseAppUpdater(
                context = applicationContext,
                allowPreviewChannel = BuildConfig.DEBUG
            )
        )
    }
}
