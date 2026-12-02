package com.download.manager.padm

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.download.manager.padm.domain.usecase.AddDownloadResult
import com.download.manager.padm.domain.usecase.AddDownloadUseCase
import com.download.manager.padm.domain.usecase.ConflictResolution
import com.download.manager.padm.presentation.browser.ShareLinkPrompt
import com.download.manager.padm.ui.theme.PADMTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Exported share target for ACTION_SEND / http(s) ACTION_VIEW.
 *
 * The activity uses a translucent window so the prompt is drawn directly over
 * the browser or app that shared the link. A file link opens the download
 * bottom sheet immediately, and a normal link opens a bottom sheet with an
 * "Enter browser" action. It never opens MainActivity's shell first.
 */
class SharePopupActivity : ComponentActivity() {

    private var sharedUrl by mutableStateOf<String?>(null)
    private var shareToken by mutableLongStateOf(0L)

    private lateinit var addDownloadUseCase: AddDownloadUseCase

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // The bottom sheet draws its own scrim, so the window itself stays
        // fully transparent and the external browser remains visible.
        setFinishOnTouchOutside(false)

        val app = application as DownloadApplication
        addDownloadUseCase = AddDownloadUseCase(app.repository, app.downloadEngine, applicationContext)
        val settingsRepository = app.settingsRepository

        handleIntent(intent)
        if (sharedUrl == null) return

        setContent {
            val themeMode by settingsRepository.themeModeFlow
                .collectAsStateWithLifecycle(initialValue = "SYSTEM")

            PADMTheme(themeMode = themeMode) {
                val target = sharedUrl
                if (target != null) {
                    key(shareToken) {
                        ShareLinkPrompt(
                            url = target,
                            onDismiss = { finish() },
                            onOpenInBrowser = ::openInBrowser,
                            checkDuplicate = { addDownloadUseCase.isFileNameTaken(it) },
                            checkResumable = { addDownloadUseCase.hasResumableDownload(it) },
                            onAddDownload = { url, name, threads, resolution, checksum, speedLimit, userAgent, referer, startNow ->
                                addDownload(
                                    url = url,
                                    name = name,
                                    threads = threads,
                                    resolution = resolution,
                                    checksum = checksum,
                                    speedLimitKbps = speedLimit,
                                    userAgent = userAgent,
                                    referer = referer,
                                    startNow = startNow
                                )
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return

        val rawUrl = when (intent.action) {
            Intent.ACTION_VIEW -> intent.dataString
            Intent.ACTION_SEND -> extractUrl(
                intent.getStringExtra(Intent.EXTRA_TEXT)
                    ?: intent.getStringExtra(Intent.EXTRA_SUBJECT)
            )
            else -> intent.getStringExtra(EXTRA_SHARED_URL)
        }

        val normalized = normalizeUrl(rawUrl)
        if (normalized == null) {
            if (sharedUrl == null) {
                Toast.makeText(this, R.string.share_popup_invalid, Toast.LENGTH_SHORT).show()
                finish()
            }
            return
        }

        sharedUrl = normalized
        shareToken += 1
    }

    private fun addDownload(
        url: String,
        name: String,
        threads: Int,
        resolution: ConflictResolution,
        checksum: String?,
        speedLimitKbps: Long,
        userAgent: String?,
        referer: String?,
        startNow: Boolean
    ) {
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    addDownloadUseCase(
                        url = url,
                        fileName = name,
                        threadCount = threads,
                        resolution = resolution,
                        checksum = checksum,
                        speedLimitKbps = speedLimitKbps,
                        userAgent = userAgent,
                        referer = referer,
                        startNow = startNow
                    )
                }.getOrNull()
            }

            when (result) {
                AddDownloadResult.SUCCESS -> {
                    Toast.makeText(
                        this@SharePopupActivity,
                        R.string.share_popup_download_started,
                        Toast.LENGTH_SHORT
                    ).show()
                    finish()
                }
                AddDownloadResult.CONFLICT -> {
                    Toast.makeText(
                        this@SharePopupActivity,
                        R.string.file_already_exists,
                        Toast.LENGTH_LONG
                    ).show()
                }
                null -> {
                    Toast.makeText(
                        this@SharePopupActivity,
                        R.string.share_popup_download_failed,
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    }

    private fun openInBrowser(url: String) {
        startActivity(
            Intent(this, MainActivity::class.java).apply {
                action = MainActivity.ACTION_OPEN_BROWSER
                putExtra(MainActivity.EXTRA_OPEN_BROWSER_URL, url)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
        )
        finish()
    }

    private fun extractUrl(text: String?): String? {
        val trimmed = text?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            return trimmed.substringBefore(' ')
        }
        if (trimmed.startsWith("www.", ignoreCase = true)) {
            return "https://$trimmed"
        }
        return URL_REGEX.find(trimmed)?.value
    }

    private fun normalizeUrl(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return null

        val candidate = when {
            trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true) ->
                trimmed.substringBefore(' ')
            trimmed.startsWith("www.", ignoreCase = true) -> "https://$trimmed"
            DOMAIN_REGEX.matches(trimmed) -> "https://$trimmed"
            else -> URL_REGEX.find(trimmed)?.value ?: return null
        }

        val cleaned = candidate.trimEnd('.', ',', ';', ')', ']', '"', '\'')
        if (!cleaned.startsWith("http://", ignoreCase = true) &&
            !cleaned.startsWith("https://", ignoreCase = true)
        ) {
            return null
        }
        return cleaned
    }

    companion object {
        const val EXTRA_SHARED_URL = "extra_shared_url"
        private val URL_REGEX = Regex("https?://\\S+", RegexOption.IGNORE_CASE)
        private val DOMAIN_REGEX = Regex(
            """^(?:[a-zA-Z0-9-]+\.)+[a-zA-Z]{2,}(?:/\S*)?$"""
        )
    }
}
