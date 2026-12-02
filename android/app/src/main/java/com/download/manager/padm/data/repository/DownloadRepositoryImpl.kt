package com.download.manager.padm.data.repository

import com.download.manager.padm.data.local.dao.DownloadChunkDao
import com.download.manager.padm.data.local.dao.DownloadDao
import com.download.manager.padm.data.local.dao.SpeedSampleDao
import com.download.manager.padm.data.local.entity.DownloadChunkEntity
import com.download.manager.padm.data.local.entity.DownloadEntity
import com.download.manager.padm.data.local.entity.SpeedSampleEntity
import com.download.manager.padm.domain.model.Download
import com.download.manager.padm.domain.model.DownloadChunk
import com.download.manager.padm.domain.model.DownloadPriority
import com.download.manager.padm.domain.model.DownloadStatus
import com.download.manager.padm.domain.model.SpeedSample
import com.download.manager.padm.domain.repository.DownloadRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class DownloadRepositoryImpl(
    private val downloadDao: DownloadDao,
    private val chunkDao: DownloadChunkDao,
    private val speedSampleDao: SpeedSampleDao
) : DownloadRepository {

    override fun getAllDownloads(): Flow<List<Download>> {
        return downloadDao.getAllFlow().map { entities ->
            entities.map { it.toDomain() }
        }
    }

    override suspend fun getDownloadById(id: Long): Download? {
        return downloadDao.getById(id)?.toDomain()
    }

    override suspend fun insertDownload(download: Download): Long {
        return downloadDao.insert(DownloadEntity.fromDomain(download))
    }

    override suspend fun updateDownload(download: Download) {
        downloadDao.update(DownloadEntity.fromDomain(download))
    }

    override suspend fun deleteDownload(download: Download) {
        downloadDao.delete(DownloadEntity.fromDomain(download))
    }

    override fun getByCategoryFlow(category: String): Flow<List<Download>> {
        return downloadDao.getByCategoryFlow(category).map { entities ->
            entities.map { it.toDomain() }
        }
    }

    override fun getCountByCategoryFlow(category: String): Flow<Int> {
        return downloadDao.getCountByCategoryFlow(category)
    }

    override fun getTotalDownloadedBytesFlow(): Flow<Long?> {
        return downloadDao.getTotalDownloadedBytesFlow()
    }

    override fun getCompletedCountFlow(): Flow<Int> {
        return downloadDao.getCompletedCountFlow()
    }

    override fun getByStatusesFlow(statuses: List<DownloadStatus>): Flow<List<Download>> {
        return downloadDao.getByStatusesFlow(statuses.map { it.name }).map { entities ->
            entities.map { it.toDomain() }
        }
    }

    override suspend fun updatePriority(id: Long, priority: DownloadPriority) {
        downloadDao.updatePriority(id, priority.name)
    }

    override suspend fun updateCategory(id: Long, category: String) {
        downloadDao.updateCategory(id, category)
    }

    override suspend fun updateTotalBytes(id: Long, totalBytes: Long) {
        downloadDao.updateTotalBytes(id, totalBytes)
    }

    override fun getChunksForDownload(downloadId: Long): Flow<List<DownloadChunk>> {
        return chunkDao.getChunksForDownloadFlow(downloadId).map { entities ->
            entities.map { it.toDomain() }
        }
    }

    override suspend fun getChunksForDownloadSync(downloadId: Long): List<DownloadChunk> {
        return chunkDao.getChunksForDownload(downloadId).map { it.toDomain() }
    }

    override suspend fun insertChunks(chunks: List<DownloadChunk>): List<Long> {
        return chunkDao.insertAll(chunks.map { DownloadChunkEntity.fromDomain(it) })
    }

    override suspend fun updateChunk(chunk: DownloadChunk) {
        chunkDao.update(DownloadChunkEntity.fromDomain(chunk))
    }

    override fun getSpeedSamples(downloadId: Long): Flow<List<SpeedSample>> {
        return speedSampleDao.getSamplesForDownloadFlow(downloadId).map { entities ->
            entities.map { it.toDomain() }
        }
    }

    override suspend fun insertSpeedSample(sample: SpeedSample) {
        speedSampleDao.insert(SpeedSampleEntity.fromDomain(sample))
    }

    override suspend fun deleteOldSpeedSamples(threshold: Long) {
        speedSampleDao.deleteOldSamples(threshold)
    }
}
