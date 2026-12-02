package com.download.manager.padm.presentation.browser

/**
 * One downloadable rendition of a video. A normal MP4 page usually has a
 * single entry; HLS pages can expose several resolutions from the manifest.
 */
data class VideoVariant(
    val url: String,
    val label: String = "",
    val width: Int = 0,
    val height: Int = 0,
    val bitrate: Long = 0,
    val format: String = "",
    val isStream: Boolean = false
) {
    val resolutionLabel: String
        get() = label.ifBlank { qualityLabel(width, height) }

    val sizeLabel: String
        get() = when {
            width > 0 && height > 0 -> "${width}×${height}"
            bitrate > 0 -> "${bitrate / 1000} kbps"
            else -> ""
        }
}

/**
 * A video discovered either by the in-page detector or by network sniffing.
 * [id] is stable while the page is open so play/pause updates replace the
 * existing card instead of creating duplicates.
 */
data class DetectedVideo(
    val id: String,
    val url: String,
    val title: String,
    val pageUrl: String,
    val durationMs: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val isPlaying: Boolean = false,
    val poster: String = "",
    val variants: List<VideoVariant> = emptyList(),
    val fromNetwork: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
) {
    val resolutionLabel: String
        get() = qualityLabel(width, height)

    val host: String
        get() = runCatching { java.net.URI(url).host.orEmpty() }.getOrDefault("")

    val bestVariant: VideoVariant?
        get() = variants.maxWithOrNull(
            compareBy<VideoVariant> { it.height }.thenBy { it.width }.thenBy { it.bitrate }
        )
}

data class VideoReport(
    val key: String,
    val url: String,
    val pageUrl: String,
    val title: String,
    val durationSeconds: Double,
    val width: Int,
    val height: Int,
    val playing: Boolean,
    val poster: String,
    val blob: Boolean,
    val sources: List<VideoVariant>
)

fun qualityLabel(width: Int, height: Int): String = when {
    height >= 2160 -> "4K"
    height >= 1440 -> "2K"
    height >= 1080 -> "1080p"
    height >= 720 -> "720p"
    height >= 480 -> "480p"
    height >= 360 -> "360p"
    height > 0 -> "${height}p"
    else -> ""
}
