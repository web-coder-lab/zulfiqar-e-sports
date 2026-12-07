package com.zulfiqaresports.app.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "scoring_settings")
data class ScoringSettingsEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String = DEFAULT_ID,

    @ColumnInfo(name = "kills_weight")
    val killsWeight: Int = 50,

    @ColumnInfo(name = "damage_weight")
    val damageWeight: Int = 30,

    @ColumnInfo(name = "survival_weight")
    val survivalWeight: Int = 20,

    @ColumnInfo(name = "updated_at")
    val updatedAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val DEFAULT_ID = "default"
    }
}
