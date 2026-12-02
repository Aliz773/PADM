package com.download.manager.padm.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.download.manager.padm.data.local.entity.SpeedSampleEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SpeedSampleDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(sample: SpeedSampleEntity): Long

    @Query("SELECT * FROM speed_samples WHERE downloadId = :downloadId ORDER BY timestamp ASC")
    fun getSamplesForDownloadFlow(downloadId: Long): Flow<List<SpeedSampleEntity>>

    @Query("DELETE FROM speed_samples WHERE downloadId = :downloadId")
    suspend fun deleteSamplesForDownload(downloadId: Long)

    @Query("DELETE FROM speed_samples WHERE timestamp < :threshold")
    suspend fun deleteOldSamples(threshold: Long)
}
