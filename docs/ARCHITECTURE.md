# Health-is-Wealth System Architecture

This document outlines the architectural design and module plan for **Health-is-Wealth**. See [`docs/ROADMAP.md`](ROADMAP.md) for the step-by-step implementation order and active milestone issues.

---

## 1. High-Level System Overview

**Health-is-Wealth** uses a **Local-First, Bring-Your-Own-Key (BYOK)** architecture built with **Kotlin Multiplatform (KMP) + Compose Multiplatform**, targeting both **Android and iOS** from a shared Kotlin codebase. There is no centralized cloud backend storing user credentials or personal health records. Optional **Friend Challenges** use an opt-in, self-hostable ("Bring-Your-Own-Hub") Cloudflare Workers + D1 relay that stores only minimal daily challenge progress payloads (optionally client-side E2EE)—never raw health records or wearable credentials.

```mermaid
flowchart TD
    subgraph External["External & On-Device Sources"]
        GP["Garmin Personal API\n(Official JSON & .ZIP/.FIT)"]
        PL["Polar AccessLink API\n(Official OAuth2 JSON)"]
        AH["Apple HealthKit\n(iOS On-Device)"]
        FB["Fitbit / Health Connect\n(Android / Cloud)"]
        AI_API["Gemini API / On-Device AI"]
        HUB["Optional Challenge Hub\n(BYO Cloudflare Workers + D1)"]
        BKP["Encrypted Local Backup\n(User File / Share Sheet)"]
    end

    subgraph Connections["Integration & Network Layer (:core:network, :integrations:*)"]
        HC["HealthConnection Interface\n(Capability-Based Contract)"]
    end

    subgraph Core["Shared KMP Core (:core:* — commonMain)"]
        DOM["Canonical Domain Models\nTier 1: Raw Biometrics + Provenance\nTier 2: Native & Synthesized Signals"]
        ENG["Interpretation, Dedup & Scoring Engine"]
        DATA["Repositories & SyncCoordinator (:core:data)"]
        DB[("Local SQLite (:core:database — SQLDelight)\n& SecretStore (:core:security)")]
    end

    subgraph Features["Shared UI (:feature:* — Compose Multiplatform)"]
        UI["Adaptive Dashboard UI\n(Android & iOS)"]
        COACH["Conversational AI Coach"]
        CHALLENGES["Friend Challenges & Leaderboards"]
        SETTINGS["Onboarding, Connections, Backup & Keys"]
    end

    GP --> HC
    PL --> HC
    AH --> HC
    FB --> HC
    HC --> DOM
    DOM --> ENG
    ENG --> DATA
    DATA <--> DB
    DATA <--> BKP
    DB --> UI
    DB --> COACH
    DB --> CHALLENGES
    COACH <--> AI_API
    CHALLENGES <--> HUB
    SETTINGS --> DATA
```

---

## 2. Module Structure Plan

The project is organized into decoupled **Kotlin Multiplatform** modules (`commonMain` shared code with thin `androidMain` / `iosMain` platform wrappers) so contributors can work on an integration or a UI feature independently:

```text
Health-is-Wealth/
├── androidApp/                   # [Initialized] Thin Android app wrapper (HealthIsWealthApplication, MainActivity, manifest, resources, signing, R8, updater)
├── composeApp/                   # [Initialized] Shared Compose Multiplatform KMP library, Navigation 3 adaptive shell (bar/rail), TODAY-anchored persistent Quick-Stats + Settings gear top bar, grouped-inset More hub & Settings sub-menus, Demo Feed sheet, AppContainer DI
│   ├── src/commonMain/           # Shared App composable, polymorphic NavKey routes, per-tab & Settings sub-menu back stacks, Quick-Stats header, AppContainer & shell screens
│   └── src/iosMain/              # iOS mainViewController() ComposeUIViewController entrypoint
├── iosApp/                       # [Initialized] Thin Xcode project hosting the compiled KMP ComposeApp framework
├── core/
│   ├── domain/                   # [Initialized] commonMain: Two-Tier canonical models, CapturedTimeZone/WakeDateAttribution, DataProvenance & HealthDataDeduplicator, HealthConnection, HealthRepository, SynthesizedPillarCalculator, 5-profile FakeHealthRepository (30d default / 90d app demo macrocycle) & Konsist tests
│   ├── designsystem/             # [Initialized] Shared Compose theme presets (Surface, HealthPalette & TodayLayoutPreset), colorblind-safe tokens, tnum typography, GroupedInsetSection, HealthSegmentedControl, radial/inline micro-visuals, shared Canvas charts (LineTrendChart, SleepStageTimeline, IntradayCurveChart) & adaptive layouts
│   ├── security/                 # [Planned] expect/actual SecretStore (DataStore + Tink / Android Keystore; iOS Keychain)
│   ├── database/                 # [Planned] SQLDelight schemas (.sq/.sqm), generated queries, platform drivers, migration verification
│   ├── network/                  # [Planned] Shared Ktor client (OkHttp / Darwin), serialization, error mapping, 429 rate-limit backoff
│   └── data/                     # [Planned] LocalHealthRepository, multi-source deduplication, SyncCoordinator, encrypted backup archives
├── integrations/                 # [Planned]
│   ├── garmin/                   # Primary: Official Garmin Personal API (24h JWT cache, JSON + pure-Kotlin .ZIP/.FIT parser)
│   │                             # Deferred optional fallback: GarminUnofficialAdapter (if ever needed for non-Personal-API metrics)
│   ├── polar/                    # Official Polar AccessLink API (OAuth2: HR, sleep, Nightly Recharge, workouts)
│   ├── apple-health/             # iosMain: On-device Apple HealthKit foreground bridge ($0 Personal Team compatible)
│   ├── fitbit/                   # Google Health / Fitbit Web API integration (Daily Readiness, Cardio Load, Sleep Score, Resilience)
│   └── health-connect/           # androidMain: On-device Android Health Connect bridge (including sideloaded-APK rationale & BAL rules)
├── feature/
│   ├── dashboard/                # [Initialized] Today overview across 3 selectable TodayLayoutPreset styles (Chrono default, Editorial, Bento), date-anchored MetricDetail (7D/30D/90D + companion hypnogram/intraday curves & daily breakdown), Trends overview, WorkoutLog → WorkoutDetail (5-zone HR, multi-stream curves & provenance), VitalsCatalog & QuickStatsMapper
│   ├── connections/              # [Planned] First-run onboarding, wearable connections, AthleteProfile, customizable primary tab bar & quick stats, encrypted local backup/restore, settings sub-menus
│   ├── ai-coach/                 # [Planned] Google Health-inspired conversational insights, context preview & model-tier controls
│   └── challenges/               # [Planned] Friend challenges, visual leaderboards, invite QR/links, progress share cards
└── backend/                      # [Planned — outside Gradle Android/iOS module graph]
    └── challenge-hub/            # Optional self-hostable Cloudflare Workers + D1 relay (REST JSON, D1 TTL cleanup, optional E2EE)
```

### Build Toolchain

- **Build Stack**: Gradle `9.9.4` (Kotlin DSL, committed wrapper `./gradlew` in `gradle/wrapper/gradle-wrapper.properties`, Version Catalog in `gradle/libs.versions.toml`), AGP `9.5.3` (`com.android.application` in `:androidApp` with built-in Kotlin; `com.android.kotlin.multiplatform.library` in `:composeApp`, `:core:designsystem`, and `:feature:dashboard`), Kotlin `2.5.0` (with stdlib `kotlin.time.Instant`), Compose Multiplatform `1.13.0` (including `org.jetbrains.compose.ui:ui-test` `1.13.0` + `Robolectric` `4.18.1` for multiplatform UI semantics tests), Navigation 3 (`org.jetbrains.androidx.navigation3:navigation3-ui`, `1.2.0`), Multiplatform Lifecycle ViewModel (`2.11.0`), `kotlinx-serialization` (`1.13.0`), `kotlinx-datetime` (`0.9.1`), `kotlinx-coroutines` (`1.11.0`), Konsist (`1.0.0-beta.1`), Android `minSdk = 31` (Android 12+, native SQLite `3.32.2+` and `dataExtractionRules`) / `compileSdk = 37.2` (Build Tools `37.0.0`) / `targetSdk = 36`, iOS targets `iosArm64` + `iosSimulatorArm64` (static `ComposeApp` framework), JVM 17. *(Exact dependency versions live in `gradle/libs.versions.toml` and `gradle/wrapper/gradle-wrapper.properties`.)*

---

## 3. Solving the "Different Wearables, Different Metrics" Problem

A core architectural challenge is that Garmin, Polar, Google Health (Pixel Watch / Fitbit), Apple Health, and Whoop conceptualize health metrics differently:
- **Garmin** has *Body Battery* (a continuous 0–100 energy curve that drains and recharges all day), *Stress* (0–100 continuous), and *Training Readiness* (note: `Training Readiness` is not currently exposed by the official Garmin Personal API).
- **Polar** has *Nightly Recharge* (combining *ANS Charge* from overnight HRV/HR/breathing + *Sleep Charge*) and *Cardio Load*.
- **Google Health (Pixel Watch / Fitbit)** has a morning *Daily Readiness Score* (`0–100`), daily *Cardio Load* points toward a personalized weekly cardio target, *Sleep Score* (`0–100`), and Mental Wellbeing *Resilience*, while syncing on-device with Android Health Connect and Apple Health.
- **Apple Health** (and **Android Health Connect**) act primarily as high-fidelity OS aggregators of raw physiological samples and workouts across first-party watches and third-party apps.
- **Whoop** organizes everything into three daily buckets: *Recovery %*, *Day Strain (0–21)*, and *Sleep Performance*.

If we hardcode our app strictly around one vendor's model, other wearables feel broken—or we throw away vendor-specific strengths (like real-time Body Battery drain or Polar's ANS Charge).

### The Two-Tier Canonical Data Model (Hybrid Preservation Strategy)

We solve this by separating **what happened physiologically (Tier 1)** from **how it is interpreted (Tier 2)**, governed by four core ingestion and modeling rules:
1. **Always Capture Granular Raw Data First**: Integrations pull and persist all available raw time-series and summary biometrics (including `.FIT` streams and raw payload snapshots) so we can experiment with new calculations, baselines, and visualizations retroactively without losing fidelity.
2. **Preserve Unmodified Vendor Metrics Alongside Custom Views**: We never overwrite or discard a vendor's native score during ingestion. The UI can display unmodified vendor data (e.g., exact Garmin Body Battery, Polar Nightly Recharge, or Google Health Daily Readiness & Cardio Load) right alongside our own custom visualizations and derived calculations.
3. **Explicit Timezone & Wake-Date Attribution (`kotlin.time.Instant` + `kotlinx-datetime`)**: Every sample/session records an exact `Instant` plus a `CapturedTimeZone` (exact capture UTC offset in seconds + optional IANA timezone ID) alongside a canonical `LocalDate`. Overnight `SleepSession`s and morning recovery metrics attribute consistently to the **wake date** (`WakeDateAttribution`), preventing rolling 7d/30d calendar baseline drift across travel and 23h/25h DST transitions.
4. **First-Class Multi-Source Provenance & Deduplication**: Every Tier 1 record stores `DataProvenance` (`sourceId`, optional external provider ID, `capturedAt`, `CapturedTimeZone`, `SourceKind`, and `originAppOrDevice`) from day one. `HealthDataDeduplicator` applies deterministic overlap deduplication (e.g., matching workout start/duration windows when Garmin Connect also writes workouts into Apple Health, without merging same-source brick sessions) and user-configurable per-domain `SourcePriorityPolicy`.

#### Tier 1: Universal Raw Biometrics & Local Profile (`core:domain:model:biometrics` & `core:domain:model:profile`)
Every integration maps its raw sensor data into these universal models:
- `HeartRateSample` & `DailyHeartRateSummary` (Resting HR, min/max/average, continuous time-series)
- `HrvSummary` & `HrvSample` (Overnight RMSSD average, optional vendor 7-day baseline/band, nightly timeline)
- `SleepSession`, `SleepStageBreakdown` & `SleepStageInterval` (Start/end `Instant`s + onset/wake `CapturedTimeZone`s, wake-date `LocalDate`, primary vs. nap flag, total/in-bed duration, Light / Deep / REM / Awake stages, efficiency, sleep need vs. actual)
- `ActivityRecord`, `HeartRateZoneDuration` & `ActivityTimeSeriesPoint` (Workout type, duration, HR zones, calories, distance, power/cadence/speed/elevation from JSON & `.FIT` streams, `DataProvenance`)
- `DailyVitals` (Steps, active calories, distance, respiration rate, SpO2, skin temperature delta, VO2max)
- `AthleteProfile` (Local fallback max/resting HR or custom 5-zone `HeartRateZoneConfig`, target sleep need, metric/imperial `UnitPreferences`, ordered pinned top-bar quick-stat metric IDs, and 1–3 customizable middle primary tab destinations)

#### Tier 2: Vendor-Native & App-Synthesized Signals (`core:domain:model:signals`)
Instead of forcing one rigid formula, Tier 2 supports **Hybrid Signals**:
1. **Unmodified Vendor-Native Signals (`VendorMetric`)**:
   - Connections declare what native scores they provide via a `Capability` set (e.g., `SUPPORTS_CONTINUOUS_ENERGY` for Garmin Body Battery, `SUPPORTS_NIGHTLY_RECHARGE` for Polar, `SUPPORTS_DAILY_READINESS` & `SUPPORTS_VENDOR_CARDIO_LOAD` for Google Health).
   - Stored unmodified alongside raw biometrics so a user can always inspect the exact metric, scale, status band, and intraday curve reported by their wearable app.
2. **App-Synthesized Pillars & Custom Visualizations (`SynthesizedSummary`)**:
   - Open, transparent calculators inside `core:domain` (`SynthesizedPillarCalculator` + `RollingBaselineCalculator`) that derive three universal `0–100` daily pillars (**Recovery**, **Sleep**, and **Load**) on-the-fly from Tier 1 raw biometrics + `AthleteProfile` fallbacks—avoiding fabricated intraday energy drain curves on raw-only sources that lack daytime stress/HRV streams, and degrading gracefully (`PillarBand.INSUFFICIENT_DATA` / `null` score) on empty days.
   - Because Tier 1 raw data is persisted locally, formulas and UI visualizations can evolve at any time without re-syncing historical data.
   - In Demo Data Mode, `FakeHealthRepository` synthesizes deterministic 30-day default histories (expanded to a 90-day training macrocycle in the app's `AppContainer` via `FakeHealthRepository.EXTENDED_HISTORY_DAYS`, complete with ultradian `SleepStageInterval` timelines and 24-point `.FIT`-style workout streams) across five switchable `DemoVendorProfile`s (`GARMIN`, `POLAR`, `GOOGLE_HEALTH`, `APPLE_HEALTH` raw-only, and `GARMIN_AND_APPLE_HEALTH_OVERLAP`).

---

## 4. Integration / Connection Contract & Sync Pipeline

Every wearable integration implements the `HealthConnection` interface in `core:domain`:

```kotlin
interface HealthConnection {
    val id: String                      // e.g., "garmin_personal", "polar", "google_health", "apple_health", "health_connect"
    val displayName: String
    val sourceKind: SourceKind          // DIRECT_VENDOR vs. OS_AGGREGATOR
    val capabilities: Set<Capability>   // Declares which Tier 1 & Tier 2 data types this source provides

    suspend fun verifyCredentials(): ConnectionStatus
    suspend fun syncDateRange(startDate: LocalDate, endDate: LocalDate): SyncResult
}
```

### Resumable Sync & Encrypted Local Backup (`:core:data`)
- **`SyncCoordinator`**: Coordinates foreground staleness syncs, manual pull-to-refresh, and **chunked, checkpointed 30–90 day historical backfills** with `429` rate-limit backoff so interrupted backfills resume cleanly without re-fetching completed days.
- **Encrypted Local Backup & Restore**: Because Android cloud backup / device transfer is disabled (`allowBackup="false"`, `data_extraction_rules.xml`) and free iOS Personal Team builds expire after 7 days, `:core:data` provides passphrase-encrypted archive export/import (via the system file picker / Share Sheet) covering SQLite health history, AI threads, and the Challenge device signing keypair—plus a one-tap **Wipe All Local Health Data & Keys** reset.

### Primary Planned Connections
1. **Garmin (`:integrations:garmin`)**:
   - **Primary (`GarminPersonalApiClient`)**: Uses the official pull-only Garmin Connect Personal API (30–365 day Personal API key stored in `SecretStore`, exchanging and caching 24-hour JWT bearer tokens in `SecretStore` until `< 1h` before `exp` or once on `401`). Pulls Health JSON (Sleep, HRV, Body Battery, Stress, RHR, SpO2, VO2max, Fitness Age, HR Zones), Activity JSON summaries/laps/time-series, and `.ZIP`-wrapped `.FIT` activity downloads parsed via multiplatform ZIP extraction + a pure-Kotlin `.FIT` parser in `commonMain`. *(Garmin allows one active Personal API key per account for personal, non-commercial use; optional body-composition, hydration, Women's Health endpoints, and any fallback `GarminUnofficialAdapter` are deferred until after core sync lands.)*
2. **Apple Health (`:integrations:apple-health`)**:
   - iOS-only (`iosMain`) foreground bridge wrapping **HealthKit** (`HKHealthStore`)—verified supported on Apple's `$0` Personal Team provisioning profile.
3. **Polar (`:integrations:polar`)**:
   - Uses the official **Polar AccessLink API** (OAuth2 over HTTPS via Ktor in `commonMain`) to pull Heart Rate, Sleep, Nightly Recharge / ANS Charge, Exercises, and Daily Activity on both Android and iOS.
4. **Fitbit & Android Health Connect (`:integrations:fitbit`, `:integrations:health-connect`)**:
   - Extensible connections for Fitbit Web API and Android's on-device Health Connect (`androidMain`, implementing the required privacy-rationale `intent-filter`, synchronous UI-gesture permission launch for Android 14+ BAL compliance, and `ACTION_HEALTH_CONNECT_SETTINGS` fallback for sideloaded APKs).

---

## 5. AI Coach Architecture (`:feature:ai-coach`)

To deliver Google Health-style conversational interactions while keeping data private:
1. **Context Builder (`HealthContextAssembler`)**:
   - Queries local SQLite for token-budgeted 7–30 day structured summaries (Tier 1 biometrics + baselines + Tier 2 native & synthesized signals + recent workouts).
   - Paired with a **"Preview Context Sent to AI"** transparency sheet allowing users to toggle metric categories and inspect exact payload contents before sending.
2. **AI Provider Interface (`AiInsightProvider`)**:
   - **Cloud BYOK (`GeminiAiInsightProvider`)**: Calls the Gemini API directly from the device using the user's encrypted key in `SecretStore`, with streaming/cancellation, model-tier selection (Flash vs. Pro), and wellness-coaching vs. medical-advice guardrails.
   - **On-Device (Optional Future)**: Can route compact daily summaries to on-device models (Gemini Nano via AICore on Android or Apple Foundation Models on iOS) where supported.

---

## 6. Friend Challenges & Optional Sync Hub (`:feature:challenges`)

To support friendly competitions and visual leaderboards without centralizing personal health databases or wearable credentials, **Friend Challenges** follow a strictly opt-in, "Bring-Your-Own-Hub" design:

### Strict Privacy & Data Boundary
- Raw biometrics, `.FIT` files, and wearable API keys stay strictly on-device in local SQLite (`:core:database`) and encrypted storage (`:core:security`).
- Only minimal, opt-in challenge score summaries leave the device (e.g., `challengeId`, `memberId`, `date`, metric value or personal-baseline %, and wearable source badge), previewable via a **"Preview Data Shared in Challenge"** sheet.
- **Optional Client-Side E2EE**: Challenge payloads can be encrypted client-side with a shared challenge key exchanged inside the invite link or QR code so even the relay database stores only ciphertext.
- **Accountless Device Identity & Backup**: Each device generates a local signing keypair stored in `SecretStore` (and optionally included in passphrase-encrypted local backups so phone upgrades preserve active challenge identity).

### Pluggable Transport Contract (`ChallengeTransport`)
- Defined in `:core:domain` alongside `HealthConnection` and `AiInsightProvider`, while challenge rules, scoring logic, and cached leaderboard standings live locally in `:core:database` (SQLDelight) so the UI and Demo Data Mode work offline.
- **Primary Transport — BYO Cloudflare Workers + D1 Hub (`backend/challenge-hub/`)**: A `commonMain` Ktor HTTPS client communicating with a lightweight, self-hostable Cloudflare Worker + D1 SQLite relay deployed on any friend's free Cloudflare account (`100,000` Worker requests/day, D1 `5M` rows read/day, `100,000` rows written/day, `5 GB` storage, no inactivity pausing), including **D1 room expiration / TTL cleanup** and **member leave / room deletion** endpoints. Plain HTTPS via Ktor avoids native Firebase/CloudKit SDKs, `google-services.json` / `GoogleService-Info.plist` files, and per-developer iOS Bundle ID conflicts.
- **Export & Share Cards**: Visual progress/standings share cards and signed snapshot codes that can be dropped directly into group chats (iMessage, WhatsApp, Discord).

### Cross-Wearable Fairness & Sync Lifecycle
- Challenges target **Tier 1 universal metrics** (Steps, Active Minutes, Distance, Workout Count, Sleep Duration) and **personal-baseline-normalized goals** (e.g., days hitting ≥ 100% of a user's own 30-day rolling baseline) on an honor-system + wearable-badge model for trusted friends.
- Uses **pull-on-open / foreground sync** paired with optional **local on-device notifications**, keeping both Android and free iOS Personal Team builds at `$0` without paid Apple Developer Program APNs push notifications.

---

## 7. Build, Signing & Distribution Strategy (Android & iOS)

Because this is a private-first project shared among technical friends rather than a public store release:
- **Android**:
  - **Stable Channel (`io.github.jameslac.healthiswealth`)**: Signed `.apk` builds published to GitHub Releases (`.github/workflows/release.yml`) and updated in place directly from the production app's **Check for Updates** screen (`GitHubReleaseAppUpdater` + `FileProvider`, restricted strictly to Stable releases) for `$0`.
  - **PR Preview Channel (`io.github.jameslac.healthiswealth.debug`, Debug App Only)**: Same-repo PR runs in `.github/workflows/android-ci.yml` optionally sign `buildTypes.debug` with a dedicated `ANDROID_PREVIEW_KEYSTORE_*` repository secret set (isolated from the production `release` environment keystore), stamp `versionCode = github.run_number`, and publish/update a rolling `--prerelease` GitHub Release `pr-<number>` (auto-deleted on PR close by `.github/workflows/pr-preview-cleanup.yml`). Inside **Health is Wealth (Debug)** only, toggling **Preview (Open PRs)** vs. **Stable** lets testers pick and update any open PR's `.debug` preview build side-by-side without touching Stable local data.
  - See [`docs/DISTRIBUTION.md`](DISTRIBUTION.md) for signing setup, in-place update invariants, and the 2026–2027 Android Developer Verification guidance.
- **iOS**:
  - **Per-Developer Bundle IDs**: HealthKit requires an explicit Bundle ID. Local signing settings and developer-specific Bundle IDs belong in a gitignored `iosApp/Configuration/Local.xcconfig` (copied from `Local.xcconfig.example`) so multiple contributors can build with their own Apple IDs without conflicts.
  - **Free Local Testing (Personal Team)**: Standard foreground HealthKit reads and Garmin/Polar HTTPS APIs work on physical iPhones via Xcode (`xcodebuild` + `xcrun devicectl`). Free profiles expire every 7 days and can be auto-refreshed over local Wi-Fi via a macOS `launchd` LaunchAgent when on the same network. *(HealthKit Background Delivery and TestFlight require a paid Apple Developer Program membership.)* See [`docs/IOS_SETUP.md`](IOS_SETUP.md) for step-by-step setup instructions.

---

## 8. CI Quality Gates, Linters & Validators

**Health-is-Wealth** enforces code quality, architectural boundaries, and public-repo privacy hygiene through automated GitHub Actions checks that scale with the codebase while minimizing hosted `macos-latest` (`arm64`) runner contention.

### Active Repo-Level Checks (`.github/workflows/repo-checks.yml` & `.editorconfig`)
- **Secret Scanning (`gitleaks/gitleaks-action`, SHA-pinned)**: Scans commit history and pull requests to prevent accidental leaks of API keys, OAuth tokens, or private keys (paired with GitHub native Secret Scanning + Push Protection).
- **Sensitive & Personal-Data File Guard (`.github/scripts/check-sensitive-files.sh`)**: Blocks tracked keystores/keys (`*.keystore`, `*.jks`, `*.p12`, `*.pfx`, `*.pem`, `*.key`, `*.p8`, `*.mobileprovision`, `keystore.properties`, `*.secrets.properties`), local/credential configs (`local.properties`, `Local.xcconfig`, `google-services.json`, `GoogleService-Info.plist`, `*service-account*.json`, `.env*` except `.env.example`/`.env.sample`/`.env.template`, and Cloudflare Wrangler local secret/config files `.dev.vars*` except `.dev.vars.example`/`.dev.vars.sample`/`.dev.vars.template`, `wrangler.local.*`, and `.wrangler/`), and raw `*.fit`/`*.gpx`/`*.tcx`/`*.csv` exports or SQLite databases (`*.db`/`*.sqlite`/`*.sqlite3`) outside synthetic test/fixtures directories (`src/test/`, `src/commonTest/`, `src/androidTest/`, `src/androidHostTest/`, `src/androidUnitTest/`, `src/iosTest/`, `src/jvmTest/`, or `fixtures/`).
- **Workflow & Script Linting (`rhysd/actionlint:1.7.12` + `shellcheck`)**: Validates GitHub Actions YAML syntax, expressions, runner labels, and all shell scripts (`.github/scripts/*.sh`, `iosApp/scripts/*.sh`, `.agents/setup.sh`).
- **Supply-Chain Pinning**: GitHub Actions are pinned to full 40-character commit SHAs, downloaded linter binaries (`ktlint`, `detekt-cli`, `portable_swiftlint.zip`, `actionlint`) are SHA-256 verified before execution, and `gradle/wrapper/gradle-wrapper.properties` pins `distributionSha256Sum` alongside `gradle/actions/wrapper-validation`.
- **Shared Formatting Baseline (`.editorconfig`)**: Establishes consistent line endings, indentation, Kotlin line length (`120`), `ktlint_code_style = android_studio`, and Compose PascalCase function naming (`ktlint_function_naming_ignore_when_annotated_with = Composable`).

### Active Kotlin, Android & iOS Checks

#### Phase 1 — Kotlin Quality (`.github/workflows/kotlin-quality.yml`), KMP Build & PR Previews (`.github/workflows/android-ci.yml`, `.github/workflows/pr-preview-cleanup.yml`) & Release (`.github/workflows/release.yml`)
- **Kotlin Formatting (ktlint)**: Standalone ktlint CLI (pinned + SHA-256 verified) reading `.editorconfig` without Gradle plugin coupling.
- **Static Analysis (detekt + Compose rules)**: Standalone detekt CLI (`2.0.0-alpha.8`, pinned + SHA-256 verified) over the whole repo with configuration in `config/detekt/detekt.yml` and the SHA-256-verified `io.nlopez.compose.rules` (`0.7.0`) plugin JAR loaded via `--plugins` for Compose best practices (`CompositionLocalAllowlist`, `ViewModelForwarding`, `RememberMissing`, `MutableStateAutoboxing`, `ModifierMissing`, `PreviewPublic`).
- **Architecture Boundary & Accessibility Tests (`Konsist` `1.0.0-beta.1`, `ArchitectureBoundaryKonsistTest` in `:core:domain:jvmTest`)**: Scans production sources across nested modules to enforce `:core:domain` platform/UI purity (zero `android.*`, `androidx.*`, `org.jetbrains.compose.*`, `platform.*`, `kotlinx.cinterop.*`, network/DB, or outer-layer imports), deterministic demo hygiene (no `kotlin.random.*` in `:core:domain.demo`), `:core:designsystem` decoupling, explicit accessibility `semantics` (`contentDescription` / `stateDescription` / `clearAndSetSemantics`) on every `:core:designsystem` file drawing custom `Canvas` charts, and `:feature:*` / `:integrations:*` module isolation (including preventing `:feature:*` production code from importing `:composeApp` shell packages or `:core:domain.demo` fakes).
- **Multiplatform Compose Chart & Drill-Down Semantics Tests (`compose-ui-test` `1.13.0` + `Robolectric` `4.18.1` on `:testAndroidHostTest` & Skia on `:iosSimulatorArm64Test`)**: Executes `runComposeUiTest` assertions across `:core:designsystem` (`LineTrendChart`, `SleepStageTimeline`, `IntradayCurveChart` TalkBack/VoiceOver announcements and touch-scrubbing `stateDescription` updates) and `:feature:dashboard` (`MetricDetailScreen`, `TrendsScreen`, `WorkoutDetailScreen`). Committed binary Roborazzi/Paparazzi PNG goldens are intentionally omitted to avoid Git repository bloat and cross-OS font-rendering drift.
- **Android Build, Test, Manifest Security, Lint & PR Previews (`.github/workflows/android-ci.yml` & `.github/workflows/pr-preview-cleanup.yml`)**: `android` job (`permissions: contents: read`) runs `./gradlew :core:domain:jvmTest :core:designsystem:testAndroidHostTest :feature:dashboard:testAndroidHostTest :composeApp:testAndroidHostTest :androidApp:testDebugUnitTest :androidApp:lintDebug :androidApp:assembleDebug :androidApp:assembleRelease` + `apksigner verify` on the debug APK (skipping pure Markdown/docs-only commits via `paths-ignore`), optionally signing `buildTypes.debug` with `ANDROID_PREVIEW_KEYSTORE_*` and `APP_VERSION_CODE=${{ github.run_number }}` on non-Dependabot same-repo PRs while keeping production release secrets strictly isolated in the `release` environment. A downstream `publish-pr-preview` job (without `actions/checkout` or PR code execution) publishes/updates a rolling `--prerelease` GitHub Release `pr-<number>` with the unzipped debug APK, and `.github/workflows/pr-preview-cleanup.yml` deletes `pr-<number>` and its tag when the PR closes. `AndroidManifestSecurityTest` (`:androidApp:testDebugUnitTest`) verifies source, merged debug, and merged release `AndroidManifest.xml` files plus `data_extraction_rules.xml` and `backup_rules.xml` to enforce `minSdk = 31`, `allowBackup="false"`, `usesCleartextTraffic="false"`, full local-domain backup/transfer exclusions, non-exported `ContentProvider`s, non-debuggable release manifests, zero `<queries>` in source and merged release manifests, and debug-only `<queries>` (`src/debug/AndroidManifest.xml`) limited to `io.github.jameslac.healthiswealth` and `io.github.jameslac.healthiswealth.debug`.
- **iOS Kotlin Targets (`.github/workflows/android-ci.yml`, `ios-kotlin` job on `macos-latest`)**: Runs `./gradlew :core:domain:iosSimulatorArm64Test :core:designsystem:compileKotlinIosArm64 :core:designsystem:compileKotlinIosSimulatorArm64 :core:designsystem:iosSimulatorArm64Test :feature:dashboard:compileKotlinIosArm64 :feature:dashboard:compileKotlinIosSimulatorArm64 :feature:dashboard:iosSimulatorArm64Test :composeApp:compileKotlinIosArm64 :composeApp:compileKotlinIosSimulatorArm64 :composeApp:iosSimulatorArm64Test :composeApp:linkDebugFrameworkIosSimulatorArm64` (expanded with each new KMP module's `:iosSimulatorArm64Test` task as modules land).
- **Signed Android Releases (`.github/workflows/release.yml`)**: Triggered on `vX.Y.Z` tags or manual `workflow_dispatch`, scoped to the protected `release` GitHub Actions Environment. Signs both APK (verified with `apksigner`, accompanied by `SHA256SUMS.txt` and `actions/attest-build-provenance`) and AAB.

#### iOS Xcode Wrapper (`.github/workflows/ios-quality.yml`, active)
- Triggers only on changes under `iosApp/`, `.swiftlint.yml`, or `.github/workflows/ios-quality.yml`.
- Runs a **single consolidated `macos-latest` job (`SwiftLint & iOS Simulator Build`)**—avoiding duplicate macOS arm64 runner acquisition queues—executing SHA-256-verified **SwiftLint** (`--strict`) first as a 5-second fast-fail check before copying `Local.xcconfig.example` → `Local.xcconfig` and running unsigned `xcodebuild` for the iOS Simulator (which invokes Gradle to compile `ComposeApp`).
- `.github/dependabot.yml` updates GitHub Actions (including commit SHAs) and Gradle (KMP build) dependencies weekly, grouped.

#### Repository Protection & Security Controls
- Branch and tag rulesets protect `main` (preventing force-pushes and branch deletion) and `v*` release tags (restricting release tag creation/mutation).
- GitHub Code Security features (Secret Scanning + Push Protection, Dependabot alerts/security updates, Private Vulnerability Reporting, and CodeQL) complement the repository workflows.

#### Phase 2 — Activated as Specific Modules & Systems Land
- **Additional Architecture & Privacy Boundary Tests (`Konsist`)**:
  - *Step 6 (`:core:security`)*: Secret-storage & logging guards (no plain-prefs secrets; no raw `android.util.Log` in `:core:security` or `:integrations:*`).
  - *Steps 9 / 10 (`:integrations:*`)*: Every wearable integration implements `HealthConnection`.
  - *Step 12 (`:feature:ai-coach`)*: AI privacy boundary (`:feature:ai-coach` sends only `HealthContextAssembler` snapshots; AI keys strictly in `SecretStore`).
  - *Step 13 (`:feature:challenges`)*: Challenge privacy boundary (allowlisted aggregate/E2EE score payloads only; hub URLs and device keys strictly in `SecretStore`).
- **SQLDelight Schema & Migration Validator** (Step 7, `:core:database`): tracked `.sq` schemas and `.sqm` migrations verified by `verifySqlDelightMigration` plus JVM/iOS SQLite migration tests.
- **Dependency & Supply-Chain Checks** (Step 9): Grouped Dependabot updates and dependency boundary/vulnerability checks (`dependency-guard` / GitHub dependency submission).
- **Challenge Hub CI** (Step 14): Path-scoped Cloudflare Worker workflow (`.github/workflows/challenge-hub-ci.yml`) running TypeScript typecheck, lint, and D1 migration/unit tests for `backend/challenge-hub/`.

### Architecture-to-CI Governance
Per [`AGENTS.md`](../AGENTS.md) (Rules 3 & 9) and [`.agents/skills/docs-and-roadmap-sync/SKILL.md`](../.agents/skills/docs-and-roadmap-sync/SKILL.md), whenever an architectural boundary, module, schema, integration contract, build/release pipeline, or security/privacy constraint is introduced or changed, contributors and agents must evaluate whether a corresponding GitHub Actions check or automated validator should be added or updated and keep `docs/ARCHITECTURE.md` and `docs/ROADMAP.md` synchronized.
