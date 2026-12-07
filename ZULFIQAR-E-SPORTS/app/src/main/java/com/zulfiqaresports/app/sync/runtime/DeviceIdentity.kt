package com.zulfiqaresports.app.sync.runtime

import android.content.Context
import android.provider.Settings
import java.util.UUID

/** Stable installation identifier used for sync metadata; it is not an authentication secret. */
object DeviceIdentity {
    fun get(context: Context): String {
        val androidId = runCatching {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
        }.getOrNull()?.takeIf { it.isNotBlank() && it != "9774d56d682e549c" }
        if (androidId != null) return "android-$androidId"
        val prefs = context.getSharedPreferences("zfq_device_identity", Context.MODE_PRIVATE)
        val current = prefs.getString("device_id", null)
        if (!current.isNullOrBlank()) return current
        val created = "install-${UUID.randomUUID()}"
        prefs.edit().putString("device_id", created).commit()
        return created
    }
}
