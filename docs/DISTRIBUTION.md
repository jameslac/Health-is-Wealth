# Android Distribution & Update Guide

This document explains how **Health is Wealth** is built, signed, installed on your Android phone, and updated in place without losing local database records or Keystore credentials.

---

## 1. Comparing Distribution & Update Options

| Method | Cost | Update Experience on Phone | Tradeoffs & Notes |
| --- | --- | --- | --- |
| **GitHub Releases + Built-In Updater** *(Chosen default)* | **$0** | Tap **Check for Updates** right inside the app to check GitHub Releases, download the signed APK over HTTPS, and launch Android's installer. | Zero third-party updater app needed; one-time Android "Install unknown apps" toggle on your phone. See **Android Developer Verification (2026–2027)** below. |
| **GitHub Releases + Obtainium** | **$0** | Obtainium polls GitHub Releases in the background and prompts for updates. | Handy if you already use Obtainium for other apps, though Obtainium itself may face sideloading friction in 2027 if its developer doesn't register. |
| **Google Play Console — Internal Testing Track** | **$25** one-time | **Fully automatic** native Play Store updates with zero extra prompts. | Up to 100 invited testers (e.g., just your Google account). Note: Google's **12 testers for 14 days** rule only applies to **Production** access, *not* Internal Testing. |
| **Direct USB / Wireless ADB** | **$0** | Manual install from your laptop (`android run` or `adb install`). | Fast for local debugging and bypasses sideloading restrictions, but requires a computer connection for every update. |

### Recommended Choice

- **Primary Setup: GitHub Releases + Built-In "Check for Updates" ($0)** (automated by [`.github/workflows/release.yml`](../.github/workflows/release.yml) and `GitHubReleaseAppUpdater`).
- **Android Developer Verification (2026–2027 Note)**: Google began enforcing Developer Verification regionally in Sept 2026, with a global rollout starting **January 2027**. On certified Android devices, unverified sideloaded APKs require either a 24-hour "Advanced Flow" bypass or ADB/Shizuku. To keep **$0** direct APK updates smooth without the 24-hour flow, register `io.github.jameslac.healthiswealth` under Google's free **Android Developer Console "Limited Distribution" account** (no $25 fee, no government ID required—just a Google account with 2-Step Verification and a payments profile for name/address confirmation), which supports direct distribution to up to **20–50 personal devices**.
- **If moving to public Google Play later**: Remove `REQUEST_INSTALL_PACKAGES` from `AndroidManifest.xml` (Google Play restricts self-updating APKs) and upload the signed `.aab` artifact built by `release.yml` to Play Console.

---

## 2. Rules for Preserving Data Across Updates

Android only allows an **in-place update** (preserving your local SQLite/SQLDelight database and Keystore keys) when all three invariants hold:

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

### Step 2: Add GitHub Actions `release` Environment Secrets

Encode the keystore file to base64 (macOS example):

```bash
base64 -i health-is-wealth-release.jks | pbcopy
```

In GitHub: **Settings → Environments → `release`** (restricted to `main` and `v*` tags) → **Add environment secret**, add:

| Secret Name | Value |
| --- | --- |
| `ANDROID_KEYSTORE_BASE64` | Base64 string of `health-is-wealth-release.jks` |
| `ANDROID_KEYSTORE_PASSWORD` | Store password you chose |
| `ANDROID_KEY_ALIAS` | `healthiswealth` (or your chosen alias) |
| `ANDROID_KEY_PASSWORD` | Key password you chose |

> [!IMPORTANT]
> Signing secrets belong in the protected `release` environment referenced exclusively by `.github/workflows/release.yml` (never by pull request workflows or scheduled audit workflows).

---

## 4. Shipping & Verifying an Update

1. **Cut `v0.1.0`**:
   - Go to **Actions → Release Android App → Run workflow** and enter `0.1.0` (or push tag `git tag v0.1.0 && git push origin v0.1.0`).
   - CI builds `:androidApp`, signs, verifies with `apksigner`, generates `SHA256SUMS.txt` and a GitHub Actions build provenance attestation, publishes GitHub Release `v0.1.0` with `health-is-wealth-v0.1.0.apk` + `SHA256SUMS.txt`, and uploads the `.aab` as a workflow artifact.
   - *(Optional)* Verify provenance of any downloaded APK with `gh attestation verify health-is-wealth-v0.1.0.apk --repo jameslac/Health-is-Wealth`.
2. **Initial Install on Android**:
   - Download `health-is-wealth-v0.1.0.apk` from the GitHub Release page on your phone and install it.
   - Open **Health is Wealth** and confirm the screen displays `v0.1.0 (build 100)`.
3. **Test an In-Place Update (`v0.1.1`)**:
   - Run **Release Android App** with `0.1.1`.
   - Open **Health is Wealth** on your phone and tap **Check for Updates** → **Download & Install v0.1.1**.
   - Allow **"Install unknown apps"** for Health is Wealth if prompted (one-time Android setting), confirm the update prompt, and verify the app now displays `v0.1.1 (build 101)`.

---

## 5. Sharing with Friends & Play Protect Warnings

Registering `io.github.jameslac.healthiswealth` in the **Android Developer Console (Limited Distribution)** is separate from **Google Play Protect's unrecognized-app warning**:

- **Why friends still see Play Protect warnings**: Any newly signed APK shared outside Google Play starts with low global install volume, so Play Protect shows an "unrecognized developer / app isn't recognized" scan prompt until your signing key is verified *and* the friend's device passes Play Protect's check (or is authorized).
  - On current Android builds, a friend installing the APK directly can tap **More details → Install anyway** (or **Scan app** once) and enable **Install unknown apps** for their browser/files app.
  - Under **Limited Distribution** (once global Android Developer Verification enforcement rolls out in **January 2027**), you also must **authorize each friend's device** in your Android Developer Console (via the console's device handshake/QR link, up to your 50-device limit)—otherwise non-authorized phones will hit Android's 24-hour "Advanced Flow" developer-options gate.
- **If you want zero warnings & automatic updates for friends**: Switch friend distribution to **Google Play Console — Internal Testing** (`$25` one-time Play Console fee). Add your friends' Gmail addresses to the Internal Testing list (up to 100 testers, **no 12-tester / 14-day rule**), remove `REQUEST_INSTALL_PACKAGES` from `AndroidManifest.xml`, and upload the `.aab` built by `release.yml`. Friends install once from a Play Store link and receive automatic background updates with zero sideloading warnings.
