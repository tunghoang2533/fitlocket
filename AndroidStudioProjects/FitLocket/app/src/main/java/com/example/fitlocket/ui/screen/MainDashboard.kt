package com.example.fitlocket.ui.screen

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import com.example.fitlocket.ui.theme.FitLocketTheme
import com.example.fitlocket.ui.util.isTabletOrLandscape
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.fitlocket.ui.viewmodel.FitViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun MainDashboard() {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val colors = FitLocketTheme.colors
    val fitViewModel: FitViewModel = viewModel()
    val fitUiState by fitViewModel.uiState.collectAsStateWithLifecycle()
    val showAppTour = fitUiState.showAppTour
    val tourStep = fitUiState.tourStep

    // Sync tab selection when tour is active
    LaunchedEffect(showAppTour, tourStep) {
        if (showAppTour) {
            selectedTab = (tourStep - 1).coerceIn(0, 4)
        }
    }

    val isTablet = isTabletOrLandscape()

    Box(modifier = Modifier.fillMaxSize()) {
        if (isTablet) {
            // Tablet: Row with NavigationRail (sidebar) + content
            Row(modifier = Modifier.fillMaxSize()) {
                NavigationRail(
                    containerColor = colors.navBarBg,
                    contentColor = MaterialTheme.colorScheme.onSurface
                ) {
                    NavigationRailItem(
                        selected = selectedTab == 0,
                        onClick = { if (!showAppTour) selectedTab = 0 },
                        icon = { Icon(Icons.Default.Home, contentDescription = "Trang chủ") },
                        label = { Text("Trang chủ") },
                        colors = NavigationRailItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    )
                    NavigationRailItem(
                        selected = selectedTab == 1,
                        onClick = { if (!showAppTour) selectedTab = 1 },
                        icon = { Icon(Icons.Default.CameraAlt, contentDescription = "Nhật ký") },
                        label = { Text("Nhật ký") },
                        colors = NavigationRailItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    )
                    NavigationRailItem(
                        selected = selectedTab == 2,
                        onClick = { if (!showAppTour) selectedTab = 2 },
                        icon = { Icon(Icons.Default.RestaurantMenu, contentDescription = "Đầu bếp AI") },
                        label = { Text("Đầu bếp AI") },
                        colors = NavigationRailItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    )
                    NavigationRailItem(
                        selected = selectedTab == 3,
                        onClick = { if (!showAppTour) selectedTab = 3 },
                        icon = { Icon(Icons.Default.FitnessCenter, contentDescription = "Tập luyện") },
                        label = { Text("Tập luyện") },
                        colors = NavigationRailItemDefaults.colors(
                            selectedIconColor = colors.workout,
                            selectedTextColor = colors.workout,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            indicatorColor = colors.workoutContainer
                        )
                    )
                    NavigationRailItem(
                        selected = selectedTab == 4,
                        onClick = { if (!showAppTour) selectedTab = 4 },
                        icon = { Icon(Icons.Default.Person, contentDescription = "Hồ sơ") },
                        label = { Text("Hồ sơ") },
                        colors = NavigationRailItemDefaults.colors(
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.primary,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            indicatorColor = MaterialTheme.colorScheme.primaryContainer
                        )
                    )
                }

                Surface(modifier = Modifier.weight(1f)) {
                    AnimatedContent(
                        targetState = selectedTab,
                        transitionSpec = {
                            val direction = targetState - initialState
                            val slideDir = if (direction > 0) 1 else -1

                            (slideInHorizontally(
                                animationSpec = tween(350),
                                initialOffsetX = { fullWidth -> slideDir * fullWidth / 4 }
                            ) + fadeIn(animationSpec = tween(300)))
                                .togetherWith(
                                    slideOutHorizontally(
                                        animationSpec = tween(250),
                                        targetOffsetX = { fullWidth -> -slideDir * fullWidth / 6 }
                                    ) + fadeOut(animationSpec = tween(200))
                                )
                                .using(SizeTransform(clip = false))
                        },
                        label = "tabAnimation"
                    ) { tab ->
                        when (tab) {
                            0 -> HomeScreen()
                            1 -> LocketDiaryScreen()
                            2 -> AiScreen()
                            3 -> WorkoutScreen()
                            4 -> ProfileScreen()
                        }
                    }
                }
            }
        } else {
            // Phone: Scaffold with bottom NavigationBar
            Scaffold(
                bottomBar = {
                    NavigationBar(
                        containerColor = colors.navBarBg,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ) {
                        NavigationBarItem(
                            selected = selectedTab == 0,
                            onClick = { if (!showAppTour) selectedTab = 0 },
                            icon = { Icon(Icons.Default.Home, contentDescription = "Trang chủ") },
                            label = { Text("Trang chủ") },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        )
                        NavigationBarItem(
                            selected = selectedTab == 1,
                            onClick = { if (!showAppTour) selectedTab = 1 },
                            icon = { Icon(Icons.Default.CameraAlt, contentDescription = "Nhật ký") },
                            label = { Text("Nhật ký") },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        )
                        NavigationBarItem(
                            selected = selectedTab == 2,
                            onClick = { if (!showAppTour) selectedTab = 2 },
                            icon = { Icon(Icons.Default.RestaurantMenu, contentDescription = "Đầu bếp AI") },
                            label = { Text("Đầu bếp AI") },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        )
                        NavigationBarItem(
                            selected = selectedTab == 3,
                            onClick = { if (!showAppTour) selectedTab = 3 },
                            icon = { Icon(Icons.Default.FitnessCenter, contentDescription = "Tập luyện") },
                            label = { Text("Tập luyện") },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = colors.workout,
                                selectedTextColor = colors.workout,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                indicatorColor = colors.workoutContainer
                            )
                        )
                        NavigationBarItem(
                            selected = selectedTab == 4,
                            onClick = { if (!showAppTour) selectedTab = 4 },
                            icon = { Icon(Icons.Default.Person, contentDescription = "Hồ sơ") },
                            label = { Text("Hồ sơ") },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        )
                    }
                }
            ) { innerPadding ->
                Surface(
                    modifier = Modifier.padding(innerPadding)
                ) {
                    AnimatedContent(
                        targetState = selectedTab,
                        transitionSpec = {
                            val direction = targetState - initialState
                            val slideDir = if (direction > 0) 1 else -1

                            (slideInHorizontally(
                                animationSpec = tween(350),
                                initialOffsetX = { fullWidth -> slideDir * fullWidth / 4 }
                            ) + fadeIn(animationSpec = tween(300)))
                                .togetherWith(
                                    slideOutHorizontally(
                                        animationSpec = tween(250),
                                        targetOffsetX = { fullWidth -> -slideDir * fullWidth / 6 }
                                    ) + fadeOut(animationSpec = tween(200))
                                )
                                .using(SizeTransform(clip = false))
                        },
                        label = "tabAnimation"
                    ) { tab ->
                        when (tab) {
                            0 -> HomeScreen()
                            1 -> LocketDiaryScreen()
                            2 -> AiScreen()
                            3 -> WorkoutScreen()
                            4 -> ProfileScreen()
                        }
                    }
                }
            }
        }
    }
}
