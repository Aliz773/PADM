@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.download.manager.padm.presentation.browser

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.download.manager.padm.R
import com.download.manager.padm.domain.usecase.ConflictResolution
import com.download.manager.padm.ui.screens.AddDownloadBottomSheet

private enum class SharePromptMode {
    Checking,
    Download,
    Browser
}

/**
 * Content of the external share prompt.
 *
 * A recognized file link opens the add-download bottom sheet directly, exactly
 * like the in-app "new download" sheet. A normal web link opens a matching
 * bottom sheet whose primary action is "Enter browser". There is no large
 * centered preview dialog anymore.
 */
@Composable
fun ShareLinkPrompt(
    url: String,
    onDismiss: () -> Unit,
    onOpenInBrowser: (String) -> Unit,
    onAddDownload: (String, String, Int, ConflictResolution, String?, Long, String?, String?, Boolean) -> Unit,
    checkDuplicate: (suspend (String) -> Boolean)? = null,
    checkResumable: (suspend (String) -> Boolean)? = null
) {
    var mode by remember(url) {
        mutableStateOf(
            if (ShareLinkInspector.looksLikeDownload(url)) {
                SharePromptMode.Download
            } else {
                SharePromptMode.Checking
            }
        )
    }
    var fileName by remember(url) {
        mutableStateOf(ShareLinkInspector.fileNameFromUrl(url))
    }

    LaunchedEffect(url) {
        if (mode != SharePromptMode.Checking) return@LaunchedEffect

        val probe = ShareLinkInspector.probe(url)
        probe?.fileName?.let { fileName = it }
        mode = if (probe?.downloadable == true) {
            SharePromptMode.Download
        } else {
            SharePromptMode.Browser
        }
    }

    when (mode) {
        SharePromptMode.Checking -> ShareCheckingCard(url = url)

        SharePromptMode.Download -> AddDownloadBottomSheet(
            initialUrl = url,
            initialFileName = fileName,
            checkDuplicate = checkDuplicate,
            checkResumable = checkResumable,
            onDismiss = onDismiss,
            onAdd = onAddDownload
        )

        SharePromptMode.Browser -> ShareBrowserSheet(
            url = url,
            onDismiss = onDismiss,
            onEnterBrowser = { onOpenInBrowser(url) }
        )
    }
}

@Composable
private fun ShareCheckingCard(url: String) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.28f)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 6.dp,
            shadowElevation = 10.dp,
            modifier = Modifier.padding(horizontal = 32.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 26.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(32.dp),
                    strokeWidth = 3.dp
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.share_popup_checking_link),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = hostOf(url),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun ShareBrowserSheet(
    url: String,
    onDismiss: () -> Unit,
    onEnterBrowser: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.share_popup_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = hostOf(url),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.close)
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = url,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.height(14.dp))

            Text(
                text = stringResource(R.string.share_popup_not_downloadable),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(22.dp))

            Button(
                onClick = onEnterBrowser,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = null
                )
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.share_popup_enter_browser))
            }
        }
    }
}

private fun hostOf(url: String): String {
    return runCatching { Uri.parse(url).host.orEmpty() }
        .getOrDefault("")
        .ifBlank { url }
}
