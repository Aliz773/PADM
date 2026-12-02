package com.download.manager.padm.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.download.manager.padm.BuildConfig
import com.download.manager.padm.R
import com.download.manager.padm.ui.components.PadmSectionCard
import com.download.manager.padm.ui.components.PadmSettingRow
import com.download.manager.padm.ui.components.PadmSwitch
import com.download.manager.padm.ui.components.PadmTopAppBar
import com.download.manager.padm.ui.theme.PadmBrandGradient
import com.download.manager.padm.ui.theme.normalizeThemeMode
import com.download.manager.padm.ui.theme.themePreviewColor
import com.download.manager.padm.ui.viewmodel.SettingsViewModel
import com.download.manager.padm.ui.viewmodel.UpdateViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    updateViewModel: UpdateViewModel,
    onStatisticsClick: () -> Unit
) {
    val wifiOnly by viewModel.wifiOnly.collectAsStateWithLifecycle()
    val autoStart by viewModel.autoStart.collectAsStateWithLifecycle()
    val threadCount by viewModel.defaultThreadCount.collectAsStateWithLifecycle()
    val maxConcurrent by viewModel.maxConcurrent.collectAsStateWithLifecycle()
    val downloadDirectory by viewModel.downloadDirectory.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val adBlockEnabled by viewModel.adBlockEnabled.collectAsStateWithLifecycle()

    val proxyMode by viewModel.proxyMode.collectAsStateWithLifecycle()
    val proxyType by viewModel.proxyType.collectAsStateWithLifecycle()
    val proxyHost by viewModel.proxyHost.collectAsStateWithLifecycle()
    val proxyPort by viewModel.proxyPort.collectAsStateWithLifecycle()
    val proxyUser by viewModel.proxyUser.collectAsStateWithLifecycle()
    val proxyPass by viewModel.proxyPass.collectAsStateWithLifecycle()

    val updateState by updateViewModel.state.collectAsStateWithLifecycle()

    // Proactively check once when Settings is opened so the About row can show
    // a "new version" badge without waiting for the sheet to be opened.
    LaunchedEffect(Unit) {
        updateViewModel.checkForUpdates()
    }

    val context = LocalContext.current
    var showProxyDialog by remember { mutableStateOf(false) }
    var showThemeSheet by remember { mutableStateOf(false) }
    var showAboutSheet by remember { mutableStateOf(false) }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }
        viewModel.updateDownloadDirectory(uri.toString())
    }

    val selectedTheme = remember(themeMode) { normalizeThemeMode(themeMode) }
    val storageText = downloadDirectory?.let {
        runCatching { Uri.decode(it) }.getOrDefault(it)
    } ?: stringResource(R.string.default_public_downloads)
    val proxyModeText = if (proxyMode == "MANUAL") {
        stringResource(R.string.manual)
    } else {
        stringResource(R.string.off)
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = { PadmTopAppBar(title = stringResource(R.string.settings)) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            item {
                PadmSectionCard(title = stringResource(R.string.settings_network)) {
                    PadmSettingRow(
                        iconRes = R.drawable.padm_settings_network,
                        title = stringResource(R.string.wifi_only),
                        subtitle = stringResource(R.string.wifi_only_subtitle),
                        trailing = {
                            PadmSwitch(
                                checked = wifiOnly,
                                onCheckedChange = viewModel::updateWifiOnly
                            )
                        }
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 70.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    PadmSettingRow(
                        iconRes = R.drawable.padm_settings_proxy,
                        title = stringResource(R.string.proxy_settings),
                        subtitle = stringResource(R.string.proxy_mode_label, proxyModeText),
                        trailing = {
                            Icon(
                                Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        onClick = { showProxyDialog = true }
                    )
                }
            }

            item {
                PadmSectionCard(title = stringResource(R.string.settings_downloads)) {
                    PadmSettingRow(
                        iconRes = R.drawable.padm_settings_auto_start,
                        title = stringResource(R.string.auto_start),
                        subtitle = stringResource(R.string.auto_start_subtitle),
                        trailing = {
                            PadmSwitch(
                                checked = autoStart,
                                onCheckedChange = viewModel::updateAutoStart
                            )
                        }
                    )
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 70.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                painter = painterResource(R.drawable.padm_settings_speed),
                                contentDescription = null,
                                modifier = Modifier.size(30.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = stringResource(R.string.default_thread_count, threadCount),
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Slider(
                            value = threadCount.toFloat(),
                            onValueChange = { viewModel.updateDefaultThreadCount(it.toInt()) },
                            valueRange = 1f..32f,
                            steps = 30
                        )
                    }
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 70.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                painter = painterResource(R.drawable.padm_settings_concurrent),
                                contentDescription = null,
                                modifier = Modifier.size(30.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = stringResource(R.string.max_concurrent_downloads, maxConcurrent),
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Slider(
                            value = maxConcurrent.toFloat(),
                            onValueChange = { viewModel.updateMaxConcurrent(it.toInt()) },
                            valueRange = 1f..10f,
                            steps = 8
                        )
                    }
                }
            }

            item {
                PadmSectionCard(title = stringResource(R.string.settings_browser)) {
                    PadmSettingRow(
                        iconRes = R.drawable.padm_settings_adblock,
                        title = stringResource(R.string.ad_block_title),
                        subtitle = stringResource(R.string.ad_block_subtitle),
                        trailing = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.tertiaryContainer
                                ) {
                                    Text(
                                        text = stringResource(R.string.ad_block_vip),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                PadmSwitch(
                                    checked = adBlockEnabled,
                                    onCheckedChange = viewModel::updateAdBlockEnabled
                                )
                            }
                        }
                    )
                }
            }

            item {
                PadmSectionCard(title = stringResource(R.string.settings_appearance)) {
                    PadmSettingRow(
                        iconRes = R.drawable.padm_settings_theme,
                        title = stringResource(R.string.theme_title),
                        subtitle = stringResource(themeLabelRes(selectedTheme)),
                        trailing = {
                            ThemeSwatch(mode = selectedTheme)
                            Spacer(Modifier.width(12.dp))
                            Icon(
                                Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        onClick = { showThemeSheet = true }
                    )
                }
            }

            item {
                PadmSectionCard(title = stringResource(R.string.storage_settings)) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                painter = painterResource(R.drawable.padm_settings_storage),
                                contentDescription = null,
                                modifier = Modifier.size(30.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.download_directory),
                                    style = MaterialTheme.typography.bodyLarge
                                )
                                Text(
                                    text = storageText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(onClick = { folderPickerLauncher.launch(null) }) {
                                Text(stringResource(R.string.change_folder), maxLines = 1)
                            }
                            OutlinedButton(onClick = { viewModel.updateDownloadDirectory(null) }) {
                                Text(stringResource(R.string.reset_to_default), maxLines = 1)
                            }
                        }
                    }
                }
            }

            item {
                PadmSectionCard {
                    PadmSettingRow(
                        iconRes = R.drawable.padm_settings_statistics,
                        title = stringResource(R.string.statistics),
                        subtitle = stringResource(R.string.settings_statistics_subtitle),
                        trailing = {
                            Icon(
                                Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        onClick = onStatisticsClick
                    )
                }
            }

            item {
                PadmSectionCard(title = stringResource(R.string.settings_about)) {
                    PadmSettingRow(
                        iconRes = R.drawable.padm_settings_about,
                        title = stringResource(R.string.app_name),
                        subtitle = if (updateState.updateAvailable) {
                            stringResource(
                                R.string.about_update_available_short,
                                updateState.latestVersion.orEmpty()
                            )
                        } else {
                            stringResource(
                                R.string.about_card_version_subtitle,
                                BuildConfig.VERSION_NAME
                            )
                        },
                        trailing = {
                            if (updateState.updateAvailable) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.tertiaryContainer
                                ) {
                                    Text(
                                        text = stringResource(R.string.about_update_new),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                            }
                            Icon(
                                Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        onClick = { showAboutSheet = true }
                    )
                }
            }
        }
    }

    if (showThemeSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val scope = rememberCoroutineScope()
        val dismissSheet: () -> Unit = {
            scope.launch { sheetState.hide() }.invokeOnCompletion {
                if (!sheetState.isVisible) showThemeSheet = false
            }
        }
        ModalBottomSheet(
            onDismissRequest = { showThemeSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            dragHandle = { BottomSheetDefaults.DragHandle() }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 24.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.theme_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { showThemeSheet = false }) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.close)
                        )
                    }
                }
                themeOptions.forEachIndexed { index, (value, labelRes) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                viewModel.updateThemeMode(value)
                                dismissSheet()
                            }
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ThemeSwatch(mode = value)
                        Spacer(Modifier.width(16.dp))
                        Text(
                            text = stringResource(labelRes),
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.weight(1f)
                        )
                        if (selectedTheme == value) {
                            Icon(
                                Icons.Rounded.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                    if (index != themeOptions.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 64.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                        )
                    }
                }
            }
        }
    }

    if (showAboutSheet) {
        AboutSheet(
            updateViewModel = updateViewModel,
            onDismiss = { showAboutSheet = false }
        )
    }

    if (showProxyDialog) {
        ProxySettingsDialog(
            mode = proxyMode,
            type = proxyType,
            host = proxyHost,
            port = proxyPort,
            user = proxyUser,
            pass = proxyPass,
            onDismiss = { showProxyDialog = false },
            onSave = { mode, type, host, port, user, pass ->
                viewModel.updateProxySettings(mode, type, host, port, user, pass)
                showProxyDialog = false
            }
        )
    }
}

private val themeOptions = listOf(
    "SYSTEM" to R.string.theme_system,
    "DARK" to R.string.theme_dark,
    "LIGHT" to R.string.theme_light,
    "OBSIDIAN" to R.string.theme_obsidian,
    "DEEP_OCEAN" to R.string.theme_deep_ocean,
    "TWILIGHT" to R.string.theme_twilight,
    "BLACK" to R.string.theme_black,
    "LIGHT_GRAY" to R.string.theme_light_gray
)

private fun themeLabelRes(mode: String): Int = when (mode) {
    "DARK" -> R.string.theme_dark
    "LIGHT" -> R.string.theme_light
    "OBSIDIAN" -> R.string.theme_obsidian
    "DEEP_OCEAN" -> R.string.theme_deep_ocean
    "TWILIGHT" -> R.string.theme_twilight
    "BLACK" -> R.string.theme_black
    "LIGHT_GRAY" -> R.string.theme_light_gray
    else -> R.string.theme_system
}

@Composable
private fun ThemeSwatch(mode: String, diameter: Dp = 28.dp) {
    val brush: Brush = if (mode == "SYSTEM") {
        Brush.linearGradient(
            listOf(Color(0xFFA78BFA), Color(0xFF6B7280), Color(0xFF9CA3AF))
        )
    } else {
        SolidColor(themePreviewColor(mode))
    }
    Box(
        modifier = Modifier
            .size(diameter)
            .drawBehind {
                drawCircle(
                    brush = PadmBrandGradient,
                    radius = size.minDimension / 2f,
                    style = Stroke(width = 2.dp.toPx())
                )
            }
            .padding(3.dp)
            .clip(CircleShape)
            .background(brush)
    )
}

@Composable
fun ProxySettingsDialog(
    mode: String,
    type: String,
    host: String,
    port: Int,
    user: String,
    pass: String,
    onDismiss: () -> Unit,
    onSave: (String, String, String, Int, String, String) -> Unit
) {
    var selectedMode by remember { mutableStateOf(mode) }
    var selectedType by remember { mutableStateOf(type) }
    var hostValue by remember { mutableStateOf(host) }
    var portValue by remember { mutableStateOf(port.toString()) }
    var userValue by remember { mutableStateOf(user) }
    var passValue by remember { mutableStateOf(pass) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.proxy_settings)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedMode == "OFF",
                        onClick = { selectedMode = "OFF" },
                        label = { Text(stringResource(R.string.off)) }
                    )
                    FilterChip(
                        selected = selectedMode == "MANUAL",
                        onClick = { selectedMode = "MANUAL" },
                        label = { Text(stringResource(R.string.manual)) }
                    )
                }

                if (selectedMode == "MANUAL") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = selectedType == "HTTP",
                            onClick = { selectedType = "HTTP" },
                            label = { Text(stringResource(R.string.http)) }
                        )
                        FilterChip(
                            selected = selectedType == "SOCKS",
                            onClick = { selectedType = "SOCKS" },
                            label = { Text(stringResource(R.string.socks)) }
                        )
                    }
                    OutlinedTextField(
                        value = hostValue,
                        onValueChange = { hostValue = it },
                        label = { Text(stringResource(R.string.host)) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = portValue,
                        onValueChange = { portValue = it.filter(Char::isDigit) },
                        label = { Text(stringResource(R.string.port)) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )
                    OutlinedTextField(
                        value = userValue,
                        onValueChange = { userValue = it },
                        label = { Text(stringResource(R.string.username)) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = passValue,
                        onValueChange = { passValue = it },
                        label = { Text(stringResource(R.string.password)) },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        selectedMode,
                        selectedType,
                        hostValue.trim(),
                        portValue.toIntOrNull()?.coerceIn(1, 65535) ?: 8080,
                        userValue.trim(),
                        passValue.trim()
                    )
                }
            ) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}
