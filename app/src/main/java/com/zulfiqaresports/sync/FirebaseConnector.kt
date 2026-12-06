package com.zulfiqaresports.sync

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import com.zulfiqaresports.data.ZfqRepository
import kotlinx.coroutines.tasks.await

class FirebaseConnector(private val context: Context, private val repo: ZfqRepository) {
    fun configured(): Boolean = runCatching { FirebaseApp.getApps(context).isNotEmpty() || FirebaseApp.getInstance() != null }.getOrDefault(false)

    suspend fun status(): String {
        val connected = repo.setting("firebase_connected") == "true"
        return if (!configured()) {
            "Firebase abhi connected nahi. App local database par poori tarah chal rahi hai."
        } else if (connected) {
            "Firebase connected. Pending changes internet aane par sync hongi."
        } else "Firebase file maujood hai, lekin connect confirm nahi hua."
    }

    suspend fun connect(projectId: String, adminEmail: String): String {
        if (!configured()) {
            return "google-services.json add karein, phir app dubara build karein. Local data safe hai."
        }
        if (projectId.isBlank()) return "Project ID likhein."
        repo.putSetting("firebase_project", projectId.trim())
        repo.putSetting("firebase_admin", adminEmail.trim())
        repo.putSetting("firebase_connected", "true")
        return "Connection save ho gayi. Sync ab pending records upload karegi."
    }

    suspend fun syncNow(): String {
        if (repo.setting("firebase_connected") != "true" || !configured()) {
            return "Internet connection nahi hai ya Firebase connected nahi. Aapka data mobile mein safe hai."
        }
        val db = FirebaseFirestore.getInstance()
        val org = repo.setting("firebase_project") ?: "local"
        var ok = 0
        var failed = 0
        repo.pendingItems().forEach { item ->
            runCatching {
                db.collection("organizations").document(org)
                    .collection(item.collection).document(item.recordId)
                    .set(mapOf("payload" to item.payloadJson, "updatedAt" to item.createdAt))
                    .await()
                repo.markSynced(item.id)
                ok++
            }.onFailure {
                repo.markFailed(item.id, it.message ?: "sync failed")
                failed++
            }
        }
        repo.putSetting("last_sync", System.currentTimeMillis().toString())
        return "Sync complete. Upload $ok, failed $failed."
    }
}
