package com.example.telegram

import android.content.Context
import android.os.Build
import com.example.BuildConfig
import com.example.core.security.RedactingLogger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import org.drinkless.tdlib.Client
import org.drinkless.tdlib.TdApi
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume

interface TelegramGateway {
    val authState: StateFlow<TelegramAuthState>
    val connectionStatus: StateFlow<TelegramConnectionStatus>
    val fileProgressEvents: Flow<TelegramFileProgress>
    val lastError: StateFlow<String?>

    fun start()
    fun retryInitialization() = start()
    fun updateCredentialsAndStart(apiId: String, apiHash: String): Result<Unit> = Result.success(Unit)
    suspend fun submitPhoneNumber(phoneNumber: String): Result<Unit>
    suspend fun requestQrCode(): Result<Unit> =
        Result.failure(UnsupportedOperationException("QR sign-in not supported"))
    suspend fun leaveQrCodeAndUsePhone(): Result<Unit> = Result.success(Unit)
    suspend fun startOverAuth(): Result<Unit> = logout()
    suspend fun submitAuthCode(code: String): Result<Unit>
    suspend fun submitPassword(password: String): Result<Unit>
    suspend fun resendAuthCode(): Result<Unit>
    suspend fun reconnect(): Result<Unit>
    suspend fun logout(): Result<Unit>

    suspend fun loadAvailableChannels(): Result<List<TelegramChannelInfo>>
    suspend fun validateChannelAccess(chatId: Long): Result<TelegramChannelInfo>
    suspend fun resolveChannelByInput(input: String): Result<TelegramChannelInfo>
    suspend fun connectSavedMessages(): Result<TelegramChannelInfo> =
        Result.failure(UnsupportedOperationException("Saved Messages not implemented"))

    suspend fun uploadDocument(
        chatId: Long,
        localFilePath: String,
        caption: String,
        onProgress: (uploadedBytes: Long, totalBytes: Long) -> Unit = { _, _ -> }
    ): Result<TelegramUploadedMessage>

    suspend fun downloadFile(
        fileId: Int,
        remoteFileId: String?,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit = { _, _ -> }
    ): Result<String>

    suspend fun cancelDownload(fileId: Int)
    suspend fun deleteMessages(chatId: Long, messageIds: List<Long>): Result<Unit>
    suspend fun fetchChannelMessages(chatId: Long, maxMessages: Int = 500): Result<List<TelegramChannelMessage>>
    fun clearError()
}

/**
 * Production Telegram MTProto implementation backed by official TDLib (org.drinkless.tdlib.Client).
 * Strictly uses MTProto user sessions (never Bot API). Session files are isolated inside
 * app-private filesDir/tdlib and excluded from Android Auto Backup and Git.
 */
class TdLibTelegramGateway(
    private val context: Context
) : TelegramGateway {

    companion object {
        private const val TAG = "TdLibGateway"
        private const val REQUEST_TIMEOUT_MS = 45_000L
        private const val UPLOAD_TIMEOUT_MS = 30 * 60_000L // 30 minutes for large files
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _authState = MutableStateFlow<TelegramAuthState>(TelegramAuthState.Initializing)
    override val authState: StateFlow<TelegramAuthState> = _authState.asStateFlow()

    private val _connectionStatus = MutableStateFlow(TelegramConnectionStatus.DISCONNECTED)
    override val connectionStatus: StateFlow<TelegramConnectionStatus> = _connectionStatus.asStateFlow()

    private val _fileProgressEvents = MutableSharedFlow<TelegramFileProgress>(extraBufferCapacity = 64)
    override val fileProgressEvents: Flow<TelegramFileProgress> = _fileProgressEvents.asSharedFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    override val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private val initLock = Any()

    @Volatile
    private var client: Client? = null

    @Volatile
    private var nativeLibraryLoaded: Boolean = false

    @Volatile
    private var restartAfterClose: Boolean = false

    private val tdlibParametersInFlight = AtomicBoolean(false)

    private var lastSubmittedPhone: String = ""

    private val pendingSendCompletions = ConcurrentHashMap<Long, CompletableDeferred<Result<TdApi.Message>>>()
    private val fileProgressCallbacks = ConcurrentHashMap<Int, (TelegramFileProgress) -> Unit>()
    private val downloadCompletions = ConcurrentHashMap<Int, CompletableDeferred<Result<String>>>()

    override fun start() {
        synchronized(initLock) {
            if (client != null) {
                if (_authState.value is TelegramAuthState.Initializing) {
                    requestCurrentAuthorizationState()
                }
                return
            }

            _lastError.value = null
            tdlibParametersInFlight.set(false)
            TelegramConfigProvider.loadRuntimeOverrides(context)

            val creds = when (val check = TelegramConfigProvider.checkCredentials()) {
                is TelegramConfigCheckResult.Valid -> check.credentials
                is TelegramConfigCheckResult.Invalid -> {
                    _authState.value = TelegramAuthState.MissingCredentials(check.reason)
                    _connectionStatus.value = TelegramConnectionStatus.DISCONNECTED
                    return
                }
            }

            _authState.value = TelegramAuthState.Initializing
            _connectionStatus.value = TelegramConnectionStatus.CONNECTING

            if (!nativeLibraryLoaded) {
                try {
                    System.loadLibrary("tdjni")
                    nativeLibraryLoaded = true
                } catch (t: Throwable) {
                    RedactingLogger.e(TAG, "Failed to load native libtdjni.so: ${t.message}", t)
                    _authState.value = TelegramAuthState.NativeLibraryUnavailable(
                        "TDLib native library (libtdjni.so) could not be loaded for ABI ${Build.SUPPORTED_ABIS.joinToString()}: ${t.message ?: t.javaClass.simpleName}"
                    )
                    _connectionStatus.value = TelegramConnectionStatus.DISCONNECTED
                    return
                }
            }

            runCatching {
                Client.setLogMessageHandler(1) { verbosityLevel, message ->
                    val safeMsg = RedactingLogger.redact(message.orEmpty())
                    if (verbosityLevel <= 1) {
                        RedactingLogger.e(TAG, "TDLib[$verbosityLevel]: $safeMsg")
                    } else {
                        RedactingLogger.d(TAG, "TDLib[$verbosityLevel]: $safeMsg")
                    }
                }
                Client.execute(TdApi.SetLogVerbosityLevel(1))
            }.onFailure { t ->
                RedactingLogger.e(TAG, "Non-fatal TDLib log setup warning: ${t.message}")
            }

            try {
                val tdClient = Client.create(
                    { obj -> handleUpdate(obj) },
                    { ex ->
                        val msg = RedactingLogger.redact(ex.message ?: "TDLib update error")
                        RedactingLogger.e(TAG, "TDLib update exception: $msg", ex)
                    },
                    { ex ->
                        val msg = RedactingLogger.redact(ex.message ?: "TDLib runtime error")
                        RedactingLogger.e(TAG, "TDLib default exception: $msg", ex)
                    }
                )
                client = tdClient
                RedactingLogger.i(TAG, "TDLib client created successfully (API ID ${creds.apiId})")
                requestCurrentAuthorizationState(tdClient)
            } catch (t: Throwable) {
                RedactingLogger.e(TAG, "Failed to create TDLib client: ${t.message}", t)
                client = null
                _connectionStatus.value = TelegramConnectionStatus.DISCONNECTED
                _authState.value = TelegramAuthState.NativeLibraryUnavailable(
                    "Failed to instantiate TDLib client: ${t.message ?: t.javaClass.simpleName}"
                )
            }
        }
    }

    override fun retryInitialization() {
        val current = _authState.value
        if (current is TelegramAuthState.Ready ||
            current is TelegramAuthState.WaitingForPhone ||
            current is TelegramAuthState.WaitingForQrConfirmation ||
            current is TelegramAuthState.WaitingForCode ||
            current is TelegramAuthState.WaitingForPassword ||
            current is TelegramAuthState.UnsupportedAuth
        ) {
            return
        }
        scope.launch {
            val activeClient = synchronized(initLock) { client }
            if (activeClient == null) {
                start()
            } else {
                tdlibParametersInFlight.set(false)
                requestCurrentAuthorizationState(activeClient)
            }
        }
    }

    override fun updateCredentialsAndStart(apiId: String, apiHash: String): Result<Unit> {
        return when (val check = TelegramConfigProvider.saveRuntimeCredentials(context, apiId, apiHash)) {
            is TelegramConfigCheckResult.Invalid -> {
                _lastError.value = check.reason
                Result.failure(IllegalArgumentException(check.reason))
            }
            is TelegramConfigCheckResult.Valid -> {
                _lastError.value = null
                _authState.value = TelegramAuthState.Initializing
                scope.launch { start() }
                Result.success(Unit)
            }
        }
    }

    private fun awaitPublishedClient(): Client? = synchronized(initLock) { client }

    private fun requestCurrentAuthorizationState(explicitClient: Client? = null) {
        val activeClient = explicitClient ?: awaitPublishedClient() ?: return
        activeClient.send(TdApi.GetAuthorizationState()) { result ->
            when (result) {
                is TdApi.AuthorizationState -> handleAuthorizationState(result)
                is TdApi.Error -> {
                    val err = formatTdError(result.code, result.message)
                    _lastError.value = err
                    _authState.value = TelegramAuthState.Error(err)
                }
            }
        }
    }

    private fun handleUpdate(obj: TdApi.Object) {
        when (obj) {
            is TdApi.UpdateAuthorizationState -> handleAuthorizationState(obj.authorizationState)
            is TdApi.UpdateConnectionState -> handleConnectionState(obj.state)
            is TdApi.UpdateFile -> handleFileUpdate(obj.file)
            is TdApi.UpdateMessageSendSucceeded -> {
                val deferred = pendingSendCompletions.remove(obj.oldMessageId)
                deferred?.complete(Result.success(obj.message))
            }
            is TdApi.UpdateMessageSendFailed -> {
                val deferred = pendingSendCompletions.remove(obj.oldMessageId)
                val errText = formatTdError(obj.error.code, obj.error.message)
                deferred?.complete(Result.failure(IllegalStateException(errText)))
            }
        }
    }

    private fun handleAuthorizationState(state: TdApi.AuthorizationState) {
        when (state) {
            is TdApi.AuthorizationStateWaitTdlibParameters -> {
                _authState.value = TelegramAuthState.Initializing
                scope.launch { sendTdlibParameters() }
            }
            is TdApi.AuthorizationStateWaitPhoneNumber -> {
                _lastError.value = null
                _authState.value = TelegramAuthState.WaitingForPhone
            }
            is TdApi.AuthorizationStateWaitOtherDeviceConfirmation -> {
                _lastError.value = null
                _authState.value = TelegramAuthState.WaitingForQrConfirmation(
                    link = state.link.orEmpty()
                )
            }
            is TdApi.AuthorizationStateWaitCode -> {
                val phone = state.codeInfo.phoneNumber.ifBlank { lastSubmittedPhone }
                val (codeLen, deliveryDesc, deliveryMsg) = when (val t = state.codeInfo.type) {
                    is TdApi.AuthenticationCodeTypeTelegramMessage -> Triple(
                        t.length,
                        "your Telegram app",
                        "We sent a code to your Telegram app. Check the chat from \"Telegram\" on any device you're signed in on."
                    )
                    is TdApi.AuthenticationCodeTypeSms -> Triple(
                        t.length,
                        "SMS",
                        "We sent an SMS with a code to $phone."
                    )
                    is TdApi.AuthenticationCodeTypeFirebaseAndroid -> Triple(
                        t.length,
                        "SMS",
                        "We sent an SMS with a code to $phone."
                    )
                    is TdApi.AuthenticationCodeTypeCall -> Triple(
                        t.length,
                        "a Telegram phone call",
                        "You'll get a phone call at $phone that reads out the code."
                    )
                    is TdApi.AuthenticationCodeTypeMissedCall -> Triple(
                        t.length,
                        "a missed call",
                        "You'll get a missed call. The code is the last digits of the number, after ${t.phoneNumberPrefix}."
                    )
                    is TdApi.AuthenticationCodeTypeFlashCall -> Triple(
                        5,
                        "a flash call",
                        "You'll get a call that ends immediately. The code is in the number."
                    )
                    is TdApi.AuthenticationCodeTypeFragment -> Triple(
                        t.length,
                        "Fragment",
                        "The code was sent to your anonymous number on Fragment."
                    )
                    else -> Triple(
                        5,
                        "your Telegram app",
                        "We sent a code to your Telegram app. Check the chat from \"Telegram\" on any device you're signed in on."
                    )
                }
                _lastError.value = null
                _authState.value = TelegramAuthState.WaitingForCode(
                    phoneNumber = phone,
                    codeLength = codeLen.coerceAtLeast(4),
                    deliveryDescription = deliveryDesc,
                    deliveryMessage = deliveryMsg,
                    timeoutSeconds = state.codeInfo.timeout.coerceAtLeast(0),
                    hasNextType = state.codeInfo.nextType != null
                )
            }
            is TdApi.AuthorizationStateWaitPassword -> {
                _lastError.value = null
                _authState.value = TelegramAuthState.WaitingForPassword(
                    passwordHint = state.passwordHint.orEmpty()
                )
            }
            is TdApi.AuthorizationStateWaitRegistration -> {
                _lastError.value = null
                _authState.value = TelegramAuthState.UnsupportedAuth(isRegistration = true)
            }
            is TdApi.AuthorizationStateWaitEmailAddress,
            is TdApi.AuthorizationStateWaitEmailCode -> {
                _lastError.value = null
                _authState.value = TelegramAuthState.UnsupportedAuth(isRegistration = false)
            }
            is TdApi.AuthorizationStateReady -> {
                _lastError.value = null
                scope.launch { refreshCurrentUser() }
            }
            is TdApi.AuthorizationStateLoggingOut -> {
                _authState.value = TelegramAuthState.LoggingOut
            }
            is TdApi.AuthorizationStateClosing -> {
                _authState.value = TelegramAuthState.LoggingOut
            }
            is TdApi.AuthorizationStateClosed -> {
                val shouldRestart = restartAfterClose
                restartAfterClose = false
                tdlibParametersInFlight.set(false)
                synchronized(initLock) {
                    client = null
                }
                _connectionStatus.value = TelegramConnectionStatus.DISCONNECTED
                _authState.value = TelegramAuthState.Closed
                if (shouldRestart) {
                    scope.launch { start() }
                }
            }
            else -> {
                RedactingLogger.d(TAG, "Unhandled TDLib auth state: ${state.javaClass.simpleName}")
            }
        }
    }

    private fun handleConnectionState(state: TdApi.ConnectionState) {
        _connectionStatus.value = when (state) {
            is TdApi.ConnectionStateWaitingForNetwork -> TelegramConnectionStatus.WAITING_FOR_NETWORK
            is TdApi.ConnectionStateConnectingToProxy -> TelegramConnectionStatus.CONNECTING_TO_PROXY
            is TdApi.ConnectionStateConnecting -> TelegramConnectionStatus.CONNECTING
            is TdApi.ConnectionStateUpdating -> TelegramConnectionStatus.UPDATING
            is TdApi.ConnectionStateReady -> TelegramConnectionStatus.READY
            else -> TelegramConnectionStatus.DISCONNECTED
        }
    }

    private fun handleFileUpdate(file: TdApi.File) {
        val progress = TelegramFileProgress(
            fileId = file.id,
            remoteId = file.remote?.id.orEmpty(),
            localPath = file.local?.path.orEmpty(),
            expectedSize = file.expectedSize.takeIf { it > 0L } ?: file.size,
            uploadedSize = file.remote?.uploadedSize ?: 0L,
            downloadedSize = file.local?.downloadedSize ?: 0L,
            isUploadingActive = file.remote?.isUploadingActive == true,
            isUploadingCompleted = file.remote?.isUploadingCompleted == true,
            isDownloadingActive = file.local?.isDownloadingActive == true,
            isDownloadingCompleted = file.local?.isDownloadingCompleted == true
        )
        _fileProgressEvents.tryEmit(progress)
        fileProgressCallbacks[file.id]?.invoke(progress)

        if (progress.isDownloadingCompleted && progress.localPath.isNotBlank()) {
            downloadCompletions.remove(file.id)?.complete(Result.success(progress.localPath))
        }
    }

    private suspend fun sendTdlibParameters() {
        if (!tdlibParametersInFlight.compareAndSet(false, true)) {
            return
        }

        val creds = when (val check = TelegramConfigProvider.checkCredentials()) {
            is TelegramConfigCheckResult.Valid -> check.credentials
            is TelegramConfigCheckResult.Invalid -> {
                tdlibParametersInFlight.set(false)
                _authState.value = TelegramAuthState.MissingCredentials(check.reason)
                return
            }
        }

        val tdRoot = File(context.filesDir, "tdlib_private")
        val dbDir = File(tdRoot, "db").apply { mkdirs() }
        val filesDir = File(tdRoot, "files").apply { mkdirs() }
        val deviceModelName = listOf(Build.MANUFACTURER.orEmpty(), Build.MODEL.orEmpty())
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .ifBlank { "Android Device" }
        val systemVer = "Android ${Build.VERSION.RELEASE.orEmpty().ifBlank { "14" }}"
        val appVer = BuildConfig.VERSION_NAME.ifBlank { "1.0.0" }
        val langCode = java.util.Locale.getDefault().language.ifBlank { "en" }

        val params = TdApi.SetTdlibParameters().apply {
            useTestDc = false
            databaseDirectory = dbDir.absolutePath
            filesDirectory = filesDir.absolutePath
            databaseEncryptionKey = ByteArray(0)
            useFileDatabase = true
            useChatInfoDatabase = true
            useMessageDatabase = true
            useSecretChats = false
            apiId = creds.apiId
            apiHash = creds.apiHash
            systemLanguageCode = langCode
            deviceModel = deviceModelName
            systemVersion = systemVer
            applicationVersion = appVer
        }

        val result = sendRequest(params)
        result.onSuccess {
            requestCurrentAuthorizationState()
        }.onFailure { err ->
            val msg = err.message ?: "Failed to initialize TDLib parameters."
            if (msg.contains("Unexpected setTdlibParameters", ignoreCase = true)) {
                RedactingLogger.d(TAG, "Ignoring duplicate setTdlibParameters after state transition")
                requestCurrentAuthorizationState()
                return
            }
            tdlibParametersInFlight.set(false)
            _lastError.value = msg
            _authState.value = TelegramAuthState.Error(msg)
        }
    }

    private suspend fun refreshCurrentUser() {
        val meResult = sendRequest(TdApi.GetMe())
        meResult.onSuccess { obj ->
            val user = obj as? TdApi.User
            if (user != null) {
                val name = listOf(user.firstName, user.lastName).filter { it.isNotBlank() }.joinToString(" ")
                val handle = user.usernames?.editableUsername.orEmpty()
                val phone = user.phoneNumber.orEmpty()
                val masked = if (phone.length > 4) "••••${phone.takeLast(4)}" else "Verified"
                _authState.value = TelegramAuthState.Ready(
                    userId = user.id,
                    displayName = name.ifBlank { "Telegram Owner" },
                    username = handle,
                    phoneMasked = masked
                )
            } else {
                _authState.value = TelegramAuthState.Ready()
            }
        }.onFailure {
            _authState.value = TelegramAuthState.Ready()
        }
    }

    override suspend fun submitPhoneNumber(phoneNumber: String): Result<Unit> {
        _lastError.value = null

        val cleaned = phoneNumber.trim().replace(" ", "").replace("-", "")
        if (!cleaned.startsWith("+") || cleaned.count { it.isDigit() } < 7) {
            val err = "Enter a valid phone number including country code (e.g., +880...)."
            _lastError.value = err
            return Result.failure(IllegalArgumentException(err))
        }

        // If TDLib is showing a QR code or unsupported state, reset back to WaitingForPhone first.
        if (_authState.value is TelegramAuthState.WaitingForQrConfirmation ||
            _authState.value is TelegramAuthState.UnsupportedAuth
        ) {
            leaveQrCodeAndUsePhone()
        }

        // If TDLib is still starting up or closed/errored, nudge initialization and wait briefly
        // before reporting an error so pressing Enter right away works reliably.
        val currentState = _authState.value
        if (currentState is TelegramAuthState.Initializing ||
            currentState is TelegramAuthState.Closed ||
            currentState is TelegramAuthState.Error
        ) {
            retryInitialization()
            withTimeoutOrNull(10_000L) {
                _authState.first { st ->
                    st is TelegramAuthState.WaitingForPhone ||
                        st is TelegramAuthState.WaitingForCode ||
                        st is TelegramAuthState.MissingCredentials ||
                        st is TelegramAuthState.NativeLibraryUnavailable ||
                        st is TelegramAuthState.Ready
                }
            }
        }

        val precheckError = validateClientReadyForAuth(allowCodeState = true)
        if (precheckError != null) {
            _lastError.value = precheckError
            return Result.failure(IllegalStateException(precheckError))
        }

        lastSubmittedPhone = cleaned
        val settings = TdApi.PhoneNumberAuthenticationSettings().apply {
            allowFlashCall = false
            allowMissedCall = false
            isCurrentPhoneNumber = false
            hasUnknownPhoneNumber = false
            allowSmsRetrieverApi = false
            firebaseAuthenticationSettings = null
            authenticationTokens = emptyArray()
        }
        return sendRequest(TdApi.SetAuthenticationPhoneNumber(cleaned, settings))
            .map { Unit }
            .onSuccess { requestCurrentAuthorizationState() }
            .onFailure { _lastError.value = it.message }
    }

    override suspend fun requestQrCode(): Result<Unit> {
        _lastError.value = null
        val precheckError = validateClientReadyForAuth(allowCodeState = true)
        if (precheckError != null) {
            _lastError.value = precheckError
            return Result.failure(IllegalStateException(precheckError))
        }
        return sendRequest(TdApi.RequestQrCodeAuthentication(longArrayOf()))
            .map { Unit }
            .onSuccess { requestCurrentAuthorizationState() }
            .onFailure { _lastError.value = it.message }
    }

    override suspend fun leaveQrCodeAndUsePhone(): Result<Unit> {
        _lastError.value = null
        if (_authState.value is TelegramAuthState.WaitingForPhone) {
            return Result.success(Unit)
        }
        restartAfterClose = true
        val logOutRes = sendRequest(TdApi.LogOut()).map { Unit }
        if (logOutRes.isFailure) {
            restartAfterClose = false
            _lastError.value = logOutRes.exceptionOrNull()?.message
            return logOutRes
        }
        withTimeoutOrNull(15_000L) {
            _authState.first { it is TelegramAuthState.WaitingForPhone }
        }
        return Result.success(Unit)
    }

    override suspend fun startOverAuth(): Result<Unit> = leaveQrCodeAndUsePhone()

    override suspend fun submitAuthCode(code: String): Result<Unit> {
        _lastError.value = null
        val precheckError = validateClientReadyForAuth(allowCodeState = true)
        if (precheckError != null) {
            _lastError.value = precheckError
            return Result.failure(IllegalStateException(precheckError))
        }

        val cleaned = code.trim()
        if (cleaned.isEmpty()) {
            val err = "Verification code cannot be empty."
            _lastError.value = err
            return Result.failure(IllegalArgumentException(err))
        }
        return sendRequest(TdApi.CheckAuthenticationCode(cleaned))
            .map { Unit }
            .onSuccess { requestCurrentAuthorizationState() }
            .onFailure { _lastError.value = it.message }
    }

    override suspend fun submitPassword(password: String): Result<Unit> {
        _lastError.value = null
        val precheckError = validateClientReadyForAuth(allowCodeState = true)
        if (precheckError != null) {
            _lastError.value = precheckError
            return Result.failure(IllegalStateException(precheckError))
        }

        if (password.isEmpty()) {
            val err = "Two-step verification password cannot be empty."
            _lastError.value = err
            return Result.failure(IllegalArgumentException(err))
        }
        return sendRequest(TdApi.CheckAuthenticationPassword(password))
            .map { Unit }
            .onSuccess { requestCurrentAuthorizationState() }
            .onFailure { _lastError.value = it.message }
    }

    override suspend fun resendAuthCode(): Result<Unit> {
        _lastError.value = null
        return sendRequest(TdApi.ResendAuthenticationCode())
            .map { Unit }
            .onFailure { _lastError.value = it.message }
    }

    override suspend fun reconnect(): Result<Unit> {
        _lastError.value = null
        if (client == null) {
            start()
            return when (val st = _authState.value) {
                is TelegramAuthState.MissingCredentials -> Result.failure(IllegalStateException(st.message))
                is TelegramAuthState.NativeLibraryUnavailable -> Result.failure(IllegalStateException(st.reason))
                is TelegramAuthState.Error -> Result.failure(IllegalStateException(st.message))
                else -> Result.success(Unit)
            }
        }
        if (_authState.value is TelegramAuthState.Error || _authState.value is TelegramAuthState.Initializing) {
            tdlibParametersInFlight.set(false)
            requestCurrentAuthorizationState()
        }
        return sendRequest(TdApi.SetNetworkType(TdApi.NetworkTypeWiFi()))
            .map { Unit }
            .onFailure { _lastError.value = it.message }
    }

    override suspend fun logout(): Result<Unit> {
        restartAfterClose = true
        return sendRequest(TdApi.LogOut())
            .map { Unit }
            .onFailure {
                restartAfterClose = false
                _lastError.value = it.message
            }
    }

    private fun validateClientReadyForAuth(allowCodeState: Boolean): String? {
        return when (val st = _authState.value) {
            is TelegramAuthState.MissingCredentials -> st.message
            is TelegramAuthState.NativeLibraryUnavailable -> st.reason
            is TelegramAuthState.Initializing -> "Telegram TDLib is still initializing. Wait until initialization completes."
            is TelegramAuthState.LoggingOut -> "Telegram session is closing. Wait a moment and try again."
            is TelegramAuthState.Closed -> "Telegram TDLib session is closed. Tap Retry Initialization to start it."
            is TelegramAuthState.Error -> st.message
            is TelegramAuthState.WaitingForPhone,
            is TelegramAuthState.WaitingForQrConfirmation,
            is TelegramAuthState.WaitingForPassword,
            is TelegramAuthState.UnsupportedAuth,
            is TelegramAuthState.Ready -> if (client == null) "Telegram TDLib client is initializing. Please retry." else null
            is TelegramAuthState.WaitingForCode -> if (allowCodeState && client != null) null else "Telegram TDLib client is not ready."
        }
    }

    override suspend fun loadAvailableChannels(): Result<List<TelegramChannelInfo>> {
        val chatsRes = sendRequest(TdApi.GetChats(TdApi.ChatListMain(), 100))
        val chats = (chatsRes.getOrElse { return Result.failure(it) } as? TdApi.Chats)
            ?: return Result.success(emptyList())

        val results = mutableListOf<TelegramChannelInfo>()
        for (chatId in chats.chatIds) {
            val chatObj = sendRequest(TdApi.GetChat(chatId)).getOrNull() as? TdApi.Chat ?: continue
            val type = chatObj.type
            if (type is TdApi.ChatTypeSupergroup && type.isChannel) {
                val sg = sendRequest(TdApi.GetSupergroup(type.supergroupId)).getOrNull() as? TdApi.Supergroup
                val username = sg?.usernames?.editableUsername.orEmpty()
                val canPost = chatObj.permissions?.canSendDocuments == true ||
                    sg?.status is TdApi.ChatMemberStatusCreator ||
                    (sg?.status as? TdApi.ChatMemberStatusAdministrator)?.rights?.canPostMessages == true
                results.add(
                    TelegramChannelInfo(
                        chatId = chatObj.id,
                        title = chatObj.title,
                        username = username,
                        isPrivate = username.isBlank(),
                        canPostMessages = canPost,
                        memberCount = sg?.memberCount ?: 0
                    )
                )
            }
        }
        return Result.success(results)
    }

    override suspend fun validateChannelAccess(chatId: Long): Result<TelegramChannelInfo> {
        val chatObj = sendRequest(TdApi.GetChat(chatId))
            .getOrElse { return Result.failure(it) } as? TdApi.Chat
            ?: return Result.failure(IllegalStateException("Chat $chatId not found."))

        val type = chatObj.type as? TdApi.ChatTypeSupergroup
            ?: return Result.failure(IllegalArgumentException("Selected chat is not a Telegram channel."))
        if (!type.isChannel) {
            return Result.failure(IllegalArgumentException("Selected chat is a group, not a channel."))
        }

        val sg = sendRequest(TdApi.GetSupergroup(type.supergroupId)).getOrNull() as? TdApi.Supergroup
        val username = sg?.usernames?.editableUsername.orEmpty()
        val canPost = sg?.status is TdApi.ChatMemberStatusCreator ||
            (sg?.status as? TdApi.ChatMemberStatusAdministrator)?.rights?.canPostMessages == true ||
            chatObj.permissions?.canSendDocuments == true

        if (!canPost) {
            return Result.failure(
                IllegalStateException("You do not have permission to post documents to '${chatObj.title}'. Make sure your account is the channel owner or an admin with post permissions.")
            )
        }

        return Result.success(
            TelegramChannelInfo(
                chatId = chatObj.id,
                title = chatObj.title,
                username = username,
                isPrivate = username.isBlank(),
                canPostMessages = true,
                memberCount = sg?.memberCount ?: 0
            )
        )
    }

    override suspend fun resolveChannelByInput(input: String): Result<TelegramChannelInfo> {
        val trimmed = input.trim()
        val numericId = trimmed.toLongOrNull()
        if (numericId != null) {
            return validateChannelAccess(numericId)
        }
        if (trimmed.startsWith("https://t.me/+") || trimmed.startsWith("t.me/+") || trimmed.contains("joinchat/")) {
            val inviteInfo = sendRequest(TdApi.CheckChatInviteLink(trimmed))
                .getOrElse { return Result.failure(it) } as? TdApi.ChatInviteLinkInfo
                ?: return Result.failure(IllegalStateException("Invalid invite link."))
            if (inviteInfo.chatId != 0L) {
                return validateChannelAccess(inviteInfo.chatId)
            }
            return Result.failure(IllegalStateException("Join the private channel in Telegram first so TDLib can access it, then reconnect."))
        }
        val username = trimmed.removePrefix("@").removePrefix("https://t.me/").removePrefix("t.me/")
        val chat = sendRequest(TdApi.SearchPublicChat(username))
            .getOrElse { return Result.failure(it) } as? TdApi.Chat
            ?: return Result.failure(IllegalStateException("Channel '$trimmed' was not found."))
        return validateChannelAccess(chat.id)
    }

    override suspend fun connectSavedMessages(): Result<TelegramChannelInfo> {
        val me = sendRequest(TdApi.GetMe())
            .getOrElse { return Result.failure(it) } as? TdApi.User
            ?: return Result.failure(IllegalStateException("Sign in to Telegram first."))
        val chat = sendRequest(TdApi.CreatePrivateChat(me.id, false))
            .getOrElse { return Result.failure(it) } as? TdApi.Chat
            ?: return Result.failure(IllegalStateException("Could not open Saved Messages chat."))
        return Result.success(
            TelegramChannelInfo(
                chatId = chat.id,
                title = "Saved Messages",
                username = me.usernames?.editableUsername.orEmpty(),
                isPrivate = true,
                canPostMessages = true,
                memberCount = 1
            )
        )
    }

    override suspend fun uploadDocument(
        chatId: Long,
        localFilePath: String,
        caption: String,
        onProgress: (uploadedBytes: Long, totalBytes: Long) -> Unit
    ): Result<TelegramUploadedMessage> {
        val file = File(localFilePath)
        if (!file.exists() || !file.canRead()) {
            return Result.failure(IllegalArgumentException("Source file does not exist or is unreadable."))
        }
        val totalBytes = file.length()
        if (totalBytes <= 0L) {
            return Result.failure(IllegalArgumentException("Cannot upload an empty (0 byte) file to Telegram."))
        }
        // Standard Telegram MTProto limit is 2 GB (4 GB for Telegram Premium)
        val maxLimit = 4L * 1024L * 1024L * 1024L
        if (totalBytes > maxLimit) {
            return Result.failure(IllegalArgumentException("File exceeds Telegram's 4 GB maximum file size limit."))
        }

        val inputDoc = TdApi.InputMessageDocument().apply {
            document = TdApi.InputDocument(
                TdApi.InputFileLocal(localFilePath),
                null,
                true
            )
            this.caption = TdApi.FormattedText(caption, emptyArray())
        }

        val sendReq = TdApi.SendMessage().apply {
            this.chatId = chatId
            topicId = null
            replyTo = null
            options = TdApi.MessageSendOptions().apply {
                disableNotification = true
                fromBackground = true
            }
            replyMarkup = null
            inputMessageContent = inputDoc
        }

        val tempMsgObj = sendRequest(sendReq).getOrElse { return Result.failure(it) } as? TdApi.Message
            ?: return Result.failure(IllegalStateException("Unexpected TDLib SendMessage response"))

        val tempMsgId = tempMsgObj.id
        val docFileId = extractDocumentFileId(tempMsgObj)
        val completion = CompletableDeferred<Result<TdApi.Message>>()
        pendingSendCompletions[tempMsgId] = completion

        if (docFileId != 0) {
            fileProgressCallbacks[docFileId] = { progress ->
                val expected = progress.expectedSize.takeIf { it > 0L } ?: totalBytes
                onProgress(progress.uploadedSize.coerceAtMost(expected), expected)
            }
        }

        return try {
            val finalMsgResult = withTimeout(UPLOAD_TIMEOUT_MS) { completion.await() }
            finalMsgResult.map { finalMsg ->
                val finalDoc = extractDocumentInfo(finalMsg)
                onProgress(totalBytes, totalBytes)
                TelegramUploadedMessage(
                    chatId = finalMsg.chatId,
                    messageId = finalMsg.id,
                    fileId = finalDoc?.fileId ?: docFileId,
                    remoteFileId = finalDoc?.remoteId.orEmpty()
                )
            }
        } catch (_: TimeoutCancellationException) {
            Result.failure(IllegalStateException("Upload timed out waiting for Telegram confirmation."))
        } finally {
            pendingSendCompletions.remove(tempMsgId)
            if (docFileId != 0) fileProgressCallbacks.remove(docFileId)
        }
    }

    override suspend fun downloadFile(
        fileId: Int,
        remoteFileId: String?,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): Result<String> {
        var resolvedFileId = fileId
        if (resolvedFileId <= 0 && !remoteFileId.isNullOrBlank()) {
            val remoteObj = sendRequest(TdApi.GetRemoteFile(remoteFileId, TdApi.FileTypeDocument()))
                .getOrElse { return Result.failure(it) } as? TdApi.File
                ?: return Result.failure(IllegalStateException("Could not resolve remote Telegram file reference."))
            resolvedFileId = remoteObj.id
        }
        if (resolvedFileId <= 0) {
            return Result.failure(IllegalArgumentException("Missing valid Telegram file reference."))
        }

        val existingObj = sendRequest(TdApi.GetFile(resolvedFileId)).getOrNull() as? TdApi.File
        if (existingObj?.local?.isDownloadingCompleted == true && existingObj.local.path.isNotBlank()) {
            val existingFile = File(existingObj.local.path)
            if (existingFile.exists()) {
                val size = existingObj.expectedSize.takeIf { it > 0L } ?: existingFile.length()
                onProgress(size, size)
                return Result.success(existingObj.local.path)
            }
        }

        val deferred = CompletableDeferred<Result<String>>()
        downloadCompletions[resolvedFileId] = deferred
        fileProgressCallbacks[resolvedFileId] = { progress ->
            val total = progress.expectedSize.coerceAtLeast(1L)
            onProgress(progress.downloadedSize.coerceAtMost(total), total)
        }

        val startRes = sendRequest(TdApi.DownloadFile(resolvedFileId, 16, 0L, 0L, false))
        if (startRes.isFailure) {
            downloadCompletions.remove(resolvedFileId)
            fileProgressCallbacks.remove(resolvedFileId)
            return Result.failure(startRes.exceptionOrNull() ?: IllegalStateException("Download failed"))
        }

        return try {
            withTimeout(UPLOAD_TIMEOUT_MS) { deferred.await() }
        } catch (_: TimeoutCancellationException) {
            Result.failure(IllegalStateException("Download timed out."))
        } finally {
            downloadCompletions.remove(resolvedFileId)
            fileProgressCallbacks.remove(resolvedFileId)
        }
    }

    override suspend fun cancelDownload(fileId: Int) {
        if (fileId <= 0) return
        sendRequest(TdApi.CancelDownloadFile(fileId, false))
        downloadCompletions.remove(fileId)?.complete(Result.failure(IllegalStateException("Download cancelled")))
        fileProgressCallbacks.remove(fileId)
    }

    override suspend fun deleteMessages(chatId: Long, messageIds: List<Long>): Result<Unit> {
        if (messageIds.isEmpty()) return Result.success(Unit)
        return sendRequest(TdApi.DeleteMessages(chatId, messageIds.toLongArray(), true))
            .map { Unit }
    }

    override suspend fun fetchChannelMessages(chatId: Long, maxMessages: Int): Result<List<TelegramChannelMessage>> {
        val collected = mutableListOf<TelegramChannelMessage>()
        var fromMessageId = 0L
        val pageSize = 50

        while (collected.size < maxMessages) {
            val req = TdApi.GetChatHistory(chatId, fromMessageId, 0, pageSize, false)
            val messagesObj = sendRequest(req).getOrElse { return Result.failure(it) } as? TdApi.Messages
                ?: break
            val batch = messagesObj.messages
            if (batch.isEmpty()) break

            for (msg in batch) {
                fromMessageId = msg.id
                val docInfo = extractDocumentInfo(msg) ?: continue
                collected.add(
                    TelegramChannelMessage(
                        chatId = msg.chatId,
                        messageId = msg.id,
                        dateEpochSeconds = msg.date.toLong(),
                        fileName = docInfo.fileName,
                        mimeType = docInfo.mimeType,
                        fileSize = docInfo.size,
                        fileId = docInfo.fileId,
                        remoteFileId = docInfo.remoteId,
                        caption = docInfo.caption
                    )
                )
            }
            if (batch.size < pageSize) break
        }
        return Result.success(collected)
    }

    override fun clearError() {
        _lastError.value = null
    }

    private suspend fun sendRequest(function: TdApi.Function<*>): Result<TdApi.Object> {
        val activeClient = awaitPublishedClient() ?: run {
            val detail = when (val st = _authState.value) {
                is TelegramAuthState.MissingCredentials -> st.message
                is TelegramAuthState.NativeLibraryUnavailable -> st.reason
                is TelegramAuthState.Initializing -> "Telegram TDLib is still initializing. Please wait a moment."
                is TelegramAuthState.Error -> st.message
                else -> "Telegram TDLib client is not running. Tap Retry Initialization."
            }
            return Result.failure(IllegalStateException(detail))
        }
        return try {
            withTimeout(REQUEST_TIMEOUT_MS) {
                suspendCancellableCoroutine { cont ->
                    activeClient.send(function) { result ->
                        if (!cont.isActive) return@send
                        if (result is TdApi.Error) {
                            cont.resume(Result.failure(IllegalStateException(formatTdError(result.code, result.message))))
                        } else {
                            cont.resume(Result.success(result))
                        }
                    }
                }
            }
        } catch (_: TimeoutCancellationException) {
            Result.failure(IllegalStateException("Telegram request timed out. Check your internet connection."))
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    internal fun formatTdError(code: Int, message: String): String {
        return when {
            code == 429 || message.contains("FLOOD_WAIT", ignoreCase = true) ->
                "Telegram rate limit reached ($message). Wait before retrying."
            message.contains("API_ID_INVALID", ignoreCase = true) ||
                message.contains("API_ID_PUBLISHED_FLOOD", ignoreCase = true) ->
                "Telegram rejected the configured API ID / API Hash ($message). Verify TELEGRAM_API_ID and TELEGRAM_API_HASH in your build secrets."
            message.contains("PHONE_NUMBER_INVALID", ignoreCase = true) ->
                "Invalid phone number format. Include your country code (e.g. +880...)."
            message.contains("PHONE_NUMBER_BANNED", ignoreCase = true) ->
                "This phone number is restricted by Telegram."
            message.contains("PHONE_NUMBER_UNOCCUPIED", ignoreCase = true) ->
                "No Telegram account exists for this phone number yet."
            message.contains("PHONE_CODE_INVALID", ignoreCase = true) ->
                "Incorrect verification code. Please double-check and try again."
            message.contains("PHONE_CODE_EMPTY", ignoreCase = true) ->
                "Verification code cannot be empty."
            message.contains("PHONE_CODE_EXPIRED", ignoreCase = true) ->
                "Verification code expired. Tap Resend code to request a new one."
            message.contains("PASSWORD_HASH_INVALID", ignoreCase = true) ->
                "Incorrect two-step verification password."
            message.contains("SESSION_EXPIRED", ignoreCase = true) || code == 401 ->
                "Telegram session expired or revoked. Please sign in again."
            else -> "Telegram error ($code): $message"
        }
    }

    private data class ExtractedDoc(
        val fileId: Int,
        val remoteId: String,
        val fileName: String,
        val mimeType: String,
        val size: Long,
        val caption: String
    )

    private fun extractDocumentFileId(msg: TdApi.Message): Int = extractDocumentInfo(msg)?.fileId ?: 0

    private fun extractDocumentInfo(msg: TdApi.Message): ExtractedDoc? {
        return when (val content = msg.content) {
            is TdApi.MessageDocument -> {
                val doc = content.document
                ExtractedDoc(
                    fileId = doc.document.id,
                    remoteId = doc.document.remote?.id.orEmpty(),
                    fileName = doc.fileName.ifBlank { "file_${msg.id}" },
                    mimeType = doc.mimeType.ifBlank { "application/octet-stream" },
                    size = doc.document.expectedSize.takeIf { it > 0L } ?: doc.document.size,
                    caption = content.caption?.text.orEmpty()
                )
            }
            is TdApi.MessageVideo -> {
                val video = content.video
                ExtractedDoc(
                    fileId = video.video.id,
                    remoteId = video.video.remote?.id.orEmpty(),
                    fileName = video.fileName.ifBlank { "video_${msg.id}.mp4" },
                    mimeType = video.mimeType.ifBlank { "video/mp4" },
                    size = video.video.expectedSize.takeIf { it > 0L } ?: video.video.size,
                    caption = content.caption?.text.orEmpty()
                )
            }
            is TdApi.MessageAudio -> {
                val audio = content.audio
                ExtractedDoc(
                    fileId = audio.audio.id,
                    remoteId = audio.audio.remote?.id.orEmpty(),
                    fileName = audio.fileName.ifBlank { "audio_${msg.id}.mp3" },
                    mimeType = audio.mimeType.ifBlank { "audio/mpeg" },
                    size = audio.audio.expectedSize.takeIf { it > 0L } ?: audio.audio.size,
                    caption = content.caption?.text.orEmpty()
                )
            }
            is TdApi.MessagePhoto -> {
                val largest = content.photo.sizes.maxByOrNull { it.photo.expectedSize } ?: return null
                ExtractedDoc(
                    fileId = largest.photo.id,
                    remoteId = largest.photo.remote?.id.orEmpty(),
                    fileName = "photo_${msg.id}.jpg",
                    mimeType = "image/jpeg",
                    size = largest.photo.expectedSize.takeIf { it > 0L } ?: largest.photo.size,
                    caption = content.caption?.text.orEmpty()
                )
            }
            else -> null
        }
    }
}
