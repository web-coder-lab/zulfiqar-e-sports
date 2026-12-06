package com.zulfiqaresports.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PlayerDao {
    @Query("SELECT * FROM players ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<Player>>

    @Query("SELECT * FROM players WHERE id = :id")
    suspend fun get(id: String): Player?

    @Query("SELECT * FROM players WHERE uid = :uid LIMIT 1")
    suspend fun byUid(uid: String): Player?

    @Query(
        """
        SELECT * FROM players
        WHERE originalName LIKE '%' || :q || '%'
           OR displayName LIKE '%' || :q || '%'
           OR phone LIKE '%' || :q || '%'
           OR uid LIKE '%' || :q || '%'
        ORDER BY originalName
        """
    )
    suspend fun search(q: String): List<Player>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(player: Player)

    @Update
    suspend fun update(player: Player)

    @Query("SELECT COUNT(*) FROM players")
    suspend fun count(): Int
}

@Dao
interface TournamentDao {
    @Query("SELECT * FROM tournaments ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<Tournament>>

    @Query("SELECT * FROM tournaments WHERE id = :id")
    suspend fun get(id: String): Tournament?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(t: Tournament)

    @Update
    suspend fun update(t: Tournament)

    @Query("SELECT COUNT(*) FROM tournaments")
    suspend fun count(): Int

    @Query("SELECT COUNT(*) FROM tournaments WHERE status = 'FINALIZED'")
    suspend fun completed(): Int
}

@Dao
interface SlotDao {
    @Query("SELECT * FROM slots WHERE tournamentId = :tid ORDER BY slotNumber")
    fun observe(tid: String): Flow<List<Slot>>

    @Query("SELECT * FROM slots WHERE tournamentId = :tid ORDER BY slotNumber")
    suspend fun list(tid: String): List<Slot>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(slots: List<Slot>)

    @Update
    suspend fun update(slot: Slot)

    @Query("SELECT COUNT(*) FROM slots WHERE tournamentId = :tid AND playerId IS NOT NULL")
    suspend fun filled(tid: String): Int
}

@Dao
interface ResultDao {
    @Query("SELECT * FROM results WHERE tournamentId = :tid")
    suspend fun forTournament(tid: String): List<MatchResult>

    @Query("SELECT * FROM results WHERE tournamentId = :tid")
    fun observe(tid: String): Flow<List<MatchResult>>

    @Query("SELECT * FROM results WHERE playerId = :pid")
    suspend fun forPlayer(pid: String): List<MatchResult>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(result: MatchResult)

    @Query("SELECT COALESCE(SUM(kills),0) FROM results")
    suspend fun totalKills(): Int

    @Query("SELECT COALESCE(SUM(damage),0) FROM results")
    suspend fun totalDamage(): Int

    @Query("SELECT COUNT(*) FROM results")
    suspend fun count(): Int
}

@Dao
interface AccountingDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addContribution(c: Contribution)

    @Query("SELECT * FROM contributions WHERE tournamentId = :tid")
    fun contributions(tid: String): Flow<List<Contribution>>

    @Query("SELECT * FROM contributions WHERE playerId = :pid")
    suspend fun forPlayer(pid: String): List<Contribution>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addPrize(p: Prize)

    @Query("SELECT * FROM prizes WHERE tournamentId = :tid")
    fun prizes(tid: String): Flow<List<Prize>>

    @Query("SELECT * FROM prizes")
    fun allPrizes(): Flow<List<Prize>>
}

@Dao
interface LogDao {
    @Insert
    suspend fun insert(log: ActivityLog)

    @Query("SELECT * FROM logs ORDER BY createdAt DESC LIMIT 300")
    fun recent(): Flow<List<ActivityLog>>
}

@Dao
interface SyncDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueue(item: SyncItem)

    @Query("SELECT * FROM sync_queue WHERE status = 'PENDING' ORDER BY createdAt")
    suspend fun pending(): List<SyncItem>

    @Query("SELECT COUNT(*) FROM sync_queue WHERE status = 'PENDING'")
    fun pendingCount(): Flow<Int>

    @Query("UPDATE sync_queue SET status = :status, error = :error WHERE id = :id")
    suspend fun mark(id: String, status: String, error: String)
}

@Dao
interface SettingDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun put(setting: Setting)

    @Query("SELECT value FROM settings WHERE key = :key")
    suspend fun get(key: String): String?
}
