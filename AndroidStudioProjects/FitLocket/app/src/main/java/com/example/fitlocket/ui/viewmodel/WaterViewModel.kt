package com.example.fitlocket.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.fitlocket.data.database.AppDatabase
import com.example.fitlocket.data.model.WaterEntry
import com.example.fitlocket.data.repository.FitRepository
import com.example.fitlocket.notifications.NotificationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

data class WaterUiState(
    val todayTotalMl: Int = 0,
    val dailyGoalMl: Int = 2000,     // Mục tiêu mặc định 2L/ngày
    val todayEntries: List<WaterEntry> = emptyList(),
    val isGoalReached: Boolean = false,
    val progressPercent: Float = 0f  // 0f..1f
)

class WaterViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: FitRepository

    private val _uiState = MutableStateFlow(WaterUiState())
    val uiState: StateFlow<WaterUiState> = _uiState.asStateFlow()

    init {
        val dao = AppDatabase.getDatabase(application).fitDao()
        repository = FitRepository(dao)
    }

    /** Tải dữ liệu nước uống hôm nay cho userId, kèm mục tiêu từ User entity. */
    fun loadTodayData(userId: Int) {
        if (userId <= 0) return
        viewModelScope.launch {
            // Đọc mục tiêu nước uống từ User entity
            val user = withContext(Dispatchers.IO) {
                repository.getUserById(userId).first()
            }
            val goalMl = user?.dailyWaterGoalMl ?: 2000
            _uiState.value = _uiState.value.copy(dailyGoalMl = goalMl)

            val (startOfDay, endOfDay) = getTodayRange()
            repository.getWaterEntriesForDay(userId, startOfDay, endOfDay).collect { entries ->
                val total = entries.sumOf { it.amountMl }
                val wasGoalReached = _uiState.value.isGoalReached
                _uiState.value = _uiState.value.copy(
                    todayTotalMl = total,
                    todayEntries = entries,
                    isGoalReached = total >= goalMl,
                    progressPercent = (total.toFloat() / goalMl).coerceIn(0f, 1f)
                )

                // Gửi thông báo khi vừa đạt mục tiêu nước (tránh gửi lại)
                if (total >= goalMl && !wasGoalReached) {
                    val context = getApplication<android.app.Application>()
                    if (!NotificationHelper.hasNotifiedGoalToday(context, "water")) {
                        val waterFormatted = if (total >= 1000) "${total / 1000}L" else "${total}ml"
                        NotificationHelper.showGoalAchievedNotification(
                            context = context,
                            type = "water",
                            value = waterFormatted,
                            message = "Bạn đã uống $waterFormatted nước hôm nay — giữ cơ thể đủ nước nhé!",
                            notificationId = 2002
                        )
                        NotificationHelper.markGoalNotified(context, "water")
                    }
                }
            }
        }
    }

    /** Thêm một lần uống nước. */
    fun addWater(amountMl: Int, userId: Int) {
        if (userId <= 0 || amountMl <= 0) return
        viewModelScope.launch {
            val entry = WaterEntry(userId = userId, amountMl = amountMl)
            withContext(Dispatchers.IO) {
                repository.insertWaterEntry(entry)
            }
        }
    }

    /** Xoá một lần uống. */
    fun deleteEntry(entry: WaterEntry) {
        viewModelScope.launch {
            repository.deleteWaterEntry(entry)
        }
    }

    /** Đổi mục tiêu nước uống (ml/ngày) — cập nhật cả User entity. */
    fun setDailyGoal(goalMl: Int, userId: Int = 0) {
        val total = _uiState.value.todayTotalMl
        _uiState.value = _uiState.value.copy(
            dailyGoalMl = goalMl,
            isGoalReached = total >= goalMl,
            progressPercent = (total.toFloat() / goalMl).coerceIn(0f, 1f)
        )
        // Cập nhật vào User entity nếu có userId
        if (userId > 0) {
            viewModelScope.launch {
                withContext(Dispatchers.IO) {
                    repository.updateDailyWaterGoal(userId, goalMl)
                }
            }
        }
    }

    /** Reset data khi đổi user. */
    fun reset() {
        _uiState.value = WaterUiState()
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
