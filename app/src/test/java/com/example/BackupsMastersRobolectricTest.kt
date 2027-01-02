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

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import com.example.di.AppContainer
import com.example.telegram.TdLibTelegramGateway
import com.example.ui.MainViewModel
import com.example.ui.screens.TelegramPhoneLoginFlow
import com.example.ui.theme.BackupsMastersTheme
import org.junit.Rule

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BackupsMastersRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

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

    @Test
    fun `TdLibTelegramGateway formats clear actionable auth and API errors`() {
        val gateway = TdLibTelegramGateway(context)
        assertTrue(gateway.formatTdError(400, "API_ID_INVALID").contains("API ID"))
        assertTrue(gateway.formatTdError(400, "PHONE_NUMBER_INVALID").contains("Invalid phone number"))
        assertTrue(gateway.formatTdError(400, "PHONE_CODE_INVALID").contains("Incorrect verification code"))
        assertTrue(gateway.formatTdError(400, "PHONE_CODE_EXPIRED").contains("expired"))
        assertTrue(gateway.formatTdError(400, "PASSWORD_HASH_INVALID").contains("two-step"))
        assertTrue(gateway.formatTdError(429, "FLOOD_WAIT_60").contains("rate limit"))
    }

    @Test
    fun `phone formatting avoids duplicate country code and OTP extractor parses full pasted messages`() {
        assertEquals("+8801712345678", com.example.ui.screens.formatFullPhoneNumber("+880", "01712345678"))
        assertEquals("+8801712345678", com.example.ui.screens.formatFullPhoneNumber("+880", "8801712345678"))
        assertEquals("+8801712345678", com.example.ui.screens.formatFullPhoneNumber("+880", "+880 1712-345678"))
        assertEquals("+971589391569", com.example.ui.screens.formatFullPhoneNumber("+971", "0589391569"))
        assertEquals("54321", com.example.ui.screens.extractOtpDigits("Login code: 54321. Do not give this code to anyone.", 5))
        assertEquals("54321", com.example.ui.screens.extractOtpDigits("54-321", 5))
    }

    @Test
    fun `auto country detection resolves network, SIM, timezone, and locale cleanly`() {
        val aeIdx = com.example.ui.screens.resolveCountryIndexFromHints("ae", "bd", "Asia/Dhaka", "US")
        assertEquals("+971", com.example.ui.screens.countryDialOptions[aeIdx].dialCode)

        val bdIdx = com.example.ui.screens.resolveCountryIndexFromHints("", "bd", "UTC", "US")
        assertEquals("+880", com.example.ui.screens.countryDialOptions[bdIdx].dialCode)

        val saIdx = com.example.ui.screens.resolveCountryIndexFromHints("", "", "Asia/Riyadh", "US")
        assertEquals("+966", com.example.ui.screens.countryDialOptions[saIdx].dialCode)

        val inIdx = com.example.ui.screens.resolveCountryIndexFromHints("", "", "UTC", "IN")
        assertEquals("+91", com.example.ui.screens.countryDialOptions[inIdx].dialCode)
    }

    @Test
    fun `TelegramConfigProvider recovers swapped credentials and persists runtime fallback`() {
        val sampleHash = "a1b2c3d4e5f60718293a4b5c6d7e8f90"
        val swapped = com.example.telegram.TelegramConfigProvider.validatePair(sampleHash, "12345678")
        assertTrue(swapped is com.example.telegram.TelegramConfigCheckResult.Valid)
        val creds = (swapped as com.example.telegram.TelegramConfigCheckResult.Valid).credentials
        assertEquals(12345678, creds.apiId)
        assertEquals(sampleHash, creds.apiHash)

        com.example.telegram.TelegramConfigProvider.saveRuntimeCredentials(context, "12345678", sampleHash)
        com.example.telegram.TelegramConfigProvider.loadRuntimeOverrides(context)
        val fallback = com.example.telegram.TelegramConfigProvider.checkCredentials("YOUR_TELEGRAM_API_ID", "YOUR_TELEGRAM_API_HASH")
        assertTrue(fallback is com.example.telegram.TelegramConfigCheckResult.Valid)
        com.example.telegram.TelegramConfigProvider.clearRuntimeCredentials(context)
    }

    @Test
    fun `TelegramPhoneLoginFlow shows About App on Welcome, gates Send Code, and auto-submits full pasted OTP`() {
        val fakeGateway = AuthFlowTestGateway()
        val container = AppContainer(context, telegramGatewayOverride = fakeGateway)
        val viewModel = MainViewModel(container)

        composeRule.setContent {
            BackupsMastersTheme(darkTheme = false) {
                TelegramPhoneLoginFlow(viewModel = viewModel)
            }
        }

        // Step 1 Welcome: About Backups Masters card is visible and expands
        composeRule.onNodeWithTag("welcome_about_app_card")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("welcome_about_app_details")
            .performScrollTo()
            .assertIsDisplayed()

        // Step 1 -> Step 2 (pinned bottom CTA is directly visible without scrolling)
        composeRule.onNodeWithTag("telegram_welcome_connect_button")
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()

        // While TDLib is still Initializing, Send Code must stay DISABLED even after typing a phone number
        composeRule.onNodeWithTag("telegram_phone_input")
            .performScrollTo()
            .performTextInput("01712345678")
        composeRule.onNodeWithTag("telegram_tdlib_initializing_status")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("telegram_send_code_button")
            .assertIsDisplayed()
            .assertIsNotEnabled()

        // Missing credentials must also keep Send Code DISABLED and show clear banner
        fakeGateway.emitAuthState(TelegramAuthState.MissingCredentials("Build secrets missing"))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("telegram_send_code_button")
            .assertIsDisplayed()
            .assertIsNotEnabled()
        composeRule.onNodeWithText("Telegram API Credentials Required")
            .performScrollTo()
            .assertIsDisplayed()

        // Once TDLib finishes initialization -> WaitingForPhone -> Send Code becomes ENABLED
        fakeGateway.emitAuthState(TelegramAuthState.WaitingForPhone)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("telegram_tdlib_ready_status")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("telegram_send_code_button")
            .assertIsDisplayed()
            .assertIsEnabled()

        // Submit phone -> transitions to OTP step
        val expectedDial = com.example.ui.screens.countryDialOptions[
            com.example.ui.screens.detectDefaultCountryIndex(context)
        ].dialCode
        composeRule.onNodeWithTag("telegram_send_code_button")
            .performClick()
        composeRule.waitForIdle()
        assertEquals("${expectedDial}1712345678", fakeGateway.lastPhone)
        composeRule.onNodeWithTag("telegram_code_input")
            .performScrollTo()
            .assertIsDisplayed()

        // Wrong 5-digit OTP auto-submits immediately, shows inline error, and auto-clears for retry
        composeRule.onNodeWithTag("telegram_code_input").performTextInput("00000")
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Incorrect verification code. Please double-check and try again.")
            .performScrollTo()
            .assertIsDisplayed()

        // Pasting full Telegram OTP message extracts 5 digits and auto-submits straight into 2FA step!
        fakeGateway.acceptNextCode = true
        composeRule.onNodeWithTag("telegram_code_input").performTextInput("Login code: 12345.")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("telegram_password_input")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("telegram_password_visibility_toggle")
            .assertIsDisplayed()
            .performClick()

        // Submit 2FA password -> Ready
        composeRule.onNodeWithTag("telegram_password_input").performTextInput("my-secret-2fa")
        composeRule.onNodeWithTag("telegram_verify_password_button")
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()
        assertTrue(viewModel.telegramAuthState.value is TelegramAuthState.Ready)
    }

    @Test
    fun `pressing keyboard Enter after typing phone number submits and opens OTP step`() {
        val fakeGateway = AuthFlowTestGateway()
        fakeGateway.emitAuthState(TelegramAuthState.WaitingForPhone)
        val container = AppContainer(context, telegramGatewayOverride = fakeGateway)
        val viewModel = MainViewModel(container)

        composeRule.setContent {
            BackupsMastersTheme(darkTheme = false) {
                TelegramPhoneLoginFlow(viewModel = viewModel)
            }
        }

        composeRule.onNodeWithTag("telegram_welcome_connect_button")
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("telegram_phone_input")
            .performScrollTo()
            .performTextInput("01712345678")
        composeRule.waitForIdle()

        // Inline submit arrow is visible alongside the Send code button
        composeRule.onNodeWithTag("telegram_phone_inline_send_button").assertIsDisplayed()

        // Pressing keyboard Done / Enter submits the formatted phone number directly
        val expectedDial = com.example.ui.screens.countryDialOptions[
            com.example.ui.screens.detectDefaultCountryIndex(context)
        ].dialCode
        composeRule.onNodeWithTag("telegram_phone_input").performImeAction()
        composeRule.waitForIdle()

        assertEquals("${expectedDial}1712345678", fakeGateway.lastPhone)
        composeRule.onNodeWithTag("telegram_code_input")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun `QR code sign-in renders matrix and switches cleanly back to phone and handles UnsupportedAuth`() {
        val fakeGateway = AuthFlowTestGateway()
        fakeGateway.emitAuthState(TelegramAuthState.WaitingForPhone)
        val container = AppContainer(context, telegramGatewayOverride = fakeGateway)
        val viewModel = MainViewModel(container)

        composeRule.setContent {
            BackupsMastersTheme(darkTheme = false) {
                TelegramPhoneLoginFlow(viewModel = viewModel)
            }
        }

        composeRule.onNodeWithTag("telegram_welcome_connect_button").performClick()
        composeRule.waitForIdle()

        // Switch to QR code login
        composeRule.onNodeWithTag("telegram_use_qr_button")
            .assertIsDisplayed()
            .assertIsEnabled()
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("telegram_qr_code_canvas")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("telegram_qr_confirm_button")
            .assertIsDisplayed()
            .assertIsEnabled()

        // Return to phone sign-in
        composeRule.onNodeWithTag("telegram_qr_use_phone_button")
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("telegram_phone_input")
            .performScrollTo()
            .assertIsDisplayed()

        // Unsupported registration state shows clear message and returns to phone login
        fakeGateway.emitAuthState(TelegramAuthState.UnsupportedAuth(isRegistration = true))
        composeRule.waitForIdle()
        composeRule.onNodeWithText("No Telegram account yet")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("telegram_unsupported_change_number_button")
            .assertIsDisplayed()
            .performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("telegram_phone_input")
            .performScrollTo()
            .assertIsDisplayed()
    }

    private class AuthFlowTestGateway : TelegramGateway {
        private val _authState = MutableStateFlow<TelegramAuthState>(TelegramAuthState.Initializing)
        override val authState: StateFlow<TelegramAuthState> = _authState
        override val connectionStatus: StateFlow<TelegramConnectionStatus> = MutableStateFlow(TelegramConnectionStatus.CONNECTING)
        override val fileProgressEvents: Flow<TelegramFileProgress> = emptyFlow()
        private val _lastError = MutableStateFlow<String?>(null)
        override val lastError: StateFlow<String?> = _lastError

        var lastPhone: String? = null
        var acceptNextCode: Boolean = false

        fun emitAuthState(state: TelegramAuthState) {
            _authState.value = state
        }

        override fun start() {}

        override suspend fun submitPhoneNumber(phoneNumber: String): Result<Unit> {
            lastPhone = phoneNumber
            _lastError.value = null
            _authState.value = TelegramAuthState.WaitingForCode(phoneNumber, 5, "your Telegram app")
            return Result.success(Unit)
        }

        override suspend fun requestQrCode(): Result<Unit> {
            _lastError.value = null
            _authState.value = TelegramAuthState.WaitingForQrConfirmation("tg://login?token=TEST_QR_TOKEN_12345")
            return Result.success(Unit)
        }

        override suspend fun leaveQrCodeAndUsePhone(): Result<Unit> {
            _lastError.value = null
            _authState.value = TelegramAuthState.WaitingForPhone
            return Result.success(Unit)
        }

        override suspend fun startOverAuth(): Result<Unit> {
            _lastError.value = null
            _authState.value = TelegramAuthState.WaitingForPhone
            return Result.success(Unit)
        }

        override suspend fun submitAuthCode(code: String): Result<Unit> {
            return if (acceptNextCode) {
                _lastError.value = null
                _authState.value = TelegramAuthState.WaitingForPassword("owner hint")
                Result.success(Unit)
            } else {
                val err = "Incorrect verification code. Please double-check and try again."
                _lastError.value = err
                Result.failure(IllegalStateException(err))
            }
        }

        override suspend fun submitPassword(password: String): Result<Unit> {
            _lastError.value = null
            _authState.value = TelegramAuthState.Ready(
                userId = 404L,
                displayName = "Hakim",
                username = "hakim404bd",
                phoneMasked = "••••5678"
            )
            return Result.success(Unit)
        }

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
        override suspend fun fetchChannelMessages(chatId: Long, maxMessages: Int) = Result.success(emptyList<TelegramChannelMessage>())
        override fun clearError() {
            _lastError.value = null
        }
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
