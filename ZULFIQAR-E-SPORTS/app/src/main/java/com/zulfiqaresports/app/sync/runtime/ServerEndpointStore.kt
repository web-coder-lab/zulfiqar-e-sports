package com.zulfiqaresports.app.sync.runtime

import android.content.Context
import java.net.URI

class ServerEndpointStore(context: Context) {
    private val preferences = context.getSharedPreferences("zfq_server_config", Context.MODE_PRIVATE)

    fun get(): String = preferences.getString(KEY_BASE_URL, DEFAULT_LOCAL).orEmpty().ifBlank { DEFAULT_LOCAL }

    fun save(raw: String): String {
        val normalized = raw.trim().trimEnd('/')
        val uri = runCatching { URI(normalized) }.getOrElse { throw IllegalArgumentException("Server URL is invalid") }
        val https = uri.scheme.equals("https", ignoreCase = true)
        val localHttp = uri.scheme.equals("http", ignoreCase = true) &&
            (uri.host == "127.0.0.1" || uri.host.equals("localhost", ignoreCase = true))
        require(https || localHttp) {
            "Remote server HTTPS hona chahiye. HTTP sirf Termux local ke liye: http://127.0.0.1:8080"
        }
        require(!uri.host.isNullOrBlank()) { "Server host missing hai" }
        require(uri.userInfo == null && uri.query == null && uri.fragment == null) {
            "Server URL cannot contain credentials, query parameters or a fragment"
        }
        check(preferences.edit().putString(KEY_BASE_URL, normalized).commit()) { "Server URL could not be saved" }
        return normalized
    }

    private companion object {
        const val KEY_BASE_URL = "base_url"
        const val DEFAULT_LOCAL = "http://127.0.0.1:8080"
    }
}
