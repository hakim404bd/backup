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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Visibility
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.core.security.FormatUtils
import com.example.telegram.TelegramAuthState
import com.example.ui.MainViewModel
import com.example.ui.components.DeveloperBrandBadge
import com.example.ui.theme.AccentPreset
import com.example.ui.theme.DarkCharcoalCard
import com.example.ui.theme.DeepNavyBackground
import com.example.ui.theme.InkBlack
import com.example.ui.theme.PaperBackground
import com.example.ui.theme.PaperSurface
import com.example.ui.theme.TelegramBlue
import com.example.ui.theme.WarmNoticeTint
import com.example.ui.theme.WarmShieldBg
import com.example.ui.theme.WarmShieldTint

@Composable
fun SettingsScreen(
    viewModel: MainViewModel,
    onNavigateBack: (() -> Unit)? = null,
    onOpenTelegramSetup: () -> Unit,
    onOpenVault: () -> Unit,
    onOpenUploadBackup: () -> Unit
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val authState by viewModel.telegramAuthState.collectAsStateWithLifecycle()
    val cacheSizeBytes by viewModel.cacheSizeBytes.collectAsStateWithLifecycle()

    var responsibilityExpanded by remember { mutableStateOf(false) }
    var showRecoveryGuideDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.refreshCacheSize()
    }

    val isDark = settings.darkTheme

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 18.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Screenshot 7 Top circular Back button + Large bold "Settings"
        item {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                if (onNavigateBack != null) {
                    Surface(
                        onClick = onNavigateBack,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shadowElevation = if (isDark) 0.dp else 1.dp,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
                Text(
                    text = "Settings",
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.6).sp
                    ),
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
        }

        // Screenshot 7 Warm Expandable "Your Telegram account, your responsibility" card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { responsibilityExpanded = !responsibilityExpanded },
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isDark) MaterialTheme.colorScheme.surfaceContainer else WarmNoticeTint
                )
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (isDark) WarmShieldTint.copy(alpha = 0.2f) else WarmShieldBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Shield, contentDescription = null, tint = WarmShieldTint)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Your Telegram account, your responsibility",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "4 things to know · 1 min read",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = if (responsibilityExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = "Expand details",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    AnimatedVisibility(visible = responsibilityExpanded) {
                        Text(
                            text = "1. Standard private Telegram channels are Telegram cloud storage, not E2EE Secret Chats. Use Private Vault for AES-256-GCM encryption before upload.\n" +
                                "2. Android Keystore keys and TDLib login sessions do not survive app uninstall or factory reset — always save your Vault Recovery Key.\n" +
                                "3. Keep your personal APK private: credentials compiled into an APK can potentially be extracted if decompiled.\n" +
                                "4. Backups Masters never deletes your cloud files when local device files are removed.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // --- APPEARANCE (Screenshot 7 Visual Theme Preview Cards — Paper & Obsidian Navy, NO Pro locks!) ---
        item { SettingsSectionTitle("Appearance") }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ThemePreviewCard(
                    title = "Paper",
                    subtitle = "Backups default",
                    selected = !settings.darkTheme,
                    previewBg = PaperBackground,
                    previewCard = PaperSurface,
                    previewBar = InkBlack,
                    onClick = { viewModel.updateAppearance(darkTheme = false) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("theme_paper_card")
                )
                ThemePreviewCard(
                    title = "Obsidian Navy",
                    subtitle = "Deep dark mode",
                    selected = settings.darkTheme,
                    previewBg = DeepNavyBackground,
                    previewCard = DarkCharcoalCard,
                    previewBar = TelegramBlue,
                    onClick = { viewModel.updateAppearance(darkTheme = true) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("theme_obsidian_card")
                )
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Accent color (Dark Mode)", style = MaterialTheme.typography.titleSmall)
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

        // --- FILE MANAGEMENT (Screenshot 8 exact toggles) ---
        item { SettingsSectionTitle("File management") }
        item {
            SettingsToggleCard(
                icon = Icons.Default.Visibility,
                title = "Show hidden files",
                subtitle = "Files and folders starting with a dot",
                checked = settings.showHiddenFiles,
                onCheckedChange = { viewModel.updateFileManagementSettings(showHiddenFiles = it) }
            )
        }
        item {
            SettingsToggleCard(
                icon = Icons.AutoMirrored.Filled.Sort,
                title = "Show file extensions",
                subtitle = "Display .pdf, .jpg and so on",
                checked = settings.showFileExtensions,
                onCheckedChange = { viewModel.updateFileManagementSettings(showFileExtensions = it) }
            )
        }
        item {
            SettingsToggleCard(
                icon = Icons.Default.Security,
                title = "Confirm before deleting",
                subtitle = "Ask before removing cloud files",
                checked = settings.confirmBeforeDeleting,
                onCheckedChange = { viewModel.updateFileManagementSettings(confirmBeforeDeleting = it) }
            )
        }

        // --- SECURITY (Screenshot 8) ---
        item { SettingsSectionTitle("Security") }
        item {
            SettingsToggleCard(
                icon = Icons.Default.Lock,
                title = "App lock",
                subtitle = "Ask for fingerprint, face or screen lock to open Backups Masters",
                checked = settings.appLockEnabled,
                onCheckedChange = { viewModel.setAppLockEnabled(it) }
            )
        }
        item {
            SettingsActionCard(
                icon = Icons.Default.Shield,
                title = "Private Vault",
                subtitle = if (settings.vaultConfigured) {
                    "AES-256-GCM encrypted · Key ${settings.vaultKeyFingerprint} · PIN & recovery key"
                } else {
                    "End-to-end encrypted files, PIN, recovery key and auto-lock"
                },
                onClick = onOpenVault,
                testTag = "settings_vault_row"
            )
        }
        item {
            SettingsToggleCard(
                icon = Icons.Default.Fingerprint,
                title = "Vault biometric unlock",
                subtitle = "Use Android BiometricPrompt to unlock Private Vault",
                checked = settings.vaultBiometricEnabled,
                onCheckedChange = { viewModel.updateVaultSettings(biometric = it) }
            )
        }
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Vault auto-lock timeout", style = MaterialTheme.typography.titleSmall)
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

        // --- TRANSFERS & FOLDER SYNC (Screenshot 6) ---
        item { SettingsSectionTitle("Transfers") }
        item {
            SettingsToggleCard(
                icon = Icons.Default.CloudQueue,
                title = "Upload on Wi-Fi only",
                subtitle = "Avoid using mobile data for uploads",
                checked = settings.wifiOnly,
                onCheckedChange = { viewModel.updateBackupConfig(wifiOnly = it, allowMobileData = !it) }
            )
        }
        item {
            SettingsToggleCard(
                icon = Icons.Default.Sync,
                title = "Charging only",
                subtitle = "Wait until device is plugged in for scheduled backups",
                checked = settings.chargingOnly,
                onCheckedChange = { viewModel.updateBackupConfig(chargingOnly = it) }
            )
        }

        item { SettingsSectionTitle("Folder sync & Telegram") }
        item {
            SettingsActionCard(
                icon = Icons.Default.CloudDone,
                title = "Telegram account & channel",
                subtitle = when (val st = authState) {
                    is TelegramAuthState.Ready -> "${st.displayName} · ${settings.connectedChannelTitle.ifBlank { "Pick private channel or Saved Messages" }}"
                    else -> "Sign in with your phone number via TDLib MTProto"
                },
                onClick = onOpenTelegramSetup,
                testTag = "settings_telegram_row"
            )
        }
        item {
            SettingsActionCard(
                icon = Icons.Default.Sync,
                title = "Assign a folder to sync",
                subtitle = "Keep device folders backed up automatically · Root backup included",
                onClick = onOpenUploadBackup
            )
        }

        // --- STORAGE (Screenshot 6) ---
        item { SettingsSectionTitle("Storage") }
        item {
            SettingsToggleCard(
                icon = Icons.Default.PlayCircle,
                title = "Background audio playback",
                subtitle = "Continue audio & music via Media3 when minimized",
                checked = settings.backgroundAudioEnabled,
                onCheckedChange = { viewModel.updateMediaSettings(backgroundAudio = it) }
            )
        }
        item {
            SettingsActionCard(
                icon = Icons.Default.CleaningServices,
                title = "Clear download cache",
                subtitle = "Using ${FormatUtils.formatBytes(cacheSizeBytes)} · Opened cloud files kept on this phone. Your files stay safe in Telegram.",
                onClick = { viewModel.clearMediaCache() },
                testTag = "settings_clear_cache_row"
            )
        }

        // --- ADVANCED (Screenshot 6) ---
        item { SettingsSectionTitle("Advanced") }
        item {
            SettingsActionCard(
                icon = Icons.Default.Restore,
                title = "Rebuild file index",
                subtitle = "Rescan your Telegram channel to refresh files after reinstall",
                onClick = { showRecoveryGuideDialog = true }
            )
        }
        item {
            SettingsActionCard(
                icon = Icons.Default.Info,
                title = "About Backups Masters",
                subtitle = "Version ${BuildConfig.VERSION_NAME} · Developed by HAKIM404BD · Personal edition",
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
                    "Follow these steps after reinstalling Backups Masters or switching phones:\n\n" +
                        "1. Install Backups Masters.\n" +
                        "2. Sign in with your Telegram phone number.\n" +
                        "3. Reconnect your private channel or Saved Messages.\n" +
                        "4. Tap 'Scan & Rebuild File Library' to restore folders, metadata, and Vault entries.\n" +
                        "5. Open Private Vault -> 'Restore with Recovery Key' to decrypt Vault items.\n" +
                        "6. Re-enable Auto Backup folders under Cloud -> Auto Backup."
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
            title = { Text("Backups Masters") },
            text = {
                Text(
                    "Version ${BuildConfig.VERSION_NAME} (${BuildConfig.APPLICATION_ID})\n" +
                        "Developed by HAKIM404BD\n\n" +
                        "• Personal private application — zero ads, zero paywalls, zero third-party analytics.\n" +
                        "• Uses official Telegram MTProto via TDLib (never Bot API).\n" +
                        "• Private Vault encrypts files locally with AES-256-GCM + Android Keystore before upload.\n" +
                        "• All secrets are redacted from logs."
                )
            },
            confirmButton = {
                TextButton(onClick = { showPrivacyDialog = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun ThemePreviewCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    previewBg: Color,
    previewCard: Color,
    previewBar: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.clickable { onClick() },
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) TelegramBlue else MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(78.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(previewBg)
                    .padding(10.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.65f)
                            .height(10.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(previewBar)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(34.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(previewCard)
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(34.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(previewCard)
                        )
                    }
                }
                if (selected) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .align(Alignment.TopEnd)
                            .clip(CircleShape)
                            .background(TelegramBlue),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Check, contentDescription = "Selected", tint = Color.White, modifier = Modifier.size(14.dp))
                    }
                }
            }
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun SettingsSectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 6.dp, start = 4.dp)
    )
}

@Composable
private fun SettingsActionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    testTag: String = ""
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (testTag.isNotEmpty()) Modifier.testTag(testTag) else Modifier)
            .clickable { onClick() },
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium))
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
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium))
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(4.dp))
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}
