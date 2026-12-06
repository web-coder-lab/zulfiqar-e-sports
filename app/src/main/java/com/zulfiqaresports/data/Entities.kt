package com.zulfiqaresports.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "players", indices = [Index(value = ["uid"], unique = true)])
data class Player(
    @PrimaryKey val id: String,
    val originalName: String,
    val displayName: String,
    val phone: String,
    val uid: String,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(tableName = "tournaments")
data class Tournament(
    @PrimaryKey val id: String,
    val title: String,
    val createdAt: Long,
    val dateMillis: Long,
    val status: String,
    val scoringVersion: String,
    val killWeight: Double,
    val damageWeight: Double,
    val survivalWeight: Double,
    val finalizedAt: Long? = null
)

@Entity(
    tableName = "slots",
    indices = [Index(value = ["tournamentId", "slotNumber"], unique = true)]
)
data class Slot(
    @PrimaryKey val id: String,
    val tournamentId: String,
    val slotNumber: Int,
    val playerId: String?,
    val contribution: Double,
    val replacedFromPlayerId: String? = null,
    val replacementReason: String? = null,
    val replacedAt: Long? = null,
    val replacedBy: String? = null
)

@Entity(tableName = "results", indices = [Index(value = ["tournamentId", "playerId"], unique = true)])
data class MatchResult(
    @PrimaryKey val id: String,
    val tournamentId: String,
    val playerId: String,
    val kills: Int,
    val damage: Int,
    val survivalSeconds: Int,
    val score: Double,
    val rank: Int,
    val reviewed: Boolean,
    val updatedAt: Long
)

@Entity(tableName = "contributions")
data class Contribution(
    @PrimaryKey val id: String,
    val tournamentId: String,
    val playerId: String,
    val amount: Double,
    val note: String,
    val createdAt: Long
)

@Entity(tableName = "prizes")
data class Prize(
    @PrimaryKey val id: String,
    val tournamentId: String,
    val title: String,
    val amount: Double,
    val fundedSeparately: Boolean,
    val status: String,
    val note: String,
    val createdAt: Long
)

@Entity(tableName = "logs")
data class ActivityLog(
    @PrimaryKey val id: String,
    val eventType: String,
    val recordId: String,
    val adminId: String,
    val oldValue: String,
    val newValue: String,
    val deviceId: String,
    val createdAt: Long,
    val syncStatus: String
)

@Entity(tableName = "sync_queue")
data class SyncItem(
    @PrimaryKey val id: String,
    val collection: String,
    val recordId: String,
    val payloadJson: String,
    val createdAt: Long,
    val status: String,
    val error: String = ""
)

@Entity(tableName = "settings")
data class Setting(
    @PrimaryKey val key: String,
    val value: String
)
