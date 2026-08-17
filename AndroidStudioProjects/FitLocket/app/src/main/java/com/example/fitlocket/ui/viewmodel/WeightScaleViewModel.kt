package com.example.fitlocket.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.fitlocket.ble.BleScaleManager
import com.example.fitlocket.ble.BleStatus
import com.example.fitlocket.ble.ScaleData
import com.example.fitlocket.data.database.AppDatabase
import com.example.fitlocket.data.health.HealthSyncManager
import com.example.fitlocket.data.model.WeightMetric
import com.example.fitlocket.data.repository.FitRepository
import com.example.fitlocket.notifications.NotificationHelper
import com.example.fitlocket.widget.FitLocketWidget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlin.math.abs

data class PendingWeightConfirmation(
    val metric: WeightMetric,
    val rawWeight: Double,
    val lastWeight: Double?,
    val diff: Double,
    val memberName: String
)

data class WeightScaleUiState(
    val scaleData: ScaleData? = null,
    val isBleScanning: Boolean = false,
    val bleStatus: BleStatus = BleStatus.IDLE,
    val saveMessage: String? = null,
    val pendingConfirmation: PendingWeightConfirmation? = null
)

class WeightScaleViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: FitRepository
    val bleManager = BleScaleManager(application)
    private val healthSyncManager = HealthSyncManager(application)

    private val _uiState = MutableStateFlow(WeightScaleUiState())
    val uiState: StateFlow<WeightScaleUiState> = _uiState.asStateFlow()

    private var lastSavedWeight: Double = 0.0
    private var hasSavedCurrent: Boolean = false
    private var autoStopJob: kotlinx.coroutines.Job? = null

    companion object {
        private const val OUTLIER_THRESHOLD = 2.5
    }

    init {
        val dao = AppDatabase.getDatabase(application).fitDao()
        repository = FitRepository(dao)

        viewModelScope.launch {
            combine(
                bleManager.scaleData,
                bleManager.isScanning,
                bleManager.status
            ) { data, scanning, status ->
                Triple(data, scanning, status)
            }.collect { (data, scanning, status) ->
                _uiState.update { it.copy(
                    scaleData = data,
                    isBleScanning = scanning,
                    bleStatus = status
                ) }
            }
        }
    }

    fun startScaleScan(targetUserId: Int, currentUserName: String?) {
        autoStopJob?.cancel()
        autoStopJob = null
        hasSavedCurrent = false
        lastSavedWeight = 0.0
        _uiState.update { it.copy(saveMessage = null, pendingConfirmation = null) }
        bleManager.startScanning()
    }

    fun cancelScaleScan() {
        autoStopJob?.cancel()
        autoStopJob = null
        bleManager.cancelScanning()
    }

    fun stopScaleScan() {
        bleManager.stopScanning()
    }

    fun closeScaleResults() {
        bleManager.resetForNewScan()
        hasSavedCurrent = false
        lastSavedWeight = 0.0
        _uiState.update { it.copy(saveMessage = null, pendingConfirmation = null) }
        autoStopJob?.cancel()
        autoStopJob = null
    }

    fun persistScaleData(data: ScaleData, targetUserId: Int, memberName: String): Boolean {
        if (targetUserId <= 0) {
            _uiState.update { it.copy(saveMessage = "⚠️ Vui lòng chọn tài khoản trước khi cân") }
            return false
        }
        if (hasSavedCurrent && abs(data.weight - lastSavedWeight) < 0.2) {
            return false
        }

        val metric = buildMetric(targetUserId, data)

        viewModelScope.launch {
            val lastWeight = repository.getLastWeight(targetUserId)
            val diff = lastWeight?.let { data.weight - it }

            if (diff != null && abs(diff) >= OUTLIER_THRESHOLD) {
                _uiState.update { it.copy(
                    pendingConfirmation = PendingWeightConfirmation(
                        metric = metric,
                        rawWeight = data.weight,
                        lastWeight = lastWeight,
                        diff = diff,
                        memberName = memberName
                    )
                ) }
                hasSavedCurrent = false
            } else {
                hasSavedCurrent = true
                lastSavedWeight = data.weight
                doSaveWeight(metric, memberName)
            }
        }
        return true
    }

    fun confirmSave() {
        val pending = _uiState.value.pendingConfirmation ?: return
        _uiState.update { it.copy(pendingConfirmation = null) }
        doSaveWeight(pending.metric, pending.memberName)
    }

    fun confirmSaveWithEdit(editedWeight: Double) {
        val pending = _uiState.value.pendingConfirmation ?: return
        _uiState.update { it.copy(pendingConfirmation = null) }
        val editedMetric = pending.metric.copy(weight = editedWeight)
        doSaveWeight(editedMetric, pending.memberName)
    }

    fun rejectSave() {
        _uiState.update { it.copy(pendingConfirmation = null, saveMessage = "⚠️ Đã huỷ lưu kết quả cân") }
        bleManager.resetForNewScan()
        hasSavedCurrent = false
        autoStopJob?.cancel()
        autoStopJob = viewModelScope.launch {
            kotlinx.coroutines.delay(2000)
            _uiState.update { it.copy(saveMessage = null) }
            autoStopJob = null
        }
    }

    fun deleteWeightMetric(metric: WeightMetric) {
        viewModelScope.launch {
            repository.deleteWeightMetric(metric)
            _uiState.update { it.copy(saveMessage = "🗑️ Đã xoá lần cân: ${String.format("%.1f", metric.weight)} kg") }
            kotlinx.coroutines.delay(2000)
            _uiState.update { it.copy(saveMessage = null) }
        }
    }

    fun clearSaveMessage() {
        _uiState.update { it.copy(saveMessage = null) }
    }

    fun pauseBleScanning() {
        bleManager.pauseScanning()
    }

    fun resumeBleScanning() {
        bleManager.resumeScanning()
    }

    private fun buildMetric(userId: Int, data: ScaleData): WeightMetric {
        return WeightMetric(
            userId = userId,
            weight = data.weight,
            bmi = data.bmi,
            fatPercentage = data.fatPercentage,
            fatMass = data.fatMass,
            skeletalMusclePercentage = data.skeletalMusclePercentage,
            skeletalMuscleMass = data.skeletalMuscleMass,
            musclePercentage = data.musclePercentage,
            muscleMass = data.muscleMass,
            waterPercentage = data.waterPercentage,
            waterMass = data.waterMass,
            visceralFat = data.visceralFat,
            boneMass = data.boneMass,
            bmr = data.bmr,
            proteinPercentage = data.proteinPercentage,
            obesityPercentage = data.obesityPercentage,
            metabolicAge = data.metabolicAge,
            lbm = data.lbm
        )
    }

    private fun doSaveWeight(metric: WeightMetric, memberName: String) {
        autoStopJob?.cancel()
        autoStopJob = viewModelScope.launch {
            try {
                repository.insertWeight(metric)
                repository.updateLastWeight(metric.userId, metric.weight)
                _uiState.update { it.copy(saveMessage = "Đã lưu chỉ số vào tài khoản của $memberName (${metric.weight} kg)") }

                if (healthSyncManager.isAvailable && healthSyncManager.hasAllPermissions()) {
                    syncWeightToHealthConnect(metric)
                }

                checkWeightGoalNotification(metric.userId, metric.weight)
            } catch (e: Exception) {
                _uiState.update { it.copy(saveMessage = "⚠️ Lỗi lưu dữ liệu: ${e.message}") }
            }
            kotlinx.coroutines.delay(3000)
            stopScaleScan()
            autoStopJob = null
        }
    }

    private suspend fun syncWeightToHealthConnect(metric: WeightMetric) {
        try {
            healthSyncManager.writeBodyComposition(
                weightKg = metric.weight,
                fatPercentage = metric.fatPercentage,
                lbmKg = metric.lbm
            )
        } catch (e: Exception) {
            android.util.Log.e("WeightScaleVM", "Lỗi sync Health Connect: ${e.message}")
        }
    }

    private suspend fun checkWeightGoalNotification(userId: Int, currentWeight: Double) {
        try {
            val goal = repository.getActiveWeightGoal(userId).firstOrNull() ?: return
            if (!goal.isActive) return
            val context = getApplication<android.app.Application>()
            if (NotificationHelper.hasNotifiedGoalToday(context, "weight_goal")) return

            val target = goal.targetWeight
            val start = goal.startWeight
            val isLosing = target < start

            val reached = if (isLosing) {
                currentWeight <= target + 0.3
            } else {
                currentWeight >= target - 0.3
            }

            if (reached) {
                val direction = if (isLosing) "giảm" else "tăng"
                val achieved = String.format("%.1f", kotlin.math.abs(currentWeight - start))
                val message = buildString {
                    appendLine("🎉 Chúc mừng! Bạn đã đạt mục tiêu cân nặng!")
                    append("$direction $achieved kg (từ ${String.format("%.1f", start)} kg đến ${String.format("%.1f", currentWeight)} kg)")
                }
                NotificationHelper.showGoalAchievedNotification(
                    context = context,
                    type = "weight",
                    value = "${String.format("%.1f", currentWeight)} kg",
                    message = message,
                    notificationId = 2003
                )
                NotificationHelper.markGoalNotified(context, "weight_goal")
            }
        } catch (e: Exception) {
            android.util.Log.e("WeightScaleVM", "Failed to check weight goal achievement", e)
        }
    }

    override fun onCleared() {
        bleManager.disconnect()
        super.onCleared()
    }
}
