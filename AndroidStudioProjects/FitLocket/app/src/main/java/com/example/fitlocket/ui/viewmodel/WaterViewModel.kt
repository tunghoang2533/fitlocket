package com.example.fitlocket.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.fitlocket.data.database.AppDatabase
import com.example.fitlocket.data.model.WaterEntry
import com.example.fitlocket.data.repository.FirestoreRepository
import com.example.fitlocket.data.repository.FitRepository
import com.example.fitlocket.notifications.NotificationHelper
import com.example.fitlocket.util.WaterGoalBus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

data class WaterUiState(
    val todayTotalMl: Int = 0,
    val dailyGoalMl: Int = 2000,     // Mục tiêu mặc định 2L/ngày (luôn được ghi đè ngay khi loadTodayData chạy)
    val todayEntries: List<WaterEntry> = emptyList(),
    val isGoalReached: Boolean = false,
    val progressPercent: Float = 0f, // 0f..1f
    val errorMessage: String? = null // Thông tin thông báo lỗi
)

class WaterViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: FitRepository
    private val firestoreRepo = FirestoreRepository()

    private val _uiState = MutableStateFlow(WaterUiState())
    val uiState: StateFlow<WaterUiState> = _uiState.asStateFlow()

    private var currentUserId: Int = 0

    init {
        val dao = AppDatabase.getDatabase(application).fitDao()
        repository = FitRepository(dao)

        // Lắng nghe sự kiện goal thay đổi từ FitViewModel (GoalsScreen)
        viewModelScope.launch {
            WaterGoalBus.events.collect { event ->
                if (event.userId == currentUserId && currentUserId > 0) {
                    // Cập nhật local state ngay lập tức (không cần query DB)
                    _uiState.update { current ->
                        val total = current.todayTotalMl
                        val progress = if (event.newGoalMl > 0) total.toFloat() / event.newGoalMl else 0f
                        current.copy(
                            dailyGoalMl = event.newGoalMl,
                            isGoalReached = total >= event.newGoalMl,
                            progressPercent = progress.let { if (it.isNaN() || it.isInfinite()) 0f else it.coerceIn(0f, 1f) }
                        )
                    }
                }
            }
        }
    }

    /** Xoá thông báo lỗi. */
    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    /** Tải dữ liệu nước uống hôm nay cho userId, kèm mục tiêu từ User entity. */
    fun loadTodayData(userId: Int) {
        if (userId <= 0) {
            _uiState.update { it.copy(errorMessage = "Tài khoản không hợp lệ.") }
            return
        }
        currentUserId = userId
        _uiState.update { it.copy(errorMessage = null) }
        viewModelScope.launch {
            try {
                // Đọc mục tiêu nước uống từ User entity
                val user = withContext(Dispatchers.IO) {
                    repository.getUserById(userId).firstOrNull()
                }
                if (user == null) {
                    _uiState.update { it.copy(errorMessage = "Thành viên không tồn tại trong hệ thống.") }
                    return@launch
                }
                val goalMl = user.dailyWaterGoalMl
                _uiState.update { it.copy(dailyGoalMl = goalMl) }

                val (startOfDay, endOfDay) = getTodayRange()
                repository.getWaterEntriesForDay(userId, startOfDay, endOfDay).collect { entries ->
                    val total = entries.sumOf { it.amountMl }
                    var wasGoalReached = false
                    _uiState.update { current ->
                        wasGoalReached = current.isGoalReached
                        val progress = if (goalMl > 0) total.toFloat() / goalMl else 0f
                        current.copy(
                            todayTotalMl = total,
                            todayEntries = entries,
                            isGoalReached = total >= goalMl,
                            progressPercent = progress.let { if (it.isNaN() || it.isInfinite()) 0f else it.coerceIn(0f, 1f) }
                        )
                    }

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
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = "Lỗi tải dữ liệu: ${e.message}") }
            }
        }
    }

    /** Thêm một lần uống nước. */
    fun addWater(amountMl: Int, userId: Int) {
        if (userId <= 0) {
            _uiState.update { it.copy(errorMessage = "Tài khoản không hợp lệ.") }
            return
        }
        if (amountMl <= 0) {
            _uiState.update { it.copy(errorMessage = "Lượng nước uống phải lớn hơn 0.") }
            return
        }
        _uiState.update { it.copy(errorMessage = null) }
        viewModelScope.launch {
            try {
                val userExists = withContext(Dispatchers.IO) {
                    repository.getUserById(userId).firstOrNull() != null
                }
                if (!userExists) {
                    _uiState.update { it.copy(errorMessage = "Thành viên không tồn tại trong hệ thống.") }
                    return@launch
                }
                val entry = WaterEntry(userId = userId, amountMl = amountMl)
                withContext(Dispatchers.IO) {
                    repository.insertWaterEntry(entry)
                }
                // Push lên Firestore
                try { firestoreRepo.pushWaterEntry(entry) } catch (e: Exception) { android.util.Log.e("WaterVM", "pushWaterEntry failed", e) }
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = "Lỗi lưu dữ liệu: ${e.message}") }
            }
        }
    }

    /** Xoá một lần uống. */
    fun deleteEntry(entry: WaterEntry) {
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    repository.deleteWaterEntry(entry)
                }
                // Xoá khỏi Firestore
                try { firestoreRepo.deleteWaterEntry(entry) } catch (e: Exception) { android.util.Log.e("WaterVM", "deleteWaterEntry failed", e) }
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = "Lỗi xoá dữ liệu: ${e.message}") }
            }
        }
    }

    /**
     * Đổi mục tiêu nước uống (ml/ngày) — cập nhật cả User entity.
     * [userId] bắt buộc phải > 0 để persist xuống DB, nếu không trả về lỗi.
     */
    fun setDailyGoal(goalMl: Int, userId: Int = 0) {
        val targetUserId = if (userId > 0) userId else currentUserId
        if (targetUserId <= 0) {
            _uiState.update { it.copy(errorMessage = "Tài khoản không hợp lệ.") }
            return
        }
        if (goalMl <= 0) {
            _uiState.update { it.copy(errorMessage = "Mục tiêu nước phải lớn hơn 0.") }
            return
        }
        _uiState.update { it.copy(errorMessage = null) }
        viewModelScope.launch {
            try {
                val userExists = withContext(Dispatchers.IO) {
                    repository.getUserById(targetUserId).firstOrNull() != null
                }
                if (!userExists) {
                    _uiState.update { it.copy(errorMessage = "Thành viên không tồn tại trong hệ thống.") }
                    return@launch
                }
                _uiState.update { current ->
                    val total = current.todayTotalMl
                    val progress = if (goalMl > 0) total.toFloat() / goalMl else 0f
                    current.copy(
                        dailyGoalMl = goalMl,
                        isGoalReached = total >= goalMl,
                        progressPercent = progress.let { if (it.isNaN() || it.isInfinite()) 0f else it.coerceIn(0f, 1f) }
                    )
                }
                withContext(Dispatchers.IO) {
                    repository.updateDailyWaterGoal(targetUserId, goalMl)
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(errorMessage = "Lỗi lưu mục tiêu: ${e.message}") }
            }
        }
    }

    /** Reset data khi đổi user. */
    fun reset() {
        _uiState.update { WaterUiState() }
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
