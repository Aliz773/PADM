package com.download.manager.padm.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.download.manager.padm.domain.model.SpeedSample

@Entity(
    tableName = "speed_samples",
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
data class SpeedSampleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val downloadId: Long,
    val timestamp: Long,
    val bytesPerSecond: Long
) {
    fun toDomain(): SpeedSample = SpeedSample(
        id = id,
        downloadId = downloadId,
        timestamp = timestamp,
        bytesPerSecond = bytesPerSecond
    )

    companion object {
        fun fromDomain(sample: SpeedSample): SpeedSampleEntity = SpeedSampleEntity(
            id = sample.id,
            downloadId = sample.downloadId,
            timestamp = sample.timestamp,
            bytesPerSecond = sample.bytesPerSecond
        )
    }
}
