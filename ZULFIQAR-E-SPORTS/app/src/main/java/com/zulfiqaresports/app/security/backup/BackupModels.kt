package com.zulfiqaresports.app.security.backup

/** Entry names must be relative and remain inside the backup archive. */
data class BackupPayload(
    val schemaVersion: Int,
    val appVersion: String,
    val entries: Map<String, ByteArray>
)

data class DecodedBackup(
    val schemaVersion: Int,
    val appVersion: String,
    val exportedAtUtc: String,
    val entries: Map<String, ByteArray>
)

data class BackupSummary(
    val fileCount: Int,
    val totalBytes: Long,
    val schemaVersion: Int,
    val appVersion: String
)

interface BackupSnapshotSource {
    /** Return a transactionally consistent snapshot. Never include passwords or API tokens. */
    suspend fun createSnapshot(): BackupPayload
}

interface BackupRestoreTarget {
    /** Validate compatibility and contents without mutating the live database. */
    suspend fun validate(backup: DecodedBackup)

    /** Apply only after validation; host app must stop writes and use a transaction/staged swap. */
    suspend fun restore(backup: DecodedBackup)
}

class BackupFormatException(message: String, cause: Throwable? = null) :
    IllegalArgumentException(message, cause)
