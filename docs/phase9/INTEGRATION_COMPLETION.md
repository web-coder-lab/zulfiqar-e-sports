# Phase 9 — Source integration completion notes

This revision closes the remaining source-code integration items from the previous master package.

## 1. Manual sync-conflict review

The Android app exposes a conflict review screen from Database Connections. It is restricted to Owner and Administrator roles. Each row shows the local queued value and the latest server value, with the registered phone value masked.

The server exposes `GET /v1/sync/entity/{entity_type}/{entity_id}` to Owner/Administrator roles only. The app re-reads this snapshot immediately before resolving so it does not rely on a stale screen preview.

- **Use Server** applies the latest server change in a Room transaction and marks open local queue rows for that entity `RESOLVED`.
- **Keep Local** records the current server head as the new base and queues the current local value as one fresh change.
- If fetching the server snapshot fails, no resolution is applied.
- Older remote journal entries are skipped when the local entity version is already newer/equal, avoiding a resolved local rebase being blocked by older events in the pull journal.

## 2. Local audit instrumentation

Player and record repositories append local audit events alongside their data change transaction. Events cover player identity changes, archive/restore, record creation, player assignment/removal, match stats, scoring rules, conflict decisions, successful report exports and backup/restore.

The logger permits a limited metadata key set and redacts phone-number-like values. Audit records do not store the player's mobile number. Local audit and remote server security logs are displayed in separate sections.

## 3. Correctness refinement

Player-slot assignment audit now captures the slot's previous player ID before changing the slot, rather than reading the already-updated slot as the old value. Re-selecting the same player does not create a false assignment audit event.

## 4. Checks and build/deployment boundary

- Backend Python syntax compilation passed.
- Backend schema tests: 6 passed.
- The remaining backend tests could not be collected because `aiosqlite` is not installed in this offline environment.
- Kotlin parser scan found no syntax/parser diagnostics, but Kotlin semantic compilation is inconclusive because the Android/AndroidX/Compose/Room classpath is not installed.
- No Gradle/Android SDK is installed here, so no APK was compiled and no Android device test was run.

The source package is prepared for opening in Android Studio, but it is not a verified APK. Complete Android/KSP compile, device tests, provider integration tests and deployment validation before live use.
