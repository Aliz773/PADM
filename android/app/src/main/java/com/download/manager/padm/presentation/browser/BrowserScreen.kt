@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.download.manager.padm.presentation.browser

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Message
import android.os.SystemClock
import android.print.PrintManager
import android.view.MotionEvent
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.ClearAll
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Queue
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tab
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.download.manager.padm.R
import com.download.manager.padm.data.local.entity.BrowserTabEntity
import com.download.manager.padm.domain.usecase.ConflictResolution
import com.download.manager.padm.ui.components.PadmGradientFab
import com.download.manager.padm.ui.components.PadmLinearProgressIndicator
import com.download.manager.padm.ui.components.PadmSwitch
import com.download.manager.padm.ui.components.PadmTab
import com.download.manager.padm.ui.screens.AddDownloadBottomSheet
import com.download.manager.padm.ui.viewmodel.BROWSER_HOME_URL
import com.download.manager.padm.ui.viewmodel.BrowserViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.net.URLEncoder
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * Browser values that change often live in their own stable holder so a
 * progress tick or a single keystroke does not recompose the whole screen.
 */
@Stable
private class BrowserUiState {
    var urlInput by mutableStateOf("")
    var progress by mutableIntStateOf(0)
    var isLoading by mutableStateOf(true)
    var canGoBack by mutableStateOf(false)
    var canGoForward by mutableStateOf(false)
    var pageError by mutableStateOf<String?>(null)
    var loadGeneration by mutableIntStateOf(0)
}

@Composable
fun BrowserScreen(
    viewModel: BrowserViewModel,
    adBlockEnabled: State<Boolean>,
    onAdBlockChange: (Boolean) -> Unit = {},
    onAddDownload: (String, String, Int, ConflictResolution, String?, Long, String?, String?, Boolean) -> Unit = { _, _, _, _, _, _, _, _, _ -> },
    checkDuplicate: (suspend (String) -> Boolean)? = null,
    checkResumable: (suspend (String) -> Boolean)? = null,
    onNavigate: (PadmTab) -> Unit = {}
) {
    val tabs by viewModel.tabs.collectAsStateWithLifecycle()
    val selectedTab = tabs.firstOrNull { it.isSelected } ?: tabs.firstOrNull()
    val currentTab by rememberUpdatedState(selectedTab)
    val uiState = remember { BrowserUiState() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current
    val defaultUserAgent = remember { WebSettings.getDefaultUserAgent(context) }

    var webView by remember { mutableStateOf<WebView?>(null) }
    var lastLoadedTabId by remember { mutableIntStateOf(0) }
    var loadingTabId by remember { mutableIntStateOf(0) }

    // Read from WebView callbacks that run on a background thread; a Compose
    // state read there would be unsafe.
    val mediaPageUrl = remember { AtomicReference("") }
    val mediaPageTitle = remember { AtomicReference("") }

    // shouldInterceptRequest runs on a WebView background thread, where
    // reading Compose state or calling any WebView method (view.url) throws
    // and crashes the browser. Mirror the switch into a thread-safe value and
    // only read page URL snapshots inside the callback.
    val adBlockActive = adBlockEnabled.value
    val adBlockEnabledRef = remember { AtomicBoolean(adBlockEnabled.value) }

    // Reload once when the ad-block switch changes so the current page is
    // actually re-fetched with (or without) the blocker. Without this the
    // toggle only affected the next navigation and looked broken.
    LaunchedEffect(adBlockActive) {
        adBlockEnabledRef.set(adBlockActive)
        webView?.reload()
    }

    var showFindInPage by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var showTabSwitcher by remember { mutableStateOf(false) }
    var showMediaSheet by remember { mutableStateOf(false) }
    var showAdBlockPanel by remember { mutableStateOf(false) }
    var expandedVideoId by remember { mutableStateOf<String?>(null) }
    var showBookmarksSheet by remember { mutableStateOf(false) }
    var showHistorySheet by remember { mutableStateOf(false) }
    var showClearDataDialog by remember { mutableStateOf(false) }

    var showAddDownload by remember { mutableStateOf(false) }
    var prefillUrl by remember { mutableStateOf("") }
    var prefillFileName by remember { mutableStateOf("") }
    var prefillReferer by remember { mutableStateOf("") }
    var prefillUserAgent by remember { mutableStateOf("") }

    fun syncNavigationState() {
        uiState.canGoBack = webView?.canGoBack() == true
        uiState.canGoForward = webView?.canGoForward() == true
    }

    fun navigateTo(rawInput: String) {
        val target = normalizeUrl(rawInput)
        uiState.pageError = null
        uiState.urlInput = target
        uiState.isLoading = true
        uiState.progress = 0
        uiState.loadGeneration += 1
        webView?.loadUrl(target)
        selectedTab?.let { tab ->
            if (tab.url != target) viewModel.updateTab(tab.id, target, tab.title)
        }
        keyboardController?.hide()
        focusManager.clearFocus()
    }

    fun openDownloadSheet(
        url: String,
        name: String,
        referer: String = mediaPageUrl.get().ifBlank { selectedTab?.url.orEmpty() }
    ) {
        prefillUrl = url
        prefillFileName = name
        prefillReferer = referer
        prefillUserAgent = webView?.settings?.userAgentString.orEmpty()
        showAddDownload = true
    }

    // Load whichever tab is selected. Re-running when `webView` becomes non-null
    // fixes the old "browser never opens" behaviour.
    LaunchedEffect(webView, selectedTab?.id) {
        val view = webView ?: return@LaunchedEffect
        val tab = selectedTab ?: return@LaunchedEffect
        uiState.urlInput = tab.url.ifBlank { BROWSER_HOME_URL }
        mediaPageUrl.set(view.url ?: tab.url)
        if (lastLoadedTabId == tab.id && view.url != null) return@LaunchedEffect
        lastLoadedTabId = tab.id
        val target = tab.url.ifBlank { BROWSER_HOME_URL }
        if (view.url != target) {
            uiState.isLoading = true
            uiState.progress = 0
            uiState.loadGeneration += 1
            view.loadUrl(target)
        }
    }

    // Apply the desktop user-agent without reloading on every recomposition.
    LaunchedEffect(webView, selectedTab?.id, selectedTab?.isDesktopMode) {
        val view = webView ?: return@LaunchedEffect
        val desired = if (selectedTab?.isDesktopMode == true) DESKTOP_USER_AGENT else defaultUserAgent
        if (view.settings.userAgentString != desired) {
            view.settings.userAgentString = desired
            if (!view.url.isNullOrBlank()) {
                uiState.isLoading = true
                uiState.progress = 0
                uiState.loadGeneration += 1
                view.reload()
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webView?.let { view ->
                view.stopLoading()
                (view.parent as? ViewGroup)?.removeView(view)
                view.destroy()
            }
        }
    }

    BackHandler(enabled = drawerState.isOpen) {
        scope.launch { drawerState.close() }
    }
    BrowserBackHandler(
        enabled = !drawerState.isOpen,
        canGoBack = { uiState.canGoBack },
        onBack = { webView?.goBack() }
    )

    ModalNavigationDrawer(
        drawerState = drawerState,
        // The WebView lives inside this drawer. Compose's drawer gesture
        // detector can claim horizontal/edge drags and cut page scrolling, so
        // the drawer is opened only from the explicit menu button. The browser
        // then owns every touch that lands on the page.
        gesturesEnabled = false,
        drawerContent = {
            ModalDrawerSheet(
                modifier = Modifier.widthIn(max = 320.dp),
                drawerContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                BrowserDrawerContent(
                    selectedTab = selectedTab,
                    adBlockEnabled = adBlockEnabled.value,
                    onAdBlockChange = onAdBlockChange,
                    onOpenAdBlockPanel = {
                        showAdBlockPanel = true
                        scope.launch { drawerState.close() }
                    },
                    onNavigate = { tab ->
                        scope.launch { drawerState.close() }
                        onNavigate(tab)
                    },
                    onFindInPage = {
                        showFindInPage = true
                        scope.launch { drawerState.close() }
                    },
                    onDesktopModeChange = {
                        selectedTab?.let { viewModel.toggleDesktopMode(it.id) }
                    },
                    onAddBookmark = {
                        val url = webView?.url ?: selectedTab?.url
                        val title = webView?.title ?: selectedTab?.title
                        if (!url.isNullOrBlank()) {
                            viewModel.addBookmark(url, title.orEmpty())
                            Toast.makeText(context, R.string.browser_bookmark_added, Toast.LENGTH_SHORT).show()
                        }
                        scope.launch { drawerState.close() }
                    },
                    onShowBookmarks = {
                        showBookmarksSheet = true
                        scope.launch { drawerState.close() }
                    },
                    onShowHistory = {
                        showHistorySheet = true
                        scope.launch { drawerState.close() }
                    },
                    onAddDownload = {
                        val url = webView?.url ?: selectedTab?.url
                        if (!url.isNullOrBlank()) {
                            openDownloadSheet(url, webView?.title ?: selectedTab?.title.orEmpty())
                        }
                        scope.launch { drawerState.close() }
                    },
                    onPrint = {
                        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
                        val adapter = webView?.createPrintDocumentAdapter(webView?.title ?: "PADM")
                        if (printManager != null && adapter != null) {
                            printManager.print(webView?.title ?: "PADM", adapter, null)
                        }
                        scope.launch { drawerState.close() }
                    },
                    onClearData = {
                        showClearDataDialog = true
                        scope.launch { drawerState.close() }
                    },
                    onNewTab = {
                        viewModel.addTab(BROWSER_HOME_URL, context.getString(R.string.browser_new_tab))
                        scope.launch { drawerState.close() }
                    },
                    onNewIncognitoTab = {
                        viewModel.addTab(
                            BROWSER_HOME_URL,
                            context.getString(R.string.browser_incognito_tab),
                            isIncognito = true
                        )
                        scope.launch { drawerState.close() }
                    },
                    onCloneTab = {
                        selectedTab?.let { viewModel.cloneTab(it.id) }
                        scope.launch { drawerState.close() }
                    }
                )
            }
        }
    ) {
        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                BrowserHeader(
                    uiState = uiState,
                    onGo = { navigateTo(uiState.urlInput) },
                    onReload = {
                        uiState.pageError = null
                        webView?.reload()
                    },
                    onStop = {
                        webView?.stopLoading()
                        uiState.isLoading = false
                    },
                    onMenu = { scope.launch { drawerState.open() } },
                    isIncognito = selectedTab?.isIncognito == true,
                    adBlockEnabled = adBlockActive,
                    onAdBlockClick = { showAdBlockPanel = true },
                    search = if (showFindInPage) {
                        {
                            FindInPageBar(
                                query = findQuery,
                                onQueryChange = {
                                    findQuery = it
                                    webView?.findAllAsync(it)
                                },
                                onNext = { webView?.findNext(true) },
                                onPrev = { webView?.findNext(false) },
                                onClose = {
                                    showFindInPage = false
                                    findQuery = ""
                                    webView?.clearMatches()
                                }
                            )
                        }
                    } else {
                        null
                    }
                )
            },
            bottomBar = {
                BrowserBottomToolbar(
                    uiState = uiState,
                    tabCount = tabs.size,
                    onBack = {
                        webView?.goBack()
                        syncNavigationState()
                    },
                    onForward = {
                        webView?.goForward()
                        syncNavigationState()
                    },
                    onHome = { navigateTo(BROWSER_HOME_URL) },
                    onTabs = { showTabSwitcher = true },
                    onMenu = { scope.launch { drawerState.open() } }
                )
            },
            floatingActionButton = {
                BrowserMediaFab(
                    viewModel = viewModel,
                    onClick = { showMediaSheet = true }
                )
            }
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            settings.apply {
                                javaScriptEnabled = true
                                domStorageEnabled = true
                                databaseEnabled = true
                                allowFileAccess = true
                                allowContentAccess = true
                                javaScriptCanOpenWindowsAutomatically = true
                                setSupportMultipleWindows(true)
                                useWideViewPort = true
                                loadWithOverviewMode = true
                                builtInZoomControls = true
                                displayZoomControls = false
                                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                                cacheMode = WebSettings.LOAD_DEFAULT
                                // Pre-raster the visible area so fast scrolling
                                // does not flash blank tiles.
                                offscreenPreRaster = true
                                userAgentString = defaultUserAgent
                            }
                            CookieManager.getInstance().setAcceptCookie(true)

                            // Minimal bridge used by the video detector. The
                            // payload is plain JSON; no page code can call
                            // native methods beyond reporting a video.
                            @SuppressLint("JavascriptInterface")
                            addJavascriptInterface(
                                PadmVideoBridge { payload ->
                                    viewModel.onVideoReport(
                                        payload,
                                        mediaPageUrl.get(),
                                        mediaPageTitle.get()
                                    )
                                },
                                "PadmVideo"
                            )

                            var lastVideoInjectionGeneration = 0
                            fun injectVideoDetector(target: WebView?) {
                                if (target == null) return
                                val generation = uiState.loadGeneration
                                if (lastVideoInjectionGeneration == generation) return
                                lastVideoInjectionGeneration = generation
                                target.evaluateJavascript(VideoDetector.SCRIPT, null)
                            }

                            // Keep the whole gesture stream inside the page.
                            // Without this, a parent Compose container may
                            // steal a drag mid-scroll and the page freezes or
                            // snaps back.
                            setOnTouchListener { touchView, event ->
                                if (event.actionMasked == MotionEvent.ACTION_DOWN) {
                                    touchView.parent?.requestDisallowInterceptTouchEvent(true)
                                }
                                false
                            }

                            webViewClient = object : WebViewClient() {
                                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                    loadingTabId = currentTab?.id ?: 0
                                    uiState.isLoading = true
                                    uiState.progress = 0
                                    uiState.loadGeneration += 1
                                    uiState.pageError = null
                                    uiState.canGoBack = view?.canGoBack() == true
                                    uiState.canGoForward = view?.canGoForward() == true
                                    if (!url.isNullOrBlank() && !url.startsWith("about:")) {
                                        uiState.urlInput = url
                                        mediaPageUrl.set(url)
                                    }
                                    mediaPageTitle.set(view?.title.orEmpty())
                                    viewModel.clearMedia()
                                    AdBlocker.resetPageStats()
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    uiState.isLoading = false
                                    uiState.progress = 100
                                    uiState.canGoBack = view?.canGoBack() == true
                                    uiState.canGoForward = view?.canGoForward() == true
                                    if (adBlockEnabled.value) {
                                        view?.evaluateJavascript(AdBlocker.cosmeticScript, null)
                                    }
                                    injectVideoDetector(view)
                                    // Only write the URL back into the tab that actually
                                    // started this load, so a finishing page can't
                                    // overwrite a tab the user just switched to.
                                    val tab = currentTab?.takeIf { it.id == loadingTabId }
                                    if (tab != null && !url.isNullOrBlank() && !url.startsWith("about:")) {
                                        uiState.urlInput = url
                                        mediaPageUrl.set(url)
                                        val title = view?.title?.takeIf { it.isNotBlank() } ?: tab.title
                                        mediaPageTitle.set(title)
                                        if (tab.url != url || tab.title != title) {
                                            viewModel.updateTab(tab.id, url, title)
                                        }
                                    }
                                }

                                override fun onPageCommitVisible(view: WebView?, url: String?) {
                                    if (adBlockEnabled.value) {
                                        view?.evaluateJavascript(AdBlocker.cosmeticScript, null)
                                    }
                                    injectVideoDetector(view)
                                }

                                override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                                    uiState.canGoBack = view?.canGoBack() == true
                                    uiState.canGoForward = view?.canGoForward() == true
                                }

                                override fun onReceivedError(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                    error: WebResourceError?
                                ) {
                                    if (request?.isForMainFrame == true) {
                                        uiState.pageError = error?.description?.toString().orEmpty()
                                        uiState.isLoading = false
                                    }
                                }

                                override fun shouldInterceptRequest(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): WebResourceResponse? {
                                    val resourceUrl = request?.url?.toString().orEmpty()
                                    // Background thread: never call WebView methods
                                    // (view.url) or read Compose state here.
                                    if (resourceUrl.isNotBlank() && adBlockEnabledRef.get()) {
                                        val blocked = runCatching {
                                            AdBlocker.shouldBlock(
                                                url = resourceUrl,
                                                pageUrl = mediaPageUrl.get(),
                                                isMainFrame = request?.isForMainFrame == true
                                            )
                                        }.getOrDefault(false)
                                        if (blocked) {
                                            return AdBlocker.emptyResponse(resourceUrl)
                                        }
                                    }
                                    if (resourceUrl.isNotBlank() && VideoDetector.isMediaUrl(resourceUrl)) {
                                        viewModel.onNetworkMediaRequest(
                                            resourceUrl,
                                            mediaPageUrl.get(),
                                            mediaPageTitle.get()
                                        )
                                    }
                                    return super.shouldInterceptRequest(view, request)
                                }

                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): Boolean {
                                    val uri = request?.url ?: return false
                                    val scheme = uri.scheme?.lowercase()
                                    if (scheme != null && scheme != "http" && scheme != "https" &&
                                        scheme != "about" && scheme != "file"
                                    ) {
                                        return try {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
                                            true
                                        } catch (_: Exception) {
                                            true
                                        }
                                    }
                                    val target = uri.toString()
                                    if (adBlockEnabledRef.get() && AdBlocker.shouldBlock(
                                            url = target,
                                            pageUrl = mediaPageUrl.get(),
                                            isMainFrame = request?.isForMainFrame == true
                                        )
                                    ) {
                                        return true
                                    }
                                    if (ShareLinkInspector.looksLikeDownload(target)) {
                                        openDownloadSheet(target, ShareLinkInspector.fileNameFromUrl(target))
                                        return true
                                    }
                                    return false
                                }
                            }

                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    val clamped = newProgress.coerceIn(0, 100)
                                    if (clamped != uiState.progress) uiState.progress = clamped
                                    if (clamped >= 100) uiState.isLoading = false
                                    // Start watching for <video> elements before
                                    // the page finishes, so autoplay/early players
                                    // are not missed.
                                    if (clamped >= 25) injectVideoDetector(view)
                                }

                                override fun onCreateWindow(
                                    view: WebView?,
                                    isDialog: Boolean,
                                    isUserGesture: Boolean,
                                    resultMsg: Message?
                                ): Boolean {
                                    // Block automatic ad popups while ad blocking is enabled.
                                    if (adBlockEnabled.value && !isUserGesture) return true
                                    if (resultMsg == null) return false
                                    val hostContext = view?.context ?: return false
                                    val popup = WebView(hostContext)
                                    popup.webViewClient = object : WebViewClient() {
                                        override fun shouldInterceptRequest(
                                            popupView: WebView?,
                                            request: WebResourceRequest?
                                        ): WebResourceResponse? {
                                            val popupUrl = request?.url?.toString().orEmpty()
                                            if (popupUrl.isNotBlank() && adBlockEnabledRef.get()) {
                                                val blocked = runCatching {
                                                    AdBlocker.shouldBlock(
                                                        url = popupUrl,
                                                        pageUrl = mediaPageUrl.get(),
                                                        isMainFrame = request?.isForMainFrame == true
                                                    )
                                                }.getOrDefault(false)
                                                if (blocked) {
                                                    return AdBlocker.emptyResponse(popupUrl)
                                                }
                                            }
                                            return super.shouldInterceptRequest(popupView, request)
                                        }

                                        override fun shouldOverrideUrlLoading(
                                            view: WebView?,
                                            request: WebResourceRequest?
                                        ): Boolean {
                                            val popupUrl = request?.url?.toString()
                                            if (!popupUrl.isNullOrBlank() &&
                                                popupUrl.startsWith("http") &&
                                                (
                                                    !adBlockEnabledRef.get() ||
                                                        !AdBlocker.shouldBlock(
                                                            url = popupUrl,
                                                            pageUrl = mediaPageUrl.get(),
                                                            isMainFrame = false
                                                        )
                                                    )
                                            ) {
                                                viewModel.addTab(
                                                    popupUrl,
                                                    popupUrl,
                                                    isIncognito = currentTab?.isIncognito == true
                                                )
                                            }
                                            popup.destroy()
                                            return true
                                        }
                                    }
                                    val transport = resultMsg.obj as? WebView.WebViewTransport
                                        ?: return false
                                    transport.webView = popup
                                    resultMsg.sendToTarget()
                                    return true
                                }
                            }

                            setDownloadListener { url, _, contentDisposition, _, _ ->
                                val name = ShareLinkInspector.fileNameFromDisposition(contentDisposition)
                                    ?: ShareLinkInspector.fileNameFromUrl(url)
                                openDownloadSheet(url, name)
                            }

                            webView = this
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )

                BrowserErrorHost(
                    uiState = uiState,
                    onRetry = { webView?.reload() }
                )
            }
        }
    }

    if (showTabSwitcher) {
        TabSwitcherSheet(
            tabs = tabs,
            selectedTabId = selectedTab?.id,
            onSelect = { tab ->
                viewModel.selectTab(tab.id)
                showTabSwitcher = false
            },
            onClose = { tab -> viewModel.closeTab(tab) },
            onNewTab = {
                viewModel.addTab(BROWSER_HOME_URL, context.getString(R.string.browser_new_tab))
                showTabSwitcher = false
            },
            onNewIncognitoTab = {
                viewModel.addTab(
                    BROWSER_HOME_URL,
                    context.getString(R.string.browser_incognito_tab),
                    isIncognito = true
                )
                showTabSwitcher = false
            },
            onDismiss = { showTabSwitcher = false }
        )
    }

    if (showMediaSheet) {
        val detectedVideos by viewModel.detectedVideos.collectAsStateWithLifecycle()
        ModalBottomSheet(onDismissRequest = { showMediaSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = 16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 12.dp, top = 4.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Rounded.Movie,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.browser_videos_title),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (detectedVideos.isNotEmpty()) {
                            Text(
                                text = stringResource(
                                    R.string.browser_videos_found,
                                    detectedVideos.size
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                if (detectedVideos.isEmpty()) {
                    Text(
                        text = stringResource(R.string.no_media_detected),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(detectedVideos, key = { it.id }) { video ->
                            VideoDownloadCard(
                                video = video,
                                expanded = expandedVideoId == video.id,
                                onToggle = {
                                    expandedVideoId = if (expandedVideoId == video.id) {
                                        null
                                    } else {
                                        video.id
                                    }
                                },
                                onDownload = { variant ->
                                    showMediaSheet = false
                                    openDownloadSheet(
                                        variant.url,
                                        suggestedVideoFileName(video, variant),
                                        video.pageUrl
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showAdBlockPanel) {
        AdBlockPanel(
            enabled = adBlockActive,
            pageUrl = webView?.url ?: uiState.urlInput,
            onEnabledChange = onAdBlockChange,
            onReload = { webView?.reload() },
            onDismiss = { showAdBlockPanel = false }
        )
    }

    if (showBookmarksSheet) {
        val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
        ModalBottomSheet(onDismissRequest = { showBookmarksSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = 16.dp)
            ) {
                Text(
                    text = stringResource(R.string.bookmarks),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )
                if (bookmarks.isEmpty()) {
                    Text(
                        text = stringResource(R.string.browser_no_bookmarks),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                    )
                } else {
                    LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)) {
                        items(bookmarks, key = { it.id }) { bookmark ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showBookmarksSheet = false
                                        navigateTo(bookmark.url)
                                    }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Rounded.Bookmarks,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = bookmark.title,
                                        style = MaterialTheme.typography.bodyLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = bookmark.url,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(onClick = { viewModel.removeBookmark(bookmark) }) {
                                    Icon(
                                        Icons.Rounded.Delete,
                                        contentDescription = stringResource(R.string.remove),
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showHistorySheet) {
        val history by viewModel.history.collectAsStateWithLifecycle()
        ModalBottomSheet(onDismissRequest = { showHistorySheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = 16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.browser_history),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    if (history.isNotEmpty()) {
                        TextButton(onClick = { viewModel.clearHistoryData() }) {
                            Text(stringResource(R.string.browser_clear_history))
                        }
                    }
                }
                if (history.isEmpty()) {
                    Text(
                        text = stringResource(R.string.browser_no_history),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                    )
                } else {
                    LazyColumn(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp)) {
                        items(history.take(100), key = { it.id }) { entry ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showHistorySheet = false
                                        navigateTo(entry.url)
                                    }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Rounded.History,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entry.title,
                                        style = MaterialTheme.typography.bodyLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = entry.url,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showClearDataDialog) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showClearDataDialog = false },
            title = { Text(stringResource(R.string.browser_clear_data)) },
            text = { Text(stringResource(R.string.browser_clear_data_confirm)) },
            confirmButton = {
                Button(
                    onClick = {
                        showClearDataDialog = false
                        viewModel.clearHistoryData()
                        webView?.clearCache(true)
                        webView?.clearHistory()
                        CookieManager.getInstance().removeAllCookies(null)
                        Toast.makeText(context, R.string.browser_clear_data_done, Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Text(stringResource(R.string.browser_clear_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDataDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showAddDownload) {
        AddDownloadBottomSheet(
            initialUrl = prefillUrl,
            initialFileName = prefillFileName,
            initialReferer = prefillReferer,
            initialUserAgent = prefillUserAgent,
            checkDuplicate = checkDuplicate,
            checkResumable = checkResumable,
            onDismiss = { showAddDownload = false },
            onAdd = { url, name, threads, resolution, checksum, speedLimit, userAgent, referer, startNow ->
                onAddDownload(url, name, threads, resolution, checksum, speedLimit, userAgent, referer, startNow)
                showAddDownload = false
            }
        )
    }
}

@Composable
private fun BrowserHeader(
    uiState: BrowserUiState,
    onGo: () -> Unit,
    onReload: () -> Unit,
    onStop: () -> Unit,
    onMenu: () -> Unit,
    isIncognito: Boolean,
    adBlockEnabled: Boolean,
    onAdBlockClick: () -> Unit,
    search: (@Composable () -> Unit)?
) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column(modifier = Modifier.statusBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
                    .padding(start = 4.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onMenu) {
                    Icon(Icons.Rounded.Menu, contentDescription = stringResource(R.string.browser_menu))
                }
                BrowserSearchField(
                    uiState = uiState,
                    onGo = onGo,
                    isIncognito = isIncognito,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(6.dp))
                IconButton(onClick = { if (uiState.isLoading) onStop() else onReload() }) {
                    Icon(
                        imageVector = if (uiState.isLoading) Icons.Rounded.Close else Icons.Rounded.Refresh,
                        contentDescription = stringResource(
                            if (uiState.isLoading) R.string.browser_stop else R.string.browser_refresh
                        )
                    )
                }
                AdBlockShieldButton(
                    enabled = adBlockEnabled,
                    onClick = onAdBlockClick
                )
            }
            BrowserProgressBar(uiState = uiState)
            search?.invoke()
        }
    }
}

/**
 * The stats flow ticks for every blocked request. Collecting it here keeps
 * those updates from recomposing the address bar and the page container.
 */
@Composable
private fun AdBlockShieldButton(
    enabled: Boolean,
    onClick: () -> Unit
) {
    val stats by AdBlocker.stats.collectAsStateWithLifecycle()
    BadgedBox(
        badge = {
            if (enabled && stats.pageCount > 0) {
                Badge(
                    containerColor = MaterialTheme.colorScheme.tertiary,
                    contentColor = MaterialTheme.colorScheme.onTertiary
                ) {
                    Text(if (stats.pageCount > 99) "99+" else stats.pageCount.toString())
                }
            }
        }
    ) {
        IconButton(onClick = onClick) {
            Icon(
                Icons.Rounded.Shield,
                contentDescription = stringResource(R.string.ad_block_title),
                tint = if (enabled) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
    }
}

/**
 * A single, smooth Chrome-like progress line. Progress ticks only invalidate
 * this small composable instead of the whole browser screen.
 */
@Composable
private fun BrowserProgressBar(uiState: BrowserUiState) {
    val progress = remember(uiState.loadGeneration) { Animatable(0f) }
    var visible by remember { mutableStateOf(true) }
    var startedAt by remember { mutableLongStateOf(SystemClock.uptimeMillis()) }

    LaunchedEffect(uiState.loadGeneration) {
        startedAt = SystemClock.uptimeMillis()
        visible = true
    }

    LaunchedEffect(uiState.loadGeneration, uiState.progress, uiState.isLoading) {
        if (uiState.isLoading) {
            progress.animateTo(
                targetValue = (uiState.progress / 100f).coerceIn(0.03f, 0.97f),
                animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
            )
        } else {
            if (uiState.progress >= 100) {
                progress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
                )
            }
            // A very fast page should still show a readable progress line
            // instead of a one-frame flicker.
            val elapsed = SystemClock.uptimeMillis() - startedAt
            if (elapsed < MIN_PROGRESS_VISIBLE_MS) delay(MIN_PROGRESS_VISIBLE_MS - elapsed)
            visible = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(3.dp)
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(animationSpec = tween(160)),
            exit = fadeOut(animationSpec = tween(380))
        ) {
            PadmLinearProgressIndicator(
                progress = progress.value,
                modifier = Modifier.fillMaxWidth(),
                height = 3.dp,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.45f)
            )
        }
    }
}

private const val MIN_PROGRESS_VISIBLE_MS = 420L

@Composable
private fun BrowserSearchField(
    uiState: BrowserUiState,
    onGo: () -> Unit,
    isIncognito: Boolean,
    modifier: Modifier = Modifier
) {
    val value = uiState.urlInput
    Surface(
        modifier = modifier.height(46.dp),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Row(
            modifier = Modifier
                .fillMaxHeight()
                .padding(start = 14.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isIncognito) Icons.Rounded.VisibilityOff else Icons.Rounded.Lock,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(10.dp))
            BasicTextField(
                value = value,
                onValueChange = { uiState.urlInput = it },
                modifier = Modifier.weight(1f),
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    color = MaterialTheme.colorScheme.onSurface
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { onGo() }),
                decorationBox = { innerTextField ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (value.isEmpty()) {
                            Text(
                                text = stringResource(R.string.browser_address_hint),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        innerTextField()
                    }
                }
            )
            if (value.isNotEmpty()) {
                IconButton(
                    onClick = { uiState.urlInput = "" },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.clear),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun BrowserBottomToolbar(
    uiState: BrowserUiState,
    tabCount: Int,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onHome: () -> Unit,
    onTabs: () -> Unit,
    onMenu: () -> Unit
) {
    BottomAppBar(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        contentPadding = PaddingValues(horizontal = 4.dp),
        // The app-level navigation bar below already consumes the system
        // inset. Applying it twice shrank the page viewport and made the
        // bottom of long pages unreachable.
        windowInsets = WindowInsets(0, 0, 0, 0)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, enabled = uiState.canGoBack) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.browser_back)
                )
            }
            IconButton(onClick = onForward, enabled = uiState.canGoForward) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = stringResource(R.string.browser_forward)
                )
            }
            IconButton(onClick = onHome) {
                Icon(Icons.Rounded.Home, contentDescription = stringResource(R.string.browser_home))
            }
            BadgedBox(
                badge = {
                    if (tabCount > 1) {
                        Badge { Text(tabCount.toString()) }
                    }
                }
            ) {
                IconButton(onClick = onTabs) {
                    Icon(Icons.Rounded.Tab, contentDescription = stringResource(R.string.browser_tabs))
                }
            }
            IconButton(onClick = onMenu) {
                Icon(Icons.Rounded.Menu, contentDescription = stringResource(R.string.browser_menu))
            }
        }
    }
}

@Composable
private fun TabSwitcherSheet(
    tabs: List<BrowserTabEntity>,
    selectedTabId: Int?,
    onSelect: (BrowserTabEntity) -> Unit,
    onClose: (BrowserTabEntity) -> Unit,
    onNewTab: () -> Unit,
    onNewIncognitoTab: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 12.dp, top = 4.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.browser_tabs),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = stringResource(R.string.browser_tabs_open, tabs.size),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onNewIncognitoTab) {
                    Icon(
                        Icons.Rounded.VisibilityOff,
                        contentDescription = stringResource(R.string.browser_new_incognito_tab)
                    )
                }
                IconButton(onClick = onNewTab) {
                    Icon(
                        Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.browser_new_tab)
                    )
                }
            }

            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(tabs, key = { it.id }) { tab ->
                    val isActive = tab.id == selectedTabId
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = if (isActive) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(tab) }
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 16.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = when {
                                    tab.isIncognito -> Icons.Rounded.VisibilityOff
                                    isActive -> Icons.Rounded.Language
                                    else -> Icons.Rounded.Tab
                                },
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tab.title.ifBlank {
                                        stringResource(R.string.browser_untitled)
                                    },
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = tab.url,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = { onClose(tab) }) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.browser_close_tab)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BrowserDrawerContent(
    selectedTab: BrowserTabEntity?,
    adBlockEnabled: Boolean,
    onAdBlockChange: (Boolean) -> Unit,
    onOpenAdBlockPanel: () -> Unit,
    onNavigate: (PadmTab) -> Unit,
    onFindInPage: () -> Unit,
    onDesktopModeChange: () -> Unit,
    onAddBookmark: () -> Unit,
    onShowBookmarks: () -> Unit,
    onShowHistory: () -> Unit,
    onAddDownload: () -> Unit,
    onPrint: () -> Unit,
    onClearData: () -> Unit,
    onNewTab: () -> Unit,
    onNewIncognitoTab: () -> Unit,
    onCloneTab: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier.padding(start = 8.dp, top = 8.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Rounded.Language,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = stringResource(R.string.browser),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = selectedTab?.let { it.title.ifBlank { it.url } }.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        DrawerSectionTitle(stringResource(R.string.browser_section_navigation))
        BrowserDrawerItem(R.string.downloads, Icons.Rounded.Download, onClick = { onNavigate(PadmTab.DOWNLOADS) })
        BrowserDrawerItem(R.string.queue, Icons.Rounded.Queue, onClick = { onNavigate(PadmTab.QUEUE) })
        BrowserDrawerItem(R.string.categories, Icons.Rounded.Category, onClick = { onNavigate(PadmTab.CATEGORIES) })
        BrowserDrawerItem(R.string.settings, Icons.Rounded.Settings, onClick = { onNavigate(PadmTab.SETTINGS) })

        HorizontalDivider(
            modifier = Modifier.padding(vertical = 8.dp),
            color = MaterialTheme.colorScheme.outlineVariant
        )

        DrawerSectionTitle(stringResource(R.string.browser_section_tabs))
        BrowserDrawerItem(R.string.browser_new_tab, Icons.Rounded.Add, onClick = onNewTab)
        BrowserDrawerItem(R.string.browser_new_incognito_tab, Icons.Rounded.VisibilityOff, onClick = onNewIncognitoTab)
        BrowserDrawerItem(R.string.browser_clone_tab, Icons.Rounded.ContentCopy, onClick = onCloneTab)

        HorizontalDivider(
            modifier = Modifier.padding(vertical = 8.dp),
            color = MaterialTheme.colorScheme.outlineVariant
        )

        DrawerSectionTitle(stringResource(R.string.browser_section_page))
        BrowserDrawerItem(R.string.find_in_page_hint, Icons.Rounded.Search, onClick = onFindInPage)
        BrowserDrawerSwitchItem(
            label = stringResource(R.string.browser_desktop_site),
            icon = Icons.Rounded.DesktopWindows,
            checked = selectedTab?.isDesktopMode == true,
            onCheckedChange = { onDesktopModeChange() }
        )
        BrowserDrawerItem(R.string.browser_add_bookmark, Icons.Rounded.BookmarkAdd, onClick = onAddBookmark)
        BrowserDrawerItem(R.string.browser_open_download, Icons.Rounded.Download, onClick = onAddDownload)
        BrowserDrawerItem(R.string.browser_print, Icons.Rounded.Print, onClick = onPrint)

        HorizontalDivider(
            modifier = Modifier.padding(vertical = 8.dp),
            color = MaterialTheme.colorScheme.outlineVariant
        )

        DrawerSectionTitle(stringResource(R.string.browser_section_history))
        BrowserDrawerItem(R.string.bookmarks, Icons.Rounded.Bookmarks, onClick = onShowBookmarks)
        BrowserDrawerItem(R.string.browser_history, Icons.Rounded.History, onClick = onShowHistory)

        HorizontalDivider(
            modifier = Modifier.padding(vertical = 8.dp),
            color = MaterialTheme.colorScheme.outlineVariant
        )

        DrawerSectionTitle(stringResource(R.string.browser_section_privacy))
        BrowserDrawerSwitchItem(
            label = stringResource(R.string.ad_block_title),
            icon = Icons.Rounded.Shield,
            checked = adBlockEnabled,
            onCheckedChange = onAdBlockChange
        )
        AdBlockSummaryRow(onOpenAdBlockPanel = onOpenAdBlockPanel)
        BrowserDrawerItem(
            titleRes = R.string.browser_clear_data,
            icon = Icons.Rounded.DeleteSweep,
            onClick = onClearData,
            tint = MaterialTheme.colorScheme.error
        )

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun AdBlockSummaryRow(onOpenAdBlockPanel: () -> Unit) {
    val stats by AdBlocker.stats.collectAsStateWithLifecycle()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 8.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.ad_block_blocked_count, stats.totalCount),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        TextButton(onClick = onOpenAdBlockPanel) {
            Text(stringResource(R.string.ad_block_details))
        }
    }
}

@Composable
private fun DrawerSectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 16.dp, top = 8.dp, bottom = 4.dp)
    )
}

@Composable
private fun BrowserDrawerItem(
    titleRes: Int,
    icon: ImageVector,
    onClick: () -> Unit,
    tint: Color? = null
) {
    NavigationDrawerItem(
        label = {
            Text(
                text = stringResource(titleRes),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        selected = false,
        onClick = onClick,
        icon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint ?: MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        colors = NavigationDrawerItemDefaults.colors(
            unselectedContainerColor = Color.Transparent
        ),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.padding(vertical = 1.dp)
    )
}

@Composable
private fun BrowserDrawerSwitchItem(
    label: String,
    icon: ImageVector,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        PadmSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun FindInPageBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onNext: () -> Unit,
    onPrev: () -> Unit,
    onClose: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.weight(1f),
                placeholder = { Text(stringResource(R.string.find_in_page_hint)) },
                singleLine = true,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                )
            )
            IconButton(onClick = onPrev) {
                Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = null)
            }
            IconButton(onClick = onNext) {
                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = null)
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.close))
            }
        }
    }
}

@Composable
private fun BrowserBackHandler(
    enabled: Boolean,
    canGoBack: () -> Boolean,
    onBack: () -> Unit
) {
    BackHandler(enabled = enabled && canGoBack(), onBack = onBack)
}

@Composable
private fun BrowserErrorHost(
    uiState: BrowserUiState,
    onRetry: () -> Unit
) {
    val message = uiState.pageError ?: return
    BrowserErrorOverlay(message = message, onRetry = onRetry)
}

@Composable
private fun BrowserMediaFab(
    viewModel: BrowserViewModel,
    onClick: () -> Unit
) {
    val videos by viewModel.detectedVideos.collectAsStateWithLifecycle()
    if (videos.isEmpty()) return

    BadgedBox(
        badge = {
            Badge(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) { Text(videos.size.toString()) }
        }
    ) {
        PadmGradientFab(
            onClick = onClick,
            contentPadding = PaddingValues(16.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Movie,
                contentDescription = stringResource(R.string.browser_videos_title),
                tint = Color.White
            )
        }
    }
}

@Composable
private fun VideoDownloadCard(
    video: DetectedVideo,
    expanded: Boolean,
    onToggle: () -> Unit,
    onDownload: (VideoVariant) -> Unit
) {
    val duration = formatDuration(video.durationMs)
    val resolution = video.resolutionLabel
    val subtitle = buildList {
        if (duration.isNotBlank()) add(duration)
        if (resolution.isNotBlank()) add(resolution)
        if (video.host.isNotBlank()) add(video.host)
    }.joinToString(" • ")

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggle),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(42.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Rounded.Movie,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = video.title.ifBlank { stringResource(R.string.browser_videos_title) },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (subtitle.isNotBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (video.isPlaying) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.tertiaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Spacer(Modifier.width(3.dp))
                            Text(
                                text = stringResource(R.string.browser_video_playing),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            when {
                video.variants.isEmpty() -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.browser_video_loading_qualities),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                video.variants.size == 1 -> {
                    VideoVariantRow(
                        variant = video.variants.first(),
                        onDownload = { onDownload(video.variants.first()) }
                    )
                }

                else -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onToggle)
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.Speed,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.browser_video_choose_quality),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = if (expanded) {
                                Icons.Rounded.KeyboardArrowUp
                            } else {
                                Icons.Rounded.KeyboardArrowDown
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    AnimatedVisibility(visible = expanded) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(top = 6.dp)
                        ) {
                            video.variants.forEach { variant ->
                                VideoVariantRow(
                                    variant = variant,
                                    onDownload = { onDownload(variant) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoVariantRow(
    variant: VideoVariant,
    onDownload: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onDownload)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = variant.resolutionLabel.ifBlank {
                        stringResource(R.string.browser_video_auto_quality)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
                val details = buildList {
                    if (variant.sizeLabel.isNotBlank()) add(variant.sizeLabel)
                    if (variant.bitrate > 0) add("${variant.bitrate / 1000} kbps")
                    if (variant.isStream) add("HLS")
                }.joinToString(" • ")
                if (details.isNotBlank()) {
                    Text(
                        text = details,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Icon(
                Icons.Rounded.Download,
                contentDescription = stringResource(R.string.browser_video_download),
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun AdBlockPanel(
    enabled: Boolean,
    pageUrl: String?,
    onEnabledChange: (Boolean) -> Unit,
    onReload: () -> Unit,
    onDismiss: () -> Unit
) {
    val stats by AdBlocker.stats.collectAsStateWithLifecycle()
    val siteVersion by AdBlocker.siteVersion.collectAsStateWithLifecycle()
    val siteKey = remember(pageUrl, siteVersion) { AdBlocker.siteHost(pageUrl) }
    val siteAllowed = remember(pageUrl, siteVersion) { AdBlocker.isSiteAllowed(pageUrl) }
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(bottom = 16.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (enabled) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    },
                    modifier = Modifier.size(46.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = if (enabled) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.ad_block_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = stringResource(
                            if (enabled) R.string.ad_block_enabled else R.string.ad_block_disabled
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                PadmSwitch(checked = enabled, onCheckedChange = onEnabledChange)
            }

            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stats.pageCount.toString(),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = stringResource(R.string.ad_block_page_count),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    VerticalDivider(
                        modifier = Modifier.height(44.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    Spacer(Modifier.width(20.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stats.totalCount.toString(),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = stringResource(R.string.ad_block_session_count),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (enabled && siteKey != null) {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.ad_block_site_title, siteKey),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = stringResource(
                                    if (siteAllowed) {
                                        R.string.ad_block_site_off
                                    } else {
                                        R.string.ad_block_site_on
                                    }
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            PadmSwitch(
                                checked = !siteAllowed,
                                onCheckedChange = { blockHere ->
                                    if (AdBlocker.setSiteAllowed(pageUrl, !blockHere)) {
                                        onReload()
                                    }
                                }
                            )
                            Text(
                                text = stringResource(R.string.ad_block_site_switch),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Text(
                text = stringResource(R.string.ad_block_hosts_title),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 4.dp)
            )

            if (stats.hosts.isEmpty()) {
                Text(
                    text = stringResource(
                        if (enabled) R.string.ad_block_none_page else R.string.ad_block_disabled_hint
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 260.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp)
                ) {
                    items(stats.hosts, key = { it.host }) { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.Shield,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = item.host,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = item.count.toString(),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Text(
                text = stringResource(R.string.ad_block_reload_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
            )
        }
    }
}

private fun formatDuration(durationMs: Long): String {
    if (durationMs <= 0) return ""
    val totalSeconds = durationMs / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}

private fun suggestedVideoFileName(video: DetectedVideo, variant: VideoVariant): String {
    val rawBase = video.title
        .substringBeforeLast('.')
        .replace(Regex("[\\\\/:*?\"<>|\\r\\n\\t]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
        .take(80)
        .ifBlank { "video_${System.currentTimeMillis()}" }
    val quality = variant.resolutionLabel
    val suffix = if (quality.isNotBlank()) "-$quality" else ""
    val extension = when {
        variant.isStream -> "ts"
        else -> variant.url.substringBefore('?').substringAfterLast('.', "")
            .lowercase()
            .takeIf { it in setOf("mp4", "m4v", "webm", "ogv", "mov", "mkv") }
            ?: "mp4"
    }
    return "$rawBase$suffix.$extension"
}

class PadmVideoBridge(
    private val onReport: (String) -> Unit
) {
    @JavascriptInterface
    fun onReport(payload: String) {
        if (payload.isNotBlank() && payload.length <= 64_000) onReport(payload)
    }
}

@Composable
private fun BrowserErrorOverlay(
    message: String,
    onRetry: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.size(88.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Rounded.CloudOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(40.dp)
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
            Text(
                text = stringResource(R.string.browser_error_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = message.ifBlank { stringResource(R.string.browser_error_message) },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            Spacer(Modifier.height(20.dp))
            Button(onClick = onRetry) {
                Text(stringResource(R.string.retry))
            }
        }
    }
}

private fun normalizeUrl(input: String): String {
    val trimmed = input.trim()
    if (trimmed.isEmpty()) return BROWSER_HOME_URL
    if (trimmed.startsWith("http://") || trimmed.startsWith("https://") ||
        trimmed.startsWith("about:") || trimmed.startsWith("file:")
    ) {
        return trimmed
    }
    if (trimmed.contains(" ")) {
        return "https://www.google.com/search?q=" + URLEncoder.encode(trimmed, "UTF-8")
    }
    return if (trimmed.contains(".")) {
        "https://$trimmed"
    } else {
        "https://www.google.com/search?q=" + URLEncoder.encode(trimmed, "UTF-8")
    }
}

private const val DESKTOP_USER_AGENT =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36"
