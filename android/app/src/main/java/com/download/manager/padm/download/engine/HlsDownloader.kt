package com.download.manager.padm.download.engine

import android.webkit.CookieManager
import com.download.manager.padm.data.remote.NetworkModule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.net.URI
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Minimal HLS downloader used by the browser's video quality picker.
 *
 * It follows a master playlist to the selected rendition, concatenates the
 * media segments into one file and supports the two features most sites use:
 * AES-128 segment encryption and EXT-X-BYTERANGE. The result is a .ts file for
 * MPEG-TS renditions and a .mp4 file for fragmented-MP4 renditions.
 */
class HlsDownloader(
    private val client: OkHttpClient = NetworkModule.getClient()
) {

    data class Segment(
        val url: String,
        val durationSeconds: Double,
        val byteRange: String?,
        val key: KeyInfo?
    )

    data class KeyInfo(
        val url: String,
        val iv: ByteArray?
    )

    data class Plan(
        val mediaUrl: String,
        val segments: List<Segment>,
        val initSegmentUrl: String?,
        val outputExtension: String,
        val totalDurationSeconds: Double,
        val startSequence: Long
    )

    data class Prepared(
        val plan: Plan,
        val suggestedName: String
    )

    suspend fun prepare(
        manifestUrl: String,
        referer: String,
        userAgent: String?
    ): Prepared? = withContext(Dispatchers.IO) {
        val mediaUrl = resolveMediaPlaylist(manifestUrl, referer, userAgent) ?: return@withContext null
        val text = fetchText(mediaUrl, referer, userAgent) ?: return@withContext null
        val plan = parseMediaPlaylist(text, mediaUrl) ?: return@withContext null
        val name = mediaUrl.substringBefore('?').substringAfterLast('/')
            .ifBlank { "video" }
            .substringBeforeLast('.', "video")
        Prepared(plan, name)
    }

    suspend fun download(
        plan: Plan,
        partFile: File,
        referer: String,
        userAgent: String?,
        onProgress: suspend (downloadedBytes: Long, deltaBytes: Long) -> Unit,
        isStopped: () -> Boolean
    ): Boolean = withContext(Dispatchers.IO) {
        partFile.parentFile?.mkdirs()
        runCatching { partFile.delete() }

        var downloaded = 0L
        var sequence = plan.startSequence

        fun checkStopped(): Boolean = isStopped()

        partFile.outputStream().buffered().use { output ->
            val initUrl = plan.initSegmentUrl
            if (initUrl != null) {
                val init = fetchBytes(initUrl, referer, userAgent, null) ?: return@withContext false
                output.write(init)
                downloaded += init.size
                onProgress(downloaded, init.size.toLong())
            }

            for (segment in plan.segments) {
                if (checkStopped()) return@withContext false
                var data: ByteArray? = null
                var lastError: Exception? = null
                repeat(3) { attempt ->
                    try {
                        data = fetchBytes(segment.url, referer, userAgent, segment.byteRange)
                        if (data == null) throw IllegalStateException("Empty segment")
                    } catch (e: Exception) {
                        lastError = e
                        if (attempt < 2) delay(900L * (attempt + 1))
                    }
                }
                val bytes = data ?: run {
                    lastError?.printStackTrace()
                    return@withContext false
                }
                val plain = if (segment.key != null) {
                    decryptAes(bytes, segment.key, sequence, referer, userAgent)
                        ?: return@withContext false
                } else {
                    bytes
                }
                output.write(plain)
                downloaded += plain.size
                onProgress(downloaded, plain.size.toLong())
                sequence++
            }
            output.flush()
        }
        true
    }

    private suspend fun resolveMediaPlaylist(
        manifestUrl: String,
        referer: String,
        userAgent: String?
    ): String? {
        var current = manifestUrl
        repeat(2) {
            val text = fetchText(current, referer, userAgent) ?: return null
            if (!text.contains("#EXT-X-STREAM-INF", ignoreCase = true)) return current
            val variant = parseMasterVariants(text, current).maxByOrNull { it.second }?.first
            current = variant ?: return null
        }
        return current
    }

    private fun parseMasterVariants(text: String, base: String): List<Pair<String, Long>> {
        val result = mutableListOf<Pair<String, Long>>()
        var bandwidth = 0L
        var pending = false
        for (raw in text.lineSequence()) {
            val line = raw.trim()
            if (line.startsWith("#EXT-X-STREAM-INF:", ignoreCase = true)) {
                bandwidth = Regex("BANDWIDTH\\s*=\\s*([0-9]+)", RegexOption.IGNORE_CASE)
                    .find(line)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
                pending = true
            } else if (pending && line.isNotEmpty() && !line.startsWith("#")) {
                resolve(base, line)?.let { result += it to bandwidth }
                pending = false
            }
        }
        return result
    }

    private fun parseMediaPlaylist(text: String, base: String): Plan? {
        val segments = mutableListOf<Segment>()
        var pendingDuration = 0.0
        var pendingRange: String? = null
        var pendingKey: KeyInfo? = null
        var initUrl: String? = null
        var totalDuration = 0.0
        var currentRangeEnd = 0L
        var hasFmp4 = false
        var mediaSequence = 0L
        var unsupportedEncryption = false

        for (raw in text.lineSequence()) {
            val line = raw.trim()
            when {
                line.startsWith("#EXT-X-MEDIA-SEQUENCE:", ignoreCase = true) -> {
                    mediaSequence = line.substringAfter(':').trim().toLongOrNull() ?: 0L
                }

                line.startsWith("#EXTINF:", ignoreCase = true) -> {
                    pendingDuration = line.substringAfter(':').substringBefore(',').toDoubleOrNull() ?: 0.0
                }

                line.startsWith("#EXT-X-BYTERANGE:", ignoreCase = true) -> {
                    val value = line.substringAfter(':').trim()
                    val length = value.substringBefore('@').toLongOrNull() ?: 0L
                    val start = value.substringAfter('@', "").toLongOrNull() ?: currentRangeEnd
                    if (length > 0) {
                        pendingRange = "bytes=$start-${start + length - 1}"
                        currentRangeEnd = start + length
                    }
                }

                line.startsWith("#EXT-X-MAP:", ignoreCase = true) -> {
                    val uri = Regex("URI\\s*=\\s*\"([^\"]+)\"", RegexOption.IGNORE_CASE)
                        .find(line)?.groupValues?.getOrNull(1)
                    initUrl = uri?.let { resolve(base, it) }
                    hasFmp4 = true
                }

                line.startsWith("#EXT-X-KEY:", ignoreCase = true) -> {
                    val method = Regex("METHOD\\s*=\\s*([A-Za-z0-9-]+)", RegexOption.IGNORE_CASE)
                        .find(line)?.groupValues?.getOrNull(1)?.uppercase()
                    val keyFormat = Regex("KEYFORMAT\\s*=\\s*\"([^\"]+)\"", RegexOption.IGNORE_CASE)
                        .find(line)?.groupValues?.getOrNull(1)
                    when (method) {
                        null, "NONE" -> pendingKey = null
                        "AES-128" -> {
                            if (keyFormat != null && !keyFormat.equals("identity", ignoreCase = true)) {
                                // FairPlay / Widevine keys cannot be decrypted here.
                                unsupportedEncryption = true
                                pendingKey = null
                            } else {
                                val uri = Regex("URI\\s*=\\s*\"([^\"]+)\"", RegexOption.IGNORE_CASE)
                                    .find(line)?.groupValues?.getOrNull(1)
                                val iv = Regex("IV\\s*=\\s*0x([0-9A-Fa-f]+)", RegexOption.IGNORE_CASE)
                                    .find(line)?.groupValues?.getOrNull(1)
                                val resolved = uri?.let { resolve(base, it) }
                                pendingKey = if (resolved == null) null else KeyInfo(
                                    resolved,
                                    iv?.let { hexToBytes(it) }
                                )
                            }
                        }
                        else -> {
                            // SAMPLE-AES and DRM schemes produce unplayable output.
                            unsupportedEncryption = true
                            pendingKey = null
                        }
                    }
                }

                line.isNotEmpty() && !line.startsWith("#") -> {
                    val url = resolve(base, line) ?: continue
                    if (url.contains(".m4s", true) || url.contains(".mp4", true)) hasFmp4 = true
                    segments += Segment(
                        url = url,
                        durationSeconds = pendingDuration,
                        byteRange = pendingRange,
                        key = pendingKey
                    )
                    totalDuration += pendingDuration
                    pendingDuration = 0.0
                    pendingRange = null
                }
            }
        }

        if (segments.isEmpty() || unsupportedEncryption) return null
        return Plan(
            mediaUrl = base,
            segments = segments,
            initSegmentUrl = initUrl,
            outputExtension = if (hasFmp4) "mp4" else "ts",
            totalDurationSeconds = totalDuration,
            startSequence = mediaSequence
        )
    }

    private fun decryptAes(
        data: ByteArray,
        keyInfo: KeyInfo,
        sequence: Long,
        referer: String,
        userAgent: String?
    ): ByteArray? {
        return runCatching {
            val key = fetchBytes(keyInfo.url, referer, userAgent, null) ?: return null
            val iv = keyInfo.iv ?: sequenceToIv(sequence)
            val cipher = Cipher.getInstance("AES/CBC/PKCS5Padding")
            cipher.init(
                Cipher.DECRYPT_MODE,
                SecretKeySpec(key, "AES"),
                IvParameterSpec(iv)
            )
            cipher.doFinal(data)
        }.getOrNull()
    }

    private fun sequenceToIv(sequence: Long): ByteArray {
        val iv = ByteArray(16)
        var value = sequence
        for (index in 15 downTo 8) {
            iv[index] = (value and 0xff).toByte()
            value = value shr 8
        }
        return iv
    }

    private fun hexToBytes(hex: String): ByteArray {
        val clean = if (hex.length % 2 == 0) hex else "0$hex"
        return ByteArray(clean.length / 2) { index ->
            clean.substring(index * 2, index * 2 + 2).toInt(16).toByte()
        }
    }

    private fun fetchText(url: String, referer: String, userAgent: String?): String? {
        val bytes = fetchBytes(url, referer, userAgent, null) ?: return null
        return runCatching { bytes.toString(Charsets.UTF_8) }.getOrNull()
    }

    private fun fetchBytes(
        url: String,
        referer: String,
        userAgent: String?,
        range: String?
    ): ByteArray? {
        val builder = Request.Builder().url(url).get()
        if (referer.isNotBlank()) builder.header("Referer", referer)
        builder.header("User-Agent", userAgent?.takeIf { it.isNotBlank() } ?: DEFAULT_USER_AGENT)
        if (range != null) builder.header("Range", range)
        runCatching {
            CookieManager.getInstance().getCookie(url)?.takeIf { it.isNotBlank() }?.let {
                builder.header("Cookie", it)
            }
        }
        return runCatching {
            client.newCall(builder.build()).execute().use { response ->
                if (!response.isSuccessful) return@use null
                response.body?.bytes()
            }
        }.getOrNull()
    }

    private fun resolve(base: String, reference: String): String? {
        return runCatching { URI(base).resolve(reference.trim()).toString() }
            .getOrNull()
            ?.takeIf { it.startsWith("http") }
    }

    companion object {
        private const val DEFAULT_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/122.0.0.0 Mobile Safari/537.36"

        fun isHlsUrl(url: String): Boolean {
            val path = runCatching { URI(url).path }.getOrNull().orEmpty()
            return path.endsWith(".m3u8", ignoreCase = true) ||
                url.substringBefore('?').endsWith(".m3u8", ignoreCase = true)
        }

        fun suggestedExtension(plan: Plan): String = plan.outputExtension

        fun md5(value: String): String {
            val digest = MessageDigest.getInstance("MD5").digest(value.toByteArray())
            return digest.joinToString("") { "%02x".format(it) }
        }
    }
}
