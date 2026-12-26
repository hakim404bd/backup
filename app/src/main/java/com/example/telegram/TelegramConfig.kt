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

sealed interface TelegramConfigCheckResult {
    data class Valid(val credentials: TelegramApiCredentials) : TelegramConfigCheckResult
    data class Invalid(val reason: String) : TelegramConfigCheckResult
}

object TelegramConfigProvider {
    private val validHashRegex = Regex("^[0-9a-fA-F]{32}$")

    fun resolveCredentials(): TelegramApiCredentials? {
        return when (val check = checkCredentials(BuildConfig.TELEGRAM_API_ID, BuildConfig.TELEGRAM_API_HASH)) {
            is TelegramConfigCheckResult.Valid -> check.credentials
            is TelegramConfigCheckResult.Invalid -> null
        }
    }

    fun checkCredentials(
        rawApiId: String = BuildConfig.TELEGRAM_API_ID,
        rawApiHash: String = BuildConfig.TELEGRAM_API_HASH
    ): TelegramConfigCheckResult {
        val cleanedId = rawApiId.trim().trim('"', '\'')
        val cleanedHash = rawApiHash.trim().trim('"', '\'')

        val idMissing = cleanedId.isBlank() || cleanedId.startsWith("YOUR_", ignoreCase = true)
        val hashMissing = cleanedHash.isBlank() || cleanedHash.startsWith("YOUR_", ignoreCase = true)

        if (idMissing && hashMissing) {
            return TelegramConfigCheckResult.Invalid(
                "TELEGRAM_API_ID and TELEGRAM_API_HASH were not injected at build time. Add both in the AI Studio Secrets panel (or GitHub Actions Secrets / local gitignored .env) and rebuild the APK."
            )
        }

        val parsedId = cleanedId.toIntOrNull()
        if (parsedId == null || parsedId <= 0) {
            return TelegramConfigCheckResult.Invalid(
                "TELEGRAM_API_ID is missing or not a valid positive integer. Configure it in AI Studio Secrets (or .env) and rebuild."
            )
        }

        if (hashMissing || !validHashRegex.matches(cleanedHash)) {
            return TelegramConfigCheckResult.Invalid(
                "TELEGRAM_API_HASH is missing or invalid (must be a 32-character hexadecimal hash from my.telegram.org). Configure it in AI Studio Secrets (or .env) and rebuild."
            )
        }

        return TelegramConfigCheckResult.Valid(
            TelegramApiCredentials(apiId = parsedId, apiHash = cleanedHash)
        )
    }

    fun isConfigured(): Boolean = resolveCredentials() != null

    fun maskedSummary(): String {
        val creds = resolveCredentials()
        return if (creds != null) {
            "API ID ${creds.apiId} • Hash configured (redacted)"
        } else {
            "Telegram API credentials not configured in build secrets"
        }
    }
}
