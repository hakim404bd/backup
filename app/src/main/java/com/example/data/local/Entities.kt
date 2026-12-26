package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class FileCategory(val label: String) {
    PHOTOS("Photos"),
    VIDEOS("Videos"),
    MUSIC("Music"),
    AUDIO("Audio"),
    DOCUMENTS("Documents"),
    PDF("PDF"),
    WORD("Word"),
    EXCEL("Excel"),
    POWERPOINT("PowerPoint"),
    ZIP("ZIP"),
    RAR("RAR"),
    APK("APK"),
    DOWNLOADS("Downloads"),
    WHATSAPP("WhatsApp Media"),
    OTHER("Other");

    companion object {
        fun fromMimeAndName(mimeType: String, fileName: String, sourceHint: String = ""): FileCategory {
            val lowerName = fileName.lowercase()
            val lowerMime = mimeType.lowercase()
            val lowerHint = sourceHint.lowercase()

            if (lowerHint.contains("whatsapp")) return WHATSAPP
            if (lowerName.endsWith(".apk") || lowerMime == "application/vnd.android.package-archive") return APK
            if (lowerName.endsWith(".pdf") || lowerMime == "application/pdf") return PDF
            if (lowerName.endsWith(".doc") || lowerName.endsWith(".docx") || lowerMime.contains("word")) return WORD
            if (lowerName.endsWith(".xls") || lowerName.endsWith(".xlsx") || lowerName.endsWith(".csv") || lowerMime.contains("sheet") || lowerMime.contains("excel")) return EXCEL
            if (lowerName.endsWith(".ppt") || lowerName.endsWith(".pptx") || lowerMime.contains("presentation") || lowerMime.contains("powerpoint")) return POWERPOINT
            if (lowerName.endsWith(".zip") || lowerName.endsWith(".7z") || lowerName.endsWith(".tar") || lowerName.endsWith(".gz")) return ZIP
            if (lowerName.endsWith(".rar")) return RAR
            if (lowerMime.startsWith("image/") || lowerName.endsWith(".jpg") || lowerName.endsWith(".jpeg") || lowerName.endsWith(".png") || lowerName.endsWith(".webp") || lowerName.endsWith(".heic")) return PHOTOS
            if (lowerMime.startsWith("video/") || lowerName.endsWith(".mp4") || lowerName.endsWith(".mkv") || lowerName.endsWith(".mov") || lowerName.endsWith(".webm")) return VIDEOS
            if (lowerName.endsWith(".mp3") || lowerName.endsWith(".flac") || lowerName.endsWith(".m4a") || lowerName.endsWith(".ogg") || lowerMime == "audio/mpeg" || lowerMime == "audio/flac") return MUSIC
            if (lowerMime.startsWith("audio/") || lowerName.endsWith(".wav") || lowerName.endsWith(".aac") || lowerName.endsWith(".opus")) return AUDIO
            if (lowerHint.contains("download")) return DOWNLOADS
            if (lowerMime.startsWith("text/") || lowerName.endsWith(".txt") || lowerName.endsWith(".md") || lowerName.endsWith(".json") || lowerName.endsWith(".xml")) return DOCUMENTS
            return OTHER
        }
    }
}

enum class TransferDirection { UPLOAD, DOWNLOAD }

enum class TransferStatus { QUEUED, RUNNING, PAUSED, COMPLETED, FAILED, CANCELLED }

enum class BackupMode(val label: String) {
    STANDARD("Standard Backup"),
    ROOT("Root Backup"),
    FULL_SELECTED("Full Selected Backup")
}

enum class ActivityEventType { AUTH, UPLOAD, DOWNLOAD, BACKUP, VAULT, ROOT, RESTORE, DELETE, ERROR }

@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val parentId: Long? = null,
    val isSystemFolder: Boolean = false,
    val iconKey: String = "folder",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "cloud_files",
    indices = [
        Index(value = ["sha256"]),
        Index(value = ["folderId"]),
        Index(value = ["telegramMessageId"])
    ]
)
data class CloudFileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val folderId: Long? = null,
    val displayName: String,
    val originalFilename: String,
    val localUri: String? = null,
    val cachedLocalPath: String? = null,
    val mimeType: String,
    val category: String,
    val sizeBytes: Long,
    val sha256: String,
    val telegramChatId: Long = 0L,
    val telegramMessageId: Long = 0L,
    val telegramFileId: Int = 0,
    val telegramRemoteFileId: String? = null,
    val uploadedAt: Long = System.currentTimeMillis(),
    val downloadedAt: Long? = null,
    val lastModifiedLocal: Long = 0L,
    val isFavorite: Boolean = false,
    val isEncryptedVault: Boolean = false,
    val vaultKeyFingerprint: String? = null,
    val isDeletedRemote: Boolean = false
)

@Entity(
    tableName = "transfer_tasks",
    indices = [Index(value = ["status"]), Index(value = ["direction"])]
)
data class TransferTaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fileId: Long? = null,
    val fileName: String,
    val localUri: String? = null,
    val destinationPath: String? = null,
    val mimeType: String = "application/octet-stream",
    val direction: String,
    val status: String,
    val totalBytes: Long = 0L,
    val transferredBytes: Long = 0L,
    val speedBytesPerSec: Long = 0L,
    val etaSeconds: Long = -1L,
    val errorMessage: String? = null,
    val telegramChatId: Long = 0L,
    val telegramMessageId: Long = 0L,
    val telegramFileId: Int = 0,
    val isVaultEncrypted: Boolean = false,
    val folderId: Long? = null,
    val sha256: String? = null,
    val retryCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "backup_rules")
data class BackupRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val categoryKey: String,
    val mode: String = BackupMode.STANDARD.name,
    val treeUriOrPath: String,
    val isEnabled: Boolean = true,
    val lastScanAt: Long? = null,
    val lastBackupAt: Long? = null,
    val filesBackedUpCount: Int = 0,
    val totalBackedUpBytes: Long = 0L
)

@Entity(tableName = "backup_runs")
data class BackupRunEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startedAt: Long = System.currentTimeMillis(),
    val finishedAt: Long? = null,
    val mode: String = BackupMode.STANDARD.name,
    val status: String = "RUNNING",
    val scannedCount: Int = 0,
    val uploadedCount: Int = 0,
    val skippedDuplicatesCount: Int = 0,
    val failedCount: Int = 0,
    val inaccessiblePathsSummary: String = "",
    val bytesUploaded: Long = 0L,
    val summaryMessage: String = ""
)

@Entity(
    tableName = "vault_items",
    indices = [Index(value = ["cloudFileId"]), Index(value = ["sha256Plaintext"])]
)
data class VaultItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val cloudFileId: Long? = null,
    val originalFilename: String,
    val mimeType: String,
    val category: String,
    val originalSizeBytes: Long,
    val encryptedSizeBytes: Long,
    val sha256Plaintext: String,
    val sha256Ciphertext: String,
    val encryptedLocalPath: String? = null,
    val keyFingerprint: String,
    val headerVersion: Int = 1,
    val telegramChatId: Long = 0L,
    val telegramMessageId: Long = 0L,
    val telegramRemoteFileId: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val lastAccessedAt: Long? = null
)

@Entity(
    tableName = "activity_logs",
    indices = [Index(value = ["timestamp"])]
)
data class ActivityLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val eventType: String,
    val title: String,
    val details: String,
    val isError: Boolean = false
)

data class StorageStatsProjection(
    val totalBytes: Long = 0L,
    val totalFiles: Int = 0,
    val photoCount: Int = 0,
    val videoCount: Int = 0,
    val documentCount: Int = 0,
    val audioCount: Int = 0,
    val vaultCount: Int = 0
)
