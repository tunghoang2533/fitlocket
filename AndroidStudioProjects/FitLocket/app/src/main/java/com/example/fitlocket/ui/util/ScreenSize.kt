package com.example.fitlocket.ui.util

import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class ScreenType {
    PHONE,
    TABLET,
    FOLDABLE
}

val LocalScreenType = staticCompositionLocalOf { ScreenType.PHONE }
val LocalIsTablet = staticCompositionLocalOf { false }

@Composable
fun ProvideScreenType(content: @Composable () -> Unit) {
    val configuration = LocalConfiguration.current
    val screenWidthDp = configuration.screenWidthDp.dp
    val screenHeightDp = configuration.screenHeightDp.dp

    val screenType = when {
        screenWidthDp >= 600.dp -> ScreenType.TABLET
        screenWidthDp >= 400.dp && screenHeightDp >= 700.dp -> ScreenType.FOLDABLE
        else -> ScreenType.PHONE
    }

    CompositionLocalProvider(
        LocalScreenType provides screenType,
        LocalIsTablet provides (screenType == ScreenType.TABLET),
        content = content
    )
}

@Composable
fun isTablet(): Boolean = LocalIsTablet.current

@Composable
fun isTabletOrLandscape(): Boolean {
    val configuration = LocalConfiguration.current
    val screenWidthDp = configuration.screenWidthDp.dp
    return screenWidthDp >= 600.dp
}
