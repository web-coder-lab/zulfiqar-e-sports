package com.zulfiqaresports.app.security.api

import com.zulfiqaresports.app.security.crypto.AndroidKeystoreSecretStore
import com.zulfiqaresports.app.sync.api.SyncTokenProvider

/** Adapter so the Phase 7 sync client uses the same Keystore-protected Phase 8 admin session. */
class KeystoreSyncTokenProvider(
    private val secretStore: AndroidKeystoreSecretStore
) : SyncTokenProvider {
    override fun getToken(): String =
        secretStore.get("admin_access_token") ?: throw SecurityException("Admin session is missing; sign in again")
}
