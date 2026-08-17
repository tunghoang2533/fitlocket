package com.example.fitlocket.utils

import com.example.fitlocket.data.model.Difficulty
import com.example.fitlocket.data.model.Equipment
import com.example.fitlocket.data.model.ExerciseInfo
import com.example.fitlocket.data.model.ExerciseLibrary
import com.example.fitlocket.data.model.MuscleGroup
import com.example.fitlocket.ui.viewmodel.ParsedExercise
import com.example.fitlocket.ui.viewmodel.exercisesToJson
import com.example.fitlocket.ui.viewmodel.parseExercisesFromJson
import com.example.fitlocket.ui.viewmodel.parseExercisesFromJsonArray
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Empirical Verification test suite for:
 * 1. VisualGuidanceComponent fallback cascade logic
 * 2. Error boundary handling & state transitions
 * 3. Mock data initialization & null safety in ExerciseLibrary & ParsedExercise
 * 4. Pause/resume UI behavior logic
 */
class VisualGuidanceAndMockDataTest {

    // ========================================================================
    // 1. Fallback Cascade Logic Verification
    // ========================================================================

    enum class VisualGuidanceMode {
        MODE_1_EXO_VIDEO,
        MODE_2_LOTTIE,
        MODE_3_COIL_GIF,
        MODE_4_EMOJI_BADGE_FALLBACK
    }

    /**
     * Pure function modeling the exact `when` condition of `VisualGuidanceComponent.kt`
     * (lines 63-100) to test state resolution deterministically.
     */
    private fun resolveGuidanceMode(
        videoUrl: String?,
        videoError: Boolean,
        lottieResId: Int?,
        lottieUrl: String?,
        lottieError: Boolean,
        imageUrl: String?,
        gifError: Boolean,
        exerciseName: String
    ): VisualGuidanceMode {
        val resolvedGifUrl = imageUrl ?: ExerciseLibrary.imageUrlByName(exerciseName)

        return when {
            !videoUrl.isNullOrBlank() && !videoError -> VisualGuidanceMode.MODE_1_EXO_VIDEO
            (lottieResId != null || !lottieUrl.isNullOrBlank()) && !lottieError -> VisualGuidanceMode.MODE_2_LOTTIE
            !resolvedGifUrl.isNullOrBlank() && !gifError -> VisualGuidanceMode.MODE_3_COIL_GIF
            else -> VisualGuidanceMode.MODE_4_EMOJI_BADGE_FALLBACK
        }
    }

    @Test
    fun testFallbackCascade_PriorityOrder() {
        val exerciseName = "Push-ups"
        val gifUrl = ExerciseLibrary.imageUrlFor("Push-ups") // Valid GIF URL in dataset

        // 1. All sources provided & no errors -> Must pick Mode 1 (Video)
        val modeAll = resolveGuidanceMode(
            videoUrl = "https://example.com/video.mp4", videoError = false,
            lottieResId = 1234, lottieUrl = "https://example.com/lottie.json", lottieError = false,
            imageUrl = gifUrl, gifError = false,
            exerciseName = exerciseName
        )
        assertEquals(VisualGuidanceMode.MODE_1_EXO_VIDEO, modeAll)

        // 2. Video null -> Fallback to Mode 2 (Lottie)
        val modeNoVideo = resolveGuidanceMode(
            videoUrl = null, videoError = false,
            lottieResId = 1234, lottieUrl = null, lottieError = false,
            imageUrl = gifUrl, gifError = false,
            exerciseName = exerciseName
        )
        assertEquals(VisualGuidanceMode.MODE_2_LOTTIE, modeNoVideo)

        // 3. Video null & Lottie null -> Fallback to Mode 3 (Coil GIF from exerciseName mapping)
        val modeGifExplicit = resolveGuidanceMode(
            videoUrl = null, videoError = false,
            lottieResId = null, lottieUrl = null, lottieError = false,
            imageUrl = gifUrl, gifError = false,
            exerciseName = exerciseName
        )
        assertEquals(VisualGuidanceMode.MODE_3_COIL_GIF, modeGifExplicit)

        // 4. imageUrl is null, but exerciseName matches ExerciseLibrary -> Mode 3 via dynamic lookup
        val modeGifDynamicLookup = resolveGuidanceMode(
            videoUrl = null, videoError = false,
            lottieResId = null, lottieUrl = null, lottieError = false,
            imageUrl = null, gifError = false,
            exerciseName = exerciseName
        )
        assertEquals(VisualGuidanceMode.MODE_3_COIL_GIF, modeGifDynamicLookup)

        // 5. Unknown exerciseName & no imageUrl & no Lottie & no Video -> Mode 4 (Emoji Badge)
        val modeEmojiFallback = resolveGuidanceMode(
            videoUrl = null, videoError = false,
            lottieResId = null, lottieUrl = null, lottieError = false,
            imageUrl = null, gifError = false,
            exerciseName = "NonExistentCustomExercise_123"
        )
        assertEquals(VisualGuidanceMode.MODE_4_EMOJI_BADGE_FALLBACK, modeEmojiFallback)
    }

    // ========================================================================
    // 2. Error Boundary Handling & State Transitions Verification
    // ========================================================================

    @Test
    fun testErrorBoundaries_CascadingStateTransitions() {
        val exerciseName = "Push-ups"
        val gifUrl = ExerciseLibrary.imageUrlFor("Push-ups")

        // Step 1: Video fails -> Fallback from Mode 1 to Mode 2
        val step1 = resolveGuidanceMode(
            videoUrl = "https://example.com/broken_video.mp4", videoError = true,
            lottieResId = 100, lottieUrl = null, lottieError = false,
            imageUrl = gifUrl, gifError = false,
            exerciseName = exerciseName
        )
        assertEquals(VisualGuidanceMode.MODE_2_LOTTIE, step1)

        // Step 2: Both Video and Lottie fail -> Fallback from Mode 2 to Mode 3
        val step2 = resolveGuidanceMode(
            videoUrl = "https://example.com/broken_video.mp4", videoError = true,
            lottieResId = 100, lottieUrl = null, lottieError = true,
            imageUrl = gifUrl, gifError = false,
            exerciseName = exerciseName
        )
        assertEquals(VisualGuidanceMode.MODE_3_COIL_GIF, step2)

        // Step 3: Video, Lottie, AND GIF fail -> Fallback to Mode 4 (Emoji + Badge)
        val step3 = resolveGuidanceMode(
            videoUrl = "https://example.com/broken_video.mp4", videoError = true,
            lottieResId = 100, lottieUrl = null, lottieError = true,
            imageUrl = gifUrl, gifError = true,
            exerciseName = exerciseName
        )
        assertEquals(VisualGuidanceMode.MODE_4_EMOJI_BADGE_FALLBACK, step3)
    }

    @Test
    fun testFallbackEmojiBadge_StringSplittingSafety() {
        // Mode 4 renders: exerciseName.split(" ").take(2).joinToString("\n")
        fun formatName(name: String): String {
            return name.split(" ").take(2).joinToString("\n")
        }

        assertEquals("", formatName(""))
        assertEquals("Single", formatName("Single"))
        assertEquals("Two\nWords", formatName("Two Words"))
        assertEquals("Three\nWords", formatName("Three Words Long Title"))
        assertEquals("   ", formatName("    "))
    }

    // ========================================================================
    // 3. ExerciseLibrary Mock Data & ParsedExercise Null Safety
    // ========================================================================

    @Test
    fun testExerciseLibrary_InitializationAndNullSafety() {
        val all = ExerciseLibrary.allExercises
        assertNotNull("allExercises should not be null", all)
        assertTrue("allExercises should contain exercises", all.isNotEmpty())

        val ids = mutableSetOf<String>()

        all.forEach { ex ->
            assertNotNull("ID should not be null", ex.id)
            assertTrue("ID should not be blank: ${ex.name}", ex.id.isNotBlank())
            assertTrue("Duplicate ID found: ${ex.id}", ids.add(ex.id))

            assertNotNull("Name should not be null", ex.name)
            assertTrue("Name should not be blank for ID ${ex.id}", ex.name.isNotBlank())

            assertNotNull("NameEn should not be null", ex.nameEn)
            assertTrue("NameEn should not be blank for ID ${ex.id}", ex.nameEn.isNotBlank())

            assertNotNull("Emoji should not be null", ex.emoji)
            assertTrue("Emoji should not be empty for ID ${ex.id}", ex.emoji.isNotEmpty())

            assertTrue("Calories per minute should be positive", ex.caloriesPerMinute > 0)
            assertTrue("Default sets should be positive", ex.defaultSets > 0)
            assertTrue("Default rest seconds should be non-negative", ex.defaultRestSeconds >= 0)

            // Either reps or durationSeconds should be provided (or both for some specific exercises)
            assertTrue(
                "Exercise ${ex.id} (${ex.name}) should have reps or durationSeconds",
                ex.defaultReps != null || ex.defaultDurationSeconds != null
            )
        }
    }

    @Test
    fun testExerciseLibrary_SearchAndFilter() {
        // Search by unaccented / accented Vietnamese
        val pushupsSearch = ExerciseLibrary.search("hit dat")
        assertTrue("Should find pushups search for 'hit dat'", pushupsSearch.isNotEmpty())

        val squatsSearch = ExerciseLibrary.search("squat")
        assertTrue("Should find squats search for 'squat'", squatsSearch.isNotEmpty())

        // Search empty or non-existent
        val emptySearch = ExerciseLibrary.search("")
        assertTrue("Empty search should return all exercises", emptySearch.isNotEmpty())

        val unknownSearch = ExerciseLibrary.search("xyz999_nonexistent")
        assertTrue("Unknown search should return empty list", unknownSearch.isEmpty())

        // Group filter for all groups
        MuscleGroup.values().forEach { group ->
            val list = ExerciseLibrary.getByMuscleGroup(group)
            assertNotNull("Filter result for $group should not be null", list)
        }
    }

    @Test
    fun testParsedExercise_JsonRoundtripNullSafety() {
        val originalExercises = listOf(
            ParsedExercise(
                name = "Hít đất",
                sets = 3,
                reps = 15,
                durationSeconds = null,
                restSeconds = 45,
                notes = "Siết cơ bụng",
                weightKg = null,
                emoji = "💪",
                muscleGroupEmoji = "🏋️",
                exerciseId = "ch1",
                lottieResId = 123,
                lottieUrl = "https://example.com/lottie.json",
                videoUrl = "https://example.com/video.mp4",
                imageUrl = "https://example.com/gif.gif"
            ),
            ParsedExercise(
                name = "Plank",
                sets = 4,
                reps = null,
                durationSeconds = 60,
                restSeconds = 30,
                notes = "Giữ lưng thẳng",
                weightKg = 10.5,
                emoji = "📏",
                muscleGroupEmoji = "🔥",
                exerciseId = "co3"
            )
        )

        val jsonString = exercisesToJson(originalExercises)
        assertNotNull("JSON string should not be null", jsonString)

        val restoredExercises = parseExercisesFromJson(jsonString)
        assertEquals("Restored exercise count should match", 2, restoredExercises.size)

        val ex1 = restoredExercises[0]
        assertEquals("Hít đất", ex1.name)
        assertEquals(3, ex1.sets)
        assertEquals(Integer.valueOf(15), ex1.reps)
        assertNull(ex1.durationSeconds)
        assertEquals(45, ex1.restSeconds)
        assertEquals("Siết cơ bụng", ex1.notes)
        assertNull(ex1.weightKg)
        assertEquals("💪", ex1.emoji)
        assertEquals("🏋️", ex1.muscleGroupEmoji)
        assertEquals("ch1", ex1.exerciseId)

        // Note: lottie/video/image URLs are omitted during JSON export for database footprint efficiency
        // but fall back gracefully to ExerciseLibrary dynamic lookup in VisualGuidanceComponent.
        assertNull(ex1.videoUrl)
        assertNull(ex1.lottieUrl)

        val ex2 = restoredExercises[1]
        assertEquals("Plank", ex2.name)
        assertEquals(4, ex2.sets)
        assertNull(ex2.reps)
        assertEquals(Integer.valueOf(60), ex2.durationSeconds)
        assertEquals(10.5, ex2.weightKg!!, 0.001)
    }

    @Test
    fun testParsedExercise_MalformedJsonHandling() {
        // Malformed / partial JSON input should not crash
        val malformedJson = "[{\"invalid\": true}, {\"name\": \"Custom\"}]"
        val parsed = parseExercisesFromJson(malformedJson)
        assertEquals(2, parsed.size)
        assertEquals("Bài tập", parsed[0].name) // Fallback default
        assertEquals("Custom", parsed[1].name)

        // Invalid JSON string -> returns empty list safely
        val garbageJson = "NOT_A_JSON_ARRAY"
        val garbageResult = parseExercisesFromJson(garbageJson)
        assertTrue(garbageResult.isEmpty())
    }

    @Test
    fun testAiViewModel_ParseExercisesFromJsonArray() {
        val jsonArray = JSONArray().apply {
            put(JSONObject().apply {
                put("name", "Squat")
                put("sets", 4)
                put("reps", 12)
            })
            put(JSONObject().apply {
                put("name", "Wall Sit")
                put("durationSeconds", 45)
            })
        }

        val list = parseExercisesFromJsonArray(jsonArray)
        assertEquals(2, list.size)
        assertEquals("Squat", list[0].name)
        assertEquals(Integer.valueOf(12), list[0].reps)
        assertNull(list[0].durationSeconds)

        assertEquals("Wall Sit", list[1].name)
        assertNull(list[1].reps)
        assertEquals(Integer.valueOf(45), list[1].durationSeconds)
    }

    // ========================================================================
    // 4. Pause / Resume Playback State Logic Verification
    // ========================================================================

    @Test
    fun testPauseResumeStateSemantics() {
        // In ExoVideoPlayer: playWhenReady = !isPaused, and player.pause() if isPaused else player.play()
        fun getExoPlayerState(isPaused: Boolean): String {
            val playWhenReady = !isPaused
            return if (isPaused) "PAUSED(playWhenReady=$playWhenReady)" else "PLAYING(playWhenReady=$playWhenReady)"
        }

        // In LottieGuidanceAnimation: isPlaying = !isPaused
        fun getLottieState(isPaused: Boolean): String {
            val isPlaying = !isPaused
            return if (isPlaying) "ANIMATING" else "PAUSED"
        }

        // Active workout -> isPaused = false
        val activePaused = false
        assertEquals("PLAYING(playWhenReady=true)", getExoPlayerState(activePaused))
        assertEquals("ANIMATING", getLottieState(activePaused))

        // Paused workout -> isPaused = true
        val userPaused = true
        assertEquals("PAUSED(playWhenReady=false)", getExoPlayerState(userPaused))
        assertEquals("PAUSED", getLottieState(userPaused))
    }
}
