# Changelog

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
