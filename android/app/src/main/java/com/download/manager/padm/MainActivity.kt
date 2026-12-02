package com.download.manager.padm

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.download.manager.padm.domain.usecase.*
import com.download.manager.padm.download.engine.DownloadActions
import com.download.manager.padm.ui.PadmApp
import com.download.manager.padm.ui.theme.PADMTheme
import com.download.manager.padm.ui.viewmodel.BrowserViewModel
import com.download.manager.padm.ui.viewmodel.CategoriesViewModel
import com.download.manager.padm.ui.viewmodel.DownloadsViewModel
import com.download.manager.padm.ui.viewmodel.SettingsViewModel
import com.download.manager.padm.ui.viewmodel.UpdateViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.download.manager.padm.ui.viewmodel.StatisticsViewModel

class MainActivity : ComponentActivity() {

    private var browserUrl by mutableStateOf<String?>(null)
    private var browserUrlToken by mutableLongStateOf(0L)
    private var openDownloadId by mutableStateOf<Long?>(null)
    private var downloadToken by mutableLongStateOf(0L)
    private var notificationAction by mutableStateOf<String?>(null)
    private var notificationActionToken by mutableLongStateOf(0L)
    private var openDownloadsToken by mutableLongStateOf(0L)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Do not re-handle the launch intent on rotation/process restore,
        // otherwise the share popup would reopen by itself.
        if (savedInstanceState == null) {
            handleIntent(intent)
        }

        val app = application as DownloadApplication
        val db = app.database
        val repository = app.repository
        val engine = app.downloadEngine

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                registerForActivityResult(ActivityResultContracts.RequestPermission()) {}.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        // API 28 (Android 9) still needs the legacy storage permission to publish
        // finished files into the public Downloads folder.
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                registerForActivityResult(ActivityResultContracts.RequestPermission()) {}.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            }
        }

        val getDownloadsUseCase = GetDownloadsUseCase(repository)
        val addDownloadUseCase = AddDownloadUseCase(repository, engine, this)
        val pauseDownloadUseCase = PauseDownloadUseCase(engine)
        val resumeDownloadUseCase = ResumeDownloadUseCase(engine)

        val viewModelFactory = object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return when {
                    modelClass.isAssignableFrom(DownloadsViewModel::class.java) -> {
                        @Suppress("UNCHECKED_CAST")
                        DownloadsViewModel(
                            getDownloadsUseCase,
                            addDownloadUseCase,
                            pauseDownloadUseCase,
                            resumeDownloadUseCase
                        ) as T
                    }
                    modelClass.isAssignableFrom(SettingsViewModel::class.java) -> {
                        @Suppress("UNCHECKED_CAST")
                        SettingsViewModel(app.settingsRepository) as T
                    }
                    modelClass.isAssignableFrom(BrowserViewModel::class.java) -> {
                        @Suppress("UNCHECKED_CAST")
                        BrowserViewModel(
                            db.browserTabDao(),
                            db.browserHistoryDao(),
                            db.bookmarkDao()
                        ) as T
                    }
                    modelClass.isAssignableFrom(CategoriesViewModel::class.java) -> {
                        @Suppress("UNCHECKED_CAST")
                        CategoriesViewModel(repository) as T
                    }
                    modelClass.isAssignableFrom(StatisticsViewModel::class.java) -> {
                        @Suppress("UNCHECKED_CAST")
                        StatisticsViewModel(repository) as T
                    }
                    modelClass.isAssignableFrom(UpdateViewModel::class.java) -> {
                        @Suppress("UNCHECKED_CAST")
                        UpdateViewModel() as T
                    }
                    else -> throw IllegalArgumentException("Unknown ViewModel class")
                }
            }
        }

        val viewModel = ViewModelProvider(this, viewModelFactory)[DownloadsViewModel::class.java]
        val settingsViewModel = ViewModelProvider(this, viewModelFactory)[SettingsViewModel::class.java]
        val browserViewModel = ViewModelProvider(this, viewModelFactory)[BrowserViewModel::class.java]
        val categoriesViewModel = ViewModelProvider(this, viewModelFactory)[CategoriesViewModel::class.java]
        val statisticsViewModel = ViewModelProvider(this, viewModelFactory)[StatisticsViewModel::class.java]
        val updateViewModel = ViewModelProvider(this, viewModelFactory)[UpdateViewModel::class.java]

        setContent {
            val themeMode by settingsViewModel.themeMode.collectAsStateWithLifecycle()

            // Notification "open/install" actions are delivered to the activity
            // instead of the broadcast receiver, because Android 10+ blocks
            // background activity launches from receivers.
            LaunchedEffect(notificationActionToken) {
                val action = notificationAction ?: return@LaunchedEffect
                val downloadId = openDownloadId ?: return@LaunchedEffect
                notificationAction = null
                val download = withContext(Dispatchers.IO) {
                    runCatching { repository.getDownloadById(downloadId) }.getOrNull()
                } ?: return@LaunchedEffect
                if (action == ACTION_INSTALL) {
                    DownloadActions.install(this@MainActivity, download)
                } else {
                    DownloadActions.openFile(this@MainActivity, download)
                }
            }

            PADMTheme(themeMode = themeMode) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    PadmApp(
                        db = db,
                        downloadsViewModel = viewModel,
                        settingsViewModel = settingsViewModel,
                        browserViewModel = browserViewModel,
                        categoriesViewModel = categoriesViewModel,
                        statisticsViewModel = statisticsViewModel,
                        updateViewModel = updateViewModel,
                        pauseDownloadUseCase = pauseDownloadUseCase,
                        resumeDownloadUseCase = resumeDownloadUseCase,
                        initialBrowserUrl = browserUrl,
                        initialBrowserToken = browserUrlToken,
                        initialDownloadId = openDownloadId,
                        initialDownloadToken = downloadToken,
                        openDownloadsToken = openDownloadsToken
                    )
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

        val targetBrowserUrl = intent.getStringExtra(EXTRA_OPEN_BROWSER_URL)
        if (!targetBrowserUrl.isNullOrBlank()) {
            browserUrl = targetBrowserUrl
            browserUrlToken += 1
            intent.removeExtra(EXTRA_OPEN_BROWSER_URL)
        }

        val downloadId = intent.getLongExtra(EXTRA_OPEN_DOWNLOAD_ID, -1L)
        if (downloadId > 0L) {
            openDownloadId = downloadId
            downloadToken += 1
        }

        val action = intent.getStringExtra(EXTRA_NOTIFICATION_ACTION)
        if (!action.isNullOrBlank() && downloadId > 0L) {
            notificationAction = action
            notificationActionToken += 1
        }

        if (intent.getBooleanExtra(EXTRA_OPEN_DOWNLOADS, false)) {
            openDownloadsToken += 1
        }
    }

    companion object {
        const val EXTRA_OPEN_DOWNLOAD_ID = "extra_open_download_id"
        const val EXTRA_NOTIFICATION_ACTION = "extra_notification_action"
        const val EXTRA_OPEN_DOWNLOADS = "extra_open_downloads"
        const val EXTRA_OPEN_BROWSER_URL = "extra_open_browser_url"
        const val ACTION_OPEN_BROWSER = "com.download.manager.padm.ACTION_OPEN_BROWSER"
        const val ACTION_OPEN = "com.download.manager.padm.ACTION_NOTIFICATION_OPEN"
        const val ACTION_INSTALL = "com.download.manager.padm.ACTION_NOTIFICATION_INSTALL"
    }
}
