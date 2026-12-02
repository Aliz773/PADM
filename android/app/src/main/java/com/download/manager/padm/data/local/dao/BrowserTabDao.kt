package com.download.manager.padm.data.local.dao

import androidx.room.*
import com.download.manager.padm.data.local.entity.BrowserTabEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BrowserTabDao {
    /** Most recently used first, which is what the tab switcher shows. */
    @Query("SELECT * FROM browser_tabs ORDER BY lastAccessed DESC")
    fun getAllTabs(): Flow<List<BrowserTabEntity>>

    @Query("SELECT * FROM browser_tabs WHERE id = :tabId LIMIT 1")
    suspend fun getTabById(tabId: Int): BrowserTabEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTab(tab: BrowserTabEntity): Long

    @Update
    suspend fun updateTab(tab: BrowserTabEntity)

    @Delete
    suspend fun deleteTab(tab: BrowserTabEntity)

    @Query("DELETE FROM browser_tabs")
    suspend fun deleteAllTabs()

    @Query("UPDATE browser_tabs SET isSelected = 0")
    suspend fun deselectAll()

    @Query("UPDATE browser_tabs SET isSelected = :isSelected, lastAccessed = :lastAccessed WHERE id = :tabId")
    suspend fun setSelected(tabId: Int, isSelected: Boolean, lastAccessed: Long)

    @Transaction
    suspend fun selectTab(tabId: Int) {
        deselectAll()
        setSelected(tabId, true, System.currentTimeMillis())
    }
}
