package com.download.manager.padm.data.local.dao

import androidx.room.*
import com.download.manager.padm.data.local.entity.DownloadChunkEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadChunkDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(chunk: DownloadChunkEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(chunks: List<DownloadChunkEntity>): List<Long>

    @Update
    suspend fun update(chunk: DownloadChunkEntity)

    @Query("SELECT * FROM download_chunks WHERE downloadId = :downloadId ORDER BY chunkIndex ASC")
    suspend fun getChunksForDownload(downloadId: Long): List<DownloadChunkEntity>

    @Query("SELECT * FROM download_chunks WHERE downloadId = :downloadId ORDER BY chunkIndex ASC")
    fun getChunksForDownloadFlow(downloadId: Long): Flow<List<DownloadChunkEntity>>

    @Query("DELETE FROM download_chunks WHERE downloadId = :downloadId")
    suspend fun deleteChunksForDownload(downloadId: Long)
}
