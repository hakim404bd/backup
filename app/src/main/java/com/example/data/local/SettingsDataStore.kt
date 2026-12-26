package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "backups_masters_settings"
)

data class AppSettings(
    // Telegram connected channel
    val connectedChannelId: Long = 0L,
    val connectedChannelTitle: String = "",
    val connectedChannelUsername: String = "",
    val connectedChannelCanPost: Boolean = false,
    val lastChannelSyncAt: Long = 0L,

    // Backup settings
    val autoBackupEnabled: Boolean = false,
    val backupPaused: Boolean = false,
    val backupIntervalHours: Int = 12,
    val wifiOnly: Boolean = true,
    val allowMobileData: Boolean = false,
    val chargingOnly: Boolean = false,
    val activeBackupMode: String = BackupMode.STANDARD.name,
    val rootBackupEnabled: Boolean = false,

    // Vault settings (NO plaintext PIN or plaintext DEK ever stored here)
    val vaultConfigured: Boolean = false,
    val vaultBiometricEnabled: Boolean = true,
    val vaultAutoLockSeconds: Int = 60,
    val vaultKeyFingerprint: String = "",
    val vaultRecoveryExported: Boolean = false,

    // File Management Preferences
    val showHiddenFiles: Boolean = false,
    val showFileExtensions: Boolean = true,
    val confirmBeforeDeleting: Boolean = true,

    // Security & App Lock
    val appLockEnabled: Boolean = false,

    // Appearance (Paper Light default; Deep Navy Dark selectable in Settings -> Appearance)
    val darkTheme: Boolean = false,
    val accentPresetKey: String = "blue",
    val languageCode: String = "en",

    // Media
    val defaultPlaybackSpeed: Float = 1.0f,
    val backgroundAudioEnabled: Boolean = true,
    val maxMediaCacheMb: Int = 512
)

data class VaultKeyEnvelope(
    val pinSaltBase64: String,
    val pinHashBase64: String,
    val wrappedDekBase64: String,
    val wrappedDekIvBase64: String,
    val keyFingerprint: String
)

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val CONNECTED_CHANNEL_ID = longPreferencesKey("connected_channel_id")
        val CONNECTED_CHANNEL_TITLE = stringPreferencesKey("connected_channel_title")
        val CONNECTED_CHANNEL_USERNAME = stringPreferencesKey("connected_channel_username")
        val CONNECTED_CHANNEL_CAN_POST = booleanPreferencesKey("connected_channel_can_post")
        val LAST_CHANNEL_SYNC_AT = longPreferencesKey("last_channel_sync_at")

        val AUTO_BACKUP_ENABLED = booleanPreferencesKey("auto_backup_enabled")
        val BACKUP_PAUSED = booleanPreferencesKey("backup_paused")
        val BACKUP_INTERVAL_HOURS = intPreferencesKey("backup_interval_hours")
        val WIFI_ONLY = booleanPreferencesKey("wifi_only")
        val ALLOW_MOBILE_DATA = booleanPreferencesKey("allow_mobile_data")
        val CHARGING_ONLY = booleanPreferencesKey("charging_only")
        val ACTIVE_BACKUP_MODE = stringPreferencesKey("active_backup_mode")
        val ROOT_BACKUP_ENABLED = booleanPreferencesKey("root_backup_enabled")

        val VAULT_CONFIGURED = booleanPreferencesKey("vault_configured")
        val VAULT_BIOMETRIC_ENABLED = booleanPreferencesKey("vault_biometric_enabled")
        val VAULT_AUTO_LOCK_SECONDS = intPreferencesKey("vault_auto_lock_seconds")
        val VAULT_KEY_FINGERPRINT = stringPreferencesKey("vault_key_fingerprint")
        val VAULT_RECOVERY_EXPORTED = booleanPreferencesKey("vault_recovery_exported")

        // Keystore-wrapped cryptographic material only (never plaintext PIN or plaintext DEK)
        val VAULT_PIN_SALT = stringPreferencesKey("vault_pin_salt")
        val VAULT_PIN_HASH = stringPreferencesKey("vault_pin_hash")
        val VAULT_WRAPPED_DEK = stringPreferencesKey("vault_wrapped_dek")
        val VAULT_WRAPPED_DEK_IV = stringPreferencesKey("vault_wrapped_dek_iv")

        val SHOW_HIDDEN_FILES = booleanPreferencesKey("show_hidden_files")
        val SHOW_FILE_EXTENSIONS = booleanPreferencesKey("show_file_extensions")
        val CONFIRM_BEFORE_DELETING = booleanPreferencesKey("confirm_before_deleting")
        val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val ACCENT_PRESET = stringPreferencesKey("accent_preset")
        val LANGUAGE_CODE = stringPreferencesKey("language_code")
        val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
        val BACKGROUND_AUDIO = booleanPreferencesKey("background_audio")
        val MAX_MEDIA_CACHE_MB = intPreferencesKey("max_media_cache_mb")
    }

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        AppSettings(
            connectedChannelId = prefs[Keys.CONNECTED_CHANNEL_ID] ?: 0L,
            connectedChannelTitle = prefs[Keys.CONNECTED_CHANNEL_TITLE] ?: "",
            connectedChannelUsername = prefs[Keys.CONNECTED_CHANNEL_USERNAME] ?: "",
            connectedChannelCanPost = prefs[Keys.CONNECTED_CHANNEL_CAN_POST] ?: false,
            lastChannelSyncAt = prefs[Keys.LAST_CHANNEL_SYNC_AT] ?: 0L,
            autoBackupEnabled = prefs[Keys.AUTO_BACKUP_ENABLED] ?: false,
            backupPaused = prefs[Keys.BACKUP_PAUSED] ?: false,
            backupIntervalHours = prefs[Keys.BACKUP_INTERVAL_HOURS] ?: 12,
            wifiOnly = prefs[Keys.WIFI_ONLY] ?: true,
            allowMobileData = prefs[Keys.ALLOW_MOBILE_DATA] ?: false,
            chargingOnly = prefs[Keys.CHARGING_ONLY] ?: false,
            activeBackupMode = prefs[Keys.ACTIVE_BACKUP_MODE] ?: BackupMode.STANDARD.name,
            rootBackupEnabled = prefs[Keys.ROOT_BACKUP_ENABLED] ?: false,
            vaultConfigured = prefs[Keys.VAULT_CONFIGURED] ?: false,
            vaultBiometricEnabled = prefs[Keys.VAULT_BIOMETRIC_ENABLED] ?: true,
            vaultAutoLockSeconds = prefs[Keys.VAULT_AUTO_LOCK_SECONDS] ?: 60,
            vaultKeyFingerprint = prefs[Keys.VAULT_KEY_FINGERPRINT] ?: "",
            vaultRecoveryExported = prefs[Keys.VAULT_RECOVERY_EXPORTED] ?: false,
            showHiddenFiles = prefs[Keys.SHOW_HIDDEN_FILES] ?: false,
            showFileExtensions = prefs[Keys.SHOW_FILE_EXTENSIONS] ?: true,
            confirmBeforeDeleting = prefs[Keys.CONFIRM_BEFORE_DELETING] ?: true,
            appLockEnabled = prefs[Keys.APP_LOCK_ENABLED] ?: false,
            darkTheme = prefs[Keys.DARK_THEME] ?: false,
            accentPresetKey = prefs[Keys.ACCENT_PRESET] ?: "blue",
            languageCode = prefs[Keys.LANGUAGE_CODE] ?: "en",
            defaultPlaybackSpeed = prefs[Keys.PLAYBACK_SPEED] ?: 1.0f,
            backgroundAudioEnabled = prefs[Keys.BACKGROUND_AUDIO] ?: true,
            maxMediaCacheMb = prefs[Keys.MAX_MEDIA_CACHE_MB] ?: 512
        )
    }

    suspend fun currentSettings(): AppSettings = settingsFlow.first()

    suspend fun saveConnectedChannel(chatId: Long, title: String, username: String, canPost: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.CONNECTED_CHANNEL_ID] = chatId
            prefs[Keys.CONNECTED_CHANNEL_TITLE] = title
            prefs[Keys.CONNECTED_CHANNEL_USERNAME] = username
            prefs[Keys.CONNECTED_CHANNEL_CAN_POST] = canPost
            prefs[Keys.LAST_CHANNEL_SYNC_AT] = System.currentTimeMillis()
        }
    }

    suspend fun clearConnectedChannel() {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.CONNECTED_CHANNEL_ID] = 0L
            prefs[Keys.CONNECTED_CHANNEL_TITLE] = ""
            prefs[Keys.CONNECTED_CHANNEL_USERNAME] = ""
            prefs[Keys.CONNECTED_CHANNEL_CAN_POST] = false
        }
    }

    suspend fun updateLastSyncTime(timestamp: Long = System.currentTimeMillis()) {
        context.settingsDataStore.edit { it[Keys.LAST_CHANNEL_SYNC_AT] = timestamp }
    }

    suspend fun updateBackupSettings(
        autoEnabled: Boolean? = null,
        paused: Boolean? = null,
        intervalHours: Int? = null,
        wifiOnly: Boolean? = null,
        allowMobileData: Boolean? = null,
        chargingOnly: Boolean? = null,
        activeMode: String? = null,
        rootEnabled: Boolean? = null
    ) {
        context.settingsDataStore.edit { prefs ->
            autoEnabled?.let { prefs[Keys.AUTO_BACKUP_ENABLED] = it }
            paused?.let { prefs[Keys.BACKUP_PAUSED] = it }
            intervalHours?.let { prefs[Keys.BACKUP_INTERVAL_HOURS] = it }
            wifiOnly?.let { prefs[Keys.WIFI_ONLY] = it }
            allowMobileData?.let { prefs[Keys.ALLOW_MOBILE_DATA] = it }
            chargingOnly?.let { prefs[Keys.CHARGING_ONLY] = it }
            activeMode?.let { prefs[Keys.ACTIVE_BACKUP_MODE] = it }
            rootEnabled?.let { prefs[Keys.ROOT_BACKUP_ENABLED] = it }
        }
    }

    suspend fun saveVaultKeyEnvelope(envelope: VaultKeyEnvelope) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.VAULT_CONFIGURED] = true
            prefs[Keys.VAULT_PIN_SALT] = envelope.pinSaltBase64
            prefs[Keys.VAULT_PIN_HASH] = envelope.pinHashBase64
            prefs[Keys.VAULT_WRAPPED_DEK] = envelope.wrappedDekBase64
            prefs[Keys.VAULT_WRAPPED_DEK_IV] = envelope.wrappedDekIvBase64
            prefs[Keys.VAULT_KEY_FINGERPRINT] = envelope.keyFingerprint
        }
    }

    suspend fun readVaultKeyEnvelope(): VaultKeyEnvelope? {
        val prefs = context.settingsDataStore.data.first()
        val salt = prefs[Keys.VAULT_PIN_SALT] ?: return null
        val hash = prefs[Keys.VAULT_PIN_HASH] ?: return null
        val wrapped = prefs[Keys.VAULT_WRAPPED_DEK] ?: return null
        val iv = prefs[Keys.VAULT_WRAPPED_DEK_IV] ?: return null
        val fp = prefs[Keys.VAULT_KEY_FINGERPRINT] ?: ""
        return VaultKeyEnvelope(salt, hash, wrapped, iv, fp)
    }

    suspend fun updateVaultPinHash(saltBase64: String, hashBase64: String) {
        context.settingsDataStore.edit { prefs ->
            prefs[Keys.VAULT_PIN_SALT] = saltBase64
            prefs[Keys.VAULT_PIN_HASH] = hashBase64
        }
    }

    suspend fun updateVaultSettings(
        biometricEnabled: Boolean? = null,
        autoLockSeconds: Int? = null,
        recoveryExported: Boolean? = null
    ) {
        context.settingsDataStore.edit { prefs ->
            biometricEnabled?.let { prefs[Keys.VAULT_BIOMETRIC_ENABLED] = it }
            autoLockSeconds?.let { prefs[Keys.VAULT_AUTO_LOCK_SECONDS] = it }
            recoveryExported?.let { prefs[Keys.VAULT_RECOVERY_EXPORTED] = it }
        }
    }

    suspend fun updateAppearance(darkTheme: Boolean? = null, accentKey: String? = null, languageCode: String? = null) {
        context.settingsDataStore.edit { prefs ->
            darkTheme?.let { prefs[Keys.DARK_THEME] = it }
            accentKey?.let { prefs[Keys.ACCENT_PRESET] = it }
            languageCode?.let { prefs[Keys.LANGUAGE_CODE] = it }
        }
    }

    suspend fun updateMediaSettings(playbackSpeed: Float? = null, backgroundAudio: Boolean? = null, maxCacheMb: Int? = null) {
        context.settingsDataStore.edit { prefs ->
            playbackSpeed?.let { prefs[Keys.PLAYBACK_SPEED] = it }
            backgroundAudio?.let { prefs[Keys.BACKGROUND_AUDIO] = it }
            maxCacheMb?.let { prefs[Keys.MAX_MEDIA_CACHE_MB] = it }
        }
    }

    suspend fun setAppLockEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.APP_LOCK_ENABLED] = enabled }
    }

    suspend fun updateFileManagementSettings(
        showHiddenFiles: Boolean? = null,
        showFileExtensions: Boolean? = null,
        confirmBeforeDeleting: Boolean? = null
    ) {
        context.settingsDataStore.edit { prefs ->
            showHiddenFiles?.let { prefs[Keys.SHOW_HIDDEN_FILES] = it }
            showFileExtensions?.let { prefs[Keys.SHOW_FILE_EXTENSIONS] = it }
            confirmBeforeDeleting?.let { prefs[Keys.CONFIRM_BEFORE_DELETING] = it }
        }
    }
}
