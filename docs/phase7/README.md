# ZULFIQAR E SPORTS — Phase 7
## Multi-database synchronization (SQLite + Firebase + MongoDB + PostgreSQL)

Phase 7 adds the Android sync client, Room outbox table, persistent WorkManager scheduling, database-connection settings UI, and a Python/FastAPI sync gateway with cloud-provider adapters.

> **Package status:** This is an independent Phase 7 add-on package. The Phase 1–5 merged Android project was not available in the workspace, so this source is not claimed to be merged into or compiled with the full app. Phase 6 was available as a separate feature package, but it is not modified by this phase.

## Architecture

```text
Android device A                         Android device B
┌───────────────────────┐                ┌───────────────────────┐
│ Room / SQLite         │                │ Room / SQLite         │
│ Local source of truth │                │ Local source of truth │
│ Sync outbox + cursor  │                │ Sync outbox + cursor  │
└───────────┬───────────┘                └───────────┬───────────┘
            │ HTTPS + admin auth                     │ HTTPS + admin auth
            └──────────────────┬────────────────────┘
                               ▼
                  ┌───────────────────────────┐
                  │ FastAPI Sync Gateway      │
                  │ Durable SQLite journal    │
                  │ Version/conflict checks   │
                  │ Idempotent delivery queue │
                  └─────┬─────────┬───────────┘
                        │         │
             ┌──────────┘         └──────────┐
             ▼                              ▼
       Firestore                         MongoDB
             └──────────────┬───────────────┘
                            ▼
                        PostgreSQL
```

SQLite on each Android device remains the offline-first local store. The gateway's own SQLite file is a durable server-side journal/outbox, not a replacement for the phone's database. Enabled cloud providers receive both an immutable change log and a version-checked latest-entity snapshot. Devices pull through the gateway, not by connecting directly to cloud database credentials.

## Included source

### Android Kotlin source

- `sync/model/SyncModels.kt` — portable change, status, conflict, and summary models.
- `sync/api/SyncApiClient.kt` — HTTPS API client, provider status, connect/disconnect, test, push, pull, and retry calls.
- `sync/data/SyncQueueEntity.kt` and `SyncQueueDao.kt` — Room outbox with pending, synced, and conflict states.
- `sync/data/SyncRepository.kt` — push/pull orchestration and host-app local-store contract.
- `sync/worker/SyncWorker.kt` and `SyncWorkScheduler.kt` — retryable background work and manual Sync Now scheduling.
- `sync/ui/DatabaseConnectionsScreen.kt` — SQLite/Firebase/MongoDB/PostgreSQL connection screen.
- `android/integration/DEPENDENCIES.gradle.kts.txt` — required dependency additions.
- `android/integration/RoomMigration_4_5.kt.txt` — Room migration example for the previously planned DB version 4.

### FastAPI server

- `backend/app/main.py` — authenticated API routes.
- `backend/app/ledger.py` — durable local journal, version heads, provider outbox, delivery status.
- `backend/app/schemas.py` — strict sync payload validation.
- `backend/app/providers/` — Firestore, MongoDB Async, and PostgreSQL/SQLAlchemy adapters.
- `backend/tests/test_schemas.py` — payload and version validation tests.
- `backend/.env.example` — server-only environment variable template.

## Supported synchronized entities

The server accepts only these entity types and fields:

| Entity | Allowed fields |
|---|---|
| `player` | `displayName`, `freeFireUid`, `mobileNumber`, `archived` |
| `record` | `recordName`, `status`, `createdAt` |
| `match_stat` | `playerId`, `recordId`, `kills`, `damage`, `survivalSeconds`, `booyah` |
| `scoring_rule` | `killsWeight`, `damageWeight`, `survivalWeight` |

Financial contribution, stake, entry-fee, prize-pool, and payout fields are deliberately not part of this sync contract. Player mobile numbers are private fields: send them only over HTTPS to an authenticated server, restrict database access, and never add them to public reports.

## Conflict and retry behavior

- Every local change has a globally unique `changeId` and `entityId`.
- Each entity update carries `baseVersion` and `version = baseVersion + 1`.
- Duplicate delivery with identical content is idempotently accepted.
- Reusing a `changeId` with different content is rejected.
- If server version differs from `baseVersion`, the change is returned as a conflict and should stay in the local conflict queue for manual review.
- Deletes are tombstones (`DELETE` with an empty payload); they do not silently erase history.
- The gateway first commits accepted changes to its own persistent SQLite journal, then attempts provider replication. The Android outbox can be cleared after gateway acceptance; cloud provider failures remain visible and retryable on the server.
- Enabling a provider backfills the existing journal. Disabling stops future replication and **does not delete** data already written to that provider.

This is controlled fan-out, not unrestricted multi-master replication. Do not allow each cloud database to independently become a write master.

## Backend setup

Use Python 3.11+ on the server. Create a persistent directory for `SYNC_GATEWAY_DB`; ephemeral filesystem deployments can lose the sync journal on restart/redeploy.

```bash
cd backend
python -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt
cp .env.example .env
```

Set a long random `ZULFIQAR_ADMIN_TOKEN`. Configure only the providers that will be used:

- **Firebase:** `FIREBASE_PROJECT_ID` and server-side Application Default Credentials or `GOOGLE_APPLICATION_CREDENTIALS`.
- **MongoDB:** `MONGODB_URI` and optional `MONGODB_DATABASE`.
- **PostgreSQL:** `POSTGRES_DSN`, normally in the form `postgresql+asyncpg://...`.

Never put Firebase service-account JSON, MongoDB URI, PostgreSQL password, or the admin token in the Android APK, source repository, screenshots, or public logs. Use TLS/HTTPS at the public server endpoint. Set `REQUIRE_HTTPS=true` behind a trusted HTTPS reverse proxy that sets `X-Forwarded-Proto: https`.

Run locally:

```bash
uvicorn app.main:app --host 127.0.0.1 --port 8000
```

Production deployment must mount a durable volume at the path configured by `SYNC_GATEWAY_DB`, provide environment variables through the host's secret manager, and expose the API only over HTTPS.

## Android integration steps

1. Copy `android/src/main/java/com/zulfiqaresports/app/sync/` into the matching application source tree.
2. Add the dependencies listed in `android/integration/DEPENDENCIES.gradle.kts.txt` using the host project's existing version catalog/build conventions. WorkManager `2.12.0` is used here; it requires `compileSdk` 33+ and supports the app's planned API 26+ minimum.
3. Add the `sync_queue` entity and DAO to the host Room database. The migration example assumes host database version 4 and upgrades it to 5. **Check the actual schema version before using it.**
4. Implement `LocalSyncStore` against the real Phase 1–5 entities. It must:
   - load pending outbox events in order;
   - mark accepted IDs as synced;
   - preserve conflicts instead of discarding them;
   - apply pulled changes idempotently inside Room transactions;
   - save the server cursor only after a page has been applied successfully.
5. When a local player/record/stat/scoring rule is changed, write the local Room row and its outbox change in one Room transaction. Do not synthesize outbox rows later by scanning records.
6. Create `SyncApiClient` with the HTTPS gateway URL and a `SyncTokenProvider` that reads an authenticated token from Android Keystore-backed secure storage. The token must not be hard-coded.
7. Set `SyncRuntime.repository` from the app's `Application.onCreate()` after building the Room-backed local store and API client. Then call `SyncWorkScheduler.schedulePeriodic(context)`.
8. Connect the Settings screen's callbacks to `SyncApiClient.testProvider`, `setProviderEnabled`, `providerStatuses`, `retryPending`, and `SyncWorkScheduler.syncNow`.

The `LocalSyncStore` implementation cannot be completed safely until the real Phase 1–5 Room entities and DAO names are available. The interface is intentional; it is not a fake implementation.

## API endpoints

All `/v1/*` endpoints require `Authorization: Bearer <admin token>`.

- `GET /v1/providers` — connection state, enabled state, pending/failed delivery counts.
- `POST /v1/providers/{firebase|mongodb|postgresql}/test` — check configured connection.
- `POST /v1/providers/{...}/enable` — test, enable, and backfill journal history.
- `POST /v1/providers/{...}/disable` — stop replication without deleting remote data.
- `POST /v1/sync/push` — push up to 200 local changes.
- `GET /v1/sync/pull?cursor=0&limit=200` — read journal events after a cursor.
- `GET /v1/sync/status` — gateway cursor and provider status.
- `POST /v1/sync/retry` — retry up to 100 pending/failed cloud deliveries per enabled provider. The Android sync repository calls this during normal sync as well as the Settings screen's Retry Failed action.
- `GET /health` — basic process health; no database credential details are exposed.

## Validation performed in this package

The Python schema tests cover allowed entity types/fields, version increments, device identity matching, delete payload shape, and rejection of financial contribution fields. Python syntax compilation is also intended as a local static check.

Not performed here: connection to the user's Firebase/MongoDB/PostgreSQL projects, Android Gradle build, APK generation, device test, or full integration with Phase 1–6. Those require the actual project source, server credentials, and an Android build environment.
