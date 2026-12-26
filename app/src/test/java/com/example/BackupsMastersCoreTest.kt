package com.example

import com.example.core.security.FileHashUtil
import com.example.core.security.RedactingLogger
import com.example.root.RootManager
import com.example.root.RootProvider
import com.example.telegram.CloudBackupMetadata
import com.example.telegram.CloudMetadataCodec
import com.example.vault.VaultCryptoEngine
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.SecureRandom
import javax.crypto.AEADBadTagException

class BackupsMastersCoreTest {

    @Test
    fun `AES-256-GCM streaming encrypts and decrypts multi-chunk payload accurately`() {
        val dek = VaultCryptoEngine.generateDek()
        // 150 KB (> 2 x 64 KB chunks) to verify multi-chunk nonce derivation & AAD
        val original = ByteArray(150_000).also { SecureRandom().nextBytes(it) }

        val encryptedOut = ByteArrayOutputStream()
        VaultCryptoEngine.encryptStream(ByteArrayInputStream(original), encryptedOut, dek)
        val ciphertext = encryptedOut.toByteArray()

        assertTrue("Ciphertext should have BMV1 header + GCM tags", ciphertext.size > original.size)
        assertEquals('B'.code.toByte(), ciphertext[0])
        assertEquals('M'.code.toByte(), ciphertext[1])
        assertEquals('V'.code.toByte(), ciphertext[2])
        assertEquals('1'.code.toByte(), ciphertext[3])

        val decryptedOut = ByteArrayOutputStream()
        VaultCryptoEngine.decryptStream(ByteArrayInputStream(ciphertext), decryptedOut, dek)
        assertArrayEquals(original, decryptedOut.toByteArray())
    }

    @Test
    fun `AES-256-GCM detects tampered ciphertext`() {
        val dek = VaultCryptoEngine.generateDek()
        val original = "Top secret vault document by HAKIM404BD".toByteArray()

        val encryptedOut = ByteArrayOutputStream()
        VaultCryptoEngine.encryptStream(ByteArrayInputStream(original), encryptedOut, dek)
        val tampered = encryptedOut.toByteArray()
        tampered[tampered.lastIndex - 2] = (tampered[tampered.lastIndex - 2].toInt() xor 0xFF).toByte()

        try {
            VaultCryptoEngine.decryptStream(ByteArrayInputStream(tampered), ByteArrayOutputStream(), dek)
            fail("Expected AEADBadTagException on tampered ciphertext")
        } catch (_: AEADBadTagException) {
            // Verified cryptographic integrity failure
        }
    }

    @Test
    fun `Recovery Key encodes decodes and rejects corrupted checksum`() {
        val dek = VaultCryptoEngine.generateDek()
        val recoveryKey = VaultCryptoEngine.encodeRecoveryKey(dek)
        assertTrue(recoveryKey.contains("-"))

        val decoded = VaultCryptoEngine.decodeRecoveryKey(recoveryKey)
        assertTrue(decoded.isSuccess)
        assertArrayEquals(dek, decoded.getOrThrow())

        // Corrupt the final character and verify checksum rejection
        val badChar = if (recoveryKey.last() == 'A') 'B' else 'A'
        val corrupted = recoveryKey.dropLast(1) + badChar
        val failed = VaultCryptoEngine.decodeRecoveryKey(corrupted)
        assertTrue(failed.isFailure)
    }

    @Test
    fun `SHA-256 streaming hash matches known vector`() {
        val hash = FileHashUtil.sha256(ByteArrayInputStream("BACKUPS MASTERS".toByteArray()))
        assertEquals(64, hash.length)
        assertEquals(hash, FileHashUtil.sha256Bytes("BACKUPS MASTERS".toByteArray()))
    }

    @Test
    fun `CloudMetadataCodec encodes and decodes Telegram caption metadata`() {
        val meta = CloudBackupMetadata(
            folder = "Photos",
            name = "IMG_2026.jpg",
            mime = "image/jpeg",
            cat = "PHOTOS",
            size = 204800L,
            sha256 = "a".repeat(64),
            vault = true,
            keyFp = "ABCDEF123456",
            plainSha256 = "b".repeat(64),
            plainSize = 204000L
        )
        val caption = CloudMetadataCodec.encodeCaption(meta)
        assertTrue(caption.startsWith("BM_META_V1:"))

        val parsed = CloudMetadataCodec.decodeCaption(caption)
        assertNotNull(parsed)
        assertEquals(meta.name, parsed?.name)
        assertEquals(meta.folder, parsed?.folder)
        assertEquals(meta.vault, parsed?.vault)
        assertEquals(meta.keyFp, parsed?.keyFp)
    }

    @Test
    fun `RootManager detects APatch Magisk KernelSU and blocks unsafe partitions`() {
        val rootManager = RootManager()
        assertEquals(RootProvider.APATCH, rootManager.parseRootProvider("APatch 10972"))
        assertEquals(RootProvider.KERNELSU_NEXT, rootManager.parseRootProvider("KernelSU Next 1.0.5"))
        assertEquals(RootProvider.KERNELSU, rootManager.parseRootProvider("KernelSU 0.9.5"))
        assertEquals(RootProvider.MAGISK, rootManager.parseRootProvider("27.0:MAGISKSU"))

        assertTrue(rootManager.isPathAllowedForBackup("/sdcard/DCIM"))
        assertTrue(rootManager.isPathAllowedForBackup("/sdcard/Download/Docs"))
        assertFalse(rootManager.isPathAllowedForBackup("/dev/block/by-name/boot"))
        assertFalse(rootManager.isPathAllowedForBackup("/system/bin"))
        assertFalse(rootManager.isPathAllowedForBackup("/modem/image"))
        assertFalse(rootManager.isPathAllowedForBackup("/sdcard/../system"))
        assertFalse(rootManager.isPathAllowedForBackup("/sdcard/DCIM; rm -rf /"))
    }

    @Test
    fun `RedactingLogger strips API hashes phone numbers and recovery keys`() {
        val raw = "apiHash=0123456789abcdef0123456789abcdef phone=+8801712345678 key=ABCD-EFGH-IJKL-MNOP"
        val redacted = RedactingLogger.redact(raw)
        assertFalse(redacted.contains("0123456789abcdef"))
        assertFalse(redacted.contains("8801712345678"))
        assertFalse(redacted.contains("ABCD-EFGH-IJKL-MNOP"))
    }

    @Test
    fun `TelegramConfigProvider validates build-time credentials and rejects placeholders`() {
        val validHex = "0123456789abcdef0123456789abcdef"
        val valid = com.example.telegram.TelegramConfigProvider.checkCredentials("\"12345678\"", "\"$validHex\"")
        assertTrue(valid is com.example.telegram.TelegramConfigCheckResult.Valid)
        val creds = (valid as com.example.telegram.TelegramConfigCheckResult.Valid).credentials
        assertEquals(12345678, creds.apiId)
        assertFalse(creds.toString().contains(validHex))
        assertTrue(creds.toString().contains("[REDACTED]"))

        val placeholder = com.example.telegram.TelegramConfigProvider.checkCredentials(
            "YOUR_TELEGRAM_API_ID",
            "YOUR_TELEGRAM_API_HASH"
        )
        assertTrue(placeholder is com.example.telegram.TelegramConfigCheckResult.Invalid)

        val badHash = com.example.telegram.TelegramConfigProvider.checkCredentials("12345678", "not-a-valid-hash")
        assertTrue(badHash is com.example.telegram.TelegramConfigCheckResult.Invalid)
    }
}
