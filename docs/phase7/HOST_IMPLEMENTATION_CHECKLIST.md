# Host app integration checklist

Phase 7 is an add-on because the exact Phase 1–5 Room entities and database builder are not present in this package.

## Required Room adapter behavior

Implement `LocalSyncStore` against the actual app database:

- `pendingChanges(limit)`: map local outbox rows with state `PENDING` to `SyncChange` in stable creation order.
- `markAccepted(ids)`: in a Room transaction, set those outbox rows to `SYNCED`.
- `markConflict(conflict)`: set the row to `CONFLICT` and persist the server's current version/reason in an appropriate conflict table or fields.
- `applyRemoteChange(change)`: use `changeId` as an idempotency key; apply only a newer version; do not create a new outgoing outbox event for a remote change.
- `currentCursor()` and `saveCursor(cursor)`: persist one cursor per admin workspace/device. Advance it only after all changes in the page have been applied successfully.

## Local-write transaction

Every local edit should update its normal entity row, increment the entity version, and insert its outbox row in the same Room transaction. If the app crashes, either both are committed or neither is.

## Application startup

Build the real API client and Room adapter from the host `Application` class, then assign:

```kotlin
SyncRuntime.repository = SyncRepository(apiClient, roomSyncStore, stableDeviceId)
SyncWorkScheduler.schedulePeriodic(this)
```

Use a stable random device ID persisted securely for this installation. Inject an admin token through `SyncTokenProvider`; never write the real token into code or Gradle files.

## Remote apply rules

Remote change application must:

1. check `changeId` has not already been applied;
2. compare incoming entity version to the local entity version;
3. apply the change and applied-change marker in one transaction;
4. avoid creating another outbox change from that remote apply;
5. commit cursor only after the full page has been applied.

A local edit that conflicts with a newer server version must be preserved for admin review; do not auto-select a winner based only on device clock timestamps.
