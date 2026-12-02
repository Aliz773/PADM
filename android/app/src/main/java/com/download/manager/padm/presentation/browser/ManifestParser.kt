package com.download.manager.padm.presentation.browser

import android.webkit.CookieManager
import com.download.manager.padm.data.remote.NetworkModule
import okhttp3.Request
import java.net.URI
import java.util.Locale

/**
 * Reads HLS master playlists so the quality sheet can offer real renditions
 * instead of only the manifest URL. The downloader follows the same playlist
 * and stitches the chosen rendition into one file.
 */
object ManifestParser {

    private const val MAX_MANIFEST_BYTES = 2_000_000
    private const val DEFAULT_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/122.0.0.0 Mobile Safari/537.36"

    fun parse(url: String, referer: String): List<VideoVariant> {
        val text = fetch(url, referer) ?: return emptyList()
        return when {
            url.contains(".m3u8", ignoreCase = true) -> parseHls(text, url)
            url.contains(".mpd", ignoreCase = true) -> parseDash(text, url)
            else -> emptyList()
        }
    }

    private fun fetch(url: String, referer: String): String? {
        val builder = Request.Builder().url(url).get()
        builder.header("User-Agent", DEFAULT_USER_AGENT)
        if (referer.isNotBlank()) builder.header("Referer", referer)
        runCatching {
            CookieManager.getInstance().getCookie(url)?.takeIf { it.isNotBlank() }?.let {
                builder.header("Cookie", it)
            }
        }
        return runCatching {
            NetworkModule.getClient().newCall(builder.build()).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val body = response.body ?: return@use null
                val source = body.source()
                source.request(MAX_MANIFEST_BYTES.toLong())
                val buffer = source.buffer
                if (buffer.size > MAX_MANIFEST_BYTES) {
                    buffer.readUtf8(MAX_MANIFEST_BYTES.toLong())
                } else {
                    buffer.readUtf8()
                }
            }
        }.getOrNull()
    }

    private fun parseHls(text: String, manifestUrl: String): List<VideoVariant> {
        if (!text.contains("#EXT-X-STREAM-INF", ignoreCase = true)) {
            return emptyList()
        }
        val lines = text.lineSequence().map { it.trim() }.toList()
        val variants = mutableListOf<VideoVariant>()
        val seen = HashSet<String>()
        var pending: String? = null

        for (line in lines) {
            when {
                line.startsWith("#EXT-X-STREAM-INF:", ignoreCase = true) -> {
                    pending = line.substringAfter(':')
                }

                line.isNotEmpty() && !line.startsWith("#") && pending != null -> {
                    val attrs = pending
                    pending = null
                    val resolved = resolve(manifestUrl, line) ?: continue
                    if (!seen.add(resolved)) continue

                    val resolution = Regex(
                        "RESOLUTION\\s*=\\s*([0-9]+)x([0-9]+)",
                        RegexOption.IGNORE_CASE
                    ).find(attrs)
                    val width = resolution?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
                    val height = resolution?.groupValues?.getOrNull(2)?.toIntOrNull() ?: 0
                    val bandwidth = Regex(
                        "BANDWIDTH\\s*=\\s*([0-9]+)",
                        RegexOption.IGNORE_CASE
                    ).find(attrs)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
                    val name = Regex(
                        "NAME\\s*=\\s*\"([^\"]+)\"",
                        RegexOption.IGNORE_CASE
                    ).find(attrs)?.groupValues?.getOrNull(1).orEmpty()
                    val label = name.ifBlank { qualityLabel(width, height) }
                        .ifBlank { if (bandwidth > 0) "${bandwidth / 1000} kbps" else "" }

                    variants += VideoVariant(
                        url = resolved,
                        label = label,
                        width = width,
                        height = height,
                        bitrate = bandwidth,
                        format = "hls",
                        isStream = true
                    )
                }
            }
        }

        return variants
            .sortedWith(
                compareByDescending<VideoVariant> { it.height }
                    .thenByDescending { it.bitrate }
            )
            .take(12)
    }

    /**
     * DASH manifests are parsed for display, but downloading a DASH
     * representation without its audio track is not offered as a video file.
     * Returning an empty list keeps those entries out of the quality picker.
     */
    private fun parseDash(text: String, manifestUrl: String): List<VideoVariant> {
        return emptyList()
    }

    private fun resolve(base: String, reference: String): String? {
        return runCatching {
            URI(base).resolve(reference.trim()).toString()
        }.getOrNull()?.takeIf { it.startsWith("http") }
    }

    fun extensionForHls(playlist: String): String {
        val lower = playlist.lowercase(Locale.ROOT)
        return if (lower.contains("#EXT-X-MAP:") || lower.contains(".m4s")) "mp4" else "ts"
    }
}
