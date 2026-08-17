package com.example.fitlocket.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.fitlocket.data.database.AppDatabase
import com.example.fitlocket.data.model.CalorieEntry
import com.example.fitlocket.data.model.MealPreset
import com.example.fitlocket.data.model.Recipe
import com.example.fitlocket.data.model.WeightMetric
import com.example.fitlocket.data.repository.FirestoreRepository
import com.example.fitlocket.data.repository.FitRepository
import com.example.fitlocket.utils.PortionScaler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*

data class CalorieUiState(
    val todayCaloriesIn: Int = 0,          // Calo nạp vào hôm nay
    val todayCaloriesBurned: Int = 0,      // Calo đốt cháy (từ bước chân)
    val dailyGoal: Int = 2200,             // Mục tiêu calo mỗi ngày
    val todayEntries: List<CalorieEntry> = emptyList(),
    val latestBmr: Double? = null,         // BMR gần nhất từ cân
    val weeklyData: Map<String, Int> = emptyMap(), // 7 ngày gần nhất: "T2" -> 1800
    val mealPresets: List<MealPreset> = emptyList(), // Món ăn yêu thích
    val isGoalReached: Boolean = false,
    val progressPercent: Float = 0f,       // 0f..1f
    val isLoading: Boolean = false
)

class CalorieViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: FitRepository
    private val firestoreRepo = FirestoreRepository()

    private val _uiState = MutableStateFlow(CalorieUiState())
    val uiState: StateFlow<CalorieUiState> = _uiState.asStateFlow()

    private var currentUserId: Int = 0

    init {
        val dao = AppDatabase.getDatabase(application).fitDao()
        repository = FitRepository(dao)
    }

    /** Tải dữ liệu calo cho userId. */
    fun loadData(userId: Int, stepsCalories: Int = 0) {
        if (userId <= 0) return
        currentUserId = userId
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)

            // Đọc mục tiêu calo từ User entity
            val user = withContext(Dispatchers.IO) {
                repository.getUserById(userId).firstOrNull()
            }
            val goalCalories = user?.dailyCalorieGoal ?: 2200

            // Đọc BMR gần nhất từ WeightMetric
            val latestBmr = withContext(Dispatchers.IO) {
                val allMetrics = repository.getWeightMetricsByUserId(userId).firstOrNull() ?: emptyList()
                allMetrics.firstOrNull { it.bmr > 0 }?.bmr
            }

            // Đọc entries hôm nay
            val (startOfDay, endOfDay) = getTodayRange()
            repository.getCalorieEntriesForDay(userId, startOfDay, endOfDay).collect { entries ->
                val totalIn = entries.sumOf { it.amountCalories }
                val progress = if (goalCalories > 0) (totalIn.toFloat() / goalCalories) else 0f
                _uiState.value = _uiState.value.copy(
                    todayCaloriesIn = totalIn,
                    todayCaloriesBurned = stepsCalories,
                    dailyGoal = goalCalories,
                    todayEntries = entries,
                    latestBmr = latestBmr,
                    isGoalReached = totalIn >= goalCalories,
                    progressPercent = progress.let { if (it.isNaN() || it.isInfinite()) 0f else it.coerceIn(0f, 1f) },
                    isLoading = false
                )
            }
        }
    }

    /** Tải danh sách món ăn yêu thích. */
    fun loadMealPresets(userId: Int) {
        if (userId <= 0) return
        viewModelScope.launch {
            repository.getMealPresetsByUserId(userId).collect { presets ->
                _uiState.value = _uiState.value.copy(mealPresets = presets)
            }
        }
    }

    /** Thêm một món ăn yêu thích mới. */
    fun saveMealPreset(name: String, calories: Int, mealType: String, emoji: String = "🍽️") {
        if (currentUserId <= 0 || calories <= 0 || name.isBlank()) return
        viewModelScope.launch {
            val presets = _uiState.value.mealPresets
            val nextOrder = (presets.maxOfOrNull { it.sortOrder } ?: 0) + 1
            val preset = MealPreset(
                userId = currentUserId,
                name = name.trim(),
                calories = calories,
                mealType = mealType,
                emoji = emoji,
                sortOrder = nextOrder
            )
            withContext(Dispatchers.IO) {
                repository.insertMealPreset(preset)
            }
            // Push lên Firestore
            try { firestoreRepo.pushMealPreset(preset) } catch (e: Exception) { android.util.Log.e("CalorieVM", "pushMealPreset failed", e) }
        }
    }

    /** Cập nhật emoji của món ăn yêu thích. */
    fun updatePresetEmoji(preset: MealPreset, newEmoji: String) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                repository.insertMealPreset(preset.copy(emoji = newEmoji))
            }
        }
    }

    /** Xoá một món ăn yêu thích. */
    fun deleteMealPreset(preset: MealPreset) {
        viewModelScope.launch {
            repository.deleteMealPreset(preset)
            try { firestoreRepo.deleteMealPreset(preset) } catch (e: Exception) { android.util.Log.e("CalorieVM", "deleteMealPreset failed", e) }
        }
    }

    /** Thêm calo từ preset và nếu muốn cập nhật preset. */
    fun addFromPreset(preset: MealPreset, saveAsPreset: Boolean = false) {
        addCalorieEntry(preset.calories, preset.name, preset.mealType)
    }

    /** Tải dữ liệu 7 ngày gần nhất cho biểu đồ — single batch query thay vì 7 sequential queries. */
    fun loadWeeklyData(userId: Int) {
        if (userId <= 0) return
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val cal = Calendar.getInstance()

            // Tính start của 7 ngày trước
            cal.add(Calendar.DAY_OF_YEAR, -6)
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            val weekStart = cal.timeInMillis

            // Fetch tất cả entries trong 7 ngày bằng 1 query
            val allEntries = withContext(Dispatchers.IO) {
                repository.getCalorieEntriesInRange(userId, weekStart, now + 1)
            }

            // Group by ngày
            val weeklyMap = mutableMapOf<String, Int>()
            val todayCal = Calendar.getInstance()
            for (i in 6 downTo 0) {
                todayCal.timeInMillis = now
                todayCal.add(Calendar.DAY_OF_YEAR, -i)
                todayCal.set(Calendar.HOUR_OF_DAY, 0)
                todayCal.set(Calendar.MINUTE, 0)
                todayCal.set(Calendar.SECOND, 0)
                todayCal.set(Calendar.MILLISECOND, 0)
                val startDay = todayCal.timeInMillis
                todayCal.add(Calendar.DAY_OF_YEAR, 1)
                val endDay = todayCal.timeInMillis

                val dayTotal = allEntries
                    .filter { it.timestamp >= startDay && it.timestamp < endDay }
                    .sumOf { it.amountCalories }

                val dayLabel = when (i) {
                    0 -> "Hôm nay"
                    1 -> "Hôm qua"
                    else -> {
                        val dayCal = Calendar.getInstance().apply { timeInMillis = startDay }
                        when (dayCal.get(Calendar.DAY_OF_WEEK)) {
                            Calendar.MONDAY -> "T2"
                            Calendar.TUESDAY -> "T3"
                            Calendar.WEDNESDAY -> "T4"
                            Calendar.THURSDAY -> "T5"
                            Calendar.FRIDAY -> "T6"
                            Calendar.SATURDAY -> "T7"
                            Calendar.SUNDAY -> "CN"
                            else -> "?"
                        }
                    }
                }
                weeklyMap[dayLabel] = dayTotal
            }

            _uiState.value = _uiState.value.copy(weeklyData = weeklyMap)
        }
    }

    /** Thêm một entry calo mới. */
    fun addCalorieEntry(amountCalories: Int, description: String, mealType: String) {
        if (currentUserId <= 0 || amountCalories <= 0) return
        viewModelScope.launch {
            val entry = CalorieEntry(
                userId = currentUserId,
                amountCalories = amountCalories,
                description = description,
                mealType = mealType
            )
            withContext(Dispatchers.IO) {
                repository.insertCalorieEntry(entry)
            }
            // Push lên Firestore
            try { firestoreRepo.pushCalorieEntry(entry) } catch (e: Exception) { android.util.Log.e("CalorieVM", "pushCalorieEntry failed", e) }
        }
    }

    /** Thêm một món ăn đã được tính tỉ lệ portion calo. */
    fun addScaledRecipeEntry(recipe: Recipe, targetCalories: Double, mealType: String = "LUNCH") {
        if (currentUserId <= 0 || targetCalories <= 0 || recipe.baseCalories <= 0) return
        val scaledRecipe = PortionScaler.scaleRecipe(recipe, targetCalories)
        val totalCalInt = scaledRecipe.baseCalories.toInt()
        val desc = "${scaledRecipe.name} (${totalCalInt} kcal)"
        addCalorieEntry(totalCalInt, desc, mealType)
    }

    /** Cập nhật một entry calo (sửa mô tả, calo, loại bữa ăn). */
    fun updateEntry(entry: CalorieEntry) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                repository.updateCalorieEntry(entry)
            }
            try { firestoreRepo.pushCalorieEntry(entry) } catch (e: Exception) { android.util.Log.e("CalorieVM", "pushCalorieEntry (update) failed", e) }
        }
    }

    /** Xoá một entry calo. */
    fun deleteEntry(entry: CalorieEntry) {
        viewModelScope.launch {
            repository.deleteCalorieEntry(entry)
            try { firestoreRepo.deleteCalorieEntry(entry) } catch (e: Exception) { android.util.Log.e("CalorieVM", "deleteCalorieEntry failed", e) }
        }
    }

    /** Cập nhật mục tiêu calo hàng ngày. */
    fun setDailyGoal(goalCalories: Int) {
        val total = _uiState.value.todayCaloriesIn
        val progress = if (goalCalories > 0) (total.toFloat() / goalCalories) else 0f
        _uiState.value = _uiState.value.copy(
            dailyGoal = goalCalories,
            isGoalReached = total >= goalCalories,
            progressPercent = progress.let { if (it.isNaN() || it.isInfinite()) 0f else it.coerceIn(0f, 1f) }
        )
        if (currentUserId > 0) {
            viewModelScope.launch {
                withContext(Dispatchers.IO) {
                    repository.updateDailyCalorieGoal(currentUserId, goalCalories)
                }
            }
        }
    }

    /** Cập nhật calo đốt cháy (từ bước chân). */
    fun updateBurnedCalories(stepsCalories: Int) {
        _uiState.value = _uiState.value.copy(todayCaloriesBurned = stepsCalories)
    }

    // ════════════════════════════════════════════════════════════════
    //  HISTORY: Day / Week / Month
    // ════════════════════════════════════════════════════════════════

    /** State cho màn hình lịch sử — tách biệt với main UI state */
    data class HistoryState(
        val entries: List<CalorieEntry> = emptyList(),
        val totalCalories: Int = 0,
        val averageCalories: Int = 0,
        val dailySummaries: List<DailySummary> = emptyList(), // For week & month
        val isLoading: Boolean = false
    )

    data class DailySummary(
        val dateLabel: String,      // "Th 2, 14/04"
        val timestamp: Long,        // start of day millis
        val totalCalories: Int = 0,
        val entries: List<CalorieEntry> = emptyList()
    )

    private val _historyState = MutableStateFlow(HistoryState())
    val historyState: StateFlow<HistoryState> = _historyState.asStateFlow()

    /** Tải entries cho một ngày cụ thể. */
    fun loadHistoryForDay(userId: Int, dayStart: Long, dayEnd: Long) {
        if (userId <= 0) return
        viewModelScope.launch {
            _historyState.value = _historyState.value.copy(isLoading = true)
            repository.getCalorieEntriesForDay(userId, dayStart, dayEnd).collect { entries ->
                val total = entries.sumOf { it.amountCalories }
                _historyState.value = _historyState.value.copy(
                    entries = entries,
                    totalCalories = total,
                    averageCalories = 0,
                    dailySummaries = emptyList(),
                    isLoading = false
                )
            }
        }
    }

    /** Tải tóm tắt 7 ngày (từ dayEnd lùi về 7 ngày) — single batch query. */
    fun loadHistoryForWeek(userId: Int, endOfWeek: Long) {
        if (userId <= 0) return
        viewModelScope.launch {
            _historyState.value = _historyState.value.copy(isLoading = true)
            val summaries = mutableListOf<DailySummary>()
            val cal = Calendar.getInstance().apply { timeInMillis = endOfWeek }

            // Lùi về đầu tuần (Thứ Hai)
            val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
            val diffToMonday = (dayOfWeek - Calendar.MONDAY + 7) % 7
            cal.add(Calendar.DAY_OF_YEAR, -diffToMonday)
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            val weekStart = cal.timeInMillis

            // Tính weekEnd = weekStart + 7 ngày
            val endCal = Calendar.getInstance().apply { timeInMillis = weekStart }
            endCal.add(Calendar.DAY_OF_YEAR, 7)
            val weekEnd = endCal.timeInMillis

            // Single query for entire week
            val allEntries = withContext(Dispatchers.IO) {
                repository.getCalorieEntriesInRange(userId, weekStart, weekEnd)
            }

            val iterCal = Calendar.getInstance().apply { timeInMillis = weekStart }
            for (i in 0..6) {
                iterCal.set(Calendar.HOUR_OF_DAY, 0)
                iterCal.set(Calendar.MINUTE, 0)
                iterCal.set(Calendar.SECOND, 0)
                iterCal.set(Calendar.MILLISECOND, 0)
                val startDay = iterCal.timeInMillis
                iterCal.add(Calendar.DAY_OF_YEAR, 1)
                val endDay = iterCal.timeInMillis

                val dayNames = listOf("CN", "T2", "T3", "T4", "T5", "T6", "T7")
                val dow = Calendar.getInstance().apply { timeInMillis = startDay }.get(Calendar.DAY_OF_WEEK)
                val dayLabel = "${dayNames.getOrElse(dow - 1) { "?" }}, ${SimpleDateFormat("dd/MM", Locale.getDefault()).format(Date(startDay))}"

                val entries = allEntries.filter { it.timestamp >= startDay && it.timestamp < endDay }
                val total = entries.sumOf { it.amountCalories }
                summaries.add(DailySummary(dateLabel = dayLabel, timestamp = startDay, totalCalories = total, entries = entries))
            }

            val grandTotal = summaries.sumOf { it.totalCalories }
            val avg = if (summaries.isNotEmpty()) grandTotal / summaries.size else 0
            _historyState.value = _historyState.value.copy(
                entries = emptyList(),
                totalCalories = grandTotal,
                averageCalories = avg,
                dailySummaries = summaries,
                isLoading = false
            )
        }
    }

    /** Tải tóm tắt cho một tháng — single batch query thay vì 31 sequential queries. */
    fun loadHistoryForMonth(userId: Int, monthOffset: Int = 0) {
        if (userId <= 0) return
        viewModelScope.launch {
            _historyState.value = _historyState.value.copy(isLoading = true)
            val cal = Calendar.getInstance().apply {
                add(Calendar.MONTH, monthOffset)
                set(Calendar.DAY_OF_MONTH, 1)
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val monthStart = cal.timeInMillis

            cal.add(Calendar.MONTH, 1)
            val monthEnd = cal.timeInMillis

            // Single query for entire month
            val allEntries = withContext(Dispatchers.IO) {
                repository.getCalorieEntriesInRange(userId, monthStart, monthEnd)
            }

            val summaries = mutableListOf<DailySummary>()
            val tempCal = Calendar.getInstance().apply { timeInMillis = monthStart }

            while (tempCal.timeInMillis < monthEnd) {
                val startDay = tempCal.timeInMillis
                tempCal.add(Calendar.DAY_OF_YEAR, 1)
                val endDay = tempCal.timeInMillis

                val dayNames = listOf("CN", "T2", "T3", "T4", "T5", "T6", "T7")
                val dow = Calendar.getInstance().apply { timeInMillis = startDay }.get(Calendar.DAY_OF_WEEK)
                val dayLabel = "${dayNames.getOrElse(dow - 1) { "?" }}, ${SimpleDateFormat("dd/MM", Locale.getDefault()).format(Date(startDay))}"

                // Filter in-memory instead of querying DB again
                val entries = allEntries.filter { it.timestamp >= startDay && it.timestamp < endDay }
                val total = entries.sumOf { it.amountCalories }
                summaries.add(DailySummary(dateLabel = dayLabel, timestamp = startDay, totalCalories = total, entries = entries))
            }

            val grandTotal = summaries.sumOf { it.totalCalories }
            val daysWithData = summaries.count { it.totalCalories > 0 }
            val avg = if (daysWithData > 0) grandTotal / daysWithData else 0
            _historyState.value = _historyState.value.copy(
                entries = emptyList(),
                totalCalories = grandTotal,
                averageCalories = avg,
                dailySummaries = summaries,
                isLoading = false
            )
        }
    }

    fun reset() {
        _uiState.value = CalorieUiState()
    }

    companion object {
        fun getTodayRange(): Pair<Long, Long> {
            val cal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val start = cal.timeInMillis
            cal.add(Calendar.DAY_OF_YEAR, 1)
            val end = cal.timeInMillis
            return Pair(start, end)
        }
    }
}
