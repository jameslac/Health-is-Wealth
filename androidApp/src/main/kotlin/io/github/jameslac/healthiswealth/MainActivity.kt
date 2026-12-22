package io.github.jameslac.healthiswealth

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import io.github.jameslac.healthiswealth.core.domain.AppBuildInfo
import io.github.jameslac.healthiswealth.update.GitHubReleaseAppUpdater

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val buildInfo = AppBuildInfo(
            appName = getString(R.string.app_name),
            versionName = BuildConfig.VERSION_NAME,
            versionCode = BuildConfig.VERSION_CODE,
            buildType = BuildConfig.BUILD_TYPE
        )
        val appUpdater = GitHubReleaseAppUpdater(applicationContext)

        setContent {
            App(
                buildInfo = buildInfo,
                applicationId = BuildConfig.APPLICATION_ID,
                appUpdater = appUpdater
            )
        }
    }
}
