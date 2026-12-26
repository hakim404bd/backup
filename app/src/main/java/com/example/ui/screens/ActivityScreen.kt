package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.security.FormatUtils
import com.example.data.local.TransferDirection
import com.example.data.local.TransferStatus
import com.example.data.local.TransferTaskEntity
import com.example.ui.MainViewModel
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Transfer Manager & Log", style = MaterialTheme.typography.headlineMedium)
            StatusPill(
                label = if (isNetworkAvailable) "Network Online" else "Offline",
                dotColor = if (isNetworkAvailable) StatusSuccess else StatusDanger
            )
        }

        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            listOf("Transfer Queue (${allTransfers.size})", "Activity History").forEachIndexed { idx, label ->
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
                        shape = RoundedCornerShape(12.dp),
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
                    title = "No transfers in queue",
                    subtitle = "Uploads, Auto Backups, Vault syncs, and downloads will show live progress, speed, and ETA here."
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 100.dp),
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                if (recentActivity.isNotEmpty()) {
                    OutlinedButton(onClick = { viewModel.clearActivityLogs() }, shape = RoundedCornerShape(12.dp)) {
                        Text("Clear History")
                    }
                }
            }
            if (recentActivity.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Default.History,
                    title = "No activity recorded yet",
                    subtitle = "Authentication, uploads, downloads, backups, Vault encryption, and Root operations appear here."
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 100.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(recentActivity, key = { it.id }) { log ->
                        val timeStr = SimpleDateFormat("MMM d, HH:mm:ss", Locale.US).format(Date(log.timestamp))
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(
                                1.dp,
                                if (log.isError) StatusDanger.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outline
                            )
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${log.eventType} • ${log.title}",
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
        TransferStatus.RUNNING.name -> MaterialTheme.colorScheme.primary
        TransferStatus.PAUSED.name, TransferStatus.QUEUED.name -> StatusWarning
        else -> StatusDanger
    }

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
                            if (task.isVaultEncrypted) " • AES-256-GCM" else "",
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
                        text = "${(progress * 100).toInt()}% • ${FormatUtils.formatSpeed(task.speedBytesPerSec)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "ETA: ${FormatUtils.formatEta(task.etaSeconds)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!task.errorMessage.isNullOrBlank()) {
                Text(
                    text = task.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = StatusDanger
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                when (task.status) {
                    TransferStatus.RUNNING.name, TransferStatus.QUEUED.name -> {
                        IconButton(onClick = onPause) {
                            Icon(Icons.Default.Pause, contentDescription = "Pause transfer")
                        }
                        IconButton(onClick = onCancel) {
                            Icon(Icons.Default.Cancel, contentDescription = "Cancel transfer", tint = StatusDanger)
                        }
                    }
                    TransferStatus.PAUSED.name -> {
                        IconButton(onClick = onResume) {
                            Icon(Icons.Default.PlayArrow, contentDescription = "Resume transfer")
                        }
                        IconButton(onClick = onCancel) {
                            Icon(Icons.Default.Cancel, contentDescription = "Cancel transfer", tint = StatusDanger)
                        }
                    }
                    TransferStatus.FAILED.name -> {
                        IconButton(onClick = onRetry) {
                            Icon(Icons.Default.Refresh, contentDescription = "Retry transfer")
                        }
                        IconButton(onClick = onRemove) {
                            Icon(Icons.Default.Delete, contentDescription = "Remove task", tint = StatusDanger)
                        }
                    }
                    else -> {
                        IconButton(onClick = onRemove) {
                            Icon(Icons.Default.Delete, contentDescription = "Remove from history")
                        }
                    }
                }
            }
        }
    }
}
