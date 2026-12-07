# Phase 8 Android integration guide

This phase is an Android/Kotlin add-on. It cannot safely guess the real Phase 1–5 Room database name, existing schema version, DAOs, or admin login flow because the merged Phase 1–5 project has not been supplied in this workspace.

## Add the files

Copy `android/src/main/java/com/zulfiqaresports/app/security/` into the matching application source tree.

The app already needs Room, Kotlin coroutines, and Jetpack Compose from earlier phases. No additional third-party cryptography library is used; backup encryption uses Android/Java AES-GCM and PBKDF2 APIs. This source targets the planned minSdk 26 (Android 8.0+) and is compatible in API level with Android 8.1.

## Add the audit table

Add `AdminAuditLogEntity` to the host Room `@Database(entities = [...])`, add `AdminAuditLogDao` to the database accessors, and increment the actual database version. Write an explicit migration from the real previous version; do not copy a guessed migration number. The table has append-only DAO operations (insert and read only). Do not add normal update/delete methods.

## Backup host adapter

Implement `BackupSnapshotSource` using a consistent snapshot of the actual app data. The backup must include the SQLite data or a complete, schema-versioned portable export under `database/`, plus selected attachments under `attachments/` if required. Never put access tokens, Firebase service-account files, passwords, or cloud database secrets in a backup.

Implement `BackupRestoreTarget` in two stages:

1. `validate()` verifies schema compatibility, expected entries, database integrity, attachment paths, and record counts without changing live data. The repository calls this during `inspectBackup()`.
2. `restore()` first creates a fresh pre-restore backup, pauses background sync/workers and database writes, applies the staged data in a Room transaction or an atomic database-file swap, reopens the database, then resumes workers. The host calls this only through `applyRestore(decodedBackup, confirmed = true)` after showing a summary and asking for a separate confirmation.

Require `AdminPermission.RESTORE_BACKUP` for both inspection and application. Keep a previous backup until successful verification.

Use Android Storage Access Framework contracts (`ActivityResultContracts.CreateDocument` and `OpenDocument`) for file selection. Pass the returned `Uri` to `EncryptedBackupRepository`. Do not request broad storage permissions just to save a user-selected backup.

## Secure token storage

Use `AndroidKeystoreSecretStore` for the Phase 7 session token and other small secrets. Do not persist secrets in plain SharedPreferences, Room, logs, clipboard, or backup files. The keystore key is device-bound and will not travel with a portable backup.

## Role checks

Resolve the current role only from a valid authenticated session response. Before each sensitive operation call `AuthorizationGuard.require(role, permission)`. UI hiding/disabled buttons are usability measures only; the FastAPI server must also enforce the same permission. Never let a local setting grant a higher role.

## Private views and phone numbers

Call `PrivateScreenPolicy.enable(activity)` while private phone/accounting views are visible, and restore the prior window flag when leaving. Mask numbers by default and reveal/copy only after an authorized action. Android 13+ clipboard sensitive metadata is supported by the host implementation; older Android versions cannot promise that clipboard previews are hidden.

`FLAG_SECURE` reduces standard screenshots/recents previews but does not guarantee protection against every recording/capture method or a compromised device.
