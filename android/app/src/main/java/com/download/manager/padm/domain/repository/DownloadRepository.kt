package com.download.manager.padm.domain.repository

import com.download.manager.padm.domain.model.Download
import com.download.manager.padm.domain.model.DownloadChunk
import com.download.manager.padm.domain.model.DownloadPriority
import com.download.manager.padm.domain.model.DownloadStatus
import com.download.manager.padm.domain.model.SpeedSample
import kotlinx.coroutines.flow.Flow

interface DownloadRepository {
    fun getAllDownloads(): Flow<List<Download>>
    suspend fun getDownloadById(id: Long): Download?
    suspend fun insertDownload(download: Download): Long
    suspend fun updateDownload(download: Download)
    suspend fun deleteDownload(download: Download)

    fun getByCategoryFlow(category: String): Flow<List<Download>>
    fun getCountByCategoryFlow(category: String): Flow<Int>
    fun getTotalDownloadedBytesFlow(): Flow<Long?>
    fun getCompletedCountFlow(): Flow<Int>
    fun getByStatusesFlow(statuses: List<DownloadStatus>): Flow<List<Download>>
    suspend fun updatePriority(id: Long, priority: DownloadPriority)
    suspend fun updateCategory(id: Long, category: String)
    suspend fun updateTotalBytes(id: Long, totalBytes: Long)

    fun getChunksForDownload(downloadId: Long): Flow<List<DownloadChunk>>
    suspend fun getChunksForDownloadSync(downloadId: Long): List<DownloadChunk>
    suspend fun insertChunks(chunks: List<DownloadChunk>): List<Long>
    suspend fun updateChunk(chunk: DownloadChunk)

    fun getSpeedSamples(downloadId: Long): Flow<List<SpeedSample>>
    suspend fun insertSpeedSample(sample: SpeedSample)
    suspend fun deleteOldSpeedSamples(threshold: Long)
}
