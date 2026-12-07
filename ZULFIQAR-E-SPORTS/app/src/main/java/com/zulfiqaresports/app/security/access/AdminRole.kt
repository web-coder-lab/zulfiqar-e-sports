package com.zulfiqaresports.app.security.access

/** Roles are assigned by the authenticated server, never trusted from local preferences. */
enum class AdminRole {
    OWNER,
    ADMINISTRATOR,
    RESULTS_EDITOR,
    READ_ONLY;

    companion object {
        fun fromWire(value: String?): AdminRole? = when (value?.lowercase()) {
            "owner" -> OWNER
            "administrator" -> ADMINISTRATOR
            "results_editor" -> RESULTS_EDITOR
            "read_only" -> READ_ONLY
            else -> null
        }
    }
}

enum class AdminPermission {
    VIEW_RECORDS,
    VIEW_PLAYERS,
    EDIT_PLAYERS,
    EDIT_MATCH_STATS,
    FINALIZE_RESULTS,
    EXPORT_PUBLIC_REPORT,
    EXPORT_PRIVATE_REPORT,
    CREATE_BACKUP,
    RESTORE_BACKUP,
    MANAGE_DATABASE_CONNECTIONS,
    MANAGE_ADMINS,
    VIEW_AUDIT_LOGS
}

object RolePermissions {
    private val permissions = mapOf(
        AdminRole.OWNER to AdminPermission.entries.toSet(),
        AdminRole.ADMINISTRATOR to setOf(
            AdminPermission.VIEW_RECORDS,
            AdminPermission.VIEW_PLAYERS,
            AdminPermission.EDIT_PLAYERS,
            AdminPermission.EDIT_MATCH_STATS,
            AdminPermission.FINALIZE_RESULTS,
            AdminPermission.EXPORT_PUBLIC_REPORT,
            AdminPermission.EXPORT_PRIVATE_REPORT,
            AdminPermission.CREATE_BACKUP,
            AdminPermission.RESTORE_BACKUP,
            AdminPermission.MANAGE_DATABASE_CONNECTIONS,
            AdminPermission.VIEW_AUDIT_LOGS
        ),
        AdminRole.RESULTS_EDITOR to setOf(
            AdminPermission.VIEW_RECORDS,
            AdminPermission.VIEW_PLAYERS,
            AdminPermission.EDIT_PLAYERS,
            AdminPermission.EDIT_MATCH_STATS,
            AdminPermission.FINALIZE_RESULTS,
            AdminPermission.EXPORT_PUBLIC_REPORT
        ),
        AdminRole.READ_ONLY to setOf(
            AdminPermission.VIEW_RECORDS,
            AdminPermission.VIEW_PLAYERS,
            AdminPermission.EXPORT_PUBLIC_REPORT
        )
    )

    fun allows(role: AdminRole, permission: AdminPermission): Boolean =
        permissions[role]?.contains(permission) == true
}

class AuthorizationException(permission: AdminPermission) :
    SecurityException("Current admin role is not allowed to perform: $permission")

object AuthorizationGuard {
    fun require(role: AdminRole, permission: AdminPermission) {
        if (!RolePermissions.allows(role, permission)) {
            throw AuthorizationException(permission)
        }
    }

    fun can(role: AdminRole, permission: AdminPermission): Boolean =
        RolePermissions.allows(role, permission)
}
