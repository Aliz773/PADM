@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.download.manager.padm.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.text.format.DateUtils
import android.widget.Toast
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.download.manager.padm.R
import com.download.manager.padm.data.local.entity.DownloadChunkEntity
import com.download.manager.padm.data.local.entity.DownloadEntity
import com.download.manager.padm.domain.model.DownloadStatus
import com.download.manager.padm.download.engine.DownloadActions
import com.download.manager.padm.download.engine.FileUtils
import com.download.manager.padm.ui.components.DownloadStatusBadge
import com.download.manager.padm.ui.components.PadmLinearProgressIndicator
import com.download.manager.padm.ui.components.PadmTopAppBar
import com.download.manager.padm.ui.components.fileTypeIconRes
import com.download.manager.padm.ui.components.labelRes
import com.download.manager.padm.ui.viewmodel.DownloadDetailViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.DateFormat
import java.util.Date

private enum class ChecksumResult { MATCH, MISMATCH, ERROR }

private fun verifyChecksum(context: Context, filePath: String, expectedChecksum: String): ChecksumResult {
    val normalized = FileUtils.normalizeChecksum(expectedChecksum) ?: return ChecksumResult.ERROR
    val algorithm = FileUtils.checksumAlgorithm(normalized)
    return try {
        val computed = FileUtils.calculateChecksum(context, filePath, algorithm)
            ?: return ChecksumResult.ERROR
        if (computed.equals(normalized, ignoreCase = true)) ChecksumResult.MATCH else ChecksumResult.MISMATCH
    } catch (_: Exception) {
        ChecksumResult.ERROR
    }
}

private fun progressPercent(download: DownloadEntity): Int {
    if (download.status == DownloadStatus.COMPLETED) return 100
    if (download.totalBytes <= 0L) return 0
    return ((download.downloadedBytes.coerceAtLeast(0L) * 100L) / download.totalBytes)
        .toInt()
        .coerceIn(0, 100)
}

private fun isPackageFile(fileName: String): Boolean {
    val lower = fileName.lowercase()
    return lower.endsWith(".apk") || lower.endsWith(".xapk") || lower.endsWith(".apks") ||
        lower.endsWith(".apkm") || lower.endsWith(".aab")
}

private fun fileIsAvailable(download: DownloadEntity): Boolean {
    if (download.status != DownloadStatus.COMPLETED) return true
    if (download.filePath.startsWith("content://")) return true
    return File(download.filePath.removePrefix("file://")).exists()
}

private fun isActive(status: DownloadStatus): Boolean =
    status == DownloadStatus.DOWNLOADING || status == DownloadStatus.QUEUED ||
        status == DownloadStatus.PENDING

@Composable
fun DownloadDetailScreen(
    viewModel: DownloadDetailViewModel,
    onBack: () -> Unit
) {
    val download by viewModel.download.collectAsStateWithLifecycle()
    val chunks by viewModel.chunks.collectAsStateWithLifecycle()
    var showDeleteDialog by remember { mutableStateOf(false) }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            PadmTopAppBar(
                title = stringResource(R.string.details),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.back)
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { showDeleteDialog = true }) {
                        Icon(
                            Icons.Rounded.Delete,
                            contentDescription = stringResource(R.string.remove),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            )
        }
    ) { padding ->
        val current = download
        if (current == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .navigationBarsPadding()
            ) {
                DetailHeader(
                    download = current,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
                ActionButtons(
                    download = current,
                    viewModel = viewModel,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                Spacer(Modifier.height(12.dp))
                DetailTabs(
                    download = current,
                    chunks = chunks,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(stringResource(R.string.remove_download)) },
            text = { Text(stringResource(R.string.detail_remove_confirm)) },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false
                        viewModel.cancel()
                        onBack()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text(stringResource(R.string.remove))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}

@Composable
fun DetailHeader(
    download: DownloadEntity,
    modifier: Modifier = Modifier
) {
    val percent = progressPercent(download)
    val animatedProgress by animateFloatAsState(
        targetValue = percent / 100f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "detailProgress"
    )
    val active = isActive(download.status)
    val indeterminate = active && download.totalBytes <= 0L

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(56.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        androidx.compose.foundation.Image(
                            painter = androidx.compose.ui.res.painterResource(
                                download.toDomain().fileTypeIconRes()
                            ),
                            contentDescription = null,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = download.fileName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        DownloadStatusBadge(download.status)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = FileUtils.formatSize(
                                if (download.totalBytes > 0L) download.totalBytes else download.downloadedBytes
                            ),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (indeterminate) {
                        stringResource(R.string.status_downloading)
                    } else {
                        stringResource(R.string.progress_percent, percent)
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = if (download.totalBytes > 0L) {
                        stringResource(
                            R.string.downloaded_of_total,
                            FileUtils.formatSize(download.downloadedBytes),
                            FileUtils.formatSize(download.totalBytes)
                        )
                    } else {
                        stringResource(
                            R.string.downloaded_label,
                            FileUtils.formatSize(download.downloadedBytes)
                        )
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(6.dp))
            if (indeterminate) {
                PadmLinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                )
            } else {
                PadmLinearProgressIndicator(
                    progress = animatedProgress,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp),
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                )
            }

            if (active) {
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = stringResource(
                            R.string.speed_label,
                            FileUtils.formatSize(download.currentSpeed)
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1
                    )
                    if (download.status == DownloadStatus.DOWNLOADING && download.eta > 0L) {
                        Text(
                            text = stringResource(
                                R.string.detail_eta,
                                DateUtils.formatElapsedTime(download.eta)
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ActionButtons(
    download: DownloadEntity,
    viewModel: DownloadDetailViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var checksumResult by remember { mutableStateOf<ChecksumResult?>(null) }
    var isCalculating by remember { mutableStateOf(false) }
    val isPackage = isPackageFile(download.fileName)
    val fileAvailable = fileIsAvailable(download)
    val fileActionsEnabled = download.status == DownloadStatus.COMPLETED && fileAvailable

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            when (download.status) {
                DownloadStatus.COMPLETED -> {
                    Button(
                        onClick = {
                            if (isPackage) {
                                DownloadActions.install(context, download.toDomain())
                            } else {
                                DownloadActions.openFile(context, download.toDomain())
                            }
                        },
                        enabled = fileAvailable,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            if (isPackage) Icons.Rounded.SystemUpdate else Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(
                                if (isPackage) R.string.install else R.string.open
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                DownloadStatus.DOWNLOADING -> {
                    Button(
                        onClick = { viewModel.pause() },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Pause, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.action_pause), maxLines = 1)
                    }
                }
                else -> {
                    Button(
                        onClick = { viewModel.resume() },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(
                                if (download.status == DownloadStatus.FAILED) R.string.retry
                                else R.string.action_resume
                            ),
                            maxLines = 1
                        )
                    }
                }
            }

            FilledTonalIconButton(
                onClick = { DownloadActions.shareFile(context, download.toDomain()) },
                enabled = fileActionsEnabled
            ) {
                Icon(Icons.Rounded.Share, contentDescription = stringResource(R.string.share))
            }
            FilledTonalIconButton(
                onClick = { DownloadActions.openFolder(context, download.toDomain()) },
                enabled = fileActionsEnabled
            ) {
                Icon(Icons.Rounded.FolderOpen, contentDescription = stringResource(R.string.open_folder))
            }
        }

        if (!fileAvailable) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.detail_file_missing),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Text(
                            text = stringResource(R.string.detail_file_missing_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TextButton(onClick = { viewModel.redownload() }) {
                        Text(stringResource(R.string.redownload))
                    }
                }
            }
        }

        if (download.status == DownloadStatus.FAILED && !download.errorMessage.isNullOrBlank()) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = stringResource(R.string.detail_error_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = download.errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (download.status == DownloadStatus.COMPLETED && !download.checksum.isNullOrBlank()) {
            OutlinedButton(
                onClick = {
                    isCalculating = true
                    checksumResult = null
                    scope.launch {
                        val result = withContext(Dispatchers.IO) {
                            verifyChecksum(context, download.filePath, download.checksum)
                        }
                        checksumResult = result
                        isCalculating = false
                    }
                },
                enabled = !isCalculating && fileAvailable,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isCalculating) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.calculating))
                } else {
                    Icon(Icons.Rounded.Verified, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.verify_checksum))
                }
            }

            checksumResult?.let { result ->
                val isMatch = result == ChecksumResult.MATCH
                val color = when (result) {
                    ChecksumResult.MATCH -> MaterialTheme.colorScheme.primary
                    ChecksumResult.MISMATCH, ChecksumResult.ERROR -> MaterialTheme.colorScheme.error
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isMatch) {
                        Icon(
                            Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = color,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(
                        text = stringResource(
                            when (result) {
                                ChecksumResult.MATCH -> R.string.checksum_match
                                ChecksumResult.MISMATCH -> R.string.checksum_mismatch
                                ChecksumResult.ERROR -> R.string.checksum_error
                            }
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = color,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun DetailTabs(
    download: DownloadEntity,
    chunks: List<DownloadChunkEntity>,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf(
        stringResource(R.string.tab_info),
        stringResource(R.string.tab_threads),
        stringResource(R.string.tab_chunks)
    )

    Column(modifier = modifier.fillMaxSize()) {
        PrimaryTabRow(selectedTabIndex = selectedTab) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTab == index,
                    onClick = { selectedTab = index },
                    text = {
                        Text(
                            text = title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                )
            }
        }
        Crossfade(
            targetState = selectedTab,
            modifier = Modifier.weight(1f),
            label = "detailTabContent"
        ) { tab ->
            when (tab) {
                0 -> InfoTab(download)
                1 -> ThreadsTab(chunks)
                else -> ChunksTab(chunks)
            }
        }
    }
}

@Composable
fun InfoTab(download: DownloadEntity) {
    val context = LocalContext.current
    val clipboardManager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager

    fun copy(label: String, value: String, confirmation: Int) {
        clipboardManager.setPrimaryClip(ClipData.newPlainText(label, value))
        Toast.makeText(context, confirmation, Toast.LENGTH_SHORT).show()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = stringResource(R.string.detail_section_file),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 4.dp)
            )
        }
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                Column {
                    InfoRow(
                        label = stringResource(R.string.info_name),
                        value = download.fileName
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    InfoRow(
                        label = stringResource(R.string.info_url),
                        value = download.url,
                        onCopy = {
                            copy(
                                "PADM URL",
                                download.url,
                                R.string.detail_url_copied
                            )
                        }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    InfoRow(
                        label = stringResource(R.string.info_path),
                        value = download.filePath,
                        onCopy = {
                            copy(
                                "PADM PATH",
                                download.filePath,
                                R.string.detail_path_copied
                            )
                        }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    InfoRow(
                        label = stringResource(R.string.info_size),
                        value = FileUtils.formatSize(
                            if (download.totalBytes > 0L) download.totalBytes
                            else download.downloadedBytes
                        )
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    InfoRow(
                        label = stringResource(R.string.info_downloaded),
                        value = FileUtils.formatSize(download.downloadedBytes)
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    InfoRow(
                        label = stringResource(R.string.info_mime),
                        value = download.mimeType ?: stringResource(R.string.unknown)
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    InfoRow(
                        label = stringResource(R.string.info_date),
                        value = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                            .format(Date(download.createdAt))
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    InfoRow(
                        label = stringResource(R.string.info_status),
                        value = stringResource(download.status.labelRes())
                    )
                    if (!download.checksum.isNullOrBlank()) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        InfoRow(
                            label = stringResource(R.string.checksum_label),
                            value = download.checksum.orEmpty()
                        )
                    }
                }
            }
        }

        item {
            Button(
                onClick = {
                    val allInfo = buildString {
                        appendLine("${context.getString(R.string.info_name)}: ${download.fileName}")
                        appendLine("${context.getString(R.string.info_url)}: ${download.url}")
                        appendLine("${context.getString(R.string.info_path)}: ${download.filePath}")
                        appendLine("${context.getString(R.string.info_size)}: ${FileUtils.formatSize(download.totalBytes)}")
                        appendLine("${context.getString(R.string.info_mime)}: ${download.mimeType ?: context.getString(R.string.unknown)}")
                        append("${context.getString(R.string.info_status)}: ${context.getString(download.status.labelRes())}")
                    }
                    copy("PADM", allInfo, R.string.info_copied)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.copy_all_information), maxLines = 1)
            }
        }
    }
}

@Composable
fun InfoRow(
    label: String,
    value: String,
    onCopy: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(2.dp))
            SelectionContainer {
                Text(
                    text = value,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 8,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (onCopy != null) {
            IconButton(onClick = onCopy) {
                Icon(
                    Icons.Rounded.ContentCopy,
                    contentDescription = stringResource(R.string.copy)
                )
            }
        }
    }
}

@Composable
fun ThreadsTab(chunks: List<DownloadChunkEntity>) {
    if (chunks.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(R.string.detail_no_chunks),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.total_threads),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = chunks.size.toString(),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.completed),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "${chunks.count { it.status == DownloadStatus.COMPLETED }} / ${chunks.size}",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.detail_active),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = chunks.count { isActive(it.status) }.toString(),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }

        items(chunks, key = { it.id }) { chunk ->
            ThreadCard(chunk)
        }
    }
}

@Composable
private fun ThreadCard(chunk: DownloadChunkEntity) {
    val hasKnownSize = chunk.endByte >= chunk.startByte && chunk.endByte >= 0L
    val length = if (hasKnownSize) (chunk.endByte - chunk.startByte + 1).coerceAtLeast(0L) else 0L
    val downloaded = chunk.downloadedBytes.coerceIn(0L, if (length > 0L) length else Long.MAX_VALUE)
    val progress = if (length > 0L) downloaded.toFloat() / length.toFloat() else 0f
    val indeterminate = !hasKnownSize && isActive(chunk.status)

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.thread_number, chunk.chunkIndex + 1),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                DownloadStatusBadge(chunk.status)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (hasKnownSize) {
                    stringResource(R.string.range_label, chunk.startByte, chunk.endByte)
                } else {
                    stringResource(R.string.detail_thread_stream)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (indeterminate) {
                PadmLinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                )
            } else {
                PadmLinearProgressIndicator(
                    progress = progress.coerceIn(0f, 1f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                )
            }
            Text(
                text = if (hasKnownSize) {
                    stringResource(
                        R.string.detail_thread_progress,
                        FileUtils.formatSize(downloaded),
                        FileUtils.formatSize(length)
                    )
                } else {
                    stringResource(R.string.downloaded_label, FileUtils.formatSize(downloaded))
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun ChunksTab(chunks: List<DownloadChunkEntity>) {
    if (chunks.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(R.string.detail_no_chunks),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(chunks, key = { it.id }) { chunk ->
            val hasKnownSize = chunk.endByte >= chunk.startByte && chunk.endByte >= 0L
            val length = if (hasKnownSize) (chunk.endByte - chunk.startByte + 1).coerceAtLeast(0L) else 0L
            val downloaded = chunk.downloadedBytes.coerceIn(0L, if (length > 0L) length else Long.MAX_VALUE)
            val percent = if (length > 0L) {
                ((downloaded * 100L) / length).toInt().coerceIn(0, 100)
            } else {
                0
            }

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.chunk_number, chunk.chunkIndex + 1),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (hasKnownSize) {
                            Text(
                                text = stringResource(R.string.detail_chunk_percent, percent),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = if (hasKnownSize) {
                            "${chunk.startByte} – ${chunk.endByte}"
                        } else {
                            stringResource(R.string.detail_thread_stream)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (hasKnownSize) {
                        PadmLinearProgressIndicator(
                            progress = if (length > 0L) downloaded.toFloat() / length.toFloat() else 0f,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                        )
                    }
                }
            }
        }
    }
}
