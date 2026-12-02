package com.download.manager.padm.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Brand palette sampled from the PADM Manager launcher artwork: violet,
// electric blue and cyan over a near-black base. Every theme below keeps its
// own background / card palette but shares these accents, so the purple-blue
// identity of the icon is present on light and dark themes alike.
internal val BrandViolet = Color(0xFF8B5CF6)
internal val BrandIndigo = Color(0xFF6366F1)
internal val BrandBlue = Color(0xFF3B82F6)
internal val BrandCyan = Color(0xFF22D3EE)
internal val BrandMagenta = Color(0xFFC026D3)

/**
 * Blue/cyan -> violet sweep used for switches, FABs, nav pills and progress.
 * The violet end deliberately sits on the right, matching the launcher mark.
 */
internal val PadmBrandGradient = Brush.horizontalGradient(
    listOf(BrandCyan, BrandBlue, BrandIndigo, BrandViolet)
)

// --------------------------------------------------------------- shared accents
internal val LightPrimary = Color(0xFF6D28D9)
internal val LightOnPrimary = Color(0xFFFFFFFF)
internal val LightPrimaryContainer = Color(0xFFEDE4FF)
internal val LightOnPrimaryContainer = Color(0xFF2B1160)
internal val LightSecondary = Color(0xFF1D4ED8)
internal val LightOnSecondary = Color(0xFFFFFFFF)
internal val LightSecondaryContainer = Color(0xFFDBEAFE)
internal val LightOnSecondaryContainer = Color(0xFF172554)
internal val LightTertiary = Color(0xFFA21CAF)
internal val LightOnTertiary = Color(0xFFFFFFFF)
internal val LightTertiaryContainer = Color(0xFFFBE0FF)
internal val LightOnTertiaryContainer = Color(0xFF3B0043)
internal val LightError = Color(0xFFB3261E)
internal val LightOnError = Color(0xFFFFFFFF)
internal val LightErrorContainer = Color(0xFFF9DEDC)
internal val LightOnErrorContainer = Color(0xFF410E0B)

internal val DarkPrimary = Color(0xFFC4B5FD)
internal val DarkOnPrimary = Color(0xFF2B1160)
internal val DarkPrimaryContainer = Color(0xFF4C1D95)
internal val DarkOnPrimaryContainer = Color(0xFFF3E8FF)
internal val DarkSecondary = Color(0xFF93C5FD)
internal val DarkOnSecondary = Color(0xFF172554)
internal val DarkSecondaryContainer = Color(0xFF1E3A8A)
internal val DarkOnSecondaryContainer = Color(0xFFDBEAFE)
internal val DarkTertiary = Color(0xFFF0ABFC)
internal val DarkOnTertiary = Color(0xFF4A044E)
internal val DarkTertiaryContainer = Color(0xFF701A75)
internal val DarkOnTertiaryContainer = Color(0xFFFCE7FF)
internal val DarkError = Color(0xFFFFB4AB)
internal val DarkOnError = Color(0xFF690005)
internal val DarkErrorContainer = Color(0xFF93000A)
internal val DarkOnErrorContainer = Color(0xFFFFDAD6)

/**
 * Background / surface tokens for one theme. Accent colours are shared, only
 * the neutrals differ so each variant has a recognisable character without
 * tinting the entire app purple.
 */
internal data class PadmSurfacePalette(
    val background: Color,
    val surface: Color,
    val surfaceContainerLowest: Color,
    val surfaceContainerLow: Color,
    val surfaceContainer: Color,
    val surfaceContainerHigh: Color,
    val surfaceContainerHighest: Color,
    val onBackground: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val surfaceVariant: Color,
    val outline: Color,
    val outlineVariant: Color,
    val inverseSurface: Color,
    val inverseOnSurface: Color
)

// --------------------------------------------------------------------- dark
internal val DarkPalette = PadmSurfacePalette(
    background = Color(0xFF0C0C12),
    surface = Color(0xFF0C0C12),
    surfaceContainerLowest = Color(0xFF07070B),
    surfaceContainerLow = Color(0xFF14141B),
    surfaceContainer = Color(0xFF191921),
    surfaceContainerHigh = Color(0xFF22222C),
    surfaceContainerHighest = Color(0xFF2C2C38),
    onBackground = Color(0xFFECEBF3),
    onSurface = Color(0xFFECEBF3),
    onSurfaceVariant = Color(0xFFB7B3C4),
    surfaceVariant = Color(0xFF2A2834),
    outline = Color(0xFF77718A),
    outlineVariant = Color(0xFF34313F),
    inverseSurface = Color(0xFFECEBF3),
    inverseOnSurface = Color(0xFF1B1B23)
)

// ----------------------------------------------------------------- obsidian
internal val ObsidianPalette = PadmSurfacePalette(
    background = Color(0xFF08080A),
    surface = Color(0xFF08080A),
    surfaceContainerLowest = Color(0xFF050506),
    surfaceContainerLow = Color(0xFF121214),
    surfaceContainer = Color(0xFF17171A),
    surfaceContainerHigh = Color(0xFF1F1F23),
    surfaceContainerHighest = Color(0xFF29292E),
    onBackground = Color(0xFFF1F0F4),
    onSurface = Color(0xFFF1F0F4),
    onSurfaceVariant = Color(0xFFB8B6BF),
    surfaceVariant = Color(0xFF26252B),
    outline = Color(0xFF787680),
    outlineVariant = Color(0xFF2E2D33),
    inverseSurface = Color(0xFFF1F0F4),
    inverseOnSurface = Color(0xFF1A1A1E)
)

// --------------------------------------------------------------- deep ocean
internal val DeepOceanPalette = PadmSurfacePalette(
    background = Color(0xFF06101C),
    surface = Color(0xFF06101C),
    surfaceContainerLowest = Color(0xFF030A12),
    surfaceContainerLow = Color(0xFF0C1A2B),
    surfaceContainer = Color(0xFF112237),
    surfaceContainerHigh = Color(0xFF172C45),
    surfaceContainerHighest = Color(0xFF1E3755),
    onBackground = Color(0xFFE7EFF9),
    onSurface = Color(0xFFE7EFF9),
    onSurfaceVariant = Color(0xFFA9BCD2),
    surfaceVariant = Color(0xFF1E3248),
    outline = Color(0xFF6D84A0),
    outlineVariant = Color(0xFF243B55),
    inverseSurface = Color(0xFFE7EFF9),
    inverseOnSurface = Color(0xFF0B1A2A)
)

// ----------------------------------------------------------------- twilight
internal val TwilightPalette = PadmSurfacePalette(
    background = Color(0xFF0F0718),
    surface = Color(0xFF0F0718),
    surfaceContainerLowest = Color(0xFF08030E),
    surfaceContainerLow = Color(0xFF180E24),
    surfaceContainer = Color(0xFF1F122D),
    surfaceContainerHigh = Color(0xFF291939),
    surfaceContainerHighest = Color(0xFF342147),
    onBackground = Color(0xFFF0E8FA),
    onSurface = Color(0xFFF0E8FA),
    onSurfaceVariant = Color(0xFFC2B4D8),
    surfaceVariant = Color(0xFF352446),
    outline = Color(0xFF8775A2),
    outlineVariant = Color(0xFF3C2B50),
    inverseSurface = Color(0xFFF0E8FA),
    inverseOnSurface = Color(0xFF1B1027)
)

// -------------------------------------------------------------------- black
internal val BlackPalette = PadmSurfacePalette(
    background = Color(0xFF000000),
    surface = Color(0xFF000000),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF151515),
    surfaceContainer = Color(0xFF1A1A1A),
    surfaceContainerHigh = Color(0xFF222222),
    surfaceContainerHighest = Color(0xFF2B2B2B),
    onBackground = Color(0xFFF2F2F5),
    onSurface = Color(0xFFF2F2F5),
    onSurfaceVariant = Color(0xFFB9B8C1),
    surfaceVariant = Color(0xFF222226),
    outline = Color(0xFF7C7B86),
    outlineVariant = Color(0xFF2F2F34),
    inverseSurface = Color(0xFFF2F2F5),
    inverseOnSurface = Color(0xFF151515)
)

// -------------------------------------------------------------------- light
internal val LightPalette = PadmSurfacePalette(
    background = Color(0xFFFFFFFF),
    surface = Color(0xFFFFFFFF),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFAF8FF),
    surfaceContainer = Color(0xFFF4F0FC),
    surfaceContainerHigh = Color(0xFFEDE7F7),
    surfaceContainerHighest = Color(0xFFE6DFF2),
    onBackground = Color(0xFF1B1724),
    onSurface = Color(0xFF1B1724),
    onSurfaceVariant = Color(0xFF4C4659),
    surfaceVariant = Color(0xFFE8E1F2),
    outline = Color(0xFF7A7288),
    outlineVariant = Color(0xFFCBC3D8),
    inverseSurface = Color(0xFF312D3A),
    inverseOnSurface = Color(0xFFF4EEFA)
)

// --------------------------------------------------------------- light gray
internal val LightGrayPalette = PadmSurfacePalette(
    background = Color(0xFFECEDF1),
    surface = Color(0xFFECEDF1),
    surfaceContainerLowest = Color(0xFFF9FAFB),
    surfaceContainerLow = Color(0xFFF4F5F8),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFE2E4E9),
    surfaceContainerHighest = Color(0xFFD7DAE1),
    onBackground = Color(0xFF191A20),
    onSurface = Color(0xFF191A20),
    onSurfaceVariant = Color(0xFF4E4D5A),
    surfaceVariant = Color(0xFFDDE0E6),
    outline = Color(0xFF767784),
    outlineVariant = Color(0xFFC4C7D0),
    inverseSurface = Color(0xFF2D2E35),
    inverseOnSurface = Color(0xFFF1F2F5)
)

/** Fill colour used by the round preview swatches in the theme picker. */
internal fun themePreviewColor(mode: String): Color = when (mode) {
    "DARK" -> DarkPalette.surfaceContainerHigh
    "LIGHT" -> Color(0xFFFFFFFF)
    "OBSIDIAN" -> ObsidianPalette.surfaceContainerHigh
    "DEEP_OCEAN" -> DeepOceanPalette.surfaceContainerHigh
    "TWILIGHT" -> TwilightPalette.surfaceContainerHigh
    "BLACK" -> Color(0xFF000000)
    "LIGHT_GRAY" -> LightGrayPalette.surfaceContainerHigh
    else -> Color(0xFF8B8B96)
}
