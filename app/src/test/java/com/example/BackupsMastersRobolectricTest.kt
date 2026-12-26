package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.BackupsDatabase
import com.example.data.local.BackupsRepository
import com.example.data.local.CloudFileEntity
import com.example.data.local.SettingsDataStore
import com.example.restore.ChannelRestoreEngine
import com.example.telegram.CloudBackupMetadata
import com.example.telegram.CloudMetadataCodec
import com.example.telegram.TelegramAuthState
import com.example.telegram.TelegramChannelInfo
import com.example.telegram.TelegramChannelMessage
import com.example.telegram.TelegramConnectionStatus
import com.example.telegram.TelegramFileProgress
import com.example.telegram.TelegramGateway
import com.example.telegram.TelegramUploadedMessage
import com.example.vault.VaultCryptoEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BackupsMastersRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: BackupsDatabase
    private lateinit var repo: BackupsRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, BackupsDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = BackupsRepository(db, SettingsDataStore(context))
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `branding strings match Backups Masters and HAKIM404BD`() {
        assertEquals("Backups Masters", context.getString(R.string.app_name))
        assertEquals("BACKUPS MASTERS", context.getString(R.string.app_brand_display))
        assertEquals("Developed by HAKIM404BD", context.getString(R.string.developer_credit))
    }

    @Test
    fun `PBKDF2 Vault PIN hashing verifies matching PIN and rejects wrong PIN`() {
        val (salt, hash) = VaultCryptoEngine.hashPin("404040".toCharArray())
        assertTrue(VaultCryptoEngine.verifyPin("404040".toCharArray(), salt, hash))
        assertFalse(VaultCryptoEngine.verifyPin("123456".toCharArray(), salt, hash))
    }

    @Test
    fun `Room database tracks app storage stats and detects SHA-256 duplicates`() = runTest {
        val sha = "f".repeat(64)
        repo.insertFile(
            CloudFileEntity(
                displayName = "photo1.jpg",
                originalFilename = "photo1.jpg",
                mimeType = "image/jpeg",
                category = "PHOTOS",
                sizeBytes = 1024L * 500L,
                sha256 = sha,
                telegramChatId = -100123456L,
                telegramMessageId = 42L
            )
        )
        repo.insertFile(
            CloudFileEntity(
                displayName = "clip.mp4",
                originalFilename = "clip.mp4",
                mimeType = "video/mp4",
                category = "VIDEOS",
                sizeBytes = 1024L * 1500L,
                sha256 = "e".repeat(64),
                telegramChatId = -100123456L,
                telegramMessageId = 43L
            )
        )

        val stats = repo.storageStats.first()
        assertEquals(2, stats.totalFiles)
        assertEquals(1, stats.photoCount)
        assertEquals(1, stats.videoCount)
        assertEquals(1024L * 2000L, stats.totalBytes)

        val dup = repo.findDuplicateBySha256(sha, isVault = false)
        assertNotNull(dup)
        assertEquals("photo1.jpg", dup?.displayName)
    }

    @Test
    fun `ChannelRestoreEngine rebuilds regular files and Vault metadata after reinstall`() = runTest {
        val regularCaption = CloudMetadataCodec.encodeCaption(
            CloudBackupMetadata(
                folder = "Documents",
                name = "contract.pdf",
                mime = "application/pdf",
                cat = "PDF",
                size = 50000L,
                sha256 = "1".repeat(64),
                vault = false
            )
        )
        val vaultCaption = CloudMetadataCodec.encodeCaption(
            CloudBackupMetadata(
                folder = "PrivateVault",
                name = "id_scan.jpg",
                mime = "image/jpeg",
                cat = "PHOTOS",
                size = 82000L,
                sha256 = "2".repeat(64),
                vault = true,
                keyFp = "AABBCC112233",
                plainSha256 = "3".repeat(64),
                plainSize = 81000L
            )
        )

        val testGateway = TestChannelHistoryGateway(
            messages = listOf(
                TelegramChannelMessage(-100999L, 101L, 1730000000L, "contract.pdf", "application/pdf", 50000L, 1, "rem_1", regularCaption),
                TelegramChannelMessage(-100999L, 102L, 1730000100L, "id_scan.jpg.bmv", "application/octet-stream", 82000L, 2, "rem_2", vaultCaption),
                TelegramChannelMessage(-100999L, 103L, 1730000200L, "manual_upload.zip", "application/zip", 12000L, 3, "rem_3", "")
            )
        )

        val restoreEngine = ChannelRestoreEngine(repo, testGateway)
        val report = restoreEngine.rebuildLibraryFromChannel(-100999L).getOrThrow()

        assertEquals(3, report.scannedMessages)
        assertEquals(1, report.restoredRegularFiles)
        assertEquals(1, report.restoredVaultItems)
        assertEquals(1, report.unindexedDocuments)

        val vaultList = repo.vaultItems.first()
        assertEquals(1, vaultList.size)
        assertEquals("id_scan.jpg", vaultList.first().originalFilename)
        assertEquals("AABBCC112233", vaultList.first().keyFingerprint)
    }

    private class TestChannelHistoryGateway(
        private val messages: List<TelegramChannelMessage>
    ) : TelegramGateway {
        override val authState: StateFlow<TelegramAuthState> = MutableStateFlow(TelegramAuthState.Ready())
        override val connectionStatus: StateFlow<TelegramConnectionStatus> = MutableStateFlow(TelegramConnectionStatus.READY)
        override val fileProgressEvents: Flow<TelegramFileProgress> = emptyFlow()
        override val lastError: StateFlow<String?> = MutableStateFlow(null)
        override fun start() {}
        override suspend fun submitPhoneNumber(phoneNumber: String) = Result.success(Unit)
        override suspend fun submitAuthCode(code: String) = Result.success(Unit)
        override suspend fun submitPassword(password: String) = Result.success(Unit)
        override suspend fun resendAuthCode() = Result.success(Unit)
        override suspend fun reconnect() = Result.success(Unit)
        override suspend fun logout() = Result.success(Unit)
        override suspend fun loadAvailableChannels() = Result.success(emptyList<TelegramChannelInfo>())
        override suspend fun validateChannelAccess(chatId: Long) = Result.failure<TelegramChannelInfo>(UnsupportedOperationException())
        override suspend fun resolveChannelByInput(input: String) = Result.failure<TelegramChannelInfo>(UnsupportedOperationException())
        override suspend fun uploadDocument(chatId: Long, localFilePath: String, caption: String, onProgress: (Long, Long) -> Unit) =
            Result.failure<TelegramUploadedMessage>(UnsupportedOperationException())
        override suspend fun downloadFile(fileId: Int, remoteFileId: String?, onProgress: (Long, Long) -> Unit) =
            Result.failure<String>(UnsupportedOperationException())
        override suspend fun cancelDownload(fileId: Int) {}
        override suspend fun deleteMessages(chatId: Long, messageIds: List<Long>) = Result.success(Unit)
        override suspend fun fetchChannelMessages(chatId: Long, maxMessages: Int) = Result.success(messages)
        override fun clearError() {}
    }
}
