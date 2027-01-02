# Contributing to Health-is-Wealth

Thank you for contributing! Before opening a pull request, please review [`AGENTS.md`](AGENTS.md), [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md), and [`docs/ROADMAP.md`](docs/ROADMAP.md).

## Ground Rules

1. **Branch & PR workflow**: Never push directly to `main`. Create a descriptive branch off `main` and open a pull request.
2. **Public repository hygiene**: Never commit API keys, OAuth tokens, signing keystores (`*.jks`, `*.keystore`, `*.p12`, `*.p8`, `*.mobileprovision`), local config overrides (`local.properties`, `Local.xcconfig`, `.env`), local SQLite databases, or real personal health exports (`*.fit`, `*.gpx`, `*.tcx`, `*.csv`). Use strictly synthetic fixtures inside test directories (`src/commonTest/`, `src/androidHostTest/`, `src/androidUnitTest/`, `src/iosTest/`, or `fixtures/`).
3. **Architecture, docs & CI governance**: Keep `core:domain` free of Android/iOS platform dependencies, isolate OS APIs behind `expect`/`actual`, update `docs/ROADMAP.md`, `docs/ARCHITECTURE.md`, and affected companion docs alongside changes, and evaluate whether new architectural boundaries or security constraints warrant a new CI check (see `AGENTS.md` Rules 3 & 9).

## Local Verification

```bash
# Run shared domain, design system, dashboard, composeApp navigation, and Android unit tests
./gradlew :core:domain:jvmTest :core:designsystem:testAndroidHostTest :feature:dashboard:testAndroidHostTest :composeApp:testAndroidHostTest :androidApp:testDebugUnitTest

# Run Android Lint and verify debug + release builds
./gradlew :androidApp:lintDebug :androidApp:assembleDebug :androidApp:assembleRelease

# Run repo hygiene and shell linting checks
bash .github/scripts/check-sensitive-files.sh
shellcheck .github/scripts/*.sh iosApp/scripts/*.sh .agents/setup.sh
```

If you have `ktlint`, `detekt-cli` (with the `detekt-compose` plugin JAR), or `actionlint` installed locally, run them before pushing to catch formatting, Compose static analysis, and workflow issues early.

## macOS / iOS Verification

```bash
cp iosApp/Configuration/Local.xcconfig.example iosApp/Configuration/Local.xcconfig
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
xcodebuild -project iosApp/iosApp.xcodeproj -scheme iosApp \
  -destination 'generic/platform=iOS Simulator' CODE_SIGNING_ALLOWED=NO build
```

See [`docs/IOS_SETUP.md`](docs/IOS_SETUP.md) for physical iPhone installation and [`docs/DISTRIBUTION.md`](docs/DISTRIBUTION.md) for Android release signing.
