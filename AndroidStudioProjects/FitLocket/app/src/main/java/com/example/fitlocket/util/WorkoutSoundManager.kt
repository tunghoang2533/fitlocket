package com.example.fitlocket.util

import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import java.util.Locale

/**
 * Quản lý rung, âm thanh hệ thống và giọng nói trong lúc tập luyện.
 * Dùng AudioManager.playSoundEffect() thay vì SoundPool vì không có file raw.
 */
object WorkoutSoundManager {

    private var tts: TextToSpeech? = null
    private var initialized = false
    private var speechEnabled = false
    private var audioManager: AudioManager? = null

    /** Khởi tạo TTS và AudioManager. */
    fun init(context: Context) {
        if (initialized) return
        initialized = true

        audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

        tts = TextToSpeech(context) { status ->
            speechEnabled = (status == TextToSpeech.SUCCESS)
            tts?.language = Locale("vi", "VN")
        }
    }

    /** Phát âm thanh beep (dùng system sound). */
    fun playBeep() {
        try {
            audioManager?.playSoundEffect(AudioManager.FX_KEY_CLICK)
        } catch (_: Exception) { }
    }

    /** Phát âm thanh thành công. */
    fun playSuccess() {
        try {
            audioManager?.playSoundEffect(AudioManager.FX_FOCUS_NAVIGATION_UP)
        } catch (_: Exception) { }
    }

    /** Rung nhẹ. */
    fun vibrate(context: Context, durationMs: Long = 200) {
        try {
            val vibrator = getVibrator(context)
            vibrator?.let {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    it.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    it.vibrate(durationMs)
                }
            }
        } catch (_: Exception) { }
    }

    /** Rung mừng (khi hoàn thành). */
    fun vibrateCelebration(context: Context) {
        try {
            val vibrator = getVibrator(context)
            vibrator?.let {
                val pattern = longArrayOf(0, 200, 100, 200, 100, 300, 100, 500)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    it.vibrate(VibrationEffect.createWaveform(pattern, -1))
                } else {
                    @Suppress("DEPRECATION")
                    it.vibrate(pattern, -1)
                }
            }
        } catch (_: Exception) { }
    }

    /** Đọc tên bài tập. */
    fun speak(text: String) {
        try {
            if (speechEnabled && initialized) {
                tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, null)
            }
        } catch (_: Exception) { }
    }

    /** Giải phóng tài nguyên. */
    fun release() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        audioManager = null
        initialized = false
    }

    private fun getVibrator(context: Context): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }
}
