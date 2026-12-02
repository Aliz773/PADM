package com.download.manager.padm.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "browser_tabs")
data class BrowserTabEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val url: String,
    val title: String,
    val lastAccessed: Long = System.currentTimeMillis(),
    val isSelected: Boolean = false,
    val isIncognito: Boolean = false,
    val isDesktopMode: Boolean = false
)
