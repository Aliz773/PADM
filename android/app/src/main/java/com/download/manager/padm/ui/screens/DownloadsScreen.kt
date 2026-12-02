package com.download.manager.padm.ui.screens

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.download.manager.padm.R
import com.download.manager.padm.domain.model.Download
import com.download.manager.padm.domain.model.DownloadStatus
import com.download.manager.padm.domain.usecase.ConflictResolution
import com.download.manager.padm.download.engine.DownloadActions
import com.download.manager.padm.download.engine.FileUtils
import com.download.manager.padm.ui.components.DownloadStatusBadge
import com.download.manager.padm.ui.components.PadmEmptyState
import com.download.manager.padm.ui.components.PadmGradientFab
import com.download.manager.padm.ui.components.PadmLinearProgressIndicator
import com.download.manager.padm.ui.components.PadmTopAppBar
import com.download.manager.padm.ui.components.fileTypeIconRes
import com.download.manager.padm.ui.components.labelRes
import com.download.manager.padm.ui.viewmodel.DownloadsViewModel
import kotlinx.coroutines.launch
import java.io.File

private val downloadFilters = listOf("ALL", "DOWNLOADING", "PAUSED", "COMPLETED", "FAILED")

@Composable
fun DownloadsScreen(
    viewModel: DownloadsViewModel,
    onDownloadClick: (Long) -> Unit,
    onStatisticsClick: () -> Unit,
    initialUrl: String? = null
) {
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    var showBottomSheet by rememberSaveable { mutableStateOf(initialUrl != null) }
    var selectedFilter by rememberSaveable { mutableStateOf(downloadFilters.first()) }
    var searchActive by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showMenu by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val searchFocus = remember { FocusRequester() }

    LaunchedEffect(initialUrl) {
        if (initialUrl != null) showBottomSheet = true
    }
    LaunchedEffect(searchActive) {
        if (searchActive) searchFocus.requestFocus()
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        scope.launch {
            try {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    val text = input.bufferedReader().use { it.readText() }
                    val urls = text.lineSequence()
                        .map { it.trim() }
                        .filter { it.startsWith("http://") || it.startsWith("https://") }
                        .toList()
                    if (urls.isEmpty()) {
                        Toast.makeText(context, R.string.no_urls_found_in_file, Toast.LENGTH_SHORT).show()
                        return@launch
                    }
                    val autoStart = viewModel.isAutoStartEnabled()
                    urls.forEach { url ->
                        val name = url.substringAfterLast("/").substringBefore("?").ifBlank {
                            "download_${System.currentTimeMillis()}"
                        }
                        viewModel.addDownload(
                            url = url,
                            fileName = name,
                            threadCount = 4,
                            resolution = ConflictResolution.RENAME,
                            startNow = autoStart
                        )
                    }
                    Toast.makeText(
                        context,
                        context.getString(R.string.imported_links_to_queue, urls.size),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            } catch (_: Exception) {
                Toast.makeText(context, R.string.failed_to_import_file, Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun importFromClipboard() {
        try {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clipData = clipboard.primaryClip
            if (clipData == null || clipData.itemCount == 0) {
                Toast.makeText(context, R.string.clipboard_is_empty, Toast.LENGTH_SHORT).show()
                return
            }
            val text = clipData.getItemAt(0).text?.toString().orEmpty()
            val urls = text.lineSequence()
                .map { it.trim() }
                .filter { it.startsWith("http://") || it.startsWith("https://") }
                .toList()
            if (urls.isEmpty()) {
                Toast.makeText(context, R.string.no_urls_found_in_clipboard, Toast.LENGTH_SHORT).show()
                return
            }
            scope.launch {
                val autoStart = viewModel.isAutoStartEnabled()
                urls.forEach { url ->
                    val name = url.substringAfterLast("/").substringBefore("?").ifBlank {
                        "download_${System.currentTimeMillis()}"
                    }
                    viewModel.addDownload(
                        url = url,
                        fileName = name,
                        threadCount = 4,
                        resolution = ConflictResolution.RENAME,
                        startNow = autoStart
                    )
                }
                Toast.makeText(
                    context,
                    context.getString(R.string.imported_links_to_queue, urls.size),
                    Toast.LENGTH_SHORT
                ).show()
            }
        } catch (_: Exception) {
            Toast.makeText(context, R.string.failed_to_read_clipboard, Toast.LENGTH_SHORT).show()
        }
    }

    fun exportLinks() {
        try {
            val urlsText = downloads.joinToString("\n") { it.url }
            if (urlsText.isBlank()) {
                Toast.makeText(context, R.string.no_urls_to_export, Toast.LENGTH_SHORT).show()
                return
            }
            val cacheFile = File(context.cacheDir, "exported_links.txt")
            cacheFile.writeText(urlsText)
            val uri = FileUtils.getUriForFile(context, cacheFile)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(
                Intent.createChooser(intent, context.getString(R.string.share_exported_links))
            )
        } catch (_: Exception) {
            Toast.makeText(context, R.string.failed_to_export_links, Toast.LENGTH_SHORT).show()
        }
    }

    val filteredDownloads = remember(downloads, selectedFilter, searchQuery) {
        val byStatus = when (selectedFilter) {
            "DOWNLOADING" -> downloads.filter {
                it.status == DownloadStatus.DOWNLOADING ||
                    it.status == DownloadStatus.QUEUED ||
                    it.status == DownloadStatus.PENDING
            }
            "PAUSED" -> downloads.filter { it.status == DownloadStatus.PAUSED }
            "COMPLETED" -> downloads.filter { it.status == DownloadStatus.COMPLETED }
            "FAILED" -> downloads.filter { it.status == DownloadStatus.FAILED }
            else -> downloads
        }
        if (searchQuery.isBlank()) {
            byStatus
        } else {
            byStatus.filter {
                it.fileName.contains(searchQuery, ignoreCase = true) ||
                    it.url.contains(searchQuery, ignoreCase = true)
            }
        }
    }

    Scaffold(
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0, 0, 0, 0),
        topBar = {
            PadmTopAppBar(
                title = stringResource(R.string.downloads),
                actions = {
                    IconButton(onClick = {
                        if (searchActive) {
                            searchActive = false
                            searchQuery = ""
                        } else {
                            searchActive = true
                        }
                    }) {
                        Icon(
                            imageVector = if (searchActive) Icons.Rounded.Close else Icons.Rounded.Search,
                            contentDescription = stringResource(R.string.search)
                        )
                    }
                    Box {
                        IconButton(onClick = { showMenu = true }) {
                            Icon(
                                Icons.Rounded.MoreVert,
                                contentDescription = stringResource(R.string.more_options)
                            )
                        }
                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false },
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = MaterialTheme.shapes.medium
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.import_links)) },
                                leadingIcon = { Icon(Icons.Rounded.ContentPaste, null) },
                                onClick = {
                                    showMenu = false
                                    showImportDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.export_links)) },
                                leadingIcon = { Icon(Icons.Rounded.Share, null) },
                                onClick = {
                                    showMenu = false
                                    exportLinks()
                                }
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.statistics)) },
                                leadingIcon = { Icon(Icons.Rounded.BarChart, null) },
                                onClick = {
                                    showMenu = false
                                    onStatisticsClick()
                                }
                            )
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            AnimatedVisibility(
                visible = !searchActive,
                enter = scaleIn() + fadeIn(),
                exit = scaleOut() + fadeOut()
            ) {
                PadmGradientFab(onClick = { showBottomSheet = true }) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = Color.White
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.new_download),
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            AnimatedVisibility(
                visible = searchActive,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .focusRequester(searchFocus),
                    placeholder = { Text(stringResource(R.string.search_downloads)) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.clear))
                            }
                        }
                    },
                    singleLine = true,
                    shape = CircleShape
                )
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(downloadFilters) { filter ->
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = {
                            Text(
                                text = stringResource(filterLabel(filter)),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                }
            }

            if (filteredDownloads.isEmpty()) {
                PadmEmptyState(
                    iconRes = R.drawable.padm_empty_downloads,
                    title = stringResource(
                        if (searchActive && searchQuery.isNotBlank()) R.string.no_results
                        else R.string.no_downloads_here
                    ),
                    subtitle = stringResource(R.string.empty_downloads_subtitle),
                    action = {
                        Button(onClick = { showBottomSheet = true }) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.new_download))
                        }
                    }
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filteredDownloads, key = { it.id }) { download ->
                        var showRenameDialog by remember { mutableStateOf(false) }
                        var showPropertiesDialog by remember { mutableStateOf(false) }
                        var showDeleteDialog by remember { mutableStateOf(false) }

                        DownloadItem(
                            modifier = Modifier.animateItem(),
                            download = download,
                            onPause = { viewModel.pauseDownload(download.id) },
                            onResume = { viewModel.resumeDownload(download.id) },
                            onOpen = { DownloadActions.openFile(context, download) },
                            onInstall = { DownloadActions.install(context, download) },
                            onShare = { DownloadActions.shareFile(context, download) },
                            onOpenFolder = { DownloadActions.openFolder(context, download) },
                            onRedownload = {
                                DownloadActions.redownload(context, download) { action ->
                                    if (action == "REPLACE" || action == "RENAME") {
                                        viewModel.redownload(download)
                                    }
                                }
                            },
                            onRemove = { showDeleteDialog = true },
                            onRename = { showRenameDialog = true },
                            onProperties = { showPropertiesDialog = true },
                            onMoveToCategory = { viewModel.moveDownloadToCategory(context, download) },
                            onClick = { onDownloadClick(download.id) }
                        )

                        if (showRenameDialog) {
                            RenameDialog(
                                currentName = download.fileName,
                                onDismiss = { showRenameDialog = false },
                                onRename = { newName ->
                                    viewModel.renameDownload(download, newName)
                                    showRenameDialog = false
                                }
                            )
                        }
                        if (showDeleteDialog) {
                            DeleteConfirmDialog(
                                onDismiss = { showDeleteDialog = false },
                                onDelete = { deleteFile ->
                                    viewModel.removeDownload(download, deleteFile)
                                    showDeleteDialog = false
                                }
                            )
                        }
                        if (showPropertiesDialog) {
                            PropertiesDialog(
                                download = download,
                                onDismiss = { showPropertiesDialog = false }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showBottomSheet) {
        AddDownloadBottomSheet(
            initialUrl = initialUrl.orEmpty(),
            checkDuplicate = viewModel::isFileNameTaken,
            checkResumable = viewModel::hasResumableDownload,
            onDismiss = { showBottomSheet = false },
            onAdd = { url, name, threads, resolution, checksum, speedLimit, userAgent, referer, startNow ->
                scope.launch {
                    viewModel.addDownload(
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
                showBottomSheet = false
            }
        )
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            title = { Text(stringResource(R.string.import_links)) },
            text = {
                Column {
                    Text(
                        text = stringResource(R.string.choose_import_source),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.import_from_clipboard)) },
                        leadingContent = { Icon(Icons.Rounded.ContentPaste, contentDescription = null) },
                        modifier = Modifier.clickable {
                            showImportDialog = false
                            importFromClipboard()
                        }
                    )
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.import_from_txt)) },
                        leadingContent = { Icon(Icons.Rounded.FileOpen, contentDescription = null) },
                        modifier = Modifier.clickable {
                            showImportDialog = false
                            filePickerLauncher.launch("text/plain")
                        }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showImportDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

private fun filterLabel(filter: String): Int = when (filter) {
    "DOWNLOADING" -> R.string.filter_downloading
    "PAUSED" -> R.string.filter_paused
    "COMPLETED" -> R.string.filter_completed
    "FAILED" -> R.string.filter_failed
    else -> R.string.filter_all
}

@Composable
fun DownloadItem(
    download: Download,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onOpen: () -> Unit,
    onInstall: () -> Unit,
    onShare: () -> Unit,
    onOpenFolder: () -> Unit,
    onRedownload: () -> Unit,
    onRemove: () -> Unit,
    onRename: () -> Unit,
    onProperties: () -> Unit,
    onMoveToCategory: () -> Unit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showMenu by remember { mutableStateOf(false) }
    val hasKnownTotal = download.totalBytes > 0
    val progress = if (hasKnownTotal) {
        (download.downloadedBytes.toFloat() / download.totalBytes.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "downloadProgress"
    )
    val sizeText = if (download.totalBytes > 0) {
        FileUtils.formatSize(download.totalBytes)
    } else {
        stringResource(R.string.unknown_size)
    }

    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(46.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Image(
                            painter = painterResource(download.fileTypeIconRes()),
                            contentDescription = null,
                            modifier = Modifier.size(31.dp)
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = download.fileName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = stringResource(download.status.labelRes()) + " • " + sizeText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(4.dp))
                IconButton(
                    onClick = {
                        when {
                            download.status == DownloadStatus.COMPLETED -> onOpen()
                            download.status == DownloadStatus.DOWNLOADING -> onPause()
                            else -> onResume()
                        }
                    }
                ) {
                    Icon(
                        imageVector = when (download.status) {
                            DownloadStatus.COMPLETED -> Icons.AutoMirrored.Rounded.OpenInNew
                            DownloadStatus.DOWNLOADING -> Icons.Rounded.Pause
                            else -> Icons.Rounded.PlayArrow
                        },
                        contentDescription = stringResource(
                            when (download.status) {
                                DownloadStatus.COMPLETED -> R.string.open
                                DownloadStatus.DOWNLOADING -> R.string.action_pause
                                else -> R.string.action_resume
                            }
                        )
                    )
                }
                Box {
                    IconButton(onClick = { showMenu = true }) {
                        Icon(
                            Icons.Rounded.MoreVert,
                            contentDescription = stringResource(R.string.more_options)
                        )
                    }
                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false },
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = MaterialTheme.shapes.medium
                    ) {
                        val isPackage = download.fileName.lowercase().run {
                            endsWith(".apk") || endsWith(".xapk") || endsWith(".apks") || endsWith(".aab")
                        }
                        if (download.status == DownloadStatus.COMPLETED) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.open)) },
                                onClick = { onOpen(); showMenu = false },
                                leadingIcon = { Icon(Icons.AutoMirrored.Rounded.OpenInNew, null) }
                            )
                            if (isPackage) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.install)) },
                                    onClick = { onInstall(); showMenu = false },
                                    leadingIcon = { Icon(Icons.Rounded.SystemUpdate, null) }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.share)) },
                                onClick = { onShare(); showMenu = false },
                                leadingIcon = { Icon(Icons.Rounded.Share, null) }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.open_folder)) },
                                onClick = { onOpenFolder(); showMenu = false },
                                leadingIcon = { Icon(Icons.Rounded.FolderOpen, null) }
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.move_to_category)) },
                                onClick = { onMoveToCategory(); showMenu = false },
                                leadingIcon = { Icon(Icons.AutoMirrored.Rounded.DriveFileMove, null) }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.redownload)) },
                            onClick = { onRedownload(); showMenu = false },
                            leadingIcon = { Icon(Icons.Rounded.Refresh, null) }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.rename)) },
                            onClick = { onRename(); showMenu = false },
                            leadingIcon = { Icon(Icons.Rounded.Edit, null) }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.properties)) },
                            onClick = { onProperties(); showMenu = false },
                            leadingIcon = { Icon(Icons.Rounded.Info, null) }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = stringResource(R.string.remove),
                                    color = MaterialTheme.colorScheme.error
                                )
                            },
                            onClick = { onRemove(); showMenu = false },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.Delete,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        )
                    }
                }
            }

            val showProgress = download.status != DownloadStatus.COMPLETED &&
                download.status != DownloadStatus.CANCELED
            if (showProgress) {
                Spacer(Modifier.height(14.dp))
                if (hasKnownTotal) {
                    PadmLinearProgressIndicator(
                        progress = animatedProgress,
                        modifier = Modifier.fillMaxWidth(),
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                    )
                } else {
                    // HLS playlists have no Content-Length, so a determinate
                    // bar would sit at 0% for the whole download.
                    PadmLinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth(),
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (hasKnownTotal) {
                            stringResource(R.string.progress_percent, (progress * 100).toInt())
                        } else {
                            stringResource(R.string.status_downloading)
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1
                    )
                    Spacer(Modifier.weight(1f))
                    if (download.status == DownloadStatus.DOWNLOADING) {
                        Text(
                            text = stringResource(
                                R.string.speed_label,
                                FileUtils.formatSize(download.currentSpeed)
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1
                        )
                    } else {
                        DownloadStatusBadge(download.status)
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (hasKnownTotal) {
                        stringResource(
                            R.string.downloaded_of_total,
                            FileUtils.formatSize(download.downloadedBytes),
                            FileUtils.formatSize(download.totalBytes)
                        )
                    } else {
                        stringResource(
                            R.string.downloaded_so_far,
                            FileUtils.formatSize(download.downloadedBytes)
                        )
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else if (download.status == DownloadStatus.COMPLETED) {
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.completed),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }

            if (download.status == DownloadStatus.FAILED && !download.errorMessage.isNullOrBlank()) {
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Error,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = download.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun RenameDialog(
    currentName: String,
    onDismiss: () -> Unit,
    onRename: (String) -> Unit
) {
    var name by remember { mutableStateOf(currentName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rename_download)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.file_name)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { onRename(name) },
                enabled = name.isNotBlank()
            ) {
                Text(stringResource(R.string.rename))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}

@Composable
fun DeleteConfirmDialog(
    onDismiss: () -> Unit,
    onDelete: (Boolean) -> Unit
) {
    var deleteFile by remember { mutableStateOf(true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.remove_download)) },
        text = {
            Column {
                Text(stringResource(R.string.remove_confirm_msg))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .toggleable(
                            value = deleteFile,
                            role = Role.Checkbox,
                            onValueChange = { deleteFile = it }
                        )
                        .padding(vertical = 8.dp)
                ) {
                    Checkbox(
                        checked = deleteFile,
                        onCheckedChange = null
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.also_delete_file))
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onDelete(deleteFile) },
                colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                )
            ) {
                Text(stringResource(R.string.remove))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}

@Composable
fun PropertiesDialog(
    download: Download,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.properties)) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PropertyItem(stringResource(R.string.info_name), download.fileName)
                PropertyItem(stringResource(R.string.info_url), download.url)
                PropertyItem(stringResource(R.string.info_path), download.filePath)
                PropertyItem(stringResource(R.string.info_size), FileUtils.formatSize(download.totalBytes))
                PropertyItem(stringResource(R.string.info_mime), download.mimeType ?: stringResource(R.string.unknown))
                PropertyItem(stringResource(R.string.info_status), stringResource(download.status.labelRes()))
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
        }
    )
}

@Composable
fun PropertyItem(label: String, value: String) {
    Column {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary
        )
        SelectionContainer {
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 6,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
