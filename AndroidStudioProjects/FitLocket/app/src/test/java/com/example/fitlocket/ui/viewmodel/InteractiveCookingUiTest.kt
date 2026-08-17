package com.example.fitlocket.ui.viewmodel

import android.app.Application
import com.example.fitlocket.data.model.CalorieEntry
import com.example.fitlocket.data.model.CookingStep
import com.example.fitlocket.data.model.Ingredient
import com.example.fitlocket.data.model.Recipe
import com.example.fitlocket.data.model.User
import com.example.fitlocket.data.repository.FitRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.*
import org.junit.Test

class FakeFitDaoForCooking : FitDao {
    val calorieEntries = mutableListOf<CalorieEntry>()
    val usersList = mutableListOf<User>()

    override fun getAllUsers(): Flow<List<User>> = flowOf(usersList)
    override fun getUserById(userId: Int): Flow<User?> = flowOf(usersList.find { it.id == userId })
    override suspend fun insertUser(user: User) { usersList.add(user) }
    override suspend fun updateUser(user: User) {}
    override suspend fun deleteUser(user: User) {}
    override suspend fun updateLastWeight(userId: Int, weight: Double) {}
    override suspend fun updateUserHealthProfile(userId: Int, allergies: String?, medicalConditions: String?, dietaryPreferences: String?) {}
    override fun getAllWeightMetrics(): Flow<List<com.example.fitlocket.data.model.WeightMetric>> = flowOf(emptyList())
    override fun getWeightMetricsByUserId(userId: Int): Flow<List<com.example.fitlocket.data.model.WeightMetric>> = flowOf(emptyList())
    override suspend fun insertWeightMetric(metric: com.example.fitlocket.data.model.WeightMetric) {}
    override suspend fun updateWeightMetric(metric: com.example.fitlocket.data.model.WeightMetric) {}
    override suspend fun deleteWeightMetric(metric: com.example.fitlocket.data.model.WeightMetric) {}
    override suspend fun getLastWeight(userId: Int): Double? = null
    override fun getAllPosts(): Flow<List<com.example.fitlocket.data.model.MediaPost>> = flowOf(emptyList())
    override fun getPostsByUserId(userId: Int): Flow<List<com.example.fitlocket.data.model.MediaPost>> = flowOf(emptyList())
    override suspend fun insertMediaPost(post: com.example.fitlocket.data.model.MediaPost) {}
    override suspend fun updateMediaPostCaption(postId: Int, newCaption: String) {}
    override fun getAllChatSessions(): Flow<List<com.example.fitlocket.data.model.ChatSession>> = flowOf(emptyList())
    override fun getChatSessionsByUserId(userId: Int): Flow<List<com.example.fitlocket.data.model.ChatSession>> = flowOf(emptyList())
    override suspend fun insertChatSession(session: com.example.fitlocket.data.model.ChatSession) {}
    override suspend fun deleteChatSession(session: com.example.fitlocket.data.model.ChatSession) {}
    override suspend fun deleteAllChatSessions() {}
    override fun getAllWorkoutSessions(): Flow<List<com.example.fitlocket.data.model.WorkoutSession>> = flowOf(emptyList())
    override fun getWorkoutSessionsByUserId(userId: Int): Flow<List<com.example.fitlocket.data.model.WorkoutSession>> = flowOf(emptyList())
    override suspend fun insertWorkoutSession(session: com.example.fitlocket.data.model.WorkoutSession) {}
    override suspend fun deleteWorkoutSession(session: com.example.fitlocket.data.model.WorkoutSession) {}
    override suspend fun addWorkoutXp(userId: Int, xp: Int) {}
    override suspend fun getWorkoutCountSince(userId: Int, startOfDay: Long): Int = 0
    override suspend fun insertWaterEntry(entry: com.example.fitlocket.data.model.WaterEntry) {}
    override fun getWaterEntriesForDay(userId: Int, startOfDay: Long, endOfDay: Long): Flow<List<com.example.fitlocket.data.model.WaterEntry>> = flowOf(emptyList())
    override suspend fun getTotalWaterForDay(userId: Int, startOfDay: Long, endOfDay: Long): Int = 0
    override fun getAllWaterEntries(userId: Int): Flow<List<com.example.fitlocket.data.model.WaterEntry>> = flowOf(emptyList())
    override suspend fun deleteWaterEntry(entry: com.example.fitlocket.data.model.WaterEntry) {}
    override suspend fun insertWeightGoal(goal: com.example.fitlocket.data.model.WeightGoal) {}
    override fun getWeightGoalsByUserId(userId: Int): Flow<List<com.example.fitlocket.data.model.WeightGoal>> = flowOf(emptyList())
    override fun getActiveWeightGoal(userId: Int): Flow<com.example.fitlocket.data.model.WeightGoal?> = flowOf(null)
    override suspend fun deactivateAllGoals(userId: Int) {}
    override suspend fun deleteWeightGoal(goal: com.example.fitlocket.data.model.WeightGoal) {}
    override suspend fun insertFastingSession(session: com.example.fitlocket.data.model.FastingSession) {}
    override fun getFastingSessionsInRange(startTime: Long, endTime: Long): Flow<List<com.example.fitlocket.data.model.FastingSession>> = flowOf(emptyList())
    override fun getAllFastingSessions(): Flow<List<com.example.fitlocket.data.model.FastingSession>> = flowOf(emptyList())
    override suspend fun deleteAllFastingSessions() {}
    override suspend fun updateDailyStepGoal(userId: Int, steps: Int) {}
    override suspend fun updateDailyWaterGoal(userId: Int, waterMl: Int) {}
    override suspend fun updateDailyCalorieGoal(userId: Int, calories: Int) {}
    override suspend fun insertCalorieEntry(entry: CalorieEntry) {
        calorieEntries.add(entry)
    }
    override fun getCalorieEntriesForDay(userId: Int, startOfDay: Long, endOfDay: Long): Flow<List<CalorieEntry>> = flowOf(calorieEntries)
    override suspend fun getTotalCaloriesForDay(userId: Int, startOfDay: Long, endOfDay: Long): Int = calorieEntries.sumOf { it.amountCalories }
    override fun getAllCalorieEntries(userId: Int): Flow<List<CalorieEntry>> = flowOf(calorieEntries)
    override suspend fun updateCalorieEntry(entry: CalorieEntry) {}
    override suspend fun deleteCalorieEntry(entry: CalorieEntry) {}
    override suspend fun insertMealPreset(preset: com.example.fitlocket.data.model.MealPreset) {}
    override fun getMealPresetsByUserId(userId: Int): Flow<List<com.example.fitlocket.data.model.MealPreset>> = flowOf(emptyList())
    override suspend fun deleteMealPreset(preset: com.example.fitlocket.data.model.MealPreset) {}
    override suspend fun upsertCustomWorkoutDay(day: com.example.fitlocket.data.model.CustomWorkoutDay) {}
    override suspend fun getCustomWorkoutDay(dayIndex: Int): com.example.fitlocket.data.model.CustomWorkoutDay? = null
    override fun getAllCustomWorkoutDays(): Flow<List<com.example.fitlocket.data.model.CustomWorkoutDay>> = flowOf(emptyList())
    override suspend fun deleteCustomWorkoutDay(dayIndex: Int) {}
    override suspend fun deleteWeightMetricsByUserId(userId: Int) {}
    override suspend fun deleteMediaPostsByUserId(userId: Int) {}
    override suspend fun deleteWaterEntriesByUserId(userId: Int) {}
    override suspend fun deleteWeightGoalsByUserId(userId: Int) {}
    override suspend fun deleteCalorieEntriesByUserId(userId: Int) {}
    override suspend fun deleteMealPresetsByUserId(userId: Int) {}
}

class InteractiveCookingUiTest {

    private fun createRecipeSample(): Recipe {
        val ing1 = Ingredient(id = "ing_1", name = "Thịt lợn", baseQuantity = 200.0, unit = "g")
        val ing2 = Ingredient(id = "ing_2", name = "Hành tây", baseQuantity = 1.0, unit = "củ")
        val step1 = CookingStep(stepNumber = 1, title = "Sơ chế", description = "Rửa sạch thịt", timeMinutes = 5)
        val step2 = CookingStep(stepNumber = 2, title = "Nấu", description = "Xào thịt chín", timeMinutes = 10)
        return Recipe(
            id = "recipe_1",
            title = "Thịt lợn xào hành",
            totalCalories = 400,
            ingredients = listOf(ing1, ing2),
            steps = listOf(step1, step2)
        )
    }

    @Test
    fun testSelectRecipe_initializesCookingState() {
        val fakeDao = FakeFitDaoForCooking()
        val repository = FitRepository(fakeDao)
        val viewModel = AiViewModel(Application(), repository)
        val recipe = createRecipeSample()

        viewModel.selectRecipe(recipe)

        val state = viewModel.state.value
        assertEquals(recipe, state.selectedRecipe)
        assertEquals(1.0f, state.portionMultiplier, 0.01f)
        assertEquals("400", state.customTargetCaloriesText)
        assertEquals(0, state.currentStepIndex)
        assertFalse(state.isFocusCookingMode)
    }

    @Test
    fun testSetPortionMultiplier_updatesStateAndTargetCalories() {
        val fakeDao = FakeFitDaoForCooking()
        val repository = FitRepository(fakeDao)
        val viewModel = AiViewModel(Application(), repository)
        val recipe = createRecipeSample()

        viewModel.selectRecipe(recipe)
        viewModel.setPortionMultiplier(1.5f)

        val state = viewModel.state.value
        assertEquals(1.5f, state.portionMultiplier, 0.01f)
        assertEquals("600", state.customTargetCaloriesText)
    }

    @Test
    fun testSetTargetCaloriesText_calculatesCorrectMultiplier() {
        val fakeDao = FakeFitDaoForCooking()
        val repository = FitRepository(fakeDao)
        val viewModel = AiViewModel(Application(), repository)
        val recipe = createRecipeSample() // 400 kcal

        viewModel.selectRecipe(recipe)
        viewModel.setTargetCaloriesText("800")

        val state = viewModel.state.value
        assertEquals(2.0f, state.portionMultiplier, 0.01f)
    }

    @Test
    fun testToggleIngredientPrep_updatesChecklist() {
        val fakeDao = FakeFitDaoForCooking()
        val repository = FitRepository(fakeDao)
        val viewModel = AiViewModel(Application(), repository)
        val recipe = createRecipeSample()

        viewModel.selectRecipe(recipe)
        viewModel.toggleIngredientPrep("ing_1")

        assertTrue(viewModel.state.value.prepChecklist["ing_1"] == true)
        assertFalse(viewModel.state.value.prepChecklist["ing_2"] == true)

        viewModel.setAllIngredientsPrep(recipe, true)
        assertTrue(viewModel.state.value.prepChecklist["ing_1"] == true)
        assertTrue(viewModel.state.value.prepChecklist["ing_2"] == true)
    }

    @Test
    fun testStepNavigation_clampedIndices() {
        val fakeDao = FakeFitDaoForCooking()
        val repository = FitRepository(fakeDao)
        val viewModel = AiViewModel(Application(), repository)
        val recipe = createRecipeSample() // 2 steps (index 0 and 1)

        viewModel.selectRecipe(recipe)
        assertEquals(0, viewModel.state.value.currentStepIndex)

        viewModel.nextCookingStep()
        assertEquals(1, viewModel.state.value.currentStepIndex)

        // Beyond last step should clamp to index 1
        viewModel.nextCookingStep()
        assertEquals(1, viewModel.state.value.currentStepIndex)

        viewModel.previousCookingStep()
        assertEquals(0, viewModel.state.value.currentStepIndex)

        // Before 0 should clamp to 0
        viewModel.previousCookingStep()
        assertEquals(0, viewModel.state.value.currentStepIndex)
    }

    @Test
    fun testStepTimer_startPauseReset() {
        val fakeDao = FakeFitDaoForCooking()
        val repository = FitRepository(fakeDao)
        val viewModel = AiViewModel(Application(), repository)

        viewModel.startStepTimer(5, 1)

        val stateStarted = viewModel.state.value
        assertEquals(300, stateStarted.timerTotalSeconds)
        assertEquals(300, stateStarted.timerSecondsRemaining)
        assertTrue(stateStarted.isTimerRunning)
        assertEquals(1, stateStarted.activeTimerStepNumber)

        viewModel.pauseStepTimer()
        assertFalse(viewModel.state.value.isTimerRunning)

        viewModel.resetStepTimer()
        assertEquals(0, viewModel.state.value.timerSecondsRemaining)
        assertFalse(viewModel.state.value.isTimerRunning)
        assertNull(viewModel.state.value.activeTimerStepNumber)
    }

    @Test
    fun testLogRecipeCalories_insertsCalorieEntryIntoDatabase() {
        val user = User(id = 1, name = "Thành viên A", height = 170.0, actualAge = 25)
        val fakeDao = FakeFitDaoForCooking()
        fakeDao.usersList.add(user)
        val repository = FitRepository(fakeDao)
        val viewModel = AiViewModel(Application(), repository)
        viewModel.selectMember(user.id, user.name)

        val recipe = createRecipeSample() // 400 kcal base
        viewModel.selectRecipe(recipe)
        viewModel.logRecipeCalories(recipe, multiplier = 1.5f, mealType = "LUNCH")

        Thread.sleep(200)

        assertEquals(1, fakeDao.calorieEntries.size)
        val logged = fakeDao.calorieEntries.first()
        assertEquals(1, logged.userId)
        assertEquals(600, logged.amountCalories)
        assertEquals("LUNCH", logged.mealType)
        assertTrue(logged.description.contains("Thịt lợn xào hành"))
        assertNotNull(viewModel.state.value.calorieLogSuccessMessage)
    }
}
