# Health-is-Wealth System Architecture

This document outlines the architectural design and module plan for **Health-is-Wealth**. See [`docs/ROADMAP.md`](ROADMAP.md) for the step-by-step implementation order and active milestone issues.

---

## 1. High-Level System Overview

**Health-is-Wealth** uses a **Local-First, Bring-Your-Own-Key (BYOK)** architecture built with **Kotlin Multiplatform (KMP) + Compose Multiplatform**, targeting both **Android and iOS** from a shared Kotlin codebase. There is no centralized cloud backend storing user credentials or personal health records. Optional **Friend Challenges** use an opt-in, self-hostable ("Bring-Your-Own-Hub") Cloudflare Workers + D1 relay that stores only minimal daily challenge progress payloads (optionally client-side E2EE)—never raw health records or wearable credentials.

```mermaid
flowchart TD
    subgraph External["External & On-Device Sources"]
        GP["Garmin Personal API\n(Official JSON & .FIT)"]
        GU["Garmin Unofficial API\n(Fallback Adapter)"]
        PL["Polar AccessLink API\n(Official OAuth2 JSON)"]
        AH["Apple HealthKit\n(iOS On-Device)"]
        FB["Fitbit / Health Connect\n(Android / Cloud)"]
        AI_API["Gemini API / On-Device AI"]
        HUB["Optional Challenge Hub\n(BYO Cloudflare Workers + D1)"]
    end

    subgraph Connections["Integration Layer (:integrations:*)"]
        HC["HealthConnection Interface\n(Capability-Based Contract)"]
    end

    subgraph Core["Shared KMP Core (:core:* — commonMain)"]
        DOM["Canonical Domain Models\nTier 1: Raw Biometrics\nTier 2: Native & Synthesized Signals"]
        ENG["Interpretation & Scoring Engine"]
        DB[("Local SQLite (SQLDelight)\n& Keystore / Keychain")]
    end

    subgraph Features["Shared UI (:feature:* — Compose Multiplatform)"]
        UI["Adaptive Dashboard UI\n(Android & iOS)"]
        COACH["Conversational AI Coach"]
        CHALLENGES["Friend Challenges & Leaderboards"]
        SETTINGS["Connections & Key Manager"]
    end

    GP --> HC
    GU --> HC
    PL --> HC
    AH --> HC
    FB --> HC
    HC --> DOM
    DOM --> ENG
    ENG --> DB
    DB --> UI
    DB --> COACH
    DB --> CHALLENGES
    COACH <--> AI_API
    CHALLENGES <--> HUB
    SETTINGS --> DB
```

---

## 2. Module Structure Plan

The project is organized into decoupled **Kotlin Multiplatform** modules (`commonMain` shared code with thin `androidMain` / `iosMain` platform wrappers) so contributors can work on an integration or a UI feature independently:

```text
Health-is-Wealth/
├── androidApp/                   # [Initialized] Thin Android app wrapper (MainActivity, manifest, resources, signing, R8, updater)
├── composeApp/                   # [Initialized] Shared Compose Multiplatform KMP library, navigation, DI wiring
│   ├── src/commonMain/           # Shared App composable & Material 3 theme
│   └── src/iosMain/              # iOS mainViewController() ComposeUIViewController entrypoint
├── iosApp/                       # [Initialized] Thin Xcode project hosting the compiled KMP ComposeApp framework
├── core/
│   ├── domain/                   # [Initialized] commonMain: Canonical models, build metadata, HealthConnection interfaces, scoring logic
│   ├── database/                 # [Planned] SQLDelight schemas (.sq/.sqm), generated queries, platform drivers, repositories
│   ├── security/                 # [Planned] expect/actual secure storage (DataStore + Tink / Android Keystore; iOS Keychain)
│   └── designsystem/             # [Planned] Shared Compose Multiplatform theme, typography, rings, charts, cards
├── integrations/                 # [Planned]
│   ├── garmin/                   # Primary: Official Garmin Personal API (JSON + .FIT parser via Ktor)
│   │                             # Secondary: Optional Unofficial Garmin Connect adapter
│   ├── polar/                    # Official Polar AccessLink API (OAuth2: HR, sleep, Nightly Recharge, workouts)
│   ├── apple-health/             # iosMain: On-device Apple HealthKit bridge
│   ├── fitbit/                   # Fitbit Web API integration (for Fitbit users)
│   └── health-connect/           # androidMain: On-device Android Health Connect integration
├── feature/                      # [Planned]
│   ├── dashboard/                # Daily overview, customizable metric pillars, trend charts
│   ├── ai-coach/                 # Google Health-inspired conversational insights & daily briefings
│   ├── challenges/               # Friend challenges, visual leaderboards, invite QR/links, progress share cards
│   └── connections/              # UI for managing wearable connections, API keys, and sync status
└── backend/                      # [Planned — outside Gradle Android/iOS module graph]
    └── challenge-hub/            # Optional self-hostable Cloudflare Workers + D1 relay (REST JSON, optional E2EE)
```

### Build Toolchain

- **Build Stack**: Gradle `9.9.4` (Kotlin DSL, committed wrapper `./gradlew` in `gradle/wrapper/gradle-wrapper.properties`, Version Catalog in `gradle/libs.versions.toml`), AGP `9.5.3` (`com.android.application` in `:androidApp` with built-in Kotlin; `com.android.kotlin.multiplatform.library` in `:composeApp`), Kotlin `2.5.0`, Compose Multiplatform `1.13.0`, Android `minSdk = 26` / `compileSdk = 37.2` (Build Tools `37.0.0`) / `targetSdk = 36`, iOS targets `iosArm64` + `iosSimulatorArm64` (static `ComposeApp` framework), JVM 17. *(Exact dependency versions live in `gradle/libs.versions.toml` and `gradle/wrapper/gradle-wrapper.properties`.)*

---

## 3. Solving the "Different Wearables, Different Metrics" Problem

A core architectural challenge is that Garmin, Polar, Apple Health, Fitbit, and Whoop conceptualize health metrics differently:
- **Garmin** has *Body Battery* (a continuous 0–100 energy curve that drains and recharges all day), *Stress* (0–100 continuous), and *Training Readiness*.
- **Polar** has *Nightly Recharge* (combining *ANS Charge* from overnight HRV/HR/breathing + *Sleep Charge*) and *Cardio Load*.
- **Apple Health** acts primarily as a high-fidelity aggregator of raw physiological samples and workouts across Apple Watch and third-party apps.
- **Fitbit** has a single morning *Daily Readiness Score* and *Sleep Score*.
- **Whoop** organizes everything into three daily buckets: *Recovery %*, *Day Strain (0–21)*, and *Sleep Performance*.

If we hardcode our app strictly around one vendor's model, other wearables feel broken—or we throw away vendor-specific strengths (like real-time Body Battery drain or Polar's ANS Charge).

### The Two-Tier Canonical Data Model (Hybrid Preservation Strategy)

We solve this by separating **what happened physiologically (Tier 1)** from **how it is interpreted (Tier 2)**, governed by two core ingestion rules:
1. **Always Capture Granular Raw Data First**: Integrations must pull and persist all available raw time-series and summary biometrics (including `.FIT` streams and raw payload snapshots) so we can experiment with new calculations, baselines, and visualizations retroactively without losing fidelity.
2. **Preserve Unmodified Vendor Metrics Alongside Custom Views**: We never overwrite or discard a vendor's native score during ingestion. The UI can display unmodified vendor data (e.g., exact Garmin Body Battery or Fitbit Readiness) right alongside our own custom visualizations and derived calculations.

#### Tier 1: Universal Raw Biometrics (`core:domain:model:biometrics`)
Every integration maps its raw sensor data into these universal models:
- `HeartRateSample` & `DailyHeartRateSummary` (Resting HR, min/max, continuous time-series)
- `HrvSummary` (Overnight RMSSD average, 7-day rolling baseline, nightly timeline)
- `SleepSession` (Start/end, total duration, Light / Deep / REM / Awake stages, sleep need vs. actual)
- `ActivityRecord` (Workout type, duration, HR zones, calories, GPS/power/cadence from `.FIT` files)
- `DailyVitals` (Steps, active calories, respiration rate, SpO2, skin temperature delta)

#### Tier 2: Vendor-Native & App-Synthesized Signals (`core:domain:model:signals`)
Instead of forcing one rigid formula, Tier 2 supports **Hybrid Signals**:
1. **Unmodified Vendor-Native Signals (`VendorMetric`)**:
   - Connections declare what native scores they provide via a `ConnectionCapabilities` manifest (e.g., `SUPPORTS_CONTINUOUS_ENERGY` for Garmin Body Battery, `SUPPORTS_DAILY_READINESS` for Garmin/Fitbit).
   - Stored unmodified alongside raw biometrics so a user can always inspect the exact metric reported by their wearable app.
2. **App-Synthesized Pillars & Custom Visualizations (`SynthesizedSummary`)**:
   - Our own open, transparent calculators inside `core:domain` that derive high-level daily pillars and custom charts on-the-fly from Tier 1 raw biometrics.
   - Because Tier 1 raw data is persisted locally, we can iterate on our custom formulas and UI visualizations at any time without re-syncing historical data.

---

## 4. Integration / Connection Contract

Every wearable integration implements the `HealthConnection` interface in `core:domain`:

```kotlin
interface HealthConnection {
    val id: String                      // e.g., "garmin_personal", "polar", "apple_health", "fitbit", "health_connect"
    val displayName: String
    val capabilities: Set<Capability>   // Declares which Tier 1 & Tier 2 data types this source provides

    suspend fun verifyCredentials(): ConnectionStatus
    suspend fun syncDateRange(startDate: LocalDate, endDate: LocalDate): SyncResult
}
```

### Primary Planned Connections
1. **Garmin (`:integrations:garmin`)**:
   - **Primary (`GarminPersonalApiClient`)**: Uses the official Garmin Connect Personal API key to pull Activity Data (JSON & raw `.FIT` files), Health Data (JSON), and Women's Health Data (JSON).
   - **Secondary Fallback (`GarminUnofficialAdapter`)**: Optional adapter implementing the same internal data-fetcher interface, invoked only if enabled for a metric not exposed by the Personal API.
2. **Polar (`:integrations:polar`)**:
   - Uses the official **Polar AccessLink API** (OAuth2 over HTTPS via Ktor in `commonMain`) to pull Heart Rate, Sleep, Nightly Recharge / ANS Charge, Exercises, and Daily Activity on both Android and iOS.
3. **Apple Health (`:integrations:apple-health`)**:
   - iOS-only (`iosMain`) on-device bridge wrapping **HealthKit** (`HKHealthStore`) to read physiological time-series, sleep stages, HRV, and workouts directly from Apple Health.
4. **Fitbit & Android Health Connect (`:integrations:fitbit`, `:integrations:health-connect`)**:
   - Extensible connections for Fitbit Web API and Android's on-device Health Connect (`androidMain`).

---

## 5. AI Coach Architecture (`:feature:ai-coach`)

To deliver Google Health-style conversational interactions while keeping data private:
1. **Context Builder (`HealthContextAssembler`)**:
   - Queries local SQLite for relevant summaries (e.g., last 7 days of sleep, HRV trends, Body Battery / Nightly Recharge / readiness, recent `.FIT` workout summaries).
   - Packages a compact, structured JSON/Markdown context snapshot.
2. **AI Provider Interface (`AiInsightProvider`)**:
   - **Cloud BYOK**: Calls the Gemini API directly from the device using the user's encrypted API key.
   - **On-Device (Optional Future)**: Can route simple daily summaries to on-device models (e.g., Gemini Nano via AICore on Android or Apple Foundation Models on iOS) where supported.

---

## 6. Friend Challenges & Optional Sync Hub (`:feature:challenges`)

To support friendly competitions and visual leaderboards without centralizing personal health databases or wearable credentials, **Friend Challenges** follow a strictly opt-in, "Bring-Your-Own-Hub" design:

### Strict Privacy & Data Boundary
- Raw biometrics, `.FIT` files, and wearable API keys stay strictly on-device in local SQLite (`:core:database`) and encrypted storage (`:core:security`).
- Only minimal, opt-in challenge score summaries leave the device (e.g., `challengeId`, `memberId`, `date`, metric value or personal-baseline %, and wearable source badge).
- **Optional Client-Side E2EE**: Challenge payloads can be encrypted client-side with a shared challenge key exchanged inside the invite link or QR code so even the relay database stores only ciphertext.
- **Accountless Device Identity**: Each device generates a local signing keypair stored in `SecretStore` (Android Keystore / iOS Keychain) instead of requiring email/password accounts or OAuth logins.

### Pluggable Transport Contract (`ChallengeTransport`)
- Defined in `:core:domain` alongside `HealthConnection` and `AiInsightProvider`, while challenge rules, scoring logic, and cached leaderboard standings live locally in `:core:database` (SQLDelight) so the UI and Demo Data Mode work offline.
- **Primary Transport — BYO Cloudflare Workers + D1 Hub (`backend/challenge-hub/`)**: A `commonMain` Ktor HTTPS client communicating with a lightweight, self-hostable Cloudflare Worker + D1 SQLite relay deployed on any friend's free Cloudflare account (`100,000` Worker requests/day, D1 `5M` rows read/day, `100,000` rows written/day, `5 GB` storage, and no inactivity pausing). Plain HTTPS via Ktor avoids native Firebase/CloudKit SDKs, `google-services.json` / `GoogleService-Info.plist` files, and per-developer iOS Bundle ID conflicts.
- **Export & Share Cards**: Visual progress/standings share cards and signed snapshot codes that can be dropped directly into group chats (iMessage, WhatsApp, Discord).

### Cross-Wearable Fairness & Trust Model
- Challenges target **Tier 1 universal metrics** (Steps, Active Minutes, Distance, Workout Count, Sleep Duration) and **personal-baseline-normalized goals** (e.g., days hitting ≥ 100% of a user's own 30-day rolling baseline) so Garmin, Apple Watch, Polar, and Fitbit users compete fairly without comparing proprietary Tier 2 scores.
- Designed for trusted friend groups using an honor system + wearable source badge rather than uploading wearable credentials to a server for anti-cheat verification.

### Sync Lifecycle (Free iOS Personal Team Compatible)
- Uses **pull-on-open / foreground sync** paired with optional **local on-device notifications**, keeping both Android and free iOS Personal Team builds at `$0` without requiring paid Apple Developer Program APNs push notifications.

---

## 7. Build, Signing & Distribution Strategy (Android & iOS)

Because this is a private-first project shared among technical friends rather than a public store release:
- **Android**: Signed `.apk` builds published to GitHub Releases (`.github/workflows/release.yml`) and updated in place directly from the app's built-in **Check for Updates** card (`GitHubReleaseAppUpdater` + `FileProvider`) for `$0`. See [`docs/DISTRIBUTION.md`](DISTRIBUTION.md) for signing setup, in-place update invariants, and the 2026–2027 Android Developer Verification guidance.
- **iOS**:
  - **Per-Developer Bundle IDs**: HealthKit requires an explicit Bundle ID. Local signing settings and developer-specific Bundle IDs belong in a gitignored `iosApp/Configuration/Local.xcconfig` (copied from `Local.xcconfig.example`) so multiple contributors can build with their own Apple IDs without conflicts.
  - **Free Local Testing (Personal Team)**: Standard foreground HealthKit reads and Polar/Garmin HTTPS APIs work on physical iPhones via Xcode (`xcodebuild` + `xcrun devicectl`). Free profiles expire every 7 days and can be auto-refreshed over local Wi-Fi via a macOS `launchd` LaunchAgent when on the same network. *(HealthKit Background Delivery and TestFlight require a paid Apple Developer Program membership.)* See [`docs/IOS_SETUP.md`](IOS_SETUP.md) for step-by-step setup instructions.

---

## 8. CI Quality Gates, Linters & Validators

**Health-is-Wealth** enforces code quality, architectural boundaries, and public-repo privacy hygiene through automated GitHub Actions checks that scale with the codebase.

### Active Repo-Level Checks (`.github/workflows/repo-checks.yml` & `.editorconfig`)
- **Secret Scanning (`gitleaks/gitleaks-action`, SHA-pinned)**: Scans commit history and pull requests to prevent accidental leaks of API keys, OAuth tokens, or private keys (paired with GitHub native Secret Scanning + Push Protection).
- **Sensitive & Personal-Data File Guard (`.github/scripts/check-sensitive-files.sh`)**: Blocks tracked keystores/keys (`*.keystore`, `*.jks`, `*.p12`, `*.pfx`, `*.pem`, `*.key`, `*.p8`, `*.mobileprovision`, `keystore.properties`, `*.secrets.properties`), local/credential configs (`local.properties`, `Local.xcconfig`, `google-services.json`, `GoogleService-Info.plist`, `*service-account*.json`, `.env*` except `.env.example`/`.env.sample`/`.env.template`, and Cloudflare Wrangler local secret/config files `.dev.vars*` except `.dev.vars.example`/`.dev.vars.sample`/`.dev.vars.template`, `wrangler.local.*`, and `.wrangler/`), and raw `*.fit`/`*.gpx`/`*.tcx`/`*.csv` exports or SQLite databases (`*.db`/`*.sqlite`/`*.sqlite3`) outside synthetic test/fixtures directories (`src/test/`, `src/commonTest/`, `src/androidTest/`, `src/androidUnitTest/`, `src/iosTest/`, `src/jvmTest/`, or `fixtures/`).
- **Workflow & Script Linting (`rhysd/actionlint:1.7.12` + `shellcheck`)**: Validates GitHub Actions YAML syntax, expressions, runner labels, and all shell scripts (`.github/scripts/*.sh`, `iosApp/scripts/*.sh`, `.agents/setup.sh`).
- **Supply-Chain Pinning**: GitHub Actions are pinned to full 40-character commit SHAs, downloaded linter binaries (`ktlint`, `detekt-cli`, `portable_swiftlint.zip`, `actionlint`) are SHA-256 verified before execution, and `gradle/wrapper/gradle-wrapper.properties` pins `distributionSha256Sum` alongside `gradle/actions/wrapper-validation`.
- **Shared Formatting Baseline (`.editorconfig`)**: Establishes consistent line endings, indentation, Kotlin line length (`120`), `ktlint_code_style = android_studio`, and Compose PascalCase function naming (`ktlint_function_naming_ignore_when_annotated_with = Composable`).

### Active Kotlin, Android & iOS Checks

#### Phase 1 — Kotlin Quality (`.github/workflows/kotlin-quality.yml`), KMP Build (`.github/workflows/android-ci.yml`) & Release (`.github/workflows/release.yml`)
- **Kotlin Formatting (ktlint)**: Standalone ktlint CLI (pinned + SHA-256 verified) reading `.editorconfig`. Kept separate from Gradle on purpose: it needs no plugin wiring, so it never conflicts with the app build setup and runs identically on any machine.
- **Static Analysis (detekt)**: Standalone detekt CLI (pinned + SHA-256 verified) over the whole repo with Compose ruleset configuration in `config/detekt/detekt.yml`. Planned follow-up: add the `io.nlopez.compose.rules` ruleset for Compose best practices (`ViewModelForwarding`, `RememberMissing`, `MutableStateAutoboxing`, Modifier ordering).
- **Android Build, Test & Lint (`.github/workflows/android-ci.yml`, `android` job)**: Runs `./gradlew :core:domain:jvmTest :androidApp:testDebugUnitTest :androidApp:lintDebug :androidApp:assembleDebug :androidApp:assembleRelease` with zero signing secrets. Android manifest enforces `allowBackup="false"`, `usesCleartextTraffic="false"`, `data_extraction_rules.xml` (disabling Android 12+ cloud backup and device-to-device transfer), and `backup_rules.xml`.
- **iOS Kotlin Targets (`.github/workflows/android-ci.yml`, `ios-kotlin` job on `macos-latest`)**: Runs `./gradlew :core:domain:iosSimulatorArm64Test :composeApp:compileKotlinIosArm64 :composeApp:compileKotlinIosSimulatorArm64 :composeApp:linkDebugFrameworkIosSimulatorArm64`.
- **Signed Android Releases (`.github/workflows/release.yml`)**: Triggered on `vX.Y.Z` tags or manual `workflow_dispatch`, scoped to the protected `release` GitHub Actions Environment (isolating signing secrets from other workflows). Signs both APK (verified with `apksigner`, accompanied by `SHA256SUMS.txt` and GitHub Actions build provenance attestation via `actions/attest-build-provenance`) and AAB.

#### iOS Xcode Wrapper (`.github/workflows/ios-quality.yml`, active)
- Triggers only on changes under `iosApp/` (the thin Xcode wrapper hosting the compiled KMP framework from `composeApp`).
- **SwiftLint** (pinned `portable_swiftlint.zip` with SHA-256 verification, `--strict`, optional `.swiftlint.yml` at repo root) on the small amount of Swift in `iosApp/`.
- **Build**: `xcodebuild build` of the `iosApp` project for the iOS Simulator with code signing disabled, with Gradle wrapper validation and Gradle caching enabled. The workflow copies a `Local.xcconfig.example` (if present) to the gitignored `Local.xcconfig`, so per-developer Bundle IDs never need to be committed. The Xcode build phase invokes Gradle to build the KMP framework.
- `.github/dependabot.yml` updates GitHub Actions (including commit SHAs) and Gradle (KMP build) dependencies weekly, grouped (SwiftPM Dependabot updates will be enabled once `iosApp/` adopts SwiftPM dependencies).

#### Repository Protection & Security Controls
- Branch and tag rulesets protect `main` (preventing force-pushes and branch deletion) and `v*` release tags (restricting release tag creation/mutation).
- GitHub Code Security features (Secret Scanning + Push Protection, Dependabot alerts/security updates, Private Vulnerability Reporting, and CodeQL) complement the repository workflows.

#### Phase 2 — Activated as Specific Modules & Systems Land
- **Architecture Boundary Tests (`Konsist`)**: JUnit tests enforcing `AGENTS.md` structural rules — `commonMain` source sets (e.g. `:core:domain`) stay free of `android.*`/`androidx.*`/`platform.*` imports, with platform APIs only behind `expect`/`actual` in `androidMain`/`iosMain`, `:integrations:*` modules stay decoupled from each other and from `:feature:*`, every integration implements `HealthConnection`, secrets only go through the `core:security` secure-storage wrapper, and raw `android.util.Log` calls cannot leak sensitive health/token payloads.
- **SQLDelight Schema & Migration Validator** (when `:core:database` lands): tracked `.sq` schemas and `.sqm` migrations verified by the `verifySqlDelightMigration` Gradle task plus JVM/iOS SQLite migration tests to prevent destructive migrations of local user health history.
- **Dependency & Supply-Chain Checks**: Grouped Dependabot updates and dependency boundary/vulnerability checks (`dependency-guard` / GitHub dependency submission).
- **Release Hardening Checks**: Manifest security assertions (`allowBackup="false"`, `dataExtractionRules`, cleartext traffic disabled) and APK size tracking alongside R8 verification (`assembleRelease`).
- **Compose UI Snapshot Tests** (optional, as `:core:designsystem` matures): JVM-based screenshot regression tests (Paparazzi or Roborazzi) without emulator overhead.
- **Friend Challenges & Hub Validators** (when Milestone 5 lands): Konsist guards ensuring `:feature:challenges` only serializes/transmits allowlisted challenge aggregate models (never raw biometrics or wearable tokens) and stores hub URLs/device keys exclusively in `SecretStore`, plus a path-scoped Cloudflare Worker CI workflow running typecheck, lint, and D1 schema/unit tests for `backend/challenge-hub/`.

### Architecture-to-CI Governance
Per [`AGENTS.md`](../AGENTS.md) (Rule 9), whenever an architectural boundary, module, schema, integration contract, build/release pipeline, or security/privacy constraint is introduced or changed, contributors and agents must evaluate whether a corresponding GitHub Actions check or automated validator should be added or updated.
