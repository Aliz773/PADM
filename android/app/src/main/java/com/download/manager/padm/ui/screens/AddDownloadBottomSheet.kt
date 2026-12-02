package com.download.manager.padm.ui.screens

import android.os.Environment
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Queue
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.download.manager.padm.R
import com.download.manager.padm.data.remote.NetworkModule
import com.download.manager.padm.domain.usecase.ConflictResolution
import com.download.manager.padm.download.engine.FileUtils
import com.download.manager.padm.download.engine.RemoteFileProbe
import com.download.manager.padm.ui.components.PadmGradientButton
import com.download.manager.padm.ui.theme.PadmBrandGradient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.TimeUnit

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddDownloadBottomSheet(
    initialUrl: String = "",
    initialFileName: String = "",
    initialReferer: String = "",
    initialUserAgent: String = "",
    checkDuplicate: (suspend (String) -> Boolean)? = null,
    checkResumable: (suspend (String) -> Boolean)? = null,
    onDismiss: () -> Unit,
    onAdd: (String, String, Int, ConflictResolution, String?, Long, String?, String?, Boolean) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val downloadDir = remember {
        context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
    }

    var url by remember { mutableStateOf(initialUrl) }
    var fileName by remember {
        mutableStateOf(
            initialFileName.ifEmpty {
                if (initialUrl.contains("/")) initialUrl.substringAfterLast("/").substringBefore("?") else ""
            }
        )
    }
    val unknownSize = stringResource(R.string.unknown_size)
    var fileSize by remember { mutableStateOf(unknownSize) }
    var isFetchingSize by remember { mutableStateOf(false) }
    var isDuplicate by remember { mutableStateOf(false) }
    var canResume by remember { mutableStateOf(false) }
    var suggestedName by remember { mutableStateOf("") }
    var checkingDuplicate by remember { mutableStateOf(false) }
    var probeIsHtml by remember { mutableStateOf(false) }
    var showOptionsDialog by remember { mutableStateOf(false) }
    var pendingStartNow by remember { mutableStateOf(true) }
    var showCustomNameDialog by remember { mutableStateOf(false) }
    var customName by remember { mutableStateOf("") }
    var customNameError by remember { mutableStateOf(false) }
    var isConfigExpanded by remember { mutableStateOf(false) }
    var speedLimit by remember { mutableStateOf("") }
    var checksum by remember { mutableStateOf("") }
    var threadCount by remember { mutableFloatStateOf(8f) }
    var userAgent by remember { mutableStateOf(initialUserAgent) }
    var referer by remember { mutableStateOf(initialReferer) }

    fun localFileExists(name: String): Boolean {
        if (name.isBlank()) return false
        return File(downloadDir, name).exists() ||
            File(downloadDir, "$name.part").exists()
    }

    suspend fun nameTaken(name: String): Boolean =
        checkDuplicate?.invoke(name) ?: localFileExists(name)

    suspend fun findAvailableName(name: String): String {
        val dot = name.lastIndexOf('.')
        val base = if (dot > 0) name.substring(0, dot) else name
        val extension = if (dot > 0) name.substring(dot) else ""
        var index = 1
        while (index < 1000) {
            val candidate = "$base ($index)$extension"
            if (!nameTaken(candidate)) return candidate
            index++
        }
        return "$base (${System.currentTimeMillis()})$extension"
    }

    fun looksLikeHtmlFile(name: String): Boolean {
        val lower = name.lowercase()
        return lower.endsWith(".html") || lower.endsWith(".htm")
    }

    fun submit(
        resolution: ConflictResolution,
        startNow: Boolean,
        nameOverride: String? = null
    ) {
        val targetUrl = url.trim()
        val targetName = (nameOverride ?: fileName).trim()
        if (targetUrl.isBlank() || targetName.isBlank()) return
        onAdd(
            targetUrl,
            targetName,
            threadCount.toInt(),
            resolution,
            checksum.trim().ifEmpty { null },
            speedLimit.toLongOrNull()?.coerceAtLeast(0) ?: 0L,
            userAgent.trim().ifEmpty { null },
            referer.trim().ifEmpty { null },
            startNow
        )
    }

    val htmlWarning = probeIsHtml && !looksLikeHtmlFile(fileName)
    val canSubmit = url.isNotBlank() && fileName.isNotBlank() && !htmlWarning

    fun requestDownload(startNow: Boolean) {
        if (!canSubmit) return
        val candidate = fileName.trim()
        // Re-check right before submitting so a fast tap cannot race the
        // debounced live check and silently hit the old "conflict" wall.
        scope.launch {
            val taken = runCatching { nameTaken(candidate) }
                .getOrElse { localFileExists(candidate) }
            if (taken) {
                isDuplicate = true
                pendingStartNow = startNow
                canResume = runCatching {
                    checkResumable?.invoke(candidate) ?: false
                }.getOrDefault(false)
                suggestedName = runCatching { findAvailableName(candidate) }
                    .getOrDefault(suggestedName.ifBlank { candidate })
                showOptionsDialog = true
            } else {
                isDuplicate = false
                submit(ConflictResolution.CHECK, startNow)
            }
        }
    }

    val errorFetchingSize = stringResource(R.string.error_fetching_size)
    var probeGeneration by remember { mutableIntStateOf(0) }

    suspend fun probeSize(target: String, generation: Int) {
        if (target.isBlank()) return
        isFetchingSize = true
        try {
            val client = NetworkModule.getClient()
                .newBuilder()
                .callTimeout(15, TimeUnit.SECONDS)
                .build()
            val result = RemoteFileProbe.probe(
                client = client,
                url = target,
                userAgent = userAgent.trim().ifEmpty { null },
                referer = referer.trim().ifEmpty { null }
            )
            if (generation == probeGeneration && target == url.trim()) {
                val contentType = result.contentType
                    ?.substringBefore(';')
                    ?.trim()
                    ?.lowercase()
                probeIsHtml = contentType == "text/html" ||
                    contentType == "application/xhtml+xml"
                fileSize = if (result.totalBytes > 0L) {
                    FileUtils.formatSize(result.totalBytes)
                } else {
                    unknownSize
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            if (generation == probeGeneration) {
                fileSize = errorFetchingSize
                probeIsHtml = false
            }
        } finally {
            if (generation == probeGeneration) isFetchingSize = false
        }
    }

    // Probe on open and after the URL settles. Previously the size stayed
    // unknown until the user tapped refresh manually.
    LaunchedEffect(url) {
        val target = url.trim()
        if (!target.startsWith("http://") && !target.startsWith("https://")) {
            return@LaunchedEffect
        }
        val generation = ++probeGeneration
        delay(650)
        if (generation != probeGeneration) return@LaunchedEffect
        probeSize(target, generation)
    }

    // Live duplicate detection: the primary action changes to an options
    // button as soon as the chosen name is already used by a database row or a
    // file on disk. This replaces the old "press Download, get blocked" flow.
    LaunchedEffect(fileName) {
        val candidate = fileName.trim()
        if (candidate.isBlank()) {
            isDuplicate = false
            suggestedName = ""
            return@LaunchedEffect
        }
        delay(280)
        checkingDuplicate = true
        try {
            val taken = runCatching { nameTaken(candidate) }
                .getOrElse { localFileExists(candidate) }
            isDuplicate = taken
            canResume = if (taken) {
                runCatching { checkResumable?.invoke(candidate) ?: false }
                    .getOrDefault(false)
            } else {
                false
            }
            suggestedName = if (taken) {
                runCatching { findAvailableName(candidate) }.getOrDefault(candidate)
            } else {
                candidate
            }
        } finally {
            checkingDuplicate = false
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .background(PadmBrandGradient, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(39.dp)
                            .background(MaterialTheme.colorScheme.surface, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            painter = painterResource(R.drawable.padm_nav_downloads),
                            contentDescription = null,
                            modifier = Modifier.size(27.dp)
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    text = stringResource(R.string.add_new_download),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.close))
                }
            }

            Spacer(Modifier.height(16.dp))

            OutlinedTextField(
                value = url,
                onValueChange = {
                    if (it != url) {
                        fileSize = unknownSize
                        probeIsHtml = false
                    }
                    url = it
                    if (fileName.isBlank() && it.contains("/")) {
                        fileName = it.substringAfterLast("/").substringBefore("?")
                    }
                },
                label = { Text(stringResource(R.string.url)) },
                modifier = Modifier.fillMaxWidth(),
                minLines = 2,
                maxLines = 4,
                shape = MaterialTheme.shapes.medium
            )

            Spacer(Modifier.height(12.dp))

            OutlinedTextField(
                value = fileName,
                onValueChange = { fileName = it },
                label = { Text(stringResource(R.string.file_name)) },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                trailingIcon = {
                    IconButton(onClick = {
                        val target = url.trim()
                        if (target.isNotBlank()) {
                            scope.launch {
                                val generation = ++probeGeneration
                                probeSize(target, generation)
                            }
                        }
                    }) {
                        if (isFetchingSize) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(
                                Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.fetch_size)
                            )
                        }
                    }
                },
                isError = htmlWarning,
                supportingText = {
                    Column {
                        Text(stringResource(R.string.file_size_label, fileSize))
                        if (htmlWarning) {
                            Text(
                                text = stringResource(R.string.error_html_page),
                                color = MaterialTheme.colorScheme.error
                            )
                        } else if (isDuplicate) {
                            Text(
                                text = stringResource(R.string.file_exists_short),
                                color = MaterialTheme.colorScheme.error
                            )
                        } else if (checkingDuplicate) {
                            Text(stringResource(R.string.checking_name))
                        }
                    }
                }
            )

            Spacer(Modifier.height(16.dp))

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = MaterialTheme.shapes.large
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { isConfigExpanded = !isConfigExpanded }
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                Icons.Rounded.Settings,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = stringResource(R.string.extra_configuration),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = if (isConfigExpanded) {
                                Icons.Rounded.KeyboardArrowUp
                            } else {
                                Icons.Rounded.KeyboardArrowDown
                            },
                            contentDescription = null
                        )
                    }

                    AnimatedVisibility(
                        visible = isConfigExpanded,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column(
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.thread_count_label, threadCount.toInt()),
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Slider(
                                value = threadCount,
                                onValueChange = { threadCount = it },
                                valueRange = 1f..32f,
                                steps = 30
                            )
                            OutlinedTextField(
                                value = speedLimit,
                                onValueChange = { speedLimit = it.filter(Char::isDigit) },
                                label = { Text(stringResource(R.string.speed_limit_label)) },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                            )
                            OutlinedTextField(
                                value = checksum,
                                onValueChange = { checksum = it },
                                label = { Text(stringResource(R.string.checksum_label)) },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = userAgent,
                                onValueChange = { userAgent = it },
                                label = { Text(stringResource(R.string.user_agent)) },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )
                            OutlinedTextField(
                                value = referer,
                                onValueChange = { referer = it },
                                label = { Text(stringResource(R.string.referer)) },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val stacked = maxWidth < 340.dp
                if (stacked) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PadmGradientButton(
                            text = stringResource(
                                if (isDuplicate) R.string.download_options else R.string.download
                            ),
                            onClick = { requestDownload(true) },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = canSubmit,
                            icon = if (isDuplicate) Icons.Rounded.Tune else Icons.Rounded.Download
                        )
                        OutlinedButton(
                            onClick = { requestDownload(false) },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = canSubmit,
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Icon(Icons.Rounded.Queue, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.add_to_queue), maxLines = 1)
                        }
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(
                            onClick = { requestDownload(false) },
                            modifier = Modifier.weight(1f),
                            enabled = canSubmit,
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Icon(Icons.Rounded.Queue, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.add_to_queue), maxLines = 1)
                        }
                        PadmGradientButton(
                            text = stringResource(
                                if (isDuplicate) R.string.download_options else R.string.download
                            ),
                            onClick = { requestDownload(true) },
                            modifier = Modifier.weight(1f),
                            enabled = canSubmit,
                            icon = if (isDuplicate) Icons.Rounded.Tune else Icons.Rounded.Download
                        )
                    }
                }
            }
        }
    }

    if (showOptionsDialog) {
        AlertDialog(
            onDismissRequest = { showOptionsDialog = false },
            title = { Text(stringResource(R.string.file_already_exists)) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(stringResource(R.string.file_already_exists_msg, fileName.trim()))
                    Spacer(Modifier.height(8.dp))
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.replace_existing)) },
                        supportingContent = { Text(stringResource(R.string.replace_existing_hint)) },
                        leadingContent = { Icon(Icons.Rounded.SwapHoriz, contentDescription = null) },
                        modifier = Modifier.clickable {
                            showOptionsDialog = false
                            submit(ConflictResolution.REPLACE, pendingStartNow)
                        }
                    )
                    ListItem(
                        headlineContent = {
                            Text(
                                stringResource(
                                    R.string.auto_rename_to,
                                    suggestedName.ifBlank { fileName.trim() }
                                )
                            )
                        },
                        supportingContent = { Text(stringResource(R.string.auto_rename_hint)) },
                        leadingContent = {
                            Icon(Icons.Rounded.DriveFileRenameOutline, contentDescription = null)
                        },
                        modifier = Modifier.clickable {
                            showOptionsDialog = false
                            submit(ConflictResolution.RENAME, pendingStartNow)
                        }
                    )
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.custom_name)) },
                        supportingContent = { Text(stringResource(R.string.custom_name_hint)) },
                        leadingContent = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                        modifier = Modifier.clickable {
                            showOptionsDialog = false
                            customName = fileName.trim()
                            customNameError = false
                            showCustomNameDialog = true
                        }
                    )
                    if (canResume) {
                        ListItem(
                            headlineContent = { Text(stringResource(R.string.resume_existing)) },
                            supportingContent = { Text(stringResource(R.string.resume_existing_hint)) },
                            leadingContent = { Icon(Icons.Rounded.PlayArrow, contentDescription = null) },
                            modifier = Modifier.clickable {
                                showOptionsDialog = false
                                submit(ConflictResolution.RESUME, pendingStartNow)
                            }
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showOptionsDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }

    if (showCustomNameDialog) {
        AlertDialog(
            onDismissRequest = { showCustomNameDialog = false },
            title = { Text(stringResource(R.string.custom_name)) },
            text = {
                OutlinedTextField(
                    value = customName,
                    onValueChange = {
                        customName = it
                        customNameError = false
                    },
                    label = { Text(stringResource(R.string.custom_name_field)) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    isError = customNameError,
                    supportingText = {
                        if (customNameError) {
                            Text(
                                text = stringResource(R.string.name_in_use),
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val candidate = customName.trim()
                        if (candidate.isEmpty()) return@Button
                        scope.launch {
                            val taken = runCatching { nameTaken(candidate) }
                                .getOrElse { localFileExists(candidate) }
                            if (taken) {
                                customNameError = true
                            } else {
                                fileName = candidate
                                showCustomNameDialog = false
                                submit(
                                    ConflictResolution.CHECK,
                                    pendingStartNow,
                                    nameOverride = candidate
                                )
                            }
                        }
                    },
                    enabled = customName.isNotBlank()
                ) {
                    Text(stringResource(R.string.use_name))
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomNameDialog = false }) {
                    Text(stringResource(R.string.cancel))
                }
            }
        )
    }
}
