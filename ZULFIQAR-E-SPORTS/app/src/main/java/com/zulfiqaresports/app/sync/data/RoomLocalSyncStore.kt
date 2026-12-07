package com.zulfiqaresports.app.sync.data

import androidx.room.withTransaction
import com.zulfiqaresports.app.data.local.PlayerEntity
import com.zulfiqaresports.app.data.local.RecordEntity
import com.zulfiqaresports.app.data.local.RecordPlayerSlotEntity
import com.zulfiqaresports.app.data.local.ScoringSettingsEntity
import com.zulfiqaresports.app.data.local.ZulfiqarDatabase
import com.zulfiqaresports.app.sync.model.SyncChange
import com.zulfiqaresports.app.sync.model.SyncConflict
import org.json.JSONObject

/** Real adapter for this app's Room entities and Phase 7 durable outbox. */
class RoomLocalSyncStore(
    private val database: ZulfiqarDatabase,
    private val deviceId: String
) : LocalSyncStore {
    private val journal = RoomChangeJournal(database, deviceId)

    override suspend fun pendingChanges(limit: Int): List<SyncChange> {
        database.withTransaction { seedUnversionedLocalRows() }
        return database.syncQueueDao().loadPending(limit).map { row ->
            SyncChange(
                changeId = row.changeId,
                deviceId = row.deviceId,
                entityType = row.entityType,
                entityId = row.entityId,
                baseVersion = row.baseVersion,
                version = row.version,
                operation = row.operation,
                payloadJson = row.payloadJson,
                createdAtEpochMillis = row.createdAtEpochMillis
            )
        }
    }

    override suspend fun markAccepted(changeIds: Set<String>) {
        if (changeIds.isNotEmpty()) database.syncQueueDao().markSynced(changeIds.toList())
    }

    override suspend fun markConflict(conflict: SyncConflict) {
        database.syncQueueDao().markConflict(conflict.changeId, "${conflict.reason} (server version ${conflict.serverVersion})")
    }

    override suspend fun applyRemoteChange(change: SyncChange) {
        database.withTransaction {
            val versions = database.syncStateDao()
            val localVersion = versions.getVersion(change.entityType, change.entityId) ?: 0L
            // Older/equal server journal entries are safe to skip even when a newer rebased
            // local outbox event exists for the same entity.
            if (localVersion >= change.version) return@withTransaction
            val queue = database.syncQueueDao()
            check(!queue.hasOpenChange(change.entityType, change.entityId)) {
                "Incoming ${change.entityType}/${change.entityId} is held because this device has an unresolved local edit. Resolve the conflict before continuing sync."
            }
            applyEntityChange(change, force = false)
        }
    }

    /** Use the authoritative server snapshot and discard every local queued version of this entity. */
    suspend fun resolveUsingServer(serverChange: SyncChange, serverVersion: Long) {
        require(serverChange.version == serverVersion) { "Server snapshot version does not match its entity head" }
        database.withTransaction {
            database.syncQueueDao().resolveOpenChanges(
                serverChange.entityType, serverChange.entityId, "Resolved: used server version $serverVersion"
            )
            applyEntityChange(serverChange, force = true)
            database.syncStateDao().saveVersion(
                SyncEntityVersionEntity(serverChange.entityType, serverChange.entityId, serverVersion)
            )
        }
    }

    /** Rebase the current local row on the latest server version and enqueue one fresh change. */
    suspend fun resolveKeepingLocal(entityType: String, entityId: String, serverVersion: Long) {
        database.withTransaction {
            database.syncQueueDao().resolveOpenChanges(
                entityType, entityId, "Resolved: rebased local value on server version $serverVersion"
            )
            database.syncStateDao().saveVersion(SyncEntityVersionEntity(entityType, entityId, serverVersion))
            when (entityType) {
                "player" -> {
                    val row = database.playerDao().findById(entityId) ?: error("Local player no longer exists")
                    journal.player(row)
                }
                "record" -> {
                    val row = database.recordDao().getRecord(entityId) ?: error("Local record no longer exists")
                    journal.record(row)
                }
                "match_stat" -> {
                    val split = entityId.lastIndexOf(':')
                    require(split > 0) { "Invalid match-stat entity ID" }
                    val recordId = entityId.substring(0, split)
                    val slotNumber = entityId.substring(split + 1).toIntOrNull()
                        ?: error("Invalid match-stat slot number")
                    val row = database.recordDao().findSlot(recordId, slotNumber)
                        ?: error("Local match-stat slot no longer exists")
                    journal.matchStat(row)
                }
                "slot_history" -> {
                    val row = database.recordDao().findHistoryById(entityId)
                        ?: error("Local slot history no longer exists")
                    journal.slotHistory(row)
                }
                "scoring_rule" -> {
                    val row = database.scoringSettingsDao().getDefault()
                        ?: error("Local scoring settings no longer exist")
                    journal.scoring(row)
                }
                else -> error("Unsupported conflict entity '$entityType'")
            }
        }
    }

    private suspend fun applyEntityChange(change: SyncChange, force: Boolean) {
        val versions = database.syncStateDao()
        val localVersion = versions.getVersion(change.entityType, change.entityId) ?: 0L
        if (!force && localVersion >= change.version) return
        require(change.operation == "UPSERT") { "Unsupported remote operation '${change.operation}'" }
        val payload = JSONObject(change.payloadJson)
        when (change.entityType) {
            "player" -> applyPlayer(change.entityId, payload)
            "record" -> applyRecord(change.entityId, payload)
            "match_stat" -> applyMatchStat(payload)
            "slot_history" -> applySlotHistory(change.entityId, payload)
            "scoring_rule" -> applyScoringRule(change.entityId, payload)
            else -> error("Unsupported synchronized entity '${change.entityType}'")
        }
        versions.saveVersion(SyncEntityVersionEntity(change.entityType, change.entityId, change.version))
    }

    override suspend fun currentCursor(): Long =
        database.syncStateDao().getMetadata(CURSOR_KEY) ?: 0L

    override suspend fun saveCursor(cursor: Long) {
        val current = currentCursor()
        if (cursor > current) database.syncStateDao().saveMetadata(SyncMetadataEntity(CURSOR_KEY, cursor))
    }

    private suspend fun seedUnversionedLocalRows() {
        val versions = database.syncStateDao()
        val players = database.playerDao().allPlayers()
        players.forEach { player ->
            if ((versions.getVersion("player", player.id) ?: 0L) == 0L) journal.player(player)
        }

        val records = database.recordDao().allRecords()
        records.forEach { record ->
            if ((versions.getVersion("record", record.id) ?: 0L) == 0L) journal.record(record)
        }

        database.recordDao().allSlots()
            .filter { it.playerId != null }
            .forEach { slot ->
                val key = "${slot.recordId}:${slot.slotNumber}"
                if ((versions.getVersion("match_stat", key) ?: 0L) == 0L) journal.matchStat(slot)
            }

        database.recordDao().allHistory().forEach { history ->
            if ((versions.getVersion("slot_history", history.id) ?: 0L) == 0L) journal.slotHistory(history)
        }

        val scoring = database.scoringSettingsDao().getDefault() ?: ScoringSettingsEntity()
        if ((versions.getVersion("scoring_rule", scoring.id) ?: 0L) == 0L) journal.scoring(scoring)
    }

    private suspend fun applyPlayer(id: String, payload: JSONObject) {
        val now = System.currentTimeMillis()
        val existing = database.playerDao().findById(id)
        val uid = payload.optString("freeFireUid").trim()
        require(uid.matches(Regex("^[0-9]{5,20}$"))) { "Remote player UID is invalid" }
        val player = PlayerEntity(
            id = id,
            playerName = payload.optString("displayName").trim().ifBlank { existing?.playerName ?: "Unknown player" },
            phoneNumber = payload.optString("mobileNumber", existing?.phoneNumber.orEmpty()),
            freeFireUid = uid,
            createdAt = payload.optLong("createdAt", existing?.createdAt ?: now),
            updatedAt = payload.optLong("updatedAt", now),
            isArchived = payload.optBoolean("archived", existing?.isArchived ?: false),
            archivedAt = if (payload.optBoolean("archived", existing?.isArchived ?: false)) existing?.archivedAt ?: now else null
        )
        database.playerDao().upsert(player)
    }

    private suspend fun applyRecord(id: String, payload: JSONObject) {
        val now = System.currentTimeMillis()
        val existing = database.recordDao().getRecord(id)
        val displayId = payload.optString("displayId").ifBlank { existing?.displayId ?: "SYNC-${id.take(8).uppercase()}" }
        val record = RecordEntity(
            id = id,
            displayId = displayId,
            recordName = payload.optString("recordName").ifBlank { existing?.recordName ?: "Imported record" },
            createdAt = payload.optLong("createdAt", existing?.createdAt ?: now),
            updatedAt = payload.optLong("updatedAt", now),
            killsWeight = payload.optInt("killsWeight", existing?.killsWeight ?: 50),
            damageWeight = payload.optInt("damageWeight", existing?.damageWeight ?: 30),
            survivalWeight = payload.optInt("survivalWeight", existing?.survivalWeight ?: 20)
        )
        require(record.killsWeight + record.damageWeight + record.survivalWeight == 100) {
            "Remote record scoring weights are invalid"
        }
        database.recordDao().upsertRecord(record)
        if (existing == null) {
            database.recordDao().insertSlotsIfMissing((1..48).map { slot ->
                RecordPlayerSlotEntity(recordId = id, slotNumber = slot, updatedAt = now)
            })
        }
    }

    private suspend fun applyMatchStat(payload: JSONObject) {
        val recordId = payload.getString("recordId")
        val slotNumber = payload.getInt("slotNumber")
        require(slotNumber in 1..48) { "Remote slot number is outside 1..48" }
        val current = database.recordDao().findSlot(recordId, slotNumber)
            ?: error("Remote match-stat arrived before its record; retry after the record is synced")
        val playerId = payload.optNullableString("playerId")
        if (playerId != null && database.playerDao().findById(playerId) == null) {
            error("Remote match-stat arrived before its player; retry after the player is synced")
        }
        val updatedAt = payload.optLong("updatedAt", System.currentTimeMillis())
        val booyah = payload.optNullableBoolean("booyah")
        val next = current.copy(
            playerId = playerId,
            assignedAt = payload.optNullableLong("assignedAt"),
            updatedAt = updatedAt,
            kills = payload.optNullableInt("kills"),
            damage = payload.optNullableInt("damage"),
            survivalSeconds = payload.optNullableInt("survivalSeconds"),
            booyah = booyah,
            statsUpdatedAt = payload.optNullableLong("statsUpdatedAt")
        )
        database.recordDao().updateSlot(next)
    }

    private suspend fun applySlotHistory(id: String, payload: JSONObject) {
        val row = com.zulfiqaresports.app.data.local.RecordSlotHistoryEntity(
            id = id,
            recordId = payload.getString("recordId"),
            slotNumber = payload.getInt("slotNumber"),
            previousPlayerId = payload.optNullableString("previousPlayerId"),
            newPlayerId = payload.optNullableString("newPlayerId"),
            changedAt = payload.getLong("changedAt")
        )
        require(database.recordDao().getRecord(row.recordId) != null) { "Slot history arrived before its record" }
        database.recordDao().upsertHistory(listOf(row))
    }

    private suspend fun applyScoringRule(id: String, payload: JSONObject) {
        val settings = ScoringSettingsEntity(
            id = id,
            killsWeight = payload.getInt("killsWeight"),
            damageWeight = payload.getInt("damageWeight"),
            survivalWeight = payload.getInt("survivalWeight"),
            updatedAt = System.currentTimeMillis()
        )
        require(settings.killsWeight + settings.damageWeight + settings.survivalWeight == 100) {
            "Remote scoring weights must total 100"
        }
        database.scoringSettingsDao().save(settings)
    }

    private fun JSONObject.optNullableString(key: String): String? =
        if (!has(key) || isNull(key)) null else getString(key)

    private fun JSONObject.optNullableInt(key: String): Int? =
        if (!has(key) || isNull(key)) null else getInt(key)

    private fun JSONObject.optNullableLong(key: String): Long? =
        if (!has(key) || isNull(key)) null else getLong(key)

    private fun JSONObject.optNullableBoolean(key: String): Boolean? =
        if (!has(key) || isNull(key)) null else getBoolean(key)

    private companion object { const val CURSOR_KEY = "server_cursor" }
}
