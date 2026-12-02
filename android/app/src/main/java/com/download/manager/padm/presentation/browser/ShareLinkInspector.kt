package com.download.manager.padm.presentation.browser

import android.net.Uri
import com.download.manager.padm.data.remote.NetworkModule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.util.concurrent.TimeUnit

data class SharedLinkProbe(
    val downloadable: Boolean,
    val fileName: String?,
    val mimeType: String?
)

/**
 * Heuristics used by the external share popup to decide whether a link should
 * offer a download action or send the user into the full browser.
 */
object ShareLinkInspector {

    private val downloadExtensions = setOf(
        "apk", "xapk", "apks", "apkm", "aab", "zip", "rar", "7z", "tar", "gz",
        "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "epub",
        "exe", "msi", "iso", "mp3", "m4a", "wav", "ogg", "flac",
        "mp4", "mkv", "avi", "mov", "webm", "jpg", "jpeg", "png", "gif", "webp"
    )

    private val downloadMimeTypes = setOf(
        "application/octet-stream",
        "application/zip",
        "application/x-zip-compressed",
        "application/x-rar-compressed",
        "application/x-7z-compressed",
        "application/x-tar",
        "application/gzip",
        "application/x-iso9660-image",
        "application/pdf",
        "application/epub+zip",
        "application/vnd.android.package-archive",
        "application/msword",
        "application/vnd.ms-excel",
        "application/vnd.ms-powerpoint",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        "application/vnd.openxmlformats-officedocument.presentationml.presentation"
    )

    private val fileNameStarRegex = Regex("""filename\*\s*=\s*([^;]+)""", RegexOption.IGNORE_CASE)
    private val fileNameRegex = Regex("""filename\s*=\s*("([^"]*)"|([^;]*))""", RegexOption.IGNORE_CASE)

    fun looksLikeDownload(url: String): Boolean {
        val path = runCatching { Uri.parse(url).path }.getOrNull().orEmpty()
        val extension = path.substringAfterLast('.', "").lowercase()
        return extension in downloadExtensions
    }

    fun fileNameFromUrl(url: String): String {
        val segment = runCatching {
            Uri.parse(url).pathSegments.lastOrNull()
        }.getOrNull()
        val decoded = segment
            ?.let { runCatching { Uri.decode(it) }.getOrDefault(it) }
            ?.trim()
            .orEmpty()
        return sanitizeFileName(decoded).ifBlank { "download_${System.currentTimeMillis()}" }
    }

    fun fileNameFromDisposition(contentDisposition: String?): String? {
        if (contentDisposition.isNullOrBlank()) return null

        fileNameStarRegex.find(contentDisposition)?.groupValues?.getOrNull(1)?.let { raw ->
            val value = raw.trim().trim('"')
            val encoded = value.substringAfter("''", value)
            val decoded = runCatching { java.net.URLDecoder.decode(encoded, "UTF-8") }
                .getOrDefault(encoded)
            return sanitizeFileName(decoded).ifBlank { null }
        }

        fileNameRegex.find(contentDisposition)?.let { match ->
            val raw = match.groupValues[2].ifBlank { match.groupValues[3] }
            val decoded = runCatching { Uri.decode(raw.trim()) }.getOrDefault(raw.trim())
            return sanitizeFileName(decoded).ifBlank { null }
        }

        return null
    }

    /**
     * Uses a short HEAD request to inspect Content-Type / Content-Disposition.
     * Returns null when the server cannot be reached or rejects HEAD.
     */
    suspend fun probe(url: String): SharedLinkProbe? = withContext(Dispatchers.IO) {
        if (!url.startsWith("http://") && !url.startsWith("https://")) {
            return@withContext null
        }

        val client = NetworkModule.getClient().newBuilder()
            .connectTimeout(3, TimeUnit.SECONDS)
            .readTimeout(3, TimeUnit.SECONDS)
            .callTimeout(4, TimeUnit.SECONDS)
            .build()

        runCatching {
            val request = Request.Builder()
                .url(url)
                .head()
                .header("Accept", "*/*")
                .build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null

                val mimeType = response.header("Content-Type")
                    ?.substringBefore(';')
                    ?.trim()
                    ?.lowercase()
                val disposition = response.header("Content-Disposition")
                val dispositionName = fileNameFromDisposition(disposition)
                val extension = dispositionName
                    ?.substringAfterLast('.', "")
                    ?.lowercase()

                val attachment = disposition?.contains("attachment", ignoreCase = true) == true
                val downloadable = attachment ||
                    isDownloadableMime(mimeType) ||
                    extension in downloadExtensions

                SharedLinkProbe(
                    downloadable = downloadable,
                    fileName = dispositionName,
                    mimeType = mimeType
                )
            }
        }.getOrNull()
    }

    private fun isDownloadableMime(mimeType: String?): Boolean {
        if (mimeType.isNullOrBlank()) return false
        if (mimeType.startsWith("audio/") ||
            mimeType.startsWith("video/") ||
            mimeType.startsWith("image/")
        ) {
            return true
        }
        if (mimeType in downloadMimeTypes) return true
        if (mimeType.startsWith("application/vnd.") &&
            (mimeType.contains(".ms-") ||
                mimeType.contains("openxmlformats") ||
                mimeType.contains("android.package"))
        ) {
            return true
        }
        return false
    }

    private fun sanitizeFileName(name: String): String {
        return name
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .replace(Regex("[\\r\\n\\t]"), " ")
            .trim()
            .trim('.')
            .take(180)
    }
}
