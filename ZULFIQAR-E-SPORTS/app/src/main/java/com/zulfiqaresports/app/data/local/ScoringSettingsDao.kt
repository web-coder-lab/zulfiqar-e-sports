package com.zulfiqaresports.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ScoringSettingsDao {
    @Query("SELECT * FROM scoring_settings WHERE id = 'default' LIMIT 1")
    fun observeDefault(): Flow<ScoringSettingsEntity?>

    @Query("SELECT * FROM scoring_settings WHERE id = 'default' LIMIT 1")
    suspend fun getDefault(): ScoringSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIfMissing(settings: ScoringSettingsEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(settings: ScoringSettingsEntity)

    @Query("SELECT * FROM scoring_settings ORDER BY id")
    suspend fun allSettings(): List<ScoringSettingsEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveAll(settings: List<ScoringSettingsEntity>)

    @Query("DELETE FROM scoring_settings")
    suspend fun clearAll()
}
