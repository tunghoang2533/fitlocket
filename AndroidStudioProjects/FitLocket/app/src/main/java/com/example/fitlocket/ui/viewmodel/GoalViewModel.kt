package com.example.fitlocket.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.fitlocket.data.database.AppDatabase
import com.example.fitlocket.data.model.WeightGoal
import com.example.fitlocket.data.repository.FirestoreRepository
import com.example.fitlocket.data.repository.FitRepository
import com.example.fitlocket.util.WaterGoalBus
import com.example.fitlocket.widget.FitLocketWidget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class GoalUiState(
    val weightGoals: List<WeightGoal> = emptyList(),
    val activeWeightGoal: WeightGoal? = null,
    val isLoading: Boolean = false
)

class GoalViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: FitRepository
    private val firestoreRepo = FirestoreRepository()

    private val _uiState = MutableStateFlow(GoalUiState())
    val uiState: StateFlow<GoalUiState> = _uiState.asStateFlow()

    init {
        val dao = AppDatabase.getDatabase(application).fitDao()
        repository = FitRepository(dao)
    }

    fun loadWeightGoals(userId: Int) {
        viewModelScope.launch {
            repository.getWeightGoalsByUserId(userId).collect { goals ->
                _uiState.update { it.copy(weightGoals = goals) }
            }
        }
    }

    fun loadActiveWeightGoal(userId: Int) {
        viewModelScope.launch {
            val goal = withContext(Dispatchers.IO) {
                repository.getActiveWeightGoal(userId).firstOrNull()
            }
            _uiState.update { it.copy(activeWeightGoal = goal) }
        }
    }

    fun setWeightGoal(userId: Int, targetWeight: Double, startWeight: Double, note: String, targetDate: Long? = null) {
        viewModelScope.launch {
            repository.deactivateAllGoals(userId)
            val goal = WeightGoal(
                userId = userId,
                targetWeight = targetWeight,
                startWeight = startWeight,
                targetDate = targetDate,
                note = note,
                isActive = true
            )
            withContext(Dispatchers.IO) {
                repository.insertWeightGoal(goal)
            }
            // Push lên Firestore
            try { firestoreRepo.pushWeightGoal(goal) } catch (e: Exception) { android.util.Log.e("GoalVM", "pushWeightGoal failed", e) }
            loadActiveWeightGoal(userId)
        }
    }

    fun deleteWeightGoal(goal: WeightGoal) {
        viewModelScope.launch {
            repository.deleteWeightGoal(goal)
            try { firestoreRepo.deleteWeightGoal(goal) } catch (e: Exception) { android.util.Log.e("GoalVM", "deleteWeightGoal failed", e) }
        }
    }

    fun setDailyStepGoal(userId: Int, steps: Int) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                repository.updateDailyStepGoal(userId, steps)
            }
            refreshWidget(userId)
            // Push User lên Firestore
            val updated = withContext(Dispatchers.IO) { repository.getUserById(userId).firstOrNull() }
            updated?.let { try { firestoreRepo.pushUser(it) } catch (e: Exception) { android.util.Log.e("GoalVM", "pushUser stepGoal failed", e) } }
        }
    }

    fun setDailyWaterGoal(userId: Int, waterMl: Int) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                repository.updateDailyWaterGoal(userId, waterMl)
            }
            WaterGoalBus.notifyGoalChanged(userId, waterMl)
            refreshWidget(userId)
            // Push User lên Firestore
            val updated = withContext(Dispatchers.IO) { repository.getUserById(userId).firstOrNull() }
            updated?.let { try { firestoreRepo.pushUser(it) } catch (e: Exception) { android.util.Log.e("GoalVM", "pushUser waterGoal failed", e) } }
        }
    }

    fun checkWorkoutToday(callback: (Boolean) -> Unit) {
        viewModelScope.launch {
            val allUsers = repository.allUsers.firstOrNull() ?: emptyList()
            val userId = allUsers.firstOrNull()?.id ?: return@launch
            if (userId <= 0) { callback(false); return@launch }
            val cal = java.util.Calendar.getInstance()
            cal.set(java.util.Calendar.HOUR_OF_DAY, 0)
            cal.set(java.util.Calendar.MINUTE, 0)
            cal.set(java.util.Calendar.SECOND, 0)
            cal.set(java.util.Calendar.MILLISECOND, 0)
            val startOfDay = cal.timeInMillis
            val count = withContext(Dispatchers.IO) {
                repository.getWorkoutCountSince(userId, startOfDay)
            }
            callback(count > 0)
        }
    }

    private fun refreshWidget(userId: Int) {
        val context = getApplication<android.app.Application>()
        viewModelScope.launch {
            val user = withContext(Dispatchers.IO) {
                repository.getUserById(userId).firstOrNull()
            }
            val now = java.time.Instant.now()
            val startOfDay = now.atZone(java.time.ZoneId.systemDefault())
                .toLocalDate().atStartOfDay(java.time.ZoneId.systemDefault())
                .toInstant().toEpochMilli()
            val endOfDay = startOfDay + 86400000L
            val totalWater = withContext(Dispatchers.IO) {
                repository.getTotalWaterForDay(userId, startOfDay, endOfDay)
            }
            FitLocketWidget.updateWidget(
                context = context,
                steps = 0L,
                waterMl = totalWater,
                weightKg = user?.lastWeight,
                calories = 0,
                maxSteps = user?.dailyStepGoal ?: 10000,
                waterGoalMl = user?.dailyWaterGoalMl ?: 2000
            )
        }
    }
}
