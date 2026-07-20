package com.example.fitlocket.widget

import android.content.Context

/**
 * Quản lý cài đặt hiển thị các chỉ số trên widget màn hình chính.
 * Dùng SharedPreferences với key riêng cho từng widget instance (appWidgetId),
 * nhưng mặc định áp dụng cho tất cả widget.
 *
 * Mặc định: hiển thị tất cả chỉ số.
 */
object WidgetConfig {

    private const val PREFS_NAME = "widget_config"
    private const val KEY_SHOW_STEPS = "show_steps"
    private const val KEY_SHOW_STEP_PROGRESS = "show_step_progress"
    private const val KEY_SHOW_WATER = "show_water"
    private const val KEY_SHOW_WATER_PROGRESS = "show_water_progress"
    private const val KEY_SHOW_WEIGHT = "show_weight"
    private const val KEY_SHOW_CALORIES = "show_calories"
    private const val KEY_SHOW_FASTING = "show_fasting"

    // ─── DEFAULTS ───

    fun isStepsVisible(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_SHOW_STEPS, true)

    fun isStepProgressVisible(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_SHOW_STEP_PROGRESS, true)

    fun isWaterVisible(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_SHOW_WATER, true)

    fun isWaterProgressVisible(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_SHOW_WATER_PROGRESS, true)

    fun isWeightVisible(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_SHOW_WEIGHT, true)

    fun isCaloriesVisible(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_SHOW_CALORIES, true)

    fun isFastingVisible(context: Context): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_SHOW_FASTING, true)

    // ─── SETTERS ───

    fun setStepsVisible(context: Context, visible: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_SHOW_STEPS, visible).apply()
    }

    fun setStepProgressVisible(context: Context, visible: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_SHOW_STEP_PROGRESS, visible).apply()
    }

    fun setWaterVisible(context: Context, visible: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_SHOW_WATER, visible).apply()
    }

    fun setWaterProgressVisible(context: Context, visible: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_SHOW_WATER_PROGRESS, visible).apply()
    }

    fun setWeightVisible(context: Context, visible: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_SHOW_WEIGHT, visible).apply()
    }

    fun setCaloriesVisible(context: Context, visible: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_SHOW_CALORIES, visible).apply()
    }

    fun setFastingVisible(context: Context, visible: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_SHOW_FASTING, visible).apply()
    }

    /** Reset tất cả về mặc định (hiển thị tất cả). */
    fun resetToDefaults(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().clear().apply()
    }
}
