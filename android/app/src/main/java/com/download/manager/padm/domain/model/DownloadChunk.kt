package com.download.manager.padm.domain.model

data class DownloadChunk(
    val id: Long = 0,
    val downloadId: Long,
    val chunkIndex: Int,
    val startByte: Long,
    val endByte: Long,
    val downloadedBytes: Long,
    val status: DownloadStatus,
    val retryCount: Int
)
