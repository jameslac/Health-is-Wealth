# Health-is-Wealth System Architecture

This document outlines the architectural design and module plan for **Health-is-Wealth**.

---

## 1. High-Level System Overview

**Health-is-Wealth** uses a **Local-First, Bring-Your-Own-Key (BYOK)** architecture on Android. There is no centralized cloud backend storing user credentials or personal health records.

```mermaid
flowchart TD
    subgraph External["External Sources (Pull / Local)"]
        GP["Garmin Personal API\n(Official JSON & .FIT)"]
        GU["Garmin Unofficial API\n(Fallback Adapter)"]
        FB["Fitbit / Health Connect\n(Future Connections)"]
        AI_API["Gemini API / On-Device AI"]
    end

    subgraph Connections["Integration Layer (:integrations:*)"]
        HC["HealthConnection Interface\n(Capability-Based Contract)"]
    end

    subgraph Core["Core Layer (:core:*)"]
        DOM["Canonical Domain Models\nTier 1: Raw Biometrics\nTier 2: Native & Synthesized Signals"]
        ENG["Interpretation & Scoring Engine"]
        DB[("Local SQLite (Room)\n& Encrypted Keystore")]
    end

    subgraph Features["Presentation Layer (:feature:*)"]
        UI["Adaptive Dashboard UI\n(Jetpack Compose)"]
        COACH["Conversational AI Coach"]
        SETTINGS["Connections & Key Manager"]
    end

    GP --> HC
    GU --> HC
    FB --> HC
    HC --> DOM
    DOM --> ENG
    ENG --> DB
    DB --> UI
    DB --> COACH
    COACH <--> AI_API
    SETTINGS --> DB
```

---

## 2. Module Structure Plan

The project is organized into clean, decoupled modules so contributors can work on an integration or a UI feature independently:

```text
Health-is-Wealth/
├── app/                          # [Initialized] Android application entrypoint, Compose shell, DI wiring
├── core/
│   ├── domain/                   # [Initialized] Pure Kotlin: Canonical models, build metadata, HealthConnection interfaces, scoring logic
│   ├── database/                 # [Planned] Room SQLite database entities, DAOs, local data repositories
│   ├── security/                 # [Planned] Android Keystore wrapper for Personal API keys & AI tokens
│   └── designsystem/             # [Planned] Reusable Jetpack Compose theme, typography, rings, charts, cards
├── integrations/                 # [Planned]
│   ├── garmin/                   # Primary: Official Garmin Personal API (JSON + .FIT parser)
│   │                             # Secondary: Optional Unofficial Garmin Connect adapter
│   ├── fitbit/                   # Fitbit Web API integration (for Fitbit users)
│   └── health-connect/           # Android Health Connect integration (for Google Health / OS sync)
└── feature/                      # [Planned]
    ├── dashboard/                # Daily overview, customizable metric pillars, trend charts
    ├── ai-coach/                 # Google Health-inspired conversational insights & daily briefings
    └── connections/              # UI for managing wearable connections, API keys, and sync status
```

### Build, CI & Distribution

- **Build Stack**: Gradle `8.13` (Kotlin DSL + Version Catalog in `gradle/libs.versions.toml`), AGP `8.13.0`, Kotlin `2.2.10`, Jetpack Compose BOM `2025.12.00`, `minSdk = 26`, `compileSdk = 36`, `targetSdk = 36`, JVM 17.
- **PR Verification ([`.github/workflows/android-ci.yml`](../.github/workflows/android-ci.yml))**: Runs `:core:domain:test`, `:app:testDebugUnitTest`, `:app:lintDebug`, `:app:assembleDebug`, and unsigned R8 `:app:assembleRelease` on every PR targeting `main` without requiring signing secrets.
- **Signed Releases ([`.github/workflows/release.yml`](../.github/workflows/release.yml))**: Triggered on `vX.Y.Z` tags or manual `workflow_dispatch`, signs both APK (for GitHub Releases + Obtainium) and AAB (for optional Play Store Internal Testing) using repository secrets. See [`docs/DISTRIBUTION.md`](DISTRIBUTION.md).

---

## 3. Solving the "Different Wearables, Different Metrics" Problem

A core architectural challenge is that Garmin, Fitbit, and Whoop conceptualize health metrics differently:
- **Garmin** has *Body Battery* (a continuous 0–100 energy curve that drains and recharges all day), *Stress* (0–100 continuous), and *Training Readiness*.
- **Fitbit** has a single morning *Daily Readiness Score* and *Sleep Score*.
- **Whoop** organizes everything into three daily buckets: *Recovery %*, *Day Strain (0–21)*, and *Sleep Performance*.

If we hardcode our app strictly around one vendor's model, other wearables feel broken—or we throw away Garmin's best features (like real-time Body Battery drain).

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
    val id: String                      // e.g., "garmin_personal", "fitbit", "health_connect"
    val displayName: String
    val capabilities: Set<Capability>   // Declares which Tier 1 & Tier 2 data types this source provides

    suspend fun verifyCredentials(): ConnectionStatus
    suspend fun syncDateRange(startDate: LocalDate, endDate: LocalDate): SyncResult
}
```

### Garmin Dual-Source Strategy (`:integrations:garmin`)
1. **Primary (`GarminPersonalApiClient`)**:
   - Uses the user's official Garmin Connect Personal API Key.
   - Pulls Activity Data (JSON & raw `.FIT` files), Health Data (JSON), and Women's Health Data (JSON).
2. **Secondary Fallback (`GarminUnofficialAdapter`)**:
   - Optional adapter implementing the same internal data-fetcher interface.
   - Only invoked if the user enables it for a specific metric not yet exposed by the Personal API.

---

## 5. AI Coach Architecture (`:feature:ai-coach`)

To deliver Google Health-style conversational interactions while keeping data private:
1. **Context Builder (`HealthContextAssembler`)**:
   - Queries local SQLite for relevant summaries (e.g., last 7 days of sleep, HRV trends, Body Battery / readiness, recent `.FIT` workout summaries).
   - Packages a compact, structured JSON/Markdown context snapshot.
2. **AI Provider Interface (`AiInsightProvider`)**:
   - **Cloud BYOK**: Calls the Gemini API directly from the device using the user's encrypted API key.
   - **On-Device (Optional Future)**: Can route simple daily summaries to on-device Gemini Nano via AICore on supported Android devices.
