package com.download.manager.padm.domain.model

data class SpeedSample(
    val id: Long = 0,
    val downloadId: Long,
    val timestamp: Long,
    val bytesPerSecond: Long
)
