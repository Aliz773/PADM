package com.download.manager.padm.download.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.text.format.DateUtils
import androidx.core.app.NotificationCompat
import com.download.manager.padm.DownloadApplication
import com.download.manager.padm.MainActivity
import com.download.manager.padm.R as AppR
import com.download.manager.padm.domain.model.Download
import com.download.manager.padm.domain.model.DownloadStatus
import com.download.manager.padm.download.engine.FileUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

/**
 * Keeps the foreground-service notification, per-download progress cards and
 * the completion/error cards in sync with the Room database.
 *
 * Notification layout:
 *  - one ongoing summary (also the foreground notification)
 *  - one silent progress card per active download, with pause/cancel actions
 *  - one result card per finished download (open/install or retry)
 */
class DownloadForegroundService : Service() {

    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob())
    private var observationJob: Job? = null
    private lateinit var notificationManager: NotificationManager
    private val knownStatuses = ConcurrentHashMap<Long, DownloadStatus>()
    private val lastProgressKeys = ConcurrentHashMap<Long, String>()
    private val lastProgressPostedAt = ConcurrentHashMap<Long, Long>()
    private var lastActiveIds: Set<Long> = emptySet()
    private var seeded = false
    private var lastSummaryKey = ""
    private var lastSummaryPostedAt = 0L

    companion object {
        private const val CHANNEL_PROGRESS = "padm_downloads_progress"
        private const val CHANNEL_COMPLETE = "padm_downloads_complete"
        private const val CHANNEL_ERRORS = "padm_downloads_errors"
        private const val LEGACY_CHANNEL = "downloads_channel"

        private const val FOREGROUND_ID = 1000
        private const val GROUP_ACTIVE = "padm.active.downloads"
        private const val GROUP_RESULTS = "padm.download.results"

        const val ACTION_PAUSE = "com.download.manager.padm.ACTION_PAUSE"
        const val ACTION_RESUME = "com.download.manager.padm.ACTION_RESUME"
        const val ACTION_CANCEL = "com.download.manager.padm.ACTION_CANCEL"
        const val ACTION_OPEN = "com.download.manager.padm.ACTION_OPEN"
        const val ACTION_INSTALL = "com.download.manager.padm.ACTION_INSTALL"
        const val ACTION_RETRY = "com.download.manager.padm.ACTION_RETRY"
        const val EXTRA_DOWNLOAD_ID = "extra_download_id"

        fun start(context: Context) {
            try {
                val intent = Intent(context, DownloadForegroundService::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (e: Exception) {
                // e.g. ForegroundServiceStartNotAllowedException when the app is in
                // the background on Android 12+. The queue scheduler retries later.
                android.util.Log.w("DownloadService", "Could not start foreground service", e)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        notificationManager = getSystemService(NotificationManager::class.java)
        createNotificationChannels()
        startForeground(FOREGROUND_ID, buildSummaryNotification(emptyList(), preparing = true))
        observeDownloads()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return

        val progress = NotificationChannel(
            CHANNEL_PROGRESS,
            getString(AppR.string.notification_channel_progress),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(AppR.string.notification_channel_progress_desc)
            setShowBadge(false)
            enableVibration(false)
            setSound(null, null)
        }

        val complete = NotificationChannel(
            CHANNEL_COMPLETE,
            getString(AppR.string.notification_channel_complete),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = getString(AppR.string.notification_channel_complete_desc)
            setShowBadge(true)
        }

        val errors = NotificationChannel(
            CHANNEL_ERRORS,
            getString(AppR.string.notification_channel_errors),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = getString(AppR.string.notification_channel_errors_desc)
            setShowBadge(true)
        }

        notificationManager.createNotificationChannels(listOf(progress, complete, errors))
        // Remove the channel created by the old implementation so users do not
        // see two download channels in system settings.
        notificationManager.deleteNotificationChannel(LEGACY_CHANNEL)
    }

    private fun observeDownloads() {
        observationJob = serviceScope.launch {
            val repository = (application as DownloadApplication).repository
            repository.getAllDownloads().collectLatest { downloads ->
                val active = downloads.filter { it.status.isActive() }
                handleStatusChanges(downloads, active)
                updateActiveNotifications(active)

                if (active.isEmpty()) {
                    // Give the engine a moment to move the next queued item to
                    // DOWNLOADING; collectLatest cancels this block on any DB change.
                    delay(4000)
                    val latest = repository.getAllDownloads().first()
                    if (latest.none { it.status.isActive() }) {
                        lastActiveIds.forEach { notificationManager.cancel(progressId(it)) }
                        lastActiveIds = emptySet()
                        stopForegroundCompat()
                        stopSelf()
                    }
                }
            }
        }
    }

    private fun handleStatusChanges(downloads: List<Download>, active: List<Download>) {
        if (!seeded) {
            downloads.forEach { knownStatuses[it.id] = it.status }
            seeded = true
            active.forEach { notificationManager.cancel(resultId(it.id)) }
            // Remove progress cards left behind by a previous process for
            // downloads that are no longer running.
            downloads.filter { !it.status.isActive() }.forEach {
                notificationManager.cancel(progressId(it.id))
            }
            // A download can fail or finish between the service start and the
            // first database emission. Surface only recent results so old
            // history does not spam notifications on every app start.
            val now = System.currentTimeMillis()
            downloads.forEach { download ->
                val recent = now - download.updatedAt in 0..30_000L
                when {
                    recent && download.status == DownloadStatus.COMPLETED -> notifyCompleted(download)
                    recent && download.status == DownloadStatus.FAILED -> notifyFailed(download)
                }
            }
            return
        }

        val presentIds = downloads.map { it.id }.toSet()
        knownStatuses.keys.filter { it !in presentIds }.forEach { id ->
            knownStatuses.remove(id)
            notificationManager.cancel(progressId(id))
            notificationManager.cancel(resultId(id))
        }

        downloads.forEach { download ->
            val previous = knownStatuses[download.id]
            if (previous != download.status) {
                when (download.status) {
                    DownloadStatus.COMPLETED -> {
                        notificationManager.cancel(progressId(download.id))
                        notifyCompleted(download)
                    }
                    DownloadStatus.FAILED -> {
                        notificationManager.cancel(progressId(download.id))
                        notifyFailed(download)
                    }
                    DownloadStatus.PAUSED -> {
                        notificationManager.cancel(progressId(download.id))
                        notifyPaused(download)
                    }
                    DownloadStatus.CANCELED -> {
                        notificationManager.cancel(progressId(download.id))
                        notificationManager.cancel(resultId(download.id))
                    }
                    else -> {
                        if (download.status.isActive()) {
                            notificationManager.cancel(resultId(download.id))
                        }
                    }
                }
                knownStatuses[download.id] = download.status
            }
        }
    }

    private fun updateActiveNotifications(active: List<Download>) {
        if (active.isEmpty()) return

        val now = SystemClock.elapsedRealtime()
        val activeIds = active.map { it.id }.toSet()
        (lastActiveIds - activeIds).forEach { notificationManager.cancel(progressId(it)) }
        lastActiveIds = activeIds
        lastProgressKeys.keys.retainAll(activeIds)
        lastProgressPostedAt.keys.retainAll(activeIds)

        active.forEach { download ->
            val percent = percentOf(download.downloadedBytes, download.totalBytes)
            val key = "${download.status}|$percent"
            val previousKey = lastProgressKeys[download.id]
            val previousAt = lastProgressPostedAt[download.id] ?: 0L
            // Room already throttles progress writes; this second gate keeps
            // us from rebuilding notification RemoteViews on every emission.
            if (previousKey != key || now - previousAt >= 1500L) {
                updateProgressNotification(download)
                lastProgressKeys[download.id] = key
                lastProgressPostedAt[download.id] = now
            }
        }

        val downloaded = active.sumOf { it.downloadedBytes }
        val total = active.sumOf { it.totalBytes }
        val summaryKey = "${active.size}|${percentOf(downloaded, total)}"
        if (summaryKey != lastSummaryKey || now - lastSummaryPostedAt >= 1200L) {
            notificationManager.notify(
                FOREGROUND_ID,
                buildSummaryNotification(active, preparing = false)
            )
            lastSummaryKey = summaryKey
            lastSummaryPostedAt = now
        }
    }

    private fun buildSummaryNotification(active: List<Download>, preparing: Boolean): Notification {
        val count = active.size
        val downloading = active.filter { it.status == DownloadStatus.DOWNLOADING }
        val totalSpeed = downloading.sumOf { it.currentSpeed }
        val totalBytes = active.sumOf { it.totalBytes }
        val downloadedBytes = active.sumOf { it.downloadedBytes }
        val progress = percentOf(downloadedBytes, totalBytes)
        val indeterminate = active.isNotEmpty() && active.all { it.totalBytes <= 0L }

        val title = if (preparing || count == 0) {
            getString(AppR.string.notification_preparing)
        } else {
            getString(AppR.string.notification_summary_title, count)
        }
        val text = if (preparing || count == 0) {
            getString(AppR.string.app_name)
        } else {
            getString(
                AppR.string.notification_summary_text,
                progress,
                FileUtils.formatSize(totalSpeed)
            )
        }

        val inboxStyle = NotificationCompat.InboxStyle()
        if (!preparing) {
            active.take(5).forEach { download ->
                inboxStyle.addLine(
                    "${download.fileName} • ${percentOf(download.downloadedBytes, download.totalBytes)}%"
                )
            }
            if (count > 5) inboxStyle.addLine("+${count - 5}")
        }

        val builder = NotificationCompat.Builder(this, CHANNEL_PROGRESS)
            .setSmallIcon(AppR.drawable.ic_notification_download)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(inboxStyle)
            .setProgress(100, progress, preparing || indeterminate)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setContentIntent(openDownloadsIntent())
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setGroup(GROUP_ACTIVE)
            .setGroupSummary(true)
            .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_SUMMARY)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)

        if (active.isNotEmpty()) {
            builder.setSubText(getString(AppR.string.app_name))
        }
        return builder.build()
    }

    private fun updateProgressNotification(download: Download) {
        val percent = percentOf(download.downloadedBytes, download.totalBytes)
        val text = when (download.status) {
            DownloadStatus.DOWNLOADING -> if (download.totalBytes > 0L) {
                getString(
                    AppR.string.notification_progress_text,
                    percent,
                    FileUtils.formatSize(download.currentSpeed),
                    etaText(download.eta)
                )
            } else {
                getString(
                    AppR.string.notification_progress_unknown,
                    FileUtils.formatSize(download.downloadedBytes),
                    FileUtils.formatSize(download.currentSpeed)
                )
            }
            DownloadStatus.QUEUED -> getString(AppR.string.notification_queued)
            DownloadStatus.PENDING -> getString(AppR.string.notification_pending)
            else -> getString(AppR.string.status_downloading)
        }

        val builder = NotificationCompat.Builder(this, CHANNEL_PROGRESS)
            .setSmallIcon(AppR.drawable.ic_notification_download)
            .setContentTitle(download.fileName)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setProgress(100, percent, download.totalBytes <= 0L)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setAutoCancel(false)
            .setSilent(true)
            .setShowWhen(false)
            .setContentIntent(openDownloadIntent(download.id))
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setGroup(GROUP_ACTIVE)
            .setGroupAlertBehavior(NotificationCompat.GROUP_ALERT_SUMMARY)
            .addAction(
                0,
                getString(AppR.string.action_pause),
                broadcast(download.id, ACTION_PAUSE, 1)
            )
            .addAction(
                0,
                getString(AppR.string.action_cancel),
                broadcast(download.id, ACTION_CANCEL, 2)
            )

        notificationManager.notify(progressId(download.id), builder.build())
    }

    private fun notifyCompleted(download: Download) {
        val isPackage = download.fileName.isPackageFile()
        val detailText = getString(
            AppR.string.notification_complete_text,
            download.fileName,
            FileUtils.formatSize(if (download.totalBytes > 0) download.totalBytes else download.downloadedBytes)
        )
        val openAction = if (isPackage) MainActivity.ACTION_INSTALL else MainActivity.ACTION_OPEN
        val openLabel = if (isPackage) {
            getString(AppR.string.notification_action_install)
        } else {
            getString(AppR.string.notification_action_open)
        }

        val notification = NotificationCompat.Builder(this, CHANNEL_COMPLETE)
            .setSmallIcon(AppR.drawable.ic_notification_download)
            .setContentTitle(getString(AppR.string.notification_download_complete))
            .setContentText(detailText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(detailText))
            .setAutoCancel(true)
            .setOngoing(false)
            .setOnlyAlertOnce(true)
            .setShowWhen(true)
            .setWhen(System.currentTimeMillis())
            .setContentIntent(openDownloadIntent(download.id))
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setGroup(GROUP_RESULTS)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .addAction(0, openLabel, activityAction(download.id, openAction, 3))
            .build()

        notificationManager.notify(resultId(download.id), notification)
    }

    private fun notifyFailed(download: Download) {
        val message = download.errorMessage.orEmpty().ifBlank { getString(AppR.string.status_failed) }
        val detailText = getString(AppR.string.notification_failed_text, download.fileName, message)

        val notification = NotificationCompat.Builder(this, CHANNEL_ERRORS)
            .setSmallIcon(AppR.drawable.ic_notification_download)
            .setContentTitle(getString(AppR.string.notification_download_failed))
            .setContentText(detailText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(detailText))
            .setAutoCancel(true)
            .setOngoing(false)
            .setOnlyAlertOnce(true)
            .setShowWhen(true)
            .setWhen(System.currentTimeMillis())
            .setContentIntent(openDownloadIntent(download.id))
            .setCategory(NotificationCompat.CATEGORY_ERROR)
            .setGroup(GROUP_RESULTS)
            .addAction(
                0,
                getString(AppR.string.notification_action_retry),
                broadcast(download.id, ACTION_RETRY, 4)
            )
            .build()

        notificationManager.notify(resultId(download.id), notification)
    }

    private fun notifyPaused(download: Download) {
        val percent = percentOf(download.downloadedBytes, download.totalBytes)
        val detailText = getString(AppR.string.notification_paused_text, download.fileName, percent)

        val notification = NotificationCompat.Builder(this, CHANNEL_PROGRESS)
            .setSmallIcon(AppR.drawable.ic_notification_download)
            .setContentTitle(download.fileName)
            .setContentText(detailText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(detailText))
            .setProgress(100, percent, download.totalBytes <= 0L)
            .setAutoCancel(true)
            .setOngoing(false)
            .setShowWhen(false)
            .setContentIntent(openDownloadIntent(download.id))
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setGroup(GROUP_RESULTS)
            .addAction(
                0,
                getString(AppR.string.action_resume),
                broadcast(download.id, ACTION_RESUME, 5)
            )
            .addAction(
                0,
                getString(AppR.string.action_cancel),
                broadcast(download.id, ACTION_CANCEL, 6)
            )
            .build()

        notificationManager.notify(resultId(download.id), notification)
    }

    private fun openDownloadsIntent(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(MainActivity.EXTRA_OPEN_DOWNLOADS, true)
        }
        return PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun openDownloadIntent(downloadId: Long): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(MainActivity.EXTRA_OPEN_DOWNLOAD_ID, downloadId)
        }
        return PendingIntent.getActivity(
            this,
            (downloadId % 100_000L).toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun broadcast(downloadId: Long, action: String, actionCode: Int): PendingIntent {
        val intent = Intent(this, NotificationReceiver::class.java).apply {
            this.action = action
            putExtra(EXTRA_DOWNLOAD_ID, downloadId)
        }
        val requestCode = ((downloadId % 100_000L).toInt() * 10) + actionCode
        return PendingIntent.getBroadcast(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /**
     * Result actions open the activity (not a broadcast receiver) so Android
     * allows launching the viewer/installer from the background.
     */
    private fun activityAction(downloadId: Long, action: String, actionCode: Int): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(MainActivity.EXTRA_OPEN_DOWNLOAD_ID, downloadId)
            putExtra(MainActivity.EXTRA_NOTIFICATION_ACTION, action)
        }
        val requestCode = ((downloadId % 100_000L).toInt() * 10) + actionCode
        return PendingIntent.getActivity(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun percentOf(downloaded: Long, total: Long): Int {
        if (total <= 0L) return 0
        return ((downloaded.coerceAtLeast(0L) * 100L) / total).toInt().coerceIn(0, 100)
    }

    private fun etaText(seconds: Long): String {
        if (seconds <= 0L) return getString(AppR.string.unknown)
        return DateUtils.formatElapsedTime(seconds)
    }

    private fun DownloadStatus.isActive(): Boolean = when (this) {
        DownloadStatus.DOWNLOADING,
        DownloadStatus.PENDING,
        DownloadStatus.QUEUED -> true
        else -> false
    }

    private fun String.isPackageFile(): Boolean {
        val lower = lowercase()
        return lower.endsWith(".apk") || lower.endsWith(".xapk") ||
            lower.endsWith(".apks") || lower.endsWith(".apkm") || lower.endsWith(".aab")
    }

    private fun progressId(id: Long): Int = 10_000 + (id % 80_000L).toInt()

    private fun resultId(id: Long): Int = 100_000 + (id % 80_000L).toInt()

    private fun stopForegroundCompat() {
        notificationManager.cancel(FOREGROUND_ID)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_NOT_STICKY
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        observationJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }
}
