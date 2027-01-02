# Health-is-Wealth Roadmap

This document is the living master roadmap for **Health-is-Wealth**. It captures the build strategy, locked-in technical decisions, ordered execution plan, and CI checks scheduled for each milestone. See [`docs/ARCHITECTURE.md`](ARCHITECTURE.md) for system design and module contracts.

---

## 1. Build Strategy: Clickable Shell + Demo Data First

Instead of building database tables and wearable API clients in isolation before having screens, implementation proceeds in five incremental milestones:

1. **Design system, navigation shell, and canonical domain contracts first**, backed by a deterministic **Synthetic Demo Data** repository (`FakeHealthRepository`). Both Android and iOS builds stay installable and navigable on physical phones right away, and UI work and wearable integrations decouple cleanly behind `:core:domain`.
2. **Local encrypted credential storage, SQLite persistence, and encrypted local backup/restore next**, keeping Demo Data Mode strictly separate from real local tables while protecting against phone loss or 7-day iOS profile expiry.
3. **Live wearable integration end-to-end**, starting with the official **Garmin Connect Personal API** before picking the next provider.
4. **Conversational AI Coach**, once real multi-day local history exists in SQLite to ground and tune prompts against.
5. **Friend challenges and visual leaderboards**, keeping all raw biometrics local while syncing opt-in challenge scores through a pluggable `ChallengeTransport` backed by a self-hostable Cloudflare Workers + D1 hub.

### Hybrid Tracking Workflow

- **This file (`docs/ROADMAP.md`)** holds the full ordered plan across all milestones.
- **GitHub Milestones & Issues** track concrete PR-sized work items for the **active milestone only**, keeping the issue tracker focused and free of stale future specs.

---

## 2. Key Architectural Decisions

- **Persistence (`:core:database`) & Repository Layer (`:core:data`)**: **SQLDelight (`2.3.x`)**
  - SQL-first `.sq` files fit rolling-baseline, multi-table time-series, and AI-context snapshot queries cleanly with type-safe generated Kotlin APIs, zero KSP overhead, mature iOS `NativeSqliteDriver`, and `verifySqlDelightMigration` validation in CI.
  - **Module boundary**: `:core:database` owns SQLDelight `.sq`/`.sqm` schemas, platform drivers, and generated queries; `:core:data` owns repository implementations (`LocalHealthRepository`), multi-source deduplication/provenance merge rules, encrypted backup/export archives, and `SyncCoordinator`.
  - **Android `minSdk = 31` (Android 12+) locked in upfront**: Both `:androidApp` and `:composeApp` target `minSdk = 31`, shipping Android SQLite `3.32.2+` natively (with `UPSERT` / `ON CONFLICT DO UPDATE`, window functions, and native `dataExtractionRules` support) without bundling a custom native SQLite binary.
- **Time, Timezone, Multi-Source Provenance & Synthesized Pillars (`:core:domain`)**:
  - Uses Kotlin stdlib `kotlin.time.Instant` paired with `kotlinx-datetime` (`0.9.1`) `LocalDate`, `TimeZone`, and `UtcOffset` inside `CapturedTimeZone` + `WakeDateAttribution`. Overnight `SleepSession`s and morning readiness/HRV summaries attribute consistently to the **wake date**, keeping 7d/30d rolling calendar baselines stable across 23h/25h DST nights and cross-timezone travel.
  - Every Tier 1 record carries `DataProvenance` (`sourceId`, optional external provider record ID, `capturedAt`, `CapturedTimeZone`, `SourceKind`, and `originAppOrDevice`) from day one so overlapping sources (e.g., Garmin workouts or Google Health steps also synced into Apple Health or Health Connect) deduplicate deterministically via `HealthDataDeduplicator` and per-domain `SourcePriorityPolicy`.
  - `SynthesizedSummary` derives three universal `0–100` daily pillars (**Recovery**, **Sleep**, and **Load**) from Tier 1 raw biometrics + `AthleteProfile` fallbacks (`SynthesizedPillarCalculator`), while continuous vendor-native signals (Garmin `Body Battery` & `Stress`, Polar `Nightly Recharge` & `ANS Charge`, Google Health `Daily Readiness`, `Cardio Load`, `Sleep Score` & `Resilience`) remain preserved unmodified as Tier 2 `VendorMetric`s when declared via `Capability`.
- **Navigation & Persistent Top Utility Bar (`:composeApp`)**: **Navigation 3 for Compose Multiplatform** (`org.jetbrains.androidx.navigation3:navigation3-ui`, `1.2.0`)
  - Uses user-owned `NavBackStack` / `SnapshotStateList` back stacks (`rememberNavBackStack` + per-stack `rememberDecoratedNavEntries` with `SaveableStateHolder` and `ViewModelStore` decorators) and type-safe `@Serializable NavKey` routes registered via polymorphic `SavedStateConfiguration` / `SerializersModule` (`subclassesOfSealed<AppRoute>()`) for non-JVM iOS compatibility.
  - **Persistent `TODAY`-Anchored Quick-Stats & Settings Top Bar**: Docks horizontally scrollable **pinned quick-stat badges** permanently anchored to **Today's (`latestDate`) live snapshot** from `HealthRepository` (`QuickStatsMapper`) behind an explicit leading **`TODAY`** indicator pill (which highlights with a 1-tap jump-to-Today reset cue whenever browsing historical dates below, and is **planned for user customization** in Milestone 2 so users can pick and reorder which Tier 1 / Tier 2 badges persist across screens) alongside a trailing **Settings gear** icon button.
  - **Focused Grouped-Inset Settings Sub-Menus**: Tapping the top-bar Settings gear icon opens a dedicated `settingsStack` organized into grouped-inset sub-menus (`Appearance`, `Data & Demo Feed`, `Check for Updates`, `About`, expanding with `Wearable Connections`, `Encrypted Local Backup`, and `Tab Bar & Quick-Stat Customization` in Milestone 2) rather than one long scrolling page.
  - **Customizable 5-Tab Bar ↔ `More` Catalog Architecture**: Models the primary bar (`NavigationBar` `< 600dp` / `NavigationRail` `>= 600dp` around a single stable `NavDisplay` call site) after Garmin Connect's editable tab bar—**`Today`** anchors the leading slot, **`More`** anchors the trailing slot, and **1 to 3 user-customizable middle tab slots** (keeping total visible tabs within Material 3's 3–5 tab sweet spot) can be selected and reordered directly from the unified destination catalog inside **`More`** (`Workout Log`, `Trends & Baselines`, `AI Coach`, `Friend Challenges`, `Wearable Connections`, `Athlete Profile`, etc.). Anything not pinned to the primary bar always remains organized by category inside **`More`**. *(In Milestone 1, `Today` \| `Trends` \| `More` are visible by default while `Coach` and `Challenges` are reserved for Milestones 4–5.)*
  - **First-Run Entry (`OnboardingRoute`)**: Wires a chromeless full-screen welcome route (*"Explore Demo Data"* vs. *"Connect a Wearable"*); cold launches default directly into `Today` (Demo Data Mode) during Milestone 1 while keeping `OnboardingRoute` launchable from `More` and `Settings` until Milestone 2 local persistence lands.
- **Visual Craft & Selectable `Today` Layout Presets (`:core:designsystem`, `:feature:dashboard`, `:composeApp`)**:
  - Eliminates generic "AI-generated Material 3" tropes (uniform stacks of 1dp-bordered flat boxes, repetitive all-caps status pills above screen titles, text-only metric cards with zero micro-visual density, and stock checkmark `FilterChip` rows).
  - **Three User-Selectable `TodayLayoutPreset` Styles (Scoped to `Today`)**: Exposed in `Settings → Appearance` (`TodayLayoutPreset` in `:core:designsystem`, **defaulting to `Chrono`**) while inner drill-downs, `Trends`, `More`, and `Settings` share a single unified design language:
    1. *`Chrono` (Default)*: Recessed hairline instrument stage with triple open `250°` `RadialPillarGauge` dials, structured 2×2 contributor grid, horizontal 7-day `BaselineRangeTrack` pins, and crisp hairline panels.
    2. *`Editorial`*: Unboxed focal Recovery `RadialPillarGauge` paired with horizontal Sleep & Day Load meters, left-accent daily synthesis briefing, hairline-ruled vital tiles with 7-day `TrailingSparkBars`, and a compact secondary vitals strip.
    3. *`Bento`*: High-density 3-up Bento pillar tiles, borderless tonal vital blocks with baseline range pins, and 4-up secondary vital micro-chips.
  - **Grouped Inset Menu Surfaces & Custom Segmented Controls**: `GroupedInsetSection` / `GroupedInsetNavRow` / `GroupedInsetValueRow` power `More` and `Settings` with inset hairline dividers and right-aligned active summaries, while `HealthSegmentedControl` replaces stock checkmark `FilterChip`s across timeframe (`7D / 30D / 90D`), appearance, demo-state, and update-channel switchers.
- **Secure Storage (`:core:security`)**: `expect`/`actual` `SecretStore`
  - **Android**: **Jetpack DataStore + Google Tink** (`AndroidKeysetManager` backed by Android Keystore), avoiding deprecated `androidx.security:security-crypto` (`EncryptedSharedPreferences`).
  - **iOS**: **iOS Keychain** (`Security.framework`, `kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly`).
- **Local-First Backup & Data Portability (`:core:data`, `:core:security`)**:
  - Because OS cloud backups and device transfers are intentionally disabled (`allowBackup="false"`, `data_extraction_rules.xml`) and free iOS Personal Team builds expire every 7 days, Milestone 2 includes **passphrase-encrypted local archive export/import** (preserving SQLite health records, AI chat threads, and the Challenge device signing keypair via the OS file picker / Share Sheet) plus a one-tap **Wipe All Local Data** reset.
- **Wearable Integration Order**:
  - **Integration #1**: **Garmin Connect Personal API** (official pull-only REST API: Personal API key in `SecretStore`, cached 24-hour JWT bearer tokens refreshed `< 1h` before `exp` or once on `401`, Health JSON + Activity JSON + `.ZIP`-wrapped `.FIT` streams parsed in `commonMain`).
    - *Scope note*: Garmin's Personal API does not expose a native `Training Readiness` endpoint and allows only one active Personal API key per Garmin account (personal, non-commercial use). `GarminUnofficialAdapter` is deferred out of initial Milestone 3 scope in favor of our transparent Tier 2 `SynthesizedSummary`; optional body composition, hydration, and Women's Health endpoints remain extensible follow-ups after core vitals/activities land.
  - **Next Integration(s)**: Selected after Garmin is live and verified (candidates: foreground Apple HealthKit—verified supported on Apple's `$0` Personal Team—Polar AccessLink v3, Fitbit, or Android Health Connect).
- **Friend Challenges Sync (`:feature:challenges`, `backend/challenge-hub/`)**:
  - Optional, self-hostable **Cloudflare Workers + D1** relay on the `$0` free tier (no inactivity pausing) accessed over `commonMain` Ktor HTTPS behind a pluggable `ChallengeTransport` interface in `:core:domain`.
  - Designed for trusted friend groups with **visual leaderboards**, exportable **progress share cards**, D1 room TTL/expiration cleanup, and member leave/room deletion controls.
  - Raw biometrics and wearable keys stay strictly on-device; only opt-in Tier 1 / personal-baseline-normalized challenge scores (optionally client-side E2EE) are synced via pull-on-open + local notifications (free iOS Personal Team compatible), using a device signing keypair stored in `SecretStore` (and recoverable via encrypted local backup).

---

## 3. Execution Order

### Milestone 1 — App Shell, Layout, Navigation & Demo-Driven UI *(Active)*

**Goal**: Ship a navigable, accessible Android + iOS app rendering core screens end-to-end on realistic synthetic data.
**GitHub Milestone**: [Milestone 1: App Shell, Navigation & Demo-Driven UI](https://github.com/jameslac/Health-is-Wealth/milestone/1)

| Step | Work Item | Module(s) | Tracking Issue |
| --- | --- | --- | --- |
| **1** *(Done)* | **Design System Foundation**: Extracted `HealthIsWealthTheme` with two orthogonal theme preset axes (`SurfacePalettePreset`: `Slate`, `Midnight`, `Sage`; `HealthPalettePreset`: `Spectrum`, `Horizon` + `AppThemeMode`, each with descriptive feature `helpText`), light/dark colorblind-safe semantic tokens with non-color cues, tabular numeral typography (`tnum`), foldable/adaptive layout primitives (`HealthWindowWidthClass`, `AdaptivePageContainer`, `AdaptiveCardGrid`), core UI primitives (`HealthMetricCard`, `SectionHeader`, `StatusBadge`, `LoadingSkeleton`, `EmptyState`, `ErrorBanner`), WCAG contrast unit tests, and SHA-256-verified `io.nlopez.compose.rules` (`0.7.0`) on `detekt-cli` (`2.0.0-alpha.8`) in CI. | `:core:designsystem` | [#22](https://github.com/jameslac/Health-is-Wealth/issues/22) |
| **2** *(Done)* | **Navigation 3 Shell, Persistent Quick-Stats Top Bar, `More` Hub & Settings Sub-Menus**: Wired Navigation 3 (`1.2.0`), multiplatform Lifecycle ViewModel (`2.11.0`), and `kotlinx-serialization` (`1.13.0`) with polymorphic `SavedStateConfiguration` (`subclassesOfSealed<AppRoute>()`), per-tab `rememberDecoratedNavEntries` back stacks, single-`NavDisplay` adaptive foldable navigation (bottom `NavigationBar` `< 600dp` vs. side `NavigationRail` `>= 600dp`), persistent top utility bar with tappable demo **Quick-Stats badges** + top-right **Settings gear** icon, dedicated Settings sub-menus (`Appearance`, `Data & Onboarding`, `Check for Updates`, `About`), Garmin Connect-inspired **More** directory tab (`Today` \| `Trends` \| `More` active in M1; `Coach` & `Challenges` reserved; middle slots designed to be customizable from `More`), chromeless `OnboardingRoute`, application-scoped `AppContainer` DI, and `:composeApp` polymorphic route/back-stack tests on Android & iOS CI. | `:composeApp`, `:core:designsystem`, `:androidApp` | [#23](https://github.com/jameslac/Health-is-Wealth/issues/23) |
| **3** *(Done)* | **Canonical Domain Models, Time/Provenance Contracts & Synthetic Demo Repo**: Implemented `CapturedTimeZone` & `WakeDateAttribution` (`kotlin.time.Instant` + `kotlinx-datetime` `0.9.1`), `DataProvenance` / `SourcePriorityPolicy` / `HealthDataDeduplicator`, `AthleteProfile` (Karvonen/%max HR zones, target sleep need, units, pinned top-bar quick-stat IDs & 1–3 customizable middle tab slots), Tier 1 raw biometrics (`DailyHeartRateSummary`, `HrvSummary`, `SleepSession`, `ActivityRecord`, `DailyVitals`), Tier 2 `VendorMetric` & 3-pillar `SynthesizedSummary` (`Recovery`, `Sleep`, `Load`), `Capability` / `HealthConnection` / `SyncResult`, reactive + `suspend` `HealthRepository`, `RollingBaselineCalculator` + `SynthesizedPillarCalculator` (`commonTest`), deterministic 30-day `FakeHealthRepository` across 5 switchable vendor profiles (`Garmin`, `Polar`, `Google Health`, `Apple Health` raw-only, and `Garmin + Apple Health` overlap) wired into `AppContainer`, Konsist (`1.0.0-beta.1`) boundary tests, and source/merged Android manifest + backup/extraction XML security tests in CI. | `:core:domain`, `:composeApp`, `:androidApp` | [#24](https://github.com/jameslac/Health-is-Wealth/issues/24) |
| **4** *(Done)* | **Visual Identity Craft, Today Dashboard Screen & `TODAY`-Anchored Quick-Stats Wiring**: Added user-selectable `TodayLayoutPreset` (`Chrono` default, `Editorial`, `Bento`) in `Settings → Appearance`, `GroupedInsetSection` surfaces across `More` & `Settings`, `HealthSegmentedControl` pill switchers, and radial/inline micro-visual primitives (`RadialPillarGauge`, `BaselineRangeTrack`, `TrailingSparkBars`, `ProportionalStageBar`, `CompactSparkline`, `ZeroCenteredDeltaBar`); built `:feature:dashboard` (`TodayRouteScreen`, `TodayViewModel`, factor/capability-driven `TodaySnapshotMapper` & `VendorSignalMapper`, date navigation, Hero synthesis, Vendor-Native Device Signals, Core & Secondary Vitals omitting absent sensors, Workouts with 5-zone HR micro-bars, Demo Feed sheet, and foldable `>= 600dp` 2-column layout); wired `PersistentQuickStatsTopBar` permanently to Today's (`latestDate`) values with a `TODAY` jump-back pill plus live `HealthRepository` drill-down resolution across `Trends`, `More`, `MetricDetail`, and `WorkoutDetail`. | `:feature:dashboard`, `:core:designsystem`, `:composeApp` | [#25](https://github.com/jameslac/Health-is-Wealth/issues/25) |
| **5** *(Done)* | **Shared Canvas Charts, Accessibility Semantics, Drill-Downs & Trends/Workouts Views**: Built `LineTrendChart` (shaded + dashed rolling baseline band, out-of-band diamond cues, missing-day gap breaks), 4-lane `SleepStageTimeline` hypnogram (`AW` / `RM` / `LT` / `DP` vertical lanes + hatched `Awake` cue), and `IntradayCurveChart` (Peak `▲` / Low `▼` markers + dashed/dotted reference lines) in `:core:designsystem` with explicit TalkBack/VoiceOver `Modifier.semantics` summaries and vertical-scroll-safe touch/drag inspection callouts; built date-anchored `MetricDetailRouteScreen` (`7D / 30D / 90D` switcher, baseline/prior-window comparison, companion sleep hypnogram & intraday curves, source-badged daily breakdown), `TrendsRouteScreen` multi-metric overview, `WorkoutLogRouteScreen` → `WorkoutDetailRouteScreen` (5-zone HR distribution, `.FIT`-style multi-stream curves, `DataProvenance`), and `VitalsCatalogRouteScreen` in `:feature:dashboard`; expanded app demo feed to 90 days (`FakeHealthRepository.EXTENDED_HISTORY_DAYS`) with ultradian sleep timelines and 24-point workout streams; added multiplatform `runComposeUiTest` semantics checks and a Konsist Canvas-semantics guard in CI. *(Physical Android & iOS device smoke checkpoint ahead of Milestone 2.)* | `:core:designsystem`, `:feature:dashboard`, `:core:domain`, `:composeApp` | [#26](https://github.com/jameslac/Health-is-Wealth/issues/26) |

---

### Milestone 2 — Local Persistence, Secure Key Storage, Backup & Connections UI

**Goal**: Replace demo-only state with encrypted credential storage, a local SQLite database, encrypted local backup/restore, and first-run onboarding. *(GitHub Issues will be opened when Milestone 2 starts.)*

- **Step 6 — Cross-Platform Secure Storage (`:core:security`)**
  - Define `SecretStore` (`get`, `put`, `delete`, `contains`) in `commonMain` with `expect`/`actual` implementations:
    - Android: Jetpack DataStore + Google Tink (`AndroidKeysetManager` / Android Keystore).
    - iOS: iOS Keychain (`Security.framework`, `kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly`).
  - Add Konsist rules blocking raw token storage in plain `SharedPreferences`/`NSUserDefaults` and preventing raw `android.util.Log` calls in `:core:security` and `:integrations:*`, plus `iosSimulatorArm64Test` execution in CI.
- **Step 7 — Local SQLite Database & Repositories (`:core:database`, `:core:data`)**
  - Configure **SQLDelight (`2.3.x`)** in `:core:database` (leveraging Android `minSdk = 31` native SQLite `3.32.2+` `UPSERT` and window functions).
  - Define `.sq` tables for Tier 1 daily/session/sample biometrics (with `Instant`, UTC offset/timezone, wake-date `LocalDate`, `sourceId`, and external record IDs), Tier 2 unmodified `VendorMetric` rows, raw vendor payload snapshots (enabling retroactive score recalculation without re-syncing), local `AthleteProfile`, source-priority rules, and user UI layout preferences (`TodayLayoutPreset`, pinned top-bar quick stats & customizable tab-bar destinations), sync watermarks/checkpoints per connection, and AI chat history.
  - Implement `LocalHealthRepository` in `:core:data` with deterministic multi-source deduplication/priority resolution, keeping **Demo Data Mode** strictly isolated from real local tables.
  - Add `verifySqlDelightMigration` and JVM/iOS SQLite migration tests in CI.
- **Step 8 — Onboarding, Connections, Athlete Profile, Tab/Quick-Stat Customization & Encrypted Backup (`:feature:connections`, `:core:data`)**
  - First-run **Onboarding flow**: choose *"Connect a Wearable"* vs. *"Explore Demo Data"*, configure preferred units and optional `AthleteProfile` targets (max/resting HR or HR zones, sleep need), and surface a clear local-only / no-cloud-backup notice.
  - **Customizable Tab Bar & Pinned Top-Bar Quick Stats**: Let users edit the 1–3 middle primary tab slots between `Today` and `More` (promoting any menu option from the `More` catalog—such as `Workout Log`, `Trends`, `Sleep`, `Coach`, or `Challenges`—into the primary bar/rail) and pick/reorder which Tier 1 / Tier 2 quick-stat badges persist in the top utility bar.
  - Provider catalog displaying capabilities, connection status, last sync timestamp, and manual **Sync Now** / **Backfill History** actions.
  - Masked credential entry saved directly to `SecretStore`, key-expiration reminder badges, single-key-per-account guidance for Garmin Personal API, and disconnect + wipe-credentials actions.
  - **Data Portability & Reset**: Passphrase-encrypted **Export / Restore Local Backup** archive (via OS file picker / Share Sheet, covering SQLite history, AI threads, and optional challenge signing identity) plus one-tap **Wipe All Local Health Data & Keys** in Settings sub-menus alongside Demo Data Mode, Units, Appearance, About, and Check for Updates.

---

### Milestone 3 — Live Wearable Integrations & Sync Pipeline

**Goal**: Pull real personal health data onto devices and validate multi-vendor normalization and deduplication. *(GitHub Issues will be opened when Milestone 3 starts.)*

- **Step 9 — Shared Networking & Resumable Sync Coordinator (`:core:network`, `:core:data`)**
  - Configure Ktor Multiplatform (`OkHttp` on Android, `Darwin` on iOS) in `:core:network` with `kotlinx.serialization`, structured error mapping, and `429` `Retry-After` / exponential backoff.
  - Implement an idempotent `SyncCoordinator` in `:core:data` supporting **foreground staleness sync + manual pull-to-refresh**, **chunked & checkpointed 30–90 day historical backfills** (resumable across rate limits or offline interruptions), and raw snapshot + normalized Tier 1/Tier 2 upserts.
  - Add Konsist integration-boundary checks (`:integrations:*` decoupled from `:feature:*` and each other; every integration implements `HealthConnection`) and dependency-guard/supply-chain checks in CI.
- **Step 10 — Integration #1: Garmin Personal API (`:integrations:garmin`)**
  - Implement `GarminPersonalApiClient` against the official pull-only **Garmin Connect Personal API**:
    - Store Personal API key in `SecretStore` with expiration tracking (30 / 90 / 180 / 365 days) and **cache exchanged 24-hour JWT bearer tokens** in `SecretStore` (reusing while `> 1h` remains before JWT `exp`; force-refreshing once on `401` to avoid Obtain Token rate-limit blocks).
    - Sync Health JSON (HRV, Sleep, Body Battery, Stress, RHR, Respiration, SpO2, VO2max, Fitness Age, HR Zones) and Activity JSON summaries/laps/time-series.
    - Implement multiplatform `.ZIP` extraction (e.g., Okio) + a pure-Kotlin **`.FIT` binary stream parser** in `commonMain` for `GET /download-service/files/activity/{id}` (since Garmin's official FIT SDK is JVM-only).
    - *Deferred extensions*: `GarminUnofficialAdapter` (for metrics absent from Personal API like `Training Readiness`) and optional body-composition / hydration / Women's Health endpoints remain opt-in follow-ups after core sync is verified on device.
  - Add strictly synthetic JSON and `.FIT`/`.ZIP` test fixtures in `commonTest` (never real personal exports) and run `iosSimulatorArm64Test` in CI.
- **Step 11 — Next Wearable Integration & Multi-Source Deduplication Validation (TBD)**
  - Select the next connection after Garmin is live on physical devices:
    - **Apple HealthKit (`:integrations:apple-health`)**: `iosMain` foreground reads (verified supported on free `$0` Personal Team builds).
    - **Polar AccessLink v3 (`:integrations:polar`)**: `commonMain` OAuth2 + HTTPS sync for HR, Sleep, Nightly Recharge / ANS Charge, and Exercises.
    - **Android Health Connect (`:integrations:health-connect`)**: `androidMain` bridge including sideloaded-APK requirements (privacy-rationale `intent-filter`, synchronous UI-gesture permission launching for Android 14+ BAL compliance, and `ACTION_HEALTH_CONNECT_SETTINGS` fallback).
  - Validate real multi-source deduplication and source-priority rules (e.g., preventing double-counted workouts/steps when Garmin Connect also writes to Apple Health or Health Connect).

---

### Milestone 4 — Local-First Conversational AI Coach

**Goal**: Google Health-inspired daily briefings and Q&A grounded in local multi-day SQLite history. *(GitHub Issues will be opened when Milestone 4 starts.)*

- **Step 12 — AI Coach (`:feature:ai-coach`)**
  - `HealthContextAssembler`: queries local SQLite for a token-budgeted 7–30 day structured snapshot (Tier 1 biometrics + rolling baselines + Tier 2 native & synthesized signals + recent workouts).
  - Privacy transparency control: **"Preview Context Sent to AI"** sheet with toggleable metric categories and exact payload token/size preview before anything leaves the device.
  - `GeminiAiInsightProvider`: BYOK Gemini API client using the encrypted key in `SecretStore` behind an `AiInsightProvider` interface, with **streaming & cancellation support**, **model-tier selection** (e.g., Flash for fast daily briefings vs. Pro for deep multi-week Q&A), and **wellness-coaching vs. medical-diagnosis guardrails** (leaving room for on-device Gemini Nano / Apple Foundation Models later).
  - Coach UI with Daily Briefing card, quick-ask prompts, and locally persisted chat threads.
  - Add Konsist privacy/boundary guards for `:feature:ai-coach` (AI calls only receive `HealthContextAssembler` snapshots; API keys strictly via `SecretStore`) and `iosSimulatorArm64Test` in CI.

---

### Milestone 5 — Friend Challenges & Visual Leaderboards

**Goal**: Enable private friend-group challenges with visual leaderboards and shareable progress cards while keeping raw health records 100% local. *(GitHub Issues will be opened when Milestone 5 starts.)*

- **Step 13 — Challenge Domain Contracts, Local Persistence & Visual Leaderboard UI (`:core:domain`, `:core:database`, `:core:data`, `:feature:challenges`)**
  - Define `Challenge`, `ChallengeMetric` (Tier 1 universal metrics + personal-baseline-normalized goals), `ChallengeMember`, `ChallengeScoreEntry`, and `ChallengeTransport` in `:core:domain`.
  - Add SQLDelight `.sq`/`.sqm` tables for local challenge definitions, cached leaderboard standings, and sync watermarks, plus a `FakeChallengeTransport` for Demo Data Mode.
  - Build challenge creation, active challenge detail, **visual leaderboard**, and exportable **Share Progress Card** UIs (for iMessage/WhatsApp/Discord group chats) with full screen-reader semantics.
  - Add Konsist guards preventing `:feature:challenges` from transmitting raw biometric models or wearable credentials and enforcing `SecretStore` for hub URLs/device keys.
- **Step 14 — Self-Hostable Cloudflare Workers + D1 Challenge Hub (`backend/challenge-hub/`)**
  - Implement a lightweight TypeScript Cloudflare Worker + D1 SQLite schema & migrations supporting rooms, invite codes, device-keypair-signed score upserts, leaderboard reads, **room expiration / D1 TTL cleanup**, **member leave & room deletion endpoints**, basic rate limiting, and optional E2EE opaque payload storage.
  - Add a contributor/friend self-hosting setup guide (`wrangler` deploy + D1 creation + zero-secret template config).
  - Add a path-scoped GitHub Actions workflow (`backend/challenge-hub/**`) running TypeScript typecheck, lint, and Worker/D1 unit tests.
- **Step 15 — Live Hub Sync, Invites, Key Recovery & Privacy Controls (`:feature:challenges`, `:core:security`)**
  - Implement `CloudflareHubChallengeTransport` using `commonMain` Ktor HTTPS and store the device signing keypair, hub URL, and challenge E2EE keys in `SecretStore` (included in Step 8's optional passphrase-encrypted local backup so phone upgrades don't orphan active challenge memberships).
  - Add QR code / invite-link join flow, member leave / room delete actions, pull-on-open foreground sync, optional local reminder notifications, and a **"Preview Data Shared in Challenge"** confirmation sheet showing exactly what leaves the device.

---

## 4. CI Checks by Milestone (`AGENTS.md` Rule 9)

*Cross-cutting rule*: Whenever a new KMP module lands (`:core:*`, `:integrations:*`, `:feature:*`), wire **both** its JVM/Android unit test task and its `:iosSimulatorArm64Test` task into [`.github/workflows/android-ci.yml`](../.github/workflows/android-ci.yml).

| Step | New CI Check / Validator | Workflow / Location |
| --- | --- | --- |
| **1** *(Active)* | SHA-256-verified `io.nlopez.compose.rules` (`0.7.0`) plugin JAR (`--plugins`) on `detekt-cli` (`2.0.0-alpha.8`) + WCAG AA token contrast tests | `.github/workflows/kotlin-quality.yml`, `config/detekt/detekt.yml`, `.github/workflows/android-ci.yml` |
| **2** *(Active)* | Polymorphic `NavKey` route serialization round-trip (`AppRoutesSerializersModule`) + multi-backstack / onboarding unit tests on Android host & iOS Simulator (`:composeApp:testAndroidHostTest`, `:composeApp:iosSimulatorArm64Test`) | `.github/workflows/android-ci.yml`, `composeApp/src/commonTest/` |
| **3** *(Active)* | **Konsist** (`1.0.0-beta.1`) architecture tests (`:core:domain` platform/UI purity, deterministic demo hygiene, `:core:designsystem` / `:feature:*` / `:integrations:*` module isolation) + source & merged Android manifest / backup XML security assertions (`allowBackup="false"`, `usesCleartextTraffic="false"`, `dataExtractionRules`, `backup_rules`, non-exported `ContentProvider`s, zero release `<queries>`, debug-only restricted `<queries>`) | `.github/workflows/android-ci.yml`, `core/domain/src/jvmTest/`, `androidApp/src/test/` |
| **4** *(Active)* | **`:feature:dashboard` KMP & Konsist Isolation Checks**: `:feature:dashboard:testAndroidHostTest` + `:feature:dashboard:iosSimulatorArm64Test` + expanded **Konsist** `:feature:*` boundary guard (blocking `:composeApp` shell imports and `:core:domain.demo` fake coupling inside production feature code) | `.github/workflows/android-ci.yml`, `core/domain/src/jvmTest/`, `feature/dashboard/src/commonTest/` |
| **5** *(Active)* | **Multiplatform Compose Chart Semantics & Konsist Canvas-Accessibility Guard**: Multiplatform `runComposeUiTest` (`compose-ui-test` `1.13.0` + `Robolectric` `4.18.1` on `:testAndroidHostTest` and Skia on `:iosSimulatorArm64Test`) asserting TalkBack/VoiceOver `contentDescription` / `stateDescription` summaries and touch-scrubbing interactions across `:core:designsystem` Canvas charts and `:feature:dashboard` drill-downs + **Konsist** `:core:designsystem` rule enforcing explicit accessibility `semantics` on every custom `Canvas` file (binary PNG screenshot goldens intentionally omitted to prevent repo bloat and cross-OS font drift) | `.github/workflows/android-ci.yml`, `core/designsystem/src/commonTest/`, `feature/dashboard/src/commonTest/`, `core/domain/src/jvmTest/` |
| **6** | **Konsist** secret-storage & logging guards (no plain-prefs secrets, no raw `android.util.Log` in `:core:security` or `:integrations:*`) | `.github/workflows/android-ci.yml` |
| **7** | **`verifySqlDelightMigration`** + JVM/iOS SQLite migration tests on tracked `.sq`/`.sqm` files | `.github/workflows/android-ci.yml` |
| **9 / 10** | **Konsist** wearable integration guards (`:integrations:*` decoupled from `:feature:*` and each other; every integration implements `HealthConnection`) + dependency-guard / supply-chain verification | `.github/workflows/android-ci.yml` |
| **12** | **Konsist** AI privacy & boundary guards (`:feature:ai-coach` sends only `HealthContextAssembler` snapshots; AI keys strictly in `SecretStore`) | `.github/workflows/android-ci.yml` |
| **13** | **Konsist** privacy & boundary guards for `:feature:challenges` (allowlisted score payloads only, hub/device keys strictly in `SecretStore`) | `.github/workflows/android-ci.yml` |
| **14** | Path-scoped Cloudflare Worker typecheck, lint, and D1 migration/unit tests for `backend/challenge-hub/` | `.github/workflows/challenge-hub-ci.yml` *(planned)* |

*Note: Cloudflare Wrangler secret-file guards (`.dev.vars*`, `wrangler.local.*`, `.wrangler/`) are already active in [`.github/scripts/check-sensitive-files.sh`](../.github/scripts/check-sensitive-files.sh).*
