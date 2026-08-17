package com.example.fitlocket.utils

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log

/**
 * Quản lý âm thanh chuông báo và rung haptic khi đồng hồ đếm ngược nấu ăn hoàn thành.
 * Tuân thủ Android Lifecycle và giải phóng bộ nhớ an toàn.
 */
class CookingSoundManager(private val context: Context) {

    private var toneGenerator: ToneGenerator? = null

    init {
        try {
            toneGenerator = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 90)
        } catch (e: Exception) {
            Log.e("CookingSoundManager", "Không thể khởi tạo ToneGenerator: ${e.localizedMessage}")
        }
    }

    /**
     * Phát âm thanh hoàn thành (Chime/Beep) và kích hoạt rung nhẹ.
     */
    fun playCompletionChimeAndVibrate() {
        playChime()
        triggerVibration()
    }

    /**
     * Phát tiếng chuông thông báo hoàn thành.
     */
    fun playChime() {
        try {
            toneGenerator?.startTone(ToneGenerator.TONE_PROP_BEEP2, 600)
        } catch (e: Exception) {
            Log.e("CookingSoundManager", "Lỗi khi phát chuông: ${e.localizedMessage}")
        }
    }

    /**
     * Rung thiết bị an toàn trên các phiên bản Android khác nhau.
     */
    fun triggerVibration() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                val vibrator = vibratorManager?.defaultVibrator
                if (vibrator?.hasVibrator() == true) {
                    vibrator.vibrate(VibrationEffect.createOneShot(500, VibrationEffect.DEFAULT_AMPLITUDE))
                }
            } else {
                @Suppress("DEPRECATION")
                val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                if (vibrator?.hasVibrator() == true) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        vibrator.vibrate(VibrationEffect.createOneShot(500, VibrationEffect.DEFAULT_AMPLITUDE))
                    } else {
                        @Suppress("DEPRECATION")
                        vibrator.vibrate(500)
                    }
                }
            }
        } catch (e: Exception) {
            Log.e("CookingSoundManager", "Lỗi khi kích hoạt rung: ${e.localizedMessage}")
        }
    }

    /**
     * Dừng âm thanh đang phát (nếu có).
     */
    fun stop() {
        try {
            toneGenerator?.stopTone()
        } catch (e: Exception) {
            Log.e("CookingSoundManager", "Lỗi khi dừng ToneGenerator: ${e.localizedMessage}")
        }
    }

    /**
     * Giải phóng tài nguyên hệ thống hoàn toàn khi Composable bị dispose hoặc ViewModel bị clear.
     */
    fun release() {
        try {
            toneGenerator?.stopTone()
            toneGenerator?.release()
            toneGenerator = null
        } catch (e: Exception) {
            Log.e("CookingSoundManager", "Lỗi khi giải phóng ToneGenerator: ${e.localizedMessage}")
        }
    }
}
