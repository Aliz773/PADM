package com.download.manager.padm.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.download.manager.padm.R
import com.download.manager.padm.download.engine.DownloadActions
import com.download.manager.padm.download.engine.FileUtils
import com.download.manager.padm.ui.components.PadmEmptyState
import com.download.manager.padm.ui.components.PadmTopAppBar
import com.download.manager.padm.ui.components.labelRes
import com.download.manager.padm.ui.viewmodel.DownloadsViewModel

@Composable
fun CategoryDetailScreen(
    category: String,
    viewModel: DownloadsViewModel,
    onBack: () -> Unit,
    onDownloadClick: (Long) -> Unit
) {
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val fileCategory = remember(category) {
        runCatching { FileUtils.FileCategory.valueOf(category) }.getOrNull()
    }
    val title = fileCategory?.let { stringResource(it.labelRes()) } ?: category

    val categoryDownloads = remember(downloads, category) {
        downloads.filter { it.category.equals(category, ignoreCase = true) }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            PadmTopAppBar(
                title = title,
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.back)
                        )
                    }
                }
            )
        }
    ) { padding ->
        if (categoryDownloads.isEmpty()) {
            PadmEmptyState(
                iconRes = R.drawable.padm_nav_categories,
                title = stringResource(R.string.no_downloads_here),
                subtitle = stringResource(R.string.empty_category_subtitle),
                modifier = Modifier.padding(padding)
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(categoryDownloads, key = { it.id }) { download ->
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
