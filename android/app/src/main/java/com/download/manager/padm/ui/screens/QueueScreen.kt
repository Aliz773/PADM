package com.download.manager.padm.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Queue
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.download.manager.padm.R
import com.download.manager.padm.domain.model.DownloadStatus
import com.download.manager.padm.download.engine.DownloadActions
import com.download.manager.padm.ui.components.PadmEmptyState
import com.download.manager.padm.ui.components.PadmTopAppBar
import com.download.manager.padm.ui.viewmodel.DownloadsViewModel

@Composable
fun QueueScreen(
    viewModel: DownloadsViewModel,
    onDownloadClick: (Long) -> Unit
) {
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var searchActive by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    val searchFocus = remember { FocusRequester() }

    LaunchedEffect(searchActive) {
        if (searchActive) searchFocus.requestFocus()
    }

    val queueDownloads = remember(downloads, searchQuery) {
        downloads
            .filter {
                it.status == DownloadStatus.DOWNLOADING ||
                    it.status == DownloadStatus.PENDING ||
                    it.status == DownloadStatus.QUEUED ||
                    it.status == DownloadStatus.PAUSED
            }
            .filter {
                searchQuery.isBlank() ||
                    it.fileName.contains(searchQuery, ignoreCase = true) ||
                    it.url.contains(searchQuery, ignoreCase = true)
            }
    }
    val isAnyDownloading = queueDownloads.any { it.status == DownloadStatus.DOWNLOADING }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            PadmTopAppBar(
                title = stringResource(R.string.queue),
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
                    if (queueDownloads.isNotEmpty()) {
                        FilledTonalIconButton(
                            onClick = {
                                if (isAnyDownloading) {
                                    queueDownloads
                                        .filter { it.status == DownloadStatus.DOWNLOADING }
                                        .forEach { viewModel.pauseDownload(it.id) }
                                } else {
                                    queueDownloads
                                        .filter {
                                            it.status == DownloadStatus.PAUSED ||
                                                it.status == DownloadStatus.PENDING ||
                                                it.status == DownloadStatus.QUEUED
                                        }
                                        .forEach { viewModel.resumeDownload(it.id) }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = if (isAnyDownloading) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = stringResource(
                                    if (isAnyDownloading) R.string.pause_all else R.string.resume_all
                                )
                            )
                        }
                    }
                }
            )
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

            if (queueDownloads.isEmpty()) {
                PadmEmptyState(
                    iconRes = R.drawable.padm_nav_queue,
                    title = stringResource(R.string.queue_is_empty),
                    subtitle = stringResource(R.string.empty_queue_subtitle)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(queueDownloads, key = { it.id }) { download ->
                        var showRenameDialog by remember { mutableStateOf(false) }
                        var showDeleteDialog by remember { mutableStateOf(false) }
                        var showPropertiesDialog by remember { mutableStateOf(false) }

                        DownloadItem(
                            modifier = Modifier.animateItem(),
                            download = download,
                            onPause = { viewModel.pauseDownload(download.id) },
                            onResume = { viewModel.resumeDownload(download.id) },
                            onOpen = { DownloadActions.openFile(context, download) },
                            onInstall = { DownloadActions.install(context, download) },
                            onShare = { DownloadActions.shareFile(context, download) },
                            onOpenFolder = { DownloadActions.openFolder(context, download) },
                            onRedownload = { viewModel.redownload(download) },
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
}
