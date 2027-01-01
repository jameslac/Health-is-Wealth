# Android Distribution & Update Guide

This document explains how **Health is Wealth** is built, signed, installed on your Android phone, and updated in place without losing local database records or Keystore credentials.

---

## 1. Comparing Distribution & Update Options

| Method | Cost | Update Experience on Phone | Tradeoffs & Notes |
| --- | --- | --- | --- |
| **GitHub Releases + Built-In Updater** *(Chosen default: Stable & PR Previews)* | **$0** | Update **Stable** in place from **Health is Wealth**, and use **Preview (Open PRs)** inside **Health is Wealth (Debug)** to install or switch between open PR `.debug` preview builds side-by-side. | Zero third-party updater app needed; one-time Android "Install unknown apps" toggle on your phone. See **Android Developer Verification (2026–2027)** below. |
| **GitHub Releases + Obtainium** | **$0** | Obtainium polls GitHub Releases in the background and prompts for updates. | Handy if you already use Obtainium for other apps, though Obtainium itself may face sideloading friction in 2027 if its developer doesn't register. |
| **Google Play Console — Internal Testing Track** | **$25** one-time | **Fully automatic** native Play Store updates with zero extra prompts. | Up to 100 invited testers (e.g., just your Google account). Note: Google's **12 testers for 14 days** rule only applies to **Production** access, *not* Internal Testing. |
| **Direct USB / Wireless ADB** | **$0** | Manual install from your laptop (`android run` or `adb install`). | Fast for local debugging and bypasses sideloading restrictions, but requires a computer connection for every update. |

### Recommended Choice

- **Primary Setup: GitHub Releases + Built-In Updater ($0)** — **Health is Wealth** (`release`) checks exclusively for signed **Stable** releases (automated by [`.github/workflows/release.yml`](../.github/workflows/release.yml)), while **Health is Wealth (Debug)** additionally exposes the **Preview (Open PRs)** channel for side-by-side `.debug` builds (automated by [`.github/workflows/android-ci.yml`](../.github/workflows/android-ci.yml) + [`.github/workflows/pr-preview-cleanup.yml`](../.github/workflows/pr-preview-cleanup.yml) and `GitHubReleaseAppUpdater`).
- **Android Developer Verification (2026–2027 Note)**: Google began enforcing Developer Verification regionally in Sept 2026, with a global rollout starting **January 2027**. On certified Android devices, unverified sideloaded APKs require either a 24-hour "Advanced Flow" bypass or ADB/Shizuku. To keep **$0** direct APK updates smooth without the 24-hour flow, register `io.github.jameslac.healthiswealth` (and `io.github.jameslac.healthiswealth.debug` if testing PR previews) under Google's free **Android Developer Console "Limited Distribution" account** (no $25 fee, no government ID required—just a Google account with 2-Step Verification and a payments profile for name/address confirmation), which supports direct distribution to up to **20–50 personal devices**.
- **If moving to public Google Play later**: Remove `REQUEST_INSTALL_PACKAGES` from `AndroidManifest.xml` (Google Play restricts self-updating APKs) and upload the signed `.aab` artifact built by `release.yml` to Play Console.

---

## 2. Rules for Preserving Data Across Updates

Android only allows an **in-place update** (preserving your local SQLite/SQLDelight database and Keystore keys) when all three invariants hold:

1. **Same `applicationId`**:
   - **Stable** builds use `io.github.jameslac.healthiswealth` (**Health is Wealth**).
   - **Debug / PR Preview** builds use `io.github.jameslac.healthiswealth.debug` (**Health is Wealth (Debug)**), so you can install and test open PR previews right alongside your daily Stable app without touching your real local health database or credentials.
2. **Strictly Increasing `versionCode`**:
   - **Stable (`release.yml`)**: Enforces SemVer `X.Y.Z` (with `Y < 100`, `Z < 100`) and computes `versionCode = X * 10000 + Y * 100 + Z` (for example, `v0.1.0` → `100`, `v0.1.1` → `101`, `v0.2.0` → `200`).
   - **PR Previews (`android-ci.yml`)**: Same-repo pull requests stamp `APP_VERSION_CODE = ${{ github.run_number }}` and `APP_VERSION_NAME = 0.1.0-pr<number>.<short_sha>` (producing `0.1.0-pr<number>.<short_sha>-debug`), so every new CI run across same-repo PRs gets a higher `versionCode` for `.debug` updates.
3. **Same Signing Keystore (Isolated per Channel)**:
   - **Stable** releases are signed exclusively with your production release keystore stored in the protected `release` GitHub Actions Environment (`ANDROID_KEYSTORE_*`). **Back up your release keystore** in a password manager (e.g., 1Password); if lost, Android rejects in-place Stable updates.
   - **PR Preview** `.debug` builds are optionally signed with a **separate** dedicated preview keystore stored as repository secrets (`ANDROID_PREVIEW_KEYSTORE_*`), allowing `.debug` PR previews to update in place across CI runs while keeping the production release keystore completely inaccessible to PR workflows.

---

## 3. One-Time Setup for Signed Releases & PR Previews

### A. Stable Release Signing (`release` Environment Secrets)

#### Step 1: Generate a Release Keystore Locally

Never commit `.jks` / `.keystore` files or passwords to Git (they are ignored by `.gitignore` and blocked by CI). Run this once on your machine (requires JDK `keytool`):

```bash
keytool -genkeypair -v \
  -keystore health-is-wealth-release.jks \
  -alias healthiswealth \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000
```

Store `health-is-wealth-release.jks`, the keystore password, key alias (`healthiswealth`), and key password safely in your password manager, then remove any temporary copies outside your vault.

#### Step 2: Add GitHub Actions `release` Environment Secrets

Encode the keystore file to base64 (macOS example; on Linux use `base64 -w0 health-is-wealth-release.jks`):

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
> Production release signing secrets belong strictly in the protected `release` environment referenced exclusively by `.github/workflows/release.yml` (never by pull request workflows or scheduled audit workflows).

### B. PR Preview Signing (`ANDROID_PREVIEW_*` Repository Secrets — Optional, Recommended)

Without preview signing secrets, `android-ci.yml` still publishes `pr-<number>` preview APKs signed with each runner's ephemeral debug key (requiring you to uninstall `Health is Wealth (Debug)` between CI runs). Adding a dedicated **preview** keystore lets every PR preview update `Health is Wealth (Debug)` seamlessly in place:

#### Step 1: Generate a Separate Preview Keystore Locally

Use a **different** keystore file, alias, and passwords than your production release keystore:

```bash
keytool -genkeypair -v \
  -keystore health-is-wealth-preview.jks \
  -alias healthiswealthpreview \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000
```

#### Step 2: Add Repository Secrets for Same-Repo PR Builds

Encode `health-is-wealth-preview.jks` to base64 (`base64 -i health-is-wealth-preview.jks | pbcopy` on macOS or `base64 -w0 health-is-wealth-preview.jks` on Linux), then go to **Settings → Secrets and variables → Actions → New repository secret** and add:

| Repository Secret Name | Value |
| --- | --- |
| `ANDROID_PREVIEW_KEYSTORE_BASE64` | Base64 string of `health-is-wealth-preview.jks` |
| `ANDROID_PREVIEW_KEYSTORE_PASSWORD` | Preview store password |
| `ANDROID_PREVIEW_KEY_ALIAS` | `healthiswealthpreview` (or your chosen alias) |
| `ANDROID_PREVIEW_KEY_PASSWORD` | Preview key password |

*(GitHub automatically withholds repository secrets from fork PRs and `dependabot[bot]` PRs, and `android-ci.yml` additionally gates preview signing and publishing to non-Dependabot same-repo PRs while failing fast if only a subset of the four `ANDROID_PREVIEW_*` secrets is configured.)*

---

## 4. Shipping Stable Updates & Testing Open PR Previews

### Stable Channel (`io.github.jameslac.healthiswealth`)

1. **Cut `v0.1.0`**:
   - Go to **Actions → Release Android App → Run workflow** and enter `0.1.0` (or push tag `git tag v0.1.0 && git push origin v0.1.0`).
   - CI builds `:androidApp`, signs, verifies with `apksigner`, generates `SHA256SUMS.txt` and a GitHub Actions build provenance attestation, publishes GitHub Release `v0.1.0` with `health-is-wealth-v0.1.0.apk` + `SHA256SUMS.txt`, and uploads the `.aab` as a workflow artifact.
   - *(Optional)* Verify provenance of any downloaded APK with `gh attestation verify health-is-wealth-v0.1.0.apk --repo jameslac/Health-is-Wealth`.
2. **Initial Install & In-Place Updates**:
   - Install `health-is-wealth-v0.1.0.apk` once from GitHub Releases.
   - For subsequent releases (e.g., `v0.1.1`), open **Health is Wealth**, go to **Settings → Check for Updates**, and tap **Check for Updates → Download & Install v0.1.1** (production builds only allow Stable updates and never show PR preview options).

### Preview (Open PRs) Channel (`io.github.jameslac.healthiswealth.debug`)

1. **Automatic Rolling `pr-<number>` Prereleases**:
   - Whenever a non-docs same-repo pull request opens or pushes new commits, `android-ci.yml` builds `:androidApp:assembleDebug` (`io.github.jameslac.healthiswealth.debug`) with `versionCode = github.run_number` and publishes/updates a rolling `--prerelease` GitHub Release tagged `pr-<number>` (`--latest=false`, so Stable `/releases/latest` is never affected) containing the unzipped `health-is-wealth-pr-<number>-debug.apk` and `SHA256SUMS.txt`.
   - When the PR is merged or closed, [`.github/workflows/pr-preview-cleanup.yml`](../.github/workflows/pr-preview-cleanup.yml) automatically deletes the `pr-<number>` GitHub Release and git tag.
2. **Installing & Switching Between Open PRs Inside `Health is Wealth (Debug)`**:
   - **First-time `.debug` install on a phone**: Download any `health-is-wealth-pr-<number>-debug.apk` once from GitHub Releases (or run `adb install` / `android run`), which installs side-by-side as **Health is Wealth (Debug)** without modifying your Stable app.
   - **Updating or switching PRs**: Open **Health is Wealth (Debug)**, go to **Settings → Check for Updates**, keep **Preview (Open PRs)** selected, and tap **Load Open PR Previews**.
   - Select any open PR from the list and tap **Update .debug to PR #\<number\>** (or **Reinstall PR #\<number\> (.debug)**).
   - **Switching to an older PR build**: If you currently have a newer PR preview installed (e.g., `build 48`) and select an older open PR whose last CI run was `build 44`, Android blocks `versionCode` downgrades on `.debug`. The card automatically detects this and displays an **Open Debug App Info to Uninstall** button so you can uninstall `Health is Wealth (Debug)` (leaving Stable untouched) and immediately install the older PR preview—or you can re-run CI on that PR to give it a higher `run_number`.

---

## 5. Sharing with Friends & Play Protect Warnings

Registering `io.github.jameslac.healthiswealth` in the **Android Developer Console (Limited Distribution)** is separate from **Google Play Protect's unrecognized-app warning**:

- **Why friends still see Play Protect warnings**: Any newly signed APK shared outside Google Play starts with low global install volume, so Play Protect shows an "unrecognized developer / app isn't recognized" scan prompt until your signing key is verified *and* the friend's device passes Play Protect's check (or is authorized).
  - On current Android builds, a friend installing the APK directly can tap **More details → Install anyway** (or **Scan app** once) and enable **Install unknown apps** for their browser/files app.
  - Under **Limited Distribution** (once global Android Developer Verification enforcement rolls out in **January 2027**), you also must **authorize each friend's device** in your Android Developer Console (via the console's device handshake/QR link, up to your 50-device limit)—otherwise non-authorized phones will hit Android's 24-hour "Advanced Flow" developer-options gate.
- **If you want zero warnings & automatic updates for friends**: Switch friend distribution to **Google Play Console — Internal Testing** (`$25` one-time Play Console fee). Add your friends' Gmail addresses to the Internal Testing list (up to 100 testers, **no 12-tester / 14-day rule**), remove `REQUEST_INSTALL_PACKAGES` from `AndroidManifest.xml`, and upload the `.aab` built by `release.yml`. Friends install once from a Play Store link and receive automatic background updates with zero sideloading warnings.
