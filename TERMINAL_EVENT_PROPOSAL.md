# DroidForge terminal and event model proposal (Developer 2)

Status: PROPOSAL — requires Developer 1 approval.
Task: DF-005
Branch: developer-2

## Purpose
The terminal is a structured diagnostic viewer for events emitted by real application components. It is not a shell and does not execute arbitrary commands.

## Event model proposal
A platform-neutral model in the shared logging/core-model layer:

```kotlin
enum class LogLevel { DEBUG, INFO, WARN, ERROR }

data class LogEvent(
    val id: String,
    val timestampEpochMillis: Long,
    val level: LogLevel,
    val tag: String,
    val message: String,
    val operationId: String? = null,
    val details: Map<String, String> = emptyMap(),
    val throwableSummary: String? = null
)
```

This is illustrative Kotlin, not yet a committed shared API. Avoid storing secrets, signing material, access tokens, or full APK contents in event messages/details.

## Producer/consumer contract
- Producers publish events through a small logging interface; they do not depend on Compose.
- UI consumes a cold/hot Flow<LogEvent> from a repository abstraction.
- Events carry stable IDs and timestamps; ordering is deterministic by timestamp then ID.
- Long-running operations attach an operationId so the terminal can filter by operation.
- Retention is bounded; the UI must not attempt to render an unbounded in-memory list.
- Export is performed by a repository/exporter into a user-selected SAF destination, with clear redaction rules.

## Terminal behavior
- Live/pause display (pause affects rendering only; it must not stop producers).
- Level filters: DEBUG, INFO, WARN, ERROR.
- Search across tag/message and approved detail fields.
- Operation filter and clear-filter action.
- Expandable event details and safe throwable summary.
- Copy selected event and export filtered events.
- Empty, loading, permission-denied and export-failure states.
- Auto-scroll only while the user is already at the bottom; do not steal scroll position.

## Performance
Use paging or a bounded window (initial proposal: latest 2,000 events in memory; final limit belongs to logging layer). Collect with lifecycle awareness. Debounce search. Avoid recomposition of the entire log for every incoming event; use stable keys and immutable snapshots.

## Export format
UTF-8 text or JSON Lines. Include schema version, timestamp, level, tag, operation ID and sanitized message. Do not export secrets. Export must use Android Storage Access Framework, not broad storage permissions.

## Acceptance criteria for DF-005
1. Lead approves the canonical event schema and Flow/repository API.
2. Events from app components appear without fabricated/demo data.
3. Filters, search, operation correlation, details and export work on real events.
4. Retention and redaction are enforced outside the UI.
5. UI remains responsive under bursty event traffic.
