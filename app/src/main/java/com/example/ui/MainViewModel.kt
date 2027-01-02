package com.example.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.ActivityEventType
import com.example.data.local.ActivityLogEntity
import com.example.data.local.AppSettings
import com.example.data.local.BackupMode
import com.example.data.local.BackupRuleEntity
import com.example.data.local.BackupRunEntity
import com.example.data.local.CloudFileEntity
import com.example.data.local.FolderEntity
import com.example.data.local.StorageStatsProjection
import com.example.data.local.TransferTaskEntity
import com.example.data.local.VaultItemEntity
import com.example.di.AppContainer
import com.example.restore.RestoreReport
import com.example.root.RootDirectoryEntry
import com.example.root.RootEnvironmentStatus
import com.example.root.RootManager
import com.example.telegram.TelegramAuthState
import com.example.telegram.TelegramChannelInfo
import com.example.telegram.TelegramConnectionStatus
import com.example.vault.VaultLockState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

data class MediaPlaybackRequest(
    val title: String,
    val localPath: String,
    val mimeType: String,
    val sizeBytes: Long,
    val isAudioOnly: Boolean
)

class MainViewModel(
    private val container: AppContainer
) : ViewModel() {

    private val repo = container.repository
    val telegramGateway = container.telegramGateway
    val vaultManager = container.vaultManager
    val rootManager = container.rootManager
    val transferManager = container.transferManager
    val mediaCacheManager = container.mediaCacheManager

    val settings: StateFlow<AppSettings> = repo.settings.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    val storageStats: StateFlow<StorageStatsProjection> = repo.storageStats
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StorageStatsProjection())

    val folders: StateFlow<List<FolderEntity>> = repo.folders
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val regularFiles: StateFlow<List<CloudFileEntity>> = repo.regularFiles
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentUploads: StateFlow<List<CloudFileEntity>> = repo.recentUploads
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allTransfers: StateFlow<List<TransferTaskEntity>> = repo.allTransfers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activeTransfers: StateFlow<List<TransferTaskEntity>> = repo.activeTransfers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val backupRules: StateFlow<List<BackupRuleEntity>> = repo.backupRules
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val backupRuns: StateFlow<List<BackupRunEntity>> = repo.backupRuns
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val vaultItems: StateFlow<List<VaultItemEntity>> = repo.vaultItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentActivity: StateFlow<List<ActivityLogEntity>> = repo.recentActivity
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val telegramAuthState: StateFlow<TelegramAuthState> = telegramGateway.authState
    val telegramConnectionStatus: StateFlow<TelegramConnectionStatus> = telegramGateway.connectionStatus
    val telegramLastError: StateFlow<String?> = telegramGateway.lastError
    val vaultLockState: StateFlow<VaultLockState> = vaultManager.lockState
    val rootStatus: StateFlow<RootEnvironmentStatus> = rootManager.status
    val isNetworkAvailable: StateFlow<Boolean> = transferManager.isNetworkAvailable

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _availableChannels = MutableStateFlow<List<TelegramChannelInfo>>(emptyList())
    val availableChannels: StateFlow<List<TelegramChannelInfo>> = _availableChannels.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _lastRestoreReport = MutableStateFlow<RestoreReport?>(null)
    val lastRestoreReport: StateFlow<RestoreReport?> = _lastRestoreReport.asStateFlow()

    private val _generatedRecoveryKey = MutableStateFlow<String?>(null)
    val generatedRecoveryKey: StateFlow<String?> = _generatedRecoveryKey.asStateFlow()

    private val _rootBrowsePath = MutableStateFlow(RootManager.recommendedUserDirectories.first())
    val rootBrowsePath: StateFlow<String> = _rootBrowsePath.asStateFlow()

    private val _rootEntries = MutableStateFlow<List<RootDirectoryEntry>>(emptyList())
    val rootEntries: StateFlow<List<RootDirectoryEntry>> = _rootEntries.asStateFlow()

    private val _cacheSizeBytes = MutableStateFlow(0L)
    val cacheSizeBytes: StateFlow<Long> = _cacheSizeBytes.asStateFlow()

    private val _activeMedia = MutableStateFlow<MediaPlaybackRequest?>(null)
    val activeMedia: StateFlow<MediaPlaybackRequest?> = _activeMedia.asStateFlow()

    private val _appUnlocked = MutableStateFlow(false)
    val appUnlocked: StateFlow<Boolean> = _appUnlocked.asStateFlow()

    private val _selectedFilesCategory = MutableStateFlow("ALL")
    val selectedFilesCategory: StateFlow<String> = _selectedFilesCategory.asStateFlow()

    fun setFilesCategoryFilter(category: String) {
        _selectedFilesCategory.value = category
    }

    init {
        viewModelScope.launch {
            vaultManager.refreshLockState()
            rootManager.detectEnvironment()
            refreshCacheSize()
        }
    }

    fun postMessage(msg: String) {
        _snackbarMessage.value = msg
    }

    fun consumeMessage() {
        _snackbarMessage.value = null
    }

    fun markAppUnlocked() {
        _appUnlocked.value = true
    }

    fun lockForBackground() {
        vaultManager.lock("App moved to background")
        if (settings.value.appLockEnabled) {
            _appUnlocked.value = false
        }
    }

    // --- Telegram Auth & Channel ---
    fun ensureTelegramInitialized() {
        telegramGateway.retryInitialization()
    }

    fun clearTelegramError() {
        telegramGateway.clearError()
    }

    fun saveTelegramApiCredentials(apiId: String, apiHash: String) {
        telegramGateway.updateCredentialsAndStart(apiId, apiHash)
            .onSuccess { postMessage("Telegram API credentials saved. Initializing TDLib…") }
            .onFailure { postMessage(it.message ?: "Invalid Telegram API credentials.") }
    }

    fun submitPhone(phone: String) = viewModelScope.launch {
        _isBusy.value = true
        telegramGateway.submitPhoneNumber(phone)
            .onSuccess { postMessage("Verification code requested from Telegram.") }
            .onFailure { postMessage(it.message ?: "Phone submission failed.") }
        _isBusy.value = false
    }

    fun requestQrCode() = viewModelScope.launch {
        _isBusy.value = true
        telegramGateway.requestQrCode()
            .onFailure { postMessage(it.message ?: "Could not start QR code sign-in.") }
        _isBusy.value = false
    }

    fun usePhoneFromQr() = viewModelScope.launch {
        _isBusy.value = true
        telegramGateway.leaveQrCodeAndUsePhone()
            .onFailure { postMessage(it.message ?: "Could not switch back to phone login.") }
        _isBusy.value = false
    }

    fun startOverTelegramAuth() = viewModelScope.launch {
        _isBusy.value = true
        telegramGateway.startOverAuth()
            .onFailure { postMessage(it.message ?: "Could not restart Telegram sign-in.") }
        _isBusy.value = false
    }

    fun submitCode(code: String) = viewModelScope.launch {
        _isBusy.value = true
        telegramGateway.submitAuthCode(code)
            .onSuccess { postMessage("Verification code submitted.") }
            .onFailure { postMessage(it.message ?: "Invalid verification code.") }
        _isBusy.value = false
    }

    fun submitPassword(password: String) = viewModelScope.launch {
        _isBusy.value = true
        telegramGateway.submitPassword(password)
            .onSuccess { postMessage("Two-step password submitted.") }
            .onFailure { postMessage(it.message ?: "Invalid 2FA password.") }
        _isBusy.value = false
    }

    fun resendCode() = viewModelScope.launch {
        _isBusy.value = true
        telegramGateway.resendAuthCode()
            .onSuccess { postMessage("Requested a new verification code.") }
            .onFailure { postMessage(it.message ?: "Could not resend code.") }
        _isBusy.value = false
    }

    fun reconnectTelegram() = viewModelScope.launch {
        _isBusy.value = true
        telegramGateway.reconnect()
            .onSuccess { postMessage("Telegram TDLib initialization started.") }
            .onFailure { postMessage(it.message ?: "Reconnect failed.") }
        _isBusy.value = false
    }

    fun logoutTelegram() = viewModelScope.launch {
        _isBusy.value = true
        telegramGateway.logout()
            .onSuccess {
                repo.settings.clearConnectedChannel()
                repo.logActivity(ActivityEventType.AUTH, "Logged out of Telegram", "Session terminated by owner.")
                postMessage("Logged out of Telegram.")
            }
            .onFailure { postMessage(it.message ?: "Logout failed.") }
        _isBusy.value = false
    }

    fun refreshChannels() = viewModelScope.launch {
        _isBusy.value = true
        telegramGateway.loadAvailableChannels()
            .onSuccess { list ->
                _availableChannels.value = list
                if (list.isEmpty()) postMessage("No Telegram channels found in your main chat list.")
            }
            .onFailure { postMessage(it.message ?: "Failed to load channels.") }
        _isBusy.value = false
    }

    fun connectChannel(chatId: Long) = viewModelScope.launch {
        _isBusy.value = true
        telegramGateway.validateChannelAccess(chatId)
            .onSuccess { info ->
                repo.settings.saveConnectedChannel(info.chatId, info.title, info.username, info.canPostMessages)
                repo.logActivity(ActivityEventType.AUTH, "Connected private channel", "${info.title} (ID ${info.chatId})")
                postMessage("Connected to '${info.title}'.")
            }
            .onFailure { postMessage(it.message ?: "Channel access validation failed.") }
        _isBusy.value = false
    }

    fun connectChannelByInput(input: String) = viewModelScope.launch {
        if (input.isBlank()) return@launch
        _isBusy.value = true
        telegramGateway.resolveChannelByInput(input)
            .onSuccess { info ->
                repo.settings.saveConnectedChannel(info.chatId, info.title, info.username, info.canPostMessages)
                repo.logActivity(ActivityEventType.AUTH, "Connected private channel", "${info.title} (ID ${info.chatId})")
                postMessage("Connected to '${info.title}'.")
            }
            .onFailure { postMessage(it.message ?: "Could not connect to channel.") }
        _isBusy.value = false
    }

    fun connectSavedMessages() = viewModelScope.launch {
        _isBusy.value = true
        telegramGateway.connectSavedMessages()
            .onSuccess { info ->
                repo.settings.saveConnectedChannel(info.chatId, info.title, info.username, info.canPostMessages)
                repo.logActivity(ActivityEventType.AUTH, "Connected Saved Messages", "Personal Telegram cloud storage ready.")
                postMessage("Connected to your Telegram Saved Messages.")
            }
            .onFailure { postMessage(it.message ?: "Could not connect Saved Messages.") }
        _isBusy.value = false
    }

    fun rebuildLibraryFromChannel() = viewModelScope.launch {
        val chatId = settings.value.connectedChannelId
        if (chatId == 0L) {
            postMessage("Connect a private Telegram channel first.")
            return@launch
        }
        _isBusy.value = true
        container.restoreEngine.rebuildLibraryFromChannel(chatId)
            .onSuccess { report ->
                _lastRestoreReport.value = report
                postMessage("Rebuilt library: +${report.restoredRegularFiles} files, +${report.restoredVaultItems} Vault items.")
            }
            .onFailure { postMessage(it.message ?: "Channel rebuild failed.") }
        _isBusy.value = false
    }

    // --- Files & Transfers ---
    fun enqueueUploadUris(uris: List<Uri>, folderId: Long? = null) = viewModelScope.launch {
        var queued = 0
        var skippedOrFailed = 0
        var lastErr = ""
        for (uri in uris) {
            transferManager.enqueueUploadFromUri(uri, folderId)
                .onSuccess { queued++ }
                .onFailure {
                    skippedOrFailed++
                    lastErr = it.message.orEmpty()
                }
        }
        val summary = when {
            queued > 0 && skippedOrFailed == 0 -> "Queued $queued file(s) for Telegram upload."
            queued > 0 -> "Queued $queued file(s); $skippedOrFailed skipped/failed ($lastErr)."
            else -> lastErr.ifBlank { "No files were queued." }
        }
        postMessage(summary)
    }

    fun enqueueDownload(file: CloudFileEntity) = viewModelScope.launch {
        transferManager.enqueueDownload(file)
            .onSuccess { postMessage("Download queued for ${file.displayName}.") }
            .onFailure { postMessage(it.message ?: "Could not start download.") }
    }

    fun deleteCloudFile(file: CloudFileEntity) = viewModelScope.launch {
        if (file.telegramChatId != 0L && file.telegramMessageId != 0L && telegramAuthState.value is TelegramAuthState.Ready) {
            telegramGateway.deleteMessages(file.telegramChatId, listOf(file.telegramMessageId))
                .onFailure { postMessage("Telegram delete warning: ${it.message}") }
        }
        file.cachedLocalPath?.let { runCatching { File(it).delete() } }
        repo.deleteFileRecord(file.id)
        repo.logActivity(ActivityEventType.DELETE, "Deleted cloud file", "Removed ${file.displayName} (msg #${file.telegramMessageId}).")
        postMessage("Deleted ${file.displayName}.")
    }

    fun renameFileMetadata(fileId: Long, newName: String) = viewModelScope.launch {
        repo.renameFileMetadata(fileId, newName)
        postMessage("Metadata renamed to $newName.")
    }

    fun moveFileToFolder(fileId: Long, folderId: Long?) = viewModelScope.launch {
        repo.moveFileToFolder(fileId, folderId)
        postMessage("Moved file to folder.")
    }

    fun toggleFavorite(file: CloudFileEntity) = viewModelScope.launch {
        repo.toggleFavorite(file)
    }

    fun createFolder(name: String) = viewModelScope.launch {
        runCatching { repo.createFolder(name) }
            .onSuccess { postMessage("Created folder '$name'.") }
            .onFailure { postMessage(it.message ?: "Could not create folder.") }
    }

    fun deleteFolder(id: Long) = viewModelScope.launch {
        repo.deleteCustomFolder(id)
        postMessage("Custom folder removed.")
    }

    fun pauseTransfer(id: Long) = viewModelScope.launch { transferManager.pauseTask(id) }
    fun resumeTransfer(id: Long) = viewModelScope.launch { transferManager.resumeTask(id) }
    fun retryTransfer(id: Long) = viewModelScope.launch { transferManager.retryTask(id) }
    fun cancelTransfer(id: Long) = viewModelScope.launch { transferManager.cancelTask(id) }
    fun removeTransfer(id: Long) = viewModelScope.launch { transferManager.removeTask(id) }
    fun clearCompletedTransfers() = viewModelScope.launch { transferManager.clearCompleted() }

    // --- Auto Backup & Root Backup ---
    fun addStandardBackupRule(name: String, categoryKey: String, treeUri: Uri) = viewModelScope.launch {
        repo.insertBackupRule(
            BackupRuleEntity(
                name = name,
                categoryKey = categoryKey,
                mode = BackupMode.STANDARD.name,
                treeUriOrPath = treeUri.toString(),
                isEnabled = true
            )
        )
        postMessage("Added backup source '$name'.")
    }

    fun addRootBackupRule(path: String) = viewModelScope.launch {
        if (!rootManager.isPathAllowedForBackup(path)) {
            postMessage("Blocked protected system/partition path: $path")
            return@launch
        }
        val name = path.trimEnd('/').substringAfterLast('/').ifBlank { path }
        repo.insertBackupRule(
            BackupRuleEntity(
                name = "Root: $name",
                categoryKey = "ROOT",
                mode = BackupMode.ROOT.name,
                treeUriOrPath = path,
                isEnabled = true
            )
        )
        postMessage("Added Root Backup directory: $path")
    }

    fun toggleBackupRule(id: Long, enabled: Boolean) = viewModelScope.launch {
        repo.setBackupRuleEnabled(id, enabled)
    }

    fun deleteBackupRule(id: Long) = viewModelScope.launch {
        repo.deleteBackupRule(id)
        postMessage("Removed backup rule.")
    }

    fun updateBackupConfig(
        autoEnabled: Boolean? = null,
        paused: Boolean? = null,
        intervalHours: Int? = null,
        wifiOnly: Boolean? = null,
        allowMobileData: Boolean? = null,
        chargingOnly: Boolean? = null,
        mode: BackupMode? = null,
        rootEnabled: Boolean? = null
    ) = viewModelScope.launch {
        repo.settings.updateBackupSettings(
            autoEnabled = autoEnabled,
            paused = paused,
            intervalHours = intervalHours,
            wifiOnly = wifiOnly,
            allowMobileData = allowMobileData,
            chargingOnly = chargingOnly,
            activeMode = mode?.name,
            rootEnabled = rootEnabled
        )
        container.autoBackupEngine.syncSchedule(repo.settings.currentSettings())
    }

    fun runBackupNow(mode: BackupMode? = null) = viewModelScope.launch {
        _isBusy.value = true
        container.autoBackupEngine.runBackupNow(mode)
            .onSuccess { run -> postMessage(run.summaryMessage) }
            .onFailure { postMessage(it.message ?: "Backup could not start.") }
        _isBusy.value = false
    }

    fun detectRootEnvironment() = viewModelScope.launch {
        _isBusy.value = true
        rootManager.detectEnvironment()
        _isBusy.value = false
    }

    fun requestSuperuser() = viewModelScope.launch {
        _isBusy.value = true
        rootManager.requestSuperuserPermission()
            .onSuccess { status ->
                repo.logActivity(ActivityEventType.ROOT, "Superuser granted", "${status.provider.displayName} active (SELinux: ${status.selinuxMode}).")
                postMessage(status.statusMessage)
                browseRootDirectory(_rootBrowsePath.value)
            }
            .onFailure { err ->
                repo.logActivity(ActivityEventType.ROOT, "Superuser denied", err.message ?: "Denied", isError = true)
                postMessage(err.message ?: "Superuser permission denied.")
            }
        _isBusy.value = false
    }

    fun browseRootDirectory(path: String) = viewModelScope.launch {
        _rootBrowsePath.value = path
        rootManager.listDirectory(path)
            .onSuccess { _rootEntries.value = it }
            .onFailure {
                _rootEntries.value = emptyList()
                postMessage(it.message ?: "Unable to read directory.")
            }
    }

    // --- Private Vault ---
    fun setupVault(pin: String) = viewModelScope.launch {
        _isBusy.value = true
        vaultManager.setupNewVault(pin)
            .onSuccess { recoveryKey ->
                _generatedRecoveryKey.value = recoveryKey
                postMessage("Private Vault initialized with AES-256-GCM. Save your Recovery Key now!")
            }
            .onFailure { postMessage(it.message ?: "Vault setup failed.") }
        _isBusy.value = false
    }

    fun unlockVaultWithPin(pin: String) = viewModelScope.launch {
        vaultManager.unlockWithPin(pin)
            .onSuccess { postMessage("Private Vault unlocked.") }
            .onFailure { postMessage(it.message ?: "Incorrect PIN.") }
    }

    fun unlockVaultViaBiometric() = viewModelScope.launch {
        vaultManager.unlockAfterBiometricSuccess()
            .onSuccess { postMessage("Private Vault unlocked via BiometricPrompt.") }
            .onFailure { postMessage(it.message ?: "Biometric unlock failed.") }
    }

    fun lockVaultNow() {
        vaultManager.lock("Manual lock")
        _generatedRecoveryKey.value = null
        postMessage("Private Vault locked.")
    }

    fun changeVaultPin(currentPin: String, newPin: String) = viewModelScope.launch {
        vaultManager.changePin(currentPin, newPin)
            .onSuccess { postMessage("Vault PIN changed.") }
            .onFailure { postMessage(it.message ?: "Failed to change PIN.") }
    }

    fun exportRecoveryKey() = viewModelScope.launch {
        vaultManager.exportCurrentRecoveryKey()
            .onSuccess { _generatedRecoveryKey.value = it }
            .onFailure { postMessage(it.message ?: "Unlock Vault first.") }
    }

    fun dismissRecoveryKeyDisplay() {
        _generatedRecoveryKey.value = null
    }

    fun restoreVaultFromRecoveryKey(recoveryKey: String, newPin: String) = viewModelScope.launch {
        _isBusy.value = true
        vaultManager.restoreFromRecoveryKey(recoveryKey, newPin)
            .onSuccess { fp -> postMessage("Vault key restored (fingerprint $fp). You can now decrypt Vault backups.") }
            .onFailure { postMessage(it.message ?: "Recovery Key validation failed.") }
        _isBusy.value = false
    }

    fun encryptUrisIntoVault(uris: List<Uri>, uploadToTelegram: Boolean = true) = viewModelScope.launch {
        _isBusy.value = true
        var encrypted = 0
        var uploaded = 0
        var lastError = ""
        for (uri in uris) {
            vaultManager.encryptUriIntoVault(uri)
                .onSuccess { item ->
                    encrypted++
                    if (uploadToTelegram && settings.value.connectedChannelId != 0L && telegramAuthState.value is TelegramAuthState.Ready) {
                        transferManager.enqueueVaultCiphertextUpload(item).onSuccess { uploaded++ }
                    }
                }
                .onFailure { lastError = it.message.orEmpty() }
        }
        val msg = when {
            encrypted > 0 && uploaded > 0 -> "Encrypted $encrypted file(s) with AES-256-GCM and queued ciphertext upload."
            encrypted > 0 -> "Encrypted $encrypted file(s) locally into Private Vault."
            else -> lastError.ifBlank { "No files encrypted." }
        }
        postMessage(msg)
        _isBusy.value = false
    }

    fun syncVaultItemToTelegram(item: VaultItemEntity) = viewModelScope.launch {
        transferManager.enqueueVaultCiphertextUpload(item)
            .onSuccess { postMessage("Queued AES-256-GCM ciphertext upload for ${item.originalFilename}.") }
            .onFailure { postMessage(it.message ?: "Vault sync failed.") }
    }

    fun openVaultItemForPlaybackOrPreview(item: VaultItemEntity, onDecryptedFile: (File) -> Unit) = viewModelScope.launch {
        _isBusy.value = true
        var localCipher = item.encryptedLocalPath?.let { File(it) }?.takeIf { it.exists() }
        if (localCipher == null && item.telegramRemoteFileId != null) {
            val dl = telegramGateway.downloadFile(0, item.telegramRemoteFileId)
            dl.onSuccess { path ->
                localCipher = File(path)
            }.onFailure {
                postMessage(it.message ?: "Could not download encrypted Vault file from Telegram.")
                _isBusy.value = false
                return@launch
            }
        }
        vaultManager.decryptItemToTempFile(item, localCipher)
            .onSuccess { decrypted -> onDecryptedFile(decrypted) }
            .onFailure { postMessage(it.message ?: "Decryption failed. Verify key fingerprint matches your Recovery Key.") }
        _isBusy.value = false
    }

    fun deleteVaultItem(item: VaultItemEntity) = viewModelScope.launch {
        if (item.telegramChatId != 0L && item.telegramMessageId != 0L && telegramAuthState.value is TelegramAuthState.Ready) {
            telegramGateway.deleteMessages(item.telegramChatId, listOf(item.telegramMessageId))
        }
        item.encryptedLocalPath?.let { runCatching { File(it).delete() } }
        item.cloudFileId?.let { repo.deleteFileRecord(it) }
        repo.deleteVaultItem(item.id)
        repo.logActivity(ActivityEventType.VAULT, "Deleted Vault item", "Removed encrypted item ${item.originalFilename}.")
        postMessage("Removed ${item.originalFilename} from Private Vault.")
    }

    // --- Media Player & Settings ---
    fun playCloudMedia(file: CloudFileEntity, onReadyToNavigate: () -> Unit) = viewModelScope.launch {
        val cached = file.cachedLocalPath?.let { File(it) }?.takeIf { it.exists() }
        if (cached != null) {
            _activeMedia.value = MediaPlaybackRequest(
                title = file.displayName,
                localPath = cached.absolutePath,
                mimeType = file.mimeType,
                sizeBytes = file.sizeBytes,
                isAudioOnly = file.mimeType.startsWith("audio/") || file.category == "MUSIC" || file.category == "AUDIO"
            )
            onReadyToNavigate()
        } else {
            enqueueDownload(file)
            postMessage("Downloading to temporary cache for ExoPlayer playback. Check Activity -> Transfers.")
        }
    }

    fun playLocalDecryptedMedia(title: String, file: File, mimeType: String, onReadyToNavigate: () -> Unit) {
        _activeMedia.value = MediaPlaybackRequest(
            title = "$title (Vault)",
            localPath = file.absolutePath,
            mimeType = mimeType,
            sizeBytes = file.length(),
            isAudioOnly = mimeType.startsWith("audio/")
        )
        onReadyToNavigate()
    }

    fun refreshCacheSize() = viewModelScope.launch {
        _cacheSizeBytes.value = mediaCacheManager.calculateCacheSizeBytes()
    }

    fun clearMediaCache() = viewModelScope.launch {
        val cleared = mediaCacheManager.clearTempMediaCache()
        refreshCacheSize()
        postMessage("Cleared ${com.example.core.security.FormatUtils.formatBytes(cleared)} of temporary media & download cache.")
    }

    fun updateVaultSettings(biometric: Boolean? = null, autoLockSeconds: Int? = null) = viewModelScope.launch {
        repo.settings.updateVaultSettings(biometricEnabled = biometric, autoLockSeconds = autoLockSeconds)
    }

    fun updateAppearance(darkTheme: Boolean? = null, accentKey: String? = null, languageCode: String? = null) = viewModelScope.launch {
        repo.settings.updateAppearance(darkTheme, accentKey, languageCode)
    }

    fun updateMediaSettings(speed: Float? = null, backgroundAudio: Boolean? = null) = viewModelScope.launch {
        repo.settings.updateMediaSettings(playbackSpeed = speed, backgroundAudio = backgroundAudio)
    }

    fun setAppLockEnabled(enabled: Boolean) = viewModelScope.launch {
        repo.settings.setAppLockEnabled(enabled)
        if (!enabled) _appUnlocked.value = true
    }

    fun updateFileManagementSettings(
        showHiddenFiles: Boolean? = null,
        showFileExtensions: Boolean? = null,
        confirmBeforeDeleting: Boolean? = null
    ) = viewModelScope.launch {
        repo.settings.updateFileManagementSettings(
            showHiddenFiles = showHiddenFiles,
            showFileExtensions = showFileExtensions,
            confirmBeforeDeleting = confirmBeforeDeleting
        )
    }

    fun clearActivityLogs() = viewModelScope.launch {
        repo.clearActivityLogs()
        postMessage("Activity history cleared.")
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(container) as T
        }
    }
}
