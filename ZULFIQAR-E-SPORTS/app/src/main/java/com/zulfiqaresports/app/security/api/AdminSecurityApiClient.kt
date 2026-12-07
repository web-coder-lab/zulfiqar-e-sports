package com.zulfiqaresports.app.security.api

import com.zulfiqaresports.app.security.access.AdminRole
import com.zulfiqaresports.app.security.crypto.AndroidKeystoreSecretStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class SecurityApiException(val statusCode: Int, message: String) : Exception(message)

data class AdminSession(
    val adminId: String,
    val username: String,
    val role: AdminRole,
    val expiresAtEpochSeconds: Long
)

data class AdminAccount(
    val adminId: String,
    val username: String,
    val role: AdminRole,
    val active: Boolean,
    val createdAtEpochSeconds: Long
)

data class AuditEvent(
    val eventId: String,
    val actorUsername: String,
    val actorRole: String,
    val eventType: String,
    val targetId: String?,
    val createdAtEpochSeconds: Long
)

/** Uses the Phase 8 role-based endpoints. Access tokens are stored only through Android Keystore encryption. */
class AdminSecurityApiClient(
    private val baseUrl: String,
    private val secretStore: AndroidKeystoreSecretStore
) {
    init {
        val local = baseUrl.startsWith("http://127.0.0.1") || baseUrl.startsWith("http://localhost")
        require(baseUrl.startsWith("https://") || local) {
            "Admin authentication requires HTTPS, except the Termux local server (http://127.0.0.1:8080)"
        }
    }

    suspend fun bootstrapOwner(setupToken: CharArray, username: String, password: CharArray): JSONObject = withContext(Dispatchers.IO) {
        try {
            require(username.trim().length in 3..40) { "Username 3–40 characters ka hona chahiye." }
            require(password.size >= 12) { "Owner password kam az kam 12 characters ka hona chahiye." }
            require(setupToken.isNotEmpty()) { "One-time setup token required hai." }
            request(
                method = "POST",
                path = "/v1/security/bootstrap",
                body = JSONObject().put("username", username.trim()).put("password", String(password)),
                authenticated = false,
                extraHeaders = mapOf("X-Setup-Token" to String(setupToken))
            )
        } finally {
            setupToken.fill('\u0000')
            password.fill('\u0000')
        }
    }

    suspend fun login(username: String, password: CharArray): AdminSession = withContext(Dispatchers.IO) {
        try {
            val body = JSONObject().put("username", username).put("password", String(password))
            val response = request("POST", "/v1/security/login", body, authenticated = false)
            val admin = response.getJSONObject("admin")
            val role = AdminRole.fromWire(admin.getString("role")) ?: error("Server returned an unknown admin role")
            val token = response.getString("accessToken")
            secretStore.put(TOKEN_KEY, token)
            AdminSession(
                adminId = admin.getString("adminId"),
                username = admin.getString("username"),
                role = role,
                expiresAtEpochSeconds = response.getLong("expiresAtEpochSeconds")
            )
        } finally {
            password.fill('\u0000')
        }
    }

    suspend fun currentAdmin(): AdminSession = withContext(Dispatchers.IO) {
        val response = request("GET", "/v1/security/me", null)
        AdminSession(
            adminId = response.getString("adminId"),
            username = response.getString("username"),
            role = AdminRole.fromWire(response.getString("role")) ?: error("Unknown admin role"),
            expiresAtEpochSeconds = 0L
        )
    }

    suspend fun changeOwnPassword(currentPassword: CharArray, newPassword: CharArray) = withContext(Dispatchers.IO) {
        try {
            val response = request("POST", "/v1/security/me/password", JSONObject()
                .put("currentPassword", String(currentPassword))
                .put("newPassword", String(newPassword)))
            if (response.optBoolean("passwordChanged")) {
                // The server revokes the current session after a successful change.
                secretStore.remove(TOKEN_KEY)
            }
        } finally {
            currentPassword.fill('\u0000')
            newPassword.fill('\u0000')
        }
    }

    suspend fun listAdmins(): List<AdminAccount> = withContext(Dispatchers.IO) {
        val array = request("GET", "/v1/security/admins", null).optJSONArray("admins") ?: JSONArray()
        buildList {
            for (index in 0 until array.length()) {
                val item = array.getJSONObject(index)
                add(AdminAccount(
                    adminId = item.getString("admin_id"),
                    username = item.getString("username"),
                    role = AdminRole.fromWire(item.getString("role")) ?: AdminRole.READ_ONLY,
                    active = item.optInt("active", 0) == 1,
                    createdAtEpochSeconds = item.optLong("created_at")
                ))
            }
        }
    }

    suspend fun createAdmin(username: String, password: CharArray, role: AdminRole): JSONObject = withContext(Dispatchers.IO) {
        require(role != AdminRole.OWNER) { "A second owner cannot be created here" }
        try {
            request("POST", "/v1/security/admins", JSONObject()
                .put("username", username)
                .put("password", String(password))
                .put("role", role.toWire()), authenticated = true)
        } finally {
            password.fill('\u0000')
        }
    }

    suspend fun updateAdmin(adminId: String, role: AdminRole? = null, active: Boolean? = null): JSONObject = withContext(Dispatchers.IO) {
        require(role != AdminRole.OWNER) { "Owner role cannot be assigned from this screen" }
        val body = JSONObject()
        role?.let { body.put("role", it.toWire()) }
        active?.let { body.put("active", it) }
        request("PATCH", "/v1/security/admins/${encodePath(adminId)}", body)
    }

    suspend fun resetAdminPassword(adminId: String, password: CharArray): JSONObject = withContext(Dispatchers.IO) {
        try {
            request("POST", "/v1/security/admins/${encodePath(adminId)}/reset-password",
                JSONObject().put("password", String(password)))
        } finally {
            password.fill('\u0000')
        }
    }

    suspend fun auditEvents(limit: Int = 100): List<AuditEvent> = withContext(Dispatchers.IO) {
        val array = request("GET", "/v1/security/audit?limit=${limit.coerceIn(1, 500)}", null)
            .optJSONArray("events") ?: JSONArray()
        buildList {
            for (index in 0 until array.length()) {
                val item = array.getJSONObject(index)
                add(AuditEvent(
                    eventId = item.getString("event_id"),
                    actorUsername = item.getString("actor_username"),
                    actorRole = item.getString("actor_role"),
                    eventType = item.getString("event_type"),
                    targetId = item.optString("target_id").takeIf { it.isNotBlank() && it != "null" },
                    createdAtEpochSeconds = item.optLong("created_at")
                ))
            }
        }
    }

    suspend fun logout() = withContext(Dispatchers.IO) {
        try { request("POST", "/v1/security/logout", JSONObject()) }
        finally { secretStore.remove(TOKEN_KEY) }
    }

    private fun encodePath(value: String): String = URLEncoder.encode(value, "UTF-8")

    private fun request(
        method: String,
        path: String,
        body: JSONObject?,
        authenticated: Boolean = true,
        extraHeaders: Map<String, String> = emptyMap()
    ): JSONObject {
        val connection = (URL(baseUrl.trimEnd('/') + path).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15_000
            readTimeout = 25_000
            setRequestProperty("Accept", "application/json")
            extraHeaders.forEach { (name, value) -> setRequestProperty(name, value) }
            if (authenticated) {
                val token = secretStore.get(TOKEN_KEY) ?: throw SecurityApiException(401, "Please sign in again")
                setRequestProperty("Authorization", "Bearer $token")
            }
            if (body != null) {
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
            }
        }
        try {
            if (body != null) connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val text = stream?.use { input -> BufferedReader(InputStreamReader(input, Charsets.UTF_8)).readText() }.orEmpty()
            if (status !in 200..299) {
                if (status == 401) secretStore.remove(TOKEN_KEY)
                val message = try { JSONObject(text).optString("detail") } catch (_: Exception) { "Admin request failed" }
                throw SecurityApiException(status, message.ifBlank { "Admin request failed ($status)" })
            }
            return if (text.isBlank()) JSONObject() else JSONObject(text)
        } finally {
            connection.disconnect()
        }
    }

    private fun AdminRole.toWire(): String = when (this) {
        AdminRole.OWNER -> "owner"
        AdminRole.ADMINISTRATOR -> "administrator"
        AdminRole.RESULTS_EDITOR -> "results_editor"
        AdminRole.READ_ONLY -> "read_only"
    }

    private companion object { const val TOKEN_KEY = "admin_access_token" }
}
