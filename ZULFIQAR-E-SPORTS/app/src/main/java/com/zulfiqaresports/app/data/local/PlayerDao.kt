package com.zulfiqaresports.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PlayerDao {
    @Query(
        """
        SELECT * FROM players
        WHERE (:includeArchived = 1 OR is_archived = 0)
        ORDER BY is_archived ASC, player_name COLLATE NOCASE ASC
        """
    )
    fun observePlayers(includeArchived: Boolean): Flow<List<PlayerEntity>>

    @Query(
        """
        SELECT * FROM players
        WHERE (:includeArchived = 1 OR is_archived = 0)
          AND (
            (LENGTH(:query) > 0 AND player_name LIKE '%' || :query || '%' COLLATE NOCASE)
            OR (LENGTH(:digitsQuery) > 0 AND free_fire_uid LIKE '%' || :digitsQuery || '%')
            OR (LENGTH(:digitsQuery) > 0 AND phone_number LIKE '%' || :digitsQuery || '%')
          )
        ORDER BY is_archived ASC, player_name COLLATE NOCASE ASC
        """
    )
    fun searchPlayers(
        query: String,
        digitsQuery: String,
        includeArchived: Boolean
    ): Flow<List<PlayerEntity>>

    @Query("SELECT * FROM players WHERE free_fire_uid = :uid LIMIT 1")
    suspend fun findByUid(uid: String): PlayerEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(player: PlayerEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(player: PlayerEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(players: List<PlayerEntity>)

    @Query("SELECT * FROM players ORDER BY id")
    suspend fun allPlayers(): List<PlayerEntity>

    @Query("SELECT * FROM players WHERE id = :playerId LIMIT 1")
    suspend fun findById(playerId: String): PlayerEntity?

    @Query("DELETE FROM players")
    suspend fun clearAll()

    @Update
    suspend fun update(player: PlayerEntity): Int

    @Query(
        """
        UPDATE players
        SET is_archived = :archived,
            archived_at = :archivedAt,
            updated_at = :updatedAt
        WHERE id = :playerId
        """
    )
    suspend fun setArchived(
        playerId: String,
        archived: Boolean,
        archivedAt: Long?,
        updatedAt: Long
    ): Int
}
