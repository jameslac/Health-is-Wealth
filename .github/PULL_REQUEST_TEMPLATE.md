## Summary

<!-- Describe what changed and why. Link any related issues (e.g., Fixes #123). -->

## Verification

<!-- List the tests, linters, or manual checks run locally. -->
- [ ] `./gradlew :core:domain:jvmTest :composeApp:testDebugUnitTest`
- [ ] `./gradlew :composeApp:lintDebug`
- [ ] `bash .github/scripts/check-sensitive-files.sh`

## Public Repo Hygiene & Governance Checklist

- [ ] No secrets, tokens, signing files, `Local.xcconfig`, `local.properties`, PII, or real health exports are included.
- [ ] [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) is updated if architecture, modules, or CI checks changed.
- [ ] Evaluated whether a new CI check or validator is needed (`AGENTS.md` Rule 9) — or noted below why none is needed.
