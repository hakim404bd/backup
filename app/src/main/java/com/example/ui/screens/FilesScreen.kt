package com.example.ui.screens

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.InsertDriveFile
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material.icons.outlined.ViewList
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.security.FormatUtils
import com.example.data.local.CloudFileEntity
import com.example.data.local.FileCategory
import com.example.data.local.FolderEntity
import com.example.ui.MainViewModel
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.InkBlack
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TelegramBlue
import com.example.ui.theme.TelegramBlueSoft
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class FileSortOption(val label: String) {
    NEWEST("Newest First"),
    OLDEST("Oldest First"),
    NAME_ASC("Name A-Z"),
    SIZE_DESC("Largest First")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun FilesManagerScreen(
    viewModel: MainViewModel,
    onOpenPlayer: () -> Unit,
    onOpenUpload: () -> Unit
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val files by viewModel.regularFiles.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedFilesCategory.collectAsStateWithLifecycle()

    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var isGridView by remember { mutableStateOf(false) }
    var selectedFolderId by remember { mutableStateOf<Long?>(null) }
    var sortOption by remember { mutableStateOf(FileSortOption.NEWEST) }
    var sortMenuExpanded by remember { mutableStateOf(false) }

    val coroutineScope = rememberCoroutineScope()
    var selectedFileIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var detailFile by remember { mutableStateOf<CloudFileEntity?>(null) }
    var folderActionTarget by remember { mutableStateOf<FolderEntity?>(null) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<CloudFileEntity?>(null) }
    var moveTarget by remember { mutableStateOf<CloudFileEntity?>(null) }
    var deleteConfirmTargets by remember { mutableStateOf<List<CloudFileEntity>>(emptyList()) }

    val activeFolder = remember(folders, selectedFolderId) {
        folders.firstOrNull { it.id == selectedFolderId }
    }

    val visibleFolders = remember(folders, searchQuery, selectedFolderId, selectedCategory, settings.showHiddenFiles) {
        if (selectedFolderId != null || selectedCategory != "ALL") {
            emptyList()
        } else {
            folders.filter { folder ->
                val hiddenOk = settings.showHiddenFiles || !folder.name.startsWith(".")
                val queryOk = searchQuery.isBlank() || folder.name.contains(searchQuery, ignoreCase = true)
                hiddenOk && queryOk
            }
        }
    }

    val filteredFiles = remember(files, searchQuery, selectedCategory, selectedFolderId, sortOption, settings.showHiddenFiles) {
        files.filter { file ->
            val hiddenOk = settings.showHiddenFiles || !file.displayName.startsWith(".")
            val matchesSearch = searchQuery.isBlank() ||
                file.displayName.contains(searchQuery, ignoreCase = true) ||
                file.mimeType.contains(searchQuery, ignoreCase = true) ||
                file.sha256.contains(searchQuery, ignoreCase = true)
            val matchesCategory = when (selectedCategory) {
                "ALL" -> true
                "FAVORITES" -> file.isFavorite
                else -> file.category == selectedCategory
            }
            val matchesFolder = selectedFolderId == null || file.folderId == selectedFolderId
            hiddenOk && matchesSearch && matchesCategory && matchesFolder
        }.let { list ->
            when (sortOption) {
                FileSortOption.NEWEST -> list.sortedByDescending { it.uploadedAt }
                FileSortOption.OLDEST -> list.sortedBy { it.uploadedAt }
                FileSortOption.NAME_ASC -> list.sortedBy { it.displayName.lowercase() }
                FileSortOption.SIZE_DESC -> list.sortedByDescending { it.sizeBytes }
            }
        }
    }

    val dateFormatter = remember { SimpleDateFormat("MMM dd, yyyy", Locale.US) }
    val isDark = settings.darkTheme

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Multi-Selection Action Bar or Screenshot 1 Header ("Cloud Storage" + 3 circular icon buttons)
        if (selectedFileIds.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { selectedFileIds = emptySet() }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear selection")
                    }
                    Text(
                        text = "${selectedFileIds.size} selected",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = {
                        files.filter { it.id in selectedFileIds }.forEach { viewModel.toggleFavorite(it) }
                        selectedFileIds = emptySet()
                    }) {
                        Icon(Icons.Default.Star, contentDescription = "Toggle favorites")
                    }
                    IconButton(onClick = {
                        val targets = files.filter { it.id in selectedFileIds }
                        if (settings.confirmBeforeDeleting) {
                            deleteConfirmTargets = targets
                        } else {
                            targets.forEach { viewModel.deleteCloudFile(it) }
                            selectedFileIds = emptySet()
                        }
                    }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete selected", tint = StatusDanger)
                    }
                }
            }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (activeFolder != null) {
                    Surface(
                        onClick = { selectedFolderId = null },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "All folders")
                        }
                    }
                }

                Text(
                    text = activeFolder?.name ?: "Internal Storage",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.6).sp
                    ),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                // Stark Black Circular Search Button
                Surface(
                    onClick = {
                        showSearchBar = !showSearchBar
                        if (!showSearchBar) searchQuery = ""
                    },
                    shape = CircleShape,
                    color = if (isDark) MaterialTheme.colorScheme.surfaceContainerHigh else InkBlack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("files_search_toggle_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = "Search files",
                            tint = androidx.compose.ui.graphics.Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // Stark Black Circular Sort Button
                Surface(
                    onClick = { sortMenuExpanded = true },
                    shape = CircleShape,
                    color = if (isDark) MaterialTheme.colorScheme.surfaceContainerHigh else InkBlack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("files_sort_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Sort,
                            contentDescription = "Sort files",
                            tint = androidx.compose.ui.graphics.Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                // Stark Black Circular Grid/List Toggle Button
                Surface(
                    onClick = { isGridView = !isGridView },
                    shape = CircleShape,
                    color = if (isDark) MaterialTheme.colorScheme.surfaceContainerHigh else InkBlack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("files_toggle_view_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isGridView) Icons.Outlined.ViewList else Icons.Outlined.GridView,
                            contentDescription = if (isGridView) "Switch to list view" else "Switch to grid view",
                            tint = androidx.compose.ui.graphics.Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            AnimatedVisibility(visible = showSearchBar) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search folders, filename, MIME, SHA-256...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("files_search_input")
                )
            }
        }

        // Category Filter Pills + New Folder Pill
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            item {
                FilterChip(
                    selected = selectedCategory == "ALL",
                    onClick = { viewModel.setFilesCategoryFilter("ALL") },
                    label = { Text("All") }
                )
            }
            item {
                FilterChip(
                    selected = selectedCategory == "FAVORITES",
                    onClick = { viewModel.setFilesCategoryFilter("FAVORITES") },
                    label = { Text("Starred") },
                    leadingIcon = { Icon(Icons.Default.Star, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
            }
            items(FileCategory.entries) { cat ->
                FilterChip(
                    selected = selectedCategory == cat.name,
                    onClick = { viewModel.setFilesCategoryFilter(cat.name) },
                    label = { Text(cat.label) }
                )
            }
            item {
                OutlinedButton(
                    onClick = { showNewFolderDialog = true },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("files_new_folder_button")
                ) {
                    Icon(Icons.Default.CreateNewFolder, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("New Folder")
                }
            }
        }

        // Folders + Files List/Grid
        if (visibleFolders.isEmpty() && filteredFiles.isEmpty()) {
            EmptyStateCard(
                icon = Icons.Default.Folder,
                title = "No matching files",
                subtitle = if (files.isEmpty()) {
                    "Upload files from the Telegram Cloud tab or rebuild your library from your private channel."
                } else {
                    "Try a different search, folder, or category filter."
                },
                action = {
                    Button(onClick = onOpenUpload, shape = RoundedCornerShape(24.dp)) {
                        Text("Upload Files")
                    }
                }
            )
        } else if (isGridView) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 152.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 110.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(visibleFolders, key = { "folder_${it.id}" }) { folder ->
                    FolderGridCard(
                        folder = folder,
                        dateLabel = dateFormatter.format(Date(folder.createdAt)),
                        onClick = { selectedFolderId = folder.id }
                    )
                }
                items(filteredFiles, key = { "file_${it.id}" }) { file ->
                    val isSelected = file.id in selectedFileIds
                    FileGridCard(
                        file = file,
                        displayLabel = formatDisplayFileName(file.displayName, settings.showFileExtensions),
                        isSelected = isSelected,
                        onClick = {
                            if (selectedFileIds.isNotEmpty()) {
                                selectedFileIds = if (isSelected) selectedFileIds - file.id else selectedFileIds + file.id
                            } else {
                                detailFile = file
                            }
                        },
                        onLongClick = {
                            selectedFileIds = if (isSelected) selectedFileIds - file.id else selectedFileIds + file.id
                        }
                    )
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 110.dp),
                modifier = Modifier.weight(1f)
            ) {
                // Screenshot 1 exact Folder Rows
                items(visibleFolders, key = { "folder_${it.id}" }) { folder ->
                    val count = files.count { it.folderId == folder.id }
                    FolderListCard(
                        folder = folder,
                        subtitle = "${dateFormatter.format(Date(folder.createdAt))} · $count file(s)",
                        isDark = isDark,
                        onClick = { selectedFolderId = folder.id },
                        onOpenMenu = { folderActionTarget = folder }
                    )
                }

                // Cloud File Rows
                items(filteredFiles, key = { "file_${it.id}" }) { file ->
                    val isSelected = file.id in selectedFileIds
                    FileListRow(
                        file = file,
                        displayLabel = formatDisplayFileName(file.displayName, settings.showFileExtensions),
                        subtitle = "${dateFormatter.format(Date(file.uploadedAt))} · ${FormatUtils.formatBytes(file.sizeBytes)}",
                        isSelected = isSelected,
                        isDark = isDark,
                        onClick = {
                            if (selectedFileIds.isNotEmpty()) {
                                selectedFileIds = if (isSelected) selectedFileIds - file.id else selectedFileIds + file.id
                            } else {
                                detailFile = file
                            }
                        },
                        onLongClick = {
                            selectedFileIds = if (isSelected) selectedFileIds - file.id else selectedFileIds + file.id
                        },
                        onOpenMenu = { detailFile = file }
                    )
                }
            }
        }
    }

    // File Details & Actions Bottom Sheet
    detailFile?.let { file ->
        val dateFmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US) }
        val isPlayable = file.mimeType.startsWith("video/") || file.mimeType.startsWith("audio/") ||
            file.category in listOf("VIDEOS", "AUDIO", "MUSIC")
        val hasLocalCache = file.cachedLocalPath?.let { File(it).exists() } == true
        val detailSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val dismissDetailThen: (() -> Unit) -> Unit = { afterDismiss ->
            coroutineScope.launch {
                runCatching { detailSheetState.hide() }
                detailFile = null
                afterDismiss()
            }
        }

        ModalBottomSheet(
            onDismissRequest = { detailFile = null },
            sheetState = detailSheetState
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = file.displayName,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${FormatUtils.formatBytes(file.sizeBytes)} · ${file.mimeType} · ${file.category}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "SHA-256: ${file.sha256}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Telegram Msg #${file.telegramMessageId} · Uploaded ${dateFmt.format(Date(file.uploadedAt))}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { dismissDetailThen { viewModel.enqueueDownload(file) } },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (hasLocalCache) "Re-Download" else "Download")
                    }
                    if (isPlayable) {
                        Button(
                            onClick = { dismissDetailThen { viewModel.playCloudMedia(file, onOpenPlayer) } },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Play")
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { dismissDetailThen { renameTarget = file } },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Rename")
                    }
                    OutlinedButton(
                        onClick = { dismissDetailThen { moveTarget = file } },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.DriveFileMove, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Move")
                    }
                    if (hasLocalCache) {
                        OutlinedButton(
                            onClick = {
                                dismissDetailThen {
                                    val cachedPath = file.cachedLocalPath ?: return@dismissDetailThen
                                    val cachedFile = File(cachedPath)
                                    val shareIntent = viewModel.mediaCacheManager.buildShareIntent(cachedFile, file.mimeType)
                                    context.startActivity(Intent.createChooser(shareIntent, "Share ${file.displayName}"))
                                }
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Share")
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { dismissDetailThen { viewModel.toggleFavorite(file) } },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(Icons.Default.Star, contentDescription = null, tint = if (file.isFavorite) StatusWarning else MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (file.isFavorite) "Unstar" else "Star")
                    }
                    OutlinedButton(
                        onClick = {
                            dismissDetailThen {
                                if (settings.confirmBeforeDeleting) {
                                    deleteConfirmTargets = listOf(file)
                                } else {
                                    viewModel.deleteCloudFile(file)
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusDanger),
                        border = BorderStroke(1.dp, StatusDanger.copy(alpha = 0.55f))
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Delete")
                    }
                }
                Spacer(Modifier.height(18.dp))
            }
        }
    }

    // Hoisted Sort Chooser Dialog (avoids DropdownMenu PopupLayout teardown races)
    if (sortMenuExpanded) {
        AlertDialog(
            onDismissRequest = { sortMenuExpanded = false },
            title = { Text("Sort Files") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FileSortOption.entries.forEach { option ->
                        val isSelected = option == sortOption
                        Surface(
                            onClick = {
                                sortOption = option
                                sortMenuExpanded = false
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = option.label,
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = "Selected",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { sortMenuExpanded = false }) { Text("Close") }
            }
        )
    }

    // Hoisted Folder Actions Dialog (avoids per-row DropdownMenu Popups inside LazyColumn)
    folderActionTarget?.let { folder ->
        AlertDialog(
            onDismissRequest = { folderActionTarget = null },
            title = { Text(folder.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            folderActionTarget = null
                            selectedFolderId = folder.id
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text("Open folder")
                    }
                    if (!folder.isSystemFolder) {
                        OutlinedButton(
                            onClick = {
                                folderActionTarget = null
                                viewModel.deleteFolder(folder.id)
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusDanger),
                            border = BorderStroke(1.dp, StatusDanger.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Text("Delete folder")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { folderActionTarget = null }) { Text("Cancel") }
            }
        )
    }

    // Create Folder Dialog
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

    // Rename Metadata Dialog
    renameTarget?.let { target ->
        var newName by remember(target.id) { mutableStateOf(target.displayName) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename Local Metadata") },
            text = {
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("Display filename") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )
            },
            confirmButton = {
                Button(onClick = {
                    viewModel.renameFileMetadata(target.id, newName)
                    renameTarget = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancel") }
            }
        )
    }

    // Move to Folder Dialog
    moveTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { moveTarget = null },
            title = { Text("Move '${target.displayName}'") },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(folders, key = { it.id }) { folder ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .combinedClickable(onClick = {
                                    viewModel.moveFileToFolder(target.id, folder.id)
                                    moveTarget = null
                                }),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Default.Folder, contentDescription = null, tint = TelegramBlue)
                                Text(folder.name, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { moveTarget = null }) { Text("Close") }
            }
        )
    }

    // Delete Confirmation Dialog
    if (deleteConfirmTargets.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { deleteConfirmTargets = emptyList() },
            title = { Text("Delete Cloud File(s)?") },
            text = {
                Text(
                    "This will remove ${deleteConfirmTargets.size} file(s) from your connected Telegram channel and local index. Original local files on your phone are never deleted."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        deleteConfirmTargets.forEach { viewModel.deleteCloudFile(it) }
                        deleteConfirmTargets = emptyList()
                        selectedFileIds = emptySet()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusDanger)
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmTargets = emptyList() }) { Text("Cancel") }
            }
        )
    }
}

private fun formatDisplayFileName(name: String, showExtension: Boolean): String {
    if (showExtension) return name
    val idx = name.lastIndexOf('.')
    return if (idx > 0) name.substring(0, idx) else name
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderListCard(
    folder: FolderEntity,
    subtitle: String,
    isDark: Boolean,
    onClick: () -> Unit,
    onOpenMenu: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = if (isDark) BorderStroke(1.dp, MaterialTheme.colorScheme.outline) else null,
        elevation = CardDefaults.cardElevation(defaultElevation = if (isDark) 0.dp else 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Folder,
                    contentDescription = folder.name,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = folder.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onOpenMenu) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = "Folder actions",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderGridCard(
    folder: FolderEntity,
    dateLabel: String,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Outlined.Folder, contentDescription = folder.name, tint = MaterialTheme.colorScheme.onSurface)
            }
            Text(folder.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(dateLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileListRow(
    file: CloudFileEntity,
    displayLabel: String,
    subtitle: String,
    isSelected: Boolean,
    isDark: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onOpenMenu: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer
        ),
        border = if (isSelected) BorderStroke(1.5.dp, TelegramBlue) else if (isDark) BorderStroke(1.dp, MaterialTheme.colorScheme.outline) else null,
        elevation = CardDefaults.cardElevation(defaultElevation = if (isDark) 0.dp else 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isSelected) Icons.Default.CheckCircle else categoryIcon(file.category),
                    contentDescription = file.category,
                    tint = if (isSelected) TelegramBlue else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(21.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = displayLabel,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle + if (file.isFavorite) " · ★" else "",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onOpenMenu) {
                Icon(
                    imageVector = Icons.Default.MoreVert,
                    contentDescription = "File options",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileGridCard(
    file: CloudFileEntity,
    displayLabel: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer
        ),
        border = if (isSelected) BorderStroke(1.5.dp, TelegramBlue) else null
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isSelected) Icons.Default.CheckCircle else categoryIcon(file.category),
                        contentDescription = file.category,
                        tint = if (isSelected) TelegramBlue else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(21.dp)
                    )
                }
                if (file.isFavorite) {
                    Icon(Icons.Default.Star, contentDescription = "Favorite", tint = StatusWarning, modifier = Modifier.size(18.dp))
                }
            }
            Text(
                text = displayLabel,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = FormatUtils.formatBytes(file.sizeBytes),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun categoryIcon(category: String): ImageVector = when (category) {
    "PHOTOS" -> Icons.Outlined.Image
    "VIDEOS" -> Icons.Outlined.VideoFile
    "MUSIC", "AUDIO" -> Icons.Outlined.AudioFile
    "ZIP", "RAR" -> Icons.Outlined.FolderZip
    "APK" -> Icons.Default.Android
    "PDF", "WORD", "EXCEL", "POWERPOINT", "DOCUMENTS" -> Icons.Outlined.Description
    else -> Icons.Outlined.InsertDriveFile
}
