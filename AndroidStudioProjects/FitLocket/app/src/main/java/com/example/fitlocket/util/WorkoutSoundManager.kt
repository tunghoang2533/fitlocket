package com.example.fitlocket.util

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.SoundPool
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

/**
 * Quản lý rung, âm thanh hệ thống (SoundPool / ToneGenerator / MediaPlayer),
 * AudioFocus (ducking) và giọng nói/TTS trong lúc tập luyện.
 */
object WorkoutSoundManager {

    private var tts: TextToSpeech? = null
    private var initialized = false
    private var speechEnabled = false
    private var audioManager: AudioManager? = null
    private var soundPool: SoundPool? = null
    private var mediaPlayer: MediaPlayer? = null
    private var toneGenerator: ToneGenerator? = null

    private var audioFocusRequest: AudioFocusRequest? = null
    private var focusChangeListener: AudioManager.OnAudioFocusChangeListener? = null
    private var isFocusGranted = false

    /** Khởi tạo TTS, SoundPool, ToneGenerator và AudioManager với locale tiếng Việt (vi-VN) & graceful fallback. */
    fun init(context: Context) {
        if (initialized) return
        initialized = true

        val appContext = context.applicationContext
        audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

        // Khởi tạo AudioFocus listener
        focusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
            when (focusChange) {
                AudioManager.AUDIOFOCUS_LOSS,
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                    isFocusGranted = false
                    stop()
                }
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                    // Âm lượng ứng dụng khác sẽ giảm (ducking)
                }
                AudioManager.AUDIOFOCUS_GAIN -> {
                    isFocusGranted = true
                }
            }
        }

        // Khởi tạo SoundPool hỗ trợ âm thanh độ trễ thấp
        try {
            val audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            soundPool = SoundPool.Builder()
                .setMaxStreams(4)
                .setAudioAttributes(audioAttributes)
                .build()
        } catch (_: Exception) { }

        // Khởi tạo ToneGenerator cho tone chuẩn độ trễ thấp
        try {
            toneGenerator = ToneGenerator(AudioManager.STREAM_MUSIC, 80)
        } catch (_: Exception) { }

        // Khởi tạo TTS
        tts = TextToSpeech(appContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val viLocale = Locale.forLanguageTag("vi-VN")
                val result = tts?.setLanguage(viLocale)
                if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                    val fallbackResult = tts?.setLanguage(Locale.getDefault())
                    speechEnabled = (fallbackResult != TextToSpeech.LANG_MISSING_DATA && fallbackResult != TextToSpeech.LANG_NOT_SUPPORTED)
                } else {
                    speechEnabled = true
                }
                tts?.setSpeechRate(1.0f)
                tts?.setPitch(1.0f)

                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}
                    override fun onDone(utteranceId: String?) {
                        try {
                            abandonAudioFocus()
                        } catch (_: Exception) { }
                    }
                    override fun onError(utteranceId: String?) {
                        try {
                            abandonAudioFocus()
                        } catch (_: Exception) { }
                    }
                })
            } else {
                speechEnabled = false
            }
        }
    }

    /** Request AudioFocus với flag AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK. */
    fun requestAudioFocus(): Boolean {
        val am = audioManager ?: return false
        if (isFocusGranted) return true
        return try {
            val listener = focusChangeListener ?: return false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val playbackAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                    .setAudioAttributes(playbackAttributes)
                    .setAcceptsDelayedFocusGain(false)
                    .setOnAudioFocusChangeListener(listener)
                    .build()
                audioFocusRequest = focusRequest
                val result = am.requestAudioFocus(focusRequest)
                isFocusGranted = (result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
            } else {
                @Suppress("DEPRECATION")
                val result = am.requestAudioFocus(
                    listener,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK
                )
                isFocusGranted = (result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED)
            }
            isFocusGranted
        } catch (_: Exception) {
            false
        }
    }

    /** Abandon AudioFocus khi hoàn thành phát âm thanh / nói. */
    fun abandonAudioFocus() {
        val am = audioManager ?: return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioFocusRequest?.let { focusRequest ->
                    am.abandonAudioFocusRequest(focusRequest)
                }
                audioFocusRequest = null
            } else {
                @Suppress("DEPRECATION")
                focusChangeListener?.let { am.abandonAudioFocus(it) }
            }
            isFocusGranted = false
        } catch (_: Exception) { }
    }

    /** Phát âm thanh đếm ngược (3, 2, 1, 0/GO!). */
    fun playCountdownTick(seconds: Int, context: Context? = null) {
        try {
            requestAudioFocus()
            when (seconds) {
                3, 2, 1 -> {
                    playLowLatencyBeep(highPitch = false)
                    context?.let { vibrate(it, 80) }
                    speak("$seconds")
                }
                0 -> {
                    playLowLatencyBeep(highPitch = true)
                    context?.let { vibrate(it, 200) }
                    speak("Bắt đầu!")
                }
            }
        } catch (_: Exception) { }
    }

    /** Phát beep đếm ngược độ trễ thấp theo số giây. */
    fun playCountdownBeep(seconds: Int) {
        try {
            requestAudioFocus()
            if (seconds in 1..3) {
                playLowLatencyBeep(highPitch = false)
            } else if (seconds == 0) {
                playLowLatencyBeep(highPitch = true)
            }
        } catch (_: Exception) { }
    }

    /** Phát tone beep độ trễ thấp. */
    private fun playLowLatencyBeep(highPitch: Boolean = false) {
        try {
            requestAudioFocus()
            val toneType = if (highPitch) ToneGenerator.TONE_PROP_ACK else ToneGenerator.TONE_PROP_BEEP
            val durationMs = if (highPitch) 250 else 120
            toneGenerator?.startTone(toneType, durationMs)
                ?: audioManager?.playSoundEffect(
                    if (highPitch) AudioManager.FX_FOCUS_NAVIGATION_UP else AudioManager.FX_KEY_CLICK
                )
        } catch (_: Exception) { }
    }

    /** Thông báo chuyển phase (Khởi động, Tập chính, Nghỉ ngơi, Hoàn thành). */
    fun playPhaseTransition(text: String) {
        try {
            requestAudioFocus()
            playLowLatencyBeep(highPitch = false)
            speak(text)
        } catch (_: Exception) { }
    }

    /** Đọc câu động lực khi tập luyện hoặc nghỉ giữa hiệp. */
    fun speakMotivationalPrompt(prompt: String) {
        speak(prompt)
    }

    /** Phát âm thanh beep (dùng system sound / low-latency tone). */
    fun playBeep() {
        try {
            requestAudioFocus()
            playLowLatencyBeep(highPitch = false)
        } catch (_: Exception) { }
    }

    /** Phát âm thanh thành công / hoàn thành bài tập. */
    fun playSuccess() {
        playCompletionFanfare()
    }

    /** Phát âm thanh fanfare ăn mừng hoàn thành buổi tập / bài tập (low-latency sequence). */
    fun playCompletionFanfare() {
        try {
            requestAudioFocus()
            val thread = Thread {
                try {
                    val tones = intArrayOf(
                        ToneGenerator.TONE_PROP_BEEP,
                        ToneGenerator.TONE_PROP_BEEP2,
                        ToneGenerator.TONE_PROP_ACK,
                        ToneGenerator.TONE_SUP_CONFIRM
                    )
                    for (t in tones) {
                        if (toneGenerator == null) return@Thread
                        toneGenerator?.startTone(t, 150)
                        Thread.sleep(120)
                    }
                } catch (_: Exception) {
                    audioManager?.playSoundEffect(AudioManager.FX_FOCUS_NAVIGATION_UP)
                } finally {
                    if (tts?.isSpeaking != true) {
                        abandonAudioFocus()
                    }
                }
            }
            thread.start()
        } catch (_: Exception) {
            audioManager?.playSoundEffect(AudioManager.FX_FOCUS_NAVIGATION_UP)
        }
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

    /** Đọc văn bản bằng TTS. */
    fun speak(text: String, queueMode: Int = TextToSpeech.QUEUE_ADD) {
        try {
            if (speechEnabled && initialized && tts != null) {
                requestAudioFocus()
                val utteranceId = "tts_${System.currentTimeMillis()}"
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    val result = tts?.speak(text, queueMode, null, utteranceId)
                    if (result == TextToSpeech.ERROR) {
                        abandonAudioFocus()
                    }
                } else {
                    val params = android.os.Bundle().apply {
                        putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, utteranceId)
                    }
                    val result = tts?.speak(text, queueMode, params, utteranceId)
                    if (result == TextToSpeech.ERROR) {
                        abandonAudioFocus()
                    }
                }
            }
        } catch (_: Exception) {
            abandonAudioFocus()
        }
    }

    /** Dừng âm thanh và giọng nói hiện tại. */
    fun stop() {
        try {
            tts?.stop()
        } catch (_: Exception) { }
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) { }
        abandonAudioFocus()
    }

    /** Giải phóng tài nguyên toàn bộ. */
    fun release() {
        stop()
        try {
            tts?.shutdown()
        } catch (_: Exception) { }
        tts = null

        try {
            soundPool?.release()
        } catch (_: Exception) { }
        soundPool = null

        try {
            mediaPlayer?.release()
        } catch (_: Exception) { }
        mediaPlayer = null

        try {
            toneGenerator?.release()
        } catch (_: Exception) { }
        toneGenerator = null

        abandonAudioFocus()
        audioManager = null
        initialized = false
        speechEnabled = false
        focusChangeListener = null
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
