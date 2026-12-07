package com.zulfiqaresports.app.sync.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface SyncStateDao {
    @Query("SELECT version FROM sync_entity_versions WHERE entityType = :entityType AND entityId = :entityId LIMIT 1")
    suspend fun getVersion(entityType: String, entityId: String): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveVersion(version: SyncEntityVersionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveVersions(versions: List<SyncEntityVersionEntity>)

    @Query("SELECT * FROM sync_entity_versions ORDER BY entityType, entityId")
    suspend fun allVersions(): List<SyncEntityVersionEntity>

    @Query("SELECT value FROM sync_metadata WHERE `key` = :key LIMIT 1")
    suspend fun getMetadata(key: String): Long?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveMetadata(value: SyncMetadataEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveMetadataRows(values: List<SyncMetadataEntity>)

    @Query("SELECT * FROM sync_metadata ORDER BY `key`")
    suspend fun allMetadata(): List<SyncMetadataEntity>

    @Query("DELETE FROM sync_entity_versions")
    suspend fun clearVersions()

    @Query("DELETE FROM sync_metadata")
    suspend fun clearMetadata()
}
