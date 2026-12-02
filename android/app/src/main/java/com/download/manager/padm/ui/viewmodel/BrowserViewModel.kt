package com.download.manager.padm.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.download.manager.padm.data.local.dao.BookmarkDao
import com.download.manager.padm.data.local.dao.BrowserHistoryDao
import com.download.manager.padm.data.local.dao.BrowserTabDao
import com.download.manager.padm.data.local.entity.BookmarkEntity
import com.download.manager.padm.data.local.entity.BrowserHistoryEntity
import com.download.manager.padm.data.local.entity.BrowserTabEntity
import com.download.manager.padm.presentation.browser.DetectedVideo
import com.download.manager.padm.presentation.browser.ManifestParser
import com.download.manager.padm.presentation.browser.VideoDetector
import com.download.manager.padm.presentation.browser.VideoReport
import com.download.manager.padm.presentation.browser.VideoVariant
import com.download.manager.padm.presentation.browser.qualityLabel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.URI
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

const val BROWSER_HOME_URL = "https://www.google.com"

class BrowserViewModel(
    private val browserTabDao: BrowserTabDao,
    private val historyDao: BrowserHistoryDao,
    private val bookmarkDao: BookmarkDao
) : ViewModel() {

    val tabs: StateFlow<List<BrowserTabEntity>> = browserTabDao.getAllTabs()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val history: StateFlow<List<BrowserHistoryEntity>> = historyDao.getAllHistory()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    val bookmarks: StateFlow<List<BookmarkEntity>> = bookmarkDao.getAllBookmarks()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    private val _detectedVideos = MutableStateFlow<List<DetectedVideo>>(emptyList())
    val detectedVideos: StateFlow<List<DetectedVideo>> = _detectedVideos.asStateFlow()

    private val networkMediaSeen = ConcurrentHashMap.newKeySet<String>()
    private val manifestJobs = ConcurrentHashMap.newKeySet<String>()
    private val mediaEpoch = AtomicInteger(0)

    private val _isPopupGuarded = MutableStateFlow(false)
    val isPopupGuarded: StateFlow<Boolean> = _isPopupGuarded.asStateFlow()

    init {
        // Read the DAO directly instead of the StateFlow: `stateIn` starts with an
        // empty list, which previously made every launch create yet another tab.
        viewModelScope.launch {
            val existing = browserTabDao.getAllTabs().first()
            when {
                existing.isEmpty() -> addTab(BROWSER_HOME_URL, "Google")
                existing.none { it.isSelected } ->
                    browserTabDao.selectTab(existing.maxByOrNull { it.lastAccessed }!!.id)
            }
        }
    }

    fun cloneTab(tabId: Int) {
        viewModelScope.launch {
            val tab = tabs.value.find { it.id == tabId } ?: return@launch
            val id = browserTabDao.insertTab(
                tab.copy(id = 0, isSelected = true, lastAccessed = System.currentTimeMillis())
            )
            browserTabDao.selectTab(id.toInt())
        }
    }

    fun clearHistoryData() {
        viewModelScope.launch {
            historyDao.clearHistory()
        }
    }

    fun addTab(url: String, title: String, isIncognito: Boolean = false) {
        viewModelScope.launch {
            val newTab = BrowserTabEntity(
                url = url,
                title = title,
                isSelected = true,
                isIncognito = isIncognito,
                lastAccessed = System.currentTimeMillis()
            )
            val id = browserTabDao.insertTab(newTab)
            browserTabDao.selectTab(id.toInt())
        }
    }

    fun selectTab(tabId: Int) {
        viewModelScope.launch {
            browserTabDao.selectTab(tabId)
        }
    }

    fun closeTab(tab: BrowserTabEntity) {
        viewModelScope.launch {
            browserTabDao.deleteTab(tab)
            val remaining = browserTabDao.getAllTabs().first()
            when {
                remaining.isEmpty() -> addTab(BROWSER_HOME_URL, "Google")
                remaining.none { it.isSelected } ->
                    browserTabDao.selectTab(remaining.maxByOrNull { it.lastAccessed }!!.id)
            }
        }
    }

    fun updateTab(tabId: Int, url: String, title: String) {
        viewModelScope.launch {
            val current = browserTabDao.getTabById(tabId) ?: return@launch
            if (current.url == url && current.title == title) return@launch
            browserTabDao.updateTab(
                current.copy(
                    url = url,
                    title = title.ifBlank { url },
                    lastAccessed = System.currentTimeMillis()
                )
            )

            if (!current.isIncognito && url.startsWith("http")) {
                val previous = historyDao.getHistoryByUrl(url)
                historyDao.insertHistory(
                    previous?.copy(
                        title = title.ifBlank { previous.title },
                        timestamp = System.currentTimeMillis(),
                        visitCount = previous.visitCount + 1
                    ) ?: BrowserHistoryEntity(url = url, title = title.ifBlank { url })
                )
            }
        }
    }

    fun toggleDesktopMode(tabId: Int) {
        viewModelScope.launch {
            val current = browserTabDao.getTabById(tabId) ?: return@launch
            browserTabDao.updateTab(
                current.copy(
                    isDesktopMode = !current.isDesktopMode,
                    lastAccessed = System.currentTimeMillis()
                )
            )
        }
    }

    fun addBookmark(url: String, title: String) {
        viewModelScope.launch {
            bookmarkDao.insertBookmark(BookmarkEntity(url = url, title = title.ifBlank { url }))
        }
    }

    fun removeBookmark(bookmark: BookmarkEntity) {
        viewModelScope.launch {
            bookmarkDao.deleteBookmark(bookmark)
        }
    }

    fun isBookmarked(url: String): Flow<Boolean> = bookmarkDao.isBookmarked(url)

    /**
     * Called by the JavaScript bridge on the page's private JS thread. Parsing
     * and merging happen on the main thread so rapid play/pause reports cannot
     * interleave and produce duplicate cards.
     */
    fun onVideoReport(payload: String, fallbackPageUrl: String, fallbackTitle: String) {
        val report = VideoDetector.parseReport(payload) ?: return
        val epoch = mediaEpoch.get()
        viewModelScope.launch {
            if (epoch != mediaEpoch.get()) return@launch
            mergeVideoReport(report, fallbackPageUrl, fallbackTitle)
        }
    }

    private fun mergeVideoReport(
        report: VideoReport,
        fallbackPageUrl: String,
        fallbackTitle: String
    ) {
        val pageUrl = report.pageUrl.ifBlank { fallbackPageUrl }
        val id = "js:${report.key}"
        val current = _detectedVideos.value
        val byId = current.indexOfFirst { it.id == id }
        val byUrl = current.indexOfFirst { video ->
            video.url == report.url || video.variants.any { it.url == report.url }
        }
        val index = if (byId >= 0) byId else byUrl
        val durationMs = (report.durationSeconds * 1000.0).toLong()
        val now = System.currentTimeMillis()

        if (index >= 0) {
            val existing = current[index]
            // A pre-roll/ad can take over the same <video> element for a few
            // seconds. Never let that short clip replace a long main video.
            if (existing.url != report.url &&
                existing.durationMs >= 20_000 &&
                durationMs in 1..15_000
            ) {
                return
            }
            val mergedVariants = mergeVariants(existing.variants, report.sources)
            val updated = existing.copy(
                id = id,
                url = report.url.ifBlank { existing.url },
                title = report.title.ifBlank { existing.title }.ifBlank { fallbackTitle },
                pageUrl = pageUrl.ifBlank { existing.pageUrl },
                durationMs = maxOf(existing.durationMs, durationMs),
                width = maxOf(existing.width, report.width),
                height = maxOf(existing.height, report.height),
                isPlaying = report.playing,
                poster = report.poster.ifBlank { existing.poster },
                variants = mergedVariants,
                updatedAt = now
            )
            val result = current.toMutableList().apply { this[index] = updated }
            // Drop a network duplicate that was created before the page player
            // reported the same URL.
            if (byUrl >= 0 && byUrl != index && result[byUrl].id.startsWith("net:")) {
                result.removeAt(byUrl)
            }
            _detectedVideos.value = sortVideos(result)
        } else {
            val video = DetectedVideo(
                id = id,
                url = report.url,
                title = report.title.ifBlank { fallbackTitle },
                pageUrl = pageUrl,
                durationMs = durationMs,
                width = report.width,
                height = report.height,
                isPlaying = report.playing,
                poster = report.poster,
                variants = mergeVariants(emptyList(), report.sources),
                updatedAt = now
            )
            _detectedVideos.value = sortVideos(current + video)
        }

        report.sources.filter { it.isStream }.forEach { variant ->
            inspectManifest(variant.url, pageUrl, report.title.ifBlank { fallbackTitle }, mediaEpoch.get())
        }
    }

    /**
     * Network fallback for players that hide the real media inside MSE/blob
     * or a cross-origin frame. HLS manifests are always interesting; direct
     * MP4s only when they look like the page's own media, not an ad creative.
     */
    fun onNetworkMediaRequest(url: String, pageUrl: String, pageTitle: String) {
        if (!url.startsWith("http") || url.length > 2048) return
        if (!VideoDetector.isMediaUrl(url) || VideoDetector.isAdLike(url)) return
        val isStream = VideoDetector.isStreamUrl(url)
        if (!isStream && !VideoDetector.looksLikeMainDirectMedia(url, pageUrl)) return
        if (!networkMediaSeen.add(url)) return
        val epoch = mediaEpoch.get()
        viewModelScope.launch {
            if (epoch != mediaEpoch.get()) return@launch
            addNetworkVideo(url, pageUrl, pageTitle, isStream)
            if (isStream) {
                inspectManifest(url, pageUrl, pageTitle, epoch)
            }
        }
    }

    private fun addNetworkVideo(
        url: String,
        pageUrl: String,
        pageTitle: String,
        isStream: Boolean
    ) {
        val current = _detectedVideos.value
        val alreadyKnown = current.any { video ->
            video.url == url || video.variants.any { it.url == url }
        }
        if (alreadyKnown) return

        val title = pageTitle.trim().ifBlank {
            url.substringBefore('?').substringAfterLast('/').ifBlank { url }
        }
        val initialVariant = VideoVariant(
            url = url,
            label = if (isStream) "" else qualityLabel(0, 0),
            isStream = isStream,
            format = if (isStream) "hls" else ""
        )
        val video = DetectedVideo(
            id = "net:$url",
            url = url,
            title = title,
            pageUrl = pageUrl,
            variants = if (isStream) emptyList() else listOf(initialVariant),
            fromNetwork = true
        )
        _detectedVideos.value = sortVideos(current + video)
    }

    private fun inspectManifest(
        manifestUrl: String,
        pageUrl: String,
        pageTitle: String,
        epoch: Int
    ) {
        if (!VideoDetector.isStreamUrl(manifestUrl)) return
        if (!manifestJobs.add(manifestUrl)) return
        viewModelScope.launch {
            val parsed = withContext(Dispatchers.IO) {
                ManifestParser.parse(manifestUrl, pageUrl)
            }
            if (epoch != mediaEpoch.get()) return@launch
            // A media playlist (rather than a master) has no rendition list.
            // Keep one selectable entry so the card never spins forever.
            val variants = if (parsed.isEmpty()) {
                listOf(
                    VideoVariant(
                        url = manifestUrl,
                        label = "",
                        format = "hls",
                        isStream = true
                    )
                )
            } else {
                parsed
            }
            val withoutMaster = if (variants.size > 1) {
                variants.filterNot { it.url == manifestUrl }
            } else {
                variants
            }
            applyManifestVariants(manifestUrl, withoutMaster.ifEmpty { variants }, pageTitle)
        }
    }

    private fun applyManifestVariants(
        manifestUrl: String,
        variants: List<VideoVariant>,
        pageTitle: String
    ) {
        val current = _detectedVideos.value
        var changed = false
        val result = current.map { video ->
            if (video.url == manifestUrl || video.variants.any { it.url == manifestUrl }) {
                changed = true
                val best = variants.maxWithOrNull(
                    compareBy<VideoVariant> { it.height }.thenBy { it.width }
                )
                val hasRealRenditions = variants.any { it.url != manifestUrl }
                val existing = if (hasRealRenditions) {
                    video.variants.filterNot { it.url == manifestUrl }
                } else {
                    video.variants
                }
                video.copy(
                    title = video.title.ifBlank { pageTitle },
                    width = maxOf(video.width, best?.width ?: 0),
                    height = maxOf(video.height, best?.height ?: 0),
                    variants = mergeVariants(existing, variants),
                    updatedAt = System.currentTimeMillis()
                )
            } else {
                video
            }
        }
        if (!changed) {
            val title = pageTitle.trim().ifBlank {
                manifestUrl.substringBefore('?').substringAfterLast('/').ifBlank { manifestUrl }
            }
            val best = variants.maxWithOrNull(
                compareBy<VideoVariant> { it.height }.thenBy { it.width }
            )
            val video = DetectedVideo(
                id = "net:$manifestUrl",
                url = manifestUrl,
                title = title,
                pageUrl = "",
                width = best?.width ?: 0,
                height = best?.height ?: 0,
                variants = variants,
                fromNetwork = true
            )
            _detectedVideos.value = sortVideos(current + video)
        } else {
            _detectedVideos.value = sortVideos(result)
        }
    }

    private fun mergeVariants(
        existing: List<VideoVariant>,
        incoming: List<VideoVariant>
    ): List<VideoVariant> {
        val byUrl = LinkedHashMap<String, VideoVariant>()
        for (variant in existing) byUrl[variant.url] = variant
        for (variant in incoming) {
            val previous = byUrl[variant.url]
            byUrl[variant.url] = if (previous == null) {
                variant
            } else {
                variant.copy(
                    label = variant.label.ifBlank { previous.label },
                    width = maxOf(variant.width, previous.width),
                    height = maxOf(variant.height, previous.height),
                    bitrate = maxOf(variant.bitrate, previous.bitrate),
                    format = variant.format.ifBlank { previous.format },
                    isStream = variant.isStream || previous.isStream
                )
            }
        }
        return byUrl.values
            .sortedWith(
                compareByDescending<VideoVariant> { it.height }
                    .thenByDescending { it.width }
                    .thenByDescending { it.bitrate }
            )
            .take(20)
    }

    private fun sortVideos(videos: List<DetectedVideo>): List<DetectedVideo> {
        return videos
            .distinctBy { it.id }
            .sortedWith(
                compareByDescending<DetectedVideo> { it.isPlaying }
                    .thenByDescending { it.durationMs }
                    .thenByDescending { it.width * it.height }
                    .thenByDescending { it.updatedAt }
            )
            .take(24)
    }

    fun clearMedia() {
        mediaEpoch.incrementAndGet()
        networkMediaSeen.clear()
        manifestJobs.clear()
        _detectedVideos.value = emptyList()
    }

    fun setPopupGuard(guarded: Boolean) {
        _isPopupGuarded.value = guarded
    }
}
