package com.download.manager.padm.domain.model

data class Download(
    val id: Long = 0,
    val url: String,
    val fileName: String,
    val filePath: String,
    val totalBytes: Long,
    val downloadedBytes: Long,
    val mimeType: String?,
    val status: DownloadStatus,
    val createdAt: Long,
    val updatedAt: Long,
    val currentSpeed: Long, // Bytes per second
    val averageSpeed: Long, // Bytes per second
    val eta: Long, // Seconds
    val threadCount: Int,
    val supportsRange: Boolean,
    val errorMessage: String?,
    val checksum: String? = null,
    val category: String = "General",
    val priority: DownloadPriority = DownloadPriority.NORMAL,
    // 0 = unlimited. Stored in bytes per second.
    val speedLimitBytesPerSec: Long = 0,
    val userAgent: String? = null,
    val referer: String? = null
)
