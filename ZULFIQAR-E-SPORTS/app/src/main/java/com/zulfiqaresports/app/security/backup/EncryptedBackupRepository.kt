package com.zulfiqaresports.app.security.backup

import android.content.ContentResolver
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** SAF-agnostic repository; the host app chooses the source/destination via CreateDocument/OpenDocument. */
class EncryptedBackupRepository(
    private val contentResolver: ContentResolver,
    private val snapshotSource: BackupSnapshotSource,
    private val restoreTarget: BackupRestoreTarget
) {
    suspend fun writeBackup(destination: Uri, passphrase: CharArray): BackupSummary = withContext(Dispatchers.IO) {
        try {
            val snapshot = snapshotSource.createSnapshot()
            val encoded = EncryptedBackupCodec.encode(snapshot, passphrase)
            val output = contentResolver.openOutputStream(destination, "w")
                ?: error("Could not open backup destination")
            output.use { it.write(encoded); it.flush() }
            return BackupSummary(
                fileCount = snapshot.entries.size,
                totalBytes = snapshot.entries.values.sumOf { it.size.toLong() },
                schemaVersion = snapshot.schemaVersion,
                appVersion = snapshot.appVersion
            )
        } finally {
            passphrase.fill('\u0000')
        }
    }

    /** Decrypts and validates without changing current application data. Show its summary before restore. */
    suspend fun inspectBackup(source: Uri, passphrase: CharArray): DecodedBackup = withContext(Dispatchers.IO) {
        try {
            val encoded = readBounded(source)
            val decoded = EncryptedBackupCodec.decode(encoded, passphrase)
            restoreTarget.validate(decoded)
            return decoded
        } finally {
            passphrase.fill('\u0000')
        }
    }

    /** Requires explicit confirmation. The Room restore target applies the replacement in one transaction. */
    suspend fun applyRestore(backup: DecodedBackup, confirmed: Boolean) = withContext(Dispatchers.IO) {
        require(confirmed) { "Restore requires explicit confirmation" }
        restoreTarget.validate(backup)
        restoreTarget.restore(backup)
    }

    private fun readBounded(source: Uri): ByteArray {
        val input = contentResolver.openInputStream(source) ?: error("Could not open backup file")
        return input.use { stream ->
            val output = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            var total = 0
            while (true) {
                val count = stream.read(buffer)
                if (count < 0) break
                total += count
                require(total <= 128 * 1024 * 1024 + 1024) { "Backup file exceeds the size limit" }
                output.write(buffer, 0, count)
            }
            output.toByteArray()
        }
    }
}
