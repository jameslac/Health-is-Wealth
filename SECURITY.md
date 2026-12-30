# Security Policy

## Security Model

**Health-is-Wealth** is designed as a **local-first, Bring-Your-Own-Key (BYOK)** mobile application:

- All raw user health records stay locally on the device in SQLite (no centralized Health-is-Wealth backend stores user credentials or raw health data).
- API keys, OAuth tokens, and Challenge device signing keys are stored strictly in hardware-backed encrypted OS storage (**Android Keystore** via DataStore + Google Tink / **iOS Keychain**).
- OS cloud backups and device-to-device transfers are disabled by default (`android:allowBackup="false"`, `data_extraction_rules.xml`, and `backup_rules.xml`); data portability across devices uses user-initiated, passphrase-encrypted local backup archives.
- Outbound network sharing is strictly opt-in and transparent:
  - **BYOK AI Coach** sends only user-previewable, category-toggleable context summaries directly to the user's configured AI provider.
  - **Friend Challenges (BYO Hub)** sends only minimal daily challenge progress scores (optionally client-side E2EE) to a user-configured self-hosted relay—never raw biometrics or wearable tokens.
- Signed Stable Android APKs (`vX.Y.Z`) published via GitHub Releases include `SHA256SUMS.txt` and GitHub Actions build provenance attestations (`gh attestation verify <apk> --repo jameslac/Health-is-Wealth`). Rolling PR preview `.debug` prereleases (`pr-<number>`) use a separate `io.github.jameslac.healthiswealth.debug` package ID and isolated `ANDROID_PREVIEW_KEYSTORE_*` signing key (never the production `release` environment key), include `SHA256SUMS.txt`, and are automatically deleted when the PR closes.

## Supported Versions

Security fixes are applied to the latest commit on `main` and the latest published release.

| Version | Supported |
| --- | --- |
| Latest release / `main` | Yes |
| Older releases | No |

## Reporting a Vulnerability

**Please do not open a public GitHub issue for security vulnerabilities.**

Instead, report vulnerabilities privately via **GitHub Private Vulnerability Reporting**:

1. Go to the **Security** tab of `jameslac/Health-is-Wealth`.
2. Select **Advisories** → **Report a vulnerability**.
3. Include a clear description, reproduction steps, affected component/platform (Android, iOS, KMP shared core, or CI/release pipeline), and potential impact.

We aim to acknowledge reports within 72 hours and coordinate a fix before public disclosure.
