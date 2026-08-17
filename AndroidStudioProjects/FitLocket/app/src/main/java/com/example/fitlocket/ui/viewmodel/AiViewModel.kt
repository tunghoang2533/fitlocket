package com.example.fitlocket.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.fitlocket.ble.ScaleData
import com.example.fitlocket.data.api.AiAnalysisManager
import com.example.fitlocket.data.database.AppDatabase
import com.example.fitlocket.data.model.ChatSession
import com.example.fitlocket.data.model.CustomWorkoutDay
import com.example.fitlocket.data.model.User
import com.example.fitlocket.data.model.WeightMetric
import com.example.fitlocket.data.repository.FitRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

import java.util.Calendar
import com.example.fitlocket.utils.ProfileExtractor

data class FoodItem(
    val id: String,
    val name: String,
    val emoji: String
)

data class ParsedSuggestion(
    val singleDayExercises: List<ParsedExercise>? = null,
    val weeklyWorkouts: Map<Int, List<ParsedExercise>>? = null
)

data class SelectedFood(
    val food: FoodItem,
    val weightGrams: Int
)

val DEFAULT_FOODS = listOf(
    // Thịt & Gia cầm
    FoodItem("1", "Thịt lợn ba chỉ", "🥓"),
    FoodItem("2", "Thịt lợn nạc", "🥩"),
    FoodItem("3", "Sườn non", "🍖"),
    FoodItem("4", "Thịt bò", "🥩"),
    FoodItem("5", "Thịt gà ta", "🍗"),
    FoodItem("6", "Thịt vịt", "🦆"),
    
    // Thuỷ hải sản
    FoodItem("7", "Cá lóc (Cá quả)", "🐟"),
    FoodItem("8", "Cá diêu hồng", "🐟"),
    FoodItem("9", "Cá rô phi", "🐟"),
    FoodItem("10", "Tôm đồng/Tôm sú", "🦐"),
    FoodItem("11", "Mực", "🦑"),
    FoodItem("12", "Cua đồng", "🦀"),
    FoodItem("13", "Ngao/Nghêu", "🦪"),
    
    // Tinh bột & Ngũ cốc
    FoodItem("14", "Cơm trắng", "🍚"),
    FoodItem("15", "Bún tươi", "🍜"),
    FoodItem("16", "Phở", "🍜"),
    FoodItem("17", "Miến dong", "🍜"),
    FoodItem("18", "Bánh mì", "🥖"),
    FoodItem("19", "Khoai lang", "🍠"),
    FoodItem("20", "Khoai sọ", "🥔"),
    FoodItem("21", "Ngô (Bắp)", "🌽"),
    
    // Rau lá phổ biến
    FoodItem("22", "Rau muống", "🥗"),
    FoodItem("23", "Rau mồng tơi", "🥬"),
    FoodItem("24", "Rau ngót", "🌿"),
    FoodItem("25", "Rau dền", "🥬"),
    FoodItem("26", "Cải ngọt/Cải xanh", "🥬"),
    FoodItem("27", "Cải bắp", "🥬"),
    
    // Củ, Quả nấu canh/xào
    FoodItem("28", "Bí đao (Bí xanh)", "🥒"),
    FoodItem("29", "Quả bầu", "🥒"),
    FoodItem("30", "Mướp hương", "🥒"),
    FoodItem("31", "Khổ qua (Mướp đắng)", "🥒"),
    FoodItem("32", "Đậu cô ve", "🫛"),
    FoodItem("33", "Cà chua", "🍅"),
    FoodItem("34", "Cà rốt", "🥕"),
    FoodItem("35", "Súp lơ", "🥦"),
    FoodItem("36", "Cà pháo", "🍆"),
    
    // Trứng & Nguồn đạm thực vật
    FoodItem("37", "Trứng vịt", "🥚"),
    FoodItem("38", "Trứng gà", "🥚"),
    FoodItem("39", "Trứng cút", "🥚"),
    FoodItem("40", "Đậu phụ (Đậu hũ)", "🧊"),
    FoodItem("41", "Lạc (Đậu phộng)", "🥜"),
    
    // Rau thơm & Gia vị đặc trưng
    FoodItem("42", "Hành lá", "🧅"),
    FoodItem("43", "Rau mùi/Ngò gai", "🌿"),
    FoodItem("44", "Tía tô/Kinh giới", "🌿"),
    FoodItem("45", "Sả", "🎋"),
    FoodItem("46", "Gừng", "🫚"),
    FoodItem("47", "Tỏi", "🧄"),
    FoodItem("48", "Hành khô", "🧅"),
    FoodItem("49", "Ớt tươi", "🌶️"),
    FoodItem("50", "Chanh", "🍋")
)

/** Trạng thái toàn bộ màn hình MasterChef AI. */
data class AiChatState(
    val searchQuery: String = "",
    val availableFoods: List<FoodItem> = DEFAULT_FOODS,
    val selectedFoods: List<SelectedFood> = emptyList(),
    val aiResult: String? = null,
    val displayAiResultText: String? = null,
    
    // Structured Recipe & Interactive Cooking UI State
    val parsedRecipes: List<com.example.fitlocket.data.model.Recipe> = emptyList(),
    val selectedRecipe: com.example.fitlocket.data.model.Recipe? = null,
    val portionMultiplier: Float = 1.0f,
    val customTargetCaloriesText: String = "",
    val prepChecklist: Map<String, Boolean> = emptyMap(), // ingredient.id -> isChecked
    val currentStepIndex: Int = 0,
    val isFocusCookingMode: Boolean = false,
    
    // Cooking Step Countdown Timer State
    val timerSecondsRemaining: Int = 0,
    val timerTotalSeconds: Int = 0,
    val isTimerRunning: Boolean = false,
    val activeTimerStepNumber: Int? = null,
    val isTimerCompleted: Boolean = false,
    
    // Calorie Logging Success State
    val calorieLogSuccessMessage: String? = null,
    
    val isLoading: Boolean = false,
    val isStreaming: Boolean = false,
    val hasData: Boolean = false,
    val selectedMemberId: Int = 0,
    val selectedMemberName: String = "",
    val weightHistory: List<WeightMetric> = emptyList(),
    val members: List<User> = emptyList(),
    val isLoadingHistory: Boolean = false
)

class AiViewModel @JvmOverloads constructor(
    application: Application,
    private val repository: FitRepository = FitRepository(AppDatabase.getDatabase(application).fitDao())
) : AndroidViewModel(application) {
    private val aiManager = AiAnalysisManager()

    private val _state = MutableStateFlow(AiChatState())
    val state: StateFlow<AiChatState> = _state.asStateFlow()
    
    private var streamingJob: kotlinx.coroutines.Job? = null

    /** Huỷ luồng streaming AI đang chạy. */
    fun cancelStreaming() {
        streamingJob?.cancel()
        streamingJob = null
        _state.value = _state.value.copy(isLoading = false, isStreaming = false)
        android.util.Log.d("AiViewModel", "User cancelled AI streaming")
    }

    init {
        loadMembers()
    }

    private fun loadMembers() {
        viewModelScope.launch {
            repository.allUsers.collect { users ->
                _state.value = _state.value.copy(members = users)
                if (_state.value.selectedMemberId == 0 && users.isNotEmpty()) {
                    selectMember(users.first().id, users.first().name)
                }
            }
        }
    }

    fun selectMember(userId: Int, userName: String) {
        if (_state.value.selectedMemberId == userId) return
        _state.value = _state.value.copy(
            selectedMemberId = userId,
            selectedMemberName = userName,
            isLoadingHistory = true,
            hasData = false,
            aiResult = null,
            selectedFoods = emptyList()
        )
        viewModelScope.launch {
            val metrics = withContext(Dispatchers.IO) {
                try {
                    repository.getWeightMetricsByUserId(userId).firstOrNull() ?: emptyList()
                } catch (_: Exception) { emptyList() }
            }
            _state.value = _state.value.copy(
                weightHistory = metrics,
                isLoadingHistory = false,
                hasData = true
            )
        }
    }

    fun processChatMessageForProfileExtraction(text: String) {
        if (text.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val extracted = ProfileExtractor.extractProfileData(text)
                if (!extracted.hasData()) return@launch

                val userId = _state.value.selectedMemberId
                if (userId <= 0) return@launch

                val currentUser = repository.getUserById(userId).firstOrNull() ?: return@launch

                var isUpdated = false
                var updatedAllergies = currentUser.allergies
                var updatedConditions = currentUser.medicalConditions
                var updatedPreferences = currentUser.dietaryPreferences

                if (extracted.allergies.isNotEmpty()) {
                    val merged = ProfileExtractor.mergeField(currentUser.allergies, extracted.allergies)
                    if (merged != currentUser.allergies) {
                        updatedAllergies = merged
                        isUpdated = true
                    }
                }

                if (extracted.medicalConditions.isNotEmpty()) {
                    val merged = ProfileExtractor.mergeField(currentUser.medicalConditions, extracted.medicalConditions)
                    if (merged != currentUser.medicalConditions) {
                        updatedConditions = merged
                        isUpdated = true
                    }
                }

                if (extracted.dietaryPreferences.isNotEmpty()) {
                    val merged = ProfileExtractor.mergeField(currentUser.dietaryPreferences, extracted.dietaryPreferences)
                    if (merged != currentUser.dietaryPreferences) {
                        updatedPreferences = merged
                        isUpdated = true
                    }
                }

                if (isUpdated) {
                    val updatedUser = currentUser.copy(
                        allergies = updatedAllergies,
                        medicalConditions = updatedConditions,
                        dietaryPreferences = updatedPreferences
                    )
                    repository.updateUser(updatedUser)
                    android.util.Log.d("AiViewModel", "Automatically updated user health profile from chat: $text")
                }
            } catch (e: Exception) {
                android.util.Log.e("AiViewModel", "Error extracting profile data from chat", e)
            }
        }
    }

    fun sendMessage(messageText: String) {
        processChatMessageForProfileExtraction(messageText)
    }

    fun sendChatMessage(messageText: String) {
        sendMessage(messageText)
    }

    fun updateSearchQuery(query: String) {
        val filtered = if (query.isBlank()) {
            DEFAULT_FOODS
        } else {
            DEFAULT_FOODS.filter { it.name.contains(query, ignoreCase = true) }
        }
        _state.value = _state.value.copy(
            searchQuery = query,
            availableFoods = filtered
        )
    }

    fun addFood(food: FoodItem, weightGrams: Int = 100) {
        val currentList = _state.value.selectedFoods.toMutableList()
        val existingIndex = currentList.indexOfFirst { it.food.id == food.id }
        if (existingIndex >= 0) {
            val existing = currentList[existingIndex]
            currentList[existingIndex] = existing.copy(weightGrams = existing.weightGrams + weightGrams)
        } else {
            currentList.add(SelectedFood(food, weightGrams))
        }
        _state.value = _state.value.copy(selectedFoods = currentList)
    }

    fun updateFoodWeight(foodId: String, newWeight: Int) {
        val list = _state.value.selectedFoods.map {
            if (it.food.id == foodId) it.copy(weightGrams = newWeight) else it
        }
        _state.value = _state.value.copy(selectedFoods = list)
    }

    fun addCustomFood(foodName: String) {
        processChatMessageForProfileExtraction(foodName)
        val newFood = FoodItem(
            id = "custom_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}",
            name = foodName.trim(),
            emoji = "🍽️"
        )
        addFood(newFood)
        updateSearchQuery("")
    }

    fun removeFood(foodId: String) {
        val currentList = _state.value.selectedFoods.toMutableList()
        currentList.removeAll { it.food.id == foodId }
        _state.value = _state.value.copy(selectedFoods = currentList)
    }

    fun dismissResult() {
        _state.value = _state.value.copy(aiResult = null)
    }

    fun analyzeSelectedFoods() {
        val state = _state.value
        if (state.selectedFoods.isEmpty()) return

        // Huỷ streaming cũ nếu có
        streamingJob?.cancel()
        
        _state.value = _state.value.copy(isLoading = true, isStreaming = true, aiResult = null)

        streamingJob = viewModelScope.launch {
            val user = state.members.find { it.id == state.selectedMemberId }
                ?: state.members.firstOrNull()
                ?: User(id = 1, name = "Người dùng", height = 170.0, actualAge = 25)
            
            // Tính khoảng thời gian hôm nay
            val calendar = Calendar.getInstance()
            calendar.set(Calendar.HOUR_OF_DAY, 0)
            calendar.set(Calendar.MINUTE, 0)
            calendar.set(Calendar.SECOND, 0)
            calendar.set(Calendar.MILLISECOND, 0)
            val startOfDay = calendar.timeInMillis
            
            calendar.add(Calendar.DAY_OF_YEAR, 1)
            val endOfDay = calendar.timeInMillis - 1

            // Truy xuất món ăn hôm nay
            val todayEntries = withContext(Dispatchers.IO) {
                try {
                    repository.getCalorieEntriesForDay(user.id, startOfDay, endOfDay).firstOrNull() ?: emptyList()
                } catch (e: Exception) {
                    emptyList()
                }
            }
            
            val consumedTodayText = if (todayEntries.isEmpty()) {
                "Người dùng chưa ghi nhận món ăn nào hôm nay."
            } else {
                todayEntries.joinToString(separator = "\n") { entry ->
                    "- Bữa ${entry.mealType}: ${entry.description} (${entry.amountCalories} kcal)"
                }
            }

            // Truy xuất lịch sử calo/bữa ăn gần đây
            val allCalorieEntries = withContext(Dispatchers.IO) {
                try {
                    repository.getAllCalorieEntries(user.id).firstOrNull() ?: emptyList()
                } catch (e: Exception) {
                    emptyList()
                }
            }
            val recentMealsText = if (allCalorieEntries.isEmpty()) {
                "Chưa có lịch sử ăn uống trước đó."
            } else {
                allCalorieEntries.take(10).joinToString(separator = "\n") { entry ->
                    "- Bữa ${entry.mealType}: ${entry.description} (${entry.amountCalories} kcal)"
                }
            }

            val ingredientsText = state.selectedFoods.joinToString(separator = ", ") { 
                "${it.weightGrams}g ${it.food.name}"
            }

            val combinedInput = listOf(ingredientsText, state.searchQuery).filter { it.isNotBlank() }.joinToString(" ")
            processChatMessageForProfileExtraction(combinedInput)

            val newlyExtracted = ProfileExtractor.extractProfileData(combinedInput)
            val mergedAllergies = ProfileExtractor.mergeField(user.allergies, newlyExtracted.allergies)

            val safetyResult = com.example.fitlocket.utils.AllergySafetyFilter.checkSafety(combinedInput, mergedAllergies)
            if (safetyResult.isBlocked) {
                val alternativesText = if (safetyResult.suggestedAlternatives.isNotEmpty()) {
                    "\n\n💡 **Gợi ý nguyên liệu thay thế an toàn:**\n" +
                            safetyResult.suggestedAlternatives.joinToString("\n") { "- $it" }
                } else ""

                val warningAllergies = mergedAllergies ?: user.allergies
                val warningText = "⚠️ **CẢNH BÁO AN TOÀN SỨC KHỎE — NGUY CƠ DỊ ỨNG!**\n\n" +
                        "Yêu cầu của bạn chứa **${safetyResult.detectedAllergen ?: "thành phần dị ứng"}**, vi phạm hồ sơ dị ứng đã lưu (\"${warningAllergies}\").\n" +
                        "${safetyResult.rejectionReason ?: "Có nguy cơ phản ứng dị ứng sức khỏe nghiêm trọng."}\n\n" +
                        "MasterChef AI từ chối gợi ý công thức này để bảo đảm an toàn tuyệt đối cho bạn.$alternativesText"

                _state.value = _state.value.copy(
                    aiResult = warningText,
                    isLoading = false
                )
                return@launch
            }

            aiManager.startHealthChatStreaming(
                userName = user.name,
                scaleData = state.weightHistory.firstOrNull()?.let { ScaleData(
                    weight = it.weight,
                    bmi = it.bmi,
                    fatPercentage = it.fatPercentage,
                    musclePercentage = it.musclePercentage,
                    bmr = it.bmr,
                    fatMass = it.fatMass,
                    skeletalMusclePercentage = it.skeletalMusclePercentage,
                    skeletalMuscleMass = it.skeletalMuscleMass,
                    muscleMass = it.muscleMass,
                    waterPercentage = it.waterPercentage,
                    waterMass = it.waterMass,
                    visceralFat = it.visceralFat,
                    boneMass = it.boneMass,
                    proteinPercentage = it.proteinPercentage,
                    obesityPercentage = it.obesityPercentage,
                    metabolicAge = it.metabolicAge,
                    lbm = it.lbm
                ) } ?: ScaleData(),
                userAge = user.actualAge,
                userHeight = user.height.toInt(),
                userGoal = user.goal,
                currentWorkoutsText = "", // Không cần cho nấu ăn
                consumedTodayText = consumedTodayText,
                ingredientsText = ingredientsText,
                recentMealsText = recentMealsText,
                userAllergies = user.allergies,
                userMedicalConditions = user.medicalConditions,
                userDietaryPreferences = user.dietaryPreferences,
                onChunk = { chunk ->
                    try {
                        val currentResult = _state.value.aiResult ?: ""
                        val newResult = currentResult + chunk
                        val (cleanText, recipes) = com.example.fitlocket.utils.RecipeParser.parseRecipesFromText(newResult)
                        val currentSelected = _state.value.selectedRecipe
                        val recipeToSelect = if (currentSelected == null && recipes.isNotEmpty()) recipes.firstOrNull() else currentSelected
                        _state.value = _state.value.copy(
                            aiResult = newResult,
                            displayAiResultText = cleanText,
                            parsedRecipes = recipes,
                            selectedRecipe = recipeToSelect
                        )
                    } catch (e: Exception) {
                        android.util.Log.e("AiViewModel", "Error processing SSE chunk", e)
                    }
                },
                onComplete = { fullText ->
                    try {
                        val (cleanText, recipes) = com.example.fitlocket.utils.RecipeParser.parseRecipesFromText(fullText)
                        val recipeToSelect = if (recipes.isNotEmpty()) recipes.firstOrNull() else null
                        _state.value = _state.value.copy(
                            aiResult = fullText,
                            displayAiResultText = cleanText,
                            parsedRecipes = recipes,
                            selectedRecipe = recipeToSelect,
                            portionMultiplier = 1.0f,
                            customTargetCaloriesText = recipeToSelect?.totalCalories?.takeIf { it > 0 }?.toString() ?: "",
                            isLoading = false,
                            isStreaming = false,
                            selectedFoods = emptyList()
                        )
                    } catch (e: Exception) {
                        android.util.Log.e("AiViewModel", "Error completing SSE stream", e)
                        _state.value = _state.value.copy(
                            aiResult = fullText,
                            displayAiResultText = fullText,
                            isLoading = false,
                            isStreaming = false
                        )
                    }
                },
                onError = { error ->
                    val currentResult = _state.value.aiResult
                    val finalResult = if (!currentResult.isNullOrBlank() && (currentResult.contains("⚠️") || currentResult.contains("Lỗi API"))) {
                        currentResult
                    } else {
                        "Lỗi: $error"
                    }
                    _state.value = _state.value.copy(
                        aiResult = finalResult,
                        displayAiResultText = finalResult,
                        isLoading = false,
                        isStreaming = false
                    )
                }
            )
        }
    }

    // ========================================================================
    //  INTERACTIVE COOKING & RECIPE CONTROL METHODS
    // ========================================================================

    private var timerJob: kotlinx.coroutines.Job? = null

    fun selectRecipe(recipe: com.example.fitlocket.data.model.Recipe?) {
        _state.value = _state.value.copy(
            selectedRecipe = recipe,
            portionMultiplier = 1.0f,
            customTargetCaloriesText = recipe?.totalCalories?.takeIf { it > 0 }?.toString() ?: "",
            prepChecklist = emptyMap(),
            currentStepIndex = 0,
            isFocusCookingMode = false
        )
    }

    fun setPortionMultiplier(multiplier: Float) {
        val safeMultiplier = multiplier.coerceIn(0.1f, 10.0f)
        val selected = _state.value.selectedRecipe
        val newTargetCal = if (selected != null && selected.totalCalories > 0) {
            com.example.fitlocket.utils.PortionScaler.scaleCalories(selected.totalCalories, safeMultiplier).toString()
        } else {
            _state.value.customTargetCaloriesText
        }
        _state.value = _state.value.copy(
            portionMultiplier = safeMultiplier,
            customTargetCaloriesText = newTargetCal
        )
    }

    fun setTargetCaloriesText(caloriesText: String) {
        _state.value = _state.value.copy(customTargetCaloriesText = caloriesText)
        val targetCal = caloriesText.toDoubleOrNull()?.toInt()
        val recipe = _state.value.selectedRecipe
        if (targetCal != null && targetCal > 0 && recipe != null && recipe.totalCalories > 0) {
            val calcMultiplier = com.example.fitlocket.utils.PortionScaler.calculateMultiplierFromCalories(recipe.totalCalories, targetCal)
            _state.value = _state.value.copy(portionMultiplier = calcMultiplier)
        }
    }

    fun toggleIngredientPrep(ingredientId: String) {
        val currentMap = _state.value.prepChecklist.toMutableMap()
        val currentStatus = currentMap[ingredientId] ?: false
        currentMap[ingredientId] = !currentStatus
        _state.value = _state.value.copy(prepChecklist = currentMap)
    }

    fun setAllIngredientsPrep(recipe: com.example.fitlocket.data.model.Recipe, prepareAll: Boolean) {
        val updatedMap = recipe.ingredients.associate { it.id to prepareAll }
        _state.value = _state.value.copy(prepChecklist = updatedMap)
    }

    fun setCookingStepIndex(index: Int) {
        val steps = _state.value.selectedRecipe?.steps ?: return
        val clampedIndex = index.coerceIn(0, (steps.size - 1).coerceAtLeast(0))
        _state.value = _state.value.copy(currentStepIndex = clampedIndex)
    }

    fun nextCookingStep() {
        setCookingStepIndex(_state.value.currentStepIndex + 1)
    }

    fun previousCookingStep() {
        setCookingStepIndex(_state.value.currentStepIndex - 1)
    }

    fun toggleFocusCookingMode(enabled: Boolean) {
        _state.value = _state.value.copy(isFocusCookingMode = enabled)
    }

    fun startStepTimer(timeMinutes: Int, stepNumber: Int) {
        if (timeMinutes <= 0) return
        timerJob?.cancel()
        val totalSecs = timeMinutes * 60
        _state.value = _state.value.copy(
            timerTotalSeconds = totalSecs,
            timerSecondsRemaining = totalSecs,
            isTimerRunning = true,
            activeTimerStepNumber = stepNumber,
            isTimerCompleted = false
        )
        timerJob = viewModelScope.launch {
            while (_state.value.timerSecondsRemaining > 0 && _state.value.isTimerRunning) {
                kotlinx.coroutines.delay(1000L)
                if (_state.value.isTimerRunning) {
                    val rem = _state.value.timerSecondsRemaining - 1
                    if (rem <= 0) {
                        _state.value = _state.value.copy(
                            timerSecondsRemaining = 0,
                            isTimerRunning = false,
                            isTimerCompleted = true
                        )
                    } else {
                        _state.value = _state.value.copy(timerSecondsRemaining = rem)
                    }
                }
            }
        }
    }

    fun pauseStepTimer() {
        _state.value = _state.value.copy(isTimerRunning = false)
    }

    fun resumeStepTimer() {
        if (_state.value.timerSecondsRemaining <= 0) return
        _state.value = _state.value.copy(isTimerRunning = true)
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (_state.value.timerSecondsRemaining > 0 && _state.value.isTimerRunning) {
                kotlinx.coroutines.delay(1000L)
                if (_state.value.isTimerRunning) {
                    val rem = _state.value.timerSecondsRemaining - 1
                    if (rem <= 0) {
                        _state.value = _state.value.copy(
                            timerSecondsRemaining = 0,
                            isTimerRunning = false,
                            isTimerCompleted = true
                        )
                    } else {
                        _state.value = _state.value.copy(timerSecondsRemaining = rem)
                    }
                }
            }
        }
    }

    fun resetStepTimer() {
        timerJob?.cancel()
        _state.value = _state.value.copy(
            timerSecondsRemaining = 0,
            timerTotalSeconds = 0,
            isTimerRunning = false,
            activeTimerStepNumber = null,
            isTimerCompleted = false
        )
    }

    fun logRecipeCalories(
        recipe: com.example.fitlocket.data.model.Recipe,
        multiplier: Float = 1.0f,
        mealType: String = "LUNCH"
    ) {
        val userId = _state.value.selectedMemberId
        if (userId <= 0) return
        val scaledCalories = com.example.fitlocket.utils.PortionScaler.scaleCalories(
            if (recipe.totalCalories > 0.0) recipe.totalCalories else 350.0,
            multiplier
        )
        viewModelScope.launch(Dispatchers.IO) {
            try {
                repository.insertCalorieEntry(
                    com.example.fitlocket.data.model.CalorieEntry(
                        userId = userId,
                        amountCalories = scaledCalories,
                        description = "Công thức: ${recipe.title} (${com.example.fitlocket.utils.PortionScaler.formatQuantity(multiplier.toDouble())}x)",
                        mealType = mealType
                    )
                )
                _state.value = _state.value.copy(
                    calorieLogSuccessMessage = "Đã thêm ${scaledCalories} kcal (${recipe.title}) vào Nhật ký Calo!"
                )
            } catch (e: Exception) {
                android.util.Log.e("AiViewModel", "Lỗi khi lưu calo công thức", e)
            }
        }
    }

    fun clearCalorieLogSuccessMessage() {
        _state.value = _state.value.copy(calorieLogSuccessMessage = null)
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
        streamingJob?.cancel()
    }
}

// ========================================================================
//  PACKAGE-LEVEL HELPERS (reused by WorkoutViewModel for survey flow)
// ========================================================================

/**
 * Phân tích khối JSON đề xuất bài tập từ phản hồi của AI.
 * Trả về (text_sạch, danh_sách_bài_tập_hoặc_null).
 *
 * Định dạng JSON ở cuối phản hồi:
 * {"action":"suggest_workout","exercises":[...]}
 */
fun parseExercisesFromJsonArray(arr: org.json.JSONArray?): List<ParsedExercise> {
    if (arr == null) return emptyList()
    val exercises = mutableListOf<ParsedExercise>()
    for (i in 0 until arr.length()) {
        val obj = arr.getJSONObject(i)
        exercises.add(
            ParsedExercise(
                name = obj.optString("name", "Bài tập"),
                sets = obj.optInt("sets", 3),
                reps = if (obj.isNull("reps")) null else obj.optInt("reps", -1).let { if (it < 0) null else it },
                durationSeconds = if (obj.isNull("durationSeconds")) null else obj.optInt("durationSeconds", -1).let { if (it < 0) null else it },
                restSeconds = obj.optInt("restSeconds", 60),
                notes = obj.optString("notes", ""),
                weightKg = if (obj.isNull("weightKg")) null else obj.optDouble("weightKg", -1.0).let { if (it < 0) null else it },
                emoji = obj.optString("emoji", "💪"),
                muscleGroupEmoji = obj.optString("muscleGroupEmoji", "💪")
            )
        )
    }
    return exercises
}

fun parseSuggestedWorkoutFromText(text: String): Pair<String, ParsedSuggestion?> {
    if (text.isBlank()) return text to null

    // 1. Dùng regex để tìm action gợi ý bài tập trong chuỗi (chấp nhận khoảng trắng xung quanh dấu hai chấm)
    val regex = "\"action\"\\s*:\\s*\"(suggest_workout|suggest_weekly_workout)\"".toRegex()
    val matchResult = regex.find(text) ?: return text to null

    val actionType = matchResult.groupValues[1]
    val jsonStart = matchResult.range.first

    // 2. Tìm dấu { mở đầu của đối tượng JSON chứa action này (lùi về phía trước)
    val braceStart = text.lastIndexOf('{', jsonStart)
    if (braceStart < 0) return text to null

    // 3. Tìm dấu } kết thúc khớp với dấu {
    var braceEnd = -1
    var openBracesCount = 0
    for (i in braceStart until text.length) {
        if (text[i] == '{') {
            openBracesCount++
        } else if (text[i] == '}') {
            openBracesCount--
            if (openBracesCount == 0) {
                braceEnd = i
                break
            }
        }
    }

    // Nếu không tìm thấy dấu } kết thúc khớp (có thể do bị cắt cụt ở cuối)
    // vẫn loại bỏ phần JSON dở dang này khỏi giao diện hiển thị
    val introRegex = "(?i)(dưới đây là|đây là|sau đây là|dưới đây là chi tiết|đây là chi tiết)\\s+(lịch tập|lịch trình|bài tập|danh sách bài tập|khối json|json|lịch tuần|lộ trình|chi tiết lịch tập)\\s*(mới|tuần mới|chi tiết)?\\s*(cho bạn|của bạn|dưới đây)?\\s*[:\\-\\s]*$".toRegex()

    if (braceEnd < 0) {
        var cleanText = text.substring(0, braceStart).trimEnd()
        cleanText = cleanText.replace(introRegex, "").trim()
        return cleanText to null
    }

    // Lấy khối JSON và tách phần chữ giải thích
    val jsonStr = text.substring(braceStart, braceEnd + 1)
    var cleanText = (text.substring(0, braceStart).trimEnd() + "\n" + text.substring(braceEnd + 1).trimEnd()).trim()
    cleanText = cleanText.replace(introRegex, "").trim()

    return try {
        val json = JSONObject(jsonStr)
        if (actionType == "suggest_workout") {
            val exercisesArr = json.optJSONArray("exercises")
            val exercises = parseExercisesFromJsonArray(exercisesArr)
            cleanText to ParsedSuggestion(singleDayExercises = exercises)
        } else {
            val daysArr = json.optJSONArray("days")
            val weeklyMap = mutableMapOf<Int, List<ParsedExercise>>()
            if (daysArr != null) {
                for (i in 0 until daysArr.length()) {
                    val dayObj = daysArr.getJSONObject(i)
                    val dayIndex = dayObj.optInt("dayIndex", -1)
                    val exercisesArr = dayObj.optJSONArray("exercises")
                    val exercises = parseExercisesFromJsonArray(exercisesArr)
                    if (dayIndex in 0..6) {
                        weeklyMap[dayIndex] = exercises
                    }
                }
            }
            cleanText to ParsedSuggestion(weeklyWorkouts = weeklyMap)
        }
    } catch (e: Exception) {
        android.util.Log.e("AiParser", "Failed to parse JSON: $jsonStr", e)
        // Nếu parse thất bại, vẫn trả về cleanText để ẩn JSON lỗi khỏi giao diện người dùng
        cleanText to null
    }
}
