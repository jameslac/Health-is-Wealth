# Health-is-Wealth

A local-first, privacy-centric mobile health and performance app (**Android & iOS** via Kotlin Multiplatform + Compose Multiplatform) combining pluggable wearable integrations, clear daily synthesis, Bring-Your-Own-Key (BYOK) AI coaching, and optional privacy-preserving Friend Challenges.

## Current Project Layout

- `:androidApp` — Thin Android application wrapper (`com.android.application`, `io.github.jameslac.healthiswealth`, `minSdk = 31`, `HealthIsWealthApplication`, `MainActivity`, manifest, resources, signing, R8, GitHub Releases updater).
- `:composeApp` — Shared Compose Multiplatform KMP library (`commonMain`) and iOS `ComposeUIViewController` (`iosMain`) exporting the static `ComposeApp` framework, wiring `AppContainer` DI, Navigation 3 (`1.2.0`) polymorphic `@Serializable NavKey` per-tab back stacks (`Today`, `Trends`, and a Garmin Connect-inspired grouped-inset `More` directory whose entries will also populate customizable middle tab slots), `TODAY`-anchored persistent Quick-Stats & Settings gear top utility bar, grouped-inset Settings sub-menus (`Appearance`, `Data & Demo Feed`, `Check for Updates`, `About`), adaptive foldable `NavigationBar` (`< 600dp`) / `NavigationRail` (`>= 600dp`) shell, and chromeless first-run `OnboardingScreen`.
- `iosApp/` — Thin SwiftUI/Xcode host app embedding the compiled `ComposeApp` framework for iPhone & iOS Simulator.
- `:feature:dashboard` — Shared Compose Multiplatform dashboard & drill-down module (`commonMain`, Android `minSdk = 31` + iOS) backed strictly by `HealthRepository`, supporting three user-selectable `TodayLayoutPreset` styles (`Chrono` default, `Editorial`, `Bento`), date navigation, Hero 3-pillar daily synthesis (`Recovery`, `Sleep`, `Day Load`), capability-driven Tier 2 device signals, core & secondary vitals, date-anchored `Metric Detail` (`7D / 30D / 90D` windows + companion sleep hypnograms/intraday curves & daily breakdowns), `Trends` multi-metric overview, `Workout Log` → `Workout Detail` (5-zone HR distribution, `.FIT`-style multi-stream curves & `DataProvenance`), `All Vitals & Baselines` catalog, and live `QuickStatsMapper` top-bar badges.
- `:core:designsystem` — Shared Compose Multiplatform design system (`commonMain`) with switchable surface themes (`Slate`, `Midnight`, `Sage`), colorblind-safe health palettes (`Spectrum`, `Horizon`), `TodayLayoutPreset` (`Chrono`, `Editorial`, `Bento`), tabular-numeral (`tnum`) typography, `GroupedInsetSection` menu containers, `HealthSegmentedControl` pill switchers, radial/inline micro-visuals (`RadialPillarGauge`, `BaselineRangeTrack`, `TrailingSparkBars`, `CompactSparkline`, `ZeroCenteredDeltaBar`), accessible shared `Canvas` charts (`LineTrendChart`, `SleepStageTimeline`, `IntradayCurveChart`), foldable/adaptive layout containers (`AdaptivePageContainer`, `AdaptiveCardGrid`), and accessible UI primitives.
- `:core:domain` — Pure KMP domain module (`commonMain` targeting JVM/Android, `iosArm64`, and `iosSimulatorArm64` with zero UI or OS framework dependencies) containing `AppBuildInfo` / `AppUpdateInfo`, `CapturedTimeZone` & `WakeDateAttribution` (`kotlin.time.Instant` + `kotlinx-datetime` `0.9.1`), multi-source `DataProvenance` & `HealthDataDeduplicator`, Tier 1 raw biometrics + `AthleteProfile`, Tier 2 `VendorMetric` & 3-pillar `SynthesizedSummary` (`Recovery`, `Sleep`, `Load`), `HealthConnection` & reactive/`suspend` `HealthRepository`, `SynthesizedPillarCalculator`, deterministic 30-day default / 90-day app demo macrocycle `FakeHealthRepository` (Garmin, Polar, Google Health, Apple Health raw-only, and Garmin + Apple Health overlap profiles), and repo-wide Konsist (`1.0.0-beta.1`) architecture & accessibility boundary tests.

See [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) for the full KMP architecture and planned integration/feature modules, [`docs/ROADMAP.md`](docs/ROADMAP.md) for the step-by-step build order and active milestone issues, and [`AGENTS.md`](AGENTS.md) for contributor and security rules.

## Local Development

### Prerequisites
- **JDK 17**
- **Android Studio / Android SDK Platform 37.2** (Build Tools `37.0.0`, targeting Android 12+ / `minSdk = 31`)
- **Xcode** (macOS only, for compiling iOS Kotlin targets)
- Gradle is managed automatically via the committed `./gradlew` wrapper (see `gradle/wrapper/gradle-wrapper.properties`).

### Build & Verify Locally

```bash
# Run pure-Kotlin domain tests, design system tests, dashboard tests, composeApp navigation tests, and Android unit tests
./gradlew :core:domain:jvmTest :core:designsystem:testAndroidHostTest :feature:dashboard:testAndroidHostTest :composeApp:testAndroidHostTest :androidApp:testDebugUnitTest

# Run Android Lint checks
./gradlew :androidApp:lintDebug

# Build debug APK (installs side-by-side with release via .debug suffix)
./gradlew :androidApp:assembleDebug

# Verify release build with R8 minification & resource shrinking
./gradlew :androidApp:assembleRelease

# macOS only: compile & test iOS Kotlin targets
./gradlew :core:domain:iosSimulatorArm64Test \
  :core:designsystem:compileKotlinIosArm64 \
  :core:designsystem:compileKotlinIosSimulatorArm64 \
  :core:designsystem:iosSimulatorArm64Test \
  :feature:dashboard:compileKotlinIosArm64 \
  :feature:dashboard:compileKotlinIosSimulatorArm64 \
  :feature:dashboard:iosSimulatorArm64Test \
  :composeApp:compileKotlinIosArm64 \
  :composeApp:compileKotlinIosSimulatorArm64 \
  :composeApp:iosSimulatorArm64Test \
  :composeApp:linkDebugFrameworkIosSimulatorArm64
# macOS only: build the iOS Simulator app via Xcode (invokes Gradle for ComposeApp)
cp iosApp/Configuration/Local.xcconfig.example iosApp/Configuration/Local.xcconfig
xcodebuild -project iosApp/iosApp.xcodeproj -scheme iosApp \
  -destination 'generic/platform=iOS Simulator' CODE_SIGNING_ALLOWED=NO build
```

## CI Checks & Phone Updates

- **PR Checks**:
  - [`.github/workflows/android-ci.yml`](.github/workflows/android-ci.yml) runs Android/KMP unit tests, Android Lint, debug/release APK builds, and macOS iOS Kotlin target compilation/tests on code and build changes—and on same-repo PRs publishes a rolling `pr-<number>` `--prerelease` with the unzipped `.debug` preview APK (auto-cleaned on PR close by [`.github/workflows/pr-preview-cleanup.yml`](.github/workflows/pr-preview-cleanup.yml)).
  - [`.github/workflows/ios-quality.yml`](.github/workflows/ios-quality.yml) runs SwiftLint (fast-fail) and unsigned iOS Simulator `xcodebuild` in a single macOS job when `iosApp/` changes.
  - [`.github/workflows/kotlin-quality.yml`](.github/workflows/kotlin-quality.yml) runs `ktlint` and `detekt` (with `io.nlopez.compose.rules`).
  - [`.github/workflows/repo-checks.yml`](.github/workflows/repo-checks.yml) runs Gitleaks, sensitive-file checks, `actionlint`, and `shellcheck`.
- **Android Installation & Updates**: [`.github/workflows/release.yml`](.github/workflows/release.yml) builds signed release APKs and AABs on `vX.Y.Z` tags or manual dispatch. Production builds (**Health is Wealth**) check exclusively for signed **Stable** updates in place, while debug builds (**Health is Wealth (Debug)**) additionally include a **Preview (Open PRs)** channel for updating or switching between open PR `.debug` preview builds side-by-side. See [`docs/DISTRIBUTION.md`](docs/DISTRIBUTION.md) for setup instructions.
- **iOS Installation & Updates**: See [`docs/IOS_SETUP.md`](docs/IOS_SETUP.md) for `$0` Personal Team iPhone installation and Wi-Fi update instructions.

## Security, Contributing & License

- **Security**: See [`SECURITY.md`](SECURITY.md) for our local-first security model, release attestation verification, and private vulnerability reporting.
- **Contributing**: See [`CONTRIBUTING.md`](CONTRIBUTING.md) and [`AGENTS.md`](AGENTS.md) before opening a pull request.
- **License**: Released under the [MIT License](LICENSE).
