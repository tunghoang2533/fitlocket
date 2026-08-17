package com.example.fitlocket.util

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType

/**
 * HapticUtils — tiện ích rung phản hồi xúc giác cho FitLocket.
 *
 * Sử dụng 2 tầng:
 *  1. [LocalHapticFeedback] (Compose API) — cho các sự kiện UI thông thường (click, tick).
 *  2. [VibrationEffect] (Android API 26+) — cho các sự kiện quan trọng hơn
 *     (hoàn thành mục tiêu, kết nối cân thành công) với pattern tùy chỉnh.
 *
 * Cách dùng trong Composable:
 * ```kotlin
 * val haptic = LocalHapticFeedback.current
 * val context = LocalContext.current
 *
 * Button(onClick = {
 *     HapticUtils.performMediumClick(haptic)
 * }) { ... }
 *
 * LaunchedEffect(isGoalReached) {
 *     if (isGoalReached) HapticUtils.performGoalAchieved(context)
 * }
 * ```
 */
object HapticUtils {

    /**
     * Haptic nhẹ — dùng cho click thông thường, toggle.
     */
    fun performTick(haptic: HapticFeedback) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    /**
     * Haptic vừa — dùng cho quick-add buttons (uống nước, thêm dữ liệu).
     */
    fun performMediumClick(haptic: HapticFeedback) {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    /**
     * Haptic mạnh — dùng cho sự kiện quan trọng: đạt mục tiêu, kết nối cân OK.
     * Tạo pattern "double-pulse" đặc trưng để phân biệt với click thường.
     * Fallback về LongPress haptic nếu Vibrator không khả dụng.
     */
    fun performSuccess(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            val vibrator = manager?.defaultVibrator
            vibrator?.vibrate(
                VibrationEffect.createWaveform(
                    longArrayOf(0L, 60L, 80L, 120L), // delay, on, off, on
                    intArrayOf(0, 180, 0, 255),        // amplitude
                    -1 // no repeat
                )
            )
        } else {
            @Suppress("DEPRECATION")
            val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(
                    VibrationEffect.createWaveform(
                        longArrayOf(0L, 60L, 80L, 120L),
                        intArrayOf(0, 180, 0, 255),
                        -1
                    )
                )
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(longArrayOf(0L, 60L, 80L, 120L), -1)
            }
        }
    }

    /**
     * Haptic kết nối BLE thành công — single medium pulse.
     */
    fun performBleConnected(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val vibrator = getVibrator(context)
            vibrator?.vibrate(
                VibrationEffect.createOneShot(80L, VibrationEffect.DEFAULT_AMPLITUDE)
            )
        }
    }

    /**
     * Haptic hoàn thành set tập workout — pattern đặc biệt.
     */
    fun performSetCompleted(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val vibrator = getVibrator(context)
            vibrator?.vibrate(
                VibrationEffect.createWaveform(
                    longArrayOf(0L, 40L, 40L, 80L),
                    intArrayOf(0, 120, 0, 200),
                    -1
                )
            )
        }
    }

    // ── Internal helpers ──────────────────────────────────────────────────

    private fun getVibrator(context: Context): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }
}
