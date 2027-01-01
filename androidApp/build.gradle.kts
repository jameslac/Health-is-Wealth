plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.composeCompiler)
}

val appVersionCode: Int =
    providers.gradleProperty("appVersionCode")
        .orElse(providers.environmentVariable("APP_VERSION_CODE"))
        .map { it.toInt() }
        .getOrElse(1)

val appVersionName: String =
    providers.gradleProperty("appVersionName")
        .orElse(providers.environmentVariable("APP_VERSION_NAME"))
        .orElse(providers.environmentVariable("VERSION_NAME"))
        .getOrElse("0.1.0-local")

val releaseKeystoreFile =
    providers.environmentVariable("ANDROID_KEYSTORE_FILE").orNull?.takeIf { it.isNotBlank() }
val releaseKeystorePassword =
    providers.environmentVariable("ANDROID_KEYSTORE_PASSWORD").orNull?.takeIf { it.isNotBlank() }
val releaseKeyAlias =
    providers.environmentVariable("ANDROID_KEY_ALIAS").orNull?.takeIf { it.isNotBlank() }
val releaseKeyPassword =
    providers.environmentVariable("ANDROID_KEY_PASSWORD").orNull?.takeIf { it.isNotBlank() }

val hasReleaseSigning =
    releaseKeystoreFile != null &&
        releaseKeystorePassword != null &&
        releaseKeyAlias != null &&
        releaseKeyPassword != null

val previewKeystoreFile =
    providers.environmentVariable("ANDROID_PREVIEW_KEYSTORE_FILE").orNull?.takeIf { it.isNotBlank() }
val previewKeystorePassword =
    providers.environmentVariable("ANDROID_PREVIEW_KEYSTORE_PASSWORD").orNull?.takeIf { it.isNotBlank() }
val previewKeyAlias =
    providers.environmentVariable("ANDROID_PREVIEW_KEY_ALIAS")
        .orElse(providers.environmentVariable("ANDROID_PREVIEW_KEYSTORE_ALIAS"))
        .orNull
        ?.takeIf { it.isNotBlank() }
val previewKeyPassword =
    providers.environmentVariable("ANDROID_PREVIEW_KEY_PASSWORD")
        .orElse(providers.environmentVariable("ANDROID_PREVIEW_KEYSTORE_KEY_PASSWORD"))
        .orNull
        ?.takeIf { it.isNotBlank() }

val hasPreviewSigning =
    previewKeystoreFile != null &&
        previewKeystorePassword != null &&
        previewKeyAlias != null &&
        previewKeyPassword != null

android {
    namespace = "io.github.jameslac.healthiswealth"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "io.github.jameslac.healthiswealth"
        minSdk = 31
        targetSdk = 36
        versionCode = appVersionCode
        versionName = appVersionName
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }

    signingConfigs {
        if (hasPreviewSigning) {
            create("preview") {
                storeFile = file(previewKeystoreFile!!)
                storePassword = previewKeystorePassword
                keyAlias = previewKeyAlias
                keyPassword = previewKeyPassword
            }
        }
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(releaseKeystoreFile!!)
                storePassword = releaseKeystorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            if (hasPreviewSigning) {
                signingConfig = signingConfigs.getByName("preview")
            }
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        buildConfig = true
        compose = true
    }

    lint {
        abortOnError = true
        warningsAsErrors = false
    }
}

dependencies {
    implementation(project(":composeApp"))
    implementation(project(":core:domain"))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
    debugImplementation(libs.compose.ui.tooling)
    testImplementation(libs.junit)
}

tasks.matching { it.name == "testDebugUnitTest" }.configureEach {
    dependsOn("processDebugMainManifest", "processReleaseMainManifest")
}
