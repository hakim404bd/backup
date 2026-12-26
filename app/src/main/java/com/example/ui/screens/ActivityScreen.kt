package com.example.ui.screens

import android.os.Environment
import android.os.StatFs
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DonutLarge
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FileCopy
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.security.FormatUtils
import com.example.data.local.TransferDirection
import com.example.data.local.TransferStatus
import com.example.data.local.TransferTaskEntity
import com.example.ui.MainViewModel
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.DarkCharcoalCard
import com.example.ui.theme.ElevatedCharcoal
import com.example.ui.theme.HeroCharcoalCard
import com.example.ui.theme.HeroCharcoalTile
import com.example.ui.theme.InkBlack
import com.example.ui.theme.InkHeroTile
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.OnlineGreen
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TelegramBlue
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Tools Hub screen matching Screenshots 4 & 5:
 * - Stark black "Storage analyzer" hero card (real StatFs)
 * - Grouped "Clean up" card (Large files > 50 MB, SHA-256 Duplicates, Download Cache)
 * - Grouped "Backups & Utilities" card (Transfer Queue, Auto Backup, Root Backup, Rebuild Channel Index)
 */
@Composable
fun ToolsHubScreen(
    viewModel: MainViewModel,
    onOpenTransfers: () -> Unit,
    onOpenUploadBackup: () -> Unit,
    onOpenTelegramSetup: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenFiles: (String) -> Unit = {}
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val files by viewModel.regularFiles.collectAsStateWithLifecycle()
    val activeTransfers by viewModel.activeTransfers.collectAsStateWithLifecycle()
    val rootStatus by viewModel.rootStatus.collectAsStateWithLifecycle()
    val cacheSizeBytes by viewModel.cacheSizeBytes.collectAsStateWithLifecycle()

    var showLargeFilesDialog by remember { mutableStateOf(false) }
    var showDuplicatesDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.refreshCacheSize()
    }

    val largeFiles = remember(files) {
        files.filter { it.sizeBytes >= 50L * 1024L * 1024L }.sortedByDescending { it.sizeBytes }
    }
    val duplicateGroups = remember(files) {
        files.groupBy { it.sha256 }.filter { it.key.isNotBlank() && it.value.size > 1 }
    }

    val deviceStorage = remember {
        runCatching {
            val stat = StatFs(Environment.getDataDirectory().path)
            val total = stat.totalBytes
            val avail = stat.availableBytes
            val used = (total - avail).coerceAtLeast(0L)
            Triple(used, total, if (total > 0L) (used.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f)
        }.getOrDefault(Triple(0L, 1L, 0f))
    }

    val isDark = settings.darkTheme
    val heroBg = if (isDark) DarkCharcoalCard else HeroCharcoalCard
    val heroIconBg = if (isDark) ElevatedCharcoal else HeroCharcoalTile

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 112.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Tools",
                        style = MaterialTheme.typography.displaySmall.copy(
                            fontSize = 31.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.6).sp
                        ),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Free up space and manage your files",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    onClick = onOpenSettings,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shadowElevation = if (isDark) 0.dp else 1.dp,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("tools_settings_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Settings",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            }
        }

        // Dark Charcoal "Storage analyzer" Hero Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showLargeFilesDialog = true },
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = heroBg),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(heroIconBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PieChart,
                                contentDescription = "Storage analyzer",
                                tint = Color.White,
                                modifier = Modifier.size(23.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Storage analyzer",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White
                            )
                            Text(
                                text = "See what's using space",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF9CA3AF)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(heroIconBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = "Inspect storage",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = FormatUtils.formatBytes(deviceStorage.first),
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = MonoFontFamily
                                    ),
                                    color = Color.White
                                )
                                Text(
                                    text = "of ${FormatUtils.formatBytes(deviceStorage.second)} used",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFF9CA3AF)
                                )
                            }
                            Text(
                                text = "${(deviceStorage.third * 100).toInt()}%",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = Color.White
                            )
                        }
                        LinearProgressIndicator(
                            progress = { deviceStorage.third },
                            color = Color.White,
                            trackColor = Color(0xFF2D333B),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(50))
                        )
                    }
                }
            }
        }

        // Clean up Section
        item {
            Text(
                text = "Clean up",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp)
            )
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = if (isDark) BorderStroke(1.dp, MaterialTheme.colorScheme.outline) else null,
                elevation = CardDefaults.cardElevation(defaultElevation = if (isDark) 0.dp else 1.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    ToolsRowItem(
                        icon = Icons.Outlined.Description,
                        title = "Large files",
                        subtitle = if (largeFiles.isEmpty()) "Files over 50 MB, biggest first" else "Files over 50 MB · ${largeFiles.size} found",
                        onClick = { showLargeFilesDialog = true }
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 74.dp, end = 16.dp),
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
                    )
                    ToolsRowItem(
                        icon = Icons.Outlined.ContentCopy,
                        title = "Duplicates",
                        subtitle = if (duplicateGroups.isEmpty()) "Identical copies taking extra space" else "${duplicateGroups.size} duplicate group(s) detected",
                        onClick = { showDuplicatesDialog = true }
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 74.dp, end = 16.dp),
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
                    )
                    ToolsRowItem(
                        icon = Icons.Outlined.Delete,
                        title = "Recycle bin",
                        subtitle = "Restore or clear cache (${FormatUtils.formatBytes(cacheSizeBytes)})",
                        onClick = { viewModel.clearMediaCache() }
                    )
                }
            }
        }

        // Files Section
        item {
            Text(
                text = "Files",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp)
            )
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = if (isDark) BorderStroke(1.dp, MaterialTheme.colorScheme.outline) else null,
                elevation = CardDefaults.cardElevation(defaultElevation = if (isDark) 0.dp else 1.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    ToolsRowItem(
                        icon = Icons.Outlined.Download,
                        title = "Downloads",
                        subtitle = "Open your Downloads folder",
                        onClick = { onOpenFiles("ALL") }
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 74.dp, end = 16.dp),
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
                    )
                    ToolsRowItem(
                        icon = Icons.Outlined.VisibilityOff,
                        title = "Hidden files",
                        subtitle = "Dot-files and hidden folders",
                        onClick = onOpenSettings
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 74.dp, end = 16.dp),
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
                    )
                    ToolsRowItem(
                        icon = Icons.Outlined.Inventory2,
                        title = "Compress",
                        subtitle = if (settings.autoBackupEnabled) "Auto Backup every ${settings.backupIntervalHours}h" else "Archive & sync folders to Telegram",
                        onClick = onOpenUploadBackup
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 74.dp, end = 16.dp),
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
                    )
                    ToolsRowItem(
                        icon = Icons.Outlined.PhoneAndroid,
                        title = "Apps",
                        subtitle = "Installed apps, info and APK sharing",
                        onClick = { onOpenFiles("APK") }
                    )
                }
            }
        }

        // Backups & Root Utilities Section
        item {
            Text(
                text = "Cloud & Root Backup",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp)
            )
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                border = if (isDark) BorderStroke(1.dp, MaterialTheme.colorScheme.outline) else null,
                elevation = CardDefaults.cardElevation(defaultElevation = if (isDark) 0.dp else 1.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    ToolsRowItem(
                        icon = Icons.Outlined.SwapVert,
                        title = "Transfer Queue & History",
                        subtitle = "${activeTransfers.size} active upload/download task(s)",
                        onClick = onOpenTransfers
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 74.dp, end = 16.dp),
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
                    )
                    ToolsRowItem(
                        icon = Icons.Outlined.AdminPanelSettings,
                        title = "Root Backup (${rootStatus.provider.displayName})",
                        subtitle = "SELinux: ${rootStatus.selinuxMode} · Protected paths guarded",
                        onClick = onOpenUploadBackup
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 74.dp, end = 16.dp),
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
                    )
                    ToolsRowItem(
                        icon = Icons.Outlined.Restore,
                        title = "Rebuild Channel Library",
                        subtitle = "Rescan your Telegram channel after reinstall",
                        onClick = onOpenTelegramSetup
                    )
                }
            }
        }
    }

    if (showLargeFilesDialog) {
        AlertDialog(
            onDismissRequest = { showLargeFilesDialog = false },
            title = { Text("Large Cloud Files (> 50 MB)") },
            text = {
                if (largeFiles.isEmpty()) {
                    Text("No indexed cloud files over 50 MB yet.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        largeFiles.take(8).forEach { f ->
                            Text("• ${f.displayName} (${FormatUtils.formatBytes(f.sizeBytes)})", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showLargeFilesDialog = false }) { Text("Close") }
            }
        )
    }

    if (showDuplicatesDialog) {
        AlertDialog(
            onDismissRequest = { showDuplicatesDialog = false },
            title = { Text("SHA-256 Duplicate Check") },
            text = {
                if (duplicateGroups.isEmpty()) {
                    Text("Zero duplicate cloud files detected. Streaming SHA-256 deduplication prevents duplicate uploads automatically.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        duplicateGroups.entries.take(6).forEach { (_, list) ->
                            Text("• ${list.first().displayName} (${list.size} copies)", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDuplicatesDialog = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun ToolsRowItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(21.dp)
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
fun ActivityAndTransfersScreen(viewModel: MainViewModel) {
    val allTransfers by viewModel.allTransfers.collectAsStateWithLifecycle()
    val recentActivity by viewModel.recentActivity.collectAsStateWithLifecycle()
    val isNetworkAvailable by viewModel.isNetworkAvailable.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var directionFilter by remember { mutableStateOf("ALL") }

    val filteredTransfers = remember(allTransfers, directionFilter) {
        when (directionFilter) {
            "UPLOAD" -> allTransfers.filter { it.direction == TransferDirection.UPLOAD.name }
            "DOWNLOAD" -> allTransfers.filter { it.direction == TransferDirection.DOWNLOAD.name }
            else -> allTransfers
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Activity",
                style = MaterialTheme.typography.displaySmall.copy(
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.6).sp
                )
            )
            StatusPill(
                label = if (isNetworkAvailable) "Online" else "Offline",
                dotColor = if (isNetworkAvailable) OnlineGreen else StatusDanger
            )
        }

        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            listOf("Transfers (${allTransfers.size})", "History").forEachIndexed { idx, label ->
                SegmentedButton(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    shape = SegmentedButtonDefaults.itemShape(index = idx, count = 2)
                ) {
                    Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        if (selectedTab == 0) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = directionFilter == "ALL", onClick = { directionFilter = "ALL" }, label = { Text("All") })
                    FilterChip(selected = directionFilter == "UPLOAD", onClick = { directionFilter = "UPLOAD" }, label = { Text("Uploads") })
                    FilterChip(selected = directionFilter == "DOWNLOAD", onClick = { directionFilter = "DOWNLOAD" }, label = { Text("Downloads") })
                }
                if (allTransfers.any { it.status == TransferStatus.COMPLETED.name || it.status == TransferStatus.CANCELLED.name }) {
                    OutlinedButton(
                        onClick = { viewModel.clearCompletedTransfers() },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("transfers_clear_completed_button")
                    ) {
                        Icon(Icons.Default.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Clear")
                    }
                }
            }

            if (filteredTransfers.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Default.SwapVert,
                    title = "No active transfers",
                    subtitle = "Uploads, Auto Backups, Vault syncs, and downloads display live speed, progress, and ETA here."
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 110.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(filteredTransfers, key = { it.id }) { task ->
                        TransferTaskCard(
                            task = task,
                            onPause = { viewModel.pauseTransfer(task.id) },
                            onResume = { viewModel.resumeTransfer(task.id) },
                            onRetry = { viewModel.retryTransfer(task.id) },
                            onCancel = { viewModel.cancelTransfer(task.id) },
                            onRemove = { viewModel.removeTransfer(task.id) }
                        )
                    }
                }
            }
        } else {
            if (recentActivity.isNotEmpty()) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    OutlinedButton(onClick = { viewModel.clearActivityLogs() }, shape = RoundedCornerShape(14.dp)) {
                        Text("Clear History")
                    }
                }
            }
            if (recentActivity.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Default.History,
                    title = "No activity recorded yet",
                    subtitle = "Telegram logins, uploads, downloads, backups, Vault encryption, and Root events appear here."
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 110.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(recentActivity, key = { it.id }) { log ->
                        val timeStr = SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date(log.timestamp))
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            border = if (log.isError) BorderStroke(1.dp, StatusDanger.copy(alpha = 0.45f)) else null
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${log.eventType} · ${log.title}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (log.isError) StatusDanger else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = timeStr,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = log.details,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TransferTaskCard(
    task: TransferTaskEntity,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onCancel: () -> Unit,
    onRemove: () -> Unit
) {
    val progress = if (task.totalBytes > 0L) {
        (task.transferredBytes.toFloat() / task.totalBytes.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val statusColor = when (task.status) {
        TransferStatus.COMPLETED.name -> StatusSuccess
        TransferStatus.RUNNING.name -> TelegramBlue
        TransferStatus.PAUSED.name, TransferStatus.QUEUED.name -> StatusWarning
        else -> StatusDanger
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = if (task.direction == TransferDirection.UPLOAD.name) Icons.Default.Upload else Icons.Default.Download,
                    contentDescription = task.direction,
                    tint = statusColor
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = task.fileName,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${FormatUtils.formatBytes(task.transferredBytes)} / ${FormatUtils.formatBytes(task.totalBytes)}" +
                            if (task.isVaultEncrypted) " · AES-256-GCM" else "",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                StatusPill(label = task.status, dotColor = statusColor)
            }

            if (task.status == TransferStatus.RUNNING.name || task.status == TransferStatus.PAUSED.name) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(50))
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${(progress * 100).toInt()}% · ${FormatUtils.formatSpeed(task.speedBytesPerSec)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                        color = TelegramBlue
                    )
                    Text(
                        text = "ETA: ${FormatUtils.formatEta(task.etaSeconds)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!task.errorMessage.isNullOrBlank()) {
                Text(text = task.errorMessage, style = MaterialTheme.typography.bodySmall, color = StatusDanger)
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                when (task.status) {
                    TransferStatus.RUNNING.name, TransferStatus.QUEUED.name -> {
                        IconButton(onClick = onPause) { Icon(Icons.Default.Pause, contentDescription = "Pause transfer") }
                        IconButton(onClick = onCancel) { Icon(Icons.Default.Cancel, contentDescription = "Cancel transfer", tint = StatusDanger) }
                    }
                    TransferStatus.PAUSED.name -> {
                        IconButton(onClick = onResume) { Icon(Icons.Default.PlayArrow, contentDescription = "Resume transfer") }
                        IconButton(onClick = onCancel) { Icon(Icons.Default.Cancel, contentDescription = "Cancel transfer", tint = StatusDanger) }
                    }
                    TransferStatus.FAILED.name -> {
                        IconButton(onClick = onRetry) { Icon(Icons.Default.Refresh, contentDescription = "Retry transfer") }
                        IconButton(onClick = onRemove) { Icon(Icons.Default.Delete, contentDescription = "Remove task", tint = StatusDanger) }
                    }
                    else -> {
                        IconButton(onClick = onRemove) { Icon(Icons.Default.Delete, contentDescription = "Remove from history") }
                    }
                }
            }
        }
    }
}
