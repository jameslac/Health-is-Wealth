# Security Policy

## Security Model

**Health-is-Wealth** is designed as a **local-first, Bring-Your-Own-Key (BYOK)** mobile application:

- All user health data stays locally on the device (no centralized Health-is-Wealth backend stores user credentials or health records).
- API keys and OAuth tokens are stored strictly in hardware-backed encrypted OS storage (**Android Keystore** / **iOS Keychain**).
- Cloud backups and device-to-device transfers are disabled by default (`android:allowBackup="false"`, `data_extraction_rules.xml`, and `backup_rules.xml`).
- Signed Android APKs published via GitHub Releases include `SHA256SUMS.txt` and GitHub Actions build provenance attestations (`gh attestation verify <apk> --repo jameslac/Health-is-Wealth`).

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
