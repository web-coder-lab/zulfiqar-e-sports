package com.zulfiqaresports.app.sync.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "sync_queue", indices = [Index(value = ["state", "createdAtEpochMillis"])])
data class SyncQueueEntity(
    @PrimaryKey val changeId: String,
    val deviceId: String,
    val entityType: String,
    val entityId: String,
    val baseVersion: Long,
    val version: Long,
    val operation: String,
    val payloadJson: String,
    val createdAtEpochMillis: Long,
    val state: String = "PENDING",
    val lastError: String? = null
)
