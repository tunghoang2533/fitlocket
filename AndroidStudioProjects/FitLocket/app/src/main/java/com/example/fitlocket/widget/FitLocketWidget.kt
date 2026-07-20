package com.example.fitlocket.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.fitlocket.R
import com.example.fitlocket.MainActivity
import com.example.fitlocket.util.formatNumber
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Widget dữ liệu cho màn hình chính Android.
 * Hiển thị: số bước, nước uống, cân nặng.
 *
 * Dữ liệu được cập nhật từ FitViewModel qua [updateWidget].
 */
open class FitLocketWidget : AppWidgetProvider() {

    /** Mỗi subclass trả về layout widget tương ứng. */
    protected open fun getWidgetLayout(): Int = R.layout.fitlocket_widget

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val layoutRes = getWidgetLayout()
        for (appWidgetId in appWidgetIds) {
            widgetLayoutMap[appWidgetId] = layoutRes
            updateAppWidget(context, appWidgetManager, appWidgetId)
        }
    }

    override fun onEnabled(context: Context) {
        // Widget đầu tiên được thêm
    }

    override fun onDisabled(context: Context) {
        // Widget cuối cùng bị xoá
    }

    companion object {
        private const val PREFS_NAME = "widget_cache"
        private const val KEY_WATER_GOAL = "water_goal_ml"
        private const val KEY_STEP_GOAL = "step_goal"

        private fun loadCachedWaterGoal(context: Context): Int {
            return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getInt(KEY_WATER_GOAL, 2000)
        }

        private fun saveCachedWaterGoal(context: Context, goalMl: Int) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putInt(KEY_WATER_GOAL, goalMl)
                .apply()
        }

        private fun loadCachedStepGoal(context: Context): Int {
            return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getInt(KEY_STEP_GOAL, 10000)
        }

        private fun saveCachedStepGoal(context: Context, goal: Int) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putInt(KEY_STEP_GOAL, goal)
                .apply()
        }

        private var cachedSteps: Long = 0L
        private var cachedWaterMl: Int = 0
        private var cachedWaterGoalMl: Int = 2000
        private var cachedWaterGoalInitialized: Boolean = false
        private var cachedWeight: Double? = null
        private var cachedCalories: Int = 0
        private var cachedMaxSteps: Int = 10000
        private var cachedMaxStepsInitialized: Boolean = false
        private var cachedIsLoading: Boolean = false

        /** Map lưu layout resource tương ứng với từng appWidgetId. */
        private val widgetLayoutMap = mutableMapOf<Int, Int>()

        /**
         * Cập nhật trạng thái loading cho widget.
         * Gọi trước khi bắt đầu đọc dữ liệu từ Health Connect.
         */
        fun setWidgetLoadingState(context: Context, isLoading: Boolean) {
            cachedIsLoading = isLoading
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val providerClasses = listOf(
                FitLocketWidget::class.java,
                FitLocketWidgetSmall::class.java,
                FitLocketWidgetLarge::class.java,
                FitLocketWidgetGreen::class.java,
                FitLocketWidgetPurple::class.java,
                FitLocketWidgetOrange::class.java
            )
            val allWidgetIds = mutableSetOf<Int>()
            for (cls in providerClasses) {
                val cn = ComponentName(context, cls)
                val ids = appWidgetManager.getAppWidgetIds(cn)
                allWidgetIds.addAll(ids.toList())
            }
            for (appWidgetId in allWidgetIds) {
                updateAppWidget(context, appWidgetManager, appWidgetId)
            }
        }

        /**
         * Cập nhật dữ liệu widget và refresh tất cả widget instances.
         * Gọi hàm này từ ViewModel sau khi có dữ liệu mới.
         */
        fun updateWidget(
            context: Context,
            steps: Long,
            waterMl: Int,
            weightKg: Double?,
            maxSteps: Int = 10000,
            calories: Int = 0,
            waterGoalMl: Int = 2000
        ) {
            cachedIsLoading = false  // Reset loading state when data arrives
            cachedSteps = steps
            cachedWaterMl = waterMl
            cachedWaterGoalMl = waterGoalMl
            cachedWaterGoalInitialized = true
            cachedMaxSteps = maxSteps
            cachedMaxStepsInitialized = true
            // Persist goal để widget luôn có giá trị đúng ngay từ lần khởi tạo đầu
            saveCachedWaterGoal(context, waterGoalMl)
            saveCachedStepGoal(context, maxSteps)
            cachedWeight = weightKg
            cachedCalories = calories

            forceRefreshWidgets(context)
        }

        fun forceRefreshWidgets(context: Context) {
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val providerClasses = listOf(
                FitLocketWidget::class.java,
                FitLocketWidgetSmall::class.java,
                FitLocketWidgetLarge::class.java,
                FitLocketWidgetGreen::class.java,
                FitLocketWidgetPurple::class.java,
                FitLocketWidgetOrange::class.java
            )
            val allWidgetIds = mutableSetOf<Int>()
            for (cls in providerClasses) {
                val cn = ComponentName(context, cls)
                val ids = appWidgetManager.getAppWidgetIds(cn)
                allWidgetIds.addAll(ids.toList())
            }

            for (appWidgetId in allWidgetIds) {
                updateAppWidget(context, appWidgetManager, appWidgetId)
            }
        }

        private fun updateAppWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            // Sử dụng layout đã đăng ký cho widget này (medium dark mặc định)
            val layoutRes = widgetLayoutMap[appWidgetId] ?: R.layout.fitlocket_widget
            val views = RemoteViews(context.packageName, layoutRes)

            // ─── Phát hiện Dark/Light Mode ───
            val isDark = isDarkMode(context)

            // ─── Khôi phục goal từ SharedPreferences nếu cache chưa được ghi đè ───
            if (!cachedWaterGoalInitialized) {
                cachedWaterGoalMl = loadCachedWaterGoal(context)
            }
            if (!cachedMaxStepsInitialized) {
                cachedMaxSteps = loadCachedStepGoal(context)
            }

            // ─── Loading state ───
            val isLoading = cachedIsLoading

            // ─── Đọc cài đặt hiển thị ───
            val showSteps = WidgetConfig.isStepsVisible(context) && !isLoading
            val showStepProgress = WidgetConfig.isStepProgressVisible(context) && !isLoading
            val showWater = WidgetConfig.isWaterVisible(context) && !isLoading
            val showWaterProgress = WidgetConfig.isWaterProgressVisible(context) && !isLoading
            val showWeight = WidgetConfig.isWeightVisible(context) && !isLoading
            val showCalories = WidgetConfig.isCaloriesVisible(context) && !isLoading

            // ─── Steps ───
            views.setViewVisibility(R.id.widget_steps_row,
                if (showSteps) android.view.View.VISIBLE else android.view.View.GONE)
            val stepsText = formatNumber(cachedSteps)
            views.setTextViewText(R.id.widget_steps_value, stepsText)
            views.setViewVisibility(R.id.widget_steps_progress,
                if (showSteps && showStepProgress) android.view.View.VISIBLE else android.view.View.GONE)
            val progressPercent = if (cachedMaxSteps > 0) {
                ((cachedSteps.toFloat() / cachedMaxSteps) * 100).toInt().coerceIn(0, 100)
            } else 0
            views.setProgressBar(R.id.widget_steps_progress, 100, progressPercent, false)

            // ─── Water ───
            views.setViewVisibility(R.id.widget_water_row,
                if (showWater) android.view.View.VISIBLE else android.view.View.GONE)
            val waterText = if (cachedWaterMl >= 1000) {
                String.format(Locale.US, "%.1fL", cachedWaterMl / 1000.0)
            } else {
                "${cachedWaterMl}ml"
            }
            views.setTextViewText(R.id.widget_water_value, waterText)
            views.setViewVisibility(R.id.widget_water_progress,
                if (showWater && showWaterProgress) android.view.View.VISIBLE else android.view.View.GONE)
            val waterProgress = if (cachedWaterGoalMl > 0) {
                ((cachedWaterMl.toFloat() / cachedWaterGoalMl) * 100).toInt().coerceIn(0, 100)
            } else 0
            views.setProgressBar(R.id.widget_water_progress, 100, waterProgress, false)

            // ─── Weight ───
            views.setViewVisibility(R.id.widget_weight_row,
                if (showWeight) android.view.View.VISIBLE else android.view.View.GONE)
            val weightText = cachedWeight?.let {
                String.format(Locale.US, "%.1f kg", it)
            } ?: "-- kg"
            views.setTextViewText(R.id.widget_weight_value, weightText)

            // ─── Calories (large layout) ───
            try {
                views.setViewVisibility(R.id.widget_calories_row,
                    if (showCalories) android.view.View.VISIBLE else android.view.View.GONE)
                val caloriesText = if (cachedCalories > 0) {
                    "${cachedCalories}"
                } else {
                    "--"
                }
                views.setTextViewText(R.id.widget_calories_value, caloriesText)
            } catch (_: Exception) {
                // Calories row chỉ có trong large layout, các layout khác bỏ qua
            }

            // ─── Loading indicator ───
            try {
                views.setViewVisibility(R.id.widget_loading,
                    if (isLoading) android.view.View.VISIBLE else android.view.View.GONE)
            } catch (_: Exception) { }

            // ─── Dark/Light Theme ───
            applyWidgetTheme(context, views, layoutRes, isDark)

            // ─── Last updated ───
            val timeStr = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
            views.setTextViewText(R.id.widget_last_updated, timeStr)

            // ─── Click to open app ───
            val intent = Intent(context, MainActivity::class.java)
            val pendingIntent = PendingIntent.getActivity(
                context, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_container, pendingIntent)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        /** Kiểm tra hệ thống đang ở chế độ tối hay sáng. */
        private fun isDarkMode(context: Context): Boolean {
            return (context.resources.configuration.uiMode and
                    android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                    android.content.res.Configuration.UI_MODE_NIGHT_YES
        }

        /**
         * Áp dụng theme (Dark/Light) cho widget.
         * Đổi background card, màu chữ, separator, hint text.
         */
        private fun applyWidgetTheme(
            context: Context,
            views: RemoteViews,
            layoutRes: Int,
            isDark: Boolean
        ) {
            // Chọn background drawable dựa trên layout và theme
            val bgRes = when (layoutRes) {
                R.layout.fitlocket_widget_medium_green ->
                    if (isDark) R.drawable.widget_bg_green else R.drawable.widget_bg_green_light
                R.layout.fitlocket_widget_medium_purple ->
                    if (isDark) R.drawable.widget_bg_purple else R.drawable.widget_bg_purple_light
                R.layout.fitlocket_widget_medium_orange ->
                    if (isDark) R.drawable.widget_bg_orange else R.drawable.widget_bg_orange_light
                else -> // default, small, large
                    if (isDark) R.drawable.widget_bg else R.drawable.widget_bg_light
            }
            views.setInt(R.id.widget_card, "setBackgroundResource", bgRes)

            // Màu chữ & separator theo theme
            val titleColor = if (isDark) 0xFFFFFFFF.toInt() else 0xFF1A1A1A.toInt()
            val labelColor = if (isDark) 0xB0FFFFFF.toInt() else 0x80000000.toInt()
            val hintColor = if (isDark) 0x40FFFFFF.toInt() else 0x40000000.toInt()
            val separatorColor = if (isDark) 0x33FFFFFF.toInt() else 0x1A000000.toInt()
            val updatedColor = if (isDark) 0x80FFFFFF.toInt() else 0x80000000.toInt()

            views.setTextColor(R.id.widget_title, titleColor)
            views.setTextColor(R.id.widget_last_updated, updatedColor)
            try {
                views.setInt(R.id.widget_separator, "setBackgroundColor", separatorColor)
            } catch (_: Exception) { }
            try {
                views.setInt(R.id.widget_hint, "setTextColor", hintColor)
            } catch (_: Exception) { }
            // Loading text color
            try {
                views.setTextColor(R.id.widget_loading_text, labelColor)
            } catch (_: Exception) { }
        }


    }
}
