package com.zulfiqaresports.app.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "records",
    indices = [Index(value = ["display_id"], unique = true)]
)
data class RecordEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,

    @ColumnInfo(name = "display_id")
    val displayId: String,

    @ColumnInfo(name = "record_name")
    val recordName: String,

    @ColumnInfo(name = "created_at")
    val createdAt: Long,

    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,

    // Immutable per-record scoring snapshot. Global defaults only affect new records.
    @ColumnInfo(name = "kills_weight", defaultValue = "50")
    val killsWeight: Int = 50,

    @ColumnInfo(name = "damage_weight", defaultValue = "30")
    val damageWeight: Int = 30,

    @ColumnInfo(name = "survival_weight", defaultValue = "20")
    val survivalWeight: Int = 20
)
