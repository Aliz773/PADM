package com.download.manager.padm.download.engine

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.DocumentsContract
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.content.FileProvider
import com.download.manager.padm.R
import com.download.manager.padm.domain.model.Download
import java.io.File

object DownloadActions {

    fun openFile(context: Context, download: Download) {
        val path = getCleanPath(download.filePath)
        if (download.filePath.startsWith("content://")) {
            val uri = Uri.parse(download.filePath)
            val extension = download.fileName.substringAfterLast('.', "").lowercase()
            if (extension in listOf("apk", "xapk", "apks", "apkm", "aab")) {
                install(context, download)
                return
            }
            try {
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, download.mimeType ?: "application/octet-stream")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            } catch (e: Exception) {
                Toast.makeText(context, R.string.no_app_to_open, Toast.LENGTH_SHORT).show()
            }
            return
        }
        
        val file = File(path)
        if (!file.exists()) {
            Toast.makeText(context, R.string.file_not_found, Toast.LENGTH_SHORT).show()
            return
        }

        val extension = file.extension.lowercase()
        if (extension in listOf("apk", "xapk", "apks", "apkm", "aab")) {
            PackageInstallerHelper.installApk(context, file)
            return
        }

        try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, download.mimeType ?: "application/octet-stream")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(context, R.string.no_app_to_open, Toast.LENGTH_SHORT).show()
        }
    }

    fun shareFile(context: Context, download: Download) {
        try {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = download.mimeType ?: "*/*"
                if (download.filePath.startsWith("content://")) {
                    putExtra(Intent.EXTRA_STREAM, Uri.parse(download.filePath))
                } else {
                    val file = File(getCleanPath(download.filePath))
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", file)
                    putExtra(Intent.EXTRA_STREAM, uri)
                }
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, context.getString(R.string.share)))
        } catch (e: Exception) {
            Toast.makeText(context, R.string.cannot_share_file, Toast.LENGTH_SHORT).show()
        }
    }

    fun openFolder(context: Context, download: Download) {
        val path = getCleanPath(download.filePath)
        val file = File(path)
        val parent = file.parentFile
        
        var success = false
        if (parent != null && parent.exists()) {
            try {
                // Try opening the specific folder using FileProvider
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", parent)
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "resource/folder")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                success = true
            } catch (e: Exception) {
                // Fallback
            }
        }

        if (!success) {
            try {
                // Fallback to primary Download folder using ACTION_OPEN_DOCUMENT_TREE
                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
                    val downloadUri = Uri.parse("content://com.android.externalstorage.documents/document/primary%3ADownload")
                    putExtra(DocumentsContract.EXTRA_INITIAL_URI, downloadUri)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            } catch (e: Exception) {
                Toast.makeText(context, R.string.cannot_open_folder, Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun redownload(context: Context, download: Download, onConfirm: (action: String) -> Unit) {
        AlertDialog.Builder(context)
            .setTitle(context.getString(R.string.redownload_option))
            .setMessage(context.getString(R.string.redownload_message, download.fileName))
            .setPositiveButton(context.getString(R.string.replace)) { _, _ -> onConfirm("REPLACE") }
            .setNeutralButton(context.getString(R.string.rename)) { _, _ -> onConfirm("RENAME") }
            .setNegativeButton(context.getString(R.string.cancel)) { dialog, _ -> 
                dialog.dismiss()
                onConfirm("CANCEL")
            }
            .show()
    }

    fun install(context: Context, download: Download) {
        if (download.filePath.startsWith("content://")) {
            val appContext = context.applicationContext
            // Copying a package out of MediaStore can take seconds; keep it
            // off the main thread so the UI and notification actions stay alive.
            Thread {
                val cached = copyToCache(appContext, Uri.parse(download.filePath), download.fileName)
                Handler(Looper.getMainLooper()).post {
                    if (cached != null) {
                        PackageInstallerHelper.installApk(context, cached)
                    } else {
                        Toast.makeText(context, R.string.file_not_found_install, Toast.LENGTH_SHORT).show()
                    }
                }
            }.apply {
                name = "padm-package-copy"
                isDaemon = true
                start()
            }
            return
        }
        val path = getCleanPath(download.filePath)
        val file = File(path)
        if (file.exists()) {
            PackageInstallerHelper.installApk(context, file)
        } else {
            Toast.makeText(context, R.string.file_not_found_install, Toast.LENGTH_SHORT).show()
        }
    }

    /** Copies a content:// document into the app cache so it can be handed to the installer. */
    private fun copyToCache(context: Context, uri: Uri, fileName: String): File? {
        return try {
            val dir = File(context.cacheDir, "install").apply { mkdirs() }
            var safeName = fileName.substringAfterLast('/').ifBlank { "package.apk" }
            if (!safeName.contains('.')) safeName = "$safeName.apk"
            // Avoid reusing a half-written file from an earlier failed install.
            val target = File(dir, "${System.currentTimeMillis()}_$safeName")
            context.contentResolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            } ?: return null
            if (target.exists() && target.length() > 0L) target else null
        } catch (_: Exception) {
            null
        }
    }

    private fun getCleanPath(path: String): String {
        return if (path.startsWith("file://")) path.substring(7) else path
    }
}
