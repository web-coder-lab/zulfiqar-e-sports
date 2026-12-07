package com.zulfiqaresports.app.security.audit

import org.json.JSONObject
import java.util.UUID

class AdminAuditLogger(private val dao: AdminAuditLogDao) {
    private val allowedMetadataKeys = setOf(
        "recordId", "playerId", "provider", "fileCount", "schemaVersion", "reasonCode",
        "field", "oldValue", "newValue", "slotNumber"
    )

    suspend fun log(
        actorId: String,
        actorRole: String,
        action: String,
        targetType: String? = null,
        targetId: String? = null,
        metadata: Map<String, String> = emptyMap()
    ) {
        require(actorId.isNotBlank() && actorId.length <= 100)
        require(actorRole.length <= 40 && action.matches(Regex("[a-zA-Z0-9_.-]{2,80}")))
        require(targetType == null || targetType.length <= 60)
        require(targetId == null || targetId.length <= 120)
        require(targetId == null || !targetId.matches(Regex("[0-9]{6,15}"))) {
            "Audit targetId must not contain a phone number"
        }
        val safe = JSONObject()
        metadata.filterKeys { it in allowedMetadataKeys }.forEach { (key, value) ->
            // Defence in depth: even future callers cannot persist a phone-number-like value.
            val redacted = value.replace(Regex("(?<![0-9])\\+?[0-9]{7,15}(?![0-9])"), "[REDACTED]")
            safe.put(key, redacted.take(120))
        }
        dao.append(
            AdminAuditLogEntity(
                eventId = UUID.randomUUID().toString(),
                actorId = actorId,
                actorRole = actorRole,
                action = action,
                targetType = targetType,
                targetId = targetId,
                safeMetadataJson = safe.toString(),
                createdAtEpochMillis = System.currentTimeMillis()
            )
        )
    }
}
