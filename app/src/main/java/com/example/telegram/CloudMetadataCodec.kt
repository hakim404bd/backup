package com.example.telegram

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Structured metadata envelope embedded in Telegram channel document captions.
 * Enables deterministic folder mapping, SHA-256 deduplication, Vault recovery,
 * and complete library rebuild after reinstalling Backups Masters.
 */
@Serializable
data class CloudBackupMetadata(
    val v: Int = 1,
    val app: String = "BM",
    val folder: String = "Documents",
    val name: String,
    val mime: String = "application/octet-stream",
    val cat: String = "OTHER",
    val size: Long = 0L,
    val sha256: String,
    val vault: Boolean = false,
    val keyFp: String? = null,
    val plainSha256: String? = null,
    val plainSize: Long? = null,
    val ts: Long = System.currentTimeMillis()
)

object CloudMetadataCodec {
    private const val PREFIX = "BM_META_V1:"

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    fun encodeCaption(meta: CloudBackupMetadata): String {
        val payload = json.encodeToString(meta)
        return "$PREFIX$payload"
    }

    fun decodeCaption(caption: String?): CloudBackupMetadata? {
        if (caption.isNullOrBlank()) return null
        val idx = caption.indexOf(PREFIX)
        if (idx < 0) return null
        val jsonPart = caption.substring(idx + PREFIX.length).trim()
        return runCatching {
            json.decodeFromString<CloudBackupMetadata>(jsonPart)
        }.getOrNull()
    }
}
