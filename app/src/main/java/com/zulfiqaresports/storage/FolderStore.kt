package com.zulfiqaresports.storage

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.google.gson.GsonBuilder
import com.zulfiqaresports.data.ExportBundle
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class FolderStore(private val context: Context) {
    private val gson = GsonBuilder().setPrettyPrinting().create()

    fun saveTreeUri(uri: Uri) {
        context.getSharedPreferences("zfq", Context.MODE_PRIVATE)
            .edit().putString("tree", uri.toString()).apply()
        context.contentResolver.takePersistableUriPermission(
            uri,
            android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        )
    }

    fun tree(): DocumentFile? {
        val raw = context.getSharedPreferences("zfq", Context.MODE_PRIVATE).getString("tree", null) ?: return null
        return DocumentFile.fromTreeUri(context, Uri.parse(raw))
    }

    fun ensureLayout(): String {
        val root = tree() ?: return "Folder abhi select nahi hua."
        listOf("database", "players", "tournaments", "results", "leaderboard", "accounting", "logs", "images", "backups", "firebase", "exports", "app")
            .forEach { name -> if (root.findFile(name) == null) root.createDirectory(name) }
        return "Folder ready: ${root.name}"
    }

    fun writeJson(folder: String, file: String, data: Any): String {
        val root = tree() ?: return "Pehle database folder select karein."
        val dir = root.findFile(folder) ?: root.createDirectory(folder) ?: return "Folder nahi bana."
        val existing = dir.findFile(file)
        existing?.delete()
        val created = dir.createFile("application/json", file) ?: return "File nahi bani."
        context.contentResolver.openOutputStream(created.uri)?.use { it.write(gson.toJson(data).toByteArray()) }
        return created.name ?: file
    }

    fun backupDatabase(bundle: ExportBundle): String {
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(Date())
        val name = "zfq-backup-$stamp.json"
        val root = tree() ?: return "Folder select nahi hua. Backup private storage mein save hoga."
        val backups = root.findFile("backups") ?: root.createDirectory("backups")
        val auto = backups?.findFile("automatic") ?: backups?.createDirectory("automatic")
        val created = auto?.createFile("application/json", name) ?: return "Backup file nahi bani."
        val payload = mapOf("schema" to 1, "createdAt" to System.currentTimeMillis(), "bundle" to bundle)
        context.contentResolver.openOutputStream(created.uri)?.use { it.write(gson.toJson(payload).toByteArray()) }
        return "Backup saved: $name"
    }

    fun savePoster(bitmap: Bitmap, name: String): Uri {
        val cache = File(context.cacheDir, "posters").apply { mkdirs() }
        val file = File(cache, "$name.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val root = tree()
        val images = root?.findFile("images") ?: root?.createDirectory("images")
        val posters = images?.findFile("result_posters") ?: images?.createDirectory("result_posters")
        posters?.createFile("image/png", "$name.png")?.let { doc ->
            context.contentResolver.openOutputStream(doc.uri)?.use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        return androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }
}
