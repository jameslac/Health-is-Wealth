## Summary

<!-- Describe what changed and why. Link any related issues (e.g., Fixes #123). -->

## Verification

<!-- List the tests, linters, or manual checks run locally. -->
- [ ] `./gradlew :core:domain:jvmTest :core:designsystem:testAndroidHostTest :feature:dashboard:testAndroidHostTest :composeApp:testAndroidHostTest :androidApp:testDebugUnitTest`
- [ ] `./gradlew :androidApp:lintDebug`
- [ ] `bash .github/scripts/check-sensitive-files.sh`

## Public Repo Hygiene & Governance Checklist

- [ ] No secrets, tokens, signing files, `Local.xcconfig`, `local.properties`, PII, or real health exports are included.
- [ ] [`docs/ROADMAP.md`](docs/ROADMAP.md), [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md), and affected companion docs (`README.md`, `SECURITY.md`, setup/distribution guides) are updated as needed.
- [ ] Evaluated whether a new CI check or validator is needed (`AGENTS.md` Rule 9) — or noted below why none is needed.
