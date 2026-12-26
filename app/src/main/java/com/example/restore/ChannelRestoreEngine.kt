package com.example.restore

import com.example.data.local.ActivityEventType
import com.example.data.local.BackupsRepository
import com.example.data.local.CloudFileEntity
import com.example.data.local.FileCategory
import com.example.data.local.VaultItemEntity
import com.example.telegram.CloudMetadataCodec
import com.example.telegram.TelegramGateway
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class RestoreReport(
    val scannedMessages: Int,
    val restoredRegularFiles: Int,
    val restoredVaultItems: Int,
    val skippedAlreadyIndexed: Int,
    val unindexedDocuments: Int
)

/**
 * Rebuilds the local Room metadata library, app-managed folders, and Vault index
 * after reinstalling Backups Masters by scanning messages in the owner's reconnected
 * private Telegram channel.
 */
class ChannelRestoreEngine(
    private val repository: BackupsRepository,
    private val telegramGateway: TelegramGateway
) {
    suspend fun rebuildLibraryFromChannel(chatId: Long, maxMessages: Int = 500): Result<RestoreReport> =
        withContext(Dispatchers.IO) {
            if (chatId == 0L) {
                return@withContext Result.failure(IllegalStateException("Connect a private Telegram channel first."))
            }

            val messages = telegramGateway.fetchChannelMessages(chatId, maxMessages)
                .getOrElse { return@withContext Result.failure(it) }

            var restoredRegular = 0
            var restoredVault = 0
            var skipped = 0
            var unindexed = 0

            for (msg in messages) {
                val existingFile = repository.findByTelegramMessage(msg.chatId, msg.messageId)
                if (existingFile != null) {
                    skipped++
                    continue
                }

                val decoded = CloudMetadataCodec.decodeCaption(msg.caption)
                if (decoded != null) {
                    if (decoded.vault) {
                        val existingVault = repository.findVaultItemByTelegramMessage(msg.chatId, msg.messageId)
                        if (existingVault != null) {
                            skipped++
                            continue
                        }
                        val cloudId = repository.insertFile(
                            CloudFileEntity(
                                displayName = decoded.name,
                                originalFilename = decoded.name,
                                mimeType = decoded.mime,
                                category = decoded.cat,
                                sizeBytes = msg.fileSize.takeIf { it > 0L } ?: decoded.size,
                                sha256 = decoded.sha256,
                                telegramChatId = msg.chatId,
                                telegramMessageId = msg.messageId,
                                telegramFileId = msg.fileId,
                                telegramRemoteFileId = msg.remoteFileId,
                                uploadedAt = msg.dateEpochSeconds * 1000L,
                                isEncryptedVault = true,
                                vaultKeyFingerprint = decoded.keyFp
                            )
                        )
                        repository.insertVaultItem(
                            VaultItemEntity(
                                cloudFileId = cloudId,
                                originalFilename = decoded.name,
                                mimeType = decoded.mime,
                                category = decoded.cat,
                                originalSizeBytes = decoded.plainSize ?: msg.fileSize,
                                encryptedSizeBytes = msg.fileSize.takeIf { it > 0L } ?: decoded.size,
                                sha256Plaintext = decoded.plainSha256 ?: decoded.sha256,
                                sha256Ciphertext = decoded.sha256,
                                keyFingerprint = decoded.keyFp ?: "UNKNOWN",
                                telegramChatId = msg.chatId,
                                telegramMessageId = msg.messageId,
                                telegramRemoteFileId = msg.remoteFileId,
                                createdAt = msg.dateEpochSeconds * 1000L
                            )
                        )
                        restoredVault++
                    } else {
                        val folderId = repository.getOrCreateFolderByName(decoded.folder.ifBlank { "Documents" })
                        repository.insertFile(
                            CloudFileEntity(
                                folderId = folderId,
                                displayName = decoded.name,
                                originalFilename = decoded.name,
                                mimeType = decoded.mime,
                                category = decoded.cat,
                                sizeBytes = msg.fileSize.takeIf { it > 0L } ?: decoded.size,
                                sha256 = decoded.sha256,
                                telegramChatId = msg.chatId,
                                telegramMessageId = msg.messageId,
                                telegramFileId = msg.fileId,
                                telegramRemoteFileId = msg.remoteFileId,
                                uploadedAt = msg.dateEpochSeconds * 1000L,
                                isEncryptedVault = false
                            )
                        )
                        restoredRegular++
                    }
                } else {
                    // Recover non-tagged Telegram documents into an "Imported" folder
                    val category = FileCategory.fromMimeAndName(msg.mimeType, msg.fileName)
                    val importedFolderId = repository.getOrCreateFolderByName("Channel Imports")
                    repository.insertFile(
                        CloudFileEntity(
                            folderId = importedFolderId,
                            displayName = msg.fileName,
                            originalFilename = msg.fileName,
                            mimeType = msg.mimeType,
                            category = category.name,
                            sizeBytes = msg.fileSize,
                            sha256 = "tg_${msg.chatId}_${msg.messageId}",
                            telegramChatId = msg.chatId,
                            telegramMessageId = msg.messageId,
                            telegramFileId = msg.fileId,
                            telegramRemoteFileId = msg.remoteFileId,
                            uploadedAt = msg.dateEpochSeconds * 1000L,
                            isEncryptedVault = false
                        )
                    )
                    unindexed++
                }
            }

            repository.settings.updateLastSyncTime()
            val report = RestoreReport(
                scannedMessages = messages.size,
                restoredRegularFiles = restoredRegular,
                restoredVaultItems = restoredVault,
                skippedAlreadyIndexed = skipped,
                unindexedDocuments = unindexed
            )
            repository.logActivity(
                ActivityEventType.RESTORE,
                "Channel index rebuilt",
                "Scanned ${report.scannedMessages} messages: +${report.restoredRegularFiles} files, +${report.restoredVaultItems} Vault items, +${report.unindexedDocuments} imports."
            )
            Result.success(report)
        }
}
