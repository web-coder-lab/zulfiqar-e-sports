package com.zulfiqaresports.app.security.backup

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class EncryptedBackupCodecTest {
    @Test
    fun roundTripPreservesPayload() {
        val original = BackupPayload(
            schemaVersion = 5,
            appVersion = "1.0.0",
            entries = mapOf(
                "database/export.json" to "{\"players\":48}".toByteArray(),
                "attachments/logo.bin" to byteArrayOf(1, 2, 3, 4)
            )
        )
        val encrypted = EncryptedBackupCodec.encode(original, "a-strong-portable-passphrase".toCharArray())
        val decoded = EncryptedBackupCodec.decode(encrypted, "a-strong-portable-passphrase".toCharArray())
        assertEquals(5, decoded.schemaVersion)
        assertEquals("1.0.0", decoded.appVersion)
        assertArrayEquals(original.entries.getValue("database/export.json"), decoded.entries.getValue("database/export.json"))
        assertArrayEquals(original.entries.getValue("attachments/logo.bin"), decoded.entries.getValue("attachments/logo.bin"))
    }

    @Test
    fun wrongPassphraseIsRejected() {
        val encrypted = EncryptedBackupCodec.encode(
            BackupPayload(1, "1.0", mapOf("database/export.json" to byteArrayOf(9, 8, 7))),
            "correct-passphrase-123".toCharArray()
        )
        assertThrows(BackupFormatException::class.java) {
            EncryptedBackupCodec.decode(encrypted, "incorrect-passphrase-123".toCharArray())
        }
    }

    @Test
    fun corruptedCiphertextIsRejected() {
        val encrypted = EncryptedBackupCodec.encode(
            BackupPayload(1, "1.0", mapOf("database/export.json" to byteArrayOf(9, 8, 7))),
            "correct-passphrase-123".toCharArray()
        )
        encrypted[encrypted.lastIndex] = (encrypted.last().toInt() xor 1).toByte()
        assertThrows(BackupFormatException::class.java) {
            EncryptedBackupCodec.decode(encrypted, "correct-passphrase-123".toCharArray())
        }
    }
}
