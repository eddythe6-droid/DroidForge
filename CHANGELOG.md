# Changelog

## 2026-12-04 — APK Modification Lab UI and persistent workspaces
- Added a dedicated Modification Lab screen and navigation entry.
- Added SAF-based APK import, workspace creation, SHA-256 display and integrity verification.
- Added read-only protection for the original APK and workspace reopening after app/process recreation.
- Added regression coverage for reopening persisted sessions.

## 2026-12-04 — APK Modification Lab foundation
- Added `:modification-core` Android library module and wired it into the app and CI.
- Added isolated workspaces with a read-only original APK and a separate working copy.
- Added bounded APK/ZIP validation, duplicate/traversal path checks and AndroidManifest presence validation.
- Added SHA-256 verification, working-copy change detection and cleanup on failed workspace creation.
- Added unit tests for source immutability, copy integrity, changed-copy detection, invalid archives and duplicate workspace IDs.
- Documented the next UI/editor/build/sign workflow and authorized Billing/Advertising security test scope.

## 2026-12-04 — Security Core foundation
- Added a dedicated `:security-core` Android library module.
- Added normalized finding/evidence models, finding categories, severity and confidence levels.
- Added analyzer contract and deterministic report builder with stable ordering and de-duplication.
- Added unit tests for report ordering, analyzer attribution and informational-only reports.
- Wired Security Core into app dependencies, Gradle settings and CI test/build tasks.
- Migrated Manifest findings to Security Core UI and added a DEX adapter that marks heuristic signals LOW confidence.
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
