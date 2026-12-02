package com.download.manager.padm.download.engine

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Environment
import android.util.Log
import com.download.manager.padm.DownloadApplication
import com.download.manager.padm.R
import com.download.manager.padm.data.remote.NetworkModule
import com.download.manager.padm.domain.model.Download
import com.download.manager.padm.domain.model.DownloadChunk
import com.download.manager.padm.domain.model.DownloadStatus
import com.download.manager.padm.domain.model.SpeedSample
import com.download.manager.padm.domain.repository.DownloadRepository
import com.download.manager.padm.download.service.DownloadForegroundService
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

class DownloadEngine(
    private val repository: DownloadRepository
) {
    private val client: OkHttpClient get() = NetworkModule.getClient()
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    private val activeJobs = ConcurrentHashMap<Long, Job>()
    private val speedTrackers = ConcurrentHashMap<Long, SpeedTracker>()
    private val progressCounters = ConcurrentHashMap<Long, AtomicLong>()
    private val lastDbWrite = ConcurrentHashMap<Long, Long>()
    private val lastSampleWrite = ConcurrentHashMap<Long, Long>()
    private val stoppedIds = ConcurrentHashMap.newKeySet<Long>()
    private val queueMutex = Mutex()

    private val app: DownloadApplication get() = DownloadApplication.instance
    private val settings get() = app.settingsRepository

    init {
        observeConnectivity()
        scope.launch { recoverInterruptedDownloads() }
    }

    // ---------------------------------------------------------------- queue

    private fun observeConnectivity() {
        try {
            val cm = app.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            cm.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    scope.launch {
                        // Re-queue downloads that were paused only because Wi-Fi was missing.
                        val waiting = repository.getByStatusesFlow(listOf(DownloadStatus.PAUSED)).first()
                            .filter { it.errorMessage == WIFI_WAIT_MESSAGE }
                        for (download in waiting) {
                            repository.updateDownload(
                                download.copy(status = DownloadStatus.QUEUED, errorMessage = null)
                            )
                        }
                        processQueueInternal()
                    }
                }

                override fun onLost(network: Network) {
                    scope.launch {
                        if (settings.wifiOnlyFlow.first()) {
                            pauseAllActive(WIFI_WAIT_MESSAGE)
                        }
                    }
                }
            })
        } catch (e: Exception) {
            Log.w(TAG, "Could not register connectivity callback", e)
        }
    }

    private fun isOnWifiOrEthernet(): Boolean {
        return try {
            val cm = app.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val network = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(network) ?: return false
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        } catch (e: Exception) {
            true
        }
    }

    private suspend fun canDownloadNow(): Boolean {
        val wifiOnly = settings.wifiOnlyFlow.first()
        return !wifiOnly || isOnWifiOrEthernet()
    }

    private suspend fun recoverInterruptedDownloads() {
        try {
            val interrupted = repository.getByStatusesFlow(listOf(DownloadStatus.DOWNLOADING)).first()
            for (download in interrupted) {
                Log.d(TAG, "Re-queueing interrupted download ${download.id} (${download.fileName})")
                repository.updateDownload(download.copy(status = DownloadStatus.QUEUED, currentSpeed = 0, eta = 0))
            }
            processQueueInternal()
        } catch (e: Exception) {
            Log.e(TAG, "Error during recovery", e)
        }
    }

    /** Public entry point; schedules work without blocking the caller. */
    fun processQueue() {
        scope.launch { processQueueInternal() }
    }

    private suspend fun processQueueInternal() {
        queueMutex.withLock {
            if (!canDownloadNow()) {
                Log.d(TAG, "Wi-Fi only is enabled and no Wi-Fi connection is available; queue paused")
                return@withLock
            }
            val maxConcurrent = settings.maxConcurrentFlow.first().coerceIn(1, 10)
            if (activeJobs.size >= maxConcurrent) return@withLock

            val queued = repository.getByStatusesFlow(listOf(DownloadStatus.QUEUED)).first()
                .sortedWith(compareBy<Download> { it.priority.ordinal }.thenBy { it.createdAt })

            for (download in queued) {
                if (activeJobs.size >= maxConcurrent) break
                if (activeJobs.containsKey(download.id)) continue
                launchDownload(download)
            }
        }
    }

    /** Adds a download to the scheduler. It starts as soon as a slot is free. */
    fun enqueue(download: Download) {
        stoppedIds.remove(download.id)
        scope.launch {
            repository.updateDownload(
                download.copy(
                    status = DownloadStatus.QUEUED,
                    currentSpeed = 0,
                    eta = 0,
                    errorMessage = null
                )
            )
            processQueueInternal()
        }
    }

    /** Kept for compatibility: enqueue + let the scheduler run it. */
    fun startDownload(download: Download) = enqueue(download)

    private fun launchDownload(download: Download) {
        if (activeJobs.containsKey(download.id)) return
        val job = scope.launch { runDownload(download) }
        activeJobs[download.id] = job
        DownloadForegroundService.start(app)
    }

    // ---------------------------------------------------------- download run

    private suspend fun runDownload(download: Download) {
        val id = download.id
        try {
            if (HlsDownloader.isHlsUrl(download.url)) {
                runHlsDownload(download)
                return
            }
            val metaDownload = prepareDownload(download)
            if (metaDownload.status == DownloadStatus.FAILED) {
                repository.updateDownload(metaDownload)
                return
            }
            if (stoppedIds.contains(id)) return

            repository.updateDownload(metaDownload.copy(status = DownloadStatus.DOWNLOADING, errorMessage = null))

            val chunks = getOrPrepareChunks(metaDownload)
            val partFile = File("${metaDownload.filePath}.part")

            // If the temp file is missing or shorter than the recorded progress, the
            // partial data is unusable (e.g. it was cleared by the system). Restart
            // from zero instead of seeking past the end of the file.
            val maxRecordedOffset = chunks.maxOfOrNull { it.startByte + it.downloadedBytes } ?: 0L
            val needsRestart = maxRecordedOffset > 0L &&
                (!partFile.exists() || partFile.length() < maxRecordedOffset)

            if (needsRestart) {
                Log.w(TAG, "Partial file for ${metaDownload.fileName} is incomplete; restarting")
                runCatching { partFile.delete() }
                for (chunk in chunks) {
                    repository.updateChunk(chunk.copy(downloadedBytes = 0, status = DownloadStatus.PENDING))
                }
            }

            val freshChunks = if (needsRestart) {
                repository.getChunksForDownloadSync(metaDownload.id)
            } else {
                chunks
            }

            speedTrackers[id] = SpeedTracker(5000)
            progressCounters[id] = AtomicLong(freshChunks.sumOf { it.downloadedBytes })

            // Split the user speed limit across all parallel chunks so the total
            // transfer rate stays within the requested ceiling.
            val perChunkLimit = if (metaDownload.speedLimitBytesPerSec > 0) {
                (metaDownload.speedLimitBytesPerSec / freshChunks.size.coerceAtLeast(1)).coerceAtLeast(1024L)
            } else {
                0L
            }

            val results = coroutineScope {
                freshChunks.map { chunk ->
                    async { runChunkWorker(metaDownload, chunk, partFile.absolutePath, perChunkLimit) }
                }.awaitAll()
            }

            if (stoppedIds.contains(id)) return

            if (results.all { it == DownloadStatus.COMPLETED }) {
                finalizeDownload(metaDownload, partFile)
            } else {
                handleDownloadFailure(metaDownload, results)
            }
        } catch (e: CancellationException) {
            Log.d(TAG, "Download $id cancelled/paused")
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Download $id failed", e)
            if (!stoppedIds.contains(id)) {
                repository.getDownloadById(id)?.let { latest ->
                    repository.updateDownload(
                        latest.copy(
                            status = DownloadStatus.FAILED,
                            errorMessage = e.message ?: "Unknown error",
                            currentSpeed = 0,
                            eta = 0
                        )
                    )
                }
            }
        } finally {
            activeJobs.remove(id)
            speedTrackers.remove(id)
            progressCounters.remove(id)
            lastDbWrite.remove(id)
            lastSampleWrite.remove(id)
            processQueueInternal()
        }
    }

    /**
     * HLS is not a byte-range file: the playlist is followed and its segments
     * are stitched into a single .ts/.mp4. The normal chunk scheduler cannot
     * handle it, so it gets its own path while sharing pause/cancel/progress.
     */
    private suspend fun runHlsDownload(download: Download) {
        val id = download.id
        val downloader = HlsDownloader(client)
        val prepared = downloader.prepare(
            download.url,
            download.referer.orEmpty(),
            download.userAgent
        )
        if (prepared == null) {
            failDownload(download, "Could not read the HLS playlist")
            return
        }
        if (stoppedIds.contains(id)) return

        val tempDir = app.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: app.filesDir
        if (!tempDir.exists()) tempDir.mkdirs()
        val requested = download.fileName.ifBlank { prepared.suggestedName }
        val baseName = requested.substringBeforeLast('.', requested).ifBlank { "video" }
        val extension = prepared.plan.outputExtension
        val fileName = "$baseName.$extension"
        val targetFile = File(tempDir, fileName)
        val partFile = File("${targetFile.absolutePath}.part")
        val meta = download.copy(
            fileName = fileName,
            filePath = targetFile.absolutePath,
            mimeType = if (extension == "mp4") "video/mp4" else "video/mp2t",
            totalBytes = 0,
            supportsRange = false,
            status = DownloadStatus.DOWNLOADING,
            errorMessage = null,
            currentSpeed = 0,
            eta = 0
        )
        repository.updateDownload(meta)

        val tracker = SpeedTracker(5000)
        speedTrackers[id] = tracker
        progressCounters[id] = AtomicLong(0)
        var lastWrite = 0L
        var lastSample = 0L
        val success = downloader.download(
            plan = prepared.plan,
            partFile = partFile,
            referer = download.referer.orEmpty(),
            userAgent = download.userAgent,
            onProgress = { total, delta ->
                tracker.addSample(delta)
                val now = System.currentTimeMillis()
                if (now - lastWrite >= 750L) {
                    lastWrite = now
                    val current = repository.getDownloadById(id)
                    if (current != null &&
                        current.status != DownloadStatus.PAUSED &&
                        current.status != DownloadStatus.CANCELED
                    ) {
                        repository.updateDownload(
                            current.copy(
                                downloadedBytes = total,
                                currentSpeed = tracker.getSpeed(),
                                eta = 0,
                                updatedAt = now
                            )
                        )
                    }
                }
                if (now - lastSample >= 3000L) {
                    lastSample = now
                    runCatching {
                        repository.insertSpeedSample(
                            SpeedSample(
                                downloadId = id,
                                timestamp = now,
                                bytesPerSecond = tracker.getSpeed()
                            )
                        )
                    }
                }
            },
            isStopped = { stoppedIds.contains(id) }
        )
        if (stoppedIds.contains(id)) return
        if (!success) {
            failDownload(meta, "HLS download failed")
            return
        }
        finalizeDownload(meta.copy(totalBytes = partFile.length()), partFile)
    }

    private suspend fun prepareDownload(download: Download): Download {
        val defaultThreads = settings.defaultThreadCountFlow.first()
        val threads = if (download.threadCount <= 0) defaultThreads else download.threadCount
        val withThreads = download.copy(threadCount = threads.coerceIn(1, 32))

        val needsMetadata = download.totalBytes <= 0 ||
            download.fileName.isBlank() ||
            download.filePath.isBlank()
        return if (needsMetadata) fetchMetadata(withThreads) else withThreads
    }

    private suspend fun fetchMetadata(download: Download): Download {
        val probe = RemoteFileProbe.probe(
            client = client,
            url = download.url,
            userAgent = download.userAgent,
            referer = download.referer
        )

        return try {
            val suggestedName = FileUtils.getFilenameFromResponse(
                download.url,
                probe.contentDisposition,
                probe.contentType
            )
            val resolvedName = when {
                download.fileName.isBlank() -> suggestedName
                !download.fileName.contains('.') -> {
                    val ext = FileUtils.extensionForMime(probe.contentType)
                    if (ext != null) "${download.fileName}.$ext" else download.fileName
                }
                else -> download.fileName
            }
            val allowHtml = DownloadContentInspector.allowsHtmlBody(resolvedName)
            val probeType = probe.contentType
                ?.substringBefore(';')
                ?.trim()
                ?.lowercase()
            if (!allowHtml && DownloadContentInspector.isHtmlContentType(probeType)) {
                return download.copy(
                    fileName = resolvedName,
                    status = DownloadStatus.FAILED,
                    errorMessage = app.getString(R.string.error_invalid_content)
                )
            }
            val tempDir = app.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: app.filesDir
            if (!tempDir.exists()) tempDir.mkdirs()

            download.copy(
                fileName = resolvedName,
                filePath = File(tempDir, resolvedName).absolutePath,
                totalBytes = probe.totalBytes,
                supportsRange = probe.supportsRange,
                mimeType = probe.contentType ?: download.mimeType,
                status = DownloadStatus.QUEUED,
                errorMessage = null
            )
        } catch (e: Exception) {
            download.copy(
                status = DownloadStatus.FAILED,
                errorMessage = "Failed to fetch metadata: ${e.message}"
            )
        }
    }

    private suspend fun getOrPrepareChunks(download: Download): List<DownloadChunk> {
        val existing = repository.getChunksForDownloadSync(download.id)
        if (existing.isNotEmpty()) return existing

        val threadCount = if (download.supportsRange) download.threadCount.coerceIn(1, 32) else 1
        val chunks = mutableListOf<DownloadChunk>()

        if (download.totalBytes > 0 && download.supportsRange) {
            val chunkSize = download.totalBytes / threadCount
            for (i in 0 until threadCount) {
                val start = i * chunkSize
                val end = if (i == threadCount - 1) download.totalBytes - 1 else (i + 1) * chunkSize - 1
                chunks.add(
                    DownloadChunk(
                        downloadId = download.id,
                        chunkIndex = i,
                        startByte = start,
                        endByte = end,
                        downloadedBytes = 0,
                        status = DownloadStatus.PENDING,
                        retryCount = 0
                    )
                )
            }
        } else {
            // Either the size is unknown or the server does not support ranges: a
            // single sequential stream is the only safe option. endByte = -1 tells
            // the worker to accept a plain 200 response and read until EOF.
            chunks.add(
                DownloadChunk(
                    downloadId = download.id,
                    chunkIndex = 0,
                    startByte = 0,
                    endByte = -1,
                    downloadedBytes = 0,
                    status = DownloadStatus.PENDING,
                    retryCount = 0
                )
            )
        }

        repository.insertChunks(chunks)
        return repository.getChunksForDownloadSync(download.id)
    }

    private suspend fun runChunkWorker(
        download: Download,
        chunk: DownloadChunk,
        partPath: String,
        speedLimitBytesPerSec: Long
    ): DownloadStatus {
        if (chunk.status == DownloadStatus.COMPLETED) return DownloadStatus.COMPLETED

        var currentChunk = chunk
        var retryCount = 0
        val maxRetries = 5

        // A server without Range support cannot resume, so restart that chunk from zero.
        if (!download.supportsRange && currentChunk.downloadedBytes > 0) {
            progressCounters[download.id]?.addAndGet(-currentChunk.downloadedBytes)
            currentChunk = currentChunk.copy(downloadedBytes = 0, status = DownloadStatus.PENDING)
            repository.updateChunk(currentChunk)
        }

        while (retryCount < maxRetries) {
            if (stoppedIds.contains(download.id)) return DownloadStatus.PAUSED
            try {
                val allowHtml = DownloadContentInspector.allowsHtmlBody(download.fileName)
                val worker = DownloadWorker(
                    client = client,
                    chunk = currentChunk,
                    url = download.url,
                    filePath = partPath,
                    speedLimitBytesPerSec = speedLimitBytesPerSec,
                    userAgent = download.userAgent,
                    referer = download.referer,
                    allowHtml = allowHtml,
                    htmlRejectionMessage = app.getString(R.string.error_invalid_content),
                    onTotalBytes = { total ->
                        if (total > 0L) {
                            val latest = repository.getDownloadById(download.id)
                            if (latest != null && latest.totalBytes != total) {
                                // Targeted update so concurrent progress writes
                                // are not overwritten with a stale row.
                                repository.updateTotalBytes(download.id, total)
                            }
                        }
                    }
                ) { bytes ->
                    currentChunk = currentChunk.copy(
                        downloadedBytes = currentChunk.downloadedBytes + bytes,
                        status = DownloadStatus.DOWNLOADING
                    )
                    updateProgress(download.id, currentChunk, bytes)
                }

                val result = worker.download()
                if (result == DownloadStatus.COMPLETED) {
                    repository.updateChunk(currentChunk.copy(status = DownloadStatus.COMPLETED))
                    return DownloadStatus.COMPLETED
                }
                if (result == DownloadStatus.FAILED) {
                    retryCount++
                    if (retryCount < maxRetries) delay(2000L * retryCount)
                }
            } catch (e: DownloadValidationException) {
                // Retrying cannot fix an HTML landing page; surface it now.
                throw e
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                retryCount++
                if (retryCount < maxRetries) delay(2000L * retryCount)
            }
        }
        return DownloadStatus.FAILED
    }

    private suspend fun updateProgress(downloadId: Long, chunk: DownloadChunk, bytesRead: Long) {
        if (stoppedIds.contains(downloadId)) return

        val total = progressCounters[downloadId]?.addAndGet(bytesRead) ?: return
        val tracker = speedTrackers[downloadId]?.apply { addSample(bytesRead) } ?: return

        val now = System.currentTimeMillis()
        val lastWrite = lastDbWrite[downloadId] ?: 0L
        // Writing to Room on every 64KB block is wasteful; ~1.3 updates/second
        // keeps the UI fluid while cutting database and recomposition churn.
        if (now - lastWrite < 750L) return
        lastDbWrite[downloadId] = now

        val download = repository.getDownloadById(downloadId) ?: return
        if (download.status == DownloadStatus.PAUSED || download.status == DownloadStatus.CANCELED) return

        val speed = tracker.getSpeed()
        val remaining = if (download.totalBytes > 0) (download.totalBytes - total).coerceAtLeast(0) else 0L
        val eta = if (speed > 0) remaining / speed else 0L

        // Average speed for the whole session (from the moment the download started).
        val elapsedMs = (now - download.createdAt).coerceAtLeast(1L)
        val averageSpeed = if (download.createdAt > 0) (total * 1000L / elapsedMs) else download.averageSpeed

        repository.updateDownload(
            download.copy(
                downloadedBytes = total,
                currentSpeed = speed,
                averageSpeed = averageSpeed,
                eta = eta,
                updatedAt = now
            )
        )
        repository.updateChunk(chunk)

        val lastSample = lastSampleWrite[downloadId] ?: 0L
        if (now - lastSample >= 3000L) {
            lastSampleWrite[downloadId] = now
            runCatching {
                repository.insertSpeedSample(
                    SpeedSample(
                        downloadId = downloadId,
                        timestamp = now,
                        bytesPerSecond = speed
                    )
                )
            }
        }
    }

    private suspend fun finalizeDownload(download: Download, partFile: File) {
        if (!partFile.exists() || partFile.length() == 0L) {
            failDownload(download, "Downloaded file is missing or empty")
            return
        }

        // Capture the finished size before FileUtils moves/deletes the .part file.
        val finalSize = partFile.length()

        // A truncated transfer used to be published as a "complete" file. If
        // the server advertised a size, refuse to hand over anything shorter.
        if (download.totalBytes > 0 && finalSize < download.totalBytes) {
            runCatching { partFile.delete() }
            failDownload(
                download,
                app.getString(
                    R.string.error_incomplete_download,
                    FileUtils.formatSize(download.totalBytes),
                    FileUtils.formatSize(finalSize)
                )
            )
            return
        }

        // Auto-verify the user supplied checksum before the file is published.
        if (!download.checksum.isNullOrBlank()) {
            val matches = withContext(Dispatchers.IO) {
                FileUtils.verifyChecksum(app, partFile.absolutePath, download.checksum)
            }
            if (!matches) {
                runCatching { partFile.delete() }
                failDownload(
                    download,
                    "Checksum mismatch: the downloaded file is corrupted or incomplete"
                )
                return
            }
        }

        val customDirectory = settings.downloadDirectoryFlow.first()
        val finalUri = FileUtils.finalizeToDestination(
            context = app,
            sourceFile = partFile,
            fileName = download.fileName,
            mimeType = download.mimeType,
            customDirectory = customDirectory
        )

        if (finalUri == null) {
            failDownload(download, "Could not save the file to the selected folder")
            return
        }

        repository.updateDownload(
            download.copy(
                status = DownloadStatus.COMPLETED,
                downloadedBytes = finalSize,
                totalBytes = finalSize,
                filePath = finalUri.toString(),
                category = FileUtils.getCategory(download.mimeType, download.fileName).name,
                currentSpeed = 0,
                eta = 0,
                errorMessage = null,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    private suspend fun failDownload(download: Download, message: String) {
        repository.updateDownload(
            download.copy(
                status = DownloadStatus.FAILED,
                errorMessage = message,
                currentSpeed = 0,
                eta = 0
            )
        )
    }

    private suspend fun handleDownloadFailure(download: Download, results: List<DownloadStatus>) {
        val isPaused = results.any { it == DownloadStatus.PAUSED }
        repository.updateDownload(
            download.copy(
                status = if (isPaused) DownloadStatus.PAUSED else DownloadStatus.FAILED,
                currentSpeed = 0,
                eta = 0,
                errorMessage = if (isPaused) null else download.errorMessage
            )
        )
    }

    // ------------------------------------------------------------- controls

    fun pauseDownload(downloadId: Long) {
        stoppedIds.add(downloadId)
        activeJobs.remove(downloadId)?.cancel()
        scope.launch {
            val d = repository.getDownloadById(downloadId) ?: return@launch
            if (d.status != DownloadStatus.COMPLETED) {
                repository.updateDownload(
                    d.copy(status = DownloadStatus.PAUSED, currentSpeed = 0, eta = 0)
                )
            }
            processQueueInternal()
        }
    }

    fun resumeDownload(downloadId: Long) {
        stoppedIds.remove(downloadId)
        scope.launch {
            repository.getDownloadById(downloadId)?.let { enqueue(it) }
        }
    }

    fun cancelDownload(downloadId: Long) {
        stoppedIds.add(downloadId)
        activeJobs.remove(downloadId)?.cancel()
        scope.launch {
            val d = repository.getDownloadById(downloadId) ?: return@launch
            FileUtils.deleteDownloadFiles(app, d)
            repository.updateDownload(
                d.copy(status = DownloadStatus.CANCELED, currentSpeed = 0, eta = 0)
            )
            stoppedIds.remove(downloadId)
            processQueueInternal()
        }
    }

    /**
     * Stops an active job and waits until it has released the .part file. Used
     * before "replace" deletes the old file, so a still-running worker cannot
     * keep writing into the newly created download's file.
     */
    suspend fun stopForReplacement(downloadId: Long) {
        stoppedIds.add(downloadId)
        val job = activeJobs.remove(downloadId)
        job?.cancelAndJoin()
        stoppedIds.remove(downloadId)
    }

    private suspend fun pauseAllActive(reason: String) {
        val active = activeJobs.keys.toList()
        for (id in active) {
            stoppedIds.add(id)
            activeJobs.remove(id)?.cancel()
            repository.getDownloadById(id)?.let {
                if (it.status == DownloadStatus.DOWNLOADING) {
                    repository.updateDownload(
                        it.copy(
                            status = DownloadStatus.PAUSED,
                            errorMessage = reason,
                            currentSpeed = 0,
                            eta = 0
                        )
                    )
                }
            }
        }
    }

    fun notifySettingsChanged() {
        scope.launch { processQueueInternal() }
    }

    /** Re-evaluates the Wi-Fi-only policy after the user toggles the setting. */
    fun applyWifiOnlyPolicy() {
        scope.launch {
            if (settings.wifiOnlyFlow.first() && !isOnWifiOrEthernet()) {
                pauseAllActive(WIFI_WAIT_MESSAGE)
            } else {
                processQueueInternal()
            }
        }
    }

    companion object {
        private const val TAG = "DownloadEngine"
        const val WIFI_WAIT_MESSAGE = "Waiting for Wi-Fi"

        @Volatile
        private var INSTANCE: DownloadEngine? = null

        fun getInstance(repository: DownloadRepository): DownloadEngine {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: DownloadEngine(repository).also { INSTANCE = it }
            }
        }
    }
}
