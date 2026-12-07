package com.zulfiqaresports.app.security.audit

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AdminAuditLogDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun append(event: AdminAuditLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun restoreAll(events: List<AdminAuditLogEntity>)

    @Query("SELECT * FROM admin_audit_log ORDER BY createdAtEpochMillis, eventId")
    suspend fun allEvents(): List<AdminAuditLogEntity>

    @Query("DELETE FROM admin_audit_log")
    suspend fun clearAll()

    @Query("SELECT * FROM admin_audit_log ORDER BY createdAtEpochMillis DESC LIMIT :limit")
    fun observeLatest(limit: Int = 200): Flow<List<AdminAuditLogEntity>>

    @Query("SELECT * FROM admin_audit_log WHERE createdAtEpochMillis >= :fromEpochMillis ORDER BY createdAtEpochMillis DESC LIMIT :limit")
    suspend fun readSince(fromEpochMillis: Long, limit: Int = 500): List<AdminAuditLogEntity>
}
