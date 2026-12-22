# Health-is-Wealth Roadmap

This document is the living master roadmap for **Health-is-Wealth**. It captures the build strategy, locked-in technical decisions, ordered execution plan, and CI checks scheduled for each milestone. See [`docs/ARCHITECTURE.md`](ARCHITECTURE.md) for system design and module contracts.

---

## 1. Build Strategy: Clickable Shell + Demo Data First

Instead of building database tables and wearable API clients in isolation before having screens, implementation proceeds in five incremental milestones:

1. **Design system, navigation shell, and canonical domain contracts first**, backed by a deterministic **Synthetic Demo Data** repository (`FakeHealthRepository`). Both Android and iOS builds stay installable and navigable on physical phones right away, and UI work and wearable integrations decouple cleanly behind `:core:domain`.
2. **Local encrypted credential storage and SQLite persistence next**, keeping Demo Data Mode strictly separate from real local tables.
3. **Live wearable integration end-to-end**, starting with **Garmin Connect Personal API** before picking the next provider.
4. **Conversational AI Coach**, once real multi-day local history exists in SQLite to ground and tune prompts against.
5. **Friend challenges and visual leaderboards**, keeping all raw biometrics local while syncing opt-in challenge scores through a pluggable `ChallengeTransport` backed by a self-hostable Cloudflare Workers + D1 hub.

### Hybrid Tracking Workflow

- **This file (`docs/ROADMAP.md`)** holds the full ordered plan across all milestones.
- **GitHub Milestones & Issues** track concrete PR-sized work items for the **active milestone only**, keeping the issue tracker focused and free of stale future specs.

---

## 2. Key Architectural Decisions

- **Persistence (`:core:database`)**: **SQLDelight (`2.3.x`)**
  - SQL-first `.sq` files fit rolling-baseline, multi-table time-series, and AI-context snapshot queries cleanly with type-safe generated Kotlin APIs.
  - Zero KSP setup or per-target annotation processor overhead, mature iOS `NativeSqliteDriver`, and built-in `verifySqlDelightMigration` Gradle validation in CI.
  - **Android SQLite version note**: `androidApp/build.gradle.kts` and `composeApp/build.gradle.kts` currently set `minSdk = 26`, which ships Android SQLite 3.19 (lacking `UPSERT` / `ON CONFLICT DO UPDATE` from 3.24 and window functions from 3.25). When Step 7 (`:core:database`) lands, either raise `minSdk` to **30+** (Android 11+) or supply a bundled Android SQLite driver so modern SQLite features behave consistently across all supported devices.
- **Navigation (`:composeApp`)**: **Navigation 3 for Compose Multiplatform** (`org.jetbrains.androidx.navigation3:navigation3-ui`)
  - Uses user-owned `SnapshotStateList` back stacks and type-safe `@Serializable NavKey` routes with polymorphic `SavedStateConfiguration` / `SerializersModule` registration (`subclassesOfSealed<...>()`) for iOS compatibility.
  - Exact top-level tabs and screen hierarchy will be decided piece-by-piece when starting Step 2.
- **Secure Storage (`:core:security`)**: `expect`/`actual` `SecretStore`
  - **Android**: **Jetpack DataStore + Google Tink** (`AndroidKeysetManager` backed by Android Keystore), avoiding the deprecated `androidx.security:security-crypto` (`EncryptedSharedPreferences`) library.
  - **iOS**: **iOS Keychain** (`Security.framework`, `kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly`).
- **Wearable Integration Order**:
  - **Integration #1**: **Garmin Connect Personal API** (pull-only REST API: user's Personal API key exchanged for 24-hour access tokens, key-expiry reminders, Health JSON + Activity JSON / `.FIT` sync).
  - **Next Integration(s)**: Selected after Garmin is live and verified (candidates: Apple HealthKit, Polar AccessLink v3, Fitbit, Android Health Connect).
- **Friend Challenges Sync (`:feature:challenges`, `backend/challenge-hub/`)**:
  - Optional, self-hostable **Cloudflare Workers + D1** relay on the `$0` free tier (no inactivity pausing) accessed over `commonMain` Ktor HTTPS behind a pluggable `ChallengeTransport` interface in `:core:domain`.
  - Designed for trusted friend groups with **visual leaderboards** and exportable **progress share cards** for group chats.
  - Raw biometrics and wearable keys stay strictly on-device; only opt-in Tier 1 / personal-baseline-normalized challenge scores (optionally client-side E2EE) are synced via pull-on-open + local notifications (free iOS Personal Team compatible), using a device keypair stored in `SecretStore`.

---

## 3. Execution Order

### Milestone 1 — App Shell, Layout, Navigation & Demo-Driven UI *(Active)*

**Goal**: Ship a navigable Android + iOS app rendering core screens end-to-end on realistic synthetic data.
**GitHub Milestone**: [Milestone 1: App Shell, Navigation & Demo-Driven UI](https://github.com/jameslac/Health-is-Wealth/milestone/1)

| Step | Work Item | Module(s) | Tracking Issue |
| --- | --- | --- | --- |
| **0** | Fix `deploy-ios.sh` target-device destination so automatic code signing works for free Personal Teams (and keep toolchain docs aligned with `gradle/libs.versions.toml` / `gradle-wrapper.properties`). | `iosApp/scripts/`, `docs/` | [#17](https://github.com/jameslac/Health-is-Wealth/issues/17) |
| **1** | **Design System Foundation**: Extract/expand `Theme.kt`, add light/dark semantic health tokens (Recovery, Load/Strain, Sleep stages, HRV/Vitals), tabular numeral typography (`tnum`), and base card/state primitives (`HealthMetricCard`, `SectionHeader`, `StatusBadge`, `LoadingSkeleton`, `EmptyState`, `ErrorBanner`). Add Compose detekt rules in CI. | `:core:designsystem` | [#22](https://github.com/jameslac/Health-is-Wealth/issues/22) |
| **2** | **Navigation 3 Shell & Settings Updater Migration**: Decide top-level tab/screen layout piece-by-piece first (accounting for a planned **Challenges** destination without implementing it in Milestone 1), then wire Navigation 3 (`navigation3-ui` + `kotlinx-serialization` + multiplatform ViewModel), per-tab back stacks, lightweight `AppContainer` DI graph, and migrate Build Metadata + Android **Check for Updates** into Settings / App Info. | `:composeApp` | [#23](https://github.com/jameslac/Health-is-Wealth/issues/23) |
| **3** | **Canonical Domain Models & Synthetic Demo Repo**: Implement Tier 1 raw biometrics, Tier 2 `VendorMetric` / `SynthesizedSummary`, `Capability` / `HealthConnection` / `SyncResult`, `HealthRepository`, baseline synthesized pillar calculators + `commonTest` unit tests, and deterministic 30-day `FakeHealthRepository` with switchable vendor profiles. Add Konsist boundary tests in CI. | `:core:domain` | [#24](https://github.com/jameslac/Health-is-Wealth/issues/24) |
| **4** | **Today Dashboard Screen**: Date selector + sync status header, Hero Daily Synthesis pillars, capability-driven Vendor-Native Signal card, Key Vitals grid (Sleep, HRV vs. baseline, RHR, Steps/Active kcal), and Today's Workouts list wired to `FakeHealthRepository`. | `:feature:dashboard` | [#25](https://github.com/jameslac/Health-is-Wealth/issues/25) |
| **5** | **Shared Canvas Charts, Drill-Downs & Trends/Workouts Views**: `LineTrendChart` (with baseline band), `SleepStageTimeline`, and `IntradayCurveChart` in `:core:designsystem`; Metric Detail screen (7d/30d/90d switcher + raw breakdown); Trends overview and Workout Log → Workout Detail views. Verify on Android and iOS devices before Milestone 2. | `:core:designsystem`, `:feature:dashboard` | [#26](https://github.com/jameslac/Health-is-Wealth/issues/26) |

---

### Milestone 2 — Local Persistence, Secure Key Storage & Connections UI

**Goal**: Replace demo-only state with encrypted credential storage and a local SQLite database. *(GitHub Issues will be opened when Milestone 2 starts.)*

- **Step 6 — Cross-Platform Secure Storage (`:core:security`)**
  - Define `SecretStore` (`get`, `put`, `delete`, `contains`) in `commonMain` with `expect`/`actual` implementations:
    - Android: Jetpack DataStore + Google Tink (`AndroidKeysetManager` / Android Keystore).
    - iOS: iOS Keychain (`Security.framework`, `kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly`).
  - Add Konsist rules blocking raw token storage in plain `SharedPreferences`/`NSUserDefaults` and preventing raw `android.util.Log` calls in `:core:security` and `:integrations:*`.
- **Step 7 — Local SQLite Database & Repositories (`:core:database`)**
  - Configure **SQLDelight (`2.3.x`)** and decide `minSdk = 30+` vs. bundled Android SQLite driver for consistent `UPSERT` and window-function support.
  - Define `.sq` tables for Tier 1 daily/session/sample biometrics, Tier 2 unmodified `VendorMetric` rows, raw vendor payload snapshots (enabling retroactive score recalculation without re-syncing), sync state/watermarks per connection, and AI chat history.
  - Implement `LocalHealthRepository` and keep **Demo Data Mode** as an explicit switch in Settings so synthetic data never mixes into real local tables.
  - Add `verifySqlDelightMigration` and JVM/iOS SQLite migration tests in CI.
- **Step 8 — Connections & Settings Feature (`:feature:connections`)**
  - Provider catalog displaying capabilities, connection status, last sync timestamp, and manual **Sync Now** / **Backfill History** actions.
  - Masked credential entry saved directly to `SecretStore`, key-expiration reminder badges, and clear disconnect + wipe-credentials actions.
  - Consolidate Settings controls: **Demo Data Mode**, **Units** (metric/imperial), **Theme**, and **App Info & Check for Updates**.

---

### Milestone 3 — Live Wearable Integrations & Sync Pipeline

**Goal**: Pull real personal health data onto devices and validate multi-vendor normalization. *(GitHub Issues will be opened when Milestone 3 starts.)*

- **Step 9 — Shared Networking & Sync Coordinator (`:core:network` / `:core:data`)**
  - Configure Ktor Multiplatform (`OkHttp` on Android, `Darwin` on iOS) with `kotlinx.serialization`, structured error mapping, `429` rate-limit backoff, and an idempotent `SyncCoordinator` upserting `HealthConnection` results into `:core:database`.
- **Step 10 — Integration #1: Garmin Personal API (`:integrations:garmin`)**
  - Implement `GarminPersonalApiClient` against the official pull-only **Garmin Connect Personal API**:
    - Store Personal API key in `SecretStore` with expiration tracking (keys last 30–365 days).
    - Exchange the key via the Obtain Token endpoint for 24-hour access tokens on demand.
    - Sync Health JSON (HRV, Sleep, Body Battery, Stress, RHR, Respiration, SpO2) and Activity JSON + `.FIT` streams (reading documented JSON summaries alongside `.FIT` files).
  - Add strictly synthetic JSON/FIT test fixtures in `commonTest` (never real personal exports).
- **Step 11 — Next Wearable Integration (TBD)**
  - Select the next connection after Garmin is live and tested on device (e.g., Apple HealthKit in `:integrations:apple-health` for iOS foreground reads, or Polar AccessLink v3 in `:integrations:polar`).
  - Adding a second real source validates conflict/priority rules when multiple providers report overlapping metrics.

---

### Milestone 4 — Local-First Conversational AI Coach

**Goal**: Google Health-inspired daily briefings and Q&A grounded in local multi-day SQLite history. *(GitHub Issues will be opened when Milestone 4 starts.)*

- **Step 12 — AI Coach (`:feature:ai-coach`)**
  - `HealthContextAssembler`: queries local SQLite for a compact 7–30 day structured snapshot (Tier 1 biometrics + baselines + Tier 2 native & synthesized signals + recent workouts).
  - Privacy transparency control: **"Preview Context Sent to AI"** sheet with toggleable metric categories so the user sees exactly what leaves the device.
  - `GeminiAiInsightProvider`: BYOK Gemini API client using the encrypted key in `SecretStore` behind an `AiInsightProvider` interface (leaving room for on-device Gemini Nano / Apple Foundation Models later).
  - Coach UI with Daily Briefing card, quick-ask prompts, and locally persisted chat threads.

---

### Milestone 5 — Friend Challenges & Visual Leaderboards

**Goal**: Enable private friend-group challenges with visual leaderboards and shareable progress cards while keeping raw health records 100% local. *(GitHub Issues will be opened when Milestone 5 starts.)*

- **Step 13 — Challenge Domain Contracts, Local Persistence & Visual Leaderboard UI (`:core:domain`, `:core:database`, `:feature:challenges`)**
  - Define `Challenge`, `ChallengeMetric` (Tier 1 universal metrics + personal-baseline-normalized goals), `ChallengeMember`, `ChallengeScoreEntry`, and `ChallengeTransport` in `:core:domain`.
  - Add SQLDelight `.sq`/`.sqm` tables for local challenge definitions, cached leaderboard standings, and sync watermarks, plus a `FakeChallengeTransport` for Demo Data Mode.
  - Build challenge creation, active challenge detail, **visual leaderboard**, and exportable **Share Progress Card** UIs (for iMessage/WhatsApp/Discord group chats).
  - Add Konsist guards preventing `:feature:challenges` from transmitting raw biometric models or wearable credentials and enforcing `SecretStore` for hub URLs/device keys.
- **Step 14 — Self-Hostable Cloudflare Workers + D1 Challenge Hub (`backend/challenge-hub/`)**
  - Implement a lightweight TypeScript Cloudflare Worker + D1 SQLite schema & migrations supporting rooms, invite codes, device-keypair-signed score upserts, leaderboard reads, basic rate limiting, and optional E2EE opaque payload storage.
  - Add a contributor/friend self-hosting setup guide (`wrangler` deploy + D1 creation + zero-secret template config).
  - Add a path-scoped GitHub Actions workflow (`backend/challenge-hub/**`) running TypeScript typecheck, lint, and Worker/D1 unit tests.
- **Step 15 — Live Hub Sync, Invites & Privacy Controls (`:feature:challenges`, `:core:security`)**
  - Implement `CloudflareHubChallengeTransport` using `commonMain` Ktor HTTPS and store the device signing keypair, hub URL, and challenge keys in `SecretStore`.
  - Add QR code / invite-link join flow, pull-on-open foreground sync, optional local reminder notifications, and a **"Preview Data Shared in Challenge"** confirmation sheet showing exactly what leaves the device.

---

## 4. CI Checks by Milestone (`AGENTS.md` Rule 9)

| Step | New CI Check / Validator | Workflow / Location |
| --- | --- | --- |
| **1** | `io.nlopez.compose.rules` detekt ruleset for Compose best practices | `.github/workflows/kotlin-quality.yml`, `config/detekt/detekt.yml` |
| **3** | **Konsist** architecture tests (`:core:domain` platform/UI purity, module isolation) | `.github/workflows/android-ci.yml` |
| **6** | **Konsist** secret-storage & logging guards (no plain-prefs secrets, no raw `android.util.Log` in sensitive modules) | `.github/workflows/android-ci.yml` |
| **7** | **`verifySqlDelightMigration`** + JVM/iOS SQLite migration tests on tracked `.sq`/`.sqm` files | `.github/workflows/android-ci.yml` |
| **13** | **Konsist** privacy & boundary guards for `:feature:challenges` (allowlisted score payloads only, hub/device keys strictly in `SecretStore`) | `.github/workflows/android-ci.yml` |
| **14** | Path-scoped Cloudflare Worker typecheck, lint, and D1 migration/unit tests for `backend/challenge-hub/` | `.github/workflows/challenge-hub-ci.yml` *(planned)* |

*Note: Cloudflare Wrangler secret-file guards (`.dev.vars*`, `wrangler.local.*`, `.wrangler/`) are already active in [`.github/scripts/check-sensitive-files.sh`](../.github/scripts/check-sensitive-files.sh).*
