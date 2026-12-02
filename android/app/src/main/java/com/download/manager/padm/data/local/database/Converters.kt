package com.download.manager.padm.data.local.database

import androidx.room.TypeConverter
import com.download.manager.padm.domain.model.DownloadStatus

class Converters {
    @TypeConverter
    fun fromStatus(status: DownloadStatus): String {
        return status.name
    }

    @TypeConverter
    fun toStatus(status: String): DownloadStatus {
        return DownloadStatus.valueOf(status)
    }
}
