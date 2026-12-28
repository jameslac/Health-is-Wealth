# AGENTS.md — Health-is-Wealth Engineering & Agent Guidelines

This document defines the architectural principles, codebase structure, and collaboration rules for AI agents and human contributors working on **Health-is-Wealth**.

---

## 1. Project Vision

**Health-is-Wealth** is a local-first, privacy-centric mobile health & performance application (Android & iOS) that combines:
- **Rich, pluggable wearable integrations** (starting with Garmin via the official Garmin Connect Personal API, Polar via the official AccessLink API, Apple Health via HealthKit, and extensible to Fitbit / Android Health Connect).
- **Actionable visual design & daily synthesis** inspired by the best elements of modern fitness platforms (Whoop, Garmin, Polar, Fitbit) without being locked into any single vendor's rigid terminology.
- **Conversational AI coaching & insights** inspired by Google Health, powered by the user's own AI keys (BYOK) or on-device models over their local health database.
- **Optional privacy-preserving Friend Challenges & visual leaderboards**, keeping raw biometrics 100% on-device while syncing minimal opt-in (or E2EE) challenge progress through a self-hostable Bring-Your-Own-Hub relay.

---

## 2. Working Collaboration Rules (For AI Agents)

1. **Question Assumptions & Push Back Constructively**:
   - Do not blindly agree with architectural or product prompts if there is a cleaner, safer, or more maintainable alternative.
   - Surface tradeoffs clearly (security, API limits, data normalization challenges, UI complexity).
2. **Double-Check Research & Verify Current Information**:
   - Never rely solely on memory or outdated assumptions when stating platform limitations, OS entitlements, SDK capabilities, or third-party API rules.
   - Always verify against current official documentation and up-to-date sources before making architectural claims, and use verified findings to challenge what we are building.
3. **Keep Roadmap, Tracked Issues & Documentation Current**:
   - Always evaluate and update [`docs/ROADMAP.md`](docs/ROADMAP.md), [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md), and affected companion docs ([`README.md`](README.md), [`docs/DISTRIBUTION.md`](docs/DISTRIBUTION.md), [`docs/IOS_SETUP.md`](docs/IOS_SETUP.md), [`SECURITY.md`](SECURITY.md), [`CONTRIBUTING.md`](CONTRIBUTING.md)) alongside any code, module, build/CI, security, architectural, or GitHub issue/milestone change—following the [`docs-and-roadmap-sync`](.agents/skills/docs-and-roadmap-sync/SKILL.md) workspace skill.
   - Whenever updating or re-scoping a step in [`docs/ROADMAP.md`](docs/ROADMAP.md) that already has an existing tracked GitHub Issue, update that GitHub Issue (`gh issue edit`) as well so the issue tracker and roadmap never drift out of sync.
   - Focus documentation on **how the system is currently designed and planned**, rather than maintaining historical decision logs.
4. **Write Contributor-Friendly Code**:
   - Structure code so another technical contributor (e.g., a friend adding a Polar, Fitbit, Apple Health, or Health Connect integration) can understand the contracts and add a new data source or UI card without modifying core plumbing.
5. **Local-First & Zero Credential Liability**:
   - All user health data lives locally on the device (SQLite via SQLDelight).
   - All API keys and tokens (Garmin Personal API key & cached JWTs, Polar OAuth tokens, Gemini API key, Challenge device signing keys) live strictly in hardware-backed encrypted device storage (**Android Keystore** via DataStore + Google Tink on Android, **iOS Keychain** on iOS). Never hardcode secrets or log sensitive payloads.
6. **Public Repository Hygiene**:
   - Treat this repository as **public at all times**. Never commit, push, or deploy anything sensitive—including API keys, OAuth tokens, signing keystores, local Xcode signing overrides (e.g., `Local.xcconfig`), `local.properties` / `.env` files, personal health exports (e.g., real `.FIT` files or JSON dumps), PII, or private/internal endpoints.
   - Use strictly synthetic or anonymized fixtures for tests and examples, and ensure sensitive local files are covered by `.gitignore` before committing.
   - Review GitHub Actions workflows and PRs for secret exposure (e.g., avoid passing secrets to untrusted fork PRs or echoing sensitive values in logs).
7. **Always Work on a Branch & Open a PR for Review**:
   - Never commit directly to `main`. Whenever starting any work (code, docs, or config), create a new descriptive branch off of the latest `main`, commit your changes there, and open a Pull Request for review.
8. **Keep PR Descriptions Realigned with Latest Logic**:
   - Whenever you update logic or push new commits to an open PR branch, always realign the PR description (`gh pr edit --body ...`) so it reflects the **current cumulative changes** on the branch rather than leaving stale first-pass notes or superseded assumptions.
9. **Evaluate CI Checks on Every Architecture Change**:
   - Whenever introducing or changing an architectural boundary, module, data store/schema, wearable integration contract, build/release pipeline, or security/privacy constraint, explicitly evaluate whether a new GitHub Actions check or automated validator (e.g., linter rule, static analysis check, Konsist architecture test, SQLDelight schema/migration check, dependency boundary check, or repo hygiene guard) should be added or updated.
   - Either implement the check alongside the change and update [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) and [`docs/ROADMAP.md`](docs/ROADMAP.md), or explicitly note in the PR summary why no new CI check is needed.

---

## 3. Tech Stack & Architecture Principles

- **Platform**: **Kotlin Multiplatform (KMP) + Compose Multiplatform**, targeting **Android (`minSdk = 31`) and iOS** from a single Kotlin codebase.
- **Shared Core & Thin Platform Wrappers**:
  - Keep `core:domain`, `core:data`, `core:network` (`Ktor`), `core:database` (`SQLDelight`), `core:designsystem`, scoring calculators, and shared Compose UI in `commonMain`.
  - Isolate OS-specific APIs behind small `expect` / `actual` wrappers in `androidMain` and `iosMain` (e.g., `core:security` Android Keystore vs. iOS Keychain, Android Health Connect vs. Apple HealthKit).
- **Pluggable Connection Architecture**:
  - Data sources (`integrations:garmin`, `integrations:polar`, `integrations:apple-health`, `integrations:fitbit`, `integrations:health-connect`) implement standardized `HealthConnection` contracts.
  - Connections normalize vendor-specific payloads into our **Two-Tier Canonical Domain Model** (Raw Biometrics + Provider/Synthesized Signals).

---

## 4. Two-Tier Health Data Philosophy

Different wearables compute different proprietary metrics (e.g., Garmin computes continuous *Body Battery* and *Training Readiness*; Polar computes *Nightly Recharge*, *ANS Charge*, and *Cardio Load*; Fitbit computes a single daily *Readiness Score*; Whoop computes *Recovery* and *Strain*).

To avoid forcing incompatible vendor scores into a fake 1:1 box—or losing unique vendor strengths—our domain layer separates data into two tiers:

1. **Tier 1: Canonical Raw Biometrics (Universal)**
   - Objective physiological measurements shared across almost all wearables: Heart Rate (continuous & resting), HRV (RMSSD / overnight summary), Sleep (duration, stages, efficiency), Respiration, SpO2, Skin Temperature delta, Steps, Active Calories, and Workouts/Activities (`.FIT` / JSON time-series).
2. **Tier 2: Readiness, Energy & Load Signals (Flexible Interpretation)**
   - **Vendor-Native Signals**: Preserves first-party metrics when a connection provides them (e.g., Garmin's continuous `BodyBattery` curve or `Stress` score, Polar's `NightlyRecharge` / `AnsCharge`, Fitbit's `Readiness`).
   - **App-Synthesized Pillars**: Our own transparent, customizable interpretation layer calculated from Tier 1 raw biometrics + available Tier 2 signals, allowing the UI and AI Coach to present a cohesive daily picture regardless of which wearable is connected.
