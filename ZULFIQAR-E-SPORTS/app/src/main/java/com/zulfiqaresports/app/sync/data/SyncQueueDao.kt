package com.zulfiqaresports.app.sync.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface SyncQueueDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun enqueue(change: SyncQueueEntity)

    @Query("SELECT * FROM sync_queue WHERE state = 'PENDING' ORDER BY createdAtEpochMillis, rowid LIMIT :limit")
    suspend fun loadPending(limit: Int = 200): List<SyncQueueEntity>

    @Query("UPDATE sync_queue SET state = 'SYNCED', lastError = NULL WHERE changeId IN (:ids)")
    suspend fun markSynced(ids: List<String>)

    @Query("UPDATE sync_queue SET state = 'CONFLICT', lastError = :reason WHERE changeId = :id")
    suspend fun markConflict(id: String, reason: String)

    @Query("SELECT * FROM sync_queue WHERE state = 'CONFLICT' ORDER BY createdAtEpochMillis, rowid")
    suspend fun loadConflicts(): List<SyncQueueEntity>

    @Query("UPDATE sync_queue SET state = 'RESOLVED', lastError = :resolution WHERE entityType = :entityType AND entityId = :entityId AND state IN ('PENDING','CONFLICT','ERROR')")
    suspend fun resolveOpenChanges(entityType: String, entityId: String, resolution: String): Int

    @Query("UPDATE sync_queue SET state = 'ERROR', lastError = :reason WHERE changeId = :id")
    suspend fun recordError(id: String, reason: String)

    @Query("SELECT COUNT(*) FROM sync_queue WHERE state = 'PENDING'")
    suspend fun pendingCount(): Int

    @Query("SELECT COUNT(*) FROM sync_queue WHERE state = 'CONFLICT'")
    suspend fun conflictCount(): Int

    @Query("SELECT EXISTS(SELECT 1 FROM sync_queue WHERE entityType = :entityType AND entityId = :entityId AND state IN ('PENDING','CONFLICT','ERROR'))")
    suspend fun hasOpenChange(entityType: String, entityId: String): Boolean

    @Query("SELECT * FROM sync_queue ORDER BY createdAtEpochMillis, rowid")
    suspend fun allRows(): List<SyncQueueEntity>

    @Query("DELETE FROM sync_queue")
    suspend fun clearAll()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun restoreRows(rows: List<SyncQueueEntity>)

    @Query("UPDATE sync_queue SET state = 'PENDING', lastError = NULL WHERE state = 'ERROR'")
    suspend fun requeueErrors(): Int

    @Query("UPDATE sync_queue SET state = 'ERROR', lastError = :reason WHERE changeId = :id")
    suspend fun markError(id: String, reason: String)
}
