# Android Distribution & Update Guide

This document explains how **Health is Wealth** is built, signed, installed on your Android phone, and updated in place without losing local database records or Keystore credentials.

---

## 1. Comparing Distribution & Update Options

| Method | Cost | Update Experience on Phone | Tradeoffs & Notes |
| --- | --- | --- | --- |
| **GitHub Releases + Obtainium** *(Chosen default)* | **$0** | Obtainium checks GitHub Releases and notifies / prompts a one-tap in-place APK update. | Free and zero vendor lock-in; requires installing Obtainium on your phone. See **Android Developer Verification (2026–2027)** below. |
| **Google Play Console — Internal Testing Track** | **$25** one-time | **Fully automatic** native Play Store updates with zero extra client app. | Up to 100 invited testers (e.g., just your Google account). Publishes quickly without public store review. Note: Google's **12 testers for 14 days** rule only applies to **Production** access, *not* Internal Testing. |
| **Firebase App Distribution** | **$0** (Spark plan) | Notifications and one-tap updates via the **Firebase App Tester** app. | Easy closed-tester invites and optional Crashlytics, but requires setting up a Firebase project and installing Firebase App Tester. |
| **Direct USB / Wireless ADB** | **$0** | Manual install from your laptop (`android run` or `adb install`). | Fast for local debugging and bypasses sideloading restrictions, but requires a computer connection for every update. |

### Recommended Choice

- **Primary Setup: GitHub Releases + Obtainium ($0)** (already automated by [`.github/workflows/release.yml`](../.github/workflows/release.yml)).
- **Android Developer Verification (2026–2027 Note)**: Google began enforcing Developer Verification regionally in Sept 2026, with a global rollout starting **January 2027**. On certified Android devices, unverified sideloaded APKs require either a 24-hour "Advanced Flow" bypass or ADB/Shizuku. To keep **$0** sideloading smooth without the 24-hour flow, register a free **Android Developer Console "Limited Distribution" account** (no $25 fee, no government ID required—just a Google account with 2-Step Verification and a payments profile for name/address confirmation), which supports direct distribution to up to **20 personal devices**.
- If you later want completely hands-free native Play Store background updates (or plan to share broadly), paying the **$25 one-time Play Console fee** and uploading the `.aab` produced by `release.yml` to **Internal Testing** is a clean upgrade path.

---

## 2. Rules for Preserving Data Across Updates

Android only allows an **in-place update** (preserving your local SQLite/Room database and Keystore keys) when all three invariants hold:

1. **Same `applicationId`**:
   - Release builds use `io.github.jameslac.healthiswealth`.
   - Debug builds use `io.github.jameslac.healthiswealth.debug`, so you can install Debug alongside Release without colliding.
2. **Strictly Increasing `versionCode`**:
   - [`.github/workflows/release.yml`](../.github/workflows/release.yml) enforces SemVer `X.Y.Z` (with `Y < 100`, `Z < 100`) and computes `versionCode = X * 10000 + Y * 100 + Z` (for example, `v0.1.0` → `100`, `v0.1.1` → `101`, `v0.2.0` → `200`).
3. **Same Signing Keystore**:
   - **Back up your release keystore** in a password manager (e.g., 1Password). If you lose it and generate a new key, Android will reject updates until you uninstall the app (wiping local data).

---

## 3. One-Time Setup for Signed Releases

### Step 1: Generate a Release Keystore Locally

Never commit `.jks` / `.keystore` files or passwords to Git (they are ignored by `.gitignore`). Run this once on your machine (requires a JDK `keytool`):

```bash
keytool -genkeypair -v \
  -keystore health-is-wealth-release.jks \
  -alias healthiswealth \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000
```

Store `health-is-wealth-release.jks`, the keystore password, key alias (`healthiswealth`), and key password safely in your password manager, then remove any temporary copies outside your vault.

### Step 2: Add GitHub Actions Repository Secrets

Encode the keystore file to base64 (macOS example):

```bash
base64 -i health-is-wealth-release.jks | pbcopy
```

In GitHub: **Settings → Secrets and variables → Actions → New repository secret**, add:

| Secret Name | Value |
| --- | --- |
| `ANDROID_KEYSTORE_BASE64` | Base64 string of `health-is-wealth-release.jks` |
| `ANDROID_KEYSTORE_PASSWORD` | Store password you chose |
| `ANDROID_KEY_ALIAS` | `healthiswealth` (or your chosen alias) |
| `ANDROID_KEY_PASSWORD` | Key password you chose |

> [!IMPORTANT]
> Signing secrets are only referenced by `.github/workflows/release.yml` (triggered on version tags or manual `workflow_dispatch`), never by pull request workflows.

---

## 4. Shipping & Verifying an Update

1. **Cut `v0.1.0`**:
   - Go to **Actions → Release Android App → Run workflow** and enter `0.1.0` (or push tag `git tag v0.1.0 && git push origin v0.1.0`).
   - CI builds `:composeApp`, signs, verifies with `apksigner`, publishes GitHub Release `v0.1.0` with `health-is-wealth-v0.1.0.apk`, and uploads the `.aab` as a workflow artifact.
2. **Install via Obtainium on Android**:
   - Install [Obtainium](https://github.com/ImranR98/Obtainium).
   - Tap **Add App**, enter `https://github.com/jameslac/Health-is-Wealth`, keep GitHub as the source, and tap **Install**.
   - Open **Health is Wealth** and confirm the screen displays `v0.1.0 (build 100)`.
3. **Test an in-place update (`v0.1.1`)**:
   - Run **Release Android App** with `0.1.1`.
   - Tap **Update** in Obtainium; reopen the app and verify it now displays `v0.1.1 (build 101)` without prompting to uninstall first.
