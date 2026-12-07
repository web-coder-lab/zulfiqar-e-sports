package com.zulfiqaresports.app.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * A locally registered player identity.
 * Phone numbers remain inside the app-private database and are masked in list UI.
 */
@Entity(
    tableName = "players",
    indices = [
        Index(value = ["free_fire_uid"], unique = true),
        Index(value = ["player_name"]),
        Index(value = ["phone_number"])
    ]
)
data class PlayerEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,

    @ColumnInfo(name = "player_name")
    val playerName: String,

    @ColumnInfo(name = "phone_number")
    val phoneNumber: String,

    @ColumnInfo(name = "free_fire_uid")
    val freeFireUid: String,

    @ColumnInfo(name = "created_at")
    val createdAt: Long,

    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,

    @ColumnInfo(name = "is_archived", defaultValue = "0")
    val isArchived: Boolean = false,

    @ColumnInfo(name = "archived_at")
    val archivedAt: Long? = null
)
