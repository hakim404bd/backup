package com.example.telegram

sealed interface TelegramAuthState {
    data object Initializing : TelegramAuthState
    data class MissingCredentials(val message: String) : TelegramAuthState
    data class NativeLibraryUnavailable(val reason: String) : TelegramAuthState
    data object WaitingForPhone : TelegramAuthState
    data class WaitingForQrConfirmation(val link: String) : TelegramAuthState
    data class WaitingForCode(
        val phoneNumber: String,
        val codeLength: Int = 5,
        val deliveryDescription: String = "your Telegram app",
        val deliveryMessage: String = "We sent a code to your Telegram app. Check the chat from \"Telegram\" on any device you're signed in on.",
        val timeoutSeconds: Int = 60,
        val hasNextType: Boolean = true
    ) : TelegramAuthState
    data class WaitingForPassword(val passwordHint: String) : TelegramAuthState
    data class UnsupportedAuth(val isRegistration: Boolean) : TelegramAuthState
    data class Ready(
        val userId: Long = 0L,
        val displayName: String = "",
        val username: String = "",
        val phoneMasked: String = ""
    ) : TelegramAuthState
    data object LoggingOut : TelegramAuthState
    data object Closed : TelegramAuthState
    data class Error(val message: String) : TelegramAuthState
}

enum class TelegramConnectionStatus(val label: String) {
    CONNECTING("Connecting"),
    WAITING_FOR_NETWORK("Waiting for network"),
    CONNECTING_TO_PROXY("Connecting to proxy"),
    UPDATING("Updating"),
    READY("Connected"),
    DISCONNECTED("Disconnected")
}

data class TelegramChannelInfo(
    val chatId: Long,
    val title: String,
    val username: String = "",
    val isPrivate: Boolean = true,
    val canPostMessages: Boolean = false,
    val memberCount: Int = 0
)

data class TelegramFileProgress(
    val fileId: Int,
    val remoteId: String,
    val localPath: String,
    val expectedSize: Long,
    val uploadedSize: Long,
    val downloadedSize: Long,
    val isUploadingActive: Boolean,
    val isUploadingCompleted: Boolean,
    val isDownloadingActive: Boolean,
    val isDownloadingCompleted: Boolean
)

data class TelegramUploadedMessage(
    val chatId: Long,
    val messageId: Long,
    val fileId: Int,
    val remoteFileId: String
)

data class TelegramChannelMessage(
    val chatId: Long,
    val messageId: Long,
    val dateEpochSeconds: Long,
    val fileName: String,
    val mimeType: String,
    val fileSize: Long,
    val fileId: Int,
    val remoteFileId: String,
    val caption: String
)
