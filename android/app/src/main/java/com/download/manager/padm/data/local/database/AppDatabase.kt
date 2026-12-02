package com.download.manager.padm.data.local.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.download.manager.padm.data.local.dao.*
import com.download.manager.padm.data.local.entity.*

@Database(
    entities = [
        DownloadEntity::class,
        DownloadChunkEntity::class,
        SpeedSampleEntity::class,
        BrowserTabEntity::class,
        BrowserHistoryEntity::class,
        BookmarkEntity::class
    ],
    version = 6,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun downloadDao(): DownloadDao
    abstract fun downloadChunkDao(): DownloadChunkDao
    abstract fun speedSampleDao(): SpeedSampleDao
    abstract fun browserTabDao(): BrowserTabDao
    abstract fun browserHistoryDao(): BrowserHistoryDao
    abstract fun bookmarkDao(): BookmarkDao

    companion object {
        const val DATABASE_NAME = "padm_database"

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE downloads ADD COLUMN speedLimitBytesPerSec INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE downloads ADD COLUMN userAgent TEXT")
                db.execSQL("ALTER TABLE downloads ADD COLUMN referer TEXT")
            }
        }
    }
}
