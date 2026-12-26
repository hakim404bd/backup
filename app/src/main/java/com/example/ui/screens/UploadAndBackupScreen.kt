package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.security.FormatUtils
import com.example.data.local.BackupMode
import com.example.root.RootManager
import com.example.ui.MainViewModel
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InfoBannerCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun UploadAndBackupScreen(
    viewModel: MainViewModel,
    onOpenTelegramSetup: () -> Unit
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val backupRules by viewModel.backupRules.collectAsStateWithLifecycle()
    val backupRuns by viewModel.backupRuns.collectAsStateWithLifecycle()
    val rootStatus by viewModel.rootStatus.collectAsStateWithLifecycle()
    val rootPath by viewModel.rootBrowsePath.collectAsStateWithLifecycle()
    val rootEntries by viewModel.rootEntries.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var targetFolderId by remember { mutableStateOf<Long?>(null) }
    var selectedCategoryForNewRule by remember { mutableStateOf("Documents") }

    // Zero-permission Android Photo Picker for Photos & Videos
    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.enqueueUploadUris(uris, targetFolderId)
        }
    }

    // Storage Access Framework document picker for all file types (PDF, Office, Audio, ZIP, RAR, APK, etc.)
    val documentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.enqueueUploadUris(uris, targetFolderId)
        }
    }

    // SAF folder picker with persistable read URI permission for Auto Backup rules
    val folderTreePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val doc = DocumentFile.fromTreeUri(context, uri)
            val displayName = doc?.name ?: selectedCategoryForNewRule
            viewModel.addStandardBackupRule(displayName, selectedCategoryForNewRule, uri)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            listOf("Quick Upload", "Auto Backup", "Root Backup").forEachIndexed { idx, label ->
                SegmentedButton(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    shape = SegmentedButtonDefaults.itemShape(index = idx, count = 3),
                    modifier = Modifier.testTag("upload_tab_$idx")
                ) {
                    Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        if (settings.connectedChannelId == 0L) {
            InfoBannerCard(
                icon = Icons.Default.Warning,
                title = "Connect Private Telegram Channel",
                message = "Sign in to Telegram and select your private channel before uploading or running Auto Backup.",
                accent = StatusWarning,
                modifier = Modifier.clickable { onOpenTelegramSetup() }
            )
        }

        when (selectedTab) {
            0 -> {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = PaddingValues(bottom = 100.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    item {
                        SectionHeader(
                            title = "Destination Folder",
                            subtitle = "App-managed folder mapped to Telegram captions"
                        )
                    }
                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = targetFolderId == null,
                                    onClick = { targetFolderId = null },
                                    label = { Text("Auto by Type") }
                                )
                            }
                            items(folders, key = { it.id }) { folder ->
                                FilterChip(
                                    selected = targetFolderId == folder.id,
                                    onClick = { targetFolderId = folder.id },
                                    label = { Text(folder.name) }
                                )
                            }
                        }
                    }

                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(22.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text("Select Files to Upload", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Files are checked via streaming SHA-256 to prevent duplicates and uploaded directly to your connected private Telegram channel.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(
                                    onClick = {
                                        mediaPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                        )
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("upload_pick_media_button"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Upload Photos & Videos")
                                }
                                OutlinedButton(
                                    onClick = { documentPicker.launch(arrayOf("*/*")) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("upload_pick_documents_button"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Upload Documents, Audio, ZIP, RAR, APK")
                                }
                            }
                        }
                    }

                    item {
                        InfoBannerCard(
                            icon = Icons.Default.Security,
                            title = "Scoped Storage & Privacy",
                            message = "Backups Masters uses the zero-permission Android Photo Picker and Storage Access Framework. It never silently scans your device and never deletes cloud files when local copies are removed.",
                            accent = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            1 -> {
                val activeMode = runCatching { BackupMode.valueOf(settings.activeBackupMode) }.getOrDefault(BackupMode.STANDARD)
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = PaddingValues(bottom = 100.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Scheduled Auto Backup", style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            "Powered by WorkManager • SHA-256 deduplication",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = settings.autoBackupEnabled,
                                        onCheckedChange = { viewModel.updateBackupConfig(autoEnabled = it) },
                                        modifier = Modifier.testTag("auto_backup_switch")
                                    )
                                }

                                // Mode Selector
                                Text("Backup Mode", style = MaterialTheme.typography.labelLarge)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(BackupMode.entries) { mode ->
                                        FilterChip(
                                            selected = activeMode == mode,
                                            onClick = { viewModel.updateBackupConfig(mode = mode) },
                                            label = { Text(mode.label) }
                                        )
                                    }
                                }

                                // Constraints
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Wi-Fi Only", style = MaterialTheme.typography.bodyMedium)
                                    Switch(
                                        checked = settings.wifiOnly,
                                        onCheckedChange = {
                                            viewModel.updateBackupConfig(wifiOnly = it, allowMobileData = !it)
                                        }
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Charging Only", style = MaterialTheme.typography.bodyMedium)
                                    Switch(
                                        checked = settings.chargingOnly,
                                        onCheckedChange = { viewModel.updateBackupConfig(chargingOnly = it) }
                                    )
                                }

                                // Interval Chips
                                Text("Schedule Frequency", style = MaterialTheme.typography.labelLarge)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(listOf(6 to "Every 6h", 12 to "Every 12h", 24 to "Daily", 168 to "Weekly")) { (hrs, lbl) ->
                                        FilterChip(
                                            selected = settings.backupIntervalHours == hrs,
                                            onClick = { viewModel.updateBackupConfig(intervalHours = hrs) },
                                            label = { Text(lbl) }
                                        )
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    Button(
                                        onClick = { viewModel.runBackupNow(activeMode) },
                                        enabled = !isBusy && !settings.backupPaused,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("run_manual_backup_button"),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Run Now")
                                    }
                                    OutlinedButton(
                                        onClick = { viewModel.updateBackupConfig(paused = !settings.backupPaused) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("pause_resume_backup_button"),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (settings.backupPaused) Icons.Default.PlayArrow else Icons.Default.Pause,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (settings.backupPaused) "Resume" else "Pause")
                                    }
                                }
                            }
                        }
                    }

                    item {
                        SectionHeader(
                            title = "Selected Backup Sources",
                            subtitle = "Private Vault files are automatically excluded",
                            trailing = {
                                OutlinedButton(
                                    onClick = { folderTreePicker.launch(null) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.testTag("add_backup_folder_button")
                                ) {
                                    Icon(Icons.Default.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Add Folder")
                                }
                            }
                        )
                    }

                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(listOf("Photos", "Videos", "Music", "Audio", "Documents", "Downloads", "WhatsApp Media", "Custom")) { cat ->
                                FilterChip(
                                    selected = selectedCategoryForNewRule == cat,
                                    onClick = { selectedCategoryForNewRule = cat },
                                    label = { Text(cat) }
                                )
                            }
                        }
                    }

                    if (backupRules.isEmpty()) {
                        item {
                            EmptyStateCard(
                                icon = Icons.Default.Folder,
                                title = "No backup folders selected",
                                subtitle = "Tap 'Add Folder' to grant scoped access to Photos, Downloads, WhatsApp Media, or any custom folder."
                            )
                        }
                    } else {
                        items(backupRules, key = { it.id }) { rule ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Default.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(rule.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "${rule.mode} • ${rule.categoryKey}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = rule.isEnabled,
                                        onCheckedChange = { viewModel.toggleBackupRule(rule.id, it) }
                                    )
                                    IconButton(onClick = { viewModel.deleteBackupRule(rule.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete backup rule", tint = StatusDanger)
                                    }
                                }
                            }
                        }
                    }

                    // Backup History & Reports
                    if (backupRuns.isNotEmpty()) {
                        item { SectionHeader(title = "Backup Reports", subtitle = "Recent scheduled & manual runs") }
                        items(backupRuns.take(8), key = { it.id }) { run ->
                            val dateStr = SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date(run.startedAt))
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("${run.mode} • $dateStr", style = MaterialTheme.typography.titleSmall)
                                        StatusPill(
                                            label = run.status,
                                            dotColor = if (run.failedCount > 0) StatusWarning else StatusSuccess
                                        )
                                    }
                                    Text(run.summaryMessage, style = MaterialTheme.typography.bodySmall)
                                    if (run.inaccessiblePathsSummary.isNotBlank()) {
                                        Text(
                                            "Inaccessible paths:\n${run.inaccessiblePathsSummary}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                            color = StatusWarning
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            2 -> {
                var customPathInput by remember { mutableStateOf(rootPath) }
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = PaddingValues(bottom = 100.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        Text("Root Environment", style = MaterialTheme.typography.titleMedium)
                                    }
                                    StatusPill(
                                        label = if (rootStatus.isSuperuserGranted) "Granted" else if (rootStatus.isRootAvailable) "Detected" else "No Root",
                                        dotColor = if (rootStatus.isSuperuserGranted) StatusSuccess else if (rootStatus.isRootAvailable) StatusWarning else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    "Provider: ${rootStatus.provider.displayName} (Supports APatch, Magisk, KernelSU, KernelSU Next)\nSELinux: ${rootStatus.selinuxMode}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(rootStatus.statusMessage, style = MaterialTheme.typography.bodySmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedButton(
                                        onClick = { viewModel.detectRootEnvironment() },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Re-Check")
                                    }
                                    Button(
                                        onClick = { viewModel.requestSuperuser() },
                                        enabled = !isBusy,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("root_request_su_button"),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text("Request Superuser")
                                    }
                                }
                            }
                        }
                    }

                    item {
                        InfoBannerCard(
                            icon = Icons.Default.Security,
                            title = "Root Safety & SELinux Policy",
                            message = "SELinux is never bypassed. Boot, modem, radio, bootloader, and system partitions are strictly blocked. Uploaded APK files are never executed automatically. All normal features work without root.",
                            accent = StatusWarning
                        )
                    }

                    item {
                        SectionHeader(title = "Accessible Directories", subtitle = "Select safe paths for Root Backup")
                    }

                    item {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(RootManager.recommendedUserDirectories) { dir ->
                                FilterChip(
                                    selected = rootPath == dir,
                                    onClick = {
                                        customPathInput = dir
                                        viewModel.browseRootDirectory(dir)
                                    },
                                    label = { Text(dir.substringAfterLast('/')) }
                                )
                            }
                        }
                    }

                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = customPathInput,
                                onValueChange = { customPathInput = it },
                                label = { Text("Directory path") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = { viewModel.browseRootDirectory(customPathInput) },
                                shape = RoundedCornerShape(12.dp)
                            ) { Text("Inspect") }
                        }
                    }

                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { viewModel.addRootBackupRule(rootPath) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Add to Root Backup")
                            }
                            Button(
                                onClick = { viewModel.runBackupNow(BackupMode.ROOT) },
                                enabled = !isBusy,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Run Root Backup")
                            }
                        }
                    }

                    items(rootEntries, key = { it.path }) { entry ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = entry.isDirectory && entry.accessible) {
                                    customPathInput = entry.path
                                    viewModel.browseRootDirectory(entry.path)
                                },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(
                                1.dp,
                                if (entry.accessible) MaterialTheme.colorScheme.outline else StatusDanger.copy(alpha = 0.5f)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = if (entry.isDirectory) Icons.Default.Folder else Icons.Default.InsertDriveFile,
                                    contentDescription = null,
                                    tint = if (entry.accessible) MaterialTheme.colorScheme.primary else StatusDanger
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(entry.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        if (entry.accessible) {
                                            if (entry.isDirectory) entry.accessNote else "${FormatUtils.formatBytes(entry.sizeBytes)} • ${entry.accessNote}"
                                        } else {
                                            "Inaccessible: ${entry.accessNote}"
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                        color = if (entry.accessible) MaterialTheme.colorScheme.onSurfaceVariant else StatusDanger
                                    )
                                }
                                if (entry.isDirectory && entry.accessible) {
                                    IconButton(onClick = { viewModel.addRootBackupRule(entry.path) }) {
                                        Icon(Icons.Default.Add, contentDescription = "Add root directory")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
