# Admin role and permission matrix

The Android `RolePermissions` mapping is a presentation/use-case guard. The FastAPI server independently checks the database-backed role on every authenticated request. A locally stored role value is never authoritative.

| Capability | Owner | Administrator | Results Editor | Read Only |
|---|---:|---:|---:|---:|
| View records/players | Yes | Yes | Yes | Yes |
| Edit player and match data | Yes | Yes | Yes | No |
| Finalize results | Yes | Yes | Yes | No |
| Export public result | Yes | Yes | Yes | Yes |
| Export private report | Yes | Yes | No | No |
| Create/restore backup | Yes | Yes | No | No |
| Manage database connectors | Yes | Yes | No | No |
| Manage administrator accounts | Yes | No | No | No |
| View security audit history | Yes | Yes | No | No |

There is one owner account. It is created once through the one-time bootstrap endpoint. The API does not let an owner create a second owner or change the owner role through ordinary admin-management endpoints.

## Server endpoint permissions

- `/v1/security/bootstrap`: one-time setup token; HTTPS required.
- `/v1/security/login`: username/password; HTTPS required; server-side lockout after five failed attempts for 15 minutes.
- `/v1/security/me`, `/logout`: any active role.
- `/v1/security/admins*`: owner only.
- `/v1/security/audit`: owner or administrator.
- Provider test/enable/disable and sync retry: owner or administrator.
- Sync push: owner, administrator, results editor.
- Sync pull/status and provider status: all roles.

Use HTTPS, trusted-host allowlisting, reverse-proxy login rate limits, server secret management, and encrypted persistent storage at deployment. The environment `ZULFIQAR_ADMIN_TOKEN` remains a backward-compatible owner-level emergency token; remove it after owner bootstrap and use individual accounts for routine access.
