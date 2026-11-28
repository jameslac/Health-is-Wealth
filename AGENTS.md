# AGENTS.md — Health-is-Wealth Engineering & Agent Guidelines

This document defines the architectural principles, codebase structure, and collaboration rules for AI agents and human contributors working on **Health-is-Wealth**.

---

## 1. Project Vision

**Health-is-Wealth** is a local-first, privacy-centric Android health & performance application that combines:
- **Rich, pluggable wearable integrations** (starting with Garmin as the primary source of truth via the official Garmin Connect Personal API + fallback adapters, and extensible to Fitbit / Google Health Connect).
- **Actionable visual design & daily synthesis** inspired by the best elements of modern fitness platforms (Whoop, Garmin, Fitbit) without being locked into any single vendor's rigid terminology.
- **Conversational AI coaching & insights** inspired by Google Health, powered by the user's own AI keys (BYOK) or on-device models over their local health database.

---

## 2. Working Collaboration Rules (For AI Agents)

1. **Question Assumptions & Push Back Constructively**:
   - Do not blindly agree with architectural or product prompts if there is a cleaner, safer, or more maintainable alternative.
   - Surface tradeoffs clearly (security, API limits, data normalization challenges, UI complexity).
2. **Keep Documentation Current**:
   - Maintain [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) as the living blueprint of how the system is designed and structured.
   - Focus documentation on **how the system is designed and planned**, rather than maintaining historical decision logs.
3. **Write Contributor-Friendly Code**:
   - Structure code so another technical contributor (e.g., a friend adding a Fitbit or Health Connect integration) can understand the contracts and add a new data source or UI card without modifying core plumbing.
4. **Local-First & Zero Credential Liability**:
   - All user health data lives locally on the device (SQLite / Room).
   - All API keys and tokens (Garmin Personal API key, Gemini API key, OAuth tokens) live strictly in hardware-backed encrypted device storage (Android Keystore). Never hardcode secrets or log sensitive payloads.
5. **Public Repository Hygiene**:
   - Treat this repository as **public at all times**. Never commit, push, or deploy anything sensitive—including API keys, OAuth tokens, signing keystores, `local.properties` / `.env` files, personal health exports (e.g., real `.FIT` files or JSON dumps), PII, or private/internal endpoints.
   - Use strictly synthetic or anonymized fixtures for tests and examples, and ensure sensitive local files are covered by `.gitignore` before committing.
   - Review GitHub Actions workflows and PRs for secret exposure (e.g., avoid passing secrets to untrusted fork PRs or echoing sensitive values in logs).
6. **Always Work on a Branch & Open a PR for Review**:
   - Never commit directly to `main`. Whenever starting any work (code, docs, or config), create a new descriptive branch off of the latest `main`, commit your changes there, and open a Pull Request for review.
7. **Keep PR Descriptions Realigned with Latest Logic**:
   - Whenever you update logic or push new commits to an open PR branch, always realign the PR description (`gh pr edit --body ...`) so it reflects the **current cumulative changes** on the branch rather than leaving stale first-pass notes or superseded assumptions.
8. **Evaluate CI Checks on Every Architecture Change**:
   - Whenever introducing or changing an architectural boundary, module, data store/schema, wearable integration contract, build/release pipeline, or security/privacy constraint, explicitly evaluate whether a new GitHub Actions check or automated validator (e.g., linter rule, static analysis check, Konsist architecture test, Room schema/migration check, dependency boundary check, or repo hygiene guard) should be added or updated.
   - Either implement the check alongside the change and update [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md), or explicitly note in the PR summary why no new CI check is needed.

---

## 3. Tech Stack & Architecture Principles

- **Platform**: Native Android (Kotlin + Jetpack Compose).
- **Portability Rule**: Keep `core:domain` and `core:data` (models, interfaces, calculators, API clients) in **pure Kotlin** without Android UI dependencies wherever possible. This enforces clean boundaries, makes unit testing trivial, and keeps the door open for Kotlin Multiplatform (KMP) in the future.
- **Pluggable Connection Architecture**:
  - Data sources (`integrations:garmin`, `integrations:fitbit`, `integrations:health-connect`) implement standardized `HealthConnection` contracts.
  - Connections normalize vendor-specific payloads into our **Two-Tier Canonical Domain Model** (Raw Biometrics + Provider/Synthesized Signals).

---

## 4. Two-Tier Health Data Philosophy

Different wearables compute different proprietary metrics (e.g., Garmin computes continuous *Body Battery* and *Training Readiness*; Fitbit computes a single daily *Readiness Score*; Whoop computes *Recovery* and *Strain*).

To avoid forcing incompatible vendor scores into a fake 1:1 box—or losing unique vendor strengths—our domain layer separates data into two tiers:

1. **Tier 1: Canonical Raw Biometrics (Universal)**
   - Objective physiological measurements shared across almost all wearables: Heart Rate (continuous & resting), HRV (RMSSD / overnight summary), Sleep (duration, stages, efficiency), Respiration, SpO2, Skin Temperature delta, Steps, Active Calories, and Workouts/Activities (`.FIT` / JSON time-series).
2. **Tier 2: Readiness, Energy & Load Signals (Flexible Interpretation)**
   - **Vendor-Native Signals**: Preserves first-party metrics when a connection provides them (e.g., Garmin's continuous `BodyBattery` curve or `Stress` score, Fitbit's `Readiness`).
   - **App-Synthesized Pillars**: Our own transparent, customizable interpretation layer calculated from Tier 1 raw biometrics + available Tier 2 signals, allowing the UI and AI Coach to present a cohesive daily picture regardless of which wearable is connected.
