package com.zulfiqaresports.app.sync.model

/** A portable, idempotent change event produced from the app's local SQLite database. */
data class SyncChange(
    val changeId: String,
    val deviceId: String,
    val entityType: String,
    val entityId: String,
    val baseVersion: Long,
    val version: Long,
    val operation: String,
    val payloadJson: String,
    val createdAtEpochMillis: Long
)

data class SyncConflict(
    val changeId: String,
    val entityType: String,
    val entityId: String,
    val serverVersion: Long,
    val reason: String
)

data class SyncEntitySnapshot(
    val version: Long,
    val change: SyncChange?
)

data class SyncPushResult(
    val acceptedChangeIds: Set<String>,
    val conflicts: List<SyncConflict>
)

data class SyncPullPage(
    val changes: List<SyncChange>,
    val cursorNext: Long,
    val hasMore: Boolean
)

data class ProviderStatus(
    val provider: String,
    val configured: Boolean,
    val enabled: Boolean,
    val reachable: Boolean?,
    val pending: Long,
    val failed: Long,
    val lastSuccessEpochMillis: Long?,
    val message: String?
)

data class SyncSummary(
    val pushed: Int,
    val pulled: Int,
    val conflicts: Int,
    val providerFailures: Int
)
