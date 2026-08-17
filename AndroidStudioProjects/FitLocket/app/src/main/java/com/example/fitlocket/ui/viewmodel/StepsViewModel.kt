package com.example.fitlocket.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.fitlocket.data.database.AppDatabase
import com.example.fitlocket.data.health.HealthSyncManager
import com.example.fitlocket.data.repository.FitRepository
import com.example.fitlocket.notifications.NotificationHelper
import com.example.fitlocket.widget.FitLocketWidget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

data class StepsUiState(
    val todaySteps: Long = 0L,
    val weeklySteps: Map<LocalDate, Long> = emptyMap(),
    val stepsCalories: Int = 0,
    val stepsDistance: Double = 0.0,
    val isLoading: Boolean = false
)

class StepsViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: FitRepository
    private val healthSyncManager = HealthSyncManager(application)

    private val _uiState = MutableStateFlow(StepsUiState())
    val uiState: StateFlow<StepsUiState> = _uiState.asStateFlow()

    init {
        val dao = AppDatabase.getDatabase(application).fitDao()
        repository = FitRepository(dao)
    }

    fun checkHealthPermissions() {
        viewModelScope.launch {
            if (healthSyncManager.isAvailable) {
                healthSyncManager.hasAllPermissions()
            }
        }
    }

    fun getHealthPermissionsToRequest(): Set<String> {
        return healthSyncManager.getPermissionsToRequest()
    }

    fun onHealthPermissionsResult(callback: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            val enabled = healthSyncManager.hasAllPermissions()
            val message = if (enabled) "✅ Đã kết nối Health Connect thành công!"
                          else "⚠️ Chưa cấp đầy đủ quyền cho Health Connect"
            callback(enabled, message)
        }
    }

    fun readTodaySteps(callback: (Long) -> Unit) {
        viewModelScope.launch {
            if (!healthSyncManager.isAvailable) {
                callback(0L)
                return@launch
            }
            callback(healthSyncManager.readTodaySteps())
        }
    }

    fun readWeeklySteps(callback: (Map<LocalDate, Long>) -> Unit) {
        viewModelScope.launch {
            if (!healthSyncManager.isAvailable) {
                callback(emptyMap())
                return@launch
            }
            callback(healthSyncManager.readWeeklySteps())
        }
    }

    fun loadStepsData(userId: Int) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val context = getApplication<android.app.Application>()
            val prefs = context.getSharedPreferences("fit_locket_mock_steps", android.content.Context.MODE_PRIVATE)
            val today = LocalDate.now()

            val manualStepsToday = prefs.getLong("steps_${userId}_$today", 0L)

            val hasPermission = healthSyncManager.hasStepsReadPermission()
            val steps: Long
            val filledWeekly: Map<LocalDate, Long>

            if (healthSyncManager.isAvailable && hasPermission) {
                val hcSteps = healthSyncManager.readTodaySteps()
                steps = if (hcSteps > 0) hcSteps else manualStepsToday

                val hcWeekly = healthSyncManager.readWeeklySteps()
                filledWeekly = (0..6).associate { daysAgo ->
                    val date = today.minusDays(daysAgo.toLong())
                    date to (hcWeekly[date] ?: prefs.getLong("steps_${userId}_$date", 0L))
                }
            } else {
                steps = manualStepsToday
                filledWeekly = (0..6).associate { daysAgo ->
                    val date = today.minusDays(daysAgo.toLong())
                    date to prefs.getLong("steps_${userId}_$date", 0L)
                }
            }

            FitLocketWidget.setWidgetLoadingState(context, true)

            val calories = (steps * 0.04).toInt().coerceAtLeast(0)
            val distanceKm = kotlin.math.round((steps * 0.75) / 10.0) / 100.0

            _uiState.update { it.copy(
                todaySteps = steps,
                weeklySteps = filledWeekly,
                stepsCalories = calories,
                stepsDistance = distanceKm,
                isLoading = false
            ) }

            // Check step goal notification
            if (steps > 0) {
                val user = withContext(Dispatchers.IO) {
                    repository.getUserById(userId).firstOrNull()
                }
                val stepGoal = user?.dailyStepGoal ?: 10000
                if (steps >= stepGoal) {
                    if (!NotificationHelper.hasNotifiedGoalToday(context, "steps")) {
                        val stepsFormatted = if (steps >= 1000) "${steps / 1000},${(steps % 1000) / 100}K" else "$steps"
                        NotificationHelper.showGoalAchievedNotification(
                            context = context,
                            type = "steps",
                            value = stepsFormatted,
                            message = "Bạn đã đi $stepsFormatted bước hôm nay — tuyệt vời!",
                            notificationId = 2001
                        )
                        NotificationHelper.markGoalNotified(context, "steps")
                    }
                }
            }

            FitLocketWidget.setWidgetLoadingState(context, false)
        }
    }

    fun setManualSteps(userId: Int, steps: Long) {
        viewModelScope.launch {
            val context = getApplication<android.app.Application>()
            val dateStr = LocalDate.now().toString()
            val prefs = context.getSharedPreferences("fit_locket_mock_steps", android.content.Context.MODE_PRIVATE)
            prefs.edit().putLong("steps_${userId}_$dateStr", steps).apply()

            val today = LocalDate.now()
            val calories = (steps * 0.04).toInt().coerceAtLeast(0)
            val distanceKm = kotlin.math.round((steps * 0.75) / 10.0) / 100.0

            _uiState.update { state ->
                val weeklyMap = state.weeklySteps.toMutableMap()
                weeklyMap[today] = steps
                state.copy(
                    todaySteps = steps,
                    weeklySteps = weeklyMap,
                    stepsCalories = calories,
                    stepsDistance = distanceKm
                )
            }

            // Check step goal notification
            if (steps > 0) {
                val user = withContext(Dispatchers.IO) {
                    repository.getUserById(userId).firstOrNull()
                }
                val stepGoal = user?.dailyStepGoal ?: 10000
                if (steps >= stepGoal) {
                    if (!NotificationHelper.hasNotifiedGoalToday(context, "steps")) {
                        val stepsFormatted = if (steps >= 1000) "${steps / 1000},${(steps % 1000) / 100}K" else "$steps"
                        NotificationHelper.showGoalAchievedNotification(
                            context = context,
                            type = "steps",
                            value = stepsFormatted,
                            message = "Bạn đã đi $stepsFormatted bước hôm nay — tuyệt vời!",
                            notificationId = 2001
                        )
                        NotificationHelper.markGoalNotified(context, "steps")
                    }
                }
            }
        }
    }
}
