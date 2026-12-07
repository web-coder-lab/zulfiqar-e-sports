package com.zulfiqaresports.app.security.backup

import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Portable password-encrypted backup. The passphrase is required after reinstall/device change. */
object EncryptedBackupCodec {
    private val random = SecureRandom()
    private val allowedRootPrefixes = listOf("database/", "attachments/", "reports/")
    private const val MAGIC = "ZFSB"
    private const val FORMAT_VERSION: Byte = 1
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val KEY_BITS = 256
    private const val GCM_TAG_BITS = 128
    private const val PBKDF2_ITERATIONS = 310_000
    private const val MAX_ARCHIVE_BYTES = 128 * 1024 * 1024
    private const val MAX_SINGLE_ENTRY_BYTES = 64 * 1024 * 1024
    private const val MAX_ENTRY_COUNT = 2048
    private const val MANIFEST_NAME = "manifest.json"

    fun encode(payload: BackupPayload, passphrase: CharArray): ByteArray = try {
        encodeInternal(payload, passphrase)
    } finally {
        passphrase.fill('\u0000')
    }

    private fun encodeInternal(payload: BackupPayload, passphrase: CharArray): ByteArray {
        validatePassphrase(passphrase)
        require(payload.schemaVersion > 0) { "Invalid database schema version" }
        require(payload.appVersion.isNotBlank()) { "App version is required" }
        require(payload.entries.isNotEmpty()) { "Backup has no data entries" }
        val entries = payload.entries.toSortedMap()
        require(entries.size <= MAX_ENTRY_COUNT) { "Backup contains too many files" }
        validateEntryNames(entries.keys)
        val total = entries.values.sumOf { it.size.toLong() }
        require(total <= MAX_ARCHIVE_BYTES) { "Backup is larger than the supported limit" }
        entries.values.forEach { require(it.size <= MAX_SINGLE_ENTRY_BYTES) { "Backup entry is too large" } }

        val exportedAt = utcNow()
        val files = JSONArray()
        entries.forEach { (name, bytes) ->
            files.put(JSONObject().put("name", name).put("size", bytes.size).put("sha256", sha256(bytes)))
        }
        val manifest = JSONObject()
            .put("format", "zulfiqar-backup")
            .put("formatVersion", FORMAT_VERSION.toInt())
            .put("schemaVersion", payload.schemaVersion)
            .put("appVersion", payload.appVersion)
            .put("exportedAtUtc", exportedAt)
            .put("files", files)

        val zipBytes = zip(entries + (MANIFEST_NAME to manifest.toString().toByteArray(Charsets.UTF_8)))
        require(zipBytes.size <= MAX_ARCHIVE_BYTES) { "Compressed backup is too large" }

        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val iv = ByteArray(IV_BYTES).also(random::nextBytes)
        val key = deriveKey(passphrase, salt)
        return try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.updateAAD(MAGIC.toByteArray(Charsets.US_ASCII) + byteArrayOf(FORMAT_VERSION))
            val encrypted = cipher.doFinal(zipBytes)
            ByteArrayOutputStream().apply {
                write(MAGIC.toByteArray(Charsets.US_ASCII))
                write(byteArrayOf(FORMAT_VERSION))
                write(salt)
                write(iv)
                write(encrypted)
            }.toByteArray()
        } finally {
            key.encoded?.fill(0)
        }
    }

    fun decode(fileBytes: ByteArray, passphrase: CharArray): DecodedBackup = try {
        decodeInternal(fileBytes, passphrase)
    } finally {
        passphrase.fill('\u0000')
    }

    private fun decodeInternal(fileBytes: ByteArray, passphrase: CharArray): DecodedBackup {
        validatePassphrase(passphrase)
        if (fileBytes.size < 4 + 1 + SALT_BYTES + IV_BYTES + 16 || fileBytes.size > MAX_ARCHIVE_BYTES + 1024) {
            throw BackupFormatException("Backup file size is invalid")
        }
        val magic = fileBytes.copyOfRange(0, 4).toString(Charsets.US_ASCII)
        if (magic != MAGIC) throw BackupFormatException("This is not a ZULFIQAR backup")
        if (fileBytes[4] != FORMAT_VERSION) throw BackupFormatException("Unsupported backup format version")
        val saltStart = 5
        val ivStart = saltStart + SALT_BYTES
        val encryptedStart = ivStart + IV_BYTES
        val salt = fileBytes.copyOfRange(saltStart, ivStart)
        val iv = fileBytes.copyOfRange(ivStart, encryptedStart)
        val encrypted = fileBytes.copyOfRange(encryptedStart, fileBytes.size)
        val key = deriveKey(passphrase, salt)
        val zipBytes = try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.updateAAD(MAGIC.toByteArray(Charsets.US_ASCII) + byteArrayOf(FORMAT_VERSION))
            cipher.doFinal(encrypted)
        } catch (error: AEADBadTagException) {
            throw BackupFormatException("Wrong passphrase or the backup file was modified", error)
        } catch (error: Exception) {
            throw BackupFormatException("Could not decrypt the backup", error)
        } finally {
            key.encoded?.fill(0)
        }
        if (zipBytes.size > MAX_ARCHIVE_BYTES) throw BackupFormatException("Decrypted backup exceeds size limit")
        return unpackAndValidate(zipBytes)
    }

    private fun unpackAndValidate(zipBytes: ByteArray): DecodedBackup {
        val entries = linkedMapOf<String, ByteArray>()
        var total = 0L
        try {
            ZipInputStream(ByteArrayInputStream(zipBytes)).use { input ->
                while (true) {
                    val entry = input.nextEntry ?: break
                    if (entry.isDirectory) throw BackupFormatException("Directory entries are not supported")
                    validateEntryName(entry.name, allowManifest = true)
                    if (entries.size >= MAX_ENTRY_COUNT + 1) throw BackupFormatException("Backup contains too many files")
                    if (entries.containsKey(entry.name)) throw BackupFormatException("Duplicate archive entry")
                    val output = ByteArrayOutputStream()
                    val buffer = ByteArray(8192)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        total += count
                        if (total > MAX_ARCHIVE_BYTES || output.size().toLong() + count > MAX_SINGLE_ENTRY_BYTES) {
                            throw BackupFormatException("Backup contains an oversized entry")
                        }
                        output.write(buffer, 0, count)
                    }
                    entries[entry.name] = output.toByteArray()
                    input.closeEntry()
                }
            }
        } catch (error: BackupFormatException) {
            throw error
        } catch (error: Exception) {
            throw BackupFormatException("Backup archive is corrupt", error)
        }
        val manifestBytes = entries.remove(MANIFEST_NAME) ?: throw BackupFormatException("Backup manifest is missing")
        val manifest = try { JSONObject(String(manifestBytes, Charsets.UTF_8)) }
        catch (error: Exception) { throw BackupFormatException("Backup manifest is invalid", error) }
        if (manifest.optString("format") != "zulfiqar-backup" || manifest.optInt("formatVersion") != FORMAT_VERSION.toInt()) {
            throw BackupFormatException("Backup manifest format is unsupported")
        }
        val files = manifest.optJSONArray("files") ?: throw BackupFormatException("Backup manifest has no file list")
        if (files.length() != entries.size) throw BackupFormatException("Backup file list does not match its contents")
        val listedNames = mutableSetOf<String>()
        for (index in 0 until files.length()) {
            val file = files.getJSONObject(index)
            val name = file.getString("name")
            if (!listedNames.add(name)) throw BackupFormatException("Backup manifest contains duplicate file names")
            val bytes = entries[name] ?: throw BackupFormatException("Backup is missing a listed file")
            if (file.getLong("size") != bytes.size.toLong() || file.getString("sha256") != sha256(bytes)) {
                throw BackupFormatException("Backup integrity check failed")
            }
        }
        if (listedNames != entries.keys) throw BackupFormatException("Backup manifest omits an archive entry")
        val schemaVersion = manifest.getInt("schemaVersion")
        val appVersion = manifest.getString("appVersion")
        val exportedAtUtc = manifest.getString("exportedAtUtc")
        if (schemaVersion <= 0 || appVersion.isBlank() || exportedAtUtc.isBlank()) {
            throw BackupFormatException("Backup manifest metadata is invalid")
        }
        return DecodedBackup(
            schemaVersion = schemaVersion,
            appVersion = appVersion,
            exportedAtUtc = exportedAtUtc,
            entries = entries
        )
    }

    private fun zip(entries: Map<String, ByteArray>): ByteArray = ByteArrayOutputStream().use { output ->
        ZipOutputStream(output).use { zip ->
            entries.forEach { (name, bytes) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(bytes)
                zip.closeEntry()
            }
        }
        output.toByteArray()
    }

    private fun validateEntryNames(names: Set<String>) = names.forEach { validateEntryName(it) }

    private fun validateEntryName(name: String, allowManifest: Boolean = false) {
        if (name.isBlank() || name.startsWith("/") || name.contains('\\') || name.split('/').any { it == ".." || it == "." }) {
            throw BackupFormatException("Unsafe backup entry path")
        }
        if (allowManifest && name == MANIFEST_NAME) return
        if (allowedRootPrefixes.none { prefix -> name.startsWith(prefix) }) throw BackupFormatException("Unsupported backup entry path")
    }

    private fun deriveKey(passphrase: CharArray, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(passphrase, salt, PBKDF2_ITERATIONS, KEY_BITS)
        return try {
            val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            SecretKeySpec(bytes, "AES").also { bytes.fill(0) }
        } finally {
            spec.clearPassword()
            passphrase.fill('\u0000')
        }
    }

    private fun validatePassphrase(passphrase: CharArray) {
        if (passphrase.size < 12) {
            passphrase.fill('\u0000')
            throw IllegalArgumentException("Backup passphrase must contain at least 12 characters")
        }
    }

    private fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256")
        .digest(bytes).joinToString("") { "%02x".format(it) }

    private fun utcNow(): String = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        .apply { timeZone = TimeZone.getTimeZone("UTC") }.format(Date())
}
