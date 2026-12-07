# Phase 7 Sync API Contract

Every authenticated route below requires `Authorization: Bearer <ZULFIQAR_ADMIN_TOKEN>` and HTTPS.

## Push request

```json
{
  "deviceId": "android-device-id",
  "changes": [
    {
      "changeId": "stable-unique-change-id",
      "deviceId": "android-device-id",
      "entityType": "match_stat",
      "entityId": "stable-stat-row-id",
      "baseVersion": 0,
      "version": 1,
      "operation": "UPSERT",
      "payload": {
        "playerId": "player-id",
        "recordId": "record-id",
        "kills": 6,
        "damage": 1100,
        "survivalSeconds": 760,
        "booyah": false
      },
      "createdAtEpochMillis": 1765000000000
    }
  ]
}
```

The actual fields are constrained by `backend/app/schemas.py`; unknown keys are rejected. A successful response returns `acceptedChangeIds`, `conflicts`, `providerFailures`, and `gatewayDurable`.

## Pull response

```json
{
  "changes": [],
  "cursorNext": 0,
  "hasMore": false
}
```

A client should apply all changes from a page idempotently and save `cursorNext` only after the page is committed locally.

## Read the current entity snapshot (admin conflict review)

`GET /v1/sync/entity/{entity_type}/{entity_id}` is restricted to `owner` and `administrator` roles. The client uses it only after a push conflict and again immediately before an admin chooses a resolution. The response contains the current entity head version and the latest durable change:

```json
{
  "version": 3,
  "change": {
    "changeId": "latest-change-id",
    "deviceId": "origin-device-id",
    "entityType": "player",
    "entityId": "player-id",
    "baseVersion": 2,
    "version": 3,
    "operation": "UPSERT",
    "payload": {
      "displayName": "Player One",
      "freeFireUid": "123456789",
      "mobileNumber": "0300...",
      "archived": false,
      "createdAt": 1765000000000,
      "updatedAt": 1765000100000
    },
    "createdAtEpochMillis": 1765000100000
  }
}
```

The endpoint returns `404` when the entity has no server head and `403` for roles other than Owner/Administrator. This endpoint contains full player payload data, including the registered mobile number; keep it behind HTTPS and do not expose its raw response in UI logs or public reports. The Android conflict screen displays a masked mobile value only.

## Conflict resolution semantics

- **Use Server:** re-fetch the latest server snapshot, transactionally apply that snapshot to the local Room row, and mark the local queued versions of that entity as `RESOLVED`.
- **Keep Local:** re-fetch the current server version, mark earlier local queued versions as `RESOLVED`, update the local entity base version, and enqueue the current local row as a new change based on that server version.
- The client does not choose a winner automatically. A failed snapshot fetch leaves both values unchanged and keeps the conflict unresolved.
- The pull cursor is not advanced when a remote change cannot safely be applied. Once the conflict is resolved, sync can retry the blocked pull page.
