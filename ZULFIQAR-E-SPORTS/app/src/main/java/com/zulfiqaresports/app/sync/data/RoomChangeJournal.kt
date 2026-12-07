package com.zulfiqaresports.app.sync.data

import com.zulfiqaresports.app.data.local.PlayerEntity
import com.zulfiqaresports.app.data.local.RecordEntity
import com.zulfiqaresports.app.data.local.RecordPlayerSlotEntity
import com.zulfiqaresports.app.data.local.RecordSlotHistoryEntity
import com.zulfiqaresports.app.data.local.ScoringSettingsEntity
import com.zulfiqaresports.app.data.local.ZulfiqarDatabase
import org.json.JSONObject
import java.util.UUID

/**
 * Creates an outbox event in the caller's existing Room transaction.
 * Callers must persist the business row and this event atomically.
 */
class RoomChangeJournal(
    private val database: ZulfiqarDatabase,
    private val deviceId: String
) {
    suspend fun player(player: PlayerEntity) = enqueue(
        entityType = "player",
        entityId = player.id,
        payload = JSONObject()
            .put("displayName", player.playerName)
            .put("freeFireUid", player.freeFireUid)
            .put("mobileNumber", player.phoneNumber)
            .put("archived", player.isArchived)
            .put("createdAt", player.createdAt)
            .put("updatedAt", player.updatedAt)
    )

    suspend fun record(record: RecordEntity) = enqueue(
        entityType = "record",
        entityId = record.id,
        payload = JSONObject()
            .put("recordName", record.recordName)
            .put("displayId", record.displayId)
            .put("status", "active")
            .put("createdAt", record.createdAt)
            .put("updatedAt", record.updatedAt)
            .put("killsWeight", record.killsWeight)
            .put("damageWeight", record.damageWeight)
            .put("survivalWeight", record.survivalWeight)
    )

    suspend fun matchStat(slot: RecordPlayerSlotEntity) = enqueue(
        entityType = "match_stat",
        entityId = "${slot.recordId}:${slot.slotNumber}",
        payload = JSONObject()
            .put("playerId", slot.playerId ?: JSONObject.NULL)
            .put("recordId", slot.recordId)
            .put("slotNumber", slot.slotNumber)
            .put("kills", slot.kills ?: JSONObject.NULL)
            .put("damage", slot.damage ?: JSONObject.NULL)
            .put("survivalSeconds", slot.survivalSeconds ?: JSONObject.NULL)
            .put("booyah", slot.booyah ?: JSONObject.NULL)
            .put("assignedAt", slot.assignedAt ?: JSONObject.NULL)
            .put("updatedAt", slot.updatedAt)
            .put("statsUpdatedAt", slot.statsUpdatedAt ?: JSONObject.NULL)
    )

    suspend fun slotHistory(history: RecordSlotHistoryEntity) = enqueue(
        entityType = "slot_history",
        entityId = history.id,
        payload = JSONObject()
            .put("recordId", history.recordId)
            .put("slotNumber", history.slotNumber)
            .put("previousPlayerId", history.previousPlayerId ?: JSONObject.NULL)
            .put("newPlayerId", history.newPlayerId ?: JSONObject.NULL)
            .put("changedAt", history.changedAt)
    )

    suspend fun scoring(settings: ScoringSettingsEntity) = enqueue(
        entityType = "scoring_rule",
        entityId = settings.id,
        payload = JSONObject()
            .put("killsWeight", settings.killsWeight)
            .put("damageWeight", settings.damageWeight)
            .put("survivalWeight", settings.survivalWeight)
    )

    private suspend fun enqueue(entityType: String, entityId: String, payload: JSONObject) {
        val stateDao = database.syncStateDao()
        val currentVersion = stateDao.getVersion(entityType, entityId) ?: 0L
        val nextVersion = currentVersion + 1L
        val now = System.currentTimeMillis()
        database.syncQueueDao().enqueue(
            SyncQueueEntity(
                changeId = UUID.randomUUID().toString(),
                deviceId = deviceId,
                entityType = entityType,
                entityId = entityId,
                baseVersion = currentVersion,
                version = nextVersion,
                operation = "UPSERT",
                payloadJson = payload.toString(),
                createdAtEpochMillis = now
            )
        )
        stateDao.saveVersion(SyncEntityVersionEntity(entityType, entityId, nextVersion))
    }
}
