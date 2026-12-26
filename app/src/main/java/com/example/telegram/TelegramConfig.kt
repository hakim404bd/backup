package com.example.telegram

import com.example.BuildConfig

/**
 * Reads Telegram MTProto API credentials injected via BuildConfig from `.env` / AI Studio Secrets.
 * Never hardcodes production secrets in source code and always redacts apiHash in logs.
 */
data class TelegramApiCredentials(
    val apiId: Int,
    val apiHash: String
) {
    override fun toString(): String = "TelegramApiCredentials(apiId=$apiId, apiHash=[REDACTED])"
}

object TelegramConfigProvider {
    private val validHashRegex = Regex("^[0-9a-fA-F]{32}$")

    fun resolveCredentials(): TelegramApiCredentials? {
        val rawId = BuildConfig.TELEGRAM_API_ID.trim()
        val rawHash = BuildConfig.TELEGRAM_API_HASH.trim()
        val parsedId = rawId.toIntOrNull() ?: return null
        if (parsedId <= 0) return null
        if (!validHashRegex.matches(rawHash)) return null
        return TelegramApiCredentials(apiId = parsedId, apiHash = rawHash)
    }

    fun isConfigured(): Boolean = resolveCredentials() != null

    fun maskedSummary(): String {
        val creds = resolveCredentials()
        return if (creds != null) {
            "API ID ${creds.apiId} • Hash configured (redacted)"
        } else {
            "Telegram API credentials not configured in Secrets / .env"
        }
    }
}
