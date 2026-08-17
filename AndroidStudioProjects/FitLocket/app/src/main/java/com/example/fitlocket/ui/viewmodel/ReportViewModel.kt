package com.example.fitlocket.ui.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.fitlocket.data.database.AppDatabase
import com.example.fitlocket.data.health.HealthSyncManager
import com.example.fitlocket.data.model.*
import com.example.fitlocket.data.repository.FitRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.*
import java.time.format.TextStyle
import java.util.Locale

/** Dữ liệu báo cáo tháng. */
data class MonthlyReportData(
    val yearMonth: YearMonth = YearMonth.now(),
    val weightMetrics: List<WeightMetric> = emptyList(),
    val workoutSessions: List<WorkoutSession> = emptyList(),
    val waterEntries: List<WaterEntry> = emptyList(),
    val dailySteps: Map<LocalDate, Long> = emptyMap(),
    val user: User? = null,
    // Computed stats
    val weightStart: Double? = null,
    val weightCurrent: Double? = null,
    val weightAvg: Double? = null,
    val weightMin: Double? = null,
    val weightMax: Double? = null,
    val bmiAvg: Double? = null,
    val fatAvg: Double? = null,
    val totalWorkouts: Int = 0,
    val totalXp: Int = 0,
    val totalWorkoutMinutes: Int = 0,
    val totalWaterMl: Int = 0,
    val avgDailyWaterMl: Int = 0,
    val totalSteps: Long = 0,
    val avgDailySteps: Long = 0,
    val isLoading: Boolean = false
)

class ReportViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: FitRepository
    private val healthSyncManager = HealthSyncManager(application)

    private val _report = MutableStateFlow(MonthlyReportData())
    val report: StateFlow<MonthlyReportData> = _report.asStateFlow()

    init {
        val db = AppDatabase.getDatabase(application)
        repository = FitRepository(db.fitDao())
        loadReport()
    }

    /** Chuyển tháng trước. */
    fun previousMonth() {
        _report.value = _report.value.copy(
            yearMonth = _report.value.yearMonth.minusMonths(1)
        )
        loadReport()
    }

    /** Chuyển tháng sau (không quá tháng hiện tại). */
    fun nextMonth() {
        val next = _report.value.yearMonth.plusMonths(1)
        if (next.isAfter(YearMonth.now())) return
        _report.value = _report.value.copy(yearMonth = next)
        loadReport()
    }

    /** Đặt lại về tháng hiện tại. */
    fun resetToCurrentMonth() {
        _report.value = _report.value.copy(yearMonth = YearMonth.now())
        loadReport()
    }

    /** Tải báo cáo cho tháng đã chọn. */
    fun loadReport() {
        viewModelScope.launch {
            val ym = _report.value.yearMonth
            val startOfMonth = ym.atDay(1).atStartOfDay(ZoneId.systemDefault()).toInstant()
            val endOfMonth = ym.atEndOfMonth().plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant()
            val startMillis = startOfMonth.toEpochMilli()
            val endMillis = endOfMonth.toEpochMilli()

            _report.value = _report.value.copy(isLoading = true)

            // Lấy user đầu tiên
            val users = withContext(Dispatchers.IO) { repository.allUsers.firstOrNull() ?: emptyList() }
            val user = users.firstOrNull()
            val userId = user?.id ?: 0

            if (userId <= 0) {
                _report.value = _report.value.copy(isLoading = false)
                return@launch
            }

            // Fetch dữ liệu song song (parallel) — giảm thời gian chờ
            val (allWeights, allWorkouts, allWater) = coroutineScope {
                val weightsDeferred = async(Dispatchers.IO) {
                    repository.getWeightMetricsByUserId(userId).firstOrNull() ?: emptyList()
                }
                val workoutsDeferred = async(Dispatchers.IO) {
                    repository.getWorkoutSessionsByUserId(userId).firstOrNull() ?: emptyList()
                }
                val waterDeferred = async(Dispatchers.IO) {
                    repository.getAllWaterEntries(userId).firstOrNull() ?: emptyList()
                }
                Triple(weightsDeferred.await(), workoutsDeferred.await(), waterDeferred.await())
            }

            // Filter theo tháng đã chọn
            val monthWeights = allWeights.filter { m ->
                m.timestamp in startMillis until endMillis
            }.sortedBy { it.timestamp }

            val monthWorkouts = allWorkouts.filter { w ->
                w.timestamp in startMillis until endMillis
            }

            val monthWater = allWater.filter { w ->
                w.timestamp in startMillis until endMillis
            }

            // Tính stats
            val weightStart = monthWeights.firstOrNull()?.weight
            val weightCurrent = monthWeights.lastOrNull()?.weight
            val weightAvg = if (monthWeights.isNotEmpty()) {
                val avg = monthWeights.map { it.weight }.average()
                if (avg.isNaN()) null else avg
            } else null
            val weightMin = monthWeights.minOfOrNull { it.weight }
            val weightMax = monthWeights.maxOfOrNull { it.weight }
            val bmiAvg = if (monthWeights.isNotEmpty()) {
                val avg = monthWeights.map { it.bmi }.average()
                if (avg.isNaN()) null else avg
            } else null
            val validFats = monthWeights.filter { it.fatPercentage > 0 }.map { it.fatPercentage }
            val fatAvg = if (validFats.isNotEmpty()) {
                val avg = validFats.average()
                if (avg.isNaN()) null else avg
            } else null

            // Workout stats
            val totalWorkouts = monthWorkouts.size
            val totalXp = monthWorkouts.sumOf { it.xpEarned }
            val totalWorkoutMinutes = monthWorkouts.sumOf { it.durationSeconds } / 60

            // Water stats
            val totalWaterMl = monthWater.sumOf { it.amountMl }
            val daysInMonth = ym.lengthOfMonth()
            val avgDailyWaterMl = if (daysInMonth > 0) totalWaterMl / daysInMonth else 0

            // Steps từ Health Connect
            var totalSteps = 0L
            var avgDailySteps = 0L
            var dailyStepsMap = emptyMap<LocalDate, Long>()

            if (healthSyncManager.isAvailable) {
                try {
                    dailyStepsMap = healthSyncManager.readStepsByDay(startOfMonth, endOfMonth)
                    totalSteps = dailyStepsMap.values.sum()
                    avgDailySteps = if (daysInMonth > 0) totalSteps / daysInMonth else 0
                } catch (e: Exception) {
                    android.util.Log.e("ReportViewModel", "Failed to fetch steps from healthSyncManager", e)
                }
            }

            fun round1Decimal(value: Double?): Double? {
                return value?.let { if (it.isNaN()) null else kotlin.math.round(it * 10) / 10.0 }
            }

            _report.value = MonthlyReportData(
                yearMonth = ym,
                weightMetrics = monthWeights,
                workoutSessions = monthWorkouts,
                waterEntries = monthWater,
                dailySteps = dailyStepsMap,
                user = user,
                weightStart = weightStart,
                weightCurrent = weightCurrent,
                weightAvg = round1Decimal(weightAvg),
                weightMin = round1Decimal(weightMin),
                weightMax = round1Decimal(weightMax),
                bmiAvg = round1Decimal(bmiAvg),
                fatAvg = round1Decimal(fatAvg),
                totalWorkouts = totalWorkouts,
                totalXp = totalXp,
                totalWorkoutMinutes = totalWorkoutMinutes,
                totalWaterMl = totalWaterMl,
                avgDailyWaterMl = avgDailyWaterMl,
                totalSteps = totalSteps,
                avgDailySteps = avgDailySteps,
                isLoading = false
            )
        }
    }

    /** Tên tháng tiếng Việt. */
    fun getMonthName(ym: YearMonth): String {
        return "${ym.month.getDisplayName(TextStyle.FULL, Locale.forLanguageTag("vi"))} ${ym.year}"
    }

    /** Chia sẻ báo cáo dưới dạng ảnh. */
    fun exportReportAsImage(context: Context) {
        val reportData = _report.value
        val userName = reportData.user?.name
        viewModelScope.launch {
            withContext(Dispatchers.Default) {
                com.example.fitlocket.util.ReportExporter.shareAsImage(context, reportData, userName)
            }
        }
    }

    /** Chia sẻ báo cáo dưới dạng PDF. */
    fun exportReportAsPdf(context: Context) {
        val reportData = _report.value
        val userName = reportData.user?.name
        viewModelScope.launch {
            withContext(Dispatchers.Default) {
                com.example.fitlocket.util.ReportExporter.shareAsPdf(context, reportData, userName)
            }
        }
    }
}
