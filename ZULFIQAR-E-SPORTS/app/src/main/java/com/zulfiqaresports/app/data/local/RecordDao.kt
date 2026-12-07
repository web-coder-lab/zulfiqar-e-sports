package com.zulfiqaresports.app.data.local

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import androidx.room.ColumnInfo
import kotlinx.coroutines.flow.Flow

data class RecordListRow(
    @Embedded val record: RecordEntity,
    @ColumnInfo(name = "filled_count") val filledCount: Int,
    @ColumnInfo(name = "stats_complete_count") val statsCompleteCount: Int
)

data class RecordSlotRow(
    @Embedded val slot: RecordPlayerSlotEntity,
    @ColumnInfo(name = "player_name") val playerName: String?,
    @ColumnInfo(name = "free_fire_uid") val freeFireUid: String?
)

data class LifetimePlayerStatsRow(
    @ColumnInfo(name = "player_id") val playerId: String,
    @ColumnInfo(name = "player_name") val playerName: String,
    @ColumnInfo(name = "free_fire_uid") val freeFireUid: String,
    @ColumnInfo(name = "record_count") val recordCount: Int,
    @ColumnInfo(name = "completed_record_count") val completedRecordCount: Int,
    @ColumnInfo(name = "total_kills") val totalKills: Long,
    @ColumnInfo(name = "total_damage") val totalDamage: Long,
    @ColumnInfo(name = "total_survival_seconds") val totalSurvivalSeconds: Long
)

@Dao
interface RecordDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertRecord(record: RecordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecord(record: RecordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecordList(records: List<RecordEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSlots(slots: List<RecordPlayerSlotEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertSlotsIfMissing(slots: List<RecordPlayerSlotEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHistory(rows: List<RecordSlotHistoryEntity>)

    @Query("SELECT * FROM records ORDER BY id")
    suspend fun allRecords(): List<RecordEntity>

    @Query("SELECT * FROM record_player_slots ORDER BY record_id, slot_number")
    suspend fun allSlots(): List<RecordPlayerSlotEntity>

    @Query("SELECT * FROM record_slot_history ORDER BY changed_at, id")
    suspend fun allHistory(): List<RecordSlotHistoryEntity>

    @Query("SELECT * FROM record_slot_history WHERE id = :historyId LIMIT 1")
    suspend fun findHistoryById(historyId: String): RecordSlotHistoryEntity?

    @Query("DELETE FROM record_slot_history")
    suspend fun clearHistory()

    @Query("DELETE FROM record_player_slots")
    suspend fun clearSlots()

    @Query("DELETE FROM records")
    suspend fun clearRecords()

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertSlots(slots: List<RecordPlayerSlotEntity>)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertHistory(history: RecordSlotHistoryEntity)

    @Query(
        """
        SELECT records.*,
               COUNT(CASE WHEN record_player_slots.player_id IS NOT NULL THEN 1 END) AS filled_count,
               COUNT(CASE WHEN record_player_slots.player_id IS NOT NULL
                               AND record_player_slots.kills IS NOT NULL
                               AND record_player_slots.damage IS NOT NULL
                               AND record_player_slots.survival_seconds IS NOT NULL
                          THEN 1 END) AS stats_complete_count
        FROM records
        LEFT JOIN record_player_slots ON record_player_slots.record_id = records.id
        GROUP BY records.id
        ORDER BY records.created_at DESC
        """
    )
    fun observeRecords(): Flow<List<RecordListRow>>

    @Query("SELECT * FROM records WHERE id = :recordId LIMIT 1")
    fun observeRecord(recordId: String): Flow<RecordEntity?>

    @Query("SELECT * FROM records WHERE id = :recordId LIMIT 1")
    suspend fun getRecord(recordId: String): RecordEntity?

    @Query(
        """
        SELECT players.id AS player_id,
               players.player_name AS player_name,
               players.free_fire_uid AS free_fire_uid,
               COUNT(DISTINCT record_player_slots.record_id) AS record_count,
               COUNT(DISTINCT CASE
                   WHEN record_player_slots.kills IS NOT NULL
                    AND record_player_slots.damage IS NOT NULL
                    AND record_player_slots.survival_seconds IS NOT NULL
                   THEN record_player_slots.record_id END) AS completed_record_count,
               COALESCE(SUM(record_player_slots.kills), 0) AS total_kills,
               COALESCE(SUM(record_player_slots.damage), 0) AS total_damage,
               COALESCE(SUM(record_player_slots.survival_seconds), 0) AS total_survival_seconds
        FROM players
        INNER JOIN record_player_slots ON record_player_slots.player_id = players.id
        GROUP BY players.id
        ORDER BY total_kills DESC, total_damage DESC, total_survival_seconds DESC,
                 players.player_name COLLATE NOCASE ASC
        """
    )
    fun observeLifetimeLeaderboard(): Flow<List<LifetimePlayerStatsRow>>

    @Query(
        """
        SELECT record_player_slots.*,
               players.player_name AS player_name,
               players.free_fire_uid AS free_fire_uid
        FROM record_player_slots
        LEFT JOIN players ON players.id = record_player_slots.player_id
        WHERE record_player_slots.record_id = :recordId
        ORDER BY record_player_slots.slot_number ASC
        """
    )
    fun observeSlots(recordId: String): Flow<List<RecordSlotRow>>

    @Query("SELECT * FROM record_player_slots WHERE record_id = :recordId AND slot_number = :slotNumber LIMIT 1")
    suspend fun findSlot(recordId: String, slotNumber: Int): RecordPlayerSlotEntity?

    @Query("SELECT * FROM record_player_slots WHERE record_id = :recordId AND player_id = :playerId LIMIT 1")
    suspend fun findSlotForPlayer(recordId: String, playerId: String): RecordPlayerSlotEntity?

    @Update
    suspend fun updateSlot(slot: RecordPlayerSlotEntity): Int

    @Query("UPDATE record_player_slots SET kills = :value, stats_updated_at = :now, updated_at = :now WHERE record_id = :recordId AND slot_number = :slotNumber AND player_id IS NOT NULL")
    suspend fun updateKills(recordId: String, slotNumber: Int, value: Int?, now: Long): Int

    @Query("UPDATE record_player_slots SET damage = :value, stats_updated_at = :now, updated_at = :now WHERE record_id = :recordId AND slot_number = :slotNumber AND player_id IS NOT NULL")
    suspend fun updateDamage(recordId: String, slotNumber: Int, value: Int?, now: Long): Int

    @Query("UPDATE record_player_slots SET survival_seconds = :value, stats_updated_at = :now, updated_at = :now WHERE record_id = :recordId AND slot_number = :slotNumber AND player_id IS NOT NULL")
    suspend fun updateSurvivalSeconds(recordId: String, slotNumber: Int, value: Int?, now: Long): Int

    @Query("UPDATE record_player_slots SET booyah = :value, stats_updated_at = :now, updated_at = :now WHERE record_id = :recordId AND slot_number = :slotNumber AND player_id IS NOT NULL")
    suspend fun updateBooyah(recordId: String, slotNumber: Int, value: Boolean?, now: Long): Int

    @Query("SELECT * FROM players WHERE id = :playerId LIMIT 1")
    suspend fun findPlayerById(playerId: String): PlayerEntity?

    @Query(
        """
        SELECT players.* FROM players
        WHERE players.is_archived = 0
          AND (
            :query = ''
            OR players.player_name LIKE '%' || :query || '%' COLLATE NOCASE
            OR (:digitsQuery != '' AND players.phone_number LIKE '%' || :digitsQuery || '%')
            OR (:digitsQuery != '' AND players.free_fire_uid LIKE '%' || :digitsQuery || '%')
          )
          AND NOT EXISTS (
            SELECT 1 FROM record_player_slots
            WHERE record_player_slots.record_id = :recordId
              AND record_player_slots.player_id = players.id
          )
        ORDER BY players.player_name COLLATE NOCASE ASC
        """
    )
    fun searchAvailablePlayers(
        recordId: String,
        query: String,
        digitsQuery: String
    ): Flow<List<PlayerEntity>>
}
