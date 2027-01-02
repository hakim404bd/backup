package com.example.telegram

import android.content.Context
import com.example.BuildConfig

/**
 * Reads Telegram MTProto API credentials injected via BuildConfig from `.env` / AI Studio Secrets / GitHub Secrets,
 * with an optional app-private on-device fallback when an APK was built without build-time secrets.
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
    private const val PREFS_NAME = "backups_masters_tg_runtime_cfg"
    private const val KEY_RUNTIME_API_ID = "runtime_api_id"
    private const val KEY_RUNTIME_API_HASH = "runtime_api_hash"
    private val validHashRegex = Regex("^[0-9a-fA-F]{32}$")

    @Volatile
    private var runtimeApiId: String = ""

    @Volatile
    private var runtimeApiHash: String = ""

    fun loadRuntimeOverrides(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        runtimeApiId = prefs.getString(KEY_RUNTIME_API_ID, "").orEmpty()
        runtimeApiHash = prefs.getString(KEY_RUNTIME_API_HASH, "").orEmpty()
    }

    fun saveRuntimeCredentials(context: Context, rawApiId: String, rawApiHash: String): TelegramConfigCheckResult {
        val validated = validatePair(rawApiId, rawApiHash)
        if (validated is TelegramConfigCheckResult.Valid) {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit()
                .putString(KEY_RUNTIME_API_ID, validated.credentials.apiId.toString())
                .putString(KEY_RUNTIME_API_HASH, validated.credentials.apiHash)
                .apply()
            runtimeApiId = validated.credentials.apiId.toString()
            runtimeApiHash = validated.credentials.apiHash
        }
        return validated
    }

    fun clearRuntimeCredentials(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().clear().apply()
        runtimeApiId = ""
        runtimeApiHash = ""
    }

    fun resolveCredentials(): TelegramApiCredentials? {
        return when (val check = checkCredentials()) {
            is TelegramConfigCheckResult.Valid -> check.credentials
            is TelegramConfigCheckResult.Invalid -> null
        }
    }

    fun checkCredentials(
        rawApiId: String = BuildConfig.TELEGRAM_API_ID,
        rawApiHash: String = BuildConfig.TELEGRAM_API_HASH
    ): TelegramConfigCheckResult {
        val buildResult = validatePair(rawApiId, rawApiHash)
        if (buildResult is TelegramConfigCheckResult.Valid) {
            return buildResult
        }
        if (runtimeApiId.isNotBlank() || runtimeApiHash.isNotBlank()) {
            val runtimeResult = validatePair(runtimeApiId, runtimeApiHash)
            if (runtimeResult is TelegramConfigCheckResult.Valid) {
                return runtimeResult
            }
        }
        return buildResult
    }

    fun validatePair(rawApiId: String, rawApiHash: String): TelegramConfigCheckResult {
        var cleanedId = rawApiId.trim().trim('"', '\'')
        var cleanedHash = rawApiHash.trim().trim('"', '\'')

        // Gracefully recover if API ID and API Hash were accidentally entered in swapped order
        if (validHashRegex.matches(cleanedId) && cleanedHash.toIntOrNull()?.let { it > 0 } == true) {
            val tmp = cleanedId
            cleanedId = cleanedHash
            cleanedHash = tmp
        }

        val idMissing = cleanedId.isBlank() || cleanedId.startsWith("YOUR_", ignoreCase = true)
        val hashMissing = cleanedHash.isBlank() || cleanedHash.startsWith("YOUR_", ignoreCase = true)

        if (idMissing && hashMissing) {
            return TelegramConfigCheckResult.Invalid(
                "TELEGRAM_API_ID and TELEGRAM_API_HASH were not injected into this APK build. Enter your API ID & API Hash from my.telegram.org below (or add them to GitHub Actions Secrets and rebuild)."
            )
        }

        val parsedId = cleanedId.toIntOrNull()
        if (parsedId == null || parsedId <= 0) {
            return TelegramConfigCheckResult.Invalid(
                "TELEGRAM_API_ID is missing or not a valid positive integer (e.g. 12345678 from my.telegram.org)."
            )
        }

        if (hashMissing || !validHashRegex.matches(cleanedHash)) {
            return TelegramConfigCheckResult.Invalid(
                "TELEGRAM_API_HASH is missing or invalid (must be a 32-character hexadecimal string from my.telegram.org)."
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
            "Telegram API credentials not configured"
        }
    }
}
