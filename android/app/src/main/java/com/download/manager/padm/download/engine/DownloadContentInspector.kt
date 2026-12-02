package com.download.manager.padm.download.engine

/**
 * Pure content checks shared by the download engine and its tests.
 *
 * File hosts sometimes answer a download request with their HTML landing page
 * (HTTP 200, often a few hundred kilobytes) instead of the real file. Saving
 * that page under an .apk name is what produced the tiny "corrupt APK"
 * downloads, so both the Content-Type header and the first bytes of the body
 * are inspected before anything is written.
 */
internal object DownloadContentInspector {

    private val HTML_LIKE_EXTENSIONS = listOf(
        ".html", ".htm", ".xhtml", ".mhtml", ".txt", ".md", ".xml",
        ".json", ".csv", ".log", ".srt", ".vtt"
    )

    /** True for targets that may legitimately contain HTML/XML. */
    fun allowsHtmlBody(fileName: String): Boolean {
        val lower = fileName.lowercase()
        return HTML_LIKE_EXTENSIONS.any { lower.endsWith(it) }
    }

    fun isHtmlContentType(contentType: String?): Boolean {
        val normalized = contentType
            ?.substringBefore(';')
            ?.trim()
            ?.lowercase()
            ?: return false
        return normalized == "text/html" || normalized == "application/xhtml+xml"
    }

    /**
     * Detects an HTML document in the first bytes of a response. Whitespace and
     * a UTF-8 BOM are ignored, and XML declarations followed by <html> count.
     */
    fun looksLikeHtml(bytes: ByteArray, length: Int): Boolean {
        if (length <= 0) return false
        val sample = bytes.decodeToString(0, minOf(length, 1024))
            .trimStart('\uFEFF', ' ', '\t', '\r', '\n')
            .lowercase()
        return sample.startsWith("<!doctype html") ||
            sample.startsWith("<html") ||
            sample.startsWith("<head") ||
            sample.startsWith("<body") ||
            (sample.startsWith("<?xml") && sample.contains("<html"))
    }
}
