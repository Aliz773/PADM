package com.download.manager.padm.ui

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.download.manager.padm.data.local.database.AppDatabase
import com.download.manager.padm.domain.usecase.PauseDownloadUseCase
import com.download.manager.padm.domain.usecase.ResumeDownloadUseCase
import com.download.manager.padm.ui.components.PadmNavigationBar
import com.download.manager.padm.ui.components.PadmNavigationRail
import com.download.manager.padm.ui.components.PadmTab
import com.download.manager.padm.ui.navigation.Browser
import com.download.manager.padm.ui.navigation.Categories
import com.download.manager.padm.ui.navigation.CategoryDetail
import com.download.manager.padm.ui.navigation.DownloadDetail
import com.download.manager.padm.ui.navigation.Downloads
import com.download.manager.padm.ui.navigation.Queue
import com.download.manager.padm.ui.navigation.Settings
import com.download.manager.padm.ui.navigation.Statistics
import com.download.manager.padm.ui.screens.CategoriesScreen
import com.download.manager.padm.ui.screens.CategoryDetailScreen
import com.download.manager.padm.ui.screens.DownloadDetailScreen
import com.download.manager.padm.ui.screens.DownloadsScreen
import com.download.manager.padm.ui.screens.QueueScreen
import com.download.manager.padm.ui.screens.SettingsScreen
import com.download.manager.padm.ui.screens.StatisticsScreen
import com.download.manager.padm.presentation.browser.BrowserScreen
import com.download.manager.padm.ui.viewmodel.BrowserViewModel
import com.download.manager.padm.ui.viewmodel.CategoriesViewModel
import com.download.manager.padm.ui.viewmodel.DownloadDetailViewModel
import com.download.manager.padm.ui.viewmodel.DownloadsViewModel
import com.download.manager.padm.ui.viewmodel.SettingsViewModel
import com.download.manager.padm.ui.viewmodel.StatisticsViewModel
import com.download.manager.padm.ui.viewmodel.UpdateViewModel
import kotlinx.coroutines.launch

@Composable
fun PadmApp(
    db: AppDatabase,
    downloadsViewModel: DownloadsViewModel,
    settingsViewModel: SettingsViewModel,
    browserViewModel: BrowserViewModel,
    categoriesViewModel: CategoriesViewModel,
    statisticsViewModel: StatisticsViewModel,
    updateViewModel: UpdateViewModel,
    pauseDownloadUseCase: PauseDownloadUseCase,
    resumeDownloadUseCase: ResumeDownloadUseCase,
    initialBrowserUrl: String? = null,
    initialBrowserToken: Long = 0L,
    initialDownloadId: Long? = null,
    initialDownloadToken: Long = 0L,
    openDownloadsToken: Long = 0L
) {
    val backStack = rememberNavBackStack(Downloads())
    val addDownloadScope = rememberCoroutineScope()
    val adBlockEnabledState = settingsViewModel.adBlockEnabled.collectAsStateWithLifecycle()

    fun tabFor(key: NavKey?): PadmTab? = when (key) {
        is Downloads -> PadmTab.DOWNLOADS
        is Queue -> PadmTab.QUEUE
        is Browser -> PadmTab.BROWSER
        is Categories -> PadmTab.CATEGORIES
        is Settings -> PadmTab.SETTINGS
        else -> null
    }

    // Keep a tab selected even while a detail screen is on top. The bottom
    // navigation stays available everywhere instead of disappearing after
    // opening a download/category detail or the browser.
    val selectedTab = backStack.asReversed().firstNotNullOfOrNull { tabFor(it) } ?: PadmTab.DOWNLOADS
    val showNavigation = true

    fun navigateToTab(tab: PadmTab) {
        // Always read the live back stack here. The previous version captured
        // `currentTab` from an older composition, so a tab tap could be
        // ignored and only the hardware back button worked.
        //
        // Only treat the tap as a no-op when the tab itself is the single
        // root entry. If a detail screen is stacked on top, tapping the
        // highlighted tab must still return to that tab's root.
        if (backStack.size == 1 && tabFor(backStack.lastOrNull()) == tab) return
        val destination: NavKey = when (tab) {
            PadmTab.DOWNLOADS -> Downloads()
            PadmTab.QUEUE -> Queue
            PadmTab.BROWSER -> Browser
            PadmTab.CATEGORIES -> Categories
            PadmTab.SETTINGS -> Settings
        }
        // Reset to a single root. Clearing first also drops any detail screens
        // that were stacked above the tab, so a tab tap can never leave an old
        // Browser/detail entry reachable with the system back button.
        backStack.clear()
        backStack.add(destination)
    }

    LaunchedEffect(initialBrowserUrl, initialBrowserToken) {
        val target = initialBrowserUrl ?: return@LaunchedEffect
        browserViewModel.addTab(target, target)
        navigateToTab(PadmTab.BROWSER)
    }

    LaunchedEffect(initialDownloadId, initialDownloadToken) {
        val downloadId = initialDownloadId ?: return@LaunchedEffect
        val current = backStack.lastOrNull()
        if (current !is DownloadDetail || current.downloadId != downloadId) {
            backStack.add(DownloadDetail(downloadId))
        }
    }

    LaunchedEffect(openDownloadsToken) {
        if (openDownloadsToken <= 0L) return@LaunchedEffect
        navigateToTab(PadmTab.DOWNLOADS)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val useNavigationRail = maxWidth >= 600.dp

        Column(modifier = Modifier.fillMaxSize()) {
            Row(modifier = Modifier.weight(1f)) {
                if (showNavigation && useNavigationRail) {
                    PadmNavigationRail(
                        selected = selectedTab,
                        onSelect = ::navigateToTab
                    )
                }

                Box(modifier = Modifier.weight(1f)) {
                    NavDisplay(
                        backStack = backStack,
                        onBack = { if (backStack.size > 1) backStack.removeLastOrNull() },
                        // Material 3 "shared axis" feel: the incoming screen
                        // settles slowly while the old one leaves a little
                        // faster, so navigation reads as soft rather than snappy.
                        transitionSpec = {
                            (
                                fadeIn(animationSpec = tween(320, easing = LinearOutSlowInEasing)) +
                                    scaleIn(
                                        initialScale = 0.94f,
                                        animationSpec = tween(320, easing = LinearOutSlowInEasing)
                                    )
                                ) togetherWith
                                fadeOut(animationSpec = tween(200, easing = FastOutLinearInEasing))
                        },
                        popTransitionSpec = {
                            fadeIn(animationSpec = tween(300, easing = LinearOutSlowInEasing)) togetherWith
                                (
                                    fadeOut(animationSpec = tween(200, easing = FastOutLinearInEasing)) +
                                        scaleOut(
                                            targetScale = 0.97f,
                                            animationSpec = tween(240, easing = FastOutLinearInEasing)
                                        )
                                    )
                        },
                        entryProvider = entryProvider {
                            entry<Downloads> { key ->
                                DownloadsScreen(
                                    viewModel = downloadsViewModel,
                                    initialUrl = key.url,
                                    onDownloadClick = { id -> backStack.add(DownloadDetail(id)) },
                                    onStatisticsClick = { backStack.add(Statistics) }
                                )
                            }
                            entry<Queue> {
                                QueueScreen(
                                    viewModel = downloadsViewModel,
                                    onDownloadClick = { id -> backStack.add(DownloadDetail(id)) }
                                )
                            }
                            entry<Categories> {
                                CategoriesScreen(
                                    viewModel = categoriesViewModel,
                                    onCategoryClick = { category ->
                                        backStack.add(CategoryDetail(category))
                                    }
                                )
                            }
                            entry<Browser> {
                                BrowserScreen(
                                    viewModel = browserViewModel,
                                    adBlockEnabled = adBlockEnabledState,
                                    onAdBlockChange = settingsViewModel::updateAdBlockEnabled,
                                    onAddDownload = { url, name, threads, resolution, checksum, speedLimit, userAgent, referer, startNow ->
                                        addDownloadScope.launch {
                                            downloadsViewModel.addDownload(
                                                url = url,
                                                fileName = name,
                                                threadCount = threads,
                                                resolution = resolution,
                                                checksum = checksum,
                                                speedLimitKbps = speedLimit,
                                                userAgent = userAgent,
                                                referer = referer,
                                                startNow = startNow
                                            )
                                        }
                                    },
                                    checkDuplicate = { downloadsViewModel.isFileNameTaken(it) },
                                    checkResumable = { downloadsViewModel.hasResumableDownload(it) },
                                    onNavigate = ::navigateToTab
                                )
                            }
                            entry<Statistics> {
                                StatisticsScreen(
                                    viewModel = statisticsViewModel,
                                    onBack = { if (backStack.size > 1) backStack.removeLastOrNull() }
                                )
                            }
                            entry<Settings> {
                                SettingsScreen(
                                    viewModel = settingsViewModel,
                                    updateViewModel = updateViewModel,
                                    onStatisticsClick = { backStack.add(Statistics) }
                                )
                            }
                            entry<CategoryDetail> { key ->
                                CategoryDetailScreen(
                                    category = key.category,
                                    viewModel = downloadsViewModel,
                                    onBack = { if (backStack.size > 1) backStack.removeLastOrNull() },
                                    onDownloadClick = { id -> backStack.add(DownloadDetail(id)) }
                                )
                            }
                            entry<DownloadDetail> { key ->
                                val detailViewModel: DownloadDetailViewModel = viewModel(
                                    factory = object : ViewModelProvider.Factory {
                                        override fun <T : ViewModel> create(modelClass: Class<T>): T {
                                            @Suppress("UNCHECKED_CAST")
                                            return DownloadDetailViewModel(
                                                downloadId = key.downloadId,
                                                downloadDao = db.downloadDao(),
                                                chunkDao = db.downloadChunkDao(),
                                                speedSampleDao = db.speedSampleDao(),
                                                pauseDownloadUseCase = pauseDownloadUseCase,
                                                resumeDownloadUseCase = resumeDownloadUseCase
                                            ) as T
                                        }
                                    },
                                    key = "DownloadDetail_${key.downloadId}"
                                )
                                DownloadDetailScreen(
                                    viewModel = detailViewModel,
                                    onBack = { if (backStack.size > 1) backStack.removeLastOrNull() }
                                )
                            }
                        }
                    )
                }
            }

            if (showNavigation && !useNavigationRail) {
                PadmNavigationBar(
                    selected = selectedTab,
                    onSelect = ::navigateToTab
                )
            }
        }
    }
}
