package com.zulfiqaresports.app.security.backup

import android.content.Context
import androidx.room.withTransaction
import com.zulfiqaresports.app.data.local.PlayerEntity
import com.zulfiqaresports.app.data.local.RecordEntity
import com.zulfiqaresports.app.data.local.RecordPlayerSlotEntity
import com.zulfiqaresports.app.data.local.RecordSlotHistoryEntity
import com.zulfiqaresports.app.data.local.ScoringSettingsEntity
import com.zulfiqaresports.app.data.local.ZulfiqarDatabase
import com.zulfiqaresports.app.security.audit.AdminAuditLogEntity
import com.zulfiqaresports.app.sync.data.SyncEntityVersionEntity
import com.zulfiqaresports.app.sync.data.SyncMetadataEntity
import com.zulfiqaresports.app.sync.data.SyncQueueEntity
import org.json.JSONArray
import org.json.JSONObject

/** Real JSON-table snapshot and transactional restore adapter for Room schema 7. */
class RoomDatabaseBackupAdapter(
    private val context: Context,
    private val database: ZulfiqarDatabase
) : BackupSnapshotSource, BackupRestoreTarget {

    override suspend fun createSnapshot(): BackupPayload = database.withTransaction {
        val entries = linkedMapOf(
            PLAYERS to playersToJson(database.playerDao().allPlayers()),
            RECORDS to recordsToJson(database.recordDao().allRecords()),
            SLOTS to slotsToJson(database.recordDao().allSlots()),
            HISTORY to historyToJson(database.recordDao().allHistory()),
            SCORING to scoringToJson(database.scoringSettingsDao().allSettings()),
            AUDIT to auditToJson(database.adminAuditLogDao().allEvents()),
            VERSIONS to versionsToJson(database.syncStateDao().allVersions()),
            METADATA to metadataToJson(database.syncStateDao().allMetadata()),
            QUEUE to queueToJson(database.syncQueueDao().allRows().filter { it.state != "SYNCED" })
        ).mapValues { it.value.toByteArray(Charsets.UTF_8) }
        val versionName = runCatching {
            @Suppress("DEPRECATION")
            context.packageManager.getPackageInfo(context.packageName, 0).versionName
        }.getOrNull() ?: "unknown"
        BackupPayload(schemaVersion = DATABASE_SCHEMA_VERSION, appVersion = versionName, entries = entries)
    }

    override suspend fun validate(backup: DecodedBackup) {
        require(backup.schemaVersion == DATABASE_SCHEMA_VERSION) {
            "Backup database schema ${backup.schemaVersion} is not supported by this app (expected $DATABASE_SCHEMA_VERSION)."
        }
        val required = setOf(PLAYERS, RECORDS, SLOTS, HISTORY, SCORING, AUDIT, VERSIONS, METADATA, QUEUE)
        require(backup.entries.keys == required) { "Backup is missing required database tables or contains unsupported entries" }

        val players = readPlayers(backup)
        val records = readRecords(backup)
        val slots = readSlots(backup)
        val history = readHistory(backup)
        val scoring = readScoring(backup)
        readAudit(backup)
        readVersions(backup)
        readMetadata(backup)
        val versions = readVersions(backup)
        val metadata = readMetadata(backup)
        val queue = readQueue(backup)
        require(queue.map { it.changeId }.toSet().size == queue.size) { "Backup contains duplicate sync change IDs" }
        require(queue.all {
            it.changeId.isNotBlank() && it.deviceId.isNotBlank() &&
                it.entityType in setOf("player", "record", "match_stat", "slot_history", "scoring_rule") &&
                it.operation == "UPSERT" && it.baseVersion >= 0 && it.version == it.baseVersion + 1 &&
                it.state in setOf("PENDING", "CONFLICT", "ERROR", "RESOLVED")
        }) { "Backup contains invalid pending sync changes" }
        queue.forEach { require(runCatching { JSONObject(it.payloadJson) }.isSuccess) { "Backup contains invalid sync payload JSON" } }
        require(versions.map { it.entityType to it.entityId }.toSet().size == versions.size) { "Backup contains duplicate entity versions" }
        require(versions.all { it.entityType in setOf("player", "record", "match_stat", "slot_history", "scoring_rule") && it.version >= 0 }) {
            "Backup contains invalid entity version metadata"
        }
        require(metadata.map { it.key }.toSet().size == metadata.size && metadata.all { it.key.isNotBlank() && it.value >= 0 }) {
            "Backup contains invalid sync metadata"
        }

        val playerIds = players.map { it.id }
        require(playerIds.size == playerIds.toSet().size) { "Backup contains duplicate player IDs" }
        val uids = players.map { it.freeFireUid }
        require(uids.size == uids.toSet().size) { "Backup contains duplicate Free Fire UIDs" }
        require(players.all {
            it.id.isNotBlank() && it.playerName.trim().length >= 2 && it.phoneNumber.isNotBlank() &&
                it.freeFireUid.matches(Regex("^[0-9]{5,20}$")) && it.createdAt > 0 && it.updatedAt >= it.createdAt
        }) { "Backup contains invalid player identity data" }
        val recordIds = records.map { it.id }
        require(recordIds.size == recordIds.toSet().size) { "Backup contains duplicate record IDs" }
        val displayIds = records.map { it.displayId }
        require(displayIds.size == displayIds.toSet().size) { "Backup contains duplicate record display IDs" }
        val slotKeys = slots.map { it.recordId to it.slotNumber }
        require(slotKeys.size == slotKeys.toSet().size) { "Backup contains duplicate record slots" }
        require(slots.all { it.recordId in recordIds && it.slotNumber in 1..48 }) { "Backup contains an invalid record slot" }
        require(slots.all { it.playerId == null || it.playerId in playerIds }) { "Backup contains a slot referencing a missing player" }
        require(slots.all {
            (it.kills == null || it.kills in 0..999) &&
                (it.damage == null || it.damage in 0..999_999) &&
                (it.survivalSeconds == null || it.survivalSeconds in 0..86_400)
        }) { "Backup contains negative or out-of-range match statistics" }
        require(records.all { record -> slots.count { it.recordId == record.id } == 48 }) {
            "Every record must contain exactly 48 player slots"
        }
        require(history.all { it.recordId in recordIds && it.slotNumber in 1..48 && it.changedAt > 0 }) {
            "Backup contains invalid replacement history"
        }
        require(history.all { it.previousPlayerId == null || it.previousPlayerId in playerIds }) { "Backup history references a missing previous player" }
        require(history.all { it.newPlayerId == null || it.newPlayerId in playerIds }) { "Backup history references a missing new player" }
        require(scoring.all {
            it.killsWeight in 0..100 && it.damageWeight in 0..100 && it.survivalWeight in 0..100 &&
                it.killsWeight + it.damageWeight + it.survivalWeight == 100
        }) {
            "Backup contains scoring weights that do not total 100"
        }
        require(scoring.map { it.id }.toSet().size == scoring.size) { "Backup contains duplicate scoring settings" }
    }

    override suspend fun restore(backup: DecodedBackup) {
        validate(backup)
        val players = readPlayers(backup)
        val records = readRecords(backup)
        val slots = readSlots(backup)
        val history = readHistory(backup)
        val scoring = readScoring(backup)
        val audit = readAudit(backup)
        val versions = readVersions(backup)
        val metadata = readMetadata(backup)
        // Preserve the original deviceId/changeId pair for exact server idempotency retries.
        // A restored device may have a new local device identity for future edits; old journal
        // entries retain their origin identity and SyncRepository pushes each entry separately.
        val queue = readQueue(backup).map { row ->
            row.copy(state = if (row.state == "ERROR") "PENDING" else row.state)
        }

        // One Room/SQLite transaction ensures a failed restore rolls back to the old database state.
        database.withTransaction {
            database.recordDao().clearHistory()
            database.recordDao().clearSlots()
            database.recordDao().clearRecords()
            database.playerDao().clearAll()
            database.scoringSettingsDao().clearAll()
            database.adminAuditLogDao().clearAll()
            database.syncQueueDao().clearAll()
            database.syncStateDao().clearVersions()
            database.syncStateDao().clearMetadata()

            database.playerDao().upsertAll(players)
            database.recordDao().upsertRecordList(records)
            database.recordDao().upsertSlots(slots)
            database.recordDao().upsertHistory(history)
            database.scoringSettingsDao().saveAll(scoring)
            if (audit.isNotEmpty()) database.adminAuditLogDao().restoreAll(audit)
            if (versions.isNotEmpty()) database.syncStateDao().saveVersions(versions)
            if (metadata.isNotEmpty()) database.syncStateDao().saveMetadataRows(metadata)
            if (queue.isNotEmpty()) database.syncQueueDao().restoreRows(queue)
        }
    }

    private fun readPlayers(backup: DecodedBackup) = JSONArray(String(backup.entries.getValue(PLAYERS), Charsets.UTF_8)).let { a ->
        buildList { for (i in 0 until a.length()) { val o = a.getJSONObject(i); add(PlayerEntity(
            id = o.getString("id"), playerName = o.getString("playerName"), phoneNumber = o.getString("phoneNumber"),
            freeFireUid = o.getString("freeFireUid"), createdAt = o.getLong("createdAt"), updatedAt = o.getLong("updatedAt"),
            isArchived = o.optBoolean("isArchived"), archivedAt = o.nullableLong("archivedAt")
        )) } }
    }

    private fun readRecords(backup: DecodedBackup) = JSONArray(String(backup.entries.getValue(RECORDS), Charsets.UTF_8)).let { a ->
        buildList { for (i in 0 until a.length()) { val o = a.getJSONObject(i); add(RecordEntity(
            id = o.getString("id"), displayId = o.getString("displayId"), recordName = o.getString("recordName"),
            createdAt = o.getLong("createdAt"), updatedAt = o.getLong("updatedAt"),
            killsWeight = o.getInt("killsWeight"), damageWeight = o.getInt("damageWeight"), survivalWeight = o.getInt("survivalWeight")
        )) } }
    }

    private fun readSlots(backup: DecodedBackup) = JSONArray(String(backup.entries.getValue(SLOTS), Charsets.UTF_8)).let { a ->
        buildList { for (i in 0 until a.length()) { val o = a.getJSONObject(i); add(RecordPlayerSlotEntity(
            recordId = o.getString("recordId"), slotNumber = o.getInt("slotNumber"), playerId = o.nullableString("playerId"),
            assignedAt = o.nullableLong("assignedAt"), updatedAt = o.getLong("updatedAt"),
            kills = o.nullableInt("kills"), damage = o.nullableInt("damage"), survivalSeconds = o.nullableInt("survivalSeconds"),
            booyah = o.nullableBoolean("booyah"), statsUpdatedAt = o.nullableLong("statsUpdatedAt")
        )) } }
    }

    private fun readHistory(backup: DecodedBackup) = JSONArray(String(backup.entries.getValue(HISTORY), Charsets.UTF_8)).let { a ->
        buildList { for (i in 0 until a.length()) { val o = a.getJSONObject(i); add(RecordSlotHistoryEntity(
            id = o.getString("id"), recordId = o.getString("recordId"), slotNumber = o.getInt("slotNumber"),
            previousPlayerId = o.nullableString("previousPlayerId"), newPlayerId = o.nullableString("newPlayerId"), changedAt = o.getLong("changedAt")
        )) } }
    }

    private fun readScoring(backup: DecodedBackup) = JSONArray(String(backup.entries.getValue(SCORING), Charsets.UTF_8)).let { a ->
        buildList { for (i in 0 until a.length()) { val o = a.getJSONObject(i); add(ScoringSettingsEntity(
            id = o.getString("id"), killsWeight = o.getInt("killsWeight"), damageWeight = o.getInt("damageWeight"),
            survivalWeight = o.getInt("survivalWeight"), updatedAt = o.getLong("updatedAt")
        )) } }
    }

    private fun readAudit(backup: DecodedBackup) = JSONArray(String(backup.entries.getValue(AUDIT), Charsets.UTF_8)).let { a ->
        buildList { for (i in 0 until a.length()) { val o = a.getJSONObject(i); add(AdminAuditLogEntity(
            eventId = o.getString("eventId"), actorId = o.getString("actorId"), actorRole = o.getString("actorRole"),
            action = o.getString("action"), targetType = o.nullableString("targetType"), targetId = o.nullableString("targetId"),
            safeMetadataJson = o.getString("safeMetadataJson"), createdAtEpochMillis = o.getLong("createdAtEpochMillis")
        )) } }
    }

    private fun readVersions(backup: DecodedBackup) = JSONArray(String(backup.entries.getValue(VERSIONS), Charsets.UTF_8)).let { a ->
        buildList { for (i in 0 until a.length()) { val o = a.getJSONObject(i); add(SyncEntityVersionEntity(
            entityType = o.getString("entityType"), entityId = o.getString("entityId"), version = o.getLong("version")
        )) } }
    }


    private fun readQueue(backup: DecodedBackup) = JSONArray(String(backup.entries.getValue(QUEUE), Charsets.UTF_8)).let { a ->
        buildList { for (i in 0 until a.length()) { val o = a.getJSONObject(i); add(SyncQueueEntity(
            changeId = o.getString("changeId"), deviceId = o.getString("deviceId"), entityType = o.getString("entityType"),
            entityId = o.getString("entityId"), baseVersion = o.getLong("baseVersion"), version = o.getLong("version"),
            operation = o.getString("operation"), payloadJson = o.getString("payloadJson"),
            createdAtEpochMillis = o.getLong("createdAtEpochMillis"), state = o.getString("state"),
            lastError = o.nullableString("lastError")
        )) } }
    }

    private fun readMetadata(backup: DecodedBackup) = JSONArray(String(backup.entries.getValue(METADATA), Charsets.UTF_8)).let { a ->
        buildList { for (i in 0 until a.length()) { val o = a.getJSONObject(i); add(SyncMetadataEntity(o.getString("key"), o.getLong("value"))) } }
    }

    private fun playersToJson(rows: List<PlayerEntity>) = JSONArray().apply { rows.forEach { put(JSONObject()
        .put("id", it.id).put("playerName", it.playerName).put("phoneNumber", it.phoneNumber).put("freeFireUid", it.freeFireUid)
        .put("createdAt", it.createdAt).put("updatedAt", it.updatedAt).put("isArchived", it.isArchived).put("archivedAt", it.archivedAt ?: JSONObject.NULL)) } }.toString()

    private fun recordsToJson(rows: List<RecordEntity>) = JSONArray().apply { rows.forEach { put(JSONObject()
        .put("id", it.id).put("displayId", it.displayId).put("recordName", it.recordName).put("createdAt", it.createdAt)
        .put("updatedAt", it.updatedAt).put("killsWeight", it.killsWeight).put("damageWeight", it.damageWeight).put("survivalWeight", it.survivalWeight)) } }.toString()

    private fun slotsToJson(rows: List<RecordPlayerSlotEntity>) = JSONArray().apply { rows.forEach { put(JSONObject()
        .put("recordId", it.recordId).put("slotNumber", it.slotNumber).put("playerId", it.playerId ?: JSONObject.NULL)
        .put("assignedAt", it.assignedAt ?: JSONObject.NULL).put("updatedAt", it.updatedAt).put("kills", it.kills ?: JSONObject.NULL)
        .put("damage", it.damage ?: JSONObject.NULL).put("survivalSeconds", it.survivalSeconds ?: JSONObject.NULL)
        .put("booyah", it.booyah ?: JSONObject.NULL).put("statsUpdatedAt", it.statsUpdatedAt ?: JSONObject.NULL)) } }.toString()

    private fun historyToJson(rows: List<RecordSlotHistoryEntity>) = JSONArray().apply { rows.forEach { put(JSONObject()
        .put("id", it.id).put("recordId", it.recordId).put("slotNumber", it.slotNumber)
        .put("previousPlayerId", it.previousPlayerId ?: JSONObject.NULL).put("newPlayerId", it.newPlayerId ?: JSONObject.NULL)
        .put("changedAt", it.changedAt)) } }.toString()

    private fun scoringToJson(rows: List<ScoringSettingsEntity>) = JSONArray().apply { rows.forEach { put(JSONObject()
        .put("id", it.id).put("killsWeight", it.killsWeight).put("damageWeight", it.damageWeight)
        .put("survivalWeight", it.survivalWeight).put("updatedAt", it.updatedAt)) } }.toString()

    private fun auditToJson(rows: List<AdminAuditLogEntity>) = JSONArray().apply { rows.forEach { put(JSONObject()
        .put("eventId", it.eventId).put("actorId", it.actorId).put("actorRole", it.actorRole).put("action", it.action)
        .put("targetType", it.targetType ?: JSONObject.NULL).put("targetId", it.targetId ?: JSONObject.NULL)
        .put("safeMetadataJson", it.safeMetadataJson).put("createdAtEpochMillis", it.createdAtEpochMillis)) } }.toString()

    private fun versionsToJson(rows: List<SyncEntityVersionEntity>) = JSONArray().apply { rows.forEach { put(JSONObject()
        .put("entityType", it.entityType).put("entityId", it.entityId).put("version", it.version)) } }.toString()


    private fun queueToJson(rows: List<SyncQueueEntity>) = JSONArray().apply { rows.forEach { put(JSONObject()
        .put("changeId", it.changeId).put("deviceId", it.deviceId).put("entityType", it.entityType).put("entityId", it.entityId)
        .put("baseVersion", it.baseVersion).put("version", it.version).put("operation", it.operation)
        .put("payloadJson", it.payloadJson).put("createdAtEpochMillis", it.createdAtEpochMillis).put("state", it.state)
        .put("lastError", it.lastError ?: JSONObject.NULL)) } }.toString()

    private fun metadataToJson(rows: List<SyncMetadataEntity>) = JSONArray().apply { rows.forEach { put(JSONObject()
        .put("key", it.key).put("value", it.value)) } }.toString()

    private fun JSONObject.nullableString(key: String): String? = if (isNull(key)) null else getString(key)
    private fun JSONObject.nullableLong(key: String): Long? = if (isNull(key)) null else getLong(key)
    private fun JSONObject.nullableInt(key: String): Int? = if (isNull(key)) null else getInt(key)
    private fun JSONObject.nullableBoolean(key: String): Boolean? = if (isNull(key)) null else getBoolean(key)

    private companion object {
        const val DATABASE_SCHEMA_VERSION = 7
        const val PLAYERS = "database/players.json"
        const val RECORDS = "database/records.json"
        const val SLOTS = "database/record_player_slots.json"
        const val HISTORY = "database/record_slot_history.json"
        const val SCORING = "database/scoring_settings.json"
        const val AUDIT = "database/admin_audit_log.json"
        const val VERSIONS = "database/sync_entity_versions.json"
        const val METADATA = "database/sync_metadata.json"
        const val QUEUE = "database/sync_queue.json"
    }
}
