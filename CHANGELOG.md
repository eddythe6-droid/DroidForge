# Changelog

## 2026-12-04 — Security Core foundation
- Added a dedicated `:security-core` Android library module.
- Added normalized finding/evidence models, finding categories, severity and confidence levels.
- Added analyzer contract and deterministic report builder with stable ordering and de-duplication.
- Added unit tests for report ordering, analyzer attribution and informational-only reports.
- Wired Security Core into app dependencies, Gradle settings and CI test/build tasks.
- Corrected DEX control-flow test expectation: both throw and the following return instruction are exit addresses.

## 2026-12-02 — Consolidation
- Consolidated the current DroidForge app and DEX work into main through PR #26.
- Closed superseded PRs #23–#25.
- Standardized the active workflow on one main branch.
- Expanded CI to test app, APK Inspector and core-model modules before building APK/AAR.
- Added a CI guard against reintroducing multi-branch instructions.
- Updated project control, roadmap, architecture and status documents.

## Existing functionality
- Russian Jetpack Compose / Material 3 UI.
- SAF APK selection, bounded inspection, ZIP inventory, Manifest/package metadata.
- Permissions/components, SHA-256, multidex and native library inventory.
- Installed-app catalog, APK comparison and resource explorer.
- DEX strings/types/classes/methods/fields/prototypes, opcode listing and heuristic audit.
- Operation history, journal and JSON report export.
