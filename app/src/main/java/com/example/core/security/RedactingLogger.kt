package com.example.core.security

import android.util.Log

/**
 * Redacts sensitive material (API hashes, phone numbers, OTP codes, recovery keys, passwords)
 * before emitting any diagnostic log line.
 */
object RedactingLogger {
    private val hex32Regex = Regex("""\b[0-9a-fA-F]{32,64}\b""")
    private val phoneRegex = Regex("""\+?[0-9]{7,15}""")
    private val recoveryKeyRegex = Regex("""([A-Z2-7]{4}-){3,}[A-Z2-7]{4}""")
    private val secretFieldRegex = Regex(
        """(apiHash|api_hash|password|code|pin|secret|token|dek|key)\s*[:=]\s*[^\s,;]+""",
        RegexOption.IGNORE_CASE
    )

    fun redact(input: String): String {
        var sanitized = secretFieldRegex.replace(input) { match ->
            "${match.groupValues[1]}=[REDACTED]"
        }
        sanitized = recoveryKeyRegex.replace(sanitized, "[REDACTED_RECOVERY_KEY]")
        sanitized = hex32Regex.replace(sanitized, "[REDACTED_HEX]")
        sanitized = phoneRegex.replace(sanitized, "[REDACTED_NUM]")
        return sanitized
    }

    fun d(tag: String, message: String) {
        runCatching { Log.d(tag, redact(message)) }
    }

    fun i(tag: String, message: String) {
        runCatching { Log.i(tag, redact(message)) }
    }

    fun w(tag: String, message: String, throwable: Throwable? = null) {
        runCatching {
            if (throwable != null) {
                Log.w(tag, redact(message), throwable)
            } else {
                Log.w(tag, redact(message))
            }
        }
    }

    fun e(tag: String, message: String, throwable: Throwable? = null) {
        runCatching {
            if (throwable != null) {
                Log.e(tag, redact(message), throwable)
            } else {
                Log.e(tag, redact(message))
            }
        }
    }
}
