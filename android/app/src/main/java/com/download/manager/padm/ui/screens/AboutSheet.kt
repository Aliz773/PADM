package com.download.manager.padm.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.download.manager.padm.BuildConfig
import com.download.manager.padm.R
import com.download.manager.padm.ui.components.PadmGradientButton
import com.download.manager.padm.ui.components.PadmSectionCard
import com.download.manager.padm.ui.theme.PadmBrandGradient
import com.download.manager.padm.ui.viewmodel.UpdateViewModel
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

private const val TELEGRAM_URL = "https://t.me/TS_PETROS313"
private const val GITHUB_URL = "https://github.com/Aliz773"
private const val REPO_URL = "https://github.com/Aliz773/PADM"

/**
 * Full "About" experience: device/app information, contact links and the
 * GitHub-release based updater. It is shown as a bottom sheet from Settings so
 * it follows the same RTL, theme and adaptive behaviour as the rest of PADM.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutSheet(
    updateViewModel: UpdateViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val updateState by updateViewModel.state.collectAsStateWithLifecycle()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    LaunchedEffect(Unit) {
        updateViewModel.checkForUpdates()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            AboutHeader()

            PadmSectionCard(
                title = stringResource(R.string.about_device_section),
                modifier = Modifier.padding(horizontal = 16.dp)
            ) {
                AboutInfoRow(
                    icon = Icons.Rounded.PhoneAndroid,
                    label = stringResource(R.string.about_device_name),
                    value = deviceName()
                )
                AboutDivider()
                AboutInfoRow(
                    icon = Icons.Rounded.Info,
                    label = stringResource(R.string.about_android_version),
                    value = "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
                )
                AboutDivider()
                AboutInfoRow(
                    icon = Icons.Rounded.Memory,
                    label = stringResource(R.string.about_architecture),
                    value = Build.SUPPORTED_ABIS.joinToString(", ").ifBlank { abiDisplayName() }
                )
                AboutDivider()
                AboutInfoRow(
                    icon = Icons.Rounded.Download,
                    label = stringResource(R.string.about_compatible_apk),
                    value = "PADM ${BuildConfig.VERSION_NAME} • ${abiDisplayName()}"
                )
            }

            PadmSectionCard(
                title = stringResource(R.string.about_app_section),
                modifier = Modifier.padding(horizontal = 16.dp)
            ) {
                AboutInfoRow(
                    icon = Icons.Rounded.Info,
                    label = stringResource(R.string.about_app_version),
                    value = BuildConfig.VERSION_NAME
                )
                AboutDivider()
                AboutInfoRow(
                    icon = Icons.Rounded.Code,
                    label = stringResource(R.string.about_package_name),
                    value = BuildConfig.APPLICATION_ID
                )
                AboutDivider()
                AboutInfoRow(
                    icon = Icons.Rounded.SystemUpdate,
                    label = stringResource(R.string.about_version_code),
                    value = BuildConfig.VERSION_CODE.toString()
                )
            }

            PadmSectionCard(
                title = stringResource(R.string.about_contact_section),
                modifier = Modifier.padding(horizontal = 16.dp)
            ) {
                AboutLinkRow(
                    icon = Icons.AutoMirrored.Rounded.Send,
                    title = stringResource(R.string.about_telegram),
                    subtitle = stringResource(R.string.about_telegram_handle),
                    onClick = { openUrl(context, TELEGRAM_URL) }
                )
                AboutDivider()
                AboutLinkRow(
                    icon = Icons.Rounded.Code,
                    title = stringResource(R.string.about_github),
                    subtitle = stringResource(R.string.about_github_handle),
                    onClick = { openUrl(context, GITHUB_URL) }
                )
                Spacer(Modifier.height(4.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { copyDeviceInfo(context) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.about_copy_info))
                    }
                    OutlinedButton(
                        onClick = { shareApp(context) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.about_share_app))
                    }
                }
            }

            UpdateCard(
                state = updateState,
                onCheck = { updateViewModel.checkForUpdates(force = true) },
                onDownload = updateViewModel::downloadAndInstall,
                onInstall = { updateViewModel.installDownloaded() },
                onCancel = updateViewModel::cancelDownload,
                onOpenRelease = { url ->
                    openUrl(context, url.ifBlank { updateState.releaseUrl ?: REPO_URL })
                },
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.about_update_repo, BuildConfig.UPDATE_REPO),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = stringResource(R.string.about_made_with),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.close))
                }
            }
        }
    }
}

@Composable
private fun AboutHeader() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(PadmBrandGradient)
    ) {
        Row(
            modifier = Modifier.padding(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = Color.White.copy(alpha = 0.18f),
                modifier = Modifier.size(70.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Image(
                        painter = painterResource(R.drawable.padm_icon_fg),
                        contentDescription = null,
                        modifier = Modifier
                            .size(58.dp)
                            .clip(RoundedCornerShape(18.dp))
                    )
                }
            }
            Spacer(Modifier.width(16.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = stringResource(R.string.version_label, BuildConfig.VERSION_NAME),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.88f)
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.about_tagline),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.76f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun AboutInfoRow(
    icon: ImageVector,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(36.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(19.dp)
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AboutLinkRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(40.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(21.dp)
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun AboutDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 64.dp, end = 16.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    )
}

@Composable
private fun UpdateCard(
    state: UpdateViewModel.UiState,
    onCheck: () -> Unit,
    onDownload: () -> Unit,
    onInstall: () -> Unit,
    onCancel: () -> Unit,
    onOpenRelease: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    PadmSectionCard(
        title = stringResource(R.string.about_update_section),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.SystemUpdate,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(
                            R.string.about_update_installed,
                            BuildConfig.VERSION_NAME,
                            BuildConfig.VERSION_CODE
                        ),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = stringResource(R.string.about_update_repo, BuildConfig.UPDATE_REPO),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            when (state.phase) {
                UpdateViewModel.Phase.CHECKING -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.about_checking_updates),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }

                UpdateViewModel.Phase.UP_TO_DATE -> {
                    UpdateStatusRow(
                        icon = Icons.Rounded.CheckCircle,
                        text = stringResource(R.string.about_up_to_date),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    OutlinedButton(onClick = onCheck, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.about_check_updates))
                    }
                }

                UpdateViewModel.Phase.UPDATE_AVAILABLE -> {
                    UpdateStatusRow(
                        icon = Icons.Rounded.SystemUpdate,
                        text = stringResource(
                            R.string.about_update_available,
                            state.latestVersion.orEmpty()
                        ),
                        tint = MaterialTheme.colorScheme.tertiary
                    )
                    if (state.assetName != null) {
                        Text(
                            text = stringResource(
                                R.string.about_update_asset,
                                state.assetName,
                                UpdateViewModel.sizeLabel(state.assetSize)
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.about_update_no_asset),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    state.publishedAt?.takeIf { it.isNotBlank() }?.let { published ->
                        Text(
                            text = stringResource(
                                R.string.about_update_published,
                                formatPublishedDate(published)
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (!state.releaseNotes.isNullOrBlank()) {
                        Text(
                            text = stringResource(R.string.about_update_notes),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = state.releaseNotes.take(1200),
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                    if (state.assetName != null) {
                        PadmGradientButton(
                            text = stringResource(R.string.about_download_update),
                            onClick = onDownload,
                            icon = Icons.Rounded.Download,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (!state.releaseUrl.isNullOrBlank()) {
                        OutlinedButton(
                            onClick = { onOpenRelease(state.releaseUrl.orEmpty()) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(R.string.about_open_release))
                        }
                    }
                }

                UpdateViewModel.Phase.DOWNLOADING -> {
                    Text(
                        text = stringResource(
                            R.string.about_downloading_update,
                            state.progress
                        ),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    LinearProgressIndicator(
                        progress = { state.progress / 100f },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = UpdateViewModel.sizeLabel(state.downloadedBytes) +
                            if (state.assetSize > 0L) {
                                " / " + UpdateViewModel.sizeLabel(state.assetSize)
                            } else {
                                ""
                            },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(onClick = onCancel) {
                        Text(stringResource(R.string.about_cancel_download))
                    }
                }

                UpdateViewModel.Phase.READY -> {
                    UpdateStatusRow(
                        icon = Icons.Rounded.CheckCircle,
                        text = stringResource(R.string.about_update_ready),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    PadmGradientButton(
                        text = stringResource(R.string.about_install_update),
                        onClick = onInstall,
                        icon = Icons.Rounded.Download,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (!state.releaseUrl.isNullOrBlank()) {
                        OutlinedButton(
                            onClick = { onOpenRelease(state.releaseUrl.orEmpty()) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(stringResource(R.string.about_open_release))
                        }
                    }
                }

                UpdateViewModel.Phase.ERROR -> {
                    UpdateStatusRow(
                        icon = Icons.Rounded.ErrorOutline,
                        text = stringResource(
                            state.errorRes ?: R.string.about_update_error
                        ),
                        tint = MaterialTheme.colorScheme.error
                    )
                    state.errorDetail?.takeIf { it.isNotBlank() }?.let { detail ->
                        Text(
                            text = detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(onClick = onCheck, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.about_check_updates))
                    }
                }

                UpdateViewModel.Phase.IDLE -> {
                    OutlinedButton(onClick = onCheck, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.about_check_updates))
                    }
                }
            }
        }
    }
}

@Composable
private fun UpdateStatusRow(
    icon: ImageVector,
    text: String,
    tint: Color
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = tint
        )
    }
}

private fun deviceName(): String {
    val manufacturer = Build.MANUFACTURER
        .trim()
        .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
    val model = Build.MODEL.trim()
    return when {
        manufacturer.isBlank() -> model.ifBlank { Build.DEVICE }
        model.isBlank() -> manufacturer
        model.startsWith(manufacturer, ignoreCase = true) -> model
        else -> "$manufacturer $model"
    }
}

@Composable
private fun abiDisplayName(): String {
    val abi = Build.SUPPORTED_ABIS.firstOrNull().orEmpty().lowercase(Locale.ROOT)
    return when {
        abi.contains("arm64") || abi.contains("aarch64") ->
            stringResource(R.string.about_abi_arm64)
        abi.contains("armeabi") || abi.contains("armv7") || abi.contains("arm") ->
            stringResource(R.string.about_abi_arm32)
        abi.contains("x86_64") || abi.contains("x64") ->
            stringResource(R.string.about_abi_x86_64)
        abi.contains("x86") ->
            stringResource(R.string.about_abi_x86)
        else ->
            stringResource(R.string.about_abi_unknown)
    }
}

private fun deviceInfoText(context: Context): String {
    return buildString {
        appendLine("PADM ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        appendLine("${context.getString(R.string.about_device_name)}: ${deviceName()}")
        appendLine("${context.getString(R.string.about_android_version)}: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        appendLine("${context.getString(R.string.about_architecture)}: ${Build.SUPPORTED_ABIS.joinToString()}")
        appendLine("${context.getString(R.string.about_compatible_apk)}: PADM ${BuildConfig.VERSION_NAME} • ${Build.SUPPORTED_ABIS.firstOrNull().orEmpty()}")
        appendLine("${context.getString(R.string.about_package_name)}: ${BuildConfig.APPLICATION_ID}")
    }.trim()
}

private fun copyDeviceInfo(context: Context) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        ?: return
    clipboard.setPrimaryClip(
        ClipData.newPlainText(
            context.getString(R.string.about_device_section),
            deviceInfoText(context)
        )
    )
    Toast.makeText(context, R.string.about_info_copied, Toast.LENGTH_SHORT).show()
}

private fun shareApp(context: Context) {
    val text = context.getString(R.string.about_share_text, REPO_URL)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, text)
    }
    runCatching {
        context.startActivity(Intent.createChooser(intent, context.getString(R.string.about_share_app)))
    }.onFailure {
        Toast.makeText(context, R.string.no_app_to_open, Toast.LENGTH_SHORT).show()
    }
}

private fun openUrl(context: Context, url: String) {
    if (url.isBlank()) return
    runCatching {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }.onFailure {
        Toast.makeText(context, R.string.no_app_to_open, Toast.LENGTH_SHORT).show()
    }
}

private fun formatPublishedDate(raw: String): String {
    return runCatching {
        OffsetDateTime.parse(raw)
            .format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
    }.getOrElse { raw.take(10) }
}
