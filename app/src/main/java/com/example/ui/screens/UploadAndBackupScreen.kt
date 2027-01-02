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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.security.FormatUtils
import com.example.data.local.BackupMode
import com.example.root.RootManager
import com.example.telegram.TelegramAuthState
import com.example.ui.MainViewModel
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InfoBannerCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.OnlineGreen
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TelegramBlue
import com.example.ui.theme.TelegramBlueSoft
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UploadAndBackupScreen(
    viewModel: MainViewModel,
    onOpenTelegramSetup: () -> Unit,
    onOpenFiles: () -> Unit = {}
) {
    val authState by viewModel.telegramAuthState.collectAsStateWithLifecycle()

    // Exact Screenshots 9 & 10 UX: When not signed in to Telegram, the center Telegram tab
    // opens directly into the 2-step "Your Telegram, as a cloud drive." -> Phone Number login!
    if (authState !is TelegramAuthState.Ready) {
        TelegramPhoneLoginFlow(
            viewModel = viewModel,
            showBackOnWelcome = false,
            bottomContentPadding = 96.dp
        )
        return
    }

    val readyUser = authState as TelegramAuthState.Ready
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val regularFiles by viewModel.regularFiles.collectAsStateWithLifecycle()
    val backupRules by viewModel.backupRules.collectAsStateWithLifecycle()
    val backupRuns by viewModel.backupRuns.collectAsStateWithLifecycle()
    val rootStatus by viewModel.rootStatus.collectAsStateWithLifecycle()
    val rootPath by viewModel.rootBrowsePath.collectAsStateWithLifecycle()
    val rootEntries by viewModel.rootEntries.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var targetFolderId by remember { mutableStateOf<Long?>(null) }
    var selectedCategoryForNewRule by remember { mutableStateOf("Documents") }
    var showUploadSheet by remember { mutableStateOf(false) }
    var showNewFolderDialog by remember { mutableStateOf(false) }

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.enqueueUploadUris(uris, targetFolderId)
        }
    }

    val documentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.enqueueUploadUris(uris, targetFolderId)
        }
    }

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

    val isDark = settings.darkTheme

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Screenshot 3 top circular action bar (right-aligned)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CloudCircleButton(
                    icon = Icons.Default.Search,
                    contentDescription = "Search cloud files",
                    isDark = isDark,
                    onClick = onOpenFiles
                )
                CloudCircleButton(
                    icon = Icons.Default.PhotoLibrary,
                    contentDescription = "Upload photos and videos",
                    isDark = isDark,
                    onClick = {
                        mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                    }
                )
                CloudCircleButton(
                    icon = Icons.Default.Sync,
                    contentDescription = "Sync and rebuild index",
                    isDark = isDark,
                    onClick = { viewModel.rebuildLibraryFromChannel() }
                )
                CloudCircleButton(
                    icon = Icons.Default.MoreHoriz,
                    contentDescription = "Channel and Telegram settings",
                    isDark = isDark,
                    onClick = onOpenTelegramSetup
                )
            }
        }

        // Screenshot 3 "Cloud" Title + Green Online Dot & Owner/Channel Subtitle
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Cloud",
                style = MaterialTheme.typography.displaySmall.copy(
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.8).sp
                ),
                color = MaterialTheme.colorScheme.onBackground
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onOpenTelegramSetup() }
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(OnlineGreen, CircleShape)
                )
                Text(
                    text = buildString {
                        append(readyUser.displayName)
                        if (settings.connectedChannelTitle.isNotBlank()) {
                            append(" · ${settings.connectedChannelTitle}")
                        } else {
                            append(" · Tap to select channel")
                        }
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Screenshot 3 Side-by-side "Upload" (stark black pill) + "New folder" (pure white pill)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Button(
                onClick = { showUploadSheet = true },
                shape = RoundedCornerShape(28.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .testTag("upload_pick_media_button")
            ) {
                Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Upload", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
            }

            Surface(
                onClick = { showNewFolderDialog = true },
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = if (isDark) BorderStroke(1.dp, MaterialTheme.colorScheme.outline) else null,
                shadowElevation = if (isDark) 0.dp else 1.dp,
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp)
                    .testTag("cloud_new_folder_button")
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.CreateNewFolder,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "New folder",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // Compact Mode Pills (Cloud Drive / Auto Backup / Root Backup)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(listOf(0 to "Cloud Drive", 1 to "Auto Backup", 2 to "Root Backup")) { (idx, label) ->
                FilterChip(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    label = { Text(label) },
                    modifier = Modifier.testTag("upload_tab_$idx")
                )
            }
        }

        when (selectedTab) {
            0 -> {
                if (regularFiles.isEmpty()) {
                    // Exact Screenshot 3 Centered Empty Cloud State
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(bottom = 96.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shadowElevation = if (isDark) 0.dp else 2.dp,
                            modifier = Modifier.size(86.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.CloudQueue,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(18.dp))
                        Text(
                            text = "Your cloud is empty",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Add files here and they're stored in your own Telegram account.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 24.dp)
                        )
                        Spacer(Modifier.height(22.dp))
                        Button(
                            onClick = { showUploadSheet = true },
                            shape = RoundedCornerShape(28.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .height(50.dp)
                                .testTag("upload_pick_documents_button")
                        ) {
                            Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Upload files", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                        }
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 110.dp),
                        modifier = Modifier.weight(1f)
                    ) {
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
                        items(regularFiles.take(20), key = { it.id }) { file ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenFiles() },
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(if (isDark) TelegramBlue.copy(alpha = 0.16f) else TelegramBlueSoft),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.InsertDriveFile, contentDescription = null, tint = TelegramBlue)
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(file.displayName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "${FormatUtils.formatBytes(file.sizeBytes)} · ${file.category}",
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

            1 -> {
                val activeMode = runCatching { BackupMode.valueOf(settings.activeBackupMode) }.getOrDefault(BackupMode.STANDARD)
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = PaddingValues(bottom = 110.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Scheduled Auto Backup", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                                        Text(
                                            "WorkManager · SHA-256 deduplication",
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

                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(BackupMode.entries) { mode ->
                                        FilterChip(
                                            selected = activeMode == mode,
                                            onClick = { viewModel.updateBackupConfig(mode = mode) },
                                            label = { Text(mode.label) }
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Wi-Fi only", style = MaterialTheme.typography.bodyMedium)
                                    Switch(
                                        checked = settings.wifiOnly,
                                        onCheckedChange = { viewModel.updateBackupConfig(wifiOnly = it, allowMobileData = !it) }
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Charging only", style = MaterialTheme.typography.bodyMedium)
                                    Switch(
                                        checked = settings.chargingOnly,
                                        onCheckedChange = { viewModel.updateBackupConfig(chargingOnly = it) }
                                    )
                                }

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
                                        shape = RoundedCornerShape(18.dp)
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
                                        shape = RoundedCornerShape(18.dp)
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
                            title = "Synced Device Folders",
                            subtitle = "Private Vault files are automatically excluded",
                            trailing = {
                                OutlinedButton(
                                    onClick = { folderTreePicker.launch(null) },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.testTag("add_backup_folder_button")
                                ) {
                                    Icon(Icons.Default.CreateNewFolder, contentDescription = null, modifier = Modifier.size(16.dp))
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
                                title = "No folders assigned",
                                subtitle = "Tap 'Add Folder' to grant scoped access to Photos, Downloads, or WhatsApp Media."
                            )
                        }
                    } else {
                        items(backupRules, key = { it.id }) { rule ->
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Default.Folder, contentDescription = null, tint = TelegramBlue)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(rule.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text("${rule.mode} · ${rule.categoryKey}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Switch(checked = rule.isEnabled, onCheckedChange = { viewModel.toggleBackupRule(rule.id, it) })
                                    IconButton(onClick = { viewModel.deleteBackupRule(rule.id) }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete backup rule", tint = StatusDanger)
                                    }
                                }
                            }
                        }
                    }

                    if (backupRuns.isNotEmpty()) {
                        item { SectionHeader(title = "Backup Reports", subtitle = "Recent scheduled & manual runs") }
                        items(backupRuns.take(6), key = { it.id }) { run ->
                            val dateStr = SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date(run.startedAt))
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(18.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text("${run.mode} · $dateStr", style = MaterialTheme.typography.titleSmall)
                                        StatusPill(label = run.status, dotColor = if (run.failedCount > 0) StatusWarning else StatusSuccess)
                                    }
                                    Text(run.summaryMessage, style = MaterialTheme.typography.bodySmall)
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
                    contentPadding = PaddingValues(bottom = 110.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
                        ) {
                            Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = TelegramBlue)
                                        Text("Root Environment", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold))
                                    }
                                    StatusPill(
                                        label = if (rootStatus.isSuperuserGranted) "Granted" else if (rootStatus.isRootAvailable) "Detected" else "No Root",
                                        dotColor = if (rootStatus.isSuperuserGranted) OnlineGreen else if (rootStatus.isRootAvailable) StatusWarning else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    "Provider: ${rootStatus.provider.displayName} (APatch / Magisk / KernelSU / KernelSU Next)\nSELinux: ${rootStatus.selinuxMode}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(rootStatus.statusMessage, style = MaterialTheme.typography.bodySmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    OutlinedButton(
                                        onClick = { viewModel.detectRootEnvironment() },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(16.dp)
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
                                        shape = RoundedCornerShape(16.dp)
                                    ) { Text("Request SU") }
                                }
                            }
                        }
                    }

                    item {
                        InfoBannerCard(
                            icon = Icons.Default.Security,
                            title = "Root Safety & SELinux Policy",
                            message = "SELinux is never modified. Boot, modem, radio, bootloader, and system partitions are strictly blocked. Normal features never require root.",
                            accent = StatusWarning
                        )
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
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = { viewModel.browseRootDirectory(customPathInput) },
                                shape = RoundedCornerShape(16.dp)
                            ) { Text("Inspect") }
                        }
                    }

                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { viewModel.addRootBackupRule(rootPath) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Add Rule")
                            }
                            Button(
                                onClick = { viewModel.runBackupNow(BackupMode.ROOT) },
                                enabled = !isBusy,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(16.dp)
                            ) { Text("Run Root Backup") }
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
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = if (entry.isDirectory) Icons.Default.Folder else Icons.Default.InsertDriveFile,
                                    contentDescription = null,
                                    tint = if (entry.accessible) TelegramBlue else StatusDanger
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(entry.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        if (entry.accessible) entry.accessNote else "Inaccessible: ${entry.accessNote}",
                                        style = MaterialTheme.typography.labelSmall,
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

    // Upload Source Chooser Bottom Sheet
    if (showUploadSheet) {
        val uploadSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val sheetScope = rememberCoroutineScope()
        val dismissUploadThen: (() -> Unit) -> Unit = { afterDismiss ->
            sheetScope.launch {
                runCatching { uploadSheetState.hide() }
                showUploadSheet = false
                afterDismiss()
            }
        }
        ModalBottomSheet(
            onDismissRequest = { showUploadSheet = false },
            sheetState = uploadSheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Upload to Telegram Cloud", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
                Text(
                    "Files are deduplicated via streaming SHA-256 and uploaded to ${settings.connectedChannelTitle.ifBlank { "your connected Telegram channel" }}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = {
                        dismissUploadThen {
                            mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                        }
                    },
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Photos & Videos (Photo Picker)")
                }
                OutlinedButton(
                    onClick = {
                        dismissUploadThen {
                            documentPicker.launch(arrayOf("*/*"))
                        }
                    },
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                ) {
                    Icon(Icons.Default.CloudUpload, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Documents, Audio, ZIP, RAR, APK")
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showNewFolderDialog) {
        var folderName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            title = { Text("Create Cloud Folder") },
            text = {
                OutlinedTextField(
                    value = folderName,
                    onValueChange = { folderName = it },
                    label = { Text("Folder name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (folderName.isNotBlank()) {
                        viewModel.createFolder(folderName)
                        showNewFolderDialog = false
                    }
                }) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showNewFolderDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun CloudCircleButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    isDark: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        shadowElevation = if (isDark) 0.dp else 1.dp,
        modifier = Modifier.size(48.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}
