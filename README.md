# ZULFIQAR E SPORTS — Integrated Master Source (Phases 1–9)

**Source version:** `0.11.0-final-integration`  
**Android package:** `com.zulfiqaresports.app`  
**Room database schema:** `7`

ZULFIQAR E SPORTS is an admin-only Android database collector and automatic performance calculator. It is not a Free Fire room/tournament control app. The administrator runs the game externally and manually enters player and match data.

## 1. Project layout

```text
ZULFIQAR-E-SPORTS-MASTER/
├── ZULFIQAR-E-SPORTS/
│   ├── app/                       # Kotlin + Jetpack Compose Android app
│   │   ├── src/main/java/         # UI, Room, calculator, export, sync and security
│   │   ├── src/test/java/         # JVM unit-test sources
│   │   └── schemas/               # Room schema notes
│   ├── build.gradle.kts
│   ├── settings.gradle.kts
│   └── gradle.properties
├── backend/                       # Python FastAPI sync and admin-security gateway
└── docs/                           # Phase integration and API documentation
```

## 2. Included application functionality

### Player and record collection
- Local Room/SQLite player registry.
- Unique Free Fire UID validation and player search.
- New record with exactly 48 slots.
- Existing player selection or adding a new player.
- Replacement history.
- Kills, damage, survival seconds and optional BOOYAH fields.
- Configurable scoring weights; default 50/30/20.
- Per-record ranking and lifetime player totals.
- BOOYAH is informational and does not automatically determine ranking.

### Results and exports
- Final 48-player ranking view.
- PNG and PDF result export using Android's Storage Access Framework.
- Public report model contains display name, UID and match performance only.
- Public reports exclude mobile numbers and private accounting fields.

### Database sync
- Room outbox journal is connected to player, record, slot-history, scoring and match-stat writes.
- `RoomLocalSyncStore` maps app Room rows to sync events and applies remote changes transactionally.
- App runtime creates the sync repository after a valid admin session and schedules WorkManager sync.
- Sync pushes preserve event order and original device identity (including events restored from a backup), supporting the server's idempotency ledger.
- Firebase/Firestore, MongoDB and PostgreSQL connectors run through the FastAPI gateway; credentials stay on the server.
- SQLite remains the on-device source of truth.
- Conflicting edits are held rather than silently overwritten. Owner/Administrator can open the in-app Sync Conflict Review screen and explicitly choose **Use Server** or **Keep Local**. Use Server applies the latest authoritative server snapshot; Keep Local rebases the current local row on the latest server version and enqueues a fresh change. Each decision is locally audit-logged. The screen masks player phone numbers.

**Privacy note:** the player sync payload includes the mobile number field. When a cloud provider is enabled, this personal data is sent over the authenticated HTTPS gateway and replicated to that provider. Enable cloud replication only with private provider access controls and appropriate account security. Public PNG/PDF reports never include phone numbers.

### Admin login and permissions
- HTTPS server URL stored locally.
- First-time Owner Setup screen uses the one-time server bootstrap token; the token is not persisted by the app.
- Admin login/session token is stored encrypted using Android Keystore.
- Owner, Administrator, Results Editor and Read Only role model.
- Backend validates protected API permissions.
- Database connection management and provider retry controls are restricted to roles with permission.
- Local activity log records player create/update/archive/restore, record creation, player-slot assignment/replacement, kills/damage/survival/BOOYAH edits, scoring rule changes, conflict choices, PNG/PDF exports and backup create/restore. Sensitive phone-like values are redacted from audit metadata.

### Encrypted backup and restore
- Portable `.zfqbackup` file format.
- AES-256-GCM authenticated encryption and PBKDF2-HMAC-SHA256 key derivation.
- Includes players, records, all 48 slots per record, history, scoring, local audit rows and sync metadata/outbox events.
- Excludes server access tokens and admin passwords.
- Backup inspection validates format, checksum, relationships, UID uniqueness, slot count, stats, scoring weights and pending sync queue before restore.
- Restore replaces the local Room tables in one SQLite transaction; a failed transaction rolls back. A successful restore replaces current local data. Create and retain a separate backup before restoring when you need a post-restore rollback option.
- Backup is tied to its passphrase; losing the passphrase means the backup cannot be decrypted.

## 3. Android build configuration

- Kotlin + Jetpack Compose + Material 3
- Android Gradle Plugin: `9.6.0`
- Gradle: `9.8.2`
- Kotlin Compose plugin: `2.4.20`
- KSP: `2.3.12`
- Room: `2.8.5`
- Lifecycle: `2.11.1`
- Compose BOM: `2026.09.00`
- JDK: `17`
- `minSdk = 26` (Android 8.0+; Android 8.1 is within range)
- `compileSdk = 37`
- `targetSdk = 36`

AGP 9.6.0's official compatibility table specifies Gradle 9.8.2, JDK 17 and maximum API level 37. The selected Kotlin Compose plugin version is supported by that AGP line. The current Compose BOM is pinned to 2026.09.00 to remain on the API-37 compile target; the newer November 2026 Compose release requires compileSdk 37.1. Review this before upgrading the BOM. See the official AGP compatibility and Compose release documentation linked below.

### Open and build

1. Install Android Studio and JDK 17.
2. Install Android SDK Platform 37 and matching Build Tools.
3. Open the `ZULFIQAR-E-SPORTS/` directory as a Gradle project.
4. Allow Android Studio to resolve the declared plugins and libraries.
5. Run `app > Tasks > build > assembleDebug` or the `test` task.
6. Resolve any first-time SDK/licensing prompts inside Android Studio.

No APK is included in this ZIP. The source-generation workspace did not have Android SDK or Gradle available, so the Android project has **not** been compiled or device-tested here. The archive also does not include a Gradle wrapper JAR; use Android Studio's configured Gradle installation or generate a wrapper from Gradle 9.8.2 after opening the project.

## 4. FastAPI backend setup

Use Python 3.11+ and persistent writable storage. From the `backend/` directory:

```bash
python -m venv .venv
# Windows: .venv\Scripts\activate
# Linux/macOS: source .venv/bin/activate
python -m pip install -r requirements.txt
cp .env.example .env
```

Configure secrets in the hosting platform's secret manager or protected environment, not in the Android app:

- `ZULFIQAR_SETUP_TOKEN` — random one-time Owner bootstrap token.
- `SECURITY_JWT_SECRET` — random secret of at least 32 bytes.
- `REQUIRE_HTTPS=true` — keep enabled in production.
- `ALLOWED_HOSTS` — exact API hostname(s), not `*`.
- `SYNC_GATEWAY_DB` and `ADMIN_SECURITY_DB` — persistent file paths.
- Firebase: `FIREBASE_PROJECT_ID` and server-side Application Default Credentials / `GOOGLE_APPLICATION_CREDENTIALS`.
- MongoDB: `MONGODB_URI` and optional `MONGODB_DATABASE`.
- PostgreSQL: `POSTGRES_DSN` using `postgresql+asyncpg://...`.

Then run locally:

```bash
python run.py
```

For production, deploy behind HTTPS, configure trusted proxy handling, restrict allowed hosts, mount persistent storage, and keep provider/database credentials in the hosting platform's secret manager. The included Dockerfile listens on port 8000; mount `/var/lib/zulfiqar` as persistent storage.

### First Owner setup

1. Deploy the FastAPI backend and save its HTTPS base URL in the app's Settings.
2. Set a strong `ZULFIQAR_SETUP_TOKEN` on the server.
3. Open Settings → Admin Security → Admin Login → **First-time Owner Setup**.
4. Enter the one-time setup token, owner username and password (12+ characters).
5. After success, return to Admin Login and sign in with the new Owner account.
6. Remove/rotate the one-time setup secret from the deployment environment after bootstrap. The backend also rejects a second bootstrap after the first owner exists.

## 5. Verification status

Checks performed for this integration update:

- Backend Python `compileall` for application and tests: **passed**.
- `python -m pytest -q tests/test_schemas.py`: **6 passed**.
- Other backend tests: **not collected** because `aiosqlite` is unavailable in this offline environment; that dependency is declared in `requirements.txt`.
- Kotlin source parser scan: **no parser/syntax diagnostics found**; compiler semantic checks remain inconclusive because Android/AndroidX/Compose/Room dependencies are unavailable. This is not an Android compilation.
- Android Gradle build / Room KSP compile: **not run** (Gradle and Android SDK unavailable here).
- Android device tests: **not run**.
- Real Firebase, MongoDB or PostgreSQL connections: **not tested**.
- Encrypted backup/restore on a physical device: **not tested**.

Treat this as an integrated source package, not a verified APK or production deployment.

## 6. Final integration status and remaining verification

The source-side Phase 9 work is integrated in this archive:

- In-app conflict review with explicit **Keep Local** / **Use Server** choices.
- Server snapshot endpoint restricted to Owner/Administrator.
- Local audit instrumentation for player, record, slot assignment/replacement, match-stat, scoring, sync-conflict, report export and backup/restore actions.
- Audit metadata allowlist and phone-like digit redaction.
- Master source version `0.11.0-final-integration`; Android `versionCode = 11`.

Still required before production use:

1. Build with Android Studio/Gradle, resolve any KSP/Compose compile errors and run JVM/instrumentation tests.
2. Execute Room migrations from each supported prior schema on copies of real databases.
3. Test conflict handling, offline retries, backup/restore and two-device sync on physical Android devices.
4. Test Firebase, MongoDB and PostgreSQL against real configured services and verify provider security/rules.
5. Review server deployment settings, persistent volumes, HTTPS, secrets, backups and restore procedure.

## 7. Explicit scope exclusions

- No player-facing app or player login.
- No room creation/management, match scheduling, live game control or Free Fire server integration.
- No stake collection, pooled contribution, prize-pool distribution or payout workflow.
- No Google Play publishing setup.

## Official dependency references

- [AGP 9.6.0 release notes and compatibility](https://developer.android.com/build/releases/agp-9-6-0-release-notes)
- [Compose BOM setup and versions](https://developer.android.com/develop/ui/compose/bom)
- [Compose November 2026 release notes](https://developer.android.com/blog/posts/jetpack-compose-november-2026-release)
- [Room release notes](https://developer.android.com/jetpack/androidx/releases/room)
- [Lifecycle release notes](https://developer.android.com/jetpack/androidx/releases/lifecycle)
