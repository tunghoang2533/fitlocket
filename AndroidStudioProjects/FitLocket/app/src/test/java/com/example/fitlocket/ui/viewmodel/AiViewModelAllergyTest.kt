package com.example.fitlocket.ui.viewmodel

import android.app.Application
import com.example.fitlocket.data.dao.FitDao
import com.example.fitlocket.data.model.*
import com.example.fitlocket.data.repository.FitRepository
import com.example.fitlocket.utils.AllergySafetyFilter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FakeFitDao(
    val usersList: MutableList<User> = mutableListOf()
) : FitDao {
    override fun getAllUsers(): Flow<List<User>> = flowOf(usersList)
    override fun getUserById(userId: Int): Flow<User?> = flowOf(usersList.find { it.id == userId })
    override suspend fun updateUser(user: User) {
        val idx = usersList.indexOfFirst { it.id == user.id }
        if (idx >= 0) {
            usersList[idx] = user
        } else {
            usersList.add(user)
        }
    }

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
    override suspend fun insertCalorieEntry(entry: CalorieEntry) {}
    override fun getCalorieEntriesForDay(userId: Int, startOfDay: Long, endOfDay: Long): Flow<List<CalorieEntry>> = flowOf(emptyList())
    override suspend fun getTotalCaloriesForDay(userId: Int, startOfDay: Long, endOfDay: Long): Int = 0
    override fun getAllCalorieEntries(userId: Int): Flow<List<CalorieEntry>> = flowOf(emptyList())
    override suspend fun updateCalorieEntry(entry: CalorieEntry) {}
    override suspend fun deleteCalorieEntry(entry: CalorieEntry) {}
    override suspend fun insertMealPreset(preset: MealPreset) {}
    override fun getMealPresetsByUserId(userId: Int): Flow<List<MealPreset>> = flowOf(emptyList())
    override suspend fun deleteMealPreset(preset: MealPreset) {}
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

class AiViewModelAllergyTest {

    private fun createTestViewModel(initialUser: User? = null): Pair<AiViewModel, FakeFitDao> {
        val users = if (initialUser != null) mutableListOf(initialUser) else mutableListOf()
        val fakeDao = FakeFitDao(users)
        val repository = FitRepository(fakeDao)
        val app = Application()
        val viewModel = AiViewModel(app, repository)
        if (initialUser != null) {
            viewModel.selectMember(initialUser.id, initialUser.name)
        }
        return Pair(viewModel, fakeDao)
    }

    @Test
    fun testUpdateSearchQuery_doesNotMutateUserAllergiesInDb() {
        val testUser = User(id = 1, name = "Trần Văn A", height = 170.0, actualAge = 25, allergies = null)
        val (viewModel, fakeDao) = createTestViewModel(testUser)

        viewModel.updateSearchQuery("hải sản")

        assertEquals("hải sản", viewModel.state.value.searchQuery)
        val dbUser = fakeDao.usersList.first()
        assertNull("User allergies in DB must NOT be mutated when updating search query", dbUser.allergies)
    }

    @Test
    fun testSendMessage_updatesUserAllergiesInDb() {
        val testUser = User(id = 1, name = "Trần Văn A", height = 170.0, actualAge = 25, allergies = null)
        val (viewModel, fakeDao) = createTestViewModel(testUser)

        viewModel.sendMessage("Tôi bị dị ứng hải sản")
        Thread.sleep(200)

        val dbUser = fakeDao.usersList.first()
        assertEquals("Hải sản", dbUser.allergies)
    }

    @Test
    fun testPreFlightSafetyFilter_blocksAllergenicSelectionAndFormatsWarning() {
        val testUser = User(id = 1, name = "Trần Văn A", height = 170.0, actualAge = 28, allergies = "tôm")

        val selectedFood = FoodItem("10", "Tôm đồng/Tôm sú", "🦐")
        val selectedFoodList = listOf(SelectedFood(selectedFood, weightGrams = 200))
        val searchQuery = "Gợi ý cách làm tôm hùm nướng"

        val ingredientsText = selectedFoodList.joinToString(", ") { "${it.weightGrams}g ${it.food.name}" }
        val combinedInput = listOf(ingredientsText, searchQuery).filter { it.isNotBlank() }.joinToString(" ")

        val safetyResult = AllergySafetyFilter.checkSafety(combinedInput, testUser.allergies)

        assertTrue("Safety check must block ingredient matching user allergy", safetyResult.isBlocked)
        assertEquals("Tôm", safetyResult.detectedAllergen)

        val alternativesText = if (safetyResult.suggestedAlternatives.isNotEmpty()) {
            "\n\n💡 **Gợi ý nguyên liệu thay thế an toàn:**\n" +
                    safetyResult.suggestedAlternatives.joinToString("\n") { "- $it" }
        } else ""

        val warningText = "⚠️ **CẢNH BÁO AN TOÀN SỨC KHỎE — NGUY CƠ DỊ ỨNG!**\n\n" +
                "Yêu cầu của bạn chứa **${safetyResult.detectedAllergen ?: "thành phần dị ứng"}**, vi phạm hồ sơ dị ứng đã lưu (\"${testUser.allergies}\").\n" +
                "${safetyResult.rejectionReason ?: "Có nguy cơ phản ứng dị ứng sức khỏe nghiêm trọng."}\n\n" +
                "MasterChef AI từ chối gợi ý công thức này để bảo đảm an toàn tuyệt đối cho bạn.$alternativesText"

        assertTrue(warningText.contains("CẢNH BÁO AN TOÀN SỨC KHỎE — NGUY CƠ DỊ ỨNG!"))
        assertTrue(warningText.contains("vi phạm hồ sơ dị ứng đã lưu (\"tôm\")"))
        assertTrue(warningText.contains("💡 **Gợi ý nguyên liệu thay thế an toàn:**"))
        assertTrue(warningText.contains("- Nấm") || warningText.contains("- Đậu phụ"))
    }

    @Test
    fun testPreFlightSafetyFilter_allowsSafeSelection() {
        val testUser = User(id = 1, name = "Trần Văn A", height = 170.0, actualAge = 28, allergies = "tôm")

        val selectedFood = FoodItem("2", "Thịt lợn nạc", "🥩")
        val selectedFoodList = listOf(SelectedFood(selectedFood, weightGrams = 150))
        val searchQuery = "Nấu canh rau muống"

        val ingredientsText = selectedFoodList.joinToString(", ") { "${it.weightGrams}g ${it.food.name}" }
        val combinedInput = listOf(ingredientsText, searchQuery).filter { it.isNotBlank() }.joinToString(" ")

        val safetyResult = AllergySafetyFilter.checkSafety(combinedInput, testUser.allergies)

        assertFalse("Safety check should allow safe food selection", safetyResult.isBlocked)
        assertNull(safetyResult.detectedAllergen)
        assertNull(safetyResult.rejectionReason)
    }

    @Test
    fun testAiChatState_defaultValuesAndFoodFiltering() {
        val (viewModel, _) = createTestViewModel()
        val initialState = viewModel.state.value

        assertEquals("", initialState.searchQuery)
        assertEquals(DEFAULT_FOODS.size, initialState.availableFoods.size)
        assertTrue(initialState.selectedFoods.isEmpty())
        assertNull(initialState.aiResult)
        assertFalse(initialState.isLoading)

        viewModel.updateSearchQuery("cá")
        val updatedState = viewModel.state.value

        assertEquals("cá", updatedState.searchQuery)
        assertTrue(updatedState.availableFoods.all { it.name.contains("cá", ignoreCase = true) })
        assertTrue(updatedState.availableFoods.isNotEmpty())
    }

    @Test
    fun testAiChatState_selectedFoodAddUpdateRemoveAndDismiss() {
        val (viewModel, _) = createTestViewModel()
        val food1 = DEFAULT_FOODS.first { it.name.contains("Thịt bò") }
        val food2 = DEFAULT_FOODS.first { it.name.contains("Trứng gà") }

        viewModel.addFood(food1, 100)
        assertEquals(1, viewModel.state.value.selectedFoods.size)
        assertEquals(100, viewModel.state.value.selectedFoods[0].weightGrams)

        viewModel.addFood(food1, 100)
        assertEquals(1, viewModel.state.value.selectedFoods.size)
        assertEquals(200, viewModel.state.value.selectedFoods[0].weightGrams)

        viewModel.addFood(food2, 50)
        assertEquals(2, viewModel.state.value.selectedFoods.size)

        viewModel.removeFood(food1.id)
        assertEquals(1, viewModel.state.value.selectedFoods.size)
        assertEquals(food2.id, viewModel.state.value.selectedFoods[0].food.id)

        viewModel.dismissResult()
        assertNull(viewModel.state.value.aiResult)
    }

    @Test
    fun testPreFlightSafetyFilter_firstTimeAllergyDisclosureInSearchBox_blocksImmediately() {
        val testUser = User(id = 1, name = "Trần Văn A", height = 170.0, actualAge = 28, allergies = null)
        val (viewModel, _) = createTestViewModel(testUser)

        val selectedFood = FoodItem("10", "Tôm đồng/Tôm sú", "🦐")
        viewModel.addFood(selectedFood, 200)
        viewModel.updateSearchQuery("Tôi bị dị ứng tôm")

        viewModel.analyzeSelectedFoods()

        val aiResult = viewModel.state.value.aiResult
        assertNotNull("AI result should contain warning text", aiResult)
        assertTrue("Must block and warn even on first-time allergy disclosure in search query", aiResult!!.contains("CẢNH BÁO AN TOÀN SỨC KHỎE — NGUY CƠ DỊ ỨNG!"))
        assertTrue("Warning text must mention detected allergen Tôm", aiResult.contains("Tôm"))
    }
}
