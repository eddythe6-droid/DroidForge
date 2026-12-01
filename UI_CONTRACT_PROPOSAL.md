# DroidForge UI contract proposal (Developer 2)

Status: PROPOSAL — requires Developer 1 approval before implementation.
Task: DF-002
Branch: developer-2

## Goals
Define a Compose-facing contract that stays independent of APK implementation details, supports Android 9 (API 28)+, and allows the UI to report real operation progress and diagnostics.

## Navigation proposal
Use a single top-level app scaffold with a navigation rail on wide screens and a bottom navigation bar on compact screens. Keep destinations addressable by stable route IDs:
- dashboard
- installed-apps
- apk-analyzer
- apk-modifier
- security
- terminal
- history
- settings

The APK analyzer and modifier may receive an opaque operation/document ID through navigation arguments. Do not pass large APK byte arrays through navigation state.

## UI state
Each screen exposes immutable state and user intents. ViewModels own screen state; Composables render state and emit intents. Long-running work must not run on the main thread.

Suggested common states:
- Loading
- Content
- Empty
- Error (user-safe message plus diagnostic reference)

Use StateFlow for screen state and lifecycle-aware collection. Preserve transient operation state across configuration changes; persistent history belongs to the data layer.

## Shared domain-facing contracts
The UI must depend on interfaces and neutral models, not implementation classes from apk-inspector/apk-tooling.

Suggested interfaces for review:
- ApkDocumentPicker: launches Android Storage Access Framework and returns a persisted URI/document descriptor where permitted.
- OperationLauncher: starts a typed operation and returns an operation ID.
- OperationRepository: observes operation state/progress and retrieves completed results.
- LogEventSource: exposes a Flow<LogEvent> and supports querying recent events.

These are proposals, not declarations of the final API. Developer 1 owns the canonical module boundaries and should reconcile them with core-model/logging.

## Screen responsibilities
- Dashboard: recent operations, quick actions, current activity; no fake counters or fabricated results.
- Installed apps: query PackageManager with Android-version-aware visibility behavior; clearly explain visibility limits.
- APK analyzer: select an APK, show validation and analysis progress, then render actual metadata/findings.
- APK modifier: show only operations actually supported by the tooling layer; work on a copy and retain original.
- Security: render typed findings with severity, evidence and remediation.
- Terminal: live structured log stream, filters, search, details and export.
- History: persisted operation records and result references.
- Settings: user preferences and storage/diagnostic controls.

## Accessibility and visual behavior
Material 3 dark theme by default, dynamic sizing, edge-to-edge safe insets, content descriptions, scalable text, keyboard navigation where available, and touch targets appropriate for phones. Animations must respect reduced-motion preferences and must not block work.

## Error and permission handling
Explain denied permissions and platform restrictions in context. Never silently request broad storage access; prefer SAF. Surface actionable errors without exposing secrets or raw sensitive file contents.

## Acceptance criteria for DF-002
1. Lead approves route IDs, state ownership and domain-facing interfaces.
2. Contracts are moved into agreed shared module/package names.
3. No Compose dependency leaks into core-model or tooling modules.
4. UI can observe operation progress and structured logs without depending on implementation internals.
5. API 28 compatibility is maintained.

## Open decisions for Developer 1
- Final Gradle module/package names.
- Whether operation state and log events share a common operation ID type.
- Canonical progress representation (fraction, stage, message).
- Persistence ownership for history and log retention.
- Whether installed-app listing is in app or a dedicated feature module.
