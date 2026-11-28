# Health-is-Wealth

A local-first, privacy-centric Android health and performance app combining pluggable wearable integrations, clear daily synthesis, and Bring-Your-Own-Key (BYOK) AI coaching.

## Current Project Layout

- `:app` — Jetpack Compose Android shell (`io.github.jameslac.healthiswealth`), currently displaying build and update metadata (`HelloWorldScreen`).
- `:core:domain` — Pure Kotlin domain module (`AppBuildInfo`) with zero Android framework dependencies.

See [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) for the full system architecture and planned integration/feature modules, and [`AGENTS.md`](AGENTS.md) for contributor and security rules.

## Local Development

### Prerequisites
- **JDK 17**
- **Gradle 8.13** (or Android Studio with Android SDK Platform 36 / Build Tools `36.0.0`)
- Optional: [`android` CLI](https://developer.android.com/studio/command-line) for device/emulator management

### Build & Verify Locally

```bash
# Run pure Kotlin and Android unit tests
gradle :core:domain:test :app:testDebugUnitTest

# Run Android Lint checks
gradle :app:lintDebug

# Build debug APK (installs side-by-side with release via .debug suffix)
gradle :app:assembleDebug

# Verify release build with R8 minification & resource shrinking
gradle :app:assembleRelease
```

## CI Checks & Phone Updates

- **PR Checks**: [`.github/workflows/android-ci.yml`](.github/workflows/android-ci.yml) runs unit tests, Android Lint, debug APK assembly, and unsigned release R8 verification on every pull request targeting `main`.
- **Phone Installation & Updates**: [`.github/workflows/release.yml`](.github/workflows/release.yml) builds signed release APKs and AABs on `vX.Y.Z` tags or manual dispatch. See [`docs/DISTRIBUTION.md`](docs/DISTRIBUTION.md) for setup instructions and distribution options (GitHub Releases + Obtainium vs. Google Play Internal Testing vs. Firebase App Distribution).
