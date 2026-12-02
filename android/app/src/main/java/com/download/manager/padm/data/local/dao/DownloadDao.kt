package com.download.manager.padm.data.local.dao

import androidx.room.*
import com.download.manager.padm.data.local.entity.DownloadEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DownloadDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(download: DownloadEntity): Long

    @Update
    suspend fun update(download: DownloadEntity)

    @Delete
    suspend fun delete(download: DownloadEntity)

    @Query("SELECT * FROM downloads WHERE id = :id")
    suspend fun getById(id: Long): DownloadEntity?

    @Query("SELECT * FROM downloads ORDER BY createdAt DESC")
    fun getAllFlow(): Flow<List<DownloadEntity>>

    @Query("SELECT * FROM downloads WHERE status = :status")
    fun getByStatusFlow(status: String): Flow<List<DownloadEntity>>

    @Query("DELETE FROM downloads WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT * FROM downloads WHERE category = :category ORDER BY createdAt DESC")
    fun getByCategoryFlow(category: String): Flow<List<DownloadEntity>>

    @Query("SELECT COUNT(*) FROM downloads WHERE category = :category")
    fun getCountByCategoryFlow(category: String): Flow<Int>

    @Query("SELECT SUM(downloadedBytes) FROM downloads")
    fun getTotalDownloadedBytesFlow(): Flow<Long?>

    @Query("SELECT COUNT(*) FROM downloads WHERE status = 'COMPLETED'")
    fun getCompletedCountFlow(): Flow<Int>

    @Query("SELECT * FROM downloads WHERE status IN (:statuses) ORDER BY createdAt DESC")
    fun getByStatusesFlow(statuses: List<String>): Flow<List<DownloadEntity>>

    @Query("UPDATE downloads SET priority = :priority WHERE id = :id")
    suspend fun updatePriority(id: Long, priority: String)

    @Query("UPDATE downloads SET category = :category WHERE id = :id")
    suspend fun updateCategory(id: Long, category: String)

    @Query("UPDATE downloads SET totalBytes = :totalBytes WHERE id = :id")
    suspend fun updateTotalBytes(id: Long, totalBytes: Long)
}
