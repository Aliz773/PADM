package com.download.manager.padm.ui.components

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.download.manager.padm.R
import com.download.manager.padm.domain.model.Download
import com.download.manager.padm.domain.model.DownloadStatus
import com.download.manager.padm.download.engine.FileUtils
import com.download.manager.padm.ui.theme.BrandBlue
import com.download.manager.padm.ui.theme.BrandCyan
import com.download.manager.padm.ui.theme.BrandIndigo
import com.download.manager.padm.ui.theme.BrandViolet
import com.download.manager.padm.ui.theme.PadmBrandGradient

/**
 * The five primary destinations. Material guidance allows 3-5 destinations;
 * keeping five (instead of six) is what fixes the cramped labels on narrow
 * phones. Statistics is reachable from Downloads and Settings.
 */
enum class PadmTab(
    @StringRes val labelRes: Int,
    @DrawableRes val iconRes: Int
) {
    DOWNLOADS(R.string.downloads, R.drawable.padm_nav_downloads),
    QUEUE(R.string.queue, R.drawable.padm_nav_queue),
    BROWSER(R.string.browser, R.drawable.padm_nav_browser),
    CATEGORIES(R.string.categories, R.drawable.padm_nav_categories),
    SETTINGS(R.string.settings, R.drawable.padm_nav_settings)
}

/**
 * A soft, press-reactive brand sweep. The colour stops drift slightly on
 * touch so buttons feel alive without becoming a distracting looping
 * animation. The violet end stays on the right at rest.
 */
@Composable
fun rememberPadmBrandBrush(pressed: Boolean = false): Brush {
    val shift by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessLow
        ),
        label = "padm-brand-shift"
    )
    return Brush.horizontalGradient(
        colorStops = arrayOf(
            0f to BrandCyan,
            (0.27f + 0.07f * shift) to BrandBlue,
            (0.63f - 0.08f * shift) to BrandIndigo,
            1f to BrandViolet
        )
    )
}

@Composable
private fun PadmTabIcon(tab: PadmTab, selected: Boolean) {
    Box(contentAlignment = Alignment.Center) {
        if (selected) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(PadmBrandGradient, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .background(MaterialTheme.colorScheme.surfaceContainer, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(tab.iconRes),
                        contentDescription = null,
                        modifier = Modifier.size(23.dp)
                    )
                }
            }
        } else {
            Image(
                painter = painterResource(tab.iconRes),
                contentDescription = null,
                modifier = Modifier.size(26.dp)
            )
        }
    }
}

@Composable
fun PadmNavigationBar(
    selected: PadmTab,
    onSelect: (PadmTab) -> Unit
) {
    Column {
        // Brand sweep separates the content from the navigation bar and keeps
        // the icon's purple/blue identity visible on every screen.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(PadmBrandGradient)
        )
        NavigationBar(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            tonalElevation = 0.dp
        ) {
            PadmTab.entries.forEach { tab ->
                val isSelected = tab == selected
                NavigationBarItem(
                    selected = isSelected,
                    onClick = { onSelect(tab) },
                    icon = {
                        PadmTabIcon(tab = tab, selected = isSelected)
                    },
                    label = {
                        Text(
                            text = stringResource(tab.labelRes),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = Color.White,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = Color.Transparent,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
            }
        }
    }
}

@Composable
fun PadmNavigationRail(
    selected: PadmTab,
    onSelect: (PadmTab) -> Unit
) {
    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        header = {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .background(PadmBrandGradient, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(MaterialTheme.colorScheme.surfaceContainer, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(R.drawable.padm_nav_downloads),
                        contentDescription = null,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
        }
    ) {
        Spacer(Modifier.height(8.dp))
        PadmTab.entries.forEach { tab ->
            val isSelected = tab == selected
            NavigationRailItem(
                selected = isSelected,
                onClick = { onSelect(tab) },
                icon = {
                    PadmTabIcon(tab = tab, selected = isSelected)
                },
                label = {
                    Text(
                        text = stringResource(tab.labelRes),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                alwaysShowLabel = true,
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = Color.White,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = Color.Transparent,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PadmTopAppBar(
    title: String,
    modifier: Modifier = Modifier,
    navigationIcon: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Column(modifier = modifier) {
        TopAppBar(
            title = {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            navigationIcon = navigationIcon ?: {},
            actions = actions,
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surface,
                scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                titleContentColor = MaterialTheme.colorScheme.onSurface
            )
        )
        // A thin brand sweep keeps the icon's purple/blue identity visible on
        // every screen without tinting the whole app bar.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(2.dp)
                .background(PadmBrandGradient)
        )
    }
}

@Composable
fun PadmSectionCard(
    modifier: Modifier = Modifier,
    title: String? = null,
    contentPadding: PaddingValues = PaddingValues(vertical = 4.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    Column(modifier = modifier.fillMaxWidth()) {
        if (title != null) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
            )
        }
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 0.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(contentPadding),
                content = content
            )
        }
    }
}

@Composable
fun PadmSettingRow(
    title: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    @DrawableRes iconRes: Int? = null,
    subtitle: String? = null,
    trailing: @Composable () -> Unit = {},
    onClick: (() -> Unit)? = null
) {
    val clickModifier = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(clickModifier)
            .heightIn(min = 64.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(40.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                if (iconRes != null) {
                    Image(
                        painter = painterResource(iconRes),
                        contentDescription = null,
                        modifier = Modifier.size(27.dp)
                    )
                } else if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        trailing()
    }
}

@Composable
fun PadmGradientButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    @DrawableRes iconRes: Int? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val active = enabled && pressed
    val shape = MaterialTheme.shapes.medium
    val brush: Brush = if (enabled) {
        rememberPadmBrandBrush(pressed = active)
    } else {
        SolidColor(MaterialTheme.colorScheme.surfaceContainerHighest)
    }
    val contentColor = if (enabled) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
    val scale by animateFloatAsState(
        targetValue = if (active) 0.975f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "padm-button-scale"
    )
    // Shadow is drawn first, then the shape is clipped and the gradient is
    // painted. Previously the gradient was passed as a Surface modifier, so
    // Surface's own shadow/background layer drew a dark rectangle on top of it.
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                elevation = if (enabled) (if (active) 2.dp else 5.dp) else 0.dp,
                shape = shape,
                clip = false
            )
            .clip(shape)
            .background(brush)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 40.dp)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (iconRes != null) {
                Image(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    modifier = Modifier.size(21.dp)
                )
                Spacer(Modifier.width(8.dp))
            } else if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = text,
                color = contentColor,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Brand-gradient FAB used by the download list and the browser. It follows the
 * same shadow/clip/background order as [PadmGradientButton] so the elevation
 * never paints a dark plate behind the gradient.
 */
@Composable
fun PadmGradientFab(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.large,
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
    content: @Composable RowScope.() -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val brush = rememberPadmBrandBrush(pressed = pressed)
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "padm-fab-scale"
    )
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(if (pressed) 4.dp else 8.dp, shape, clip = false)
            .clip(shape)
            .background(brush)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                role = Role.Button,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier.padding(contentPadding),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            content = content
        )
    }
}

@Composable
fun PadmSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val interactionSource = remember { MutableInteractionSource() }
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 20.dp else 0.dp,
        animationSpec = tween(durationMillis = 180),
        label = "switch-thumb"
    )
    val checkedBrush = rememberPadmBrandBrush(pressed = checked)
    val track: Brush = if (checked) {
        checkedBrush
    } else {
        SolidColor(MaterialTheme.colorScheme.surfaceContainerHighest)
    }
    val borderColor = if (checked) {
        Color.Transparent
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
    }
    Box(
        modifier = modifier
            .size(width = 52.dp, height = 32.dp)
            .alpha(if (enabled) 1f else 0.45f)
            .clip(CircleShape)
            .background(track)
            .border(1.dp, borderColor, CircleShape)
            .toggleable(
                value = checked,
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = { onCheckedChange?.invoke(it) }
            )
            .padding(4.dp)
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(24.dp)
                .shadow(2.dp, CircleShape)
                .background(Color.White, CircleShape)
        )
    }
}

@Composable
fun PadmLinearProgressIndicator(
    modifier: Modifier = Modifier,
    progress: Float? = null,
    height: Dp = 6.dp,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest
) {
    if (progress == null) {
        val transition = rememberInfiniteTransition(label = "indeterminate-progress")
        val shift by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1150, easing = LinearEasing)),
            label = "progress-shift"
        )
        BoxWithConstraints(
            modifier = modifier
                .fillMaxWidth()
                .height(height)
                .clip(CircleShape)
                .background(trackColor)
        ) {
            val barWidth = maxWidth * 0.42f
            Box(
                modifier = Modifier
                    .width(barWidth)
                    .fillMaxHeight()
                    .offset(x = (maxWidth + barWidth) * shift - barWidth)
                    .background(PadmBrandGradient, CircleShape)
            )
        }
    } else {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(height)
                .clip(CircleShape)
                .background(trackColor)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(progress.coerceIn(0f, 1f))
                    .background(PadmBrandGradient, CircleShape)
            )
        }
    }
}

@Composable
fun PadmEmptyState(
    @DrawableRes iconRes: Int,
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    action: (@Composable () -> Unit)? = null
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(104.dp)
                .shadow(10.dp, CircleShape, clip = false)
                .background(PadmBrandGradient, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .background(MaterialTheme.colorScheme.surface, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    modifier = Modifier.size(58.dp)
                )
            }
        }
        Spacer(Modifier.height(20.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (subtitle != null) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (action != null) {
            Spacer(Modifier.height(20.dp))
            action()
        }
    }
}

@Composable
fun DownloadStatusBadge(status: DownloadStatus) {
    val container = when (status) {
        DownloadStatus.COMPLETED -> MaterialTheme.colorScheme.primaryContainer
        DownloadStatus.FAILED, DownloadStatus.CANCELED -> MaterialTheme.colorScheme.errorContainer
        DownloadStatus.DOWNLOADING -> MaterialTheme.colorScheme.tertiaryContainer
        DownloadStatus.PAUSED, DownloadStatus.QUEUED, DownloadStatus.PENDING ->
            MaterialTheme.colorScheme.surfaceContainerHighest
    }
    val content = when (status) {
        DownloadStatus.COMPLETED -> MaterialTheme.colorScheme.onPrimaryContainer
        DownloadStatus.FAILED, DownloadStatus.CANCELED -> MaterialTheme.colorScheme.onErrorContainer
        DownloadStatus.DOWNLOADING -> MaterialTheme.colorScheme.onTertiaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(shape = CircleShape, color = container, contentColor = content) {
        Text(
            text = stringResource(status.labelRes()),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@StringRes
fun DownloadStatus.labelRes(): Int = when (this) {
    DownloadStatus.PENDING -> R.string.status_pending
    DownloadStatus.QUEUED -> R.string.status_queued
    DownloadStatus.DOWNLOADING -> R.string.status_downloading
    DownloadStatus.PAUSED -> R.string.status_paused
    DownloadStatus.COMPLETED -> R.string.status_completed
    DownloadStatus.FAILED -> R.string.status_failed
    DownloadStatus.CANCELED -> R.string.status_canceled
}

@StringRes
fun FileUtils.FileCategory.labelRes(): Int = when (this) {
    FileUtils.FileCategory.COMPRESSED -> R.string.category_compressed
    FileUtils.FileCategory.APPS -> R.string.category_apps
    FileUtils.FileCategory.IMAGES -> R.string.category_images
    FileUtils.FileCategory.AUDIO -> R.string.category_audio
    FileUtils.FileCategory.VIDEO -> R.string.category_video
    FileUtils.FileCategory.DOCUMENTS -> R.string.category_documents
    FileUtils.FileCategory.OTHER -> R.string.category_other
}

@DrawableRes
fun FileUtils.FileCategory.iconRes(): Int = when (this) {
    FileUtils.FileCategory.COMPRESSED -> R.drawable.padm_file_archive
    FileUtils.FileCategory.APPS -> R.drawable.padm_file_apk
    FileUtils.FileCategory.IMAGES -> R.drawable.padm_file_image
    FileUtils.FileCategory.AUDIO -> R.drawable.padm_file_audio
    FileUtils.FileCategory.VIDEO -> R.drawable.padm_file_video
    FileUtils.FileCategory.DOCUMENTS -> R.drawable.padm_file_document
    FileUtils.FileCategory.OTHER -> R.drawable.padm_file_other
}

@DrawableRes
fun Download.fileTypeIconRes(): Int {
    val name = fileName.lowercase()
    val mime = mimeType.orEmpty().lowercase()
    return when {
        name.endsWith(".apk") || name.endsWith(".xapk") || name.endsWith(".apks") ||
            name.endsWith(".aab") -> R.drawable.padm_file_apk
        mime.startsWith("image/") -> R.drawable.padm_file_image
        mime.startsWith("video/") -> R.drawable.padm_file_video
        mime.startsWith("audio/") -> R.drawable.padm_file_audio
        name.endsWith(".zip") || name.endsWith(".rar") || name.endsWith(".7z") ||
            name.endsWith(".tar") || name.endsWith(".gz") -> R.drawable.padm_file_archive
        name.endsWith(".pdf") || name.endsWith(".doc") || name.endsWith(".docx") ||
            name.endsWith(".txt") || name.endsWith(".xls") || name.endsWith(".ppt") ->
            R.drawable.padm_file_document
        else -> R.drawable.padm_file_other
    }
}
