package com.example.backup

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.example.core.security.RedactingLogger
import com.example.data.local.ActivityEventType
import com.example.data.local.AppSettings
import com.example.data.local.BackupMode
import com.example.data.local.BackupRuleEntity
import com.example.data.local.BackupRunEntity
import com.example.data.local.BackupsRepository
import com.example.root.RootManager
import com.example.telegram.TelegramAuthState
import com.example.telegram.TelegramGateway
import com.example.transfer.TransferManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit

/**
 * Intelligent Auto Backup engine supporting:
 * - Standard Backup (user-granted SAF folders & selected files)
 * - Root Backup (explicitly selected accessible root directories)
 * - Full Selected Backup (both Standard & Root selected targets)
 *
 * Strictly enforces:
 * - Never silently scans the entire device
 * - Excludes Private Vault directories & .bmv files from ordinary Auto Backup
 * - SHA-256 duplicate avoidance
 * - Never deletes cloud backups when local files are deleted
 */
class AutoBackupEngine(
    private val context: Context,
    private val repository: BackupsRepository,
    private val telegramGateway: TelegramGateway,
    private val transferManager: TransferManager,
    private val rootManager: RootManager
) {
    companion object {
        private const val TAG = "AutoBackupEngine"
        const val PERIODIC_WORK_NAME = "backups_masters_periodic_auto_backup"
        const val MANUAL_WORK_NAME = "backups_masters_manual_backup"
    }

    fun syncSchedule(settings: AppSettings) {
        val workManager = runCatching { WorkManager.getInstance(context) }.getOrElse {
            RedactingLogger.w(TAG, "WorkManager not initialized yet: ${it.message}")
            return
        }
        if (!settings.autoBackupEnabled || settings.backupPaused) {
            workManager.cancelUniqueWork(PERIODIC_WORK_NAME)
            return
        }

        val networkType = when {
            settings.wifiOnly && !settings.allowMobileData -> NetworkType.UNMETERED
            else -> NetworkType.CONNECTED
        }

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(networkType)
            .setRequiresCharging(settings.chargingOnly)
            .build()

        val intervalHours = settings.backupIntervalHours.coerceIn(1, 168).toLong()
        val request = PeriodicWorkRequestBuilder<AutoBackupWorker>(intervalHours, TimeUnit.HOURS)
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
            .build()

        workManager.enqueueUniquePeriodicWork(
            PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun triggerImmediateWorker(settings: AppSettings) {
        val workManager = runCatching { WorkManager.getInstance(context) }.getOrElse {
            RedactingLogger.w(TAG, "WorkManager not initialized yet: ${it.message}")
            return
        }
        val networkType = if (settings.wifiOnly && !settings.allowMobileData) {
            NetworkType.UNMETERED
        } else {
            NetworkType.CONNECTED
        }
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(networkType)
            .build()
        val request = OneTimeWorkRequestBuilder<AutoBackupWorker>()
            .setConstraints(constraints)
            .build()
        workManager.enqueueUniqueWork(MANUAL_WORK_NAME, ExistingWorkPolicy.KEEP, request)
    }

    suspend fun runBackupNow(requestedMode: BackupMode? = null): Result<BackupRunEntity> = withContext(Dispatchers.IO) {
        val settings = repository.settings.currentSettings()
        if (settings.backupPaused) {
            return@withContext Result.failure(IllegalStateException("Auto Backup is currently paused. Resume backup first."))
        }
        if (settings.connectedChannelId == 0L) {
            return@withContext Result.failure(IllegalStateException("Connect a private Telegram channel before running backup."))
        }
        if (telegramGateway.authState.value !is TelegramAuthState.Ready) {
            return@withContext Result.failure(IllegalStateException("Telegram account must be signed in before running backup."))
        }

        val activeMode = requestedMode ?: runCatching { BackupMode.valueOf(settings.activeBackupMode) }.getOrDefault(BackupMode.STANDARD)
        val allEnabledRules = repository.getEnabledBackupRules()
        val matchingRules = when (activeMode) {
            BackupMode.STANDARD -> allEnabledRules.filter { it.mode == BackupMode.STANDARD.name }
            BackupMode.ROOT -> allEnabledRules.filter { it.mode == BackupMode.ROOT.name }
            BackupMode.FULL_SELECTED -> allEnabledRules
        }

        if (matchingRules.isEmpty()) {
            return@withContext Result.failure(
                IllegalStateException("No backup folders or rules selected for ${activeMode.label}. Add a folder or files first.")
            )
        }

        val runId = repository.insertBackupRun(
            BackupRunEntity(
                startedAt = System.currentTimeMillis(),
                mode = activeMode.name,
                status = "RUNNING",
                summaryMessage = "Scanning ${matchingRules.size} selected backup source(s)..."
            )
        )

        var scanned = 0
        var uploaded = 0
        var skippedDuplicates = 0
        var failed = 0
        var bytesQueued = 0L
        val inaccessiblePaths = mutableListOf<String>()

        for (rule in matchingRules) {
            if (repository.settings.currentSettings().backupPaused) {
                break
            }
            if (rule.mode == BackupMode.ROOT.name) {
                val stats = processRootRule(rule, inaccessiblePaths)
                scanned += stats.scanned
                uploaded += stats.queued
                skippedDuplicates += stats.duplicates
                failed += stats.failed
                bytesQueued += stats.bytes
            } else {
                val stats = processStandardSafRule(rule, inaccessiblePaths)
                scanned += stats.scanned
                uploaded += stats.queued
                skippedDuplicates += stats.duplicates
                failed += stats.failed
                bytesQueued += stats.bytes
            }
            repository.updateBackupRule(
                rule.copy(
                    lastScanAt = System.currentTimeMillis(),
                    lastBackupAt = System.currentTimeMillis()
                )
            )
        }

        val finalStatus = when {
            failed > 0 && uploaded == 0 -> "COMPLETED_WITH_ERRORS"
            failed > 0 -> "PARTIAL"
            else -> "COMPLETED"
        }
        val summary = "Scanned $scanned • Queued $uploaded • Duplicates skipped $skippedDuplicates • Failed $failed"
        val finishedRun = BackupRunEntity(
            id = runId,
            startedAt = System.currentTimeMillis(),
            finishedAt = System.currentTimeMillis(),
            mode = activeMode.name,
            status = finalStatus,
            scannedCount = scanned,
            uploadedCount = uploaded,
            skippedDuplicatesCount = skippedDuplicates,
            failedCount = failed,
            inaccessiblePathsSummary = inaccessiblePaths.take(15).joinToString("\n"),
            bytesUploaded = bytesQueued,
            summaryMessage = summary
        )
        repository.updateBackupRun(finishedRun)
        repository.logActivity(
            if (activeMode == BackupMode.ROOT) ActivityEventType.ROOT else ActivityEventType.BACKUP,
            "${activeMode.label} finished",
            summary,
            isError = failed > 0
        )
        Result.success(finishedRun)
    }

    private data class RuleCounters(
        var scanned: Int = 0,
        var queued: Int = 0,
        var duplicates: Int = 0,
        var failed: Int = 0,
        var bytes: Long = 0L
    )

    private suspend fun processStandardSafRule(
        rule: BackupRuleEntity,
        inaccessiblePaths: MutableList<String>
    ): RuleCounters {
        val counters = RuleCounters()
        val uri = runCatching { Uri.parse(rule.treeUriOrPath) }.getOrNull() ?: return counters
        val rootDoc = DocumentFile.fromTreeUri(context, uri)
            ?: DocumentFile.fromSingleUri(context, uri)

        if (rootDoc == null || !rootDoc.exists() || !rootDoc.canRead()) {
            inaccessiblePaths.add("${rule.name}: Permission expired or folder inaccessible")
            counters.failed++
            return counters
        }

        val folderId = repository.getOrCreateFolderByName(rule.name)
        val queue = ArrayDeque<DocumentFile>()
        queue.add(rootDoc)

        while (queue.isNotEmpty()) {
            val current = queue.removeFirst()
            val docName = current.name.orEmpty()
            // Strictly exclude Private Vault files from ordinary Auto Backup
            if (docName.endsWith(".bmv", ignoreCase = true) || docName.contains("private_vault_encrypted")) {
                continue
            }
            if (current.isDirectory) {
                current.listFiles().forEach { queue.add(it) }
            } else if (current.isFile && current.length() > 0L) {
                counters.scanned++
                val enqueueRes = transferManager.enqueueUploadFromUri(
                    uri = current.uri,
                    folderId = folderId,
                    sourceHint = rule.categoryKey
                )
                enqueueRes.onSuccess {
                    counters.queued++
                    counters.bytes += current.length()
                }.onFailure { err ->
                    val msg = err.message.orEmpty()
                    if (msg.contains("Duplicate", ignoreCase = true)) {
                        counters.duplicates++
                    } else {
                        counters.failed++
                        inaccessiblePaths.add("$docName: $msg")
                    }
                }
            }
        }
        return counters
    }

    private suspend fun processRootRule(
        rule: BackupRuleEntity,
        inaccessiblePaths: MutableList<String>
    ): RuleCounters {
        val counters = RuleCounters()
        val dirPath = rule.treeUriOrPath
        if (!rootManager.isPathAllowedForBackup(dirPath)) {
            inaccessiblePaths.add("$dirPath: Blocked by system partition safety policy")
            counters.failed++
            return counters
        }

        val listResult = rootManager.listDirectory(dirPath)
        val entries = listResult.getOrElse { err ->
            inaccessiblePaths.add("$dirPath: ${err.message}")
            counters.failed++
            return counters
        }

        val rootFolderId = repository.getOrCreateFolderByName("Root Backups")
        val stagingRoot = File(context.cacheDir, "root_staging").apply { mkdirs() }

        for (entry in entries) {
            if (!entry.accessible) {
                inaccessiblePaths.add("${entry.path}: ${entry.accessNote}")
                counters.failed++
                continue
            }
            if (entry.isDirectory) continue
            if (entry.name.endsWith(".bmv", ignoreCase = true)) continue
            if (entry.sizeBytes <= 0L) continue

            counters.scanned++
            val safeName = entry.name.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val staged = File(stagingRoot, "${UUID.randomUUID().toString().take(8)}_$safeName")
            val copyRes = rootManager.copyRootFileToStaging(entry.path, staged)
            if (copyRes.isFailure) {
                counters.failed++
                inaccessiblePaths.add("${entry.path}: ${copyRes.exceptionOrNull()?.message}")
                continue
            }

            val enqueueRes = transferManager.enqueueUploadFromLocalFile(
                file = staged,
                displayName = entry.name,
                folderId = rootFolderId,
                sourceHint = "root",
                deleteSourceAfterUpload = true
            )
            enqueueRes.onSuccess {
                counters.queued++
                counters.bytes += entry.sizeBytes
            }.onFailure { err ->
                staged.delete()
                val msg = err.message.orEmpty()
                if (msg.contains("Duplicate", ignoreCase = true)) {
                    counters.duplicates++
                } else {
                    counters.failed++
                    RedactingLogger.w(TAG, "Root upload enqueue failed: $msg")
                }
            }
        }
        return counters
    }
}
