package com.example.fitlocket.ui.navigation

import kotlinx.serialization.Serializable

sealed class ScreenRoute {
    @Serializable data object Home : ScreenRoute()
    @Serializable data object Diary : ScreenRoute()
    @Serializable data object AiChat : ScreenRoute()
    @Serializable data object Workout : ScreenRoute()
    @Serializable data object Profile : ScreenRoute()

    // Sub-screens
    @Serializable data object Calorie : ScreenRoute()
    @Serializable data class CalorieHistory(val userId: Int) : ScreenRoute()
    @Serializable data object Water : ScreenRoute()
    @Serializable data object WaterActivity : ScreenRoute()
    @Serializable data object Goals : ScreenRoute()
    @Serializable data object Scale : ScreenRoute()
    @Serializable data object Report : ScreenRoute()
    @Serializable data object Login : ScreenRoute()
    @Serializable data object ProfileSetup : ScreenRoute()
}

enum class BottomTab(
    val route: ScreenRoute,
    val label: String,
    val icon: String
) {
    HOME(ScreenRoute.Home, "Trang chủ", "home"),
    DIARY(ScreenRoute.Diary, "Nhật ký", "camera_alt"),
    AI(ScreenRoute.AiChat, "Đầu bếp AI", "restaurant_menu"),
    WORKOUT(ScreenRoute.Workout, "Tập luyện", "fitness_center"),
    PROFILE(ScreenRoute.Profile, "Hồ sơ", "person")
}
