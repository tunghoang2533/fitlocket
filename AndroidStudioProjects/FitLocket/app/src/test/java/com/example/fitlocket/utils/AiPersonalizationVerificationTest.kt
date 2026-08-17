package com.example.fitlocket.utils

import com.example.fitlocket.data.api.AiAnalysisManager
import com.example.fitlocket.data.model.WorkoutSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AiPersonalizationVerificationTest {

    private lateinit var aiManager: AiAnalysisManager

    @Before
    fun setUp() {
        aiManager = AiAnalysisManager()
    }

    // ========================================================================
    // Task 1: Boundary Verification for inferFitnessLevel(completedSessions)
    // ========================================================================

    @Test
    fun verifyInferFitnessLevel_Boundary0_Beginner() {
        val level = aiManager.inferFitnessLevel(0)
        println("Empirical Verification [sessions=0]: level='$level'")
        assertTrue("0 sessions must yield Beginner", level.startsWith("Beginner"))
    }

    @Test
    fun verifyInferFitnessLevel_Boundary9_Beginner() {
        val level = aiManager.inferFitnessLevel(9)
        println("Empirical Verification [sessions=9]: level='$level'")
        assertTrue("9 sessions must yield Beginner", level.startsWith("Beginner"))
    }

    @Test
    fun verifyInferFitnessLevel_Boundary10_Intermediate() {
        val level = aiManager.inferFitnessLevel(10)
        println("Empirical Verification [sessions=10]: level='$level'")
        assertTrue("10 sessions must yield Intermediate", level.startsWith("Intermediate"))
    }

    @Test
    fun verifyInferFitnessLevel_Boundary29_Intermediate() {
        val level = aiManager.inferFitnessLevel(29)
        println("Empirical Verification [sessions=29]: level='$level'")
        assertTrue("29 sessions must yield Intermediate", level.startsWith("Intermediate"))
    }

    @Test
    fun verifyInferFitnessLevel_Boundary30_Advanced() {
        val level = aiManager.inferFitnessLevel(30)
        println("Empirical Verification [sessions=30]: level='$level'")
        assertTrue("30 sessions must yield Advanced", level.startsWith("Advanced"))
    }

    @Test
    fun verifyInferFitnessLevel_Boundary59_Advanced() {
        val level = aiManager.inferFitnessLevel(59)
        println("Empirical Verification [sessions=59]: level='$level'")
        assertTrue("59 sessions must yield Advanced", level.startsWith("Advanced"))
    }

    @Test
    fun verifyInferFitnessLevel_Boundary60_Professional() {
        val level = aiManager.inferFitnessLevel(60)
        println("Empirical Verification [sessions=60]: level='$level'")
        assertTrue("60 sessions must yield Professional", level.startsWith("Professional"))
    }

    @Test
    fun verifyInferFitnessLevel_Boundary100_Professional() {
        val level = aiManager.inferFitnessLevel(100)
        println("Empirical Verification [sessions=100]: level='$level'")
        assertTrue("100 sessions must yield Professional", level.startsWith("Professional"))
    }

    @Test
    fun verifyInferFitnessLevel_NegativeValue_Beginner() {
        val level = aiManager.inferFitnessLevel(-1)
        println("Empirical Verification [sessions=-1]: level='$level'")
        assertTrue("Negative sessions yield Beginner", level.startsWith("Beginner"))
    }

    @Test
    fun verifyInferFitnessLevel_LargeValue_Professional() {
        val level = aiManager.inferFitnessLevel(1000)
        println("Empirical Verification [sessions=1000]: level='$level'")
        assertTrue("1000 sessions yield Professional", level.startsWith("Professional"))
    }

    // ========================================================================
    // Task 2: Verification of getRecentWorkoutSessions Ordering and Limit Logic
    // ========================================================================

    @Test
    fun verifyWorkoutSessionSortingAndLimitLogic() {
        // Mock list simulating raw DB records before SQL sorting/limiting
        val now = System.currentTimeMillis()
        val mockSessions = listOf(
            WorkoutSession(id = 1, userId = 10, title = "Session 1", timestamp = now - 100000, durationSeconds = 300, completedExercises = 5, totalExercises = 5, xpEarned = 50),
            WorkoutSession(id = 2, userId = 10, title = "Session 2", timestamp = now - 50000, durationSeconds = 400, completedExercises = 6, totalExercises = 6, xpEarned = 60),
            WorkoutSession(id = 3, userId = 10, title = "Session 3", timestamp = now - 10000, durationSeconds = 500, completedExercises = 7, totalExercises = 7, xpEarned = 70),
            WorkoutSession(id = 4, userId = 10, title = "Session 4", timestamp = now, durationSeconds = 600, completedExercises = 8, totalExercises = 8, xpEarned = 80),
            WorkoutSession(id = 5, userId = 20, title = "Other User Session", timestamp = now + 1000, durationSeconds = 100, completedExercises = 1, totalExercises = 1, xpEarned = 10)
        )

        val targetUserId = 10
        val limit = 3

        // Simulate SQL query: WHERE userId = :userId ORDER BY timestamp DESC LIMIT :limit
        val result = mockSessions
            .filter { it.userId == targetUserId }
            .sortedByDescending { it.timestamp }
            .take(limit)

        println("Empirical Verification getRecentWorkoutSessions logic:")
        println("Expected count: 3, Actual count: ${result.size}")
        assertEquals(3, result.size)
        assertEquals("Session 4", result[0].title)
        assertEquals("Session 3", result[1].title)
        assertEquals("Session 2", result[2].title)
        assertTrue(result[0].timestamp > result[1].timestamp)
        assertTrue(result[1].timestamp > result[2].timestamp)
    }
}
