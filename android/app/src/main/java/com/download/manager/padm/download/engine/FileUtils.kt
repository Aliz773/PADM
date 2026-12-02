package com.download.manager.padm.download.engine

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import com.download.manager.padm.domain.model.Download
import java.io.File
import java.net.URLDecoder
import java.security.MessageDigest
import java.util.Locale
import java.util.regex.Pattern

object FileUtils {
    enum class FileCategory(val folderName: String) {
        COMPRESSED("Compressed"),
        APPS("Apps"),
        IMAGES("Images"),
        AUDIO("Audio"),
        VIDEO("Video"),
        DOCUMENTS("Documents"),
        OTHER("Other")
    }

    fun getFilenameFromResponse(url: String, contentDisposition: String?, contentType: String?): String {
        var filename: String? = null

        // 1. Try Content-Disposition header (RFC 5987, etc.)
        if (!contentDisposition.isNullOrBlank()) {
            filename = parseContentDisposition(contentDisposition)
        }

        // 2. Try URL path segments
        if (filename.isNullOrBlank()) {
            filename = getFilenameFromUrl(url)
        }

        // 3. Fallback to default name if still null
        if (filename.isNullOrBlank()) {
            filename = "download_" + System.currentTimeMillis()
            if (!contentType.isNullOrBlank()) {
                val extension = MimeTypeMap.getSingleton().getExtensionFromMimeType(contentType)
                if (!extension.isNullOrBlank()) {
                    filename += ".$extension"
                }
            }
        }

        return sanitizeFilename(filename!!)
    }

    private fun parseContentDisposition(contentDisposition: String): String? {
        try {
            // RFC 5987: filename*=UTF-8''...
            val rfc5987Pattern = Pattern.compile("filename\\*\\s*=\\s*([^']*)'([^']*)'\"?([^\"]*)\"?", Pattern.CASE_INSENSITIVE)
            val rfcMatcher = rfc5987Pattern.matcher(contentDisposition)
            if (rfcMatcher.find()) {
                val charset = rfcMatcher.group(1)
                val encodedFilename = rfcMatcher.group(3)
                if (!encodedFilename.isNullOrBlank()) {
                    return URLDecoder.decode(encodedFilename, if (charset.isNullOrBlank()) "UTF-8" else charset)
                }
            }

            // Standard filename="..."
            val filenamePattern = Pattern.compile("filename\\s*=\\s*\"?([^\";]*)\"?", Pattern.CASE_INSENSITIVE)
            val matcher = filenamePattern.matcher(contentDisposition)
            if (matcher.find()) {
                return matcher.group(1)
            }
        } catch (e: Exception) {
            // Ignore parsing errors
        }
        return null
    }

    private fun getFilenameFromUrl(url: String): String? {
        try {
            val uri = Uri.parse(url)
            val lastPathSegment = uri.lastPathSegment
            if (!lastPathSegment.isNullOrBlank()) {
                return URLDecoder.decode(lastPathSegment, "UTF-8")
            }
        } catch (e: Exception) {
            // Ignore decoding errors
        }
        return null
    }

    private fun sanitizeFilename(filename: String): String {
        return filename.replace("[\\\\/:*?\"<>|]".toRegex(), "_")
    }

    fun getCategory(mimeType: String?, fileName: String): FileCategory {
        val ext = fileName.substringAfterLast(".", "").lowercase()
        if (mimeType != null) {
            val mime = mimeType.lowercase()
            when {
                mime.startsWith("image/") -> return FileCategory.IMAGES
                mime.startsWith("audio/") -> return FileCategory.AUDIO
                mime.startsWith("video/") -> return FileCategory.VIDEO
                mime.contains("zip") || mime.contains("rar") || mime.contains("tar") || mime.contains("archive") || mime.contains("7z") -> return FileCategory.COMPRESSED
                mime.contains("android.package-archive") || ext == "apk" -> return FileCategory.APPS
                mime.contains("pdf") || mime.contains("document") || mime.contains("excel") || mime.contains("powerpoint") || mime.contains("word") || ext in listOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt") -> return FileCategory.DOCUMENTS
            }
        }
        when (ext) {
            "zip", "rar", "7z", "tar", "gz", "bz2" -> return FileCategory.COMPRESSED
            "apk", "exe", "dmg" -> return FileCategory.APPS
            "jpg", "jpeg", "png", "gif", "webp", "bmp", "svg" -> return FileCategory.IMAGES
            "mp3", "wav", "ogg", "flac", "m4a", "aac" -> return FileCategory.AUDIO
            "mp4", "mkv", "avi", "mov", "wmv", "flv", "webm" -> return FileCategory.VIDEO
            "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "csv" -> return FileCategory.DOCUMENTS
            else -> return FileCategory.OTHER
        }
    }

    fun getCategoryFolder(mimeType: String?, fileName: String): String {
        return "PADM/${getCategory(mimeType, fileName).folderName}"
    }

    fun extensionForMime(mimeType: String?): String? {
        if (mimeType.isNullOrBlank()) return null
        return MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType)
    }

    fun moveToPublicDownloads(context: Context, sourceFile: File, fileName: String, mimeType: String?, customBaseDir: String? = null): Uri? {
        try {
            val categorySubfolder = getCategoryFolder(mimeType, fileName)
            val relativePath = if (customBaseDir != null) {
                if (customBaseDir.contains(Environment.DIRECTORY_DOWNLOADS)) {
                    "$customBaseDir/$categorySubfolder"
                } else {
                    "${Environment.DIRECTORY_DOWNLOADS}/$categorySubfolder"
                }
            } else {
                "${Environment.DIRECTORY_DOWNLOADS}/$categorySubfolder"
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val uniqueName = uniqueMediaStoreName(resolver, fileName)
                val contentValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, uniqueName)
                    put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)
                if (uri != null) {
                    try {
                        resolver.openOutputStream(uri)?.use { outputStream ->
                            sourceFile.inputStream().use { inputStream ->
                                inputStream.copyTo(outputStream)
                            }
                        } ?: throw IllegalStateException("Cannot open output stream")
                        resolver.update(
                            uri,
                            ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) },
                            null,
                            null
                        )
                        sourceFile.delete()
                        return uri
                    } catch (e: Exception) {
                        runCatching { resolver.delete(uri, null, null) }
                        return null
                    }
                }
            } else {
                val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                val targetDir = File(downloadsDir, categorySubfolder)
                if (!targetDir.exists()) targetDir.mkdirs()
                var destFile = File(targetDir, fileName)
                var index = 1
                val baseName = destFile.nameWithoutExtension
                val extension = destFile.extension
                while (destFile.exists()) {
                    val newName = if (extension.isNotEmpty()) "$baseName ($index).$extension" else "$baseName ($index)"
                    destFile = File(targetDir, newName)
                    index++
                }
                if (sourceFile.renameTo(destFile)) {
                    return Uri.fromFile(destFile)
                } else {
                    sourceFile.inputStream().use { input ->
                        destFile.outputStream().use { output ->
                            input.copyTo(output)
                        }
                    }
                    sourceFile.delete()
                    return Uri.fromFile(destFile)
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return null
    }

    /**
     * Writes the finished .part file to its final destination.
     * If the user picked a folder with SAF (content:// tree), the file is written there,
     * otherwise it goes to the public Downloads/PADM/<Category> folder.
     */
    fun finalizeToDestination(
        context: Context,
        sourceFile: File,
        fileName: String,
        mimeType: String?,
        customDirectory: String?
    ): Uri? {
        return if (!customDirectory.isNullOrBlank() && customDirectory.startsWith("content://")) {
            // If the SAF permission was revoked or the folder disappeared, fall back
            // to the public Downloads folder instead of failing the download.
            copyToDocumentTree(context, sourceFile, fileName, mimeType, customDirectory)
                ?: moveToPublicDownloads(context, sourceFile, fileName, mimeType)
        } else {
            moveToPublicDownloads(context, sourceFile, fileName, mimeType)
        }
    }

    private fun copyToDocumentTree(
        context: Context,
        sourceFile: File,
        fileName: String,
        mimeType: String?,
        treeUri: String
    ): Uri? {
        return try {
            val tree = androidx.documentfile.provider.DocumentFile.fromTreeUri(context, Uri.parse(treeUri))
                ?: return null
            if (!tree.canWrite()) return null

            val uniqueName = uniqueDocumentName(tree, fileName)
            val doc = tree.createFile(mimeType ?: "application/octet-stream", uniqueName)
                ?: return null

            try {
                context.contentResolver.openOutputStream(doc.uri)?.use { output ->
                    sourceFile.inputStream().use { input -> input.copyTo(output) }
                } ?: throw IllegalStateException("Cannot open output stream")
                sourceFile.delete()
                doc.uri
            } catch (e: Exception) {
                runCatching { doc.delete() }
                null
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun uniqueDocumentName(
        tree: androidx.documentfile.provider.DocumentFile,
        fileName: String
    ): String {
        val dot = fileName.lastIndexOf('.')
        val baseName = if (dot > 0) fileName.substring(0, dot) else fileName
        val extension = if (dot > 0) fileName.substring(dot) else ""
        var candidate = fileName
        var index = 1
        while (tree.findFile(candidate) != null) {
            candidate = "$baseName ($index)$extension"
            index++
        }
        return candidate
    }

    private fun uniqueMediaStoreName(resolver: android.content.ContentResolver, fileName: String): String {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return fileName

        val dot = fileName.lastIndexOf('.')
        val baseName = if (dot > 0) fileName.substring(0, dot) else fileName
        val extension = if (dot > 0) fileName.substring(dot) else ""
        var candidate = fileName
        var index = 1

        while (mediaStoreNameExists(resolver, candidate)) {
            candidate = "$baseName ($index)$extension"
            index++
        }
        return candidate
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.Q)
    private fun mediaStoreNameExists(resolver: android.content.ContentResolver, displayName: String): Boolean {
        return try {
            resolver.query(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                arrayOf(MediaStore.MediaColumns._ID),
                "${MediaStore.MediaColumns.DISPLAY_NAME} = ?",
                arrayOf(displayName),
                null
            )?.use { cursor -> cursor.moveToFirst() } ?: false
        } catch (e: Exception) {
            false
        }
    }

    /** Deletes the finished file (works with both file paths and content URIs). */
    fun deleteCompletedFile(context: Context, path: String) {
        try {
            if (path.startsWith("content://")) {
                context.contentResolver.delete(Uri.parse(path), null, null)
            } else {
                File(getCleanPath(path)).delete()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    /**
     * Deletes both the in-progress .part file and any final file belonging to a download.
     */
    fun deleteDownloadFiles(context: Context, download: Download) {
        val path = download.filePath
        if (path.startsWith("content://")) {
            deleteCompletedFile(context, path)
        } else {
            val clean = getCleanPath(path)
            runCatching { File(clean).delete() }
            runCatching { File("$clean.part").delete() }
        }
    }

    fun getCleanPath(path: String): String {
        return if (path.startsWith("file://")) path.substring(7) else path
    }

    fun getUriForFile(context: Context, file: File): Uri {
        return FileProvider.getUriForFile(context, "${context.packageName}.provider", file)
    }

    fun moveCompletedDownloadToCategory(context: Context, download: Download): Uri? {
        try {
            if (download.filePath.startsWith("content://")) {
                val sourceUri = Uri.parse(download.filePath)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val categorySubfolder = getCategoryFolder(download.mimeType, download.fileName)
                    val relativePath = "${Environment.DIRECTORY_DOWNLOADS}/$categorySubfolder"
                    val contentValues = ContentValues().apply {
                        put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                    }
                    context.contentResolver.update(sourceUri, contentValues, null, null)
                    return sourceUri
                }
            } else {
                val path = if (download.filePath.startsWith("file://")) download.filePath.substring(7) else download.filePath
                val sourceFile = File(path)
                if (sourceFile.exists()) {
                    return moveToPublicDownloads(context, sourceFile, download.fileName, download.mimeType)
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return null
    }

    fun formatSize(size: Long): String {
        if (size <= 0) return "0 B"
        val units = listOf("B", "KB", "MB", "GB", "TB")
        val digitGroups = (Math.log10(size.toDouble()) / Math.log10(1024.0)).toInt()
        return String.format(Locale.US, "%.2f %s", size / Math.pow(1024.0, digitGroups.toDouble()), units[digitGroups])
    }

    // ------------------------------------------------------------ checksums

    /** Algorithms we can auto-detect from a bare hex digest. */
    private val checksumAlgorithmsByLength = mapOf(
        32 to "MD5",
        40 to "SHA-1",
        56 to "SHA-224",
        64 to "SHA-256",
        96 to "SHA-384",
        128 to "SHA-512"
    )

    /**
     * Normalizes a user supplied checksum. Accepts "sha256:...", "sha-256:...",
     * "SHA256=...", bare hex and hex with separators (spaces, dashes, colons).
     */
    fun normalizeChecksum(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val withoutPrefix = raw.trim()
            .substringAfterLast(':')
            .substringAfterLast('=')
        val hex = withoutPrefix.filter { it.isLetterOrDigit() }.lowercase(Locale.US)
        return hex.ifBlank { null }
    }

    fun checksumAlgorithm(expected: String): String {
        val normalized = normalizeChecksum(expected) ?: return "SHA-256"
        return checksumAlgorithmsByLength[normalized.length] ?: "SHA-256"
    }

    /**
     * Computes the digest of a downloaded file and compares it with [expected].
     * [source] can be a plain filesystem path, a `file://` URI or a `content://` URI.
     *
     * Returns true when the digest matches, false when it does not, and true when
     * no usable checksum was supplied.
     */
    fun verifyChecksum(context: Context, source: String, expected: String?): Boolean {
        val normalizedExpected = normalizeChecksum(expected) ?: return true
        val actual = calculateChecksum(context, source, checksumAlgorithm(normalizedExpected))
            ?: return false
        return actual.equals(normalizedExpected, ignoreCase = true)
    }

    /** Returns the lowercase hex digest of [source], or null when it cannot be read. */
    fun calculateChecksum(context: Context, source: String, algorithm: String = "SHA-256"): String? {
        return try {
            val digest = MessageDigest.getInstance(algorithm)
            val input: java.io.InputStream? = when {
                source.startsWith("content://") ->
                    context.contentResolver.openInputStream(Uri.parse(source))
                else -> File(getCleanPath(source)).inputStream()
            }
            input.use { stream ->
                if (stream == null) return null
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    val read = stream.read(buffer)
                    if (read <= 0) break
                    digest.update(buffer, 0, read)
                }
            }
            digest.digest().joinToString("") { "%02x".format(it) }
        } catch (e: Exception) {
            null
        }
    }
}
