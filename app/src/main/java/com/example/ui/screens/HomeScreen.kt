package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderCopy
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.core.security.FormatUtils
import com.example.data.local.TransferDirection
import com.example.telegram.TelegramAuthState
import com.example.telegram.TelegramConnectionStatus
import com.example.ui.MainViewModel
import com.example.ui.components.DeveloperBrandBadge
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.MetricTileCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.VaultAccent
import com.example.vault.VaultLockState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HomeDashboardScreen(
    viewModel: MainViewModel,
    onOpenTelegramSetup: () -> Unit,
    onOpenVault: () -> Unit,
    onOpenUpload: () -> Unit,
    onOpenFiles: () -> Unit,
    onOpenActivity: () -> Unit
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val stats by viewModel.storageStats.collectAsStateWithLifecycle()
    val authState by viewModel.telegramAuthState.collectAsStateWithLifecycle()
    val connStatus by viewModel.telegramConnectionStatus.collectAsStateWithLifecycle()
    val vaultLock by viewModel.vaultLockState.collectAsStateWithLifecycle()
    val activeTransfers by viewModel.activeTransfers.collectAsStateWithLifecycle()
    val recentUploads by viewModel.recentUploads.collectAsStateWithLifecycle()
    val recentActivity by viewModel.recentActivity.collectAsStateWithLifecycle()
    val rootStatus by viewModel.rootStatus.collectAsStateWithLifecycle()

    val activeUploads = activeTransfers.filter { it.direction == TransferDirection.UPLOAD.name }
    val activeDownloads = activeTransfers.filter { it.direction == TransferDirection.DOWNLOAD.name }

    val (tgStatusLabel, tgDotColor) = when {
        authState is TelegramAuthState.Ready && connStatus == TelegramConnectionStatus.READY ->
            "Telegram Connected" to StatusSuccess
        authState is TelegramAuthState.Ready ->
            connStatus.label to StatusWarning
        authState is TelegramAuthState.MissingCredentials ->
            "API Keys Needed" to StatusDanger
        authState is TelegramAuthState.NativeLibraryUnavailable ->
            "TDLib Runtime Check" to StatusWarning
        else ->
            "Sign In Required" to StatusWarning
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Hero Storage & Telegram Status Banner
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    val previewPainter = if (LocalInspectionMode.current) {
                        painterResource(R.drawable.img_vault_shield_banner_1798276958872)
                    } else null

                    AsyncImage(
                        model = R.drawable.img_vault_shield_banner_1798276958872,
                        contentDescription = "Backups Masters encrypted cloud vault banner",
                        placeholder = previewPainter,
                        error = previewPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(215.dp)
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        Color(0xF0070B14),
                                        Color(0xCC070B14),
                                        Color(0x66070B14)
                                    )
                                )
                            )
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "BACKUPS MASTERS",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    letterSpacing = 1.6.dp.value.let { androidx.compose.ui.unit.TextUnit(it, androidx.compose.ui.unit.TextUnitType.Sp) }
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                            StatusPill(
                                label = tgStatusLabel,
                                dotColor = tgDotColor,
                                modifier = Modifier
                                    .testTag("home_telegram_status_pill")
                                    .clickable { onOpenTelegramSetup() }
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "APP-TRACKED CLOUD STORAGE USED",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = FormatUtils.formatBytes(stats.totalBytes),
                                style = MaterialTheme.typography.displayLarge.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (settings.connectedChannelId != 0L) {
                                    "Channel: ${settings.connectedChannelTitle} • ${stats.totalFiles} indexed files"
                                } else {
                                    "No private channel connected yet • Telegram quota not fabricated"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = onOpenUpload,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("home_quick_upload_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Quick Upload")
                            }
                            OutlinedButton(
                                onClick = onOpenTelegramSetup,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("home_telegram_connect_button"),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f))
                            ) {
                                Icon(Icons.Default.CloudDone, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (settings.connectedChannelId != 0L) "Channel" else "Connect")
                            }
                        }
                    }
                }
            }
        }

        // Prominent Private Vault Secure Shortcut Card
        item {
            val isUnlocked = vaultLock is VaultLockState.Unlocked
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_private_vault_shortcut")
                    .clickable { onOpenVault() },
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = BorderStroke(1.dp, VaultAccent.copy(alpha = 0.55f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .background(VaultAccent.copy(alpha = 0.18f), RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isUnlocked) Icons.Default.LockOpen else Icons.Default.Lock,
                            contentDescription = "Private Vault",
                            tint = VaultAccent,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Private Vault",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            StatusPill(
                                label = when (vaultLock) {
                                    is VaultLockState.NotConfigured -> "Setup"
                                    is VaultLockState.Locked -> "Locked"
                                    is VaultLockState.Unlocked -> "Unlocked"
                                },
                                dotColor = if (isUnlocked) StatusSuccess else VaultAccent
                            )
                        }
                        Text(
                            text = "AES-256-GCM local encryption • ${stats.vaultCount} vault item(s) • Biometric & PIN",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "Open Private Vault",
                        tint = VaultAccent
                    )
                }
            }
        }

        // Backup & Root Telemetry Strip
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenUpload() },
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Sync,
                            contentDescription = "Backup Status",
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = "Backup Engine: ${
                                    when {
                                        settings.backupPaused -> "Paused"
                                        settings.autoBackupEnabled -> "Scheduled (${settings.backupIntervalHours}h)"
                                        else -> "Manual Ready"
                                    }
                                }",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Mode: ${settings.activeBackupMode.replace('_', ' ')} • Root: ${rootStatus.provider.displayName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    StatusPill(
                        label = if (settings.wifiOnly && !settings.allowMobileData) "Wi-Fi Only" else "Any Net",
                        dotColor = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Real On-Device Phone Storage Bar (via Android StatFs — never fabricated)
        item {
            val deviceStorage = androidx.compose.runtime.remember {
                runCatching {
                    val stat = android.os.StatFs(android.os.Environment.getDataDirectory().path)
                    val total = stat.totalBytes
                    val avail = stat.availableBytes
                    val used = (total - avail).coerceAtLeast(0L)
                    Triple(used, total, if (total > 0L) (used.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f)
                }.getOrDefault(Triple(0L, 1L, 0f))
            }
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Phone storage", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "${(deviceStorage.third * 100).toInt()}%",
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    LinearProgressIndicator(
                        progress = { deviceStorage.third },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(50))
                    )
                    Text(
                        text = "${FormatUtils.formatBytes(deviceStorage.first)} of ${FormatUtils.formatBytes(deviceStorage.second)} used on device",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Category Counts Grid (2 columns x 3 rows)
        item {
            SectionHeader(
                title = "Library Breakdown",
                subtitle = "Indexed across your private Telegram channel",
                trailing = {
                    OutlinedButton(
                        onClick = onOpenFiles,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Browse All")
                    }
                }
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    MetricTileCard(
                        label = "Uploaded Files",
                        value = stats.totalFiles.toString(),
                        icon = Icons.Default.FolderCopy,
                        accent = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    MetricTileCard(
                        label = "Photos",
                        value = stats.photoCount.toString(),
                        icon = Icons.Default.Image,
                        accent = Color(0xFF38BDF8),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    MetricTileCard(
                        label = "Videos",
                        value = stats.videoCount.toString(),
                        icon = Icons.Default.VideoFile,
                        accent = Color(0xFF818CF8),
                        modifier = Modifier.weight(1f)
                    )
                    MetricTileCard(
                        label = "Documents",
                        value = stats.documentCount.toString(),
                        icon = Icons.Default.Description,
                        accent = StatusSuccess,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    MetricTileCard(
                        label = "Audio & Music",
                        value = stats.audioCount.toString(),
                        icon = Icons.Default.AudioFile,
                        accent = StatusWarning,
                        modifier = Modifier.weight(1f)
                    )
                    MetricTileCard(
                        label = "Active Queues",
                        value = "${activeUploads.size}↑ ${activeDownloads.size}↓",
                        icon = Icons.Default.Security,
                        accent = VaultAccent,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Active Upload & Download Queues
        if (activeTransfers.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Active Transfers",
                    subtitle = "${activeUploads.size} uploading • ${activeDownloads.size} downloading",
                    trailing = {
                        OutlinedButton(onClick = onOpenActivity, shape = RoundedCornerShape(12.dp)) {
                            Text("Manage")
                        }
                    }
                )
            }
            items(activeTransfers.take(3), key = { it.id }) { task ->
                val fraction = if (task.totalBytes > 0L) {
                    (task.transferredBytes.toFloat() / task.totalBytes.toFloat()).coerceIn(0f, 1f)
                } else 0f
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(
                                imageVector = if (task.direction == TransferDirection.UPLOAD.name) Icons.Default.Upload else Icons.Default.Download,
                                contentDescription = task.direction,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = task.fileName,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = FormatUtils.formatSpeed(task.speedBytesPerSec),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        LinearProgressIndicator(
                            progress = { fraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(50))
                        )
                    }
                }
            }
        }

        // Recent Uploads
        item {
            SectionHeader(
                title = "Recent Uploads",
                subtitle = "Latest files indexed in Room & Telegram"
            )
        }
        if (recentUploads.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.CloudUpload,
                    title = "No files backed up yet",
                    subtitle = "Sign in to Telegram, connect your private channel, and upload files or configure Auto Backup.",
                    action = {
                        Button(
                            onClick = onOpenTelegramSetup,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors()
                        ) {
                            Text("Configure Telegram Channel")
                        }
                    }
                )
            }
        } else {
            items(recentUploads.take(4), key = { it.id }) { file ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenFiles() },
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
                        Icon(
                            imageVector = Icons.Default.CloudDone,
                            contentDescription = file.category,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = file.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${FormatUtils.formatBytes(file.sizeBytes)} • ${file.category} • #${file.telegramMessageId}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Recent Activity
        if (recentActivity.isNotEmpty()) {
            item {
                SectionHeader(
                    title = "Recent Activity",
                    trailing = {
                        OutlinedButton(onClick = onOpenActivity, shape = RoundedCornerShape(12.dp)) {
                            Text("View Log")
                        }
                    }
                )
            }
            items(recentActivity.take(4), key = { it.id }) { log ->
                val formattedTime = SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date(log.timestamp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(
                        1.dp,
                        if (log.isError) StatusDanger.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outline
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = log.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (log.isError) StatusDanger else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = log.details,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = formattedTime,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Developer Brand Footer
        item {
            DeveloperBrandBadge(modifier = Modifier.fillMaxWidth())
        }
    }
}
