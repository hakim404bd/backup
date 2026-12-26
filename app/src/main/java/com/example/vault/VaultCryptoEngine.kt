package com.example.vault

import android.util.Base64
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Cryptographic engine for Backups Masters Private Vault.
 * - Streaming chunked AES-256-GCM (never loads large files into RAM)
 * - Authenticated per-chunk nonces & AAD (prevents tampering, reordering, and truncation)
 * - PBKDF2-HMAC-SHA256 salted PIN hashing (120,000 iterations)
 * - Checksummed Base32 Recovery Key encoding & verification for 256-bit DEK
 */
object VaultCryptoEngine {
    private val MAGIC = byteArrayOf('B'.code.toByte(), 'M'.code.toByte(), 'V'.code.toByte(), '1'.code.toByte())
    private const val FORMAT_VERSION: Byte = 1
    private const val CHUNK_SIZE = 64 * 1024 // 64 KB chunks
    private const val GCM_NONCE_LEN = 12
    private const val GCM_TAG_BITS = 128
    private const val DEK_BYTES = 32 // 256-bit AES key
    private const val PBKDF2_ITERATIONS = 120_000
    private const val PBKDF2_KEY_BITS = 256
    private const val BASE32_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"

    private val secureRandom = SecureRandom()

    fun generateDek(): ByteArray = ByteArray(DEK_BYTES).also { secureRandom.nextBytes(it) }

    fun keyFingerprint(dek: ByteArray): String {
        val md = MessageDigest.getInstance("SHA-256")
        md.update("BM_VAULT_FP_V1:".toByteArray(Charsets.UTF_8))
        md.update(dek)
        return md.digest().take(6).joinToString("") { "%02X".format(it) }
    }

    fun hashPin(pin: CharArray, existingSalt: ByteArray? = null): Pair<String, String> {
        val salt = existingSalt ?: ByteArray(16).also { secureRandom.nextBytes(it) }
        val spec = PBEKeySpec(pin, salt, PBKDF2_ITERATIONS, PBKDF2_KEY_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            val derived = factory.generateSecret(spec).encoded
            val saltB64 = Base64.encodeToString(salt, Base64.NO_WRAP)
            val hashB64 = Base64.encodeToString(derived, Base64.NO_WRAP)
            derived.fill(0)
            saltB64 to hashB64
        } finally {
            spec.clearPassword()
        }
    }

    fun verifyPin(pin: CharArray, saltBase64: String, expectedHashBase64: String): Boolean {
        val salt = runCatching { Base64.decode(saltBase64, Base64.NO_WRAP) }.getOrNull() ?: return false
        val expected = runCatching { Base64.decode(expectedHashBase64, Base64.NO_WRAP) }.getOrNull() ?: return false
        val spec = PBEKeySpec(pin, salt, PBKDF2_ITERATIONS, PBKDF2_KEY_BITS)
        return try {
            val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            val actual = factory.generateSecret(spec).encoded
            val matches = MessageDigest.isEqual(actual, expected)
            actual.fill(0)
            matches
        } finally {
            spec.clearPassword()
        }
    }

    /**
     * Formats 256-bit DEK + 24-bit SHA-256 checksum (35 bytes = 280 bits = exact 56 Base32 chars)
     * as 14 four-character groups (XXXX-XXXX-...) with zero unused padding bits.
     */
    fun encodeRecoveryKey(dek: ByteArray): String {
        require(dek.size == DEK_BYTES) { "DEK must be 32 bytes" }
        val checksum = MessageDigest.getInstance("SHA-256").digest(dek)
        val payload = ByteArray(DEK_BYTES + 3)
        System.arraycopy(dek, 0, payload, 0, DEK_BYTES)
        payload[DEK_BYTES] = checksum[0]
        payload[DEK_BYTES + 1] = checksum[1]
        payload[DEK_BYTES + 2] = checksum[2]

        val encoded = base32Encode(payload)
        payload.fill(0)
        return encoded.chunked(4).joinToString("-")
    }

    /**
     * Validates 24-bit checksum and decodes a Recovery Key back into the 256-bit DEK.
     */
    fun decodeRecoveryKey(formatted: String): Result<ByteArray> {
        val cleaned = formatted.uppercase().replace(Regex("[^A-Z2-7]"), "")
        if (cleaned.length != 56) {
            return Result.failure(IllegalArgumentException("Recovery Key must be 56 characters (14 groups of 4)."))
        }
        val payload = runCatching { base32Decode(cleaned) }.getOrElse {
            return Result.failure(IllegalArgumentException("Recovery Key contains invalid characters."))
        }
        if (payload.size < DEK_BYTES + 3) {
            payload.fill(0)
            return Result.failure(IllegalArgumentException("Recovery Key length is invalid."))
        }
        val dek = payload.copyOfRange(0, DEK_BYTES)
        val expectedChecksum = MessageDigest.getInstance("SHA-256").digest(dek)
        val checksumValid = payload[DEK_BYTES] == expectedChecksum[0] &&
            payload[DEK_BYTES + 1] == expectedChecksum[1] &&
            payload[DEK_BYTES + 2] == expectedChecksum[2]
        payload.fill(0)

        if (!checksumValid) {
            dek.fill(0)
            return Result.failure(IllegalArgumentException("Recovery Key checksum mismatch. Check for typos."))
        }
        return Result.success(dek)
    }

    fun encryptFile(inputFile: File, outputFile: File, dek: ByteArray) {
        BufferedInputStream(inputFile.inputStream(), CHUNK_SIZE).use { input ->
            BufferedOutputStream(outputFile.outputStream(), CHUNK_SIZE).use { output ->
                encryptStream(input, output, dek)
            }
        }
    }

    fun decryptFile(inputFile: File, outputFile: File, dek: ByteArray) {
        BufferedInputStream(inputFile.inputStream(), CHUNK_SIZE).use { input ->
            BufferedOutputStream(outputFile.outputStream(), CHUNK_SIZE).use { output ->
                decryptStream(input, output, dek)
            }
        }
    }

    fun encryptStream(input: InputStream, output: OutputStream, dek: ByteArray) {
        require(dek.size == DEK_BYTES) { "AES-256 requires a 32-byte key" }
        val keySpec = SecretKeySpec(dek, "AES")
        val baseNonce = ByteArray(GCM_NONCE_LEN).also { secureRandom.nextBytes(it) }

        val dataOut = DataOutputStream(output)
        dataOut.write(MAGIC)
        dataOut.writeByte(FORMAT_VERSION.toInt())
        dataOut.writeInt(CHUNK_SIZE)
        dataOut.write(baseNonce)

        val readBuf = ByteArray(CHUNK_SIZE)
        var chunkIndex = 0L

        var currentLen = readFullyChunk(input, readBuf)
        var currentChunk = readBuf.copyOf(currentLen.coerceAtLeast(0))

        while (true) {
            val nextLen = readFullyChunk(input, readBuf)
            val isFinal = nextLen <= 0

            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            val chunkNonce = deriveChunkNonce(baseNonce, chunkIndex)
            cipher.init(Cipher.ENCRYPT_MODE, keySpec, GCMParameterSpec(GCM_TAG_BITS, chunkNonce))
            cipher.updateAAD(buildChunkAad(chunkIndex, isFinal))

            val encrypted = cipher.doFinal(currentChunk)
            dataOut.writeByte(if (isFinal) 1 else 0)
            dataOut.writeInt(encrypted.size)
            dataOut.write(encrypted)

            chunkIndex++
            if (isFinal) break
            currentChunk = readBuf.copyOf(nextLen)
        }
        dataOut.flush()
    }

    fun decryptStream(input: InputStream, output: OutputStream, dek: ByteArray) {
        require(dek.size == DEK_BYTES) { "AES-256 requires a 32-byte key" }
        val keySpec = SecretKeySpec(dek, "AES")
        val dataIn = DataInputStream(input)

        val magic = ByteArray(4)
        dataIn.readFully(magic)
        if (!magic.contentEquals(MAGIC)) {
            throw SecurityException("Invalid Vault container header (expected BMV1).")
        }
        val version = dataIn.readByte()
        if (version != FORMAT_VERSION) {
            throw SecurityException("Unsupported Vault container version: $version")
        }
        val chunkSize = dataIn.readInt()
        if (chunkSize <= 0 || chunkSize > 4 * 1024 * 1024) {
            throw SecurityException("Invalid chunk size in Vault header.")
        }
        val baseNonce = ByteArray(GCM_NONCE_LEN)
        dataIn.readFully(baseNonce)

        var chunkIndex = 0L
        while (true) {
            val isFinalFlag = dataIn.readByte().toInt()
            val isFinal = isFinalFlag == 1
            val encLen = dataIn.readInt()
            if (encLen <= 0 || encLen > chunkSize + 1024) {
                throw SecurityException("Corrupted encrypted chunk length at chunk $chunkIndex.")
            }
            val encBytes = ByteArray(encLen)
            dataIn.readFully(encBytes)

            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            val chunkNonce = deriveChunkNonce(baseNonce, chunkIndex)
            cipher.init(Cipher.DECRYPT_MODE, keySpec, GCMParameterSpec(GCM_TAG_BITS, chunkNonce))
            cipher.updateAAD(buildChunkAad(chunkIndex, isFinal))

            val plain = cipher.doFinal(encBytes)
            output.write(plain)

            chunkIndex++
            if (isFinal) break
        }
        output.flush()
    }

    private fun readFullyChunk(input: InputStream, buffer: ByteArray): Int {
        var total = 0
        while (total < buffer.size) {
            val read = input.read(buffer, total, buffer.size - total)
            if (read == -1) break
            total += read
        }
        return total
    }

    private fun deriveChunkNonce(baseNonce: ByteArray, chunkIndex: Long): ByteArray {
        val nonce = baseNonce.copyOf()
        val counterBytes = ByteBuffer.allocate(8).putLong(chunkIndex).array()
        for (i in 0 until 8) {
            nonce[nonce.size - 8 + i] = (nonce[nonce.size - 8 + i].toInt() xor counterBytes[i].toInt()).toByte()
        }
        return nonce
    }

    private fun buildChunkAad(chunkIndex: Long, isFinal: Boolean): ByteArray {
        val bb = ByteBuffer.allocate(13)
        bb.put(MAGIC)
        bb.putLong(chunkIndex)
        bb.put(if (isFinal) 1 else 0)
        return bb.array()
    }

    private fun base32Encode(data: ByteArray): String {
        val out = StringBuilder((data.size * 8 + 4) / 5)
        var buffer = 0
        var bitsLeft = 0
        for (byte in data) {
            buffer = (buffer shl 8) or (byte.toInt() and 0xFF)
            bitsLeft += 8
            while (bitsLeft >= 5) {
                val idx = (buffer shr (bitsLeft - 5)) and 0x1F
                bitsLeft -= 5
                out.append(BASE32_ALPHABET[idx])
            }
        }
        if (bitsLeft > 0) {
            val idx = (buffer shl (5 - bitsLeft)) and 0x1F
            out.append(BASE32_ALPHABET[idx])
        }
        return out.toString()
    }

    private fun base32Decode(encoded: String): ByteArray {
        val out = ArrayList<Byte>(encoded.length * 5 / 8)
        var buffer = 0
        var bitsLeft = 0
        for (ch in encoded) {
            val value = BASE32_ALPHABET.indexOf(ch)
            if (value < 0) throw IllegalArgumentException("Invalid Base32 char: $ch")
            buffer = (buffer shl 5) or value
            bitsLeft += 5
            if (bitsLeft >= 8) {
                out.add(((buffer shr (bitsLeft - 8)) and 0xFF).toByte())
                bitsLeft -= 8
            }
        }
        return out.toByteArray()
    }
}
