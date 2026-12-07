package com.zulfiqaresports.app.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "record_slot_history",
    indices = [
        Index(value = ["record_id", "slot_number", "changed_at"]),
        Index(value = ["previous_player_id"]),
        Index(value = ["new_player_id"])
    ],
    foreignKeys = [
        ForeignKey(
            entity = RecordEntity::class,
            parentColumns = ["id"],
            childColumns = ["record_id"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = PlayerEntity::class,
            parentColumns = ["id"],
            childColumns = ["previous_player_id"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = PlayerEntity::class,
            parentColumns = ["id"],
            childColumns = ["new_player_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ]
)
data class RecordSlotHistoryEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,

    @ColumnInfo(name = "record_id")
    val recordId: String,

    @ColumnInfo(name = "slot_number")
    val slotNumber: Int,

    @ColumnInfo(name = "previous_player_id")
    val previousPlayerId: String?,

    @ColumnInfo(name = "new_player_id")
    val newPlayerId: String?,

    @ColumnInfo(name = "changed_at")
    val changedAt: Long
)
