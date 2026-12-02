package com.download.manager.padm

import android.app.Application
import androidx.room.Room
import com.download.manager.padm.data.local.database.AppDatabase
import com.download.manager.padm.data.remote.NetworkModule
import com.download.manager.padm.data.repository.DownloadRepositoryImpl
import com.download.manager.padm.data.repository.SettingsRepository
import com.download.manager.padm.download.engine.DownloadEngine
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.download.manager.padm.download.engine.DownloadMaintenanceWorker
import com.download.manager.padm.presentation.browser.AdBlocker
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class DownloadApplication : Application() {

    lateinit var database: AppDatabase
    lateinit var repository: DownloadRepositoryImpl
    lateinit var settingsRepository: SettingsRepository
    lateinit var downloadEngine: DownloadEngine

    override fun onCreate() {
        super.onCreate()
        instance = this

        database = Room.databaseBuilder(
            this,
            AppDatabase::class.java,
            AppDatabase.DATABASE_NAME
        )
            .addMigrations(AppDatabase.MIGRATION_5_6)
            .fallbackToDestructiveMigration(true)
            .build()

        repository = DownloadRepositoryImpl(
            database.downloadDao(),
            database.downloadChunkDao(),
            database.speedSampleDao()
        )

        settingsRepository = SettingsRepository(this)
        
        NetworkModule.observeSettings(settingsRepository, CoroutineScope(Dispatchers.IO + SupervisorJob()))

        downloadEngine = DownloadEngine(repository)

        // Load the EasyList ad-server hosts in the background so the browser
        // has a full blocklist by the time the user opens it.
        AdBlocker.preload(this)

        schedulePeriodicMaintenance()
    }

    private fun schedulePeriodicMaintenance() {
        val maintenanceRequest = PeriodicWorkRequestBuilder<DownloadMaintenanceWorker>(
            1, TimeUnit.HOURS
        ).setConstraints(
            Constraints.Builder()
                .setRequiresBatteryNotLow(true)
                .build()
        ).build()

        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "DownloadMaintenanceWork",
            ExistingPeriodicWorkPolicy.KEEP,
            maintenanceRequest
        )
    }

    companion object {
        lateinit var instance: DownloadApplication
            private set
    }
}
