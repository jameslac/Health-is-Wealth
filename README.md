# Health-is-Wealth

A local-first, privacy-centric mobile health and performance app (**Android & iOS** via Kotlin Multiplatform + Compose Multiplatform) combining pluggable wearable integrations, clear daily synthesis, and Bring-Your-Own-Key (BYOK) AI coaching.

## Current Project Layout

- `:composeApp` — Shared Compose Multiplatform UI (`commonMain`), Android entrypoint (`androidMain`, `io.github.jameslac.healthiswealth`), and iOS `ComposeUIViewController` (`iosMain`), currently displaying build and update metadata (`App`).
- `:core:domain` — Pure KMP domain module (`AppBuildInfo` in `commonMain`) targeting JVM/Android and iOS (`iosArm64`, `iosSimulatorArm64`) with zero UI or OS framework dependencies.

See [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) for the full KMP architecture and planned integration/feature modules, and [`AGENTS.md`](AGENTS.md) for contributor and security rules.

## Local Development

### Prerequisites
- **JDK 17**
- **Android Studio / Android SDK Platform 36** (Build Tools `36.0.0`)
- **Xcode** (macOS only, for compiling iOS Kotlin targets)
- Gradle `8.13` is managed automatically via the committed `./gradlew` wrapper.

### Build & Verify Locally

```bash
# Run pure-Kotlin domain tests and Android unit tests
./gradlew :core:domain:jvmTest :composeApp:testDebugUnitTest

# Run Android Lint checks
./gradlew :composeApp:lintDebug

# Build debug APK (installs side-by-side with release via .debug suffix)
./gradlew :composeApp:assembleDebug

# Verify release build with R8 minification & resource shrinking
./gradlew :composeApp:assembleRelease

# macOS only: compile & test iOS Kotlin targets
./gradlew :core:domain:iosSimulatorArm64Test \
  :composeApp:compileKotlinIosArm64 \
  :composeApp:compileKotlinIosSimulatorArm64 \
  :composeApp:linkDebugFrameworkIosSimulatorArm64
```

## CI Checks & Phone Updates

- **PR Checks**:
  - [`.github/workflows/android-ci.yml`](.github/workflows/android-ci.yml) runs Android unit tests, Android Lint, debug/release APK builds, and macOS iOS Kotlin target compilation/tests.
  - [`.github/workflows/kotlin-quality.yml`](.github/workflows/kotlin-quality.yml) runs `ktlint` and `detekt`.
  - [`.github/workflows/repo-checks.yml`](.github/workflows/repo-checks.yml) runs Gitleaks, sensitive-file checks, `actionlint`, and `shellcheck`.
- **Phone Installation & Updates**: [`.github/workflows/release.yml`](.github/workflows/release.yml) builds signed release APKs and AABs on `vX.Y.Z` tags or manual dispatch, and the Android app includes a built-in **Check for Updates** button backed by GitHub Releases. See [`docs/DISTRIBUTION.md`](docs/DISTRIBUTION.md) for setup instructions.
