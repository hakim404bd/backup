package com.example.transfer

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.os.StatFs
import android.provider.OpenableColumns
import com.example.core.security.FileHashUtil
import com.example.core.security.RedactingLogger
import com.example.data.local.ActivityEventType
import com.example.data.local.BackupsRepository
import com.example.data.local.CloudFileEntity
import com.example.data.local.FileCategory
import com.example.data.local.TransferDirection
import com.example.data.local.TransferStatus
import com.example.data.local.TransferTaskEntity
import com.example.data.local.VaultItemEntity
import com.example.telegram.CloudBackupMetadata
import com.example.telegram.CloudMetadataCodec
import com.example.telegram.TelegramAuthState
import com.example.telegram.TelegramGateway
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Manages queued uploads and downloads to the owner's private Telegram channel.
 * Supports SHA-256 duplicate detection, streaming temp staging, live speed/ETA tracking,
 * pause/resume/cancel/retry, low-storage protection, and automatic network recovery.
 */
class TransferManager(
    private val context: Context,
    private val repository: BackupsRepository,
    private val telegramGateway: TelegramGateway
) {
    companion object {
        private const val TAG = "TransferManager"
        private const val COPY_BUFFER_BYTES = 64 * 1024
        private const val MIN_FREE_STORAGE_MARGIN = 64L * 1024L * 1024L // 64 MB safety buffer
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val queueMutex = Mutex()
    private val activeJobs = ConcurrentHashMap<Long, Job>()

    private val _isNetworkAvailable = MutableStateFlow(true)
    val isNetworkAvailable: StateFlow<Boolean> = _isNetworkAvailable.asStateFlow()

    private val stagingDir: File
        get() = File(context.cacheDir, "transfer_staging").apply { mkdirs() }

    private val downloadsDir: File
        get() = File(context.cacheDir, "downloads").apply { mkdirs() }

    fun startMonitoringNetwork() {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val activeCaps = cm.getNetworkCapabilities(cm.activeNetwork)
        _isNetworkAvailable.value = activeCaps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true

        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()

        runCatching {
            cm.registerNetworkCallback(request, object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    _isNetworkAvailable.value = true
                    scope.launch {
                        telegramGateway.reconnect()
                        processNextPending()
                    }
                }

                override fun onLost(network: Network) {
                    _isNetworkAvailable.value = false
                }
            })
        }
    }

    /**
     * Recovers tasks that were mid-transfer when the app process died.
     */
    fun recoverAfterProcessDeath() {
        scope.launch {
            val pending = repository.getPendingTransfers()
            for (task in pending) {
                if (task.status == TransferStatus.RUNNING.name) {
                    repository.updateTransferStatus(task.id, TransferStatus.QUEUED, "Resuming after restart")
                }
            }
            processNextPending()
        }
    }

    suspend fun enqueueUploadFromUri(
        uri: Uri,
        folderId: Long? = null,
        sourceHint: String = ""
    ): Result<Long> = withContext(Dispatchers.IO) {
        val settings = repository.settings.currentSettings()
        if (settings.connectedChannelId == 0L) {
            return@withContext Result.failure(IllegalStateException("Connect a private Telegram channel first before uploading."))
        }
        if (telegramGateway.authState.value !is TelegramAuthState.Ready) {
            return@withContext Result.failure(IllegalStateException("Authenticate your Telegram account before uploading."))
        }

        val resolver = context.contentResolver
        var fileName = "upload_${System.currentTimeMillis()}"
        var fileSize = 0L
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val nIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sIdx = c.getColumnIndex(OpenableColumns.SIZE)
                if (nIdx >= 0) fileName = c.getString(nIdx) ?: fileName
                if (sIdx >= 0) fileSize = c.getLong(sIdx)
            }
        }
        val mimeType = resolver.getType(uri) ?: "application/octet-stream"

        // Low-storage guard before staging
        if (!hasEnoughCacheStorage(fileSize)) {
            return@withContext Result.failure(IllegalStateException("Insufficient free device storage to stage $fileName."))
        }

        // Compute SHA-256 via streaming buffer and check for duplicates
        val sha256 = FileHashUtil.sha256(resolver, uri)
            ?: return@withContext Result.failure(IllegalStateException("Unable to read selected file ($fileName)."))

        val duplicate = repository.findDuplicateBySha256(sha256, isVault = false)
        if (duplicate != null) {
            repository.logActivity(
                ActivityEventType.UPLOAD,
                "Duplicate skipped",
                "$fileName matches existing cloud file '${duplicate.displayName}' (SHA-256 match)."
            )
            return@withContext Result.failure(
                IllegalStateException("Duplicate detected: '$fileName' is already backed up as '${duplicate.displayName}'.")
            )
        }

        // Copy to staging file via 64 KB stream so WorkManager / TDLib can read reliably
        val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val stagedFile = File(stagingDir, "${UUID.randomUUID().toString().take(8)}_$safeName")
        val copiedBytes = try {
            resolver.openInputStream(uri)?.use { input ->
                stagedFile.outputStream().buffered().use { output ->
                    val buf = ByteArray(COPY_BUFFER_BYTES)
                    var total = 0L
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        output.write(buf, 0, read)
                        total += read
                    }
                    total
                }
            } ?: return@withContext Result.failure(IllegalStateException("Cannot open file stream for $fileName."))
        } catch (t: Throwable) {
            stagedFile.delete()
            return@withContext Result.failure(t)
        }

        val resolvedSize = if (copiedBytes > 0L) copiedBytes else fileSize
        val targetFolderId = folderId ?: defaultFolderIdForCategory(FileCategory.fromMimeAndName(mimeType, fileName, sourceHint))

        val taskId = repository.insertTransfer(
            TransferTaskEntity(
                fileName = fileName,
                localUri = uri.toString(),
                destinationPath = stagedFile.absolutePath,
                mimeType = mimeType,
                direction = TransferDirection.UPLOAD.name,
                status = TransferStatus.QUEUED.name,
                totalBytes = resolvedSize,
                telegramChatId = settings.connectedChannelId,
                folderId = targetFolderId,
                sha256 = sha256,
                isVaultEncrypted = false
            )
        )
        scope.launch { processNextPending() }
        Result.success(taskId)
    }

    suspend fun enqueueUploadFromLocalFile(
        file: File,
        displayName: String = file.name,
        mimeType: String = "application/octet-stream",
        folderId: Long? = null,
        sourceHint: String = "",
        deleteSourceAfterUpload: Boolean = false
    ): Result<Long> = withContext(Dispatchers.IO) {
        val settings = repository.settings.currentSettings()
        if (settings.connectedChannelId == 0L) {
            return@withContext Result.failure(IllegalStateException("Connect a private Telegram channel first."))
        }
        if (telegramGateway.authState.value !is TelegramAuthState.Ready) {
            return@withContext Result.failure(IllegalStateException("Telegram session is not authenticated."))
        }
        if (!file.exists() || !file.canRead()) {
            return@withContext Result.failure(IllegalArgumentException("File not readable: ${file.name}"))
        }

        val sha256 = FileHashUtil.sha256(file)
        val duplicate = repository.findDuplicateBySha256(sha256, isVault = false)
        if (duplicate != null) {
            if (deleteSourceAfterUpload) file.delete()
            return@withContext Result.failure(IllegalStateException("Duplicate skipped: ${duplicate.displayName}"))
        }

        val stagedPath = if (deleteSourceAfterUpload) {
            file.absolutePath
        } else {
            val safeName = displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val copy = File(stagingDir, "${UUID.randomUUID().toString().take(8)}_$safeName")
            file.inputStream().buffered().use { inp ->
                copy.outputStream().buffered().use { out -> inp.copyTo(out, COPY_BUFFER_BYTES) }
            }
            copy.absolutePath
        }

        val targetFolderId = folderId ?: defaultFolderIdForCategory(FileCategory.fromMimeAndName(mimeType, displayName, sourceHint))
        val taskId = repository.insertTransfer(
            TransferTaskEntity(
                fileName = displayName,
                localUri = file.absolutePath,
                destinationPath = stagedPath,
                mimeType = mimeType,
                direction = TransferDirection.UPLOAD.name,
                status = TransferStatus.QUEUED.name,
                totalBytes = file.length(),
                telegramChatId = settings.connectedChannelId,
                folderId = targetFolderId,
                sha256 = sha256,
                isVaultEncrypted = false
            )
        )
        scope.launch { processNextPending() }
        Result.success(taskId)
    }

    /**
     * Uploads an already AES-256-GCM encrypted Vault ciphertext (.bmv) to the owner's private channel.
     * Plaintext Vault data is NEVER uploaded.
     */
    suspend fun enqueueVaultCiphertextUpload(vaultItem: VaultItemEntity): Result<Long> = withContext(Dispatchers.IO) {
        val settings = repository.settings.currentSettings()
        if (settings.connectedChannelId == 0L) {
            return@withContext Result.failure(IllegalStateException("Connect a private Telegram channel to sync Vault backups."))
        }
        if (telegramGateway.authState.value !is TelegramAuthState.Ready) {
            return@withContext Result.failure(IllegalStateException("Authenticate Telegram before syncing Vault items."))
        }
        val cipherPath = vaultItem.encryptedLocalPath
            ?: return@withContext Result.failure(IllegalStateException("Encrypted Vault ciphertext file not found locally."))
        val cipherFile = File(cipherPath)
        if (!cipherFile.exists()) {
            return@withContext Result.failure(IllegalStateException("Encrypted Vault file missing on disk."))
        }

        val taskId = repository.insertTransfer(
            TransferTaskEntity(
                fileId = vaultItem.id,
                fileName = "${vaultItem.originalFilename}.bmv",
                localUri = cipherPath,
                destinationPath = cipherPath,
                mimeType = "application/octet-stream",
                direction = TransferDirection.UPLOAD.name,
                status = TransferStatus.QUEUED.name,
                totalBytes = cipherFile.length(),
                telegramChatId = settings.connectedChannelId,
                sha256 = vaultItem.sha256Ciphertext,
                isVaultEncrypted = true
            )
        )
        scope.launch { processNextPending() }
        Result.success(taskId)
    }

    suspend fun enqueueDownload(cloudFile: CloudFileEntity): Result<Long> = withContext(Dispatchers.IO) {
        if (telegramGateway.authState.value !is TelegramAuthState.Ready) {
            return@withContext Result.failure(IllegalStateException("Authenticate Telegram before downloading."))
        }
        if (!hasEnoughCacheStorage(cloudFile.sizeBytes)) {
            return@withContext Result.failure(IllegalStateException("Not enough free storage to download ${cloudFile.displayName}."))
        }

        val taskId = repository.insertTransfer(
            TransferTaskEntity(
                fileId = cloudFile.id,
                fileName = cloudFile.displayName,
                mimeType = cloudFile.mimeType,
                direction = TransferDirection.DOWNLOAD.name,
                status = TransferStatus.QUEUED.name,
                totalBytes = cloudFile.sizeBytes,
                telegramChatId = cloudFile.telegramChatId,
                telegramMessageId = cloudFile.telegramMessageId,
                telegramFileId = cloudFile.telegramFileId,
                isVaultEncrypted = cloudFile.isEncryptedVault
            )
        )
        scope.launch { processNextPending() }
        Result.success(taskId)
    }

    suspend fun pauseTask(taskId: Long) {
        activeJobs.remove(taskId)?.cancel()
        val task = repository.getTransferById(taskId) ?: return
        if (task.direction == TransferDirection.DOWNLOAD.name && task.telegramFileId > 0) {
            telegramGateway.cancelDownload(task.telegramFileId)
        }
        repository.updateTransferStatus(taskId, TransferStatus.PAUSED, "Paused by user")
    }

    suspend fun resumeTask(taskId: Long) {
        repository.updateTransferStatus(taskId, TransferStatus.QUEUED, null)
        processNextPending()
    }

    suspend fun retryTask(taskId: Long) {
        val task = repository.getTransferById(taskId) ?: return
        repository.updateTransfer(
            task.copy(
                status = TransferStatus.QUEUED.name,
                errorMessage = null,
                retryCount = task.retryCount + 1,
                updatedAt = System.currentTimeMillis()
            )
        )
        processNextPending()
    }

    suspend fun cancelTask(taskId: Long) {
        activeJobs.remove(taskId)?.cancel()
        val task = repository.getTransferById(taskId) ?: return
        if (task.direction == TransferDirection.DOWNLOAD.name && task.telegramFileId > 0) {
            telegramGateway.cancelDownload(task.telegramFileId)
        }
        if (!task.isVaultEncrypted && task.direction == TransferDirection.UPLOAD.name) {
            task.destinationPath?.let { path ->
                if (path.startsWith(stagingDir.absolutePath)) File(path).delete()
            }
        }
        repository.updateTransferStatus(taskId, TransferStatus.CANCELLED, "Cancelled")
    }

    suspend fun removeTask(taskId: Long) {
        activeJobs.remove(taskId)?.cancel()
        repository.deleteTransfer(taskId)
    }

    suspend fun clearCompleted() {
        repository.clearFinishedTransfers()
    }

    private suspend fun processNextPending() {
        queueMutex.withLock {
            if (!_isNetworkAvailable.value) return
            if (telegramGateway.authState.value !is TelegramAuthState.Ready) return
            val pending = repository.getPendingTransfers()
            for (task in pending) {
                if (activeJobs.containsKey(task.id)) continue
                if (activeJobs.size >= 2) break // Max 2 concurrent transfers to respect Telegram flood limits
                val job = scope.launch {
                    try {
                        if (task.direction == TransferDirection.UPLOAD.name) {
                            executeUpload(task)
                        } else {
                            executeDownload(task)
                        }
                    } finally {
                        activeJobs.remove(task.id)
                        processNextPending()
                    }
                }
                activeJobs[task.id] = job
            }
        }
    }

    private suspend fun executeUpload(task: TransferTaskEntity) {
        val stagedPath = task.destinationPath ?: run {
            repository.updateTransferStatus(task.id, TransferStatus.FAILED, "Missing staged source file.")
            return
        }
        val file = File(stagedPath)
        if (!file.exists()) {
            repository.updateTransferStatus(task.id, TransferStatus.FAILED, "Staged file no longer exists on device.")
            return
        }

        val startTime = System.currentTimeMillis()
        repository.updateTransferProgress(
            id = task.id,
            status = TransferStatus.RUNNING,
            transferredBytes = 0L,
            totalBytes = file.length(),
            speedBytesPerSec = 0L,
            etaSeconds = -1L
        )

        val folderName = task.folderId?.let { repository.getFolderById(it)?.name } ?: "Documents"
        val vaultItem = if (task.isVaultEncrypted && task.fileId != null) {
            repository.getVaultItemById(task.fileId)
        } else null

        val category = if (vaultItem != null) {
            vaultItem.category
        } else {
            FileCategory.fromMimeAndName(task.mimeType, task.fileName).name
        }

        val caption = CloudMetadataCodec.encodeCaption(
            CloudBackupMetadata(
                folder = if (task.isVaultEncrypted) "PrivateVault" else folderName,
                name = vaultItem?.originalFilename ?: task.fileName,
                mime = vaultItem?.mimeType ?: task.mimeType,
                cat = category,
                size = file.length(),
                sha256 = task.sha256 ?: FileHashUtil.sha256(file),
                vault = task.isVaultEncrypted,
                keyFp = vaultItem?.keyFingerprint,
                plainSha256 = vaultItem?.sha256Plaintext,
                plainSize = vaultItem?.originalSizeBytes
            )
        )

        var lastUpdateMs = 0L
        val result = try {
            telegramGateway.uploadDocument(
                chatId = task.telegramChatId,
                localFilePath = stagedPath,
                caption = caption,
                onProgress = { uploaded, total ->
                    val now = System.currentTimeMillis()
                    if (now - lastUpdateMs >= 400L || uploaded >= total) {
                        lastUpdateMs = now
                        val elapsedSec = ((now - startTime) / 1000.0).coerceAtLeast(0.5)
                        val speed = (uploaded / elapsedSec).toLong()
                        val remaining = (total - uploaded).coerceAtLeast(0L)
                        val eta = if (speed > 0L) remaining / speed else -1L
                        scope.launch {
                            repository.updateTransferProgress(
                                id = task.id,
                                status = TransferStatus.RUNNING,
                                transferredBytes = uploaded,
                                totalBytes = total,
                                speedBytesPerSec = speed,
                                etaSeconds = eta
                            )
                        }
                    }
                }
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }

        result.onSuccess { uploaded ->
            val sha = task.sha256 ?: FileHashUtil.sha256(file)
            val cloudFileId = repository.insertFile(
                CloudFileEntity(
                    folderId = task.folderId,
                    displayName = vaultItem?.originalFilename ?: task.fileName,
                    originalFilename = vaultItem?.originalFilename ?: task.fileName,
                    localUri = task.localUri,
                    mimeType = vaultItem?.mimeType ?: task.mimeType,
                    category = category,
                    sizeBytes = file.length(),
                    sha256 = sha,
                    telegramChatId = uploaded.chatId,
                    telegramMessageId = uploaded.messageId,
                    telegramFileId = uploaded.fileId,
                    telegramRemoteFileId = uploaded.remoteFileId,
                    uploadedAt = System.currentTimeMillis(),
                    isEncryptedVault = task.isVaultEncrypted,
                    vaultKeyFingerprint = vaultItem?.keyFingerprint
                )
            )

            if (vaultItem != null) {
                repository.updateVaultItem(
                    vaultItem.copy(
                        cloudFileId = cloudFileId,
                        telegramChatId = uploaded.chatId,
                        telegramMessageId = uploaded.messageId,
                        telegramRemoteFileId = uploaded.remoteFileId
                    )
                )
            }

            // Remove temporary staging copy for regular files (keep encrypted Vault ciphertext locally)
            if (!task.isVaultEncrypted && stagedPath.startsWith(stagingDir.absolutePath)) {
                file.delete()
            }

            repository.updateTransferProgress(
                id = task.id,
                status = TransferStatus.COMPLETED,
                transferredBytes = file.length(),
                totalBytes = file.length(),
                speedBytesPerSec = 0L,
                etaSeconds = 0L
            )
            repository.logActivity(
                if (task.isVaultEncrypted) ActivityEventType.VAULT else ActivityEventType.UPLOAD,
                if (task.isVaultEncrypted) "Vault ciphertext backed up" else "Uploaded to Telegram",
                "${task.fileName} saved to channel (msg #${uploaded.messageId})."
            )
        }.onFailure { err ->
            RedactingLogger.e(TAG, "Upload failed for ${task.fileName}: ${err.message}", err)
            repository.updateTransferStatus(task.id, TransferStatus.FAILED, err.message ?: "Upload failed")
            repository.logActivity(
                ActivityEventType.ERROR,
                "Upload failed",
                "${task.fileName}: ${err.message ?: "Unknown error"}",
                isError = true
            )
        }
    }

    private suspend fun executeDownload(task: TransferTaskEntity) {
        val cloudFile = task.fileId?.let { repository.getFileById(it) }
        val startTime = System.currentTimeMillis()
        repository.updateTransferProgress(
            id = task.id,
            status = TransferStatus.RUNNING,
            transferredBytes = 0L,
            totalBytes = task.totalBytes,
            speedBytesPerSec = 0L,
            etaSeconds = -1L
        )

        var lastUpdateMs = 0L
        val result = telegramGateway.downloadFile(
            fileId = cloudFile?.telegramFileId ?: task.telegramFileId,
            remoteFileId = cloudFile?.telegramRemoteFileId,
            onProgress = { downloaded, total ->
                val now = System.currentTimeMillis()
                if (now - lastUpdateMs >= 400L || downloaded >= total) {
                    lastUpdateMs = now
                    val elapsedSec = ((now - startTime) / 1000.0).coerceAtLeast(0.5)
                    val speed = (downloaded / elapsedSec).toLong()
                    val eta = if (speed > 0L) ((total - downloaded).coerceAtLeast(0L)) / speed else -1L
                    scope.launch {
                        repository.updateTransferProgress(
                            id = task.id,
                            status = TransferStatus.RUNNING,
                            transferredBytes = downloaded,
                            totalBytes = total,
                            speedBytesPerSec = speed,
                            etaSeconds = eta
                        )
                    }
                }
            }
        )

        result.onSuccess { tdLocalPath ->
            val src = File(tdLocalPath)
            val safeName = task.fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val dest = File(downloadsDir, "${task.id}_$safeName")
            if (src.exists()) {
                src.inputStream().buffered().use { inp ->
                    dest.outputStream().buffered().use { out -> inp.copyTo(out, COPY_BUFFER_BYTES) }
                }
            }
            if (cloudFile != null) {
                repository.updateDownloadCache(cloudFile.id, dest.absolutePath)
            }
            val size = dest.length().takeIf { it > 0L } ?: task.totalBytes
            repository.updateTransferProgress(
                id = task.id,
                status = TransferStatus.COMPLETED,
                transferredBytes = size,
                totalBytes = size,
                speedBytesPerSec = 0L,
                etaSeconds = 0L
            )
            repository.logActivity(
                ActivityEventType.DOWNLOAD,
                "Downloaded from Telegram",
                "${task.fileName} cached locally for playback and sharing."
            )
        }.onFailure { err ->
            RedactingLogger.e(TAG, "Download failed for ${task.fileName}: ${err.message}", err)
            repository.updateTransferStatus(task.id, TransferStatus.FAILED, err.message ?: "Download failed")
            repository.logActivity(
                ActivityEventType.ERROR,
                "Download failed",
                "${task.fileName}: ${err.message ?: "Unknown error"}",
                isError = true
            )
        }
    }

    private suspend fun defaultFolderIdForCategory(category: FileCategory): Long {
        val folderName = when (category) {
            FileCategory.PHOTOS -> "Photos"
            FileCategory.VIDEOS -> "Videos"
            FileCategory.MUSIC, FileCategory.AUDIO -> "Music & Audio"
            FileCategory.DOCUMENTS, FileCategory.PDF, FileCategory.WORD, FileCategory.EXCEL, FileCategory.POWERPOINT -> "Documents"
            FileCategory.ZIP, FileCategory.RAR, FileCategory.APK -> "Archives & APKs"
            FileCategory.DOWNLOADS -> "Downloads"
            FileCategory.WHATSAPP -> "WhatsApp Media"
            FileCategory.OTHER -> "Documents"
        }
        return repository.getOrCreateFolderByName(folderName)
    }

    private fun hasEnoughCacheStorage(requiredBytes: Long): Boolean {
        return runCatching {
            val stat = StatFs(context.cacheDir.absolutePath)
            stat.availableBytes > requiredBytes + MIN_FREE_STORAGE_MARGIN
        }.getOrDefault(true)
    }
}
