package com.zulfiqaresports.app

import android.content.Context
import com.zulfiqaresports.app.data.local.ZulfiqarDatabase
import com.zulfiqaresports.app.security.audit.AdminAuditLogger
import com.zulfiqaresports.app.sync.conflicts.SyncConflictManager
import com.zulfiqaresports.app.security.api.AdminSecurityApiClient
import com.zulfiqaresports.app.security.crypto.AndroidKeystoreSecretStore
import com.zulfiqaresports.app.sync.api.SyncApiClient
import com.zulfiqaresports.app.sync.api.SyncTokenProvider
import com.zulfiqaresports.app.sync.data.RoomLocalSyncStore
import com.zulfiqaresports.app.sync.data.SyncRepository
import com.zulfiqaresports.app.sync.runtime.DeviceIdentity
import com.zulfiqaresports.app.sync.runtime.ServerEndpointStore
import com.zulfiqaresports.app.sync.worker.SyncRuntime
import com.zulfiqaresports.app.sync.worker.SyncWorkScheduler

/** Central runtime wiring. Server credentials never enter BuildConfig or APK resources. */
object AppRuntime {
    const val ACCESS_TOKEN_KEY = "admin_access_token"

    fun secretStore(context: Context) = AndroidKeystoreSecretStore(context.applicationContext)

    fun auditLogger(context: Context) = AdminAuditLogger(
        ZulfiqarDatabase.getInstance(context.applicationContext).adminAuditLogDao()
    )

    fun serverUrl(context: Context): String = ServerEndpointStore(context.applicationContext).get()

    fun saveServerUrl(context: Context, url: String): String {
        val appContext = context.applicationContext
        val endpointStore = ServerEndpointStore(appContext)
        val previous = endpointStore.get()
        val saved = endpointStore.save(url)
        if (previous != saved) {
            // Never forward a bearer token issued by a different server origin.
            secretStore(appContext).remove(ACCESS_TOKEN_KEY)
            SyncRuntime.repository = null
            SyncWorkScheduler.cancel(appContext)
        }
        return saved
    }

    fun securityApi(context: Context): AdminSecurityApiClient {
        val url = serverUrl(context)
        require(url.isNotBlank()) { "Pehle Settings mein HTTPS server URL save karein." }
        return AdminSecurityApiClient(url, secretStore(context))
    }

    fun syncApi(context: Context): SyncApiClient {
        val baseUrl = serverUrl(context)
        require(baseUrl.isNotBlank()) { "Pehle Settings mein HTTPS server URL save karein." }
        val tokenStore = secretStore(context)
        return SyncApiClient(baseUrl, SyncTokenProvider {
            tokenStore.get(ACCESS_TOKEN_KEY) ?: throw IllegalStateException("Admin session expire ho gayi. Dobara login karein.")
        }, allowCleartextForDevelopment = isLocalServer(baseUrl))
    }

    private fun isLocalServer(url: String): Boolean =
        url.startsWith("http://127.0.0.1") || url.startsWith("http://localhost")

    fun configureSync(context: Context, baseUrl: String = serverUrl(context)) {
        val appContext = context.applicationContext
        val tokenStore = secretStore(appContext)
        if (baseUrl.isBlank() || tokenStore.get(ACCESS_TOKEN_KEY).isNullOrBlank()) {
            SyncRuntime.repository = null
            return
        }
        val api = SyncApiClient(
            baseUrl = baseUrl,
            tokenProvider = SyncTokenProvider {
                tokenStore.get(ACCESS_TOKEN_KEY) ?: throw IllegalStateException("Admin session expire ho gayi. Dobara login karein.")
            },
            allowCleartextForDevelopment = isLocalServer(baseUrl)
        )
        val database = ZulfiqarDatabase.getInstance(appContext)
        val local = RoomLocalSyncStore(database, DeviceIdentity.get(appContext))
        SyncRuntime.repository = SyncRepository(api, local)
        SyncWorkScheduler.schedulePeriodic(appContext)
    }

    fun conflictManager(context: Context): SyncConflictManager {
        val appContext = context.applicationContext
        return SyncConflictManager(
            database = ZulfiqarDatabase.getInstance(appContext),
            api = syncApi(appContext),
            auditLogger = auditLogger(appContext),
            deviceId = DeviceIdentity.get(appContext)
        )
    }

    fun backupRepository(context: Context): com.zulfiqaresports.app.security.backup.EncryptedBackupRepository {
        val appContext = context.applicationContext
        val database = ZulfiqarDatabase.getInstance(appContext)
        val adapter = com.zulfiqaresports.app.security.backup.RoomDatabaseBackupAdapter(appContext, database)
        return com.zulfiqaresports.app.security.backup.EncryptedBackupRepository(
            appContext.contentResolver,
            adapter,
            adapter
        )
    }
}
