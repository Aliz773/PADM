package com.download.manager.padm.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.download.manager.padm.domain.model.DownloadChunk
import com.download.manager.padm.domain.model.DownloadStatus

@Entity(
    tableName = "download_chunks",
    foreignKeys = [
        ForeignKey(
            entity = DownloadEntity::class,
            parentColumns = ["id"],
            childColumns = ["downloadId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("downloadId")]
)
data class DownloadChunkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val downloadId: Long,
    val chunkIndex: Int,
    val startByte: Long,
    val endByte: Long,
    val downloadedBytes: Long,
    val status: DownloadStatus,
    val retryCount: Int
) {
    fun toDomain(): DownloadChunk = DownloadChunk(
        id = id,
        downloadId = downloadId,
        chunkIndex = chunkIndex,
        startByte = startByte,
        endByte = endByte,
        downloadedBytes = downloadedBytes,
        status = status,
        retryCount = retryCount
    )

    companion object {
        fun fromDomain(chunk: DownloadChunk): DownloadChunkEntity = DownloadChunkEntity(
            id = chunk.id,
            downloadId = chunk.downloadId,
            chunkIndex = chunk.chunkIndex,
            startByte = chunk.startByte,
            endByte = chunk.endByte,
            downloadedBytes = chunk.downloadedBytes,
            status = chunk.status,
            retryCount = chunk.retryCount
        )
    }
}
