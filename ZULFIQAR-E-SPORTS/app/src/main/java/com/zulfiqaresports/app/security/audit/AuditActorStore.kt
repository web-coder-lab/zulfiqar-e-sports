package com.zulfiqaresports.app.security.audit

import android.content.Context
import com.zulfiqaresports.app.security.api.AdminSession

/** Small non-secret actor descriptor for local audit attribution; bearer tokens stay in Keystore. */
data class AuditActor(val actorId: String, val role: String)

object AuditActorStore {
    private const val PREFS = "zfq_audit_actor"
    private const val KEY_ACTOR_ID = "actor_id"
    private const val KEY_ROLE = "actor_role"

    fun save(context: Context, session: AdminSession) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_ACTOR_ID, session.adminId)
            .putString(KEY_ROLE, session.role.name.lowercase())
            .apply()
    }

    fun clear(context: Context) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply()
    }

    fun current(context: Context): AuditActor {
        val preferences = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return AuditActor(
            actorId = preferences.getString(KEY_ACTOR_ID, null) ?: "local-device",
            role = preferences.getString(KEY_ROLE, null) ?: "local_admin"
        )
    }
}
