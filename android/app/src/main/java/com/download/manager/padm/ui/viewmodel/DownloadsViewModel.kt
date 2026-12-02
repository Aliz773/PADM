package com.download.manager.padm.ui.viewmodel

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.download.manager.padm.DownloadApplication
import com.download.manager.padm.R
import com.download.manager.padm.domain.model.Download
import com.download.manager.padm.domain.model.DownloadPriority
import com.download.manager.padm.domain.model.DownloadStatus
import com.download.manager.padm.domain.usecase.*
import com.download.manager.padm.download.engine.DownloadActions
import com.download.manager.padm.download.engine.FileUtils
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

class DownloadsViewModel(
    private val getDownloadsUseCase: GetDownloadsUseCase,
    private val addDownloadUseCase: AddDownloadUseCase,
    private val pauseDownloadUseCase: PauseDownloadUseCase,
    private val resumeDownloadUseCase: ResumeDownloadUseCase
) : ViewModel() {

    val downloads: StateFlow<List<Download>> = getDownloadsUseCase()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    suspend fun addDownload(
        url: String,
        fileName: String,
        threadCount: Int = 4,
        resolution: ConflictResolution = ConflictResolution.CHECK,
        checksum: String? = null,
        category: String = "General",
        priority: DownloadPriority = DownloadPriority.NORMAL,
        speedLimitKbps: Long = 0,
        userAgent: String? = null,
        referer: String? = null,
        startNow: Boolean = true
    ): AddDownloadResult {
        val result = addDownloadUseCase(
            url = url,
            fileName = fileName,
            threadCount = threadCount,
            resolution = resolution,
            checksum = checksum,
            category = category,
            priority = priority,
            speedLimitKbps = speedLimitKbps,
            userAgent = userAgent,
            referer = referer,
            startNow = startNow
        )
        if (result == AddDownloadResult.CONFLICT) {
            Toast.makeText(
                DownloadApplication.instance,
                DownloadApplication.instance.getString(com.download.manager.padm.R.string.file_already_exists),
                Toast.LENGTH_SHORT
            ).show()
        }
        return result
    }

    /** Live duplicate detection for the add-download sheet. */
    suspend fun isFileNameTaken(fileName: String): Boolean =
        addDownloadUseCase.isFileNameTaken(fileName)

    /** Whether the options dialog should offer "Resume existing". */
    suspend fun hasResumableDownload(fileName: String): Boolean =
        addDownloadUseCase.hasResumableDownload(fileName)

    fun pauseDownload(id: Long) {
        pauseDownloadUseCase(id)
    }

    /** Reads the user's "auto start" preference for bulk imports. */
    suspend fun isAutoStartEnabled(): Boolean =
        DownloadApplication.instance.settingsRepository.autoStartFlow.first()

    fun resumeDownload(id: Long) {
        resumeDownloadUseCase(id)
    }

    fun openFile(context: Context, download: Download) {
        DownloadActions.openFile(context, download)
    }

    private fun getFile(download: Download): File? {
        val path = if (download.filePath.startsWith("file://")) {
            download.filePath.substring(7)
        } else if (download.filePath.startsWith("content://")) {
            // Need to handle content URI properly if it's not a direct file path
            return null 
        } else {
            download.filePath
        }
        return File(path)
    }

    fun installFile(context: Context, download: Download) {
        DownloadActions.install(context, download)
    }

    fun shareFile(context: Context, download: Download) {
        DownloadActions.shareFile(context, download)
    }

    fun openFolder(context: Context, download: Download) {
        DownloadActions.openFolder(context, download)
    }

    fun redownload(download: Download) {
        viewModelScope.launch {
            addDownload(
                url = download.url,
                fileName = download.fileName,
                threadCount = download.threadCount,
                resolution = ConflictResolution.REPLACE,
                checksum = download.checksum,
                category = download.category,
                priority = download.priority,
                speedLimitKbps = download.speedLimitBytesPerSec / 1024L,
                userAgent = download.userAgent,
                referer = download.referer,
                startNow = true
            )
        }
    }

    fun removeDownload(download: Download, deleteFile: Boolean) {
        viewModelScope.launch {
            DownloadApplication.instance.repository.deleteDownload(download)
            if (deleteFile) {
                FileUtils.deleteDownloadFiles(DownloadApplication.instance, download)
            }
        }
    }

    fun renameDownload(download: Download, newName: String) {
        viewModelScope.launch {
            val trimmed = newName.trim()
            if (trimmed.isEmpty()) return@launch

            if (download.filePath.startsWith("content://")) {
                val uri = Uri.parse(download.filePath)
                val renamed = runCatching {
                    android.provider.DocumentsContract.renameDocument(
                        DownloadApplication.instance.contentResolver,
                        uri,
                        trimmed
                    )
                }.getOrNull()
                val updated = download.copy(
                    fileName = trimmed,
                    filePath = (renamed ?: uri).toString()
                )
                DownloadApplication.instance.repository.updateDownload(updated)
                return@launch
            }

            val file = getFile(download)
            if (file != null && file.exists()) {
                val newFile = File(file.parent, trimmed)
                if (file.renameTo(newFile)) {
                    val updatedDownload = download.copy(fileName = trimmed, filePath = newFile.absolutePath)
                    DownloadApplication.instance.repository.updateDownload(updatedDownload)
                }
            } else {
                val updatedDownload = download.copy(fileName = trimmed)
                DownloadApplication.instance.repository.updateDownload(updatedDownload)
            }
        }
    }

    fun moveDownloadToCategory(context: Context, download: Download) {
        viewModelScope.launch {
            if (download.status == DownloadStatus.COMPLETED) {
                val newUri = FileUtils.moveCompletedDownloadToCategory(context, download)
                if (newUri != null) {
                    val category = FileUtils.getCategory(download.mimeType, download.fileName).name
                    val updatedDownload = download.copy(
                        filePath = newUri.toString(),
                        category = category
                    )
                    DownloadApplication.instance.repository.updateDownload(updatedDownload)
                    Toast.makeText(context, R.string.moved_to_category, Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, R.string.failed_to_move_file, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }
}
