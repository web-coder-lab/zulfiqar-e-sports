package com.zulfiqaresports.app.sync.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "sync_entity_versions", primaryKeys = ["entityType", "entityId"])
data class SyncEntityVersionEntity(
    val entityType: String,
    val entityId: String,
    val version: Long
)

@Entity(tableName = "sync_metadata")
data class SyncMetadataEntity(
    @PrimaryKey val key: String,
    val value: Long
)
