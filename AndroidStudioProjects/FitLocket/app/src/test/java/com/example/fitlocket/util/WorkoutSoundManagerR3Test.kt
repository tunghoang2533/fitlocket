package com.example.fitlocket.util

import org.junit.Assert.*
import org.junit.Test

class WorkoutSoundManagerR3Test {

    @Test
    fun testSoundManagerR3MethodsExistAndDoNotThrowWhenUninitialized() {
        try {
            WorkoutSoundManager.playCountdownBeep(3)
            WorkoutSoundManager.playCountdownBeep(0)
            WorkoutSoundManager.playCompletionFanfare()
            WorkoutSoundManager.abandonAudioFocus()
            WorkoutSoundManager.release()
            assertTrue(true)
        } catch (e: Exception) {
            fail("WorkoutSoundManager R3 methods threw an unhandled exception: ${e.message}")
        }
    }

    @Test
    fun testCompletionFanfareConcurrentRelease() {
        try {
            WorkoutSoundManager.playCompletionFanfare()
            // Immediately release toneGenerator while fanfare thread is running
            WorkoutSoundManager.release()
            Thread.sleep(500) // allow fanfare thread to run through loop
            assertTrue(true)
        } catch (e: Exception) {
            fail("Concurrent release during completion fanfare threw exception: ${e.message}")
        }
    }
}
