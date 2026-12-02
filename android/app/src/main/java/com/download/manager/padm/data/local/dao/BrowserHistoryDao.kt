package com.download.manager.padm.data.local.dao

import androidx.room.*
import com.download.manager.padm.data.local.entity.BrowserHistoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BrowserHistoryDao {
    @Query("SELECT * FROM browser_history ORDER BY timestamp DESC")
    fun getAllHistory(): Flow<List<BrowserHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistory(history: BrowserHistoryEntity)

    @Query("DELETE FROM browser_history WHERE id = :id")
    suspend fun deleteHistory(id: Long)

    @Query("DELETE FROM browser_history")
    suspend fun clearHistory()
    
    @Query("SELECT * FROM browser_history WHERE url = :url LIMIT 1")
    suspend fun getHistoryByUrl(url: String): BrowserHistoryEntity?
}
