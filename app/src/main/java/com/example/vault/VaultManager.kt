package com.example.vault

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.core.security.FileHashUtil
import com.example.core.security.RedactingLogger
import com.example.data.local.ActivityEventType
import com.example.data.local.BackupsRepository
import com.example.data.local.FileCategory
import com.example.data.local.VaultItemEntity
import com.example.data.local.VaultKeyEnvelope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

sealed interface VaultLockState {
    data object NotConfigured : VaultLockState
    data object Locked : VaultLockState
    data class Unlocked(val keyFingerprint: String, val unlockedAtMs: Long) : VaultLockState
}

/**
 * Coordinates Private Vault lifecycle, key wrapping, auto-locking, streaming AES-256-GCM
 * file encryption/decryption, and Recovery Key restoration.
 */
class VaultManager(
    private val context: Context,
    private val repository: BackupsRepository,
    private val keyWrapper: VaultKeyWrapper = AndroidKeystoreKeyWrapper()
) {
    companion object {
        private const val TAG = "VaultManager"
    }

    private val _lockState = MutableStateFlow<VaultLockState>(VaultLockState.NotConfigured)
    val lockState: StateFlow<VaultLockState> = _lockState.asStateFlow()

    @Volatile
    private var activeDek: ByteArray? = null

    @Volatile
    private var lastActivityMs: Long = 0L

    private val encryptedVaultDir: File
        get() = File(context.filesDir, "private_vault_encrypted").apply { mkdirs() }

    private val decryptedPreviewDir: File
        get() = File(context.cacheDir, "vault_temp_decrypted").apply { mkdirs() }

    suspend fun refreshLockState() {
        val configured = repository.settings.currentSettings().vaultConfigured
        if (!configured) {
            _lockState.value = VaultLockState.NotConfigured
        } else if (activeDek == null) {
            _lockState.value = VaultLockState.Locked
        }
    }

    fun recordUserInteraction() {
        if (activeDek != null) {
            lastActivityMs = System.currentTimeMillis()
        }
    }

    suspend fun checkAutoLockTimeout() {
        if (activeDek == null) return
        val timeoutSec = repository.settings.currentSettings().vaultAutoLockSeconds
        if (timeoutSec <= 0) return
        val elapsedMs = System.currentTimeMillis() - lastActivityMs
        if (elapsedMs >= timeoutSec * 1000L) {
            lock("Auto-lock timeout reached")
        }
    }

    fun lock(reason: String = "Locked") {
        activeDek?.fill(0)
        activeDek = null
        wipeDecryptedPreviewCache()
        if (_lockState.value is VaultLockState.Unlocked) {
            _lockState.value = VaultLockState.Locked
        }
        RedactingLogger.i(TAG, "Vault locked ($reason)")
    }

    fun wipeDecryptedPreviewCache() {
        runCatching {
            decryptedPreviewDir.listFiles()?.forEach { file ->
                file.delete()
            }
        }
    }

    /**
     * Initializes a brand-new Private Vault, generates a 256-bit DEK, wraps it via Android Keystore,
     * hashes the PIN with PBKDF2, and returns the owner's Recovery Key for secure offline backup.
     */
    suspend fun setupNewVault(pin: String): Result<String> = withContext(Dispatchers.IO) {
        if (pin.length < 4 || pin.length > 12 || !pin.all { it.isDigit() }) {
            return@withContext Result.failure(IllegalArgumentException("PIN must be 4 to 12 digits."))
        }
        runCatching {
            val dek = VaultCryptoEngine.generateDek()
            val recoveryKey = VaultCryptoEngine.encodeRecoveryKey(dek)
            val fingerprint = VaultCryptoEngine.keyFingerprint(dek)
            val (wrappedDek, iv) = keyWrapper.wrapDek(dek)
            val (pinSalt, pinHash) = VaultCryptoEngine.hashPin(pin.toCharArray())

            repository.settings.saveVaultKeyEnvelope(
                VaultKeyEnvelope(
                    pinSaltBase64 = pinSalt,
                    pinHashBase64 = pinHash,
                    wrappedDekBase64 = wrappedDek,
                    wrappedDekIvBase64 = iv,
                    keyFingerprint = fingerprint
                )
            )

            activeDek?.fill(0)
            activeDek = dek
            lastActivityMs = System.currentTimeMillis()
            _lockState.value = VaultLockState.Unlocked(fingerprint, lastActivityMs)
            repository.logActivity(
                ActivityEventType.VAULT,
                "Private Vault initialized",
                "AES-256-GCM key created (fingerprint $fingerprint). Export Recovery Key immediately."
            )
            recoveryKey
        }
    }

    /**
     * Unlocks Vault using owner's custom PIN.
     */
    suspend fun unlockWithPin(pin: String): Result<Unit> = withContext(Dispatchers.IO) {
        val envelope = repository.settings.readVaultKeyEnvelope()
            ?: return@withContext Result.failure(IllegalStateException("Vault is not configured yet."))

        val valid = VaultCryptoEngine.verifyPin(pin.toCharArray(), envelope.pinSaltBase64, envelope.pinHashBase64)
        if (!valid) {
            return@withContext Result.failure(SecurityException("Incorrect Vault PIN."))
        }
        unwrapAndUnlock(envelope)
    }

    /**
     * Unlocks Vault after Android BiometricPrompt succeeds.
     */
    suspend fun unlockAfterBiometricSuccess(): Result<Unit> = withContext(Dispatchers.IO) {
        val envelope = repository.settings.readVaultKeyEnvelope()
            ?: return@withContext Result.failure(IllegalStateException("Vault is not configured yet."))
        unwrapAndUnlock(envelope)
    }

    private suspend fun unwrapAndUnlock(envelope: VaultKeyEnvelope): Result<Unit> {
        return runCatching {
            val dek = keyWrapper.unwrapDek(envelope.wrappedDekBase64, envelope.wrappedDekIvBase64)
            activeDek?.fill(0)
            activeDek = dek
            lastActivityMs = System.currentTimeMillis()
            _lockState.value = VaultLockState.Unlocked(envelope.keyFingerprint, lastActivityMs)
            repository.logActivity(ActivityEventType.VAULT, "Private Vault unlocked", "Key fingerprint ${envelope.keyFingerprint}")
        }.onFailure { err ->
            RedactingLogger.e(TAG, "Keystore unwrap failed: ${err.message}", err)
        }
    }

    suspend fun changePin(currentPin: String, newPin: String): Result<Unit> = withContext(Dispatchers.IO) {
        if (newPin.length < 4 || newPin.length > 12 || !newPin.all { it.isDigit() }) {
            return@withContext Result.failure(IllegalArgumentException("New PIN must be 4 to 12 digits."))
        }
        val envelope = repository.settings.readVaultKeyEnvelope()
            ?: return@withContext Result.failure(IllegalStateException("Vault is not configured."))
        if (!VaultCryptoEngine.verifyPin(currentPin.toCharArray(), envelope.pinSaltBase64, envelope.pinHashBase64)) {
            return@withContext Result.failure(SecurityException("Current Vault PIN is incorrect."))
        }
        val (newSalt, newHash) = VaultCryptoEngine.hashPin(newPin.toCharArray())
        repository.settings.updateVaultPinHash(newSalt, newHash)
        repository.logActivity(ActivityEventType.VAULT, "Vault PIN updated", "PBKDF2 PIN hash rotated.")
        Result.success(Unit)
    }

    /**
     * Exports the current owner Recovery Key while Vault is unlocked.
     */
    suspend fun exportCurrentRecoveryKey(): Result<String> = withContext(Dispatchers.IO) {
        val dek = activeDek ?: return@withContext Result.failure(IllegalStateException("Unlock Private Vault first to export your Recovery Key."))
        val key = VaultCryptoEngine.encodeRecoveryKey(dek)
        repository.settings.updateVaultSettings(recoveryExported = true)
        repository.logActivity(ActivityEventType.VAULT, "Recovery Key exported", "Owner viewed/exported Vault Recovery Key.")
        Result.success(key)
    }

    /**
     * Restores the Vault DEK after app reinstall or device reset using the owner's Recovery Key
     * and sets a fresh PIN + fresh Android Keystore wrap.
     */
    suspend fun restoreFromRecoveryKey(recoveryKeyInput: String, newPin: String): Result<String> = withContext(Dispatchers.IO) {
        if (newPin.length < 4 || newPin.length > 12 || !newPin.all { it.isDigit() }) {
            return@withContext Result.failure(IllegalArgumentException("New PIN must be 4 to 12 digits."))
        }
        val dek = VaultCryptoEngine.decodeRecoveryKey(recoveryKeyInput).getOrElse {
            return@withContext Result.failure(it)
        }
        runCatching {
            val fingerprint = VaultCryptoEngine.keyFingerprint(dek)
            val (wrappedDek, iv) = keyWrapper.wrapDek(dek)
            val (pinSalt, pinHash) = VaultCryptoEngine.hashPin(newPin.toCharArray())

            repository.settings.saveVaultKeyEnvelope(
                VaultKeyEnvelope(
                    pinSaltBase64 = pinSalt,
                    pinHashBase64 = pinHash,
                    wrappedDekBase64 = wrappedDek,
                    wrappedDekIvBase64 = iv,
                    keyFingerprint = fingerprint
                )
            )
            repository.settings.updateVaultSettings(recoveryExported = true)

            activeDek?.fill(0)
            activeDek = dek
            lastActivityMs = System.currentTimeMillis()
            _lockState.value = VaultLockState.Unlocked(fingerprint, lastActivityMs)
            repository.logActivity(
                ActivityEventType.RESTORE,
                "Vault key restored",
                "Restored AES-256-GCM DEK (fingerprint $fingerprint) from Recovery Key."
            )
            fingerprint
        }
    }

    /**
     * Encrypts a user-selected file locally with AES-256-GCM BEFORE any Telegram upload.
     * Never writes plaintext to Telegram or shares Vault files with Auto Backup.
     */
    suspend fun encryptUriIntoVault(uri: Uri): Result<VaultItemEntity> = withContext(Dispatchers.IO) {
        val dek = activeDek ?: return@withContext Result.failure(IllegalStateException("Private Vault is locked."))
        val fingerprint = VaultCryptoEngine.keyFingerprint(dek)

        runCatching {
            val resolver = context.contentResolver
            var originalName = "vault_item_${System.currentTimeMillis()}"
            var originalSize = 0L
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) originalName = cursor.getString(nameIdx) ?: originalName
                    if (sizeIdx >= 0) originalSize = cursor.getLong(sizeIdx)
                }
            }
            val mimeType = resolver.getType(uri) ?: "application/octet-stream"
            val category = FileCategory.fromMimeAndName(mimeType, originalName)

            val plainSha = FileHashUtil.sha256(resolver, uri)
                ?: throw IllegalStateException("Unable to read selected file.")

            val existing = repository.findVaultItemByPlaintextSha256(plainSha)
            if (existing != null) {
                throw IllegalStateException("Duplicate file already exists inside Private Vault (${existing.originalFilename}).")
            }

            val encryptedFilename = "bmv_${UUID.randomUUID().toString().replace("-", "").take(16)}.bmv"
            val encryptedFile = File(encryptedVaultDir, encryptedFilename)

            resolver.openInputStream(uri)?.use { input ->
                encryptedFile.outputStream().buffered().use { output ->
                    VaultCryptoEngine.encryptStream(input, output, dek)
                }
            } ?: throw IllegalStateException("Unable to open input stream for encryption.")

            val cipherSha = FileHashUtil.sha256(encryptedFile)
            val encryptedSize = encryptedFile.length()
            if (originalSize <= 0L) originalSize = encryptedSize

            val entity = VaultItemEntity(
                originalFilename = originalName,
                mimeType = mimeType,
                category = category.name,
                originalSizeBytes = originalSize,
                encryptedSizeBytes = encryptedSize,
                sha256Plaintext = plainSha,
                sha256Ciphertext = cipherSha,
                encryptedLocalPath = encryptedFile.absolutePath,
                keyFingerprint = fingerprint
            )
            val id = repository.insertVaultItem(entity)
            val saved = entity.copy(id = id)
            repository.logActivity(
                ActivityEventType.VAULT,
                "Encrypted into Private Vault",
                "$originalName encrypted locally with AES-256-GCM ($fingerprint)."
            )
            saved
        }
    }

    /**
     * Decrypts a Vault item to a temporary private cache file for in-app viewing or playback.
     */
    suspend fun decryptItemToTempFile(item: VaultItemEntity, sourceCipherFile: File? = null): Result<File> =
        withContext(Dispatchers.IO) {
            val dek = activeDek ?: return@withContext Result.failure(IllegalStateException("Private Vault is locked."))
            val cipherFile = sourceCipherFile
                ?: item.encryptedLocalPath?.let { File(it) }
                ?: return@withContext Result.failure(IllegalStateException("Encrypted file not cached locally. Download from Telegram first."))

            if (!cipherFile.exists()) {
                return@withContext Result.failure(IllegalStateException("Encrypted file missing locally. Download from Telegram first."))
            }

            runCatching {
                val safeName = item.originalFilename.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                val outFile = File(decryptedPreviewDir, "${item.id}_$safeName")
                VaultCryptoEngine.decryptFile(cipherFile, outFile, dek)
                repository.updateVaultItem(item.copy(lastAccessedAt = System.currentTimeMillis()))
                outFile
            }
        }
}
