package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.core.security.FormatUtils
import com.example.telegram.TelegramAuthState
import com.example.ui.MainViewModel
import com.example.ui.components.DeveloperBrandBadge
import com.example.ui.theme.AccentPreset
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.VaultAccent

@Composable
fun SettingsScreen(
    viewModel: MainViewModel,
    onOpenTelegramSetup: () -> Unit,
    onOpenVault: () -> Unit,
    onOpenUploadBackup: () -> Unit
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val authState by viewModel.telegramAuthState.collectAsStateWithLifecycle()
    val rootStatus by viewModel.rootStatus.collectAsStateWithLifecycle()
    val cacheSizeBytes by viewModel.cacheSizeBytes.collectAsStateWithLifecycle()

    var responsibilityExpanded by remember { mutableStateOf(false) }
    var showRecoveryGuideDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.refreshCacheSize()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Settings", style = MaterialTheme.typography.headlineLarge)
        }

        // Expandable "Your Telegram account, your responsibility" card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { responsibilityExpanded = !responsibilityExpanded },
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = BorderStroke(1.dp, StatusWarning.copy(alpha = 0.45f))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .background(StatusWarning.copy(alpha = 0.16f), RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Shield, contentDescription = null, tint = StatusWarning)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Your Telegram account, your responsibility", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "4 key facts • Security & APK boundaries",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = if (responsibilityExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = "Expand details"
                        )
                    }
                    AnimatedVisibility(visible = responsibilityExpanded) {
                        Text(
                            text = "1. Private Telegram channels are cloud-stored by Telegram and are NOT Secret Chat E2EE. Use Private Vault for AES-256-GCM encryption before upload.\n" +
                                "2. Android Keystore keys and TDLib login sessions do not survive app uninstall or factory reset — export and safely store your Vault Recovery Key.\n" +
                                "3. Keep this personal APK private: credentials compiled into an APK can potentially be extracted if the APK is decompiled.\n" +
                                "4. Backups Masters never deletes your cloud files merely because local files are removed.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // --- TELEGRAM ---
        item { SettingsSectionTitle("Telegram") }
        item {
            SettingsActionCard(
                icon = Icons.Default.CloudDone,
                title = "Account & Private Channel",
                subtitle = when (val st = authState) {
                    is TelegramAuthState.Ready -> "${st.displayName} • ${settings.connectedChannelTitle.ifBlank { "No channel selected" }}"
                    else -> "Sign in with Telegram MTProto & connect channel"
                },
                onClick = onOpenTelegramSetup,
                testTag = "settings_telegram_row"
            )
        }
        item {
            SettingsActionCard(
                icon = Icons.Default.Restore,
                title = "Rebuild File Library & Recovery Guide",
                subtitle = "Scan channel messages after reinstall & view Vault recovery steps",
                onClick = { showRecoveryGuideDialog = true }
            )
        }

        // --- BACKUP ---
        item { SettingsSectionTitle("Backup & Root") }
        item {
            SettingsToggleCard(
                icon = Icons.Default.Sync,
                title = "Upload on Wi-Fi only",
                subtitle = "Avoid using mobile data for scheduled backups",
                checked = settings.wifiOnly,
                onCheckedChange = { viewModel.updateBackupConfig(wifiOnly = it, allowMobileData = !it) }
            )
        }
        item {
            SettingsToggleCard(
                icon = Icons.Default.Sync,
                title = "Charging only",
                subtitle = "Wait until device is plugged in before running scheduled backup",
                checked = settings.chargingOnly,
                onCheckedChange = { viewModel.updateBackupConfig(chargingOnly = it) }
            )
        }
        item {
            SettingsActionCard(
                icon = Icons.Default.AdminPanelSettings,
                title = "Auto Backup & Root Backup (${rootStatus.provider.displayName})",
                subtitle = "Mode: ${settings.activeBackupMode.replace('_', ' ')} • Schedule: ${settings.backupIntervalHours}h",
                onClick = onOpenUploadBackup
            )
        }

        // --- PRIVATE VAULT & SECURITY ---
        item { SettingsSectionTitle("Private Vault & Security") }
        item {
            SettingsActionCard(
                icon = Icons.Default.Lock,
                title = "Private Vault (AES-256-GCM)",
                subtitle = if (settings.vaultConfigured) {
                    "Configured • Key ${settings.vaultKeyFingerprint} • PIN & Recovery Key"
                } else {
                    "Set up encrypted Private Vault"
                },
                iconTint = VaultAccent,
                onClick = onOpenVault,
                testTag = "settings_vault_row"
            )
        }
        item {
            SettingsToggleCard(
                icon = Icons.Default.Fingerprint,
                title = "Biometric Fingerprint Unlock",
                subtitle = "Use Android BiometricPrompt for Private Vault",
                checked = settings.vaultBiometricEnabled,
                onCheckedChange = { viewModel.updateVaultSettings(biometric = it) }
            )
        }
        item {
            SettingsToggleCard(
                icon = Icons.Default.Security,
                title = "App Lock",
                subtitle = "Require fingerprint or device lock when returning to Backups Masters",
                checked = settings.appLockEnabled,
                onCheckedChange = { viewModel.setAppLockEnabled(it) }
            )
        }
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Vault Auto-Lock Timeout", style = MaterialTheme.typography.titleSmall)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf(0 to "Immediate", 30 to "30s", 60 to "1 min", 300 to "5 min")) { (sec, label) ->
                            FilterChip(
                                selected = settings.vaultAutoLockSeconds == sec,
                                onClick = { viewModel.updateVaultSettings(autoLockSeconds = sec) },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }
        }

        // --- APPEARANCE ---
        item { SettingsSectionTitle("Appearance") }
        item {
            SettingsToggleCard(
                icon = Icons.Default.DarkMode,
                title = "Deep Navy Dark Theme",
                subtitle = if (settings.darkTheme) "Deep Navy & Dark Charcoal active" else "Light Paper theme active",
                checked = settings.darkTheme,
                onCheckedChange = { viewModel.updateAppearance(darkTheme = it) }
            )
        }
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Accent Color", style = MaterialTheme.typography.titleSmall)
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(AccentPreset.entries) { preset ->
                            FilterChip(
                                selected = settings.accentPresetKey == preset.key,
                                onClick = { viewModel.updateAppearance(accentKey = preset.key) },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .background(preset.primary, CircleShape)
                                    )
                                },
                                label = { Text(preset.label) }
                            )
                        }
                    }
                    Text("Language", style = MaterialTheme.typography.titleSmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("en" to "English", "bn" to "বাংলা (BN)").forEach { (code, label) ->
                            FilterChip(
                                selected = settings.languageCode == code,
                                onClick = { viewModel.updateAppearance(languageCode = code) },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }
        }

        // --- MEDIA & STORAGE ---
        item { SettingsSectionTitle("Media & Cache") }
        item {
            SettingsToggleCard(
                icon = Icons.Default.PlayCircle,
                title = "Background Audio Playback",
                subtitle = "Continue audio/music via Media3 session service when minimized",
                checked = settings.backgroundAudioEnabled,
                onCheckedChange = { viewModel.updateMediaSettings(backgroundAudio = it) }
            )
        }
        item {
            SettingsActionCard(
                icon = Icons.Default.CleaningServices,
                title = "Clear Download & Media Cache",
                subtitle = "Using ${FormatUtils.formatBytes(cacheSizeBytes)} locally. Cloud files remain safe in Telegram.",
                onClick = { viewModel.clearMediaCache() },
                testTag = "settings_clear_cache_row"
            )
        }

        // --- ABOUT ---
        item { SettingsSectionTitle("About") }
        item {
            SettingsActionCard(
                icon = Icons.Default.Info,
                title = "Privacy & Security Information",
                subtitle = "Personal use only • Zero ads • Zero telemetry • Version ${BuildConfig.VERSION_NAME}",
                onClick = { showPrivacyDialog = true }
            )
        }
        item {
            DeveloperBrandBadge(modifier = Modifier.fillMaxWidth())
        }
    }

    if (showRecoveryGuideDialog) {
        AlertDialog(
            onDismissRequest = { showRecoveryGuideDialog = false },
            title = { Text("Reinstall & Recovery Guide") },
            text = {
                Text(
                    "Follow these steps after reinstalling Backups Masters or switching devices:\n\n" +
                        "1. Install Backups Masters.\n" +
                        "2. Sign in with the same personal Telegram account (TDLib sessions do not survive uninstall).\n" +
                        "3. Reconnect the same private Telegram channel.\n" +
                        "4. Tap 'Scan Channel & Rebuild File Library' to restore folders, file metadata, and Vault references.\n" +
                        "5. Open Private Vault -> 'Restore with Recovery Key' and enter your saved Recovery Key (Android Keystore keys do not survive uninstall or factory reset).\n" +
                        "6. Re-enable Auto Backup folder rules under Upload -> Auto Backup."
                )
            },
            confirmButton = {
                Button(onClick = {
                    showRecoveryGuideDialog = false
                    onOpenTelegramSetup()
                }) { Text("Open Channel Sync") }
            },
            dismissButton = {
                TextButton(onClick = { showRecoveryGuideDialog = false }) { Text("Close") }
            }
        )
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = { Text("BACKUPS MASTERS") },
            text = {
                Text(
                    "Version ${BuildConfig.VERSION_NAME} (${BuildConfig.APPLICATION_ID})\n" +
                        "Developed by HAKIM404BD\n\n" +
                        "• Strictly private personal application — no SaaS, no Firebase Auth, no Google Login, no ads, and no analytics.\n" +
                        "• Uses official Telegram MTProto via TDLib (never Bot API).\n" +
                        "• Private Vault encrypts locally with AES-256-GCM + Android Keystore before upload.\n" +
                        "• Secrets are redacted from all diagnostic logs."
                )
            },
            confirmButton = {
                TextButton(onClick = { showPrivacyDialog = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun SettingsSectionTitle(title: String) {
    Text(
        text = title.uppercase(),
        style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 6.dp, start = 4.dp)
    )
}

@Composable
private fun SettingsActionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    iconTint: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.primary,
    testTag: String = ""
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier)
            .clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(iconTint.copy(alpha = 0.14f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SettingsToggleCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(4.dp))
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}
