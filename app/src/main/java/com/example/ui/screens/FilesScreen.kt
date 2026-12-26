package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.security.FormatUtils
import com.example.data.local.CloudFileEntity
import com.example.data.local.FileCategory
import com.example.ui.MainViewModel
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusWarning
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
    val files by viewModel.regularFiles.collectAsStateWithLifecycle()
    val folders by viewModel.folders.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var isGridView by remember { mutableStateOf(false) }
    var selectedCategory by remember { mutableStateOf<String>("ALL") }
    var selectedFolderId by remember { mutableStateOf<Long?>(null) }
    var sortOption by remember { mutableStateOf(FileSortOption.NEWEST) }
    var sortMenuExpanded by remember { mutableStateOf(false) }

    var selectedFileIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var detailFile by remember { mutableStateOf<CloudFileEntity?>(null) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<CloudFileEntity?>(null) }
    var moveTarget by remember { mutableStateOf<CloudFileEntity?>(null) }
    var deleteConfirmTargets by remember { mutableStateOf<List<CloudFileEntity>>(emptyList()) }

    val filteredFiles = remember(files, searchQuery, selectedCategory, selectedFolderId, sortOption) {
        files.filter { file ->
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
            matchesSearch && matchesCategory && matchesFolder
        }.let { list ->
            when (sortOption) {
                FileSortOption.NEWEST -> list.sortedByDescending { it.uploadedAt }
                FileSortOption.OLDEST -> list.sortedBy { it.uploadedAt }
                FileSortOption.NAME_ASC -> list.sortedBy { it.displayName.lowercase() }
                FileSortOption.SIZE_DESC -> list.sortedByDescending { it.sizeBytes }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Multi-Selection Action Bar or Search Header
        if (selectedFileIds.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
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
                        val targets = files.filter { it.id in selectedFileIds }
                        targets.forEach { viewModel.toggleFavorite(it) }
                        selectedFileIds = emptySet()
                    }) {
                        Icon(Icons.Default.Star, contentDescription = "Toggle favorites")
                    }
                    IconButton(onClick = {
                        deleteConfirmTargets = files.filter { it.id in selectedFileIds }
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
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search name, MIME, SHA-256...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("files_search_input")
                )
                IconButton(
                    onClick = { isGridView = !isGridView },
                    modifier = Modifier.testTag("files_toggle_view_button")
                ) {
                    Icon(
                        imageVector = if (isGridView) Icons.Default.ViewList else Icons.Default.GridView,
                        contentDescription = if (isGridView) "Switch to list view" else "Switch to grid view"
                    )
                }
                Box {
                    IconButton(
                        onClick = { sortMenuExpanded = true },
                        modifier = Modifier.testTag("files_sort_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = "Sort files")
                    }
                    DropdownMenu(
                        expanded = sortMenuExpanded,
                        onDismissRequest = { sortMenuExpanded = false }
                    ) {
                        FileSortOption.entries.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option.label) },
                                onClick = {
                                    sortOption = option
                                    sortMenuExpanded = false
                                }
                            )
                        }
                    }
                }
            }
        }

        // Category Filter Chips
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                FilterChip(
                    selected = selectedCategory == "ALL",
                    onClick = { selectedCategory = "ALL" },
                    label = { Text("All") }
                )
            }
            item {
                FilterChip(
                    selected = selectedCategory == "FAVORITES",
                    onClick = { selectedCategory = "FAVORITES" },
                    label = { Text("Favorites") },
                    leadingIcon = { Icon(Icons.Default.Star, contentDescription = null, modifier = Modifier.size(16.dp)) }
                )
            }
            items(FileCategory.entries) { cat ->
                FilterChip(
                    selected = selectedCategory == cat.name,
                    onClick = { selectedCategory = cat.name },
                    label = { Text(cat.label) }
                )
            }
        }

        // App-Managed Folders Row
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            item {
                FilterChip(
                    selected = selectedFolderId == null,
                    onClick = { selectedFolderId = null },
                    label = { Text("All Folders") }
                )
            }
            items(folders, key = { it.id }) { folder ->
                FilterChip(
                    selected = selectedFolderId == folder.id,
                    onClick = {
                        selectedFolderId = if (selectedFolderId == folder.id) null else folder.id
                    },
                    leadingIcon = { Icon(Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text(folder.name) }
                )
            }
            item {
                OutlinedButton(
                    onClick = { showNewFolderDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("files_new_folder_button")
                ) {
                    Icon(Icons.Default.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("New Folder")
                }
            }
        }

        // Files List or Grid
        if (filteredFiles.isEmpty()) {
            EmptyStateCard(
                icon = Icons.Default.Folder,
                title = "No matching cloud files",
                subtitle = if (files.isEmpty()) {
                    "Upload files from Upload tab or rebuild your library from an existing private Telegram channel."
                } else {
                    "Adjust your search, category filter, or folder selection."
                },
                action = {
                    Button(onClick = onOpenUpload, shape = RoundedCornerShape(14.dp)) {
                        Text("Upload Files")
                    }
                }
            )
        } else if (isGridView) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 152.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(filteredFiles, key = { it.id }) { file ->
                    val isSelected = file.id in selectedFileIds
                    FileGridCard(
                        file = file,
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
                contentPadding = PaddingValues(bottom = 24.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(filteredFiles, key = { it.id }) { file ->
                    val isSelected = file.id in selectedFileIds
                    FileListRow(
                        file = file,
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
                        },
                        onToggleFavorite = { viewModel.toggleFavorite(file) }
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

        ModalBottomSheet(onDismissRequest = { detailFile = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = file.displayName,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${FormatUtils.formatBytes(file.sizeBytes)} • ${file.mimeType} • ${file.category}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "SHA-256: ${file.sha256}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Telegram Msg #${file.telegramMessageId} • Uploaded: ${dateFmt.format(Date(file.uploadedAt))}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (file.downloadedAt != null) {
                            Text(
                                text = "Last downloaded: ${dateFmt.format(Date(file.downloadedAt))}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            viewModel.enqueueDownload(file)
                            detailFile = null
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (hasLocalCache) "Re-Download" else "Download")
                    }
                    if (isPlayable) {
                        Button(
                            onClick = {
                                detailFile = null
                                viewModel.playCloudMedia(file, onOpenPlayer)
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Play")
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = {
                            detailFile = null
                            renameTarget = file
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Rename")
                    }
                    OutlinedButton(
                        onClick = {
                            detailFile = null
                            moveTarget = file
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.DriveFileMove, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Move")
                    }
                    if (hasLocalCache) {
                        OutlinedButton(
                            onClick = {
                                val cachedFile = File(file.cachedLocalPath!!)
                                val shareIntent = viewModel.mediaCacheManager.buildShareIntent(cachedFile, file.mimeType)
                                context.startActivity(Intent.createChooser(shareIntent, "Share ${file.displayName}"))
                                detailFile = null
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Share")
                        }
                    }
                }

                OutlinedButton(
                    onClick = {
                        detailFile = null
                        deleteConfirmTargets = listOf(file)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusDanger),
                    border = BorderStroke(1.dp, StatusDanger.copy(alpha = 0.6f))
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Delete Cloud File")
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    // Create Folder Dialog
    if (showNewFolderDialog) {
        var folderName by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            title = { Text("Create App-Managed Folder") },
            text = {
                OutlinedTextField(
                    value = folderName,
                    onValueChange = { folderName = it },
                    label = { Text("Folder name") },
                    singleLine = true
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
                    singleLine = true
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
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(Icons.Default.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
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
                    "This will permanently delete ${deleteConfirmTargets.size} file(s) from your connected Telegram channel and local index. Original local files on your device are never deleted."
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileListRow(
    file: CloudFileEntity,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer
        ),
        border = BorderStroke(
            1.dp,
            if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isSelected) Icons.Default.CheckCircle else categoryIcon(file.category),
                    contentDescription = file.category,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = file.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${FormatUtils.formatBytes(file.sizeBytes)} • ${file.category}" +
                        if (file.cachedLocalPath != null) " • Cached" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (file.isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                    contentDescription = "Toggle favorite",
                    tint = if (file.isFavorite) StatusWarning else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileGridCard(
    file: CloudFileEntity,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer
        ),
        border = BorderStroke(
            1.dp,
            if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
        )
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
                Icon(
                    imageVector = if (isSelected) Icons.Default.CheckCircle else categoryIcon(file.category),
                    contentDescription = file.category,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(26.dp)
                )
                if (file.isFavorite) {
                    Icon(Icons.Default.Star, contentDescription = "Favorite", tint = StatusWarning, modifier = Modifier.size(18.dp))
                }
            }
            Text(
                text = file.displayName,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${FormatUtils.formatBytes(file.sizeBytes)} • ${file.category}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun categoryIcon(category: String): ImageVector = when (category) {
    "PHOTOS" -> Icons.Default.Image
    "VIDEOS" -> Icons.Default.VideoFile
    "MUSIC", "AUDIO" -> Icons.Default.AudioFile
    "ZIP", "RAR" -> Icons.Default.FolderZip
    "APK" -> Icons.Default.Android
    "PDF", "WORD", "EXCEL", "POWERPOINT", "DOCUMENTS" -> Icons.Default.Description
    else -> Icons.Default.InsertDriveFile
}
