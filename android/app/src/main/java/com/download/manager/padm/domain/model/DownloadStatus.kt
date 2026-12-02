package com.download.manager.padm.domain.model

enum class DownloadStatus {
    PENDING,
    DOWNLOADING,
    PAUSED,
    COMPLETED,
    FAILED,
    QUEUED,
    CANCELED
}
