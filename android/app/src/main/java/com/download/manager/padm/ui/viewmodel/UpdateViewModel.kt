package com.download.manager.padm.ui.viewmodel

import android.content.pm.PackageManager
import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.download.manager.padm.BuildConfig
import com.download.manager.padm.DownloadApplication
import com.download.manager.padm.R
import com.download.manager.padm.data.remote.GitHubReleaseAsset
import com.download.manager.padm.data.remote.GitHubReleaseChecker
import com.download.manager.padm.data.remote.GitHubReleaseException
import com.download.manager.padm.data.remote.NetworkModule
import com.download.manager.padm.download.engine.PackageInstallerHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.Locale

/**
 * Drives the in-app updater: GitHub release lookup, ABI-aware asset choice,
 * download with progress and hand-off to Android's package installer.
 *
 * The APK is downloaded with the same OkHttp stack as normal downloads, so the
 * user's proxy configuration applies automatically.
 */
class UpdateViewModel : ViewModel() {

    enum class Phase {
        IDLE,
        CHECKING,
        UP_TO_DATE,
        UPDATE_AVAILABLE,
        DOWNLOADING,
        READY,
        ERROR
    }

    data class UiState(
        val phase: Phase = Phase.IDLE,
        val latestVersion: String? = null,
        val releaseName: String? = null,
        val releaseNotes: String? = null,
        val releaseUrl: String? = null,
        val publishedAt: String? = null,
        val assetName: String? = null,
        val assetSize: Long = 0L,
        val updateAvailable: Boolean = false,
        val progress: Int = 0,
        val downloadedBytes: Long = 0L,
        val errorRes: Int? = null,
        val errorDetail: String? = null,
        val installReady: Boolean = false
    )

    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    private var selectedAsset: GitHubReleaseAsset? = null
    private var pendingFile: File? = null
    private var downloadJob: Job? = null
    private var lastCheckedAt = 0L

    private val app: DownloadApplication
        get() = DownloadApplication.instance

    /**
     * Checks the latest GitHub release. Repeated calls within five minutes are
     * ignored unless [force] is set, which keeps the unauthenticated GitHub
     * rate limit healthy while the About sheet is opened repeatedly.
     */
    fun checkForUpdates(force: Boolean = false) {
        if (downloadJob?.isActive == true) return
        if (_state.value.phase == Phase.CHECKING) return

        val now = System.currentTimeMillis()
        if (!force && lastCheckedAt > 0L && now - lastCheckedAt < 5 * 60_000L) return

        viewModelScope.launch {
            _state.update {
                it.copy(
                    phase = Phase.CHECKING,
                    errorRes = null,
                    errorDetail = null
                )
            }

            val result = GitHubReleaseChecker.fetchLatest()
            lastCheckedAt = System.currentTimeMillis()

            result.fold(
                onSuccess = { release ->
                    val newer = GitHubReleaseChecker.isNewer(
                        latest = release.versionName,
                        current = BuildConfig.VERSION_NAME
                    )
                    val asset = GitHubReleaseChecker.selectApkAsset(release)
                    selectedAsset = asset
                    pendingFile = null

                    _state.update {
                        it.copy(
                            phase = if (newer) Phase.UPDATE_AVAILABLE else Phase.UP_TO_DATE,
                            latestVersion = release.versionName,
                            releaseName = release.name,
                            releaseNotes = release.body,
                            releaseUrl = release.htmlUrl,
                            publishedAt = release.publishedAt,
                            assetName = asset?.name,
                            assetSize = asset?.size ?: 0L,
                            updateAvailable = newer,
                            progress = 0,
                            downloadedBytes = 0L,
                            installReady = false,
                            errorRes = null,
                            errorDetail = null
                        )
                    }
                },
                onFailure = { error ->
                    val reason = (error as? GitHubReleaseException)?.reason
                    val messageRes = when (reason) {
                        GitHubReleaseException.Reason.NOT_FOUND -> R.string.about_update_no_release
                        GitHubReleaseException.Reason.RATE_LIMITED -> R.string.about_update_rate_limited
                        else -> R.string.about_update_error
                    }
                    _state.update {
                        it.copy(
                            phase = Phase.ERROR,
                            updateAvailable = false,
                            installReady = false,
                            errorRes = messageRes,
                            errorDetail = error.message
                        )
                    }
                }
            )
        }
    }

    /**
     * Downloads the selected APK and immediately hands it to the installer.
     * If the "install unknown apps" permission is still missing,
     * [PackageInstallerHelper] opens the system settings and the About sheet
     * keeps an "Install" button for the already downloaded file.
     */
    fun downloadAndInstall() {
        val asset = selectedAsset
        if (asset == null) {
            _state.update {
                it.copy(
                    phase = Phase.UPDATE_AVAILABLE,
                    errorRes = R.string.about_update_no_asset,
                    errorDetail = null
                )
            }
            return
        }
        if (downloadJob?.isActive == true) return

        downloadJob = viewModelScope.launch {
            _state.update {
                it.copy(
                    phase = Phase.DOWNLOADING,
                    progress = 0,
                    downloadedBytes = 0L,
                    installReady = false,
                    errorRes = null,
                    errorDetail = null
                )
            }
            pendingFile = null

            try {
                withContext(Dispatchers.IO) {
                    val directory = File(app.cacheDir, "updates").apply { mkdirs() }
                    directory.listFiles()?.forEach { file ->
                        if (file.isFile &&
                            (file.name.endsWith(".apk") || file.name.endsWith(".part"))
                        ) {
                            file.delete()
                        }
                    }

                    val safeName = asset.name
                        .replace(Regex("[^A-Za-z0-9._-]"), "_")
                        .take(90)
                        .ifBlank { "PADM-update.apk" }
                    val target = File(directory, safeName)
                    val partial = File(directory, "$safeName.part")
                    var expectedTotal = asset.size

                    try {
                        val request = Request.Builder()
                            .url(asset.downloadUrl)
                            .header("User-Agent", GitHubReleaseChecker.USER_AGENT)
                            .header("Accept", "application/octet-stream")
                            .build()

                        NetworkModule.getClient().newCall(request).execute().use { response ->
                            if (!response.isSuccessful) {
                                throw IOException("HTTP ${response.code}")
                            }
                            val body = response.body ?: throw IOException("Empty response")
                            val total = body.contentLength().takeIf { it > 0L } ?: asset.size
                            expectedTotal = total

                            body.byteStream().use { input ->
                                FileOutputStream(partial).use { output ->
                                    val buffer = ByteArray(64 * 1024)
                                    var downloaded = 0L
                                    var lastPublishedAt = 0L
                                    while (true) {
                                        currentCoroutineContext().ensureActive()
                                        val read = input.read(buffer)
                                        if (read < 0) break
                                        output.write(buffer, 0, read)
                                        downloaded += read

                                        val now = SystemClock.elapsedRealtime()
                                        if (now - lastPublishedAt >= 150L ||
                                            (total > 0L && downloaded >= total)
                                        ) {
                                            lastPublishedAt = now
                                            val progress = if (total > 0L) {
                                                ((downloaded * 100L) / total)
                                                    .toInt()
                                                    .coerceIn(0, 100)
                                            } else {
                                                0
                                            }
                                            _state.update {
                                                it.copy(
                                                    progress = progress,
                                                    downloadedBytes = downloaded,
                                                    assetSize = if (total > 0L) {
                                                        total
                                                    } else {
                                                        it.assetSize
                                                    }
                                                )
                                            }
                                        }
                                    }
                                    output.fd.sync()
                                }
                            }
                        }

                        if (partial.length() <= 0L) {
                            throw IOException("Empty file")
                        }
                        if (expectedTotal > 0L && partial.length() != expectedTotal) {
                            throw IOException("Incomplete download")
                        }
                        if (!isZipPackage(partial)) {
                            throw IOException("Not an APK")
                        }
                        val archiveInfo = app.packageManager
                            .getPackageArchiveInfo(partial.absolutePath, 0)
                        if (archiveInfo?.packageName != app.packageName) {
                            throw IOException("Wrong package")
                        }
                        if (!hasMatchingSignature(partial)) {
                            throw IOException("Signature mismatch")
                        }

                        if (!partial.renameTo(target)) {
                            partial.copyTo(target, overwrite = true)
                            partial.delete()
                        }

                        pendingFile = target
                        _state.update {
                            it.copy(
                                phase = Phase.READY,
                                progress = 100,
                                downloadedBytes = target.length(),
                                installReady = true,
                                errorRes = null,
                                errorDetail = null
                            )
                        }
                    } catch (e: CancellationException) {
                        partial.delete()
                        throw e
                    } catch (e: Exception) {
                        partial.delete()
                        val messageRes = when (e.message) {
                            "Not an APK", "Wrong package" -> R.string.about_update_invalid_apk
                            "Signature mismatch" -> R.string.about_update_signature_mismatch
                            else -> R.string.about_update_download_failed
                        }
                        _state.update {
                            it.copy(
                                phase = Phase.ERROR,
                                installReady = false,
                                errorRes = messageRes,
                                errorDetail = e.message
                            )
                        }
                    }
                }

                pendingFile?.let { PackageInstallerHelper.installApk(app, it) }
            } finally {
                downloadJob = null
            }
        }
    }

    /** Retries installation of an update APK that is already on disk. */
    fun installDownloaded() {
        val file = pendingFile
        if (file == null || !file.exists() || file.length() == 0L) {
            _state.update {
                it.copy(
                    phase = Phase.ERROR,
                    installReady = false,
                    errorRes = R.string.about_update_download_failed,
                    errorDetail = null
                )
            }
            return
        }
        PackageInstallerHelper.installApk(app, file)
    }

    fun cancelDownload() {
        downloadJob?.cancel()
        downloadJob = null
        pendingFile = null
        _state.update {
            it.copy(
                phase = if (it.updateAvailable) Phase.UPDATE_AVAILABLE else Phase.IDLE,
                progress = 0,
                downloadedBytes = 0L,
                installReady = false
            )
        }
    }

    fun clearError() {
        _state.update {
            it.copy(
                phase = if (it.updateAvailable) Phase.UPDATE_AVAILABLE else Phase.IDLE,
                errorRes = null,
                errorDetail = null
            )
        }
    }

    private fun isZipPackage(file: File): Boolean {
        return try {
            file.inputStream().use { input ->
                val header = ByteArray(2)
                input.read(header) == 2 &&
                    header[0] == 'P'.code.toByte() &&
                    header[1] == 'K'.code.toByte()
            }
        } catch (_: IOException) {
            false
        }
    }

    /**
     * Android would reject an APK signed with another key anyway; checking it
     * here gives a clear error before the system installer opens and protects
     * against a release asset being replaced by an unrelated package.
     */
    private fun hasMatchingSignature(file: File): Boolean {
        return try {
            val flags = PackageManager.GET_SIGNING_CERTIFICATES
            val archive = app.packageManager
                .getPackageArchiveInfo(file.absolutePath, flags) ?: return false
            val installed = app.packageManager
                .getPackageInfo(app.packageName, flags)
            val archiveSigners = archive.signingInfo
                ?.apkContentsSigners
                ?.map { it.toCharsString() }
                ?.toSet()
                .orEmpty()
            val installedSigners = installed.signingInfo
                ?.apkContentsSigners
                ?.map { it.toCharsString() }
                ?.toSet()
                .orEmpty()
            archiveSigners.isNotEmpty() && archiveSigners == installedSigners
        } catch (_: Exception) {
            false
        }
    }

    override fun onCleared() {
        downloadJob?.cancel()
        super.onCleared()
    }

    companion object {
        fun sizeLabel(bytes: Long): String {
            if (bytes <= 0L) return ""
            val units = arrayOf("B", "KB", "MB", "GB")
            var value = bytes.toDouble()
            var index = 0
            while (value >= 1024.0 && index < units.lastIndex) {
                value /= 1024.0
                index += 1
            }
            return if (index == 0) {
                "${bytes} ${units[index]}"
            } else {
                String.format(Locale.US, "%.1f %s", value, units[index])
            }
        }
    }
}
