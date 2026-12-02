package com.download.manager.padm.download.engine

import android.app.Activity
import android.app.PendingIntent
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.content.FileProvider
import com.download.manager.padm.R
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream

/**
 * Installs single APKs and split packages (XAPK / APKS / APKM) through Android's
 * own PackageInstaller. Everything the user downloads is handed to the system
 * installer, so no third-party installer app is required.
 *
 * Archive installs are streamed on a worker thread because XAPK/APKS files are
 * often hundreds of megabytes; doing that on the main thread would freeze (or
 * ANR) the app.
 */
object PackageInstallerHelper {

    private const val APK_MIME = "application/vnd.android.package-archive"
    private const val INSTALL_ACTION = "com.download.manager.padm.INSTALL_RESULT"

    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }

    fun installApk(context: Context, file: File) {
        val appContext = context.applicationContext

        if (!file.exists() || file.length() == 0L) {
            toast(appContext, R.string.file_not_found)
            return
        }

        if (!hasInstallPermission(context)) {
            requestInstallPermission(context)
            return
        }

        when (file.extension.lowercase()) {
            "apk" -> installStandardApk(appContext, file)
            "xapk", "apks", "apkm" -> {
                toast(appContext, R.string.xapk_installing, Toast.LENGTH_SHORT)
                Thread {
                    installPackageArchive(appContext, file)
                }.apply {
                    name = "padm-split-installer"
                    isDaemon = true
                    start()
                }
            }
            "aab" -> {
                toast(appContext, R.string.aab_install_hint, Toast.LENGTH_LONG)
                openInSai(appContext)
            }
            else -> toast(
                appContext,
                appContext.getString(R.string.unsupported_package, file.extension),
                Toast.LENGTH_SHORT
            )
        }
    }

    /** True when Android allows this app to hand packages to the installer. */
    fun hasInstallPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return true
        return context.packageManager.canRequestPackageInstalls()
    }

    /**
     * Opens the per-app "install unknown apps" screen. When an Activity is
     * available we explain why first, otherwise we jump straight to settings.
     */
    fun requestInstallPermission(context: Context) {
        val openSettings = { openInstallSettings(context.applicationContext) }
        if (context is Activity && !context.isFinishing && !context.isDestroyed) {
            try {
                AlertDialog.Builder(context)
                    .setTitle(R.string.install_permission_title)
                    .setMessage(R.string.install_permission_message)
                    .setPositiveButton(R.string.install_permission_settings) { _, _ -> openSettings() }
                    .setNegativeButton(R.string.cancel, null)
                    .show()
                return
            } catch (_: Exception) {
                // Fall through to the settings screen.
            }
        }
        toast(context.applicationContext, R.string.install_permission_denied, Toast.LENGTH_LONG)
        openSettings()
    }

    private fun openInstallSettings(context: Context) {
        try {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (_: Exception) {
            toast(context, R.string.install_open_settings_failed)
        }
    }

    private fun installStandardApk(context: Context, file: File) {
        if (!isZipPackage(file) || !isReadableApk(context, file)) {
            toast(context, R.string.install_invalid_apk)
            return
        }

        val uri = try {
            FileProvider.getUriForFile(context, "${context.packageName}.provider", file)
        } catch (e: Exception) {
            toast(context, context.getString(R.string.install_error, e.message.orEmpty()))
            return
        }

        mainHandler.post {
            try {
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, APK_MIME)
                    clipData = ClipData.newRawUri("apk", uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            } catch (e: ActivityNotFoundException) {
                toast(context, context.getString(R.string.install_error, e.message.orEmpty()))
            } catch (e: Exception) {
                toast(context, context.getString(R.string.install_error, e.message.orEmpty()))
            }
        }
    }

    private fun installPackageArchive(context: Context, file: File) {
        if (!isZipPackage(file)) {
            toast(context, R.string.xapk_invalid)
            return
        }

        data class ArchiveEntry(val name: String, val size: Long)

        val entries = ArrayList<ArchiveEntry>()
        var hasObb = false
        try {
            ZipFile(file).use { zip ->
                val all = zip.entries().asSequence().filter { !it.isDirectory }.toList()
                all.forEach { entry ->
                    val lower = entry.name.lowercase()
                    if (lower.endsWith(".apk")) {
                        entries.add(ArchiveEntry(entry.name, entry.size.coerceAtLeast(0L)))
                    } else if (lower.endsWith(".obb")) {
                        hasObb = true
                    }
                }
            }
        } catch (_: Exception) {
            toast(context, R.string.xapk_invalid)
            return
        }

        if (entries.isEmpty()) {
            toast(context, R.string.xapk_no_apk)
            return
        }

        val sorted = entries.sortedWith(
            compareBy<ArchiveEntry> { baseApkRank(it.name) }
                .thenByDescending { it.size }
        )

        if (sorted.size == 1) {
            val extracted = extractEntry(context, file, sorted.first().name)
            if (extracted == null) {
                toast(context, R.string.xapk_invalid)
            } else {
                installStandardApk(context, extracted)
            }
            return
        }

        val installer = context.packageManager.packageInstaller
        var sessionId = -1
        var committed = false
        try {
            val totalSize = sorted.sumOf { it.size }
            val params = PackageInstaller.SessionParams(
                PackageInstaller.SessionParams.MODE_FULL_INSTALL
            ).apply {
                setSize(totalSize)
            }
            sessionId = installer.createSession(params)

            installer.openSession(sessionId).use { session ->
                val usedNames = HashSet<String>()
                ZipFile(file).use { zip ->
                    sorted.forEachIndexed { index, entry ->
                        val zipEntry = zip.getEntry(entry.name) ?: return@forEachIndexed
                        var sessionName = uniqueSessionName(entry.name, index)
                        if (!usedNames.add(sessionName)) {
                            sessionName = "${index}_$sessionName"
                            usedNames.add(sessionName)
                        }
                        zip.getInputStream(zipEntry).use { input ->
                            session.openWrite(sessionName, 0, zipEntry.size.coerceAtLeast(0L)).use { output ->
                                input.copyTo(output, DEFAULT_BUFFER_SIZE)
                                session.fsync(output)
                            }
                        }
                    }
                }

                val resultIntent = Intent(context, InstallResultReceiver::class.java).apply {
                    action = INSTALL_ACTION
                    setPackage(context.packageName)
                }
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
                val pendingIntent = PendingIntent.getBroadcast(context, sessionId, resultIntent, flags)
                session.commit(pendingIntent.intentSender)
                committed = true
            }

            if (hasObb) {
                toast(context, R.string.xapk_obb_note, Toast.LENGTH_LONG)
            }
        } catch (_: SecurityException) {
            requestInstallPermissionFromBackground(context)
        } catch (e: Exception) {
            toast(context, context.getString(R.string.install_split_error, e.message.orEmpty()), Toast.LENGTH_LONG)
        } finally {
            if (!committed && sessionId != -1) {
                runCatching { installer.abandonSession(sessionId) }
            }
        }
    }

    /** The settings redirect needs a main-thread context; the archive work is on a worker. */
    private fun requestInstallPermissionFromBackground(context: Context) {
        mainHandler.post { requestInstallPermission(context) }
    }

    private fun extractEntry(context: Context, archive: File, entryName: String): File? {
        return try {
            val dir = File(context.cacheDir, "install").apply { mkdirs() }
            val name = entryName.substringAfterLast('/').ifBlank { "package.apk" }
            val target = File(dir, "${System.currentTimeMillis()}_$name")
            ZipInputStream(FileInputStream(archive)).use { zip ->
                var current: ZipEntry? = zip.nextEntry
                while (current != null) {
                    if (!current.isDirectory && current.name == entryName) {
                        FileOutputStream(target).use { output ->
                            zip.copyTo(output, DEFAULT_BUFFER_SIZE)
                        }
                        break
                    }
                    zip.closeEntry()
                    current = zip.nextEntry
                }
            }
            if (target.exists() && target.length() > 0L) target else null
        } catch (_: Exception) {
            null
        }
    }

    private fun uniqueSessionName(entryName: String, index: Int): String {
        val base = entryName.substringAfterLast('/')
            .replace(Regex("[^A-Za-z0-9._-]"), "_")
            .ifBlank { "split-$index.apk" }
        return if (base.endsWith(".apk", ignoreCase = true)) base else "$base.apk"
    }

    private fun baseApkRank(name: String): Int {
        val fileName = name.substringAfterLast('/').lowercase()
        return when {
            fileName == "base.apk" -> 0
            fileName.startsWith("base-") || fileName.startsWith("base_") -> 1
            !fileName.startsWith("split") && !fileName.startsWith("config.") -> 2
            else -> 3
        }
    }

    private fun isReadableApk(context: Context, file: File): Boolean {
        return try {
            context.packageManager.getPackageArchiveInfo(file.absolutePath, 0) != null
        } catch (_: Exception) {
            false
        }
    }

    private fun isZipPackage(file: File): Boolean {
        return try {
            FileInputStream(file).use { input ->
                val header = ByteArray(2)
                input.read(header) == 2 && header[0] == 'P'.code.toByte() && header[1] == 'K'.code.toByte()
            }
        } catch (_: IOException) {
            false
        }
    }

    private fun openInSai(context: Context) {
        mainHandler.post {
            try {
                val intent = context.packageManager.getLaunchIntentForPackage("com.aefyr.sai")
                if (intent != null) {
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(intent)
                } else {
                    val marketIntent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=com.aefyr.sai"))
                    marketIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(marketIntent)
                }
            } catch (_: Exception) {
                toast(context, R.string.aab_install_hint, Toast.LENGTH_LONG)
            }
        }
    }

    private fun toast(context: Context, resId: Int, duration: Int = Toast.LENGTH_SHORT) {
        toast(context, context.getString(resId), duration)
    }

    private fun toast(context: Context, text: String, duration: Int = Toast.LENGTH_SHORT) {
        mainHandler.post {
            try {
                Toast.makeText(context.applicationContext, text, duration).show()
            } catch (_: Exception) {
                // The process may be shutting down; nothing useful to do.
            }
        }
    }
}
