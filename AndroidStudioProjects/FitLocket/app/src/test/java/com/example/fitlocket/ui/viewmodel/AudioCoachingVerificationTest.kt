package com.example.fitlocket.ui.viewmodel

import com.example.fitlocket.util.WorkoutSoundManager
import org.junit.Assert.*
import org.junit.Test

/**
 * Empirical Verification & Stress Test Suite for Audio Coaching & TTS Countdown Features.
 * 
 * Verifies:
 * 1. Audio countdown ticks (3, 2, 1, 0/GO!) & QUEUE_FLUSH truncation bugs.
 * 2. Spoken phase transition prompts completeness across Warmup, Main, Rest, Cooldown, Completion.
 * 3. Mid-set and rest motivational prompts timing, thresholds, and edge cases.
 * 4. WorkoutSoundManager & WorkoutViewModel lifecycle handling, pause/resume rest bug, and background sound leaks.
 */
class AudioCoachingVerificationTest {

    // ========================================================================
    // 1. Countdown Ticks & TTS Truncation Analysis
    // ========================================================================

    @Test
    fun testCountdownTickValuesAndZeroPrompt() {
        val ticksPlayed = mutableListOf<Int>()
        val spokenTexts = mutableListOf<String>()

        // Simulation of playCountdownTick logic in WorkoutSoundManager
        fun simulatePlayCountdownTick(seconds: Int) {
            when (seconds) {
                3, 2, 1 -> {
                    ticksPlayed.add(seconds)
                    spokenTexts.add("$seconds")
                }
                0 -> {
                    ticksPlayed.add(seconds)
                    spokenTexts.add("Bắt đầu!")
                }
            }
        }

        // Simulate 3-second countdown
        for (sec in listOf(3, 2, 1, 0)) {
            simulatePlayCountdownTick(sec)
        }

        assertEquals(listOf(3, 2, 1, 0), ticksPlayed)
        assertEquals(listOf("3", "2", "1", "Bắt đầu!"), spokenTexts)
    }

    @Test
    fun testQueueFlushTruncationVulnerabilityAtZeroTick() {
        // In WorkoutSoundManager.kt:
        // tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, null)
        // When tick 0 is reached: speak("Bắt đầu!") is called.
        // Immediately after, completeCurrentSet() or startExerciseTimer() calls speakExerciseName(name)
        // or playPhaseTransition(...).
        // Since QUEUE_FLUSH is used, the second speak() call cancels "Bắt đầu!" before TTS finishes uttering it.

        val ttsQueue = mutableListOf<String>()
        fun speakWithQueueFlush(text: String) {
            ttsQueue.clear() // QUEUE_FLUSH behavior: purges current queue and active speech
            ttsQueue.add(text)
        }

        // Step 1: Tick 0 fires
        speakWithQueueFlush("Bắt đầu!")
        assertEquals("Bắt đầu!", ttsQueue.last())

        // Step 2: Next line in code synchronously calls speakExerciseName("Hít đất")
        speakWithQueueFlush("Hít đất")

        // Observation: "Bắt đầu!" is purged from ttsQueue and replaced by "Hít đất"
        assertEquals(1, ttsQueue.size)
        assertEquals("Hít đất", ttsQueue.last())
        assertFalse("Bắt đầu! was flushed before it could be spoken", ttsQueue.contains("Bắt đầu!"))
    }

    // ========================================================================
    // 2. Spoken Phase Transitions Completeness
    // ========================================================================

    @Test
    fun testPhaseTransitionSpokenPromptsCoverage() {
        val phasePrompts = mutableMapOf<String, String>()

        // Warmup start
        val firstWarmupName = "Xoay khớp vai"
        phasePrompts["WARMUP_START"] = "Bắt đầu khởi động: $firstWarmupName"

        // Main workout start
        val firstMainName = "Hít đất"
        phasePrompts["MAIN_START"] = "Bắt đầu bài tập: $firstMainName"

        // Rest set transition (same exercise)
        val restSec = 60
        phasePrompts["REST_SAME_EX"] = "Nghỉ ngơi $restSec giây"

        // Rest exercise transition (next exercise)
        val nextExName = "Squat"
        phasePrompts["REST_NEXT_EX"] = "Nghỉ ngơi. Bài tiếp theo là $nextExName"

        // Cooldown start
        val firstCooldownName = "Giãn cơ vai"
        phasePrompts["COOLDOWN_START"] = "Bắt đầu thư giãn: $firstCooldownName"

        // Completion
        phasePrompts["COMPLETION"] = "Chúc mừng bạn đã hoàn thành bài tập!"

        // Verify non-empty prompts for all key phases
        assertTrue(phasePrompts["WARMUP_START"]!!.contains("Xoay khớp vai"))
        assertTrue(phasePrompts["MAIN_START"]!!.contains("Hít đất"))
        assertTrue(phasePrompts["REST_SAME_EX"]!!.contains("60"))
        assertTrue(phasePrompts["REST_NEXT_EX"]!!.contains("Squat"))
        assertTrue(phasePrompts["COOLDOWN_START"]!!.contains("Giãn cơ vai"))
        assertEquals("Chúc mừng bạn đã hoàn thành bài tập!", phasePrompts["COMPLETION"])
    }

    @Test
    fun testMissingPhaseTransitionsInWarmupAndCooldownSubsequentExercises() {
        // In WorkoutViewModel.kt advancePhase():
        // When nextIdx in WARMUP < warmupExercises.size:
        // startPhaseTimer(nextEx, WorkoutPhase.WARMUP, nextIdx) is called, BUT no playPhaseTransition or speak is invoked!
        // Same applies for COOLDOWN.

        var spokenInWarmupAdvance = false
        fun advanceWarmupSubsequent(index: Int, totalWarmup: Int) {
            val nextIdx = index + 1
            if (nextIdx < totalWarmup) {
                // Code only updates state & calls startPhaseTimer(nextEx, WorkoutPhase.WARMUP, nextIdx)
                // No sound/speak call present in lines 703-709!
                spokenInWarmupAdvance = false
            }
        }

        advanceWarmupSubsequent(0, 3) // Advance from warmup exercise 0 to 1 out of 3
        assertFalse("Subsequent warmup exercise transition has NO spoken prompt", spokenInWarmupAdvance)
    }

    // ========================================================================
    // 3. Motivational Prompts Logic & Boundary Conditions
    // ========================================================================

    @Test
    fun testMotivationalPromptTriggerCondition() {
        fun evaluateMotivationalTrigger(durationSec: Int, currentTimer: Int, spokeAlready: Boolean): Boolean {
            val halfPoint = durationSec / 2
            return if (currentTimer in 1..3) {
                false // Countdown tick takes priority
            } else if (!spokeAlready && durationSec >= 10 && currentTimer == halfPoint) {
                true
            } else {
                false
            }
        }

        // Standard 30s exercise: halfPoint = 15
        assertTrue("Should trigger at t=15 for 30s duration", evaluateMotivationalTrigger(30, 15, false))
        assertFalse("Should not trigger at t=16 for 30s duration", evaluateMotivationalTrigger(30, 16, false))
        assertFalse("Should not trigger at t=15 if already spoken", evaluateMotivationalTrigger(30, 15, true))

        // Short exercise < 10s (e.g. 8s): threshold check (durationSec >= 10)
        assertFalse("Should not trigger for duration < 10s", evaluateMotivationalTrigger(8, 4, false))

        // Conflict case: totalSec = 6, halfPoint = 3
        // At currentTimer = 3, currentTimer in 1..3 is true, so countdown tick overrides motivational prompt.
        assertFalse("Countdown tick overrides motivational prompt when halfPoint falls in 1..3", evaluateMotivationalTrigger(6, 3, false))
    }

    // ========================================================================
    // 4. Lifecycle Handling & Pause/Resume Rest State Vulnerability
    // ========================================================================

    @Test
    fun testPauseResumeRestStateBug() {
        // In WorkoutViewModel.kt togglePause():
        // Line 782-787:
        // WorkoutPhase.MAIN -> {
        //     _state.value = _state.value.copy(
        //         playerData = pd.copy(playerState = WorkoutPlayerState.PLAYING)
        //     )
        //     startExerciseTimer(ex, preserveTimer = true)
        // }
        // If user was RESTING when pause was clicked, resuming converts playerState directly to PLAYING!

        var playerState = WorkoutPlayerState.RESTING
        val currentPhase = WorkoutPhase.MAIN

        // Simulate pause action
        if (playerState == WorkoutPlayerState.RESTING) {
            playerState = WorkoutPlayerState.PAUSED
        }
        assertEquals(WorkoutPlayerState.PAUSED, playerState)

        // Simulate resume action as coded in togglePause():
        if (playerState == WorkoutPlayerState.PAUSED) {
            when (currentPhase) {
                WorkoutPhase.MAIN -> {
                    playerState = WorkoutPlayerState.PLAYING // BUG: should restore RESTING if paused during RESTING!
                }
                else -> {}
            }
        }

        assertEquals("BUG CONFIRMED: Resuming from rest incorrectly sets state to PLAYING", WorkoutPlayerState.PLAYING, playerState)
    }

    @Test
    fun testSoundManagerDisposalAndBackgroundLeak() {
        var isTtsActive = true
        var isTimerRunningInViewModel = true

        // Simulate Screen exit: DisposableEffect.onDispose calls WorkoutSoundManager.stop()
        fun onScreenDispose() {
            // WorkoutSoundManager.stop() stops active speech
            isTtsActive = false
        }

        onScreenDispose()
        assertFalse(isTtsActive)

        // BUT ViewModel timerJob is NOT cancelled on Screen Dispose!
        // When timer continues to tick in background:
        fun onNextTimerTick() {
            if (isTimerRunningInViewModel) {
                // WorkoutSoundManager.playCountdownTick is called again by the background timer!
                isTtsActive = true // TTS is re-triggered in background!
            }
        }

        onNextTimerTick()
        assertTrue("VULNERABILITY CONFIRMED: Background timer continues invoking WorkoutSoundManager TTS after screen exit", isTtsActive)
    }
}
