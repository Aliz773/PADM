package com.download.manager.padm.ui.theme

import android.app.Activity
import android.graphics.drawable.ColorDrawable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import java.util.Locale

private fun darkScheme(palette: PadmSurfacePalette): ColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkSecondary,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,
    tertiary = DarkTertiary,
    onTertiary = DarkOnTertiary,
    tertiaryContainer = DarkTertiaryContainer,
    onTertiaryContainer = DarkOnTertiaryContainer,
    error = DarkError,
    onError = DarkOnError,
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkOnErrorContainer,
    background = palette.background,
    onBackground = palette.onBackground,
    surface = palette.surface,
    onSurface = palette.onSurface,
    surfaceVariant = palette.surfaceVariant,
    onSurfaceVariant = palette.onSurfaceVariant,
    outline = palette.outline,
    outlineVariant = palette.outlineVariant,
    surfaceTint = DarkPrimary,
    inverseSurface = palette.inverseSurface,
    inverseOnSurface = palette.inverseOnSurface,
    inversePrimary = LightPrimary,
    scrim = Color.Black,
    surfaceBright = palette.surfaceContainerHighest,
    surfaceDim = palette.background,
    surfaceContainerLowest = palette.surfaceContainerLowest,
    surfaceContainerLow = palette.surfaceContainerLow,
    surfaceContainer = palette.surfaceContainer,
    surfaceContainerHigh = palette.surfaceContainerHigh,
    surfaceContainerHighest = palette.surfaceContainerHighest
)

private fun lightScheme(palette: PadmSurfacePalette): ColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightOnPrimary,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    secondary = LightSecondary,
    onSecondary = LightOnSecondary,
    secondaryContainer = LightSecondaryContainer,
    onSecondaryContainer = LightOnSecondaryContainer,
    tertiary = LightTertiary,
    onTertiary = LightOnTertiary,
    tertiaryContainer = LightTertiaryContainer,
    onTertiaryContainer = LightOnTertiaryContainer,
    error = LightError,
    onError = LightOnError,
    errorContainer = LightErrorContainer,
    onErrorContainer = LightOnErrorContainer,
    background = palette.background,
    onBackground = palette.onBackground,
    surface = palette.surface,
    onSurface = palette.onSurface,
    surfaceVariant = palette.surfaceVariant,
    onSurfaceVariant = palette.onSurfaceVariant,
    outline = palette.outline,
    outlineVariant = palette.outlineVariant,
    surfaceTint = LightPrimary,
    inverseSurface = palette.inverseSurface,
    inverseOnSurface = palette.inverseOnSurface,
    inversePrimary = DarkPrimary,
    scrim = Color.Black,
    surfaceBright = palette.surface,
    surfaceDim = palette.surfaceContainerHighest,
    surfaceContainerLowest = palette.surfaceContainerLowest,
    surfaceContainerLow = palette.surfaceContainerLow,
    surfaceContainer = palette.surfaceContainer,
    surfaceContainerHigh = palette.surfaceContainerHigh,
    surfaceContainerHighest = palette.surfaceContainerHighest
)

private val DarkColors = darkScheme(DarkPalette)
private val ObsidianColors = darkScheme(ObsidianPalette)
private val DeepOceanColors = darkScheme(DeepOceanPalette)
private val TwilightColors = darkScheme(TwilightPalette)
private val BlackColors = darkScheme(BlackPalette)
private val LightColors = lightScheme(LightPalette)
private val LightGrayColors = lightScheme(LightGrayPalette)

private val PadmShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

/**
 * Theme modes are persisted as strings. Older releases stored values such as
 * AMOLED_BLUE / LIGHT_BLUE_GREEN, so those are still mapped for compatibility.
 *
 * The app always uses the PADM brand palette (purple / blue / cyan from the
 * launcher icon) instead of wallpaper-derived dynamic colours. Each theme keeps
 * its own background and card colours; only the accents are shared.
 */
internal fun normalizeThemeMode(themeMode: String): String {
    val mode = themeMode.trim().uppercase(Locale.ROOT)
    return when {
        mode == "LIGHT" || mode == "LIGHT_BLUE_GREEN" -> "LIGHT"
        mode == "LIGHT_GRAY" -> "LIGHT_GRAY"
        mode == "DARK" || mode.startsWith("DARK_") -> "DARK"
        mode == "OBSIDIAN" -> "OBSIDIAN"
        mode == "DEEP_OCEAN" || mode == "DEEPOCEAN" -> "DEEP_OCEAN"
        mode == "TWILIGHT" -> "TWILIGHT"
        mode == "BLACK" || mode.startsWith("AMOLED") -> "BLACK"
        else -> "SYSTEM"
    }
}

@Composable
fun PADMTheme(
    themeMode: String = "SYSTEM",
    content: @Composable () -> Unit
) {
    val mode = normalizeThemeMode(themeMode)
    val systemDark = isSystemInDarkTheme()

    val darkTheme = when (mode) {
        "LIGHT", "LIGHT_GRAY" -> false
        "SYSTEM" -> systemDark
        else -> true
    }

    val colorScheme = when (mode) {
        "LIGHT" -> LightColors
        "LIGHT_GRAY" -> LightGrayColors
        "OBSIDIAN" -> ObsidianColors
        "DEEP_OCEAN" -> DeepOceanColors
        "TWILIGHT" -> TwilightColors
        "BLACK" -> BlackColors
        "DARK" -> DarkColors
        else -> if (systemDark) DarkColors else LightColors
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            window.setBackgroundDrawable(ColorDrawable(colorScheme.background.toArgb()))
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = PadmShapes,
        content = content
    )
}
