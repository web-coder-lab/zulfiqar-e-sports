package com.zulfiqaresports.app.security.audit

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "admin_audit_log",
    indices = [Index(value = ["createdAtEpochMillis"]), Index(value = ["actorId"])]
)
data class AdminAuditLogEntity(
    @PrimaryKey val eventId: String,
    val actorId: String,
    val actorRole: String,
    val action: String,
    val targetType: String?,
    val targetId: String?,
    /** Redacted, bounded JSON metadata only. Never store tokens, passwords, phone numbers or raw payloads. */
    val safeMetadataJson: String,
    val createdAtEpochMillis: Long
)
