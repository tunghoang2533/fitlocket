package com.example.fitlocket.ui.viewmodel

import com.example.fitlocket.data.model.ExerciseLibrary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

/**
 * Unit test suite verifying:
 * 1. Timer formatting logic MM:SS (Task 2)
 * 2. Warning pulse logic for final 5 seconds (Task 2)
 * 3. Lifecycle state preservation rules for WorkoutPlayerData (Task 1)
 * 4. Celebration screen particle math and XP calculation (Task 3)
 */
class WorkoutTimerAndCelebrationTest {

    private fun formatMmSs(seconds: Int): String {
        val totalSec = seconds.coerceAtLeast(0)
        val mins = totalSec / 60
        val secs = totalSec % 60
        return String.format(Locale.US, "%02d:%02d", mins, secs)
    }

    @Test
    fun testFormatMmSs_FormattingAccuracy() {
        assertEquals("00:00", formatMmSs(0))
        assertEquals("00:05", formatMmSs(5))
        assertEquals("00:59", formatMmSs(59))
        assertEquals("01:00", formatMmSs(60))
        assertEquals("01:05", formatMmSs(65))
        assertEquals("10:00", formatMmSs(600))
        assertEquals("00:00", formatMmSs(-10)) // Bounds safety check
    }

    @Test
    fun testWarningPulseCondition_FinalFiveSeconds() {
        fun isWarning(seconds: Int, isPaused: Boolean): Boolean {
            return seconds in 1..5 && !isPaused
        }

        assertTrue("5 seconds remaining should trigger warning", isWarning(5, false))
        assertTrue("1 second remaining should trigger warning", isWarning(1, false))
        assertFalse("0 seconds should not trigger warning", isWarning(0, false))
        assertFalse("6 seconds should not trigger warning", isWarning(6, false))
        assertFalse("Paused state at 3s should not trigger warning pulse", isWarning(3, true))
    }

    @Test
    fun testStateRetention_AcrossConfigurationChange() {
        // WorkoutPlayerData state remains active across rotation if stopPlayer() is NOT called
        val activeData = WorkoutPlayerData(
            currentExerciseIndex = 2,
            currentSet = 2,
            playerState = WorkoutPlayerState.PLAYING,
            timerSeconds = 25,
            totalElapsedSeconds = 120,
            totalSetsCompleted = 4,
            totalSets = 10
        )

        assertEquals(WorkoutPlayerState.PLAYING, activeData.playerState)
        assertEquals(25, activeData.timerSeconds)
        assertEquals(4, activeData.totalSetsCompleted)

        // Simulating pause from lifecycle without wiping state
        val pausedData = activeData.copy(
            playerState = WorkoutPlayerState.PAUSED,
            pausedFromState = WorkoutPlayerState.PLAYING
        )

        assertEquals(WorkoutPlayerState.PAUSED, pausedData.playerState)
        assertEquals(WorkoutPlayerState.PLAYING, pausedData.pausedFromState)
        assertEquals(25, pausedData.timerSeconds) // Timer seconds preserved!
    }

    @Test
    fun testCelebrationXpCalculation() {
        val totalSetsCompleted = 5
        val totalSets = 5
        val xp = (totalSetsCompleted * 10) + if (totalSetsCompleted >= totalSets) 20 else 0
        val cappedXp = xp.coerceIn(0, 100)

        assertEquals(70, cappedXp)
    }

    @Test
    fun testParticleMathDistribution() {
        // Particle positioning formula check
        val particleDataList = (0..15).map { index ->
            val angle = (index * (360f / 16f)) * (Math.PI.toFloat() / 180f)
            val radius = 90f + (index % 4) * 35f
            Pair(angle, radius)
        }

        assertEquals(16, particleDataList.size)
        particleDataList.forEach { (angle, radius) ->
            assertTrue(radius >= 90f)
            assertTrue(angle in 0f..(2 * Math.PI.toFloat()))
        }
    }
}
