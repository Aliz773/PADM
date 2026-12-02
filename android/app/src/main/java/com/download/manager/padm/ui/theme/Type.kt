package com.download.manager.padm.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp

// Material 3 type scale with zero letter-spacing. Positive tracking is a
// Latin-script convention and makes Persian/Arabic text look uneven,
// especially when a screen mixes several font sizes.
private val Default = Typography()

val Typography = Typography(
    displayLarge = Default.displayLarge.copy(fontFamily = FontFamily.Default, letterSpacing = 0.sp),
    displayMedium = Default.displayMedium.copy(fontFamily = FontFamily.Default, letterSpacing = 0.sp),
    displaySmall = Default.displaySmall.copy(fontFamily = FontFamily.Default, letterSpacing = 0.sp),
    headlineLarge = Default.headlineLarge.copy(fontFamily = FontFamily.Default, letterSpacing = 0.sp),
    headlineMedium = Default.headlineMedium.copy(fontFamily = FontFamily.Default, letterSpacing = 0.sp),
    headlineSmall = Default.headlineSmall.copy(fontFamily = FontFamily.Default, letterSpacing = 0.sp),
    titleLarge = Default.titleLarge.copy(fontFamily = FontFamily.Default, letterSpacing = 0.sp),
    titleMedium = Default.titleMedium.copy(fontFamily = FontFamily.Default, letterSpacing = 0.sp),
    titleSmall = Default.titleSmall.copy(fontFamily = FontFamily.Default, letterSpacing = 0.sp),
    bodyLarge = Default.bodyLarge.copy(fontFamily = FontFamily.Default, letterSpacing = 0.sp),
    bodyMedium = Default.bodyMedium.copy(fontFamily = FontFamily.Default, letterSpacing = 0.sp),
    bodySmall = Default.bodySmall.copy(fontFamily = FontFamily.Default, letterSpacing = 0.sp),
    labelLarge = Default.labelLarge.copy(fontFamily = FontFamily.Default, letterSpacing = 0.sp),
    labelMedium = Default.labelMedium.copy(fontFamily = FontFamily.Default, letterSpacing = 0.sp),
    labelSmall = Default.labelSmall.copy(fontFamily = FontFamily.Default, letterSpacing = 0.sp)
)
