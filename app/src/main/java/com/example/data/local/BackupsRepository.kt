package com.example.data.local

import kotlinx.coroutines.flow.Flow

class BackupsRepository(
    private val db: BackupsDatabase,
    val settings: SettingsDataStore
) {
    private val folderDao = db.folderDao()
    private val fileDao = db.cloudFileDao()
    private val transferDao = db.transferTaskDao()
    private val backupDao = db.backupDao()
    private val vaultDao = db.vaultDao()
    private val activityDao = db.activityLogDao()

    val folders: Flow<List<FolderEntity>> = folderDao.observeAllFolders()
    val regularFiles: Flow<List<CloudFileEntity>> = fileDao.observeRegularFiles()
    val recentUploads: Flow<List<CloudFileEntity>> = fileDao.observeRecentUploads(12)
    val favorites: Flow<List<CloudFileEntity>> = fileDao.observeFavorites()
    val storageStats: Flow<StorageStatsProjection> = fileDao.observeStorageStats()
    val allTransfers: Flow<List<TransferTaskEntity>> = transferDao.observeAllTransfers()
    val uploadTransfers: Flow<List<TransferTaskEntity>> = transferDao.observeTransfersByDirection(TransferDirection.UPLOAD.name)
    val downloadTransfers: Flow<List<TransferTaskEntity>> = transferDao.observeTransfersByDirection(TransferDirection.DOWNLOAD.name)
    val activeTransfers: Flow<List<TransferTaskEntity>> = transferDao.observeActiveTransfers()
    val backupRules: Flow<List<BackupRuleEntity>> = backupDao.observeRules()
    val backupRuns: Flow<List<BackupRunEntity>> = backupDao.observeRuns()
    val vaultItems: Flow<List<VaultItemEntity>> = vaultDao.observeVaultItems()
    val recentActivity: Flow<List<ActivityLogEntity>> = activityDao.observeRecentActivity()

    suspend fun ensureDefaultFolders() {
        val existing = folderDao.getFolderByName("Photos")
        if (existing == null) {
            folderDao.insertFolders(BackupsDatabase.defaultSystemFolders)
        }
    }

    suspend fun createFolder(name: String, parentId: Long? = null): Long {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "Folder name cannot be empty" }
        val existing = folderDao.getFolderByName(trimmed)
        if (existing != null) return existing.id
        return folderDao.insertFolder(
            FolderEntity(name = trimmed, parentId = parentId, isSystemFolder = false)
        )
    }

    suspend fun deleteCustomFolder(id: Long) = folderDao.deleteCustomFolder(id)

    suspend fun getFolderById(id: Long): FolderEntity? = folderDao.getFolderById(id)

    suspend fun getOrCreateFolderByName(name: String): Long {
        val existing = folderDao.getFolderByName(name)
        return existing?.id ?: folderDao.insertFolder(FolderEntity(name = name))
    }

    suspend fun getFileById(id: Long): CloudFileEntity? = fileDao.getFileById(id)

    suspend fun findDuplicateBySha256(sha256: String, isVault: Boolean = false): CloudFileEntity? =
        fileDao.findBySha256(sha256, isVault)

    suspend fun findByTelegramMessage(chatId: Long, messageId: Long): CloudFileEntity? =
        fileDao.findByTelegramMessage(chatId, messageId)

    suspend fun insertFile(file: CloudFileEntity): Long = fileDao.insertFile(file)

    suspend fun updateFile(file: CloudFileEntity) = fileDao.updateFile(file)

    suspend fun renameFileMetadata(id: Long, newName: String) {
        val clean = newName.trim()
        if (clean.isNotEmpty()) {
            fileDao.renameMetadata(id, clean)
            logActivity(ActivityEventType.BACKUP, "Renamed metadata", "Renamed local metadata to $clean")
        }
    }

    suspend fun moveFileToFolder(fileId: Long, folderId: Long?) {
        fileDao.moveToFolder(fileId, folderId)
    }

    suspend fun toggleFavorite(file: CloudFileEntity) {
        fileDao.setFavorite(file.id, !file.isFavorite)
    }

    suspend fun updateDownloadCache(fileId: Long, path: String?) {
        fileDao.updateDownloadCache(fileId, path, if (path != null) System.currentTimeMillis() else null)
    }

    suspend fun deleteFileRecord(id: Long) = fileDao.deleteById(id)

    suspend fun insertTransfer(task: TransferTaskEntity): Long = transferDao.insertTask(task)

    suspend fun getTransferById(id: Long): TransferTaskEntity? = transferDao.getById(id)

    suspend fun getPendingTransfers(): List<TransferTaskEntity> = transferDao.getPendingTasks()

    suspend fun updateTransfer(task: TransferTaskEntity) = transferDao.updateTask(task)

    suspend fun updateTransferProgress(
        id: Long,
        status: TransferStatus,
        transferredBytes: Long,
        totalBytes: Long,
        speedBytesPerSec: Long,
        etaSeconds: Long,
        errorMessage: String? = null
    ) = transferDao.updateProgress(
        id = id,
        status = status.name,
        transferredBytes = transferredBytes,
        totalBytes = totalBytes,
        speedBytesPerSec = speedBytesPerSec,
        etaSeconds = etaSeconds,
        errorMessage = errorMessage
    )

    suspend fun updateTransferStatus(id: Long, status: TransferStatus, errorMessage: String? = null) =
        transferDao.updateStatus(id, status.name, errorMessage)

    suspend fun deleteTransfer(id: Long) = transferDao.deleteTask(id)

    suspend fun clearFinishedTransfers() = transferDao.clearFinishedTasks()

    suspend fun insertBackupRule(rule: BackupRuleEntity): Long = backupDao.insertRule(rule)

    suspend fun updateBackupRule(rule: BackupRuleEntity) = backupDao.updateRule(rule)

    suspend fun getEnabledBackupRules(): List<BackupRuleEntity> = backupDao.getEnabledRules()

    suspend fun setBackupRuleEnabled(id: Long, enabled: Boolean) = backupDao.setRuleEnabled(id, enabled)

    suspend fun deleteBackupRule(id: Long) = backupDao.deleteRule(id)

    suspend fun insertBackupRun(run: BackupRunEntity): Long = backupDao.insertRun(run)

    suspend fun updateBackupRun(run: BackupRunEntity) = backupDao.updateRun(run)

    suspend fun insertVaultItem(item: VaultItemEntity): Long = vaultDao.insertVaultItem(item)

    suspend fun getVaultItemById(id: Long): VaultItemEntity? = vaultDao.getVaultItemById(id)

    suspend fun findVaultItemByPlaintextSha256(sha256: String): VaultItemEntity? =
        vaultDao.findByPlaintextSha256(sha256)

    suspend fun findVaultItemByTelegramMessage(chatId: Long, messageId: Long): VaultItemEntity? =
        vaultDao.findByTelegramMessage(chatId, messageId)

    suspend fun updateVaultItem(item: VaultItemEntity) = vaultDao.updateVaultItem(item)

    suspend fun deleteVaultItem(id: Long) = vaultDao.deleteVaultItem(id)

    suspend fun logActivity(type: ActivityEventType, title: String, details: String, isError: Boolean = false) {
        activityDao.insertLog(
            ActivityLogEntity(
                eventType = type.name,
                title = title,
                details = details,
                isError = isError
            )
        )
    }

    suspend fun clearActivityLogs() = activityDao.clearLogs()
}
