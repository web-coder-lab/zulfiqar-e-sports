package com.zulfiqaresports.app.data

import androidx.room.withTransaction
import com.zulfiqaresports.app.data.local.PlayerDao
import com.zulfiqaresports.app.data.local.PlayerEntity
import com.zulfiqaresports.app.data.local.RecordDao
import com.zulfiqaresports.app.data.local.RecordEntity
import com.zulfiqaresports.app.data.local.RecordListRow
import com.zulfiqaresports.app.data.local.RecordPlayerSlotEntity
import com.zulfiqaresports.app.data.local.RecordSlotHistoryEntity
import com.zulfiqaresports.app.data.local.RecordSlotRow
import com.zulfiqaresports.app.data.local.LifetimePlayerStatsRow
import com.zulfiqaresports.app.data.local.ScoringSettingsDao
import com.zulfiqaresports.app.data.local.ScoringSettingsEntity
import com.zulfiqaresports.app.data.local.ZulfiqarDatabase
import com.zulfiqaresports.app.sync.data.RoomChangeJournal
import com.zulfiqaresports.app.security.audit.AdminAuditLogger
import com.zulfiqaresports.app.security.audit.AuditActor
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.flow.Flow

class RecordRepository(
    private val database: ZulfiqarDatabase,
    private val recordDao: RecordDao,
    private val playerDao: PlayerDao,
    private val scoringSettingsDao: ScoringSettingsDao,
    private val journal: RoomChangeJournal,
    private val auditLogger: AdminAuditLogger,
    private val auditActor: () -> AuditActor
) {
    fun observeRecords(): Flow<List<RecordListRow>> = recordDao.observeRecords()

    fun observeRecord(recordId: String): Flow<RecordEntity?> = recordDao.observeRecord(recordId)

    fun observeSlots(recordId: String): Flow<List<RecordSlotRow>> = recordDao.observeSlots(recordId)

    fun observeLifetimeLeaderboard(): Flow<List<LifetimePlayerStatsRow>> = recordDao.observeLifetimeLeaderboard()

    fun observeScoringSettings(): Flow<ScoringSettingsEntity?> = scoringSettingsDao.observeDefault()

    suspend fun ensureScoringSettings() {
        val before = scoringSettingsDao.getDefault()
        if (before == null) {
            database.withTransaction {
                scoringSettingsDao.insertIfMissing(ScoringSettingsEntity())
                scoringSettingsDao.getDefault()?.let { journal.scoring(it) }
            }
        }
    }

    suspend fun saveDefaultScoringWeights(kills: Int, damage: Int, survival: Int) {
        require(kills in 0..100 && damage in 0..100 && survival in 0..100) {
            "Har weight 0 se 100 ke darmiyan hona chahiye."
        }
        require(kills + damage + survival == 100) {
            "Kills, Damage aur Survival weights ka total 100 hona zaroori hai."
        }
        database.withTransaction {
            val previous = scoringSettingsDao.getDefault() ?: ScoringSettingsEntity()
            val settings = ScoringSettingsEntity(
                killsWeight = kills,
                damageWeight = damage,
                survivalWeight = survival,
                updatedAt = System.currentTimeMillis()
            )
            scoringSettingsDao.save(settings)
            journal.scoring(settings)
            audit("scoring.rules_updated", "scoring_rule", settings.id, mapOf(
                "reasonCode" to "weights_changed", "field" to "weights",
                "oldValue" to "${previous.killsWeight}/${previous.damageWeight}/${previous.survivalWeight}",
                "newValue" to "$kills/$damage/$survival"
            ))
        }
    }

    fun searchAvailablePlayers(recordId: String, query: String): Flow<List<PlayerEntity>> {
        val digits = query.filter(Char::isDigit)
        return recordDao.searchAvailablePlayers(recordId, query.trim(), digits)
    }

    suspend fun createRecord(rawName: String): RecordEntity {
        val name = rawName.trim().replace(Regex("\\s+"), " ")
        require(name.length in 2..48) { "Record name 2 se 48 characters ka hona chahiye." }

        val now = System.currentTimeMillis()
        val id = UUID.randomUUID().toString()
        val datePart = SimpleDateFormat("yyMMdd-HHmmss", Locale.US).format(Date(now))
        val defaults = scoringSettingsDao.getDefault() ?: ScoringSettingsEntity()
        val record = RecordEntity(
            id = id,
            displayId = "ZFQ-$datePart-${id.take(4).uppercase(Locale.US)}",
            recordName = name,
            createdAt = now,
            updatedAt = now,
            killsWeight = defaults.killsWeight,
            damageWeight = defaults.damageWeight,
            survivalWeight = defaults.survivalWeight
        )

        database.withTransaction {
            recordDao.insertRecord(record)
            recordDao.insertSlots(
                (1..PLAYER_CAPACITY).map { slotNumber ->
                    RecordPlayerSlotEntity(
                        recordId = id,
                        slotNumber = slotNumber,
                        playerId = null,
                        assignedAt = null,
                        updatedAt = now
                    )
                }
            )
            journal.record(record)
            audit("record.created", "record", record.id, mapOf("recordId" to record.id))
        }
        return record
    }

    suspend fun assignExistingPlayer(recordId: String, slotNumber: Int, playerId: String) {
        database.withTransaction {
            val player = recordDao.findPlayerById(playerId)
                ?: throw IllegalStateException("Selected player registry mein nahi mila.")
            check(!player.isArchived) { "Archived player ko record mein add nahi kar sakte." }
            val before = recordDao.findSlot(recordId, slotNumber)
                ?: throw IllegalStateException("Player slot nahi mila.")
            assignPlayerInternal(recordId, slotNumber, playerId)
            if (before.playerId != playerId) {
                val updated = recordDao.findSlot(recordId, slotNumber)
                    ?: error("Player slot disappeared after assignment")
                journal.matchStat(updated)
                audit("player.assigned", "record_slot", "$recordId:$slotNumber", mapOf(
                    "recordId" to recordId, "playerId" to playerId, "slotNumber" to slotNumber.toString(),
                    "field" to "playerId", "oldValue" to (before.playerId ?: "empty"), "newValue" to playerId
                ))
            }
        }
    }

    suspend fun createPlayerAndAssign(
        recordId: String,
        slotNumber: Int,
        name: String,
        phone: String,
        uid: String
    ): PlayerEntity {
        val now = System.currentTimeMillis()
        val player = PlayerEntity(
            id = UUID.randomUUID().toString(),
            playerName = name,
            phoneNumber = phone,
            freeFireUid = uid,
            createdAt = now,
            updatedAt = now
        )
        database.withTransaction {
            playerDao.insert(player)
            journal.player(player)
            assignPlayerInternal(recordId, slotNumber, player.id)
            recordDao.findSlot(recordId, slotNumber)?.let { journal.matchStat(it) }
            audit("player.created_and_assigned", "record_slot", "$recordId:$slotNumber", mapOf(
                "recordId" to recordId, "playerId" to player.id, "slotNumber" to slotNumber.toString(),
                "field" to "playerId", "oldValue" to "empty", "newValue" to player.id
            ))
        }
        return player
    }

    suspend fun saveKills(recordId: String, slotNumber: Int, value: Int?) {
        require(value == null || value in 0..999) { "Kills 0 se 999 ke darmiyan honi chahiye." }
        database.withTransaction {
            val before = recordDao.findSlot(recordId, slotNumber)
            ensureStatsUpdated(recordDao.updateKills(recordId, slotNumber, value, System.currentTimeMillis()))
            recordDao.findSlot(recordId, slotNumber)?.let { slot ->
                journal.matchStat(slot)
                audit("match_stat.kills_updated", "record_slot", "$recordId:$slotNumber", mapOf(
                    "recordId" to recordId, "playerId" to (slot.playerId ?: "unknown"),
                    "slotNumber" to slotNumber.toString(), "field" to "kills",
                    "oldValue" to (before?.kills?.toString() ?: "empty"), "newValue" to (value?.toString() ?: "empty")
                ))
            }
        }
    }

    suspend fun saveDamage(recordId: String, slotNumber: Int, value: Int?) {
        require(value == null || value in 0..999_999) { "Damage 0 se 999999 ke darmiyan honi chahiye." }
        database.withTransaction {
            val before = recordDao.findSlot(recordId, slotNumber)
            ensureStatsUpdated(recordDao.updateDamage(recordId, slotNumber, value, System.currentTimeMillis()))
            recordDao.findSlot(recordId, slotNumber)?.let { slot ->
                journal.matchStat(slot)
                audit("match_stat.damage_updated", "record_slot", "$recordId:$slotNumber", mapOf(
                    "recordId" to recordId, "playerId" to (slot.playerId ?: "unknown"),
                    "slotNumber" to slotNumber.toString(), "field" to "damage",
                    "oldValue" to (before?.damage?.toString() ?: "empty"), "newValue" to (value?.toString() ?: "empty")
                ))
            }
        }
    }

    suspend fun saveSurvivalSeconds(recordId: String, slotNumber: Int, value: Int?) {
        require(value == null || value in 0..86_400) { "Survival time 0 se 86400 seconds ke darmiyan honi chahiye." }
        database.withTransaction {
            val before = recordDao.findSlot(recordId, slotNumber)
            ensureStatsUpdated(recordDao.updateSurvivalSeconds(recordId, slotNumber, value, System.currentTimeMillis()))
            recordDao.findSlot(recordId, slotNumber)?.let { slot ->
                journal.matchStat(slot)
                audit("match_stat.survival_updated", "record_slot", "$recordId:$slotNumber", mapOf(
                    "recordId" to recordId, "playerId" to (slot.playerId ?: "unknown"),
                    "slotNumber" to slotNumber.toString(), "field" to "survivalSeconds",
                    "oldValue" to (before?.survivalSeconds?.toString() ?: "empty"), "newValue" to (value?.toString() ?: "empty")
                ))
            }
        }
    }

    suspend fun saveBooyah(recordId: String, slotNumber: Int, value: Boolean) {
        database.withTransaction {
            val before = recordDao.findSlot(recordId, slotNumber)
            ensureStatsUpdated(recordDao.updateBooyah(recordId, slotNumber, value, System.currentTimeMillis()))
            recordDao.findSlot(recordId, slotNumber)?.let { slot ->
                journal.matchStat(slot)
                audit("match_stat.booyah_updated", "record_slot", "$recordId:$slotNumber", mapOf(
                    "recordId" to recordId, "playerId" to (slot.playerId ?: "unknown"),
                    "slotNumber" to slotNumber.toString(), "field" to "booyah",
                    "oldValue" to (before?.booyah?.toString() ?: "empty"), "newValue" to (value.toString())
                ))
            }
        }
    }

    private fun ensureStatsUpdated(updatedRows: Int) {
        check(updatedRows == 1) { "Player slot nahi mila. Pehle is slot mein player assign karein." }
    }

    suspend fun clearSlot(recordId: String, slotNumber: Int) {
        database.withTransaction {
            val current = recordDao.findSlot(recordId, slotNumber)
                ?: throw IllegalStateException("Player slot nahi mila.")
            val oldPlayerId = current.playerId ?: return@withTransaction
            check(current.kills == null && current.damage == null && current.survivalSeconds == null) {
                "Is player ke match stats mojood hain. Slot clear karne se pehle Kills, Damage aur Survival fields khali karein."
            }
            val now = System.currentTimeMillis()
            val history = RecordSlotHistoryEntity(
                id = UUID.randomUUID().toString(),
                recordId = recordId,
                slotNumber = slotNumber,
                previousPlayerId = oldPlayerId,
                newPlayerId = null,
                changedAt = now
            )
            recordDao.insertHistory(history)
            journal.slotHistory(history)
            val cleared = current.copy(
                playerId = null,
                assignedAt = null,
                updatedAt = now,
                kills = null,
                damage = null,
                survivalSeconds = null,
                booyah = null,
                statsUpdatedAt = null
            )
            recordDao.updateSlot(cleared)
            journal.matchStat(cleared)
            audit("player.removed_from_record", "record_slot", "$recordId:$slotNumber", mapOf(
                "recordId" to recordId, "playerId" to oldPlayerId, "reasonCode" to "slot_cleared",
                "slotNumber" to slotNumber.toString(), "field" to "playerId",
                "oldValue" to oldPlayerId, "newValue" to "empty"
            ))
        }
    }

    private suspend fun assignPlayerInternal(recordId: String, slotNumber: Int, playerId: String) {
        require(slotNumber in 1..PLAYER_CAPACITY) { "Slot number 1 se 48 ke darmiyan hona chahiye." }
        val slot = recordDao.findSlot(recordId, slotNumber)
            ?: throw IllegalStateException("Player slot nahi mila.")
        val alreadyAssigned = recordDao.findSlotForPlayer(recordId, playerId)
        check(alreadyAssigned == null || alreadyAssigned.slotNumber == slotNumber) {
            "Yeh player isi record ke slot ${alreadyAssigned?.slotNumber} mein pehle se hai."
        }
        if (slot.playerId == playerId) return
        check(slot.kills == null && slot.damage == null && slot.survivalSeconds == null) {
            "Is slot ke match stats mojood hain. Player replace karne se pehle Kills, Damage aur Survival fields khali karein."
        }

        val now = System.currentTimeMillis()
        val history = RecordSlotHistoryEntity(
            id = UUID.randomUUID().toString(),
            recordId = recordId,
            slotNumber = slotNumber,
            previousPlayerId = slot.playerId,
            newPlayerId = playerId,
            changedAt = now
        )
        recordDao.insertHistory(history)
        journal.slotHistory(history)
        recordDao.updateSlot(
            slot.copy(
                playerId = playerId,
                assignedAt = now,
                updatedAt = now,
                kills = null,
                damage = null,
                survivalSeconds = null,
                booyah = null,
                statsUpdatedAt = null
            )
        )
    }

    private suspend fun audit(
        action: String, targetType: String, targetId: String, metadata: Map<String, String>
    ) {
        val actor = auditActor()
        auditLogger.log(actor.actorId, actor.role, action, targetType, targetId, metadata)
    }

    companion object {
        const val PLAYER_CAPACITY = 48
    }
}
