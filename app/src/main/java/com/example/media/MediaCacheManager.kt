package com.example.media

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class MediaCacheManager(private val context: Context) {

    private val downloadsDir: File
        get() = File(context.cacheDir, "downloads").apply { mkdirs() }

    private val mediaCacheDir: File
        get() = File(context.cacheDir, "media_cache").apply { mkdirs() }

    private val stagingDir: File
        get() = File(context.cacheDir, "transfer_staging").apply { mkdirs() }

    suspend fun calculateCacheSizeBytes(): Long = withContext(Dispatchers.IO) {
        dirSize(downloadsDir) + dirSize(mediaCacheDir) + dirSize(stagingDir)
    }

    suspend fun clearTempMediaCache(): Long = withContext(Dispatchers.IO) {
        val before = calculateCacheSizeBytes()
        clearDir(mediaCacheDir)
        clearDir(downloadsDir)
        clearDir(stagingDir)
        before
    }

    fun buildShareIntent(file: File, mimeType: String): Intent {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        return Intent(Intent.ACTION_SEND).apply {
            type = mimeType.ifBlank { "*/*" }
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    private fun dirSize(dir: File): Long {
        if (!dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    private fun clearDir(dir: File) {
        dir.listFiles()?.forEach { child ->
            if (child.isDirectory) child.deleteRecursively() else child.delete()
        }
    }
}
