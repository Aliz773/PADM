package com.download.manager.padm.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.download.manager.padm.DownloadApplication
import com.download.manager.padm.data.local.dao.DownloadChunkDao
import com.download.manager.padm.data.local.dao.DownloadDao
import com.download.manager.padm.data.local.dao.SpeedSampleDao
import com.download.manager.padm.data.local.entity.DownloadChunkEntity
import com.download.manager.padm.data.local.entity.DownloadEntity
import com.download.manager.padm.data.local.entity.SpeedSampleEntity
import com.download.manager.padm.domain.usecase.AddDownloadUseCase
import com.download.manager.padm.domain.usecase.ConflictResolution
import com.download.manager.padm.domain.usecase.PauseDownloadUseCase
import com.download.manager.padm.domain.usecase.ResumeDownloadUseCase
import com.download.manager.padm.download.engine.DownloadActions
import com.download.manager.padm.download.engine.FileUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class DownloadDetailViewModel(
    private val downloadId: Long,
    private val downloadDao: DownloadDao,
    private val chunkDao: DownloadChunkDao,
    private val speedSampleDao: SpeedSampleDao,
    private val pauseDownloadUseCase: PauseDownloadUseCase,
    private val resumeDownloadUseCase: ResumeDownloadUseCase
) : ViewModel() {

    val download: StateFlow<DownloadEntity?> = flow {
        while (true) {
            emit(downloadDao.getById(downloadId))
            delay(250)
        }
    }.stateIn(viewModelScope, SharingStarted.Lazily, null)

    val chunks: StateFlow<List<DownloadChunkEntity>> = flow {
        while (true) {
            emit(chunkDao.getChunksForDownload(downloadId))
            delay(250)
        }
    }.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val speedSamples: StateFlow<List<SpeedSampleEntity>> = speedSampleDao.getSamplesForDownloadFlow(downloadId)
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    fun pause() {
        pauseDownloadUseCase(downloadId)
    }

    fun resume() {
        resumeDownloadUseCase(downloadId)
    }

    fun cancel() {
        viewModelScope.launch {
            val entity = downloadDao.getById(downloadId)
            DownloadApplication.instance.downloadEngine.cancelDownload(downloadId)
            if (entity != null) {
                FileUtils.deleteDownloadFiles(DownloadApplication.instance, entity.toDomain())
            }
            downloadDao.deleteById(downloadId)
            chunkDao.deleteChunksForDownload(downloadId)
            speedSampleDao.deleteSamplesForDownload(downloadId)
        }
    }

    fun openFile(context: Context) {
        val currentDownload = download.value ?: return
        DownloadActions.openFile(context, currentDownload.toDomain())
    }

    fun shareFile(context: Context) {
        val currentDownload = download.value ?: return
        DownloadActions.shareFile(context, currentDownload.toDomain())
    }

    fun openFolder(context: Context) {
        val currentDownload = download.value ?: return
        DownloadActions.openFolder(context, currentDownload.toDomain())
    }

    fun installFile(context: Context) {
        val currentDownload = download.value ?: return
        DownloadActions.install(context, currentDownload.toDomain())
    }

    /** Starts a fresh copy without touching the existing (possibly missing) entry. */
    fun redownload() {
        val currentDownload = download.value ?: return
        viewModelScope.launch {
            val app = DownloadApplication.instance
            AddDownloadUseCase(app.repository, app.downloadEngine, app)(
                url = currentDownload.url,
                fileName = currentDownload.fileName,
                threadCount = currentDownload.threadCount,
                resolution = ConflictResolution.RENAME,
                checksum = currentDownload.checksum,
                category = currentDownload.category,
                speedLimitKbps = currentDownload.speedLimitBytesPerSec / 1024L,
                userAgent = currentDownload.userAgent,
                referer = currentDownload.referer,
                startNow = true
            )
        }
    }
}
