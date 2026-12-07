package com.zulfiqaresports.app.sync.api

import com.zulfiqaresports.app.sync.model.ProviderStatus
import com.zulfiqaresports.app.sync.model.SyncChange
import com.zulfiqaresports.app.sync.model.SyncConflict
import com.zulfiqaresports.app.sync.model.SyncEntitySnapshot
import com.zulfiqaresports.app.sync.model.SyncPullPage
import com.zulfiqaresports.app.sync.model.SyncPushResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

fun interface SyncTokenProvider {
    /** Return the currently authenticated admin token; never hard-code it in source. */
    fun getToken(): String
}

class SyncHttpException(val statusCode: Int, message: String) : Exception(message)

/** Small platform-native HTTP client; uses HTTPS in production and bounded timeouts. */
class SyncApiClient(
    private val baseUrl: String,
    private val tokenProvider: SyncTokenProvider,
    private val allowCleartextForDevelopment: Boolean = false
) {
    init {
        require(baseUrl.startsWith("https://") ||
            (allowCleartextForDevelopment && (baseUrl.startsWith("http://localhost") ||
                baseUrl.startsWith("http://127.0.0.1") || baseUrl.startsWith("http://10.0.2.2")))) {
            "Use HTTPS for the sync server. HTTP is allowed only for explicit local development."
        }
    }

    suspend fun push(deviceId: String, changes: List<SyncChange>): SyncPushResult = withContext(Dispatchers.IO) {
        val body = JSONObject().put("deviceId", deviceId).put("changes", JSONArray().apply {
            changes.forEach { put(it.toJson()) }
        })
        val json = request("POST", "/v1/sync/push", body)
        val accepted = json.optJSONArray("acceptedChangeIds") ?: JSONArray()
        val acceptedIds = buildSet { for (i in 0 until accepted.length()) add(accepted.getString(i)) }
        val conflictsJson = json.optJSONArray("conflicts") ?: JSONArray()
        val conflicts = buildList {
            for (i in 0 until conflictsJson.length()) {
                val item = conflictsJson.getJSONObject(i)
                add(SyncConflict(
                    changeId = item.getString("changeId"),
                    entityType = item.getString("entityType"),
                    entityId = item.getString("entityId"),
                    serverVersion = item.optLong("serverVersion", 0),
                    reason = item.optString("reason", "Version conflict")
                ))
            }
        }
        SyncPushResult(acceptedIds, conflicts)
    }

    suspend fun pull(cursor: Long, limit: Int = 200): SyncPullPage = withContext(Dispatchers.IO) {
        val json = request("GET", "/v1/sync/pull?cursor=$cursor&limit=$limit", null)
        val rows = json.optJSONArray("changes") ?: JSONArray()
        val changes = buildList {
            for (i in 0 until rows.length()) add(rows.getJSONObject(i).toSyncChange())
        }
        SyncPullPage(changes, json.optLong("cursorNext", cursor), json.optBoolean("hasMore"))
    }

    suspend fun currentEntity(entityType: String, entityId: String): SyncEntitySnapshot = withContext(Dispatchers.IO) {
        require(entityType in setOf("player", "record", "match_stat", "slot_history", "scoring_rule")) {
            "Unsupported synchronized entity"
        }
        val path = "/v1/sync/entity/${URLEncoder.encode(entityType, "UTF-8")}/${URLEncoder.encode(entityId, "UTF-8")}"
        val json = request("GET", path, null)
        val changeJson = json.optJSONObject("change")
        SyncEntitySnapshot(
            version = json.getLong("version"),
            change = changeJson?.toSyncChange()
        )
    }

    suspend fun providerStatuses(): List<ProviderStatus> = withContext(Dispatchers.IO) {
        val rows = request("GET", "/v1/providers", null).optJSONArray("providers") ?: JSONArray()
        buildList {
            for (i in 0 until rows.length()) {
                val item = rows.getJSONObject(i)
                add(ProviderStatus(
                    provider = item.getString("provider"),
                    configured = item.optBoolean("configured"),
                    enabled = item.optBoolean("enabled"),
                    reachable = if (item.isNull("reachable")) null else item.optBoolean("reachable"),
                    pending = item.optLong("pending"),
                    failed = item.optLong("failed"),
                    lastSuccessEpochMillis = if (item.isNull("lastSuccessEpochMillis")) null else item.optLong("lastSuccessEpochMillis"),
                    message = item.optString("message").takeIf { it.isNotBlank() && it != "null" }
                ))
            }
        }
    }

    suspend fun testProvider(provider: String): JSONObject = withContext(Dispatchers.IO) {
        request("POST", "/v1/providers/${safeProvider(provider)}/test", JSONObject())
    }

    suspend fun setProviderEnabled(provider: String, enabled: Boolean): JSONObject = withContext(Dispatchers.IO) {
        val action = if (enabled) "enable" else "disable"
        request("POST", "/v1/providers/${safeProvider(provider)}/$action", JSONObject())
    }

    suspend fun retryPending(): JSONObject = withContext(Dispatchers.IO) {
        request("POST", "/v1/sync/retry", JSONObject())
    }

    private fun safeProvider(value: String): String {
        require(value in setOf("firebase", "mongodb", "postgresql")) { "Unsupported provider" }
        return URLEncoder.encode(value, "UTF-8")
    }

    private fun request(method: String, path: String, body: JSONObject?): JSONObject {
        val connection = (URL(baseUrl.trimEnd('/') + path).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15_000
            readTimeout = 30_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("Authorization", "Bearer ${tokenProvider.getToken()}")
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }
        try {
            if (body != null) connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.use { input -> BufferedReader(InputStreamReader(input, Charsets.UTF_8)).readText() }.orEmpty()
            if (code !in 200..299) throw SyncHttpException(code, text.ifBlank { "Sync request failed ($code)" })
            return if (text.isBlank()) JSONObject() else JSONObject(text)
        } finally {
            connection.disconnect()
        }
    }
}

private fun SyncChange.toJson() = JSONObject()
    .put("changeId", changeId).put("deviceId", deviceId)
    .put("entityType", entityType).put("entityId", entityId)
    .put("baseVersion", baseVersion).put("version", version)
    .put("operation", operation).put("payload", JSONObject(payloadJson))
    .put("createdAtEpochMillis", createdAtEpochMillis)

private fun JSONObject.toSyncChange() = SyncChange(
    changeId = getString("changeId"),
    deviceId = getString("deviceId"),
    entityType = getString("entityType"),
    entityId = getString("entityId"),
    baseVersion = getLong("baseVersion"),
    version = getLong("version"),
    operation = getString("operation"),
    payloadJson = optJSONObject("payload")?.toString() ?: "{}",
    createdAtEpochMillis = getLong("createdAtEpochMillis")
)
