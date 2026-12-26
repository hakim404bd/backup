package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface FolderDao {
    @Query("SELECT * FROM folders ORDER BY isSystemFolder DESC, name ASC")
    fun observeAllFolders(): Flow<List<FolderEntity>>

    @Query("SELECT * FROM folders WHERE id = :id LIMIT 1")
    suspend fun getFolderById(id: Long): FolderEntity?

    @Query("SELECT * FROM folders WHERE name = :name LIMIT 1")
    suspend fun getFolderByName(name: String): FolderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFolder(folder: FolderEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertFolders(folders: List<FolderEntity>)

    @Query("DELETE FROM folders WHERE id = :id AND isSystemFolder = 0")
    suspend fun deleteCustomFolder(id: Long)
}

@Dao
interface CloudFileDao {
    @Query("SELECT * FROM cloud_files WHERE isEncryptedVault = 0 AND isDeletedRemote = 0 ORDER BY uploadedAt DESC")
    fun observeRegularFiles(): Flow<List<CloudFileEntity>>

    @Query("SELECT * FROM cloud_files WHERE isEncryptedVault = 0 AND isDeletedRemote = 0 ORDER BY uploadedAt DESC LIMIT :limit")
    fun observeRecentUploads(limit: Int = 10): Flow<List<CloudFileEntity>>

    @Query("SELECT * FROM cloud_files WHERE isFavorite = 1 AND isEncryptedVault = 0 AND isDeletedRemote = 0 ORDER BY uploadedAt DESC")
    fun observeFavorites(): Flow<List<CloudFileEntity>>

    @Query("SELECT * FROM cloud_files WHERE id = :id LIMIT 1")
    suspend fun getFileById(id: Long): CloudFileEntity?

    @Query("SELECT * FROM cloud_files WHERE sha256 = :sha256 AND isEncryptedVault = :isVault AND isDeletedRemote = 0 LIMIT 1")
    suspend fun findBySha256(sha256: String, isVault: Boolean): CloudFileEntity?

    @Query("SELECT * FROM cloud_files WHERE telegramChatId = :chatId AND telegramMessageId = :messageId LIMIT 1")
    suspend fun findByTelegramMessage(chatId: Long, messageId: Long): CloudFileEntity?

    @Query(
        """
        SELECT
            COALESCE(SUM(sizeBytes), 0) AS totalBytes,
            COUNT(*) AS totalFiles,
            COALESCE(SUM(CASE WHEN category = 'PHOTOS' THEN 1 ELSE 0 END), 0) AS photoCount,
            COALESCE(SUM(CASE WHEN category = 'VIDEOS' THEN 1 ELSE 0 END), 0) AS videoCount,
            COALESCE(SUM(CASE WHEN category IN ('DOCUMENTS', 'PDF', 'WORD', 'EXCEL', 'POWERPOINT') THEN 1 ELSE 0 END), 0) AS documentCount,
            COALESCE(SUM(CASE WHEN category IN ('AUDIO', 'MUSIC') THEN 1 ELSE 0 END), 0) AS audioCount,
            COALESCE(SUM(CASE WHEN isEncryptedVault = 1 THEN 1 ELSE 0 END), 0) AS vaultCount
        FROM cloud_files
        WHERE isDeletedRemote = 0
        """
    )
    fun observeStorageStats(): Flow<StorageStatsProjection>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFile(file: CloudFileEntity): Long

    @Update
    suspend fun updateFile(file: CloudFileEntity)

    @Query("UPDATE cloud_files SET displayName = :newName WHERE id = :id")
    suspend fun renameMetadata(id: Long, newName: String)

    @Query("UPDATE cloud_files SET folderId = :folderId WHERE id = :id")
    suspend fun moveToFolder(id: Long, folderId: Long?)

    @Query("UPDATE cloud_files SET isFavorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean)

    @Query("UPDATE cloud_files SET cachedLocalPath = :path, downloadedAt = :downloadedAt WHERE id = :id")
    suspend fun updateDownloadCache(id: Long, path: String?, downloadedAt: Long?)

    @Query("DELETE FROM cloud_files WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM cloud_files")
    suspend fun clearAll()
}

@Dao
interface TransferTaskDao {
    @Query("SELECT * FROM transfer_tasks ORDER BY updatedAt DESC")
    fun observeAllTransfers(): Flow<List<TransferTaskEntity>>

    @Query("SELECT * FROM transfer_tasks WHERE direction = :direction ORDER BY updatedAt DESC")
    fun observeTransfersByDirection(direction: String): Flow<List<TransferTaskEntity>>

    @Query("SELECT * FROM transfer_tasks WHERE status IN ('QUEUED', 'RUNNING') ORDER BY createdAt ASC")
    fun observeActiveTransfers(): Flow<List<TransferTaskEntity>>

    @Query("SELECT * FROM transfer_tasks WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): TransferTaskEntity?

    @Query("SELECT * FROM transfer_tasks WHERE status IN ('QUEUED', 'RUNNING') ORDER BY createdAt ASC")
    suspend fun getPendingTasks(): List<TransferTaskEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTask(task: TransferTaskEntity): Long

    @Update
    suspend fun updateTask(task: TransferTaskEntity)

    @Query(
        """
        UPDATE transfer_tasks
        SET status = :status, transferredBytes = :transferredBytes, totalBytes = :totalBytes,
            speedBytesPerSec = :speedBytesPerSec, etaSeconds = :etaSeconds,
            errorMessage = :errorMessage, updatedAt = :updatedAt
        WHERE id = :id
        """
    )
    suspend fun updateProgress(
        id: Long,
        status: String,
        transferredBytes: Long,
        totalBytes: Long,
        speedBytesPerSec: Long,
        etaSeconds: Long,
        errorMessage: String?,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("UPDATE transfer_tasks SET status = :status, errorMessage = :errorMessage, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String, errorMessage: String? = null, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM transfer_tasks WHERE id = :id")
    suspend fun deleteTask(id: Long)

    @Query("DELETE FROM transfer_tasks WHERE status IN ('COMPLETED', 'CANCELLED')")
    suspend fun clearFinishedTasks()
}

@Dao
interface BackupDao {
    @Query("SELECT * FROM backup_rules ORDER BY mode ASC, name ASC")
    fun observeRules(): Flow<List<BackupRuleEntity>>

    @Query("SELECT * FROM backup_rules WHERE isEnabled = 1")
    suspend fun getEnabledRules(): List<BackupRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRule(rule: BackupRuleEntity): Long

    @Update
    suspend fun updateRule(rule: BackupRuleEntity)

    @Query("UPDATE backup_rules SET isEnabled = :enabled WHERE id = :id")
    suspend fun setRuleEnabled(id: Long, enabled: Boolean)

    @Query("DELETE FROM backup_rules WHERE id = :id")
    suspend fun deleteRule(id: Long)

    @Query("SELECT * FROM backup_runs ORDER BY startedAt DESC LIMIT 50")
    fun observeRuns(): Flow<List<BackupRunEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRun(run: BackupRunEntity): Long

    @Update
    suspend fun updateRun(run: BackupRunEntity)
}

@Dao
interface VaultDao {
    @Query("SELECT * FROM vault_items ORDER BY createdAt DESC")
    fun observeVaultItems(): Flow<List<VaultItemEntity>>

    @Query("SELECT * FROM vault_items WHERE id = :id LIMIT 1")
    suspend fun getVaultItemById(id: Long): VaultItemEntity?

    @Query("SELECT * FROM vault_items WHERE sha256Plaintext = :sha256 LIMIT 1")
    suspend fun findByPlaintextSha256(sha256: String): VaultItemEntity?

    @Query("SELECT * FROM vault_items WHERE telegramChatId = :chatId AND telegramMessageId = :messageId LIMIT 1")
    suspend fun findByTelegramMessage(chatId: Long, messageId: Long): VaultItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVaultItem(item: VaultItemEntity): Long

    @Update
    suspend fun updateVaultItem(item: VaultItemEntity)

    @Query("DELETE FROM vault_items WHERE id = :id")
    suspend fun deleteVaultItem(id: Long)
}

@Dao
interface ActivityLogDao {
    @Query("SELECT * FROM activity_logs ORDER BY timestamp DESC LIMIT 100")
    fun observeRecentActivity(): Flow<List<ActivityLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: ActivityLogEntity): Long

    @Query("DELETE FROM activity_logs")
    suspend fun clearLogs()
}
