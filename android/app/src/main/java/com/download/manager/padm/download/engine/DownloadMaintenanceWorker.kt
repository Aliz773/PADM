package com.download.manager.padm.download.engine

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.download.manager.padm.DownloadApplication

class DownloadMaintenanceWorker(
    context: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            val repository = DownloadApplication.instance.repository
            // Delete speed samples older than 1 hour
            val threshold = System.currentTimeMillis() - 3600000L
            repository.deleteOldSpeedSamples(threshold)
            Result.success()
        } catch (e: Exception) {
            Result.retry()
        }
    }
}
