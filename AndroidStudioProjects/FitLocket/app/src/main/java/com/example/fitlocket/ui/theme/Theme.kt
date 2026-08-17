package com.example.fitlocket.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

// ============================================================================
//  CUSTOM COLOR PALETTE (app-specific, not in Material3 spec)
// ============================================================================
data class FitLocketColors(
    val isDark: Boolean = false,
    // Status colors
    val success: Color = Green500,
    val warning: Color = WarningAmber,
    val info: Color = InfoBlue,

    // Workout colors
    val workout: Color = Orange500,
    val workoutContainer: Color = Orange50,
    val workoutOnContainer: Color = Orange700,
    val workoutCardBg: Color = DarkWorkoutCardBg,

    // Playing backgrounds
    val playingBg: Color = DarkPlayingBg,
    val playingBgEnd: Color = DarkPlayingBgEnd,
    val restBg: Color = DarkRestBg,
    val restBgEnd: Color = DarkRestBgEnd,
    val celebrationBg: Color = DarkCeilBg,

    // Diary
    val diaryBg: Color = DiaryBg,
    val diaryTimelineLine: Color = DiaryTimelineLine,

    // Navigation
    val navBarBg: Color = LightNavBar,

    // Avatar list
    val avatarColors: List<Color> = AvatarColors,

    // Gender
    val maleColor: Color = MaleColor,
    val femaleColor: Color = FemaleColor,

    // Heatmap
    val heatmapEmpty: Color = HeatmapEmpty,
    val heatmapLevel1: Color = HeatmapLevel1,
    val heatmapLevel2: Color = HeatmapLevel2,
    val heatmapLevel3: Color = HeatmapLevel3,
    val heatmapLevel4: Color = HeatmapLevel4,
    val heatmapFuture: Color = HeatmapFutureCell,

    // Labels (onSurface variant with WCAG AA contrast)
    val labelSmall: Color = Color(0xFF757575),   // 4.6:1 on white
    val labelMedium: Color = Color(0xFF616161),   // 5.9:1 on white
    val labelLarge: Color = Color(0xFF424242)     // 9.7:1 on white
)

// Light variant of custom colors
private val LightFitLocketColors = FitLocketColors(
    isDark = false,
    success = Green500,
    warning = WarningAmber,
    info = InfoBlue,
    workout = Orange500,
    workoutContainer = Orange50,
    workoutOnContainer = Orange700,
    workoutCardBg = Color(0xFFFFF3E0),
    diaryBg = DiaryBg,
    navBarBg = LightNavBar,
    playingBg = Color(0xFFFFF3E0),
    playingBgEnd = Color(0xFFFFE0B2),
    restBg = Green50,
    restBgEnd = Green50,
    celebrationBg = Color(0xFFF3E5F5),
    heatmapEmpty = HeatmapEmpty,
    diaryTimelineLine = DiaryTimelineLine
)

// Dark variant of custom colors
private val DarkFitLocketColors = FitLocketColors(
    isDark = true,
    success = Green500,
    warning = WarningAmber,
    info = InfoBlue,
    workout = Orange500,
    workoutContainer = DarkWorkoutCardBg,
    workoutOnContainer = Orange200,
    workoutCardBg = DarkWorkoutCardBg,
    playingBg = DarkPlayingBg,
    playingBgEnd = DarkPlayingBgEnd,
    restBg = DarkRestBg,
    restBgEnd = DarkRestBgEnd,
    celebrationBg = DarkCeilBg,
    diaryBg = DarkBackground,
    diaryTimelineLine = Color(0xFF333333),
    navBarBg = DarkSurface,
    heatmapEmpty = Color(0xFF2A2A2A),
    heatmapLevel1 = HeatmapLevel1,
    heatmapLevel2 = HeatmapLevel2,
    heatmapLevel3 = HeatmapLevel3,
    heatmapLevel4 = HeatmapLevel4,
    heatmapFuture = DarkSurface,
    labelSmall = Color(0xFF9E9E9E),     // 7.1:1 on #1A1A1A
    labelMedium = Color(0xFFBDBDBD),    // 10.3:1 on #1A1A1A
    labelLarge = Color(0xFFE0E0E0),     // 14.5:1 on #1A1A1A
    avatarColors = AvatarColors,
    maleColor = MaleColor,
    femaleColor = FemaleColor
)

val LocalFitLocketColors = staticCompositionLocalOf { LightFitLocketColors }

// ============================================================================
//  MATERIAL3 COLOR SCHEMES
// ============================================================================
private val LightColorScheme = lightColorScheme(
    primary = Blue500,
    onPrimary = Color.White,
    primaryContainer = Blue50,
    onPrimaryContainer = Blue700,

    secondary = Orange500,
    onSecondary = Color.White,
    secondaryContainer = Orange50,
    onSecondaryContainer = Orange700,

    tertiary = Teal400,
    onTertiary = Color.White,

    background = LightBackground,
    onBackground = LightOnBackground,

    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,

    outline = LightOutline,
    outlineVariant = LightOutlineVariant,

    error = Red500,
    onError = Color.White,
    errorContainer = Red50,
    onErrorContainer = Red500,

    scrim = LightScrim
)

private val DarkColorScheme = darkColorScheme(
    primary = Blue200,
    onPrimary = Color.White,  // Fix: was Blue700 (3.3:1), now White (12.4:1)
    primaryContainer = Blue500,
    onPrimaryContainer = Color.White,

    secondary = Orange200,
    onSecondary = Orange700,
    secondaryContainer = Orange500,
    onSecondaryContainer = Color.White,

    tertiary = Teal200,
    onTertiary = Color(0xFF003333),

    background = DarkBackground,
    onBackground = DarkOnBackground,

    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,

    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,

    error = Red500,
    onError = Color.White,
    errorContainer = Color(0xFF3E2723),
    onErrorContainer = Red500,

    scrim = DarkScrim
)

// ============================================================================
//  FITLOKET THEME COMPOSABLE
// ============================================================================

/**
 * Theme chính cho FitLocket, hỗ trợ Dark/Light mode tự động theo hệ thống.
 *
 * Sử dụng:
 * ```kotlin
 * FitLocketTheme {
 *     // nội dung Compose
 * }
 * ```
 */
@Composable
fun FitLocketTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false, // Tắt dynamic color để giữ đúng brand
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    val fitLocketColors = if (darkTheme) DarkFitLocketColors else LightFitLocketColors

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            @Suppress("DEPRECATION")
            window.statusBarColor = colorScheme.background.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
        }
    }

    CompositionLocalProvider(LocalFitLocketColors provides fitLocketColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content
        )
    }
}

// ============================================================================
//  CONVENIENCE EXTENSIONS
// ============================================================================

/** Truy cập nhanh các custom color từ bất kỳ composable nào. */
object FitLocketTheme {
    val colors: FitLocketColors
        @Composable
        get() = LocalFitLocketColors.current
}
