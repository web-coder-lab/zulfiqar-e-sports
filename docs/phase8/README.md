# ZULFIQAR E SPORTS — Phase 8
## Backup, administrator security, role permissions, and audit history

Phase 8 advances the Phase 7 FastAPI gateway with individual administrator accounts, role-based authorization, encrypted portable backup primitives, Android Keystore secret storage, and append-only audit events.

> **Project status and integration boundary:** This ZIP contains the Phase 7 FastAPI backend and Android sync client carried forward with Phase 8 security changes and add-on source. The final merged Phase 1–5 Android project was not available in this workspace. Therefore the Android files are not claimed to be integrated into the full app or APK. The backup codec/repository are functional components, but the host-specific `BackupSnapshotSource` and `BackupRestoreTarget` must be implemented against the actual Phase 1–5 Room database and attachments. No guessed destructive restore implementation is included.

## What is included

### Android source

- `security/access/AdminRole.kt` — Owner, Administrator, Results Editor, and Read Only role model with permission matrix and local permission guard.
- `security/api/AdminSecurityApiClient.kt` — login, current-session lookup, own-password change, administrator listing/creation/updates, password reset, audit read, logout; bearer tokens are stored through encrypted Keystore storage.
- `security/api/KeystoreSyncTokenProvider.kt` — adapter that lets the included Phase 7 sync API use the same protected Phase 8 session token.
- `sync/` — Phase 7 Android sync API, Room outbox, repository, worker and database-connection settings screen are included so the Keystore token adapter has its referenced source.
- `security/crypto/AndroidKeystoreSecretStore.kt` — AES-GCM encrypted storage of small secrets using a non-exportable Android Keystore key.
- `security/backup/EncryptedBackupCodec.kt` — portable encrypted `.zfqbackup` format using PBKDF2-HMAC-SHA256 (310,000 iterations) to derive an AES-256-GCM key, per-file SHA-256 manifest checks, path validation, and bounded archive sizes.
- `security/backup/EncryptedBackupRepository.kt` — SAF-URI-based export, non-mutating backup inspection, and explicit-confirmation restore application.
- `security/backup/BackupScreen.kt` — backup/restore UI surface with password confirmation for new backups.
- `security/audit/` — Room entity, insert/read-only DAO, and metadata allowlisted audit logger.
- `security/PrivateScreenPolicy.kt` — screenshot/recents protection request, phone masking, and Android 13+ clipboard-sensitive marking.
- `security/ui/AdminLoginScreen.kt` and `AdminAccountsScreen.kt` — sign-in and owner account-management UI surfaces.
- `security/ui/AdminAccessScreen.kt` — current-role and permission summary UI.
- `security/ui/AdminAuditScreen.kt` — security audit feed display for roles allowed to view it.
- Android unit tests for backup round-trip, wrong-password rejection, and ciphertext tampering.

### FastAPI backend

The Phase 7 FastAPI backend is included and updated with:

- One-time Owner bootstrap via `ZULFIQAR_SETUP_TOKEN`.
- Individual username/password admin accounts.
- Scrypt password hashing with random salts.
- Eight-hour signed HMAC-SHA256 access tokens, checked against server-side session rows on every request.
- Server-side role refresh and immediate account-disable/session-revoke effects.
- Four roles: `owner`, `administrator`, `results_editor`, `read_only`.
- Login lockout after five invalid password attempts for 15 minutes per username.
- Owner-only administrator management; owner cannot be duplicated or demoted through the ordinary admin API.
- Append-only security audit table enforced by SQLite triggers against update/delete.
- Audit entries for bootstrap, login/logout, administrator changes, provider tests/connect/disconnect, sync pushes, and retry operations. Audit metadata is allowlisted; passwords, access tokens, provider credentials, and raw player payloads are not logged.
- HTTPS enforcement for authenticated requests and login/bootstrap when `REQUIRE_HTTPS=true`; only the ASGI scheme after trusted-proxy processing is accepted, not an arbitrary client-supplied forwarding header.
- Host allowlisting through `ALLOWED_HOSTS`.

## Role matrix

| Permission | Owner | Administrator | Results Editor | Read Only |
|---|---:|---:|---:|---:|
| View records/players | Yes | Yes | Yes | Yes |
| Edit players and match statistics | Yes | Yes | Yes | No |
| Finalize results | Yes | Yes | Yes | No |
| Export public results | Yes | Yes | Yes | Yes |
| Export private reports | Yes | Yes | No | No |
| Create and restore backup | Yes | Yes | No | No |
| Manage database connections | Yes | Yes | No | No |
| Manage administrator accounts | Yes | No | No | No |
| Read security audit history | Yes | Yes | No | No |

The Android permission guard is for UI/use-case safety. The server is authoritative and enforces its own role checks. Do not make a permission decision using only a local preference or role string.

## Backend setup

Use Python 3.11+ and a persistent filesystem. From the `backend/` folder:

```bash
python -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt
cp .env.example .env
```

Generate two independent random secrets on the server (do not paste them into source code or an APK):

- `ZULFIQAR_SETUP_TOKEN`: one-time owner bootstrap secret.
- `SECURITY_JWT_SECRET`: at least 32 random bytes used to sign access tokens.

Set the following environment values using your hosting provider's secret/environment settings:

```text
ADMIN_SECURITY_DB=/var/lib/zulfiqar/admin_security.sqlite3
SYNC_GATEWAY_DB=/var/lib/zulfiqar/sync_gateway.sqlite3
ZULFIQAR_SETUP_TOKEN=<one-time-random-secret>
SECURITY_JWT_SECRET=<at-least-32-random-bytes>
REQUIRE_HTTPS=true
ALLOWED_HOSTS=your-api-host.example
```

Also configure only the cloud database providers you actually use. Firebase service-account material, MongoDB URI, PostgreSQL DSN, admin credentials, and JWT/setup secrets must remain on the server.

Run the gateway (load `.env` before import):

```bash
uvicorn --env-file .env --proxy-headers --forwarded-allow-ips=<trusted-proxy-addresses> app.main:app --host 0.0.0.0 --port 8000
```

Set `--forwarded-allow-ips` to the actual trusted reverse-proxy addresses for the deployment; do not use `*` for an internet-facing service. If TLS terminates directly in Uvicorn, omit proxy headers and use HTTPS at the server.

### First owner bootstrap

Send the bootstrap request once over HTTPS, using a password of at least 12 characters:

```bash
curl --fail-with-body -X POST 'https://your-api-host.example/v1/security/bootstrap' \
  -H 'Content-Type: application/json' \
  -H 'X-Setup-Token: <one-time-random-secret>' \
  -d '{"username":"owner_account","password":"<strong-unique-password>"}'
```

After successful bootstrap:

1. Remove `ZULFIQAR_SETUP_TOKEN` from the running environment or rotate it to an unused secret. Bootstrap can only succeed while the admin table is empty.
2. Set `ZULFIQAR_ADMIN_TOKEN` empty/disabled after you have verified the Owner login. That variable remains as a backward-compatible owner-level emergency token for the old Phase 7 flow; while enabled, anyone who has it has Owner-level access.
3. Sign in through `/v1/security/login`. Store the returned token only using Android Keystore-backed storage.
4. Create separate Administrator, Results Editor, and Read Only accounts as needed.

Login returns a bearer token valid for eight hours. Sessions can be revoked by logout, account disable, or administrator password reset. There is no refresh token in this phase; the admin signs in again after expiry.

## API endpoints

All endpoints use JSON. Except `/health`, `/v1/security/bootstrap`, and `/v1/security/login`, require `Authorization: Bearer <access-token>`.

| Method | Endpoint | Access |
|---|---|---|
| POST | `/v1/security/bootstrap` | One-time setup token + HTTPS |
| POST | `/v1/security/login` | Username/password + HTTPS |
| GET | `/v1/security/me` | Any active role |
| POST | `/v1/security/logout` | Any active role |
| POST | `/v1/security/me/password` | Any active role; current password required |
| GET | `/v1/security/admins` | Owner |
| POST | `/v1/security/admins` | Owner |
| PATCH | `/v1/security/admins/{admin_id}` | Owner |
| POST | `/v1/security/admins/{admin_id}/reset-password` | Owner |
| GET | `/v1/security/audit?limit=100` | Owner, Administrator |
| GET | `/v1/providers` | Any active role |
| POST | `/v1/providers/{provider}/test` | Owner, Administrator |
| POST | `/v1/providers/{provider}/enable` | Owner, Administrator |
| POST | `/v1/providers/{provider}/disable` | Owner, Administrator |
| POST | `/v1/sync/push` | Owner, Administrator, Results Editor |
| GET | `/v1/sync/pull` | Any active role |
| GET | `/v1/sync/status` | Any active role |
| POST | `/v1/sync/retry` | Owner, Administrator |

## Encrypted backup format

- Container magic: `ZFSB`, format version 1.
- Key derivation: PBKDF2-HMAC-SHA256 with 310,000 iterations, random 16-byte salt, AES-256 key.
- Encryption: AES-256-GCM, random 12-byte nonce and 128-bit authentication tag.
- Integrity: GCM authentication for the whole archive plus SHA-256 digests in a manifest for every entry.
- Allowed archive roots: `database/`, `attachments/`, `reports/`; path traversal and absolute paths are rejected.
- Size limits: 128 MiB total and 64 MiB per entry.
- Password/passphrase: minimum 12 characters. The passphrase is portable and must be saved securely by the owner; losing it means the backup cannot be decrypted.

The app-specific database snapshot and restore adapter are intentionally not guessed. The codec rejects directory entries, path traversal, duplicate names, omitted manifest entries, unknown archive roots, too many files, and over-limit expanded payload sizes. Before implementing them, inspect the actual Room database and decide which attachments belong in a portable backup. Restore is deliberately two-step: `inspectBackup()` decrypts and validates without mutation; the host then shows the backup/schema summary and asks the admin to confirm; `applyRestore(backup, confirmed=true)` performs the restore only after that confirmation. The `BackupRestoreTarget` must create a pre-restore backup, pause writes and background sync, apply through a transaction/staged swap, reopen the database, and verify records before resuming. A wrong-schema backup must be rejected without mutating current data.

## Android integration

Copy `android/src/main/java/com/zulfiqaresports/app/security/` into the real Android source tree. Add the audit entity to the existing Room database and add an explicit migration from its actual current schema version using `android/integration/ROOM_AUDIT_TABLE_MIGRATION.sql.txt`. Do not assume a database version: Phase 1–5 merged source was not present here.

For backup file selection, use Android Storage Access Framework (`CreateDocument` and `OpenDocument`) and pass the chosen `Uri` to `EncryptedBackupRepository`. Do not request broad storage permissions for this workflow. Implement `BackupSnapshotSource` and `BackupRestoreTarget` against the real app schema as described in `android/integration/ROOM_MIGRATION_AND_SETUP.md`.

Store login tokens with `AndroidKeystoreSecretStore`; never store them in plain text, local backup files, public logs, or clipboard. **This phase does not encrypt the live Room/SQLite database at rest.** Android's app sandbox still provides app-level isolation, but device/root-level extraction is a separate threat; use a vetted SQLCipher-compatible Room driver and a separately tested migration if full local-database encryption is required. `FLAG_SECURE` is best-effort protection for normal screenshot/recents surfaces, not a guarantee against every capture method or compromised devices. Android 8.1 has no system-wide equivalent of Android 13's clipboard-sensitive preview flag, so copied private numbers can still be exposed by older clipboard implementations.

## Verification performed in this workspace

- Python syntax compilation: performed for the backend source tree.
- 19 backend security/schema/API tests: passed using a local SQLite compatibility adapter for the unavailable `aiosqlite` package. The workspace did not have the `aiosqlite` package installed and outbound package installation was unavailable, so the actual `aiosqlite` runtime/FastAPI startup was not exercised here.
- Android Gradle build, Kotlin compilation, APK generation, and physical-device tests: not performed because this workspace has no Android SDK/Gradle project for the merged app.
- Real HTTPS login, bootstrap, admin creation, and remote deployment: not performed; these require the user's server and secrets.

This ZIP is source code, not a verified APK or a claim that the entire multi-phase Android app is already integrated.
