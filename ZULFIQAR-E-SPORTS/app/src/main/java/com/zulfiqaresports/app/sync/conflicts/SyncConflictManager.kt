package com.zulfiqaresports.app.sync.conflicts

import com.zulfiqaresports.app.data.local.ZulfiqarDatabase
import com.zulfiqaresports.app.security.audit.AdminAuditLogger
import com.zulfiqaresports.app.security.audit.AuditActor
import com.zulfiqaresports.app.sync.api.SyncApiClient
import com.zulfiqaresports.app.sync.data.RoomLocalSyncStore
import com.zulfiqaresports.app.sync.data.SyncQueueEntity
import com.zulfiqaresports.app.sync.model.SyncEntitySnapshot

/** Resolves a conflict only after reading the latest authoritative server entity head. */
class SyncConflictManager(
    private val database: ZulfiqarDatabase,
    private val api: SyncApiClient,
    private val auditLogger: AdminAuditLogger,
    private val deviceId: String
) {
    suspend fun loadConflicts(): List<ConflictReviewItem> = database.syncQueueDao().loadConflicts().map { row ->
        val snapshotResult = runCatching { api.currentEntity(row.entityType, row.entityId) }
        ConflictReviewItem(
            localChange = row,
            serverSnapshot = snapshotResult.getOrNull(),
            snapshotError = snapshotResult.exceptionOrNull()?.message
        )
    }

    suspend fun useServer(item: ConflictReviewItem, actor: AuditActor) {
        val snapshot = api.currentEntity(item.localChange.entityType, item.localChange.entityId)
        val serverChange = snapshot.change ?: error("Server has no current snapshot for this entity")
        RoomLocalSyncStore(database, deviceId).resolveUsingServer(serverChange, snapshot.version)
        auditLogger.log(
            actor.actorId, actor.role, "sync.conflict_use_server",
            item.localChange.entityType, item.localChange.entityId,
            mapOf("reasonCode" to "admin_selected_server", "recordId" to safeRecordId(item.localChange))
        )
    }

    suspend fun keepLocal(item: ConflictReviewItem, actor: AuditActor) {
        val snapshot = api.currentEntity(item.localChange.entityType, item.localChange.entityId)
        require(snapshot.change != null) { "Server has no current snapshot; local value cannot be rebased safely" }
        RoomLocalSyncStore(database, deviceId).resolveKeepingLocal(
            item.localChange.entityType, item.localChange.entityId, snapshot.version
        )
        auditLogger.log(
            actor.actorId, actor.role, "sync.conflict_keep_local",
            item.localChange.entityType, item.localChange.entityId,
            mapOf("reasonCode" to "admin_rebased_local", "recordId" to safeRecordId(item.localChange))
        )
    }

    private fun safeRecordId(row: SyncQueueEntity): String = when (row.entityType) {
        "match_stat" -> row.entityId.substringBeforeLast(':', row.entityId)
        "slot_history" -> row.payloadJson.let { org.json.JSONObject(it).optString("recordId") }.take(120)
        "record" -> row.entityId
        else -> ""
    }
}

data class ConflictReviewItem(
    val localChange: SyncQueueEntity,
    val serverSnapshot: SyncEntitySnapshot?,
    val snapshotError: String?
)
