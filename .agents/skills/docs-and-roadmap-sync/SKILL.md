---
name: docs-and-roadmap-sync
description: >-
  Use this skill whenever planning, implementing, or finishing any feature, bugfix,
  module change, dependency/toolchain bump, CI workflow update, security/privacy change,
  or GitHub issue/milestone update to keep docs/ROADMAP.md, docs/ARCHITECTURE.md,
  README.md, and companion project documentation synchronized.
---

# Documentation & Roadmap Sync

Keep **Health-is-Wealth** documentation accurate as a living blueprint of the current codebase and execution plan—never leave stale roadmap steps, outdated module tags, or mismatched build instructions behind.

## 1. Documentation Impact Matrix

Check every row below against your changes (`git diff --name-status origin/main...HEAD` and any GitHub issue/milestone actions):

| Document | Update When... |
| --- | --- |
| [`docs/ROADMAP.md`](../../../docs/ROADMAP.md) | A roadmap step is completed, split, re-ordered, or re-scoped; an architectural decision in Section 2 changes; a tracked GitHub issue is opened, replaced, or closed (including `not planned` / false-positive closures); the active milestone advances; or a scheduled CI check in Section 4 is added/completed. |
| [`docs/ARCHITECTURE.md`](../../../docs/ARCHITECTURE.md) | A Gradle module or `backend/` package is added, renamed, or moves from `[Planned]` to `[Initialized]`; toolchain/SDK versions in `gradle/libs.versions.toml`, `gradle-wrapper.properties`, or `build.gradle.kts` change; domain/integration/AI/challenge contracts change; or a CI check moves from Phase 2 (planned) to Phase 1 (active). |
| [`README.md`](../../../README.md) | Initialized modules in `Current Project Layout` change, prerequisites/SDK versions change, local build/test commands change, or active GitHub Actions workflows change. |
| [`docs/DISTRIBUTION.md`](../../../docs/DISTRIBUTION.md) | Android signing, `versionCode` calculation, `.github/workflows/release.yml`, `GitHubReleaseAppUpdater`, or Android Developer Verification / Play Protect guidance changes. |
| [`docs/IOS_SETUP.md`](../../../docs/IOS_SETUP.md) | `iosApp/` Xcode configuration, `Local.xcconfig.example`, `iosApp/scripts/deploy-ios.sh` flags/behavior, or free Personal Team vs. paid Apple Developer Program capability notes change. |
| [`SECURITY.md`](../../../SECURITY.md) | Local-first storage (`:core:security` / `:core:database`), Android backup/extraction rules, opt-in outbound data boundaries (BYOK AI Coach, BYO Challenge Hub), or release attestation verification changes. |
| [`CONTRIBUTING.md`](../../../CONTRIBUTING.md) & [`.github/PULL_REQUEST_TEMPLATE.md`](../../../.github/PULL_REQUEST_TEMPLATE.md) | Local verification commands (Gradle tasks, linters, hygiene scripts), fixture rules, or PR governance checklist items change. |
| [`AGENTS.md`](../../../AGENTS.md) | Core project vision, collaboration rules, CI governance rules, or Two-Tier domain principles change. |

## 2. Sync Procedure

1. **Inspect Scope & Issue State**:
   - Review changed files against `origin/main` and inspect related GitHub Issues/Milestones (`gh issue list -R jameslac/Health-is-Wealth --state all --limit 20`).
   - Follow the **Hybrid Tracking Workflow** in `docs/ROADMAP.md`: keep the full multi-milestone plan in `docs/ROADMAP.md`, and keep GitHub Issues focused on concrete PR-sized items for the **active milestone only**.
2. **Apply Living-State Edits & Sync Existing Issues**:
   - Edit affected docs to describe **how the system is currently built and planned**—do not append historical decision logs or dated changelog prose (`AGENTS.md` Rule 3).
   - When a planned module or CI validator lands, update **both** `docs/ROADMAP.md` (step/check status) and `docs/ARCHITECTURE.md` (`[Planned]` → `[Initialized]`, Phase 2 → Phase 1) in the same PR.
   - Whenever a step in `docs/ROADMAP.md` is updated, split, or re-scoped and already has an existing tracked GitHub Issue, update that GitHub Issue's description/checklist (`gh issue edit <number> --body-file ...`) so the ticket stays aligned with `docs/ROADMAP.md`.
3. **Evaluate CI Governance (`AGENTS.md` Rule 9)**:
   - Confirm whether any architectural, schema, module, build, or privacy change requires a new or updated CI check, and reflect that check in both `docs/ARCHITECTURE.md` (Section 8) and `docs/ROADMAP.md` (Section 4).

## 3. Verification Steps

1. **Toolchain & Command Parity**:
   - Compare any versions or commands cited in `docs/ARCHITECTURE.md`, `README.md`, and `CONTRIBUTING.md` against `gradle/libs.versions.toml`, `gradle/wrapper/gradle-wrapper.properties`, `androidApp/build.gradle.kts`, and `.github/workflows/*.yml`.
2. **Link & Hygiene Check**:
   - Ensure all relative Markdown links in edited `.md` files resolve to existing files in the repository.
   - Run `bash .github/scripts/check-sensitive-files.sh`.
3. **PR Description Realignment (`AGENTS.md` Rule 8)**:
   - Whenever documentation or roadmap updates are pushed to an open PR branch, update the PR body (`gh pr edit --body ...`) so the summary and checklist reflect the latest cumulative changes.
