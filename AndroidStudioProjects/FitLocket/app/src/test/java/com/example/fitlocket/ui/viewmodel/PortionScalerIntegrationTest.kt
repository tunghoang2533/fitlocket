package com.example.fitlocket.ui.viewmodel

import android.app.Application
import com.example.fitlocket.data.dao.FitDao
import com.example.fitlocket.data.model.*
import com.example.fitlocket.data.repository.FitRepository
import com.example.fitlocket.utils.PortionScaler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Fake implementation of FitDao for in-memory testing of CalorieViewModel integration.
 */
class FakeCalorieFitDao(
    val usersList: MutableList<User> = mutableListOf(),
    val calorieEntriesList: MutableList<CalorieEntry> = mutableListOf(),
    val mealPresetsList: MutableList<MealPreset> = mutableListOf()
) : FitDao {
    override fun getAllUsers(): Flow<List<User>> = flowOf(usersList)
    override fun getUserById(userId: Int): Flow<User?> = flowOf(usersList.find { it.id == userId })
    override suspend fun updateUser(user: User) {}
    override fun getAllWeightMetrics(): Flow<List<WeightMetric>> = flowOf(emptyList())
    override fun getWeightMetricsByUserId(userId: Int): Flow<List<WeightMetric>> = flowOf(emptyList())
    override suspend fun insertWeightMetric(metric: WeightMetric) {}
    override suspend fun updateWeightMetric(metric: WeightMetric) {}
    override suspend fun deleteWeightMetric(metric: WeightMetric) {}
    override suspend fun getLastWeight(userId: Int): Double? = null
    override suspend fun insertUser(user: User) { usersList.add(user) }
    override suspend fun deleteUser(user: User) { usersList.removeAll { it.id == user.id } }
    override suspend fun updateLastWeight(userId: Int, weight: Double) {}
    override suspend fun updateUserHealthProfile(userId: Int, allergies: String?, medicalConditions: String?, dietaryPreferences: String?) {}
    override fun getAllPosts(): Flow<List<MediaPost>> = flowOf(emptyList())
    override fun getPostsByUserId(userId: Int): Flow<List<MediaPost>> = flowOf(emptyList())
    override suspend fun insertMediaPost(post: MediaPost) {}
    override suspend fun updateMediaPostCaption(postId: Int, newCaption: String) {}
    override fun getAllChatSessions(): Flow<List<ChatSession>> = flowOf(emptyList())
    override fun getChatSessionsByUserId(userId: Int): Flow<List<ChatSession>> = flowOf(emptyList())
    override suspend fun insertChatSession(session: ChatSession) {}
    override suspend fun deleteChatSession(session: ChatSession) {}
    override suspend fun deleteAllChatSessions() {}
    override fun getAllWorkoutSessions(): Flow<List<WorkoutSession>> = flowOf(emptyList())
    override fun getWorkoutSessionsByUserId(userId: Int): Flow<List<WorkoutSession>> = flowOf(emptyList())
    override suspend fun insertWorkoutSession(session: WorkoutSession) {}
    override suspend fun deleteWorkoutSession(session: WorkoutSession) {}
    override suspend fun addWorkoutXp(userId: Int, xp: Int) {}
    override suspend fun getWorkoutCountSince(userId: Int, startOfDay: Long): Int = 0
    override suspend fun insertWaterEntry(entry: WaterEntry) {}
    override fun getWaterEntriesForDay(userId: Int, startOfDay: Long, endOfDay: Long): Flow<List<WaterEntry>> = flowOf(emptyList())
    override suspend fun getTotalWaterForDay(userId: Int, startOfDay: Long, endOfDay: Long): Int = 0
    override fun getAllWaterEntries(userId: Int): Flow<List<WaterEntry>> = flowOf(emptyList())
    override suspend fun deleteWaterEntry(entry: WaterEntry) {}
    override suspend fun insertWeightGoal(goal: WeightGoal) {}
    override fun getWeightGoalsByUserId(userId: Int): Flow<List<WeightGoal>> = flowOf(emptyList())
    override fun getActiveWeightGoal(userId: Int): Flow<WeightGoal?> = flowOf(null)
    override suspend fun deactivateAllGoals(userId: Int) {}
    override suspend fun deleteWeightGoal(goal: WeightGoal) {}
    override suspend fun insertFastingSession(session: FastingSession) {}
    override fun getFastingSessionsInRange(startTime: Long, endTime: Long): Flow<List<FastingSession>> = flowOf(emptyList())
    override fun getAllFastingSessions(): Flow<List<FastingSession>> = flowOf(emptyList())
    override suspend fun deleteAllFastingSessions() {}
    override suspend fun updateDailyStepGoal(userId: Int, steps: Int) {}
    override suspend fun updateDailyWaterGoal(userId: Int, waterMl: Int) {}
    override suspend fun updateDailyCalorieGoal(userId: Int, calories: Int) {}

    override suspend fun insertCalorieEntry(entry: CalorieEntry) {
        val nextId = (calorieEntriesList.maxOfOrNull { it.id } ?: 0) + 1
        calorieEntriesList.add(entry.copy(id = nextId))
    }

    override fun getCalorieEntriesForDay(userId: Int, startOfDay: Long, endOfDay: Long): Flow<List<CalorieEntry>> {
        return flowOf(calorieEntriesList.filter { it.userId == userId && it.timestamp in startOfDay until endOfDay })
    }

    override suspend fun getTotalCaloriesForDay(userId: Int, startOfDay: Long, endOfDay: Long): Int {
        return calorieEntriesList.filter { it.userId == userId && it.timestamp in startOfDay until endOfDay }
            .sumOf { it.amountCalories }
    }

    override fun getAllCalorieEntries(userId: Int): Flow<List<CalorieEntry>> {
        return flowOf(calorieEntriesList.filter { it.userId == userId })
    }

    override suspend fun updateCalorieEntry(entry: CalorieEntry) {
        val index = calorieEntriesList.indexOfFirst { it.id == entry.id }
        if (index >= 0) calorieEntriesList[index] = entry
    }

    override suspend fun deleteCalorieEntry(entry: CalorieEntry) {
        calorieEntriesList.removeAll { it.id == entry.id }
    }

    override suspend fun insertMealPreset(preset: MealPreset) {
        mealPresetsList.add(preset)
    }

    override fun getMealPresetsByUserId(userId: Int): Flow<List<MealPreset>> = flowOf(mealPresetsList.filter { it.userId == userId })
    override suspend fun deleteMealPreset(preset: MealPreset) { mealPresetsList.remove(preset) }
    override suspend fun upsertCustomWorkoutDay(day: CustomWorkoutDay) {}
    override suspend fun getCustomWorkoutDay(dayIndex: Int): CustomWorkoutDay? = null
    override fun getAllCustomWorkoutDays(): Flow<List<CustomWorkoutDay>> = flowOf(emptyList())
    override suspend fun deleteCustomWorkoutDay(dayIndex: Int) {}
    override suspend fun deleteWeightMetricsByUserId(userId: Int) {}
    override suspend fun deleteMediaPostsByUserId(userId: Int) {}
    override suspend fun deleteWaterEntriesByUserId(userId: Int) {}
    override suspend fun deleteWeightGoalsByUserId(userId: Int) {}
    override suspend fun deleteCalorieEntriesByUserId(userId: Int) {}
    override suspend fun deleteMealPresetsByUserId(userId: Int) {}
}

class PortionScalerIntegrationTest {

    private fun createSampleRecipe(): Recipe {
        val ing1 = RecipeIngredient(id = "i1", name = "Cơm trắng", quantity = 200.0, unit = "g", calories = 260.0, protein = 5.0, carbs = 57.0, fat = 0.5)
        val ing2 = RecipeIngredient(id = "i2", name = "Thịt bò xào", quantity = 150.0, unit = "g", calories = 340.0, protein = 39.0, carbs = 2.0, fat = 19.5)
        return Recipe(
            id = "rec_beef_rice",
            name = "Cơm Bò Xào",
            baseCalories = 600.0,
            servings = 1,
            ingredients = listOf(ing1, ing2)
        )
    }

    @Test
    fun testAddScaledRecipeEntry_scalesRecipeAndInsertsCalorieEntryIntoRepository() = runBlocking {
        val user = User(id = 1, name = "Nguyễn Văn B", height = 175.0, actualAge = 25, dailyCalorieGoal = 2000)
        val fakeDao = FakeCalorieFitDao(usersList = mutableListOf(user))
        val repository = FitRepository(fakeDao)

        val recipe = createSampleRecipe() // Base 600 kcal
        val targetCalories = 750.0 // Target 750 kcal (ratio 1.25x)

        // Scale recipe using PortionScaler directly
        val scaledRecipe = PortionScaler.scaleRecipe(recipe, targetCalories)
        assertEquals(750.0, scaledRecipe.baseCalories, 0.001)

        // Add to repository directly via model representation
        val entry = CalorieEntry(
            userId = user.id,
            amountCalories = scaledRecipe.baseCalories.toInt(),
            description = "${scaledRecipe.name} (${scaledRecipe.baseCalories.toInt()} kcal)",
            mealType = "LUNCH"
        )
        repository.insertCalorieEntry(entry)

        // Verify DAO holds scaled entry
        assertEquals(1, fakeDao.calorieEntriesList.size)
        val inserted = fakeDao.calorieEntriesList.first()
        assertEquals(750, inserted.amountCalories)
        assertTrue(inserted.description.contains("Cơm Bò Xào"))
        assertTrue(inserted.description.contains("750 kcal"))
        assertEquals("LUNCH", inserted.mealType)
    }

    @Test
    fun testPortionScalerWithMealPresets_convertsPresetToScaledRecipe() {
        val preset = MealPreset(
            id = 10,
            userId = 1,
            name = "Phở Bò Gia Truyền",
            calories = 500,
            mealType = "BREAKFAST",
            emoji = "🍜"
        )

        // Convert MealPreset to a Recipe for scaling
        val recipe = Recipe(
            id = "preset_${preset.id}",
            name = preset.name,
            baseCalories = preset.calories.toDouble(),
            ingredients = listOf(
                RecipeIngredient(id = "p1", name = "Bánh phở", quantity = 150.0, unit = "g", calories = 220.0),
                RecipeIngredient(id = "p2", name = "Thịt tái bò", quantity = 100.0, unit = "g", calories = 200.0),
                RecipeIngredient(id = "p3", name = "Nước dùng phở", quantity = 300.0, unit = "ml", calories = 80.0)
            )
        )

        // Scale up from 500 kcal to 650 kcal (1.3x)
        val scaledRecipe = PortionScaler.scaleRecipe(recipe, 650.0)
        assertEquals(650.0, scaledRecipe.baseCalories, 0.001)
        assertEquals(195.0, scaledRecipe.ingredients[0].quantity, 0.01) // 150 * 1.3 = 195g
        assertEquals(130.0, scaledRecipe.ingredients[1].quantity, 0.01) // 100 * 1.3 = 130g
        assertEquals(390.0, scaledRecipe.ingredients[2].quantity, 0.01) // 300 * 1.3 = 390ml
    }
}
