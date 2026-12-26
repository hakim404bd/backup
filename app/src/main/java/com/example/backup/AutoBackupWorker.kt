package com.example.backup

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.BackupsMastersApplication

class AutoBackupWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? BackupsMastersApplication ?: return Result.failure()
        val container = app.container
        container.telegramGateway.start()
        val runResult = container.autoBackupEngine.runBackupNow()
        return if (runResult.isSuccess) {
            Result.success()
        } else {
            val msg = runResult.exceptionOrNull()?.message.orEmpty()
            if (msg.contains("No backup folders", ignoreCase = true) || msg.contains("paused", ignoreCase = true)) {
                Result.success()
            } else {
                Result.retry()
            }
        }
    }
}
