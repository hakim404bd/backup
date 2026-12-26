package com.example.root

import com.example.core.security.RedactingLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.TimeUnit

enum class RootProvider(val displayName: String) {
    APATCH("APatch"),
    MAGISK("Magisk"),
    KERNELSU("KernelSU"),
    KERNELSU_NEXT("KernelSU Next"),
    GENERIC_SU("Standard su"),
    NONE("No Root Detected")
}

data class RootEnvironmentStatus(
    val isRootAvailable: Boolean = false,
    val isSuperuserGranted: Boolean = false,
    val provider: RootProvider = RootProvider.NONE,
    val suVersion: String = "",
    val selinuxMode: String = "Unknown",
    val statusMessage: String = "Not checked yet"
)

data class RootDirectoryEntry(
    val path: String,
    val name: String,
    val isDirectory: Boolean,
    val sizeBytes: Long = 0L,
    val accessible: Boolean = true,
    val accessNote: String = ""
)

/**
 * Handles root environment detection (APatch primary, Magisk, KernelSU, KernelSU Next),
 * explicit superuser authorization, safe directory inspection, and read-only file staging.
 *
 * Security boundaries strictly enforced:
 * - Never modifies SELinux mode (no `setenforce 0`).
 * - Blocks raw block devices, boot, modem, radio, bootloader, and system partitions.
 * - Never executes uploaded or discovered APK files.
 * - Rejects shell metacharacters and path traversal segments (`..`).
 */
class RootManager {

    companion object {
        private const val TAG = "RootManager"
        private const val COMMAND_TIMEOUT_SEC = 15L

        private val FORBIDDEN_PREFIXES = listOf(
            "/dev/block",
            "/dev/mtd",
            "/proc",
            "/sys",
            "/boot",
            "/vendor_boot",
            "/init_boot",
            "/modem",
            "/firmware",
            "/persist",
            "/efs",
            "/system",
            "/vendor",
            "/product",
            "/odm",
            "/apex"
        )

        private val UNSAFE_PATH_CHARS = Regex("""[;&|`$<>\\"\n\r\u0000]""")

        val recommendedUserDirectories = listOf(
            "/sdcard/DCIM",
            "/sdcard/Pictures",
            "/sdcard/Movies",
            "/sdcard/Download",
            "/sdcard/Documents",
            "/sdcard/Music",
            "/sdcard/Android/media/com.whatsapp/WhatsApp/Media"
        )
    }

    private val _status = MutableStateFlow(RootEnvironmentStatus())
    val status: StateFlow<RootEnvironmentStatus> = _status.asStateFlow()

    fun isPathAllowedForBackup(path: String): Boolean {
        val normalized = path.trim()
        if (normalized.isEmpty() || !normalized.startsWith("/")) return false
        if (normalized.contains("..")) return false
        if (UNSAFE_PATH_CHARS.containsMatchIn(normalized)) return false
        if (normalized == "/") return false
        val lower = normalized.lowercase()
        return FORBIDDEN_PREFIXES.none { prefix ->
            lower == prefix || lower.startsWith("$prefix/")
        }
    }

    fun parseRootProvider(versionOutput: String, existingPaths: Set<String> = emptySet()): RootProvider {
        val lower = versionOutput.lowercase()
        return when {
            lower.contains("apatch") || lower.contains("apd") || existingPaths.any { it.contains("apatch") || it.contains("/data/adb/apd") || it.contains("/data/adb/ap/") } ->
                RootProvider.APATCH
            lower.contains("magisk") || existingPaths.any { it.contains("magisk") } ->
                RootProvider.MAGISK
            lower.contains("kernelsu next") || lower.contains("ksu-next") || lower.contains("ksunext") ->
                RootProvider.KERNELSU_NEXT
            lower.contains("kernelsu") || lower.contains("ksud") || existingPaths.any { it.contains("ksud") } ->
                RootProvider.KERNELSU
            versionOutput.isNotBlank() || existingPaths.isNotEmpty() ->
                RootProvider.GENERIC_SU
            else -> RootProvider.NONE
        }
    }

    /**
     * Passive check for root binaries without triggering an unwanted superuser popup.
     */
    suspend fun detectEnvironment(): RootEnvironmentStatus = withContext(Dispatchers.IO) {
        val candidateBins = listOf(
            "/data/adb/ap/bin/su",
            "/data/adb/apd",
            "/data/adb/ksu/bin/su",
            "/data/adb/ksud",
            "/data/adb/magisk",
            "/sbin/su",
            "/system/bin/su",
            "/system/xbin/su",
            "/vendor/bin/su",
            "/su/bin/su"
        )
        val found = candidateBins.filter { File(it).exists() }.toSet()
        val whichSu = runNonRootCommand(listOf("which", "su")).getOrDefault("").trim()
        val allFound = if (whichSu.isNotBlank()) found + whichSu else found
        val selinux = runNonRootCommand(listOf("getenforce")).getOrDefault("Enforcing / Restricted").trim()

        val versionHint = if (allFound.isNotEmpty()) {
            runNonRootCommand(listOf("su", "-v")).getOrDefault("").trim()
        } else ""

        val provider = parseRootProvider(versionHint, allFound)
        val available = allFound.isNotEmpty()

        val result = RootEnvironmentStatus(
            isRootAvailable = available,
            isSuperuserGranted = _status.value.isSuperuserGranted && available,
            provider = provider,
            suVersion = versionHint,
            selinuxMode = selinux.ifBlank { "Enforcing" },
            statusMessage = if (available) {
                "${provider.displayName} binary detected. Tap 'Request Superuser' to authorize Root Backup."
            } else {
                "No root binary detected. Standard Backup & Private Vault operate normally without root."
            }
        )
        _status.value = result
        result
    }

    /**
     * Explicitly requests superuser access via `su -c id` upon owner action.
     */
    suspend fun requestSuperuserPermission(): Result<RootEnvironmentStatus> = withContext(Dispatchers.IO) {
        val idOut = runSuCommand("id")
        if (idOut.isFailure) {
            val failed = _status.value.copy(
                isSuperuserGranted = false,
                statusMessage = "Superuser request denied or unavailable: ${idOut.exceptionOrNull()?.message}"
            )
            _status.value = failed
            return@withContext Result.failure(IllegalStateException(failed.statusMessage))
        }

        val uidText = idOut.getOrDefault("")
        val granted = uidText.contains("uid=0")
        val versionOut = runSuCommand("su -v || echo ''").getOrDefault("").trim()
        val apatchCheck = runSuCommand("test -e /data/adb/apd && echo apatch || true").getOrDefault("").trim()
        val ksuCheck = runSuCommand("test -e /data/adb/ksud && echo kernelsu || true").getOrDefault("").trim()
        val magiskCheck = runSuCommand("test -e /data/adb/magisk && echo magisk || true").getOrDefault("").trim()
        val selinux = runSuCommand("getenforce").getOrDefault("Enforcing").trim()

        val combinedHints = "$versionOut $apatchCheck $ksuCheck $magiskCheck"
        val provider = parseRootProvider(combinedHints)

        val updated = RootEnvironmentStatus(
            isRootAvailable = true,
            isSuperuserGranted = granted,
            provider = provider,
            suVersion = versionOut.ifBlank { provider.displayName },
            selinuxMode = selinux.ifBlank { "Enforcing" },
            statusMessage = if (granted) {
                "Superuser granted via ${provider.displayName} (SELinux: $selinux — untouched)."
            } else {
                "Root shell returned non-root UID."
            }
        )
        _status.value = updated
        if (granted) Result.success(updated) else Result.failure(SecurityException(updated.statusMessage))
    }

    /**
     * Lists accessible files and subdirectories inside an allowed root path.
     * Reports SELinux/permission failures transparently.
     */
    suspend fun listDirectory(directoryPath: String): Result<List<RootDirectoryEntry>> = withContext(Dispatchers.IO) {
        if (!isPathAllowedForBackup(directoryPath)) {
            return@withContext Result.failure(
                SecurityException("Blocked protected system/partition path: $directoryPath")
            )
        }
        val quoted = shellSingleQuote(directoryPath)
        val cmd = "ls -la $quoted 2>&1"
        val output = if (_status.value.isSuperuserGranted) {
            runSuCommand(cmd)
        } else {
            // Fall back to regular File listing if readable without root
            val dir = File(directoryPath)
            if (!dir.exists() || !dir.canRead()) {
                return@withContext Result.failure(
                    SecurityException("Directory requires superuser access or is inaccessible: $directoryPath")
                )
            }
            val entries = dir.listFiles()?.map { f ->
                RootDirectoryEntry(
                    path = f.absolutePath,
                    name = f.name,
                    isDirectory = f.isDirectory,
                    sizeBytes = if (f.isFile) f.length() else 0L,
                    accessible = f.canRead(),
                    accessNote = if (f.canRead()) "Readable" else "Permission denied"
                )
            }?.sortedWith(compareByDescending<RootDirectoryEntry> { it.isDirectory }.thenBy { it.name })
                ?: emptyList()
            return@withContext Result.success(entries)
        }

        output.map { raw ->
            val entries = mutableListOf<RootDirectoryEntry>()
            for (line in raw.lineSequence()) {
                val trimmed = line.trim()
                if (trimmed.isEmpty() || trimmed.startsWith("total ")) continue
                if (trimmed.contains("Permission denied", ignoreCase = true) ||
                    trimmed.contains("No such file", ignoreCase = true)
                ) {
                    entries.add(
                        RootDirectoryEntry(
                            path = directoryPath,
                            name = directoryPath.substringAfterLast('/'),
                            isDirectory = true,
                            accessible = false,
                            accessNote = trimmed
                        )
                    )
                    continue
                }
                val parts = trimmed.split(Regex("\\s+"), limit = 8)
                if (parts.size >= 8) {
                    val perms = parts[0]
                    val size = parts[4].toLongOrNull() ?: 0L
                    val name = parts[7]
                    if (name == "." || name == "..") continue
                    val fullPath = if (directoryPath.endsWith("/")) "$directoryPath$name" else "$directoryPath/$name"
                    entries.add(
                        RootDirectoryEntry(
                            path = fullPath,
                            name = name,
                            isDirectory = perms.startsWith("d"),
                            sizeBytes = size,
                            accessible = true,
                            accessNote = perms
                        )
                    )
                }
            }
            entries.sortedWith(compareByDescending<RootDirectoryEntry> { it.isDirectory }.thenBy { it.name })
        }
    }

    /**
     * Stages a single root-readable file into an app-private destination file for hashing & upload.
     * Never executes APK files or modifies source files.
     */
    suspend fun copyRootFileToStaging(sourcePath: String, destinationFile: File): Result<File> =
        withContext(Dispatchers.IO) {
            if (!isPathAllowedForBackup(sourcePath)) {
                return@withContext Result.failure(SecurityException("Path blocked by safety policy: $sourcePath"))
            }
            if (!_status.value.isSuperuserGranted) {
                return@withContext Result.failure(SecurityException("Superuser permission not granted."))
            }
            val quotedSrc = shellSingleQuote(sourcePath)
            runCatching {
                val process = ProcessBuilder("su", "-c", "cat $quotedSrc").start()
                destinationFile.outputStream().buffered().use { out ->
                    process.inputStream.copyTo(out, 64 * 1024)
                }
                val finished = process.waitFor(60, TimeUnit.SECONDS)
                if (!finished) {
                    process.destroyForcibly()
                    destinationFile.delete()
                    throw IllegalStateException("Timed out reading $sourcePath via su.")
                }
                if (process.exitValue() != 0) {
                    val err = process.errorStream.bufferedReader().readText().trim()
                    destinationFile.delete()
                    throw SecurityException("Inaccessible path ($sourcePath): ${err.ifBlank { "exit ${process.exitValue()}" }}")
                }
                destinationFile
            }
        }

    private fun runNonRootCommand(args: List<String>): Result<String> {
        return runCatching {
            val process = ProcessBuilder(args).redirectErrorStream(true).start()
            val out = process.inputStream.bufferedReader().readText()
            process.waitFor(COMMAND_TIMEOUT_SEC, TimeUnit.SECONDS)
            if (process.exitValue() == 0) out else throw IllegalStateException(out)
        }
    }

    private fun runSuCommand(command: String): Result<String> {
        return runCatching {
            val process = ProcessBuilder("su", "-c", command).redirectErrorStream(true).start()
            val out = process.inputStream.bufferedReader().readText()
            val done = process.waitFor(COMMAND_TIMEOUT_SEC, TimeUnit.SECONDS)
            if (!done) {
                process.destroyForcibly()
                throw IllegalStateException("Root command timed out")
            }
            if (process.exitValue() == 0) {
                out
            } else {
                RedactingLogger.w(TAG, "su command failed (${process.exitValue()})")
                throw IllegalStateException(out.ifBlank { "Exit code ${process.exitValue()}" })
            }
        }
    }

    private fun shellSingleQuote(value: String): String = "'" + value.replace("'", "'\"'\"'") + "'"
}
