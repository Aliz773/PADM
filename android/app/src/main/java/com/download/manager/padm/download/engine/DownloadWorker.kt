package com.download.manager.padm.download.engine

import android.util.Log
import com.download.manager.padm.domain.model.DownloadChunk
import com.download.manager.padm.domain.model.DownloadStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.InputStream
import java.io.RandomAccessFile

/** A response that is definitively not the requested file (e.g. an HTML page). */
class DownloadValidationException(message: String) : Exception(message)

class DownloadWorker(
    private val client: OkHttpClient,
    private val chunk: DownloadChunk,
    private val url: String,
    private val filePath: String,
    private val speedLimitBytesPerSec: Long = 0L,
    private val userAgent: String? = null,
    private val referer: String? = null,
    private val allowHtml: Boolean = false,
    private val htmlRejectionMessage: String = "The server sent a web page instead of a file",
    private val onTotalBytes: suspend (Long) -> Unit = {},
    private val onProgress: suspend (Long) -> Unit
) {
    suspend fun download(): DownloadStatus = withContext(Dispatchers.IO) {
        val rangeStart = chunk.startByte + chunk.downloadedBytes
        val rangeHeader = if (chunk.endByte == -1L) {
            "bytes=$rangeStart-"
        } else {
            "bytes=$rangeStart-${chunk.endByte}"
        }

        val request = Request.Builder()
            .url(url)
            .addHeader("Range", rangeHeader)
            .addHeader("Accept", "*/*")
            .addHeader("Accept-Encoding", "identity")
            .apply {
                if (!userAgent.isNullOrBlank()) header("User-Agent", userAgent)
                if (!referer.isNullOrBlank()) header("Referer", referer)
            }
            .build()

        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    Log.w(TAG, "HTTP ${response.code} for range $rangeHeader")
                    return@withContext DownloadStatus.FAILED
                }

                // A ranged request MUST be answered with 206. Otherwise the server
                // ignored Range and would write the whole file into every chunk,
                // corrupting the output.
                val expectsPartial = rangeStart > 0 || chunk.endByte != -1L
                if (expectsPartial && response.code != 206) {
                    Log.e(TAG, "Server ignored Range header (HTTP ${response.code}); aborting to avoid corruption")
                    return@withContext DownloadStatus.FAILED
                }

                val body = response.body ?: return@withContext DownloadStatus.FAILED

                // A page saved as an .apk is the classic "300 KB corrupt APK"
                // symptom on file hosts. Reject it before writing a single byte.
                val contentType = response.header("Content-Type")
                    ?.substringBefore(';')
                    ?.trim()
                    ?.lowercase()
                if (!allowHtml && DownloadContentInspector.isHtmlContentType(contentType)) {
                    Log.e(TAG, "Rejecting HTML response for $url (Content-Type: $contentType)")
                    throw DownloadValidationException(htmlRejectionMessage)
                }

                // A HEAD probe can be blocked while the real GET works. Report
                // the authoritative size from this response so the UI stops
                // showing "unknown size" for the rest of the transfer.
                val reportedTotal = totalBytesFrom(response, rangeStart)
                if (reportedTotal > 0L) onTotalBytes(reportedTotal)

                // Bytes we expect to write for this chunk (unknown for streaming responses).
                val expectedBytes: Long = when {
                    chunk.endByte >= 0 -> chunk.endByte - rangeStart + 1
                    response.code == 206 -> body.contentLength()
                    else -> -1L
                }

                val written = saveToFile(
                    inputStream = body.byteStream(),
                    expectedBytes = expectedBytes,
                    sniffHtml = !allowHtml && (chunk.startByte + chunk.downloadedBytes) == 0L
                )
                if (expectedBytes > 0 && written < expectedBytes) {
                    Log.w(TAG, "Premature end of stream: got $written of $expectedBytes bytes")
                    return@withContext DownloadStatus.FAILED
                }
                DownloadStatus.COMPLETED
            }
        } catch (e: DownloadValidationException) {
            throw e
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Log.w(TAG, "Chunk download failed", e)
            DownloadStatus.FAILED
        }
    }

    /**
     * Returns the full resource size from a download response, or -1 when the
     * server does not expose it. `Content-Range` is authoritative for 206/416;
     * a plain 200 response's Content-Length is the whole file.
     */
    private fun totalBytesFrom(response: Response, rangeStart: Long): Long {
        response.header("Content-Range")
            ?.substringAfterLast('/')
            ?.toLongOrNull()
            ?.takeIf { it > 0L }
            ?.let { return it }

        if (response.code == 200) {
            return response.body?.contentLength()?.takeIf { it > 0L } ?: -1L
        }

        // Rare 206 without Content-Range: an open-ended range runs to EOF, so
        // start + partial length is the full size.
        if (response.code == 206 && chunk.endByte == -1L) {
            val partial = response.body?.contentLength() ?: -1L
            if (partial > 0L) return rangeStart + partial
        }
        return -1L
    }

    private suspend fun saveToFile(
        inputStream: InputStream,
        expectedBytes: Long,
        sniffHtml: Boolean
    ): Long {
        val file = File(filePath)
        file.parentFile?.mkdirs()

        RandomAccessFile(file, "rw").use { raf ->
            raf.seek(chunk.startByte + chunk.downloadedBytes)
            val buffer = ByteArray(65536) // 64KB buffer
            var bytesRead: Int
            var totalRead = 0L
            val runStartedAt = System.currentTimeMillis()

            // Some hosts label an HTML landing page as application/octet-stream,
            // so a Content-Type check alone is not enough. Peek at the first
            // bytes of a file starting at offset zero and reject obvious HTML.
            if (sniffHtml) {
                val prefixLimit = when {
                    expectedBytes in 1..512L -> expectedBytes.toInt()
                    else -> 512
                }
                val prefix = ByteArray(prefixLimit)
                var prefixLen = 0
                while (prefixLen < prefixLimit) {
                    val read = inputStream.read(prefix, prefixLen, prefixLimit - prefixLen)
                    if (read == -1) break
                    prefixLen += read
                }
                if (DownloadContentInspector.looksLikeHtml(prefix, prefixLen)) {
                    Log.e(TAG, "Rejecting HTML body disguised as a file for $url")
                    throw DownloadValidationException(htmlRejectionMessage)
                }
                if (prefixLen > 0) {
                    raf.write(prefix, 0, prefixLen)
                    totalRead += prefixLen
                    onProgress(prefixLen.toLong())
                }
            }

            while (true) {
                currentCoroutineContext().ensureActive()
                val remaining = when {
                    expectedBytes > 0 -> expectedBytes - totalRead
                    chunk.endByte >= 0 -> chunk.endByte - (chunk.startByte + chunk.downloadedBytes) + 1 - totalRead
                    else -> buffer.size.toLong()
                }

                if (remaining <= 0) break

                val toRead = if (remaining < buffer.size) remaining.toInt() else buffer.size
                bytesRead = inputStream.read(buffer, 0, toRead)

                if (bytesRead == -1) break

                raf.write(buffer, 0, bytesRead)
                totalRead += bytesRead
                onProgress(bytesRead.toLong())

                if (speedLimitBytesPerSec > 0) throttle(runStartedAt, totalRead)
            }
            return totalRead
        }
    }

    /**
     * Keeps the average transfer rate around [speedLimitBytesPerSec] by sleeping
     * whenever we are ahead of the allowed budget.
     */
    private suspend fun throttle(runStartedAt: Long, totalRead: Long) {
        val allowedElapsedMs = totalRead * 1000L / speedLimitBytesPerSec
        val actualElapsedMs = System.currentTimeMillis() - runStartedAt
        val delayMs = allowedElapsedMs - actualElapsedMs
        if (delayMs > 0) delay(delayMs.coerceAtMost(1000L))
    }

    companion object {
        private const val TAG = "DownloadWorker"
    }
}
