package com.download.manager.padm.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.download.manager.padm.domain.model.Download
import com.download.manager.padm.domain.model.DownloadPriority
import com.download.manager.padm.domain.model.DownloadStatus

@Entity(tableName = "downloads")
data class DownloadEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val url: String,
    val fileName: String,
    val filePath: String,
    val totalBytes: Long,
    val downloadedBytes: Long,
    val mimeType: String?,
    val status: DownloadStatus,
    val createdAt: Long,
    val updatedAt: Long,
    val currentSpeed: Long,
    val averageSpeed: Long,
    val eta: Long,
    val threadCount: Int,
    val supportsRange: Boolean,
    val errorMessage: String?,
    val checksum: String? = null,
    val category: String,
    val priority: String,
    val speedLimitBytesPerSec: Long = 0,
    val userAgent: String? = null,
    val referer: String? = null
) {
    fun toDomain(): Download = Download(
        id = id,
        url = url,
        fileName = fileName,
        filePath = filePath,
        totalBytes = totalBytes,
        downloadedBytes = downloadedBytes,
        mimeType = mimeType,
        status = status,
        createdAt = createdAt,
        updatedAt = updatedAt,
        currentSpeed = currentSpeed,
        averageSpeed = averageSpeed,
        eta = eta,
        threadCount = threadCount,
        supportsRange = supportsRange,
        errorMessage = errorMessage,
        checksum = checksum,
        category = category,
        priority = try { DownloadPriority.valueOf(priority) } catch (e: Exception) { DownloadPriority.NORMAL },
        speedLimitBytesPerSec = speedLimitBytesPerSec,
        userAgent = userAgent,
        referer = referer
    )

    companion object {
        fun fromDomain(download: Download): DownloadEntity = DownloadEntity(
            id = download.id,
            url = download.url,
            fileName = download.fileName,
            filePath = download.filePath,
            totalBytes = download.totalBytes,
            downloadedBytes = download.downloadedBytes,
            mimeType = download.mimeType,
            status = download.status,
            createdAt = download.createdAt,
            updatedAt = download.updatedAt,
            currentSpeed = download.currentSpeed,
            averageSpeed = download.averageSpeed,
            eta = download.eta,
            threadCount = download.threadCount,
            supportsRange = download.supportsRange,
            errorMessage = download.errorMessage,
            checksum = download.checksum,
            category = download.category,
            priority = download.priority.name,
            speedLimitBytesPerSec = download.speedLimitBytesPerSec,
            userAgent = download.userAgent,
            referer = download.referer
        )
    }
}
