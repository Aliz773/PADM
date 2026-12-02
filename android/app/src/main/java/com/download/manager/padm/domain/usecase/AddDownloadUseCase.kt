package com.download.manager.padm.domain.usecase

import android.content.Context
import android.net.Uri
import android.os.Environment
import com.download.manager.padm.DownloadApplication
import com.download.manager.padm.domain.model.Download
import com.download.manager.padm.domain.model.DownloadPriority
import com.download.manager.padm.domain.model.DownloadStatus
import com.download.manager.padm.domain.repository.DownloadRepository
import com.download.manager.padm.download.engine.DownloadEngine
import com.download.manager.padm.download.engine.FileUtils
import kotlinx.coroutines.flow.first
import java.io.File
import java.net.URLDecoder

enum class ConflictResolution {
    CHECK,
    REPLACE,
    RENAME,
    RESUME
}

enum class AddDownloadResult {
    SUCCESS,
    CONFLICT
}

class AddDownloadUseCase(
    private val repository: DownloadRepository,
    private val engine: DownloadEngine,
    private val context: Context
) {
    suspend operator fun invoke(
        url: String,
        fileName: String,
        threadCount: Int,
        resolution: ConflictResolution = ConflictResolution.CHECK,
        checksum: String? = null,
        category: String = "General",
        priority: DownloadPriority = DownloadPriority.NORMAL,
        speedLimitKbps: Long = 0,
        userAgent: String? = null,
        referer: String? = null,
        startNow: Boolean = true
    ): AddDownloadResult {
        val trimmedUrl = url.trim()
        if (trimmedUrl.isBlank()) return AddDownloadResult.CONFLICT

        var trimmedFileName = sanitizeFileName(
            fileName.trim().ifBlank { deriveFileName(trimmedUrl) }
        )
        val tempDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
        if (!tempDir.exists()) tempDir.mkdirs()

        val existingDownloads = repository.getAllDownloads().first()
        val sameName = existingDownloads.filter {
            it.fileName.equals(trimmedFileName, ignoreCase = true)
        }

        when (resolution) {
            ConflictResolution.CHECK -> {
                if (sameName.isNotEmpty() || fileExists(tempDir, trimmedFileName)) {
                    return AddDownloadResult.CONFLICT
                }
            }

            ConflictResolution.REPLACE -> {
                for (download in sameName) {
                    if (download.status in RESUMABLE_STATUSES) {
                        engine.stopForReplacement(download.id)
                    }
                    FileUtils.deleteDownloadFiles(context, download)
                    repository.deleteDownload(download)
                }
                deleteFileAndPart(tempDir, trimmedFileName)
            }

            ConflictResolution.RENAME -> {
                trimmedFileName = uniqueName(
                    name = trimmedFileName,
                    taken = existingDownloads.map { it.fileName }.toSet(),
                    directory = tempDir
                )
            }

            ConflictResolution.RESUME -> {
                val resumable = sameName.firstOrNull { it.status in RESUMABLE_STATUSES }
                if (resumable != null) {
                    engine.startDownload(resumable)
                    return AddDownloadResult.SUCCESS
                }
                // Nothing to resume. If the name is still occupied, report a
                // conflict so the sheet can offer replace/rename/custom name
                // instead of silently overwriting a completed file.
                if (sameName.isNotEmpty() || fileExists(tempDir, trimmedFileName)) {
                    return AddDownloadResult.CONFLICT
                }
            }
        }

        val targetFile = File(tempDir, trimmedFileName)
        val speedBytes = (speedLimitKbps.coerceAtLeast(0)) * 1024L

        val download = Download(
            url = trimmedUrl,
            fileName = trimmedFileName,
            filePath = targetFile.absolutePath,
            totalBytes = 0,
            downloadedBytes = 0,
            mimeType = null,
            status = if (startNow) DownloadStatus.QUEUED else DownloadStatus.PENDING,
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis(),
            currentSpeed = 0,
            averageSpeed = 0,
            eta = 0,
            threadCount = threadCount,
            supportsRange = false,
            errorMessage = null,
            checksum = checksum,
            category = category,
            priority = priority,
            speedLimitBytesPerSec = speedBytes,
            userAgent = userAgent?.trim()?.ifBlank { null },
            referer = referer?.trim()?.ifBlank { null }
        )

        val id = repository.insertDownload(download)
        if (startNow) {
            engine.startDownload(download.copy(id = id))
        }
        return AddDownloadResult.SUCCESS
    }

    private fun deriveFileName(url: String): String {
        return try {
            val lastSegment = Uri.parse(url).lastPathSegment
            val decoded = lastSegment?.let { URLDecoder.decode(it, "UTF-8") }
            if (!decoded.isNullOrBlank()) FileUtils.getFilenameFromResponse(url, null, null)
            else "download_${System.currentTimeMillis()}"
        } catch (e: Exception) {
            "download_${System.currentTimeMillis()}"
        }
    }

    /**
     * Keeps user-supplied names inside the download directory. Path separators
     * and control characters are replaced instead of letting File() interpret
     * them as directories or traversal.
     */
    private fun sanitizeFileName(raw: String): String {
        val cleaned = raw
            .replace('/', '_')
            .replace('\\', '_')
            .filter { it.code >= 0x20 }
            .trim()
            .trim('.')
        return cleaned.ifBlank { "download_${System.currentTimeMillis()}" }
    }

    /** Used by the add-download sheet for live duplicate detection. */
    suspend fun isFileNameTaken(fileName: String): Boolean {
        val trimmed = fileName.trim()
        if (trimmed.isEmpty()) return false
        if (repository.getAllDownloads().first().any {
                it.fileName.equals(trimmed, ignoreCase = true)
            }
        ) {
            return true
        }
        val directory = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
            ?: context.filesDir
        return fileExists(directory, trimmed)
    }

    /** True when an existing row with this name can actually be resumed. */
    suspend fun hasResumableDownload(fileName: String): Boolean {
        val trimmed = fileName.trim()
        if (trimmed.isEmpty()) return false
        return repository.getAllDownloads().first().any {
            it.fileName.equals(trimmed, ignoreCase = true) &&
                it.status in RESUMABLE_STATUSES
        }
    }

    private fun uniqueName(name: String, taken: Set<String>, directory: File): String {
        val freeOnDisk = !fileExists(directory, name)
        val freeInDb = taken.none { it.equals(name, ignoreCase = true) }
        if (freeOnDisk && freeInDb) return name

        val dot = name.lastIndexOf('.')
        val baseName = if (dot > 0) name.substring(0, dot) else name
        val extension = if (dot > 0) name.substring(dot) else ""
        var index = 1
        while (true) {
            val candidate = "$baseName ($index)$extension"
            val used = taken.any { it.equals(candidate, ignoreCase = true) } ||
                fileExists(directory, candidate)
            if (!used) return candidate
            index++
        }
    }

    private fun fileExists(directory: File, name: String): Boolean =
        File(directory, name).exists() || File(directory, "$name.part").exists()

    private fun deleteFileAndPart(directory: File, name: String) {
        File(directory, name).delete()
        File(directory, "$name.part").delete()
    }

    private companion object {
        val RESUMABLE_STATUSES = setOf(
            DownloadStatus.PAUSED,
            DownloadStatus.FAILED,
            DownloadStatus.PENDING,
            DownloadStatus.QUEUED,
            DownloadStatus.DOWNLOADING
        )
    }
}
