package com.download.manager.padm.download.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response

/**
 * Resolves the real size of a remote file before the download starts.
 *
 * A plain HEAD request is not enough: many file hosts reject HEAD, answer with
 * a redirect/challenge page, or omit Content-Length. The probe therefore:
 *
 *  1. tries HEAD and uses Content-Length / Content-Disposition when available,
 *  2. falls back to `GET Range: bytes=0-0` and reads the total from
 *     `Content-Range` (some servers answer 416 with `bytes * /TOTAL`),
 *  3. accepts a plain 200 response's Content-Length when the server ignores Range.
 *
 * Only one byte of body is consumed, so probing a multi-gigabyte file is cheap.
 */
object RemoteFileProbe {

    data class Result(
        val totalBytes: Long = -1L,
        val contentType: String? = null,
        val contentDisposition: String? = null,
        val supportsRange: Boolean = false,
        val statusCode: Int = 0,
        val finalUrl: String? = null
    )

    suspend fun probe(
        client: OkHttpClient,
        url: String,
        userAgent: String? = null,
        referer: String? = null
    ): Result = withContext(Dispatchers.IO) {
        var contentType: String? = null
        var contentDisposition: String? = null
        var totalBytes = -1L
        var supportsRange = false
        var statusCode = 0
        var finalUrl: String? = null

        fun request(head: Boolean, range: String?): Response? {
            val builder = Request.Builder()
                .url(url)
                .header("Accept", "*/*")
                .header("Accept-Language", "en-US,en;q=0.9")
                // Without this OkHttp advertises gzip and a compressed response
                // can hide the real file length.
                .header("Accept-Encoding", "identity")
            if (!userAgent.isNullOrBlank()) builder.header("User-Agent", userAgent)
            if (!referer.isNullOrBlank()) builder.header("Referer", referer)
            if (head) builder.head() else builder.get()
            if (range != null) builder.header("Range", range)
            return try {
                client.newCall(builder.build()).execute()
            } catch (_: Exception) {
                null
            }
        }

        request(head = true, range = null)?.use { response ->
            statusCode = response.code
            finalUrl = response.request.url.toString()
            if (response.isSuccessful) {
                contentType = response.header("Content-Type")
                contentDisposition = response.header("Content-Disposition")
                supportsRange = response.header("Accept-Ranges")?.equals("bytes", true) == true
                totalBytes = response.header("Content-Length")?.toLongOrNull() ?: -1L
            }
        }

        if (totalBytes <= 0L) {
            request(head = false, range = "bytes=0-0")?.use { response ->
                statusCode = response.code
                finalUrl = response.request.url.toString()
                val contentRange = response.header("Content-Range")
                when {
                    response.code == 206 -> {
                        supportsRange = true
                        contentType = response.header("Content-Type") ?: contentType
                        contentDisposition = response.header("Content-Disposition") ?: contentDisposition
                        totalBytes = contentRange?.substringAfterLast('/')?.toLongOrNull() ?: -1L
                        // Drain the single requested byte so the connection can
                        // be reused; ignore servers that send more than one.
                        runCatching { response.body?.byteStream()?.read() }
                    }
                    response.code == 416 -> {
                        // bytes */TOTAL is a valid answer when 0-0 is not satisfiable.
                        supportsRange = true
                        totalBytes = contentRange?.substringAfterLast('/')?.toLongOrNull() ?: -1L
                    }
                    response.isSuccessful -> {
                        contentType = response.header("Content-Type") ?: contentType
                        contentDisposition = response.header("Content-Disposition") ?: contentDisposition
                        totalBytes = response.header("Content-Length")?.toLongOrNull() ?: -1L
                        supportsRange = response.header("Accept-Ranges")?.equals("bytes", true) == true
                    }
                }
            }
        }

        Result(
            totalBytes = if (totalBytes > 0L) totalBytes else -1L,
            contentType = contentType,
            contentDisposition = contentDisposition,
            supportsRange = supportsRange,
            statusCode = statusCode,
            finalUrl = finalUrl
        )
    }
}
