package com.example.fitlocket.ui.viewmodel

import android.app.Application
import androidx.lifecycle.*
import com.example.fitlocket.ble.BodyGender
import com.example.fitlocket.ble.BleScaleManager
import com.example.fitlocket.ble.BleStatus
import com.example.fitlocket.ble.ScaleData
import com.example.fitlocket.data.database.AppDatabase
import com.example.fitlocket.data.health.HealthSyncManager
import com.example.fitlocket.data.model.*
import com.example.fitlocket.data.repository.FitRepository
import com.example.fitlocket.notifications.NotificationHelper
import com.example.fitlocket.widget.FitLocketWidget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

/** Dữ liệu cần xác nhận khi cân nặng bất thường. */
data class PendingWeightConfirmation(
    val metric: WeightMetric,
    val rawWeight: Double,
    val lastWeight: Double?,
    val diff: Double,
    val memberName: String
)

class FitViewModel(application: Application) : AndroidViewModel(application) {
    private lateinit var repository: FitRepository
    private val bleManager = BleScaleManager(application)
    val healthSyncManager = HealthSyncManager(application)

    // ─── Multi-user / Thành viên ───
    lateinit var allUsers: LiveData<List<User>>
    lateinit var currentUser: LiveData<User?>

    private val _selectedUserId = MutableLiveData(0)
    val selectedUserId: LiveData<Int> = _selectedUserId

    lateinit var weightMetrics: LiveData<List<WeightMetric>>
    lateinit var posts: LiveData<List<MediaPost>>
    lateinit var workoutSessions: LiveData<List<WorkoutSession>>

    // Bluetooth Scale Data
    val currentScaleData = bleManager.scaleData.asLiveData()
    val isBleScanning = bleManager.isScanning.asLiveData()
    val bleStatus = bleManager.status.asLiveData()

    // Health Connect state
    private val _healthConnectEnabled = MutableLiveData(false)
    val healthConnectEnabled: LiveData<Boolean> = _healthConnectEnabled

    private val _healthConnectAvailable = MutableLiveData(false)
    val healthConnectAvailable: LiveData<Boolean> = _healthConnectAvailable

    private val _healthSyncMessage = MutableLiveData<String?>()
    val healthSyncMessage: LiveData<String?> = _healthSyncMessage

    // ─── Steps & Activity Tracking ───
    private val _todaySteps = MutableLiveData<Long>(0L)
    val todaySteps: LiveData<Long> = _todaySteps

    private val _weeklySteps = MutableLiveData<Map<java.time.LocalDate, Long>>(emptyMap())
    val weeklySteps: LiveData<Map<java.time.LocalDate, Long>> = _weeklySteps

    private val _stepsCalories = MutableLiveData<Int>(0)
    val stepsCalories: LiveData<Int> = _stepsCalories

    private val _stepsDistance = MutableLiveData<Double>(0.0)
    val stepsDistance: LiveData<Double> = _stepsDistance

    companion object {
        private const val OUTLIER_THRESHOLD = 2.5
    }

    private var lastSavedWeight: Double = 0.0
    private var hasSavedCurrent: Boolean = false
    private val _saveMessage = MutableLiveData<String?>()
    val saveMessage: LiveData<String?> = _saveMessage

    private val _pendingConfirmation = MutableLiveData<PendingWeightConfirmation?>()
    val pendingConfirmation: LiveData<PendingWeightConfirmation?> = _pendingConfirmation

    private var autoStopJob: kotlinx.coroutines.Job? = null

    init {
        val dao = AppDatabase.getDatabase(application).fitDao()
        repository = FitRepository(dao)

        // Kiểm tra Health Connect availability
        _healthConnectAvailable.value = healthSyncManager.isAvailable
        if (healthSyncManager.isAvailable) {
            viewModelScope.launch {
                _healthConnectEnabled.value = healthSyncManager.hasAllPermissions()
            }
        }

        allUsers = repository.allUsers.asLiveData()

        currentUser = MediatorLiveData<User?>().apply {
            var lastId = 0
            var lastUsers = listOf<User>()
            addSource(_selectedUserId) { id ->
                lastId = id
                value = if (id <= 0) null else lastUsers.find { it.id == id }
            }
            addSource(allUsers) { users ->
                lastUsers = users
                value = users.find { it.id == lastId }
            }
        }

        weightMetrics = MediatorLiveData<List<WeightMetric>>().apply {
            var lastId = 0
            var lastAll = listOf<WeightMetric>()
            addSource(_selectedUserId) { id ->
                lastId = id
                value = if (id > 0) lastAll.filter { it.userId == id } else lastAll
            }
            addSource(repository.allWeightMetrics.asLiveData()) { all ->
                lastAll = all
                value = if (lastId > 0) all.filter { it.userId == lastId } else all
            }
        }

        posts = MediatorLiveData<List<MediaPost>>().apply {
            var lastId = 0
            var lastAll = listOf<MediaPost>()
            addSource(_selectedUserId) { id ->
                lastId = id
                value = if (id > 0) lastAll.filter { it.userId == id } else lastAll
            }
            addSource(repository.allPosts.asLiveData()) { all ->
                lastAll = all
                value = if (lastId > 0) all.filter { it.userId == lastId } else all
            }
        }

        workoutSessions = repository.allWorkoutSessions.asLiveData()

        allUsers.observeForever { users ->
            if (_selectedUserId.value == 0 && users.isNotEmpty()) {
                _selectedUserId.value = users.first().id
            }
        }

        currentUser.observeForever { u ->
            u?.let {
                val gender = if (it.gender == "NU") BodyGender.FEMALE else BodyGender.MALE
                bleManager.setUserProfile(
                    heightCm = it.height,
                    age = it.actualAge,
                    gender = gender,
                    neckCm = it.neckCircumference,
                    waistCm = it.waistCircumference,
                    hipCm = it.hipCircumference
                )
            }
        }
    }

    // ─── Database Actions ───

    fun selectUser(userId: Int) {
        _selectedUserId.value = userId
    }

    fun saveUser(user: User) = viewModelScope.launch {
        repository.insertUser(user)
    }

    fun deleteUser(user: User) = viewModelScope.launch {
        val deletedId = user.id
        repository.deleteUser(user)
        if (_selectedUserId.value == deletedId) {
            _selectedUserId.value = 0
        }
    }

    fun addNewMember(
        name: String,
        height: Double,
        age: Int,
        gender: String,
        goal: String = "Cải thiện sức khỏe",
        avatarPath: String? = null,
        neckCircumference: Double? = null,
        waistCircumference: Double? = null,
        hipCircumference: Double? = null
    ) = viewModelScope.launch {
        val trimmedName = name.trim()
        val newUser = User(
            name = trimmedName,
            height = height,
            actualAge = age,
            gender = gender,
            goal = goal.trim().ifEmpty { "Cải thiện sức khỏe" },
            avatar = avatarPath,
            neckCircumference = neckCircumference,
            waistCircumference = waistCircumference,
            hipCircumference = hipCircumference
        )
        repository.insertUser(newUser)
        try {
            val userList = repository.allUsers.first()
            val created = userList.firstOrNull { u ->
                u.name == trimmedName && u.actualAge == age
            }
            if (created != null) {
                _selectedUserId.value = created.id
            }
        } catch (_: Exception) { }
    }

    private suspend fun saveWeightMetricToDb(metric: WeightMetric) {
        repository.insertWeight(metric)
        repository.updateLastWeight(metric.userId, metric.weight)
    }

    fun addPost(imagePath: String, caption: String, type: String, userId: Int = 0) = viewModelScope.launch {
        val newPost = MediaPost(userId = userId, imagePath = imagePath, caption = caption, type = type)
        repository.insertPost(newPost)
    }

    // BLE Scale Actions
    fun startScaleScan() {
        autoStopJob?.cancel()
        autoStopJob = null
        hasSavedCurrent = false
        lastSavedWeight = 0.0
        _saveMessage.value = null
        _pendingConfirmation.value = null
        currentUser.value?.let {
            val gender = if (it.gender == "NU") BodyGender.FEMALE else BodyGender.MALE
            bleManager.setUserProfile(
                heightCm = it.height,
                age = it.actualAge,
                gender = gender,
                neckCm = it.neckCircumference,
                waistCm = it.waistCircumference,
                hipCm = it.hipCircumference
            )
        }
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
        _saveMessage.value = null
        _pendingConfirmation.value = null
        autoStopJob?.cancel()
        autoStopJob = null
    }

    // ================================================================
    //  PERSIST SCALE DATA — với Outlier Detection
    // ================================================================

    /**
     * Lưu chỉ số cân — nếu phát hiện bất thường (chênh > 2.5kg so với lần trước),
     * chuyển sang chế độ chờ xác nhận thay vì lưu ngay.
     */
    fun persistScaleData(data: ScaleData): Boolean {
        val targetUserId = _selectedUserId.value ?: 0
        if (targetUserId <= 0) {
            _saveMessage.value = "⚠️ Vui lòng chọn tài khoản trước khi cân"
            return false
        }
        if (hasSavedCurrent && abs(data.weight - lastSavedWeight) < 0.2) {
            return false
        }

        val metric = buildMetric(targetUserId, data)

        // Kiểm tra outlier so với lần cân trước (sync check nếu có lastWeight trong cache)
        viewModelScope.launch {
            val lastWeight = repository.getLastWeight(targetUserId)
            val diff = lastWeight?.let { data.weight - it }
            val memberName = currentUser.value?.name ?: "Thành viên"

            if (diff != null && abs(diff) >= OUTLIER_THRESHOLD) {
                // Bất thường → chờ xác nhận
                _pendingConfirmation.value = PendingWeightConfirmation(
                    metric = metric,
                    rawWeight = data.weight,
                    lastWeight = lastWeight,
                    diff = diff,
                    memberName = memberName
                )
                // KHÔNG lưu vào DB, chờ user xác nhận
                // Trả false để UI không celebration
                hasSavedCurrent = false
            } else {
                // Bình thường → lưu ngay
                hasSavedCurrent = true
                lastSavedWeight = data.weight
                doSaveWeight(metric, memberName)
            }
        }
        // Trả true nếu có targetUserId hợp lệ (cho phép UI cập nhật)
        return true
    }

    /** User xác nhận lưu với số cân gốc. */
    fun confirmSave() {
        val pending = _pendingConfirmation.value ?: return
        _pendingConfirmation.value = null
        doSaveWeight(pending.metric, pending.memberName)
    }

    /** User chỉnh sửa số cân rồi lưu (vd: trừ đồ đang cầm). */
    fun confirmSaveWithEdit(editedWeight: Double) {
        val pending = _pendingConfirmation.value ?: return
        _pendingConfirmation.value = null
        val editedMetric = pending.metric.copy(weight = editedWeight)
        doSaveWeight(editedMetric, pending.memberName)
    }

    /** User huỷ, không lưu. */
    fun rejectSave() {
        _pendingConfirmation.value = null
        _saveMessage.value = "⚠️ Đã huỷ lưu kết quả cân"
        // Xoá dữ liệu cân hiện tại để UI quay về trạng thái chờ
        bleManager.resetForNewScan()
        hasSavedCurrent = false
        autoStopJob?.cancel()
        autoStopJob = viewModelScope.launch {
            kotlinx.coroutines.delay(2000)
            _saveMessage.value = null
            autoStopJob = null
        }
    }

    // ================================================================
    //  XOÁ LỊCH SỬ CÂN
    // ================================================================

    /** Xoá một lần đo sai trong lịch sử. */
    fun deleteWeightMetric(metric: WeightMetric) {
        viewModelScope.launch {
            repository.deleteWeightMetric(metric)
            _saveMessage.value = "🗑️ Đã xoá lần cân: ${String.format("%.1f", metric.weight)} kg"
            kotlinx.coroutines.delay(2000)
            _saveMessage.value = null
        }
    }

    // ================================================================
    //  HELPERS
    // ================================================================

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
                saveWeightMetricToDb(metric)
                _saveMessage.value = "Đã lưu chỉ số vào tài khoản của $memberName (${metric.weight} kg)"

                // Tự động đồng bộ lên Health Connect nếu đã cấp quyền
                if (healthSyncManager.isAvailable) {
                    syncWeightToHealthConnect(metric)
                }

                // Cập nhật widget với cân nặng mới
                refreshWidget()

                // Kiểm tra và gửi thông báo đạt mục tiêu cân nặng
                checkWeightGoalNotification(metric.userId, metric.weight)
            } catch (e: Exception) {
                _saveMessage.value = "⚠️ Lỗi lưu dữ liệu: ${e.message}"
            }
            kotlinx.coroutines.delay(3000)
            stopScaleScan()
            autoStopJob = null
        }
    }

    private suspend fun checkWeightGoalNotification(userId: Int, currentWeight: Double) {
        try {
            val goal = repository.getActiveWeightGoal(userId).first() ?: return
            if (!goal.isActive) return
            val context = getApplication<android.app.Application>()
            if (NotificationHelper.hasNotifiedGoalToday(context, "weight_goal")) return

            val target = goal.targetWeight
            val start = goal.startWeight
            val isLosing = target < start // Mục tiêu giảm cân

            // Kiểm tra đã đạt mục tiêu chưa (sai số 0.3kg)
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
        } catch (_: Exception) { }
    }

    fun clearSaveMessage() {
        _saveMessage.value = null
    }

    // ─── Weight Goals ───

    fun getWeightGoals(userId: Int, callback: (List<WeightGoal>) -> Unit) {
        viewModelScope.launch {
            repository.getWeightGoalsByUserId(userId).collect { goals ->
                callback(goals)
            }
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
        }
    }

    fun deleteWeightGoal(goal: WeightGoal) {
        viewModelScope.launch {
            repository.deleteWeightGoal(goal)
        }
    }

    /** Lấy mục tiêu cân nặng đang hoạt động (chỉ gọi một lần). */
    fun getActiveWeightGoal(userId: Int, callback: (WeightGoal?) -> Unit) {
        viewModelScope.launch {
            val goal = withContext(Dispatchers.IO) {
                repository.getActiveWeightGoal(userId).first()
            }
            callback(goal)
        }
    }

    /** Cập nhật mục tiêu bước chân hàng ngày. */
    fun setDailyStepGoal(userId: Int, steps: Int) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                repository.updateDailyStepGoal(userId, steps)
            }
        }
    }

    /** Cập nhật mục tiêu nước uống hàng ngày. */
    fun setDailyWaterGoal(userId: Int, waterMl: Int) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                repository.updateDailyWaterGoal(userId, waterMl)
            }
        }
    }

    // ─── Workout Reminder ───

    /** Kiểm tra hôm nay đã tập chưa (cho Admin = user đầu tiên). */
    fun checkWorkoutToday(callback: (Boolean) -> Unit) {
        viewModelScope.launch {
            // Luôn dùng user đầu tiên (Admin), không phải _selectedUserId
            val allUsers = repository.allUsers.first()
            val userId = allUsers.firstOrNull()?.id ?: return@launch
            if (userId <= 0) { callback(false); return@launch }
            val cal = java.util.Calendar.getInstance()
            cal.set(java.util.Calendar.HOUR_OF_DAY, 0)
            cal.set(java.util.Calendar.MINUTE, 0)
            cal.set(java.util.Calendar.SECOND, 0)
            cal.set(java.util.Calendar.MILLISECOND, 0)
            val startOfDay = cal.timeInMillis
            val count = withContext(kotlinx.coroutines.Dispatchers.IO) {
                repository.getWorkoutCountSince(userId, startOfDay)
            }
            callback(count > 0)
        }
    }

    // ====================================================================
    //  HEALTH CONNECT SYNC
    // ====================================================================

    /** Kiểm tra quyền Health Connect và cập nhật trạng thái. */
    fun checkHealthPermissions() {
        viewModelScope.launch {
            _healthConnectAvailable.value = healthSyncManager.isAvailable
            if (healthSyncManager.isAvailable) {
                _healthConnectEnabled.value = healthSyncManager.hasAllPermissions()
            }
        }
    }

    /** Lấy danh sách quyền cần yêu cầu. */
    fun getHealthPermissionsToRequest(): Set<String> {
        return healthSyncManager.getPermissionsToRequest()
    }

    /** Kiểm tra quyền đã được cấp chưa (gọi sau khi user cấp quyền). */
    fun onHealthPermissionsResult() {
        viewModelScope.launch {
            _healthConnectEnabled.value = healthSyncManager.hasAllPermissions()
            if (_healthConnectEnabled.value == true) {
                _healthSyncMessage.value = "✅ Đã kết nối Health Connect thành công!"
            } else {
                _healthSyncMessage.value = "⚠️ Chưa cấp đầy đủ quyền cho Health Connect"
            }
            kotlinx.coroutines.delay(3000)
            _healthSyncMessage.value = null
        }
    }

    /**
     * Đồng bộ chỉ số cân nặng lên Health Connect.
     * Được gọi tự động sau mỗi lần lưu cân nếu user đã cấp quyền.
     */
    private suspend fun syncWeightToHealthConnect(metric: WeightMetric) {
        if (!healthSyncManager.isAvailable) return
        if (!healthSyncManager.hasAllPermissions()) return

        try {
            healthSyncManager.writeBodyComposition(
                weightKg = metric.weight,
                fatPercentage = metric.fatPercentage,
                lbmKg = metric.lbm
            )
        } catch (e: Exception) {
            android.util.Log.e("FitViewModel", "Lỗi sync Health Connect: ${e.message}")
        }
    }

    /** Đọc số bước chân hôm nay từ Health Connect. */
    fun readTodaySteps(callback: (Long) -> Unit) {
        viewModelScope.launch {
            if (!healthSyncManager.isAvailable) {
                callback(0L)
                return@launch
            }
            val steps = healthSyncManager.readTodaySteps()
            callback(steps)
        }
    }

    /** Đọc steps 7 ngày từ Health Connect. */
    fun readWeeklySteps(callback: (Map<java.time.LocalDate, Long>) -> Unit) {
        viewModelScope.launch {
            if (!healthSyncManager.isAvailable) {
                callback(emptyMap())
                return@launch
            }
            val steps = healthSyncManager.readWeeklySteps()
            callback(steps)
        }
    }

    // ====================================================================
    //  STEPS DATA LOADER (cho UI)
    // ====================================================================

    /**
     * Tải dữ liệu bước chân từ Health Connect và cập nhật LiveData.
     * Gọi mỗi khi mở tab Hoạt động hoặc refresh.
     * Tự động điền các ngày thiếu với 0 bước để biểu đồ hiển thị đầy đủ 7 ngày.
     */
    fun loadStepsData() {
        viewModelScope.launch {
            if (!healthSyncManager.isAvailable) {
                refreshWidget()
                return@launch
            }

            // Hiển thị loading indicator trước khi đọc dữ liệu
            val context = getApplication<android.app.Application>()
            FitLocketWidget.setWidgetLoadingState(context, true)

            // Đọc steps hôm nay
            val steps = healthSyncManager.readTodaySteps()
            _todaySteps.value = steps

            // Đọc steps 7 ngày và điền ngày thiếu
            val weekly = healthSyncManager.readWeeklySteps()
            val today = java.time.LocalDate.now()
            val filledWeekly = (0..6).associate { daysAgo ->
                val date = today.minusDays(daysAgo.toLong())
                date to (weekly[date] ?: 0L)
            }
            _weeklySteps.value = filledWeekly

            // Tính calo: ~0.04 calo mỗi bước (trung bình)
            val calories = (steps * 0.04).toInt().coerceAtLeast(0)
            _stepsCalories.value = calories

            // Tính khoảng cách: bước × 0.75m (sải chân trung bình)
            val distanceKm = (steps * 0.75) / 1000.0
            _stepsDistance.value = kotlin.math.round(distanceKm * 100) / 100.0

            refreshWidget()

            // Kiểm tra và gửi thông báo đạt mục tiêu bước chân
            if (steps > 0) {
                val stepGoal = currentUser.value?.dailyStepGoal ?: 10000
                if (steps >= stepGoal) {
                    val context = getApplication<android.app.Application>()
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

    /**
     * Cập nhật Widget màn hình chính với dữ liệu mới nhất.
     */
    fun refreshWidget() {
        val context = getApplication<android.app.Application>()
        val steps = _todaySteps.value ?: 0L
        val weight = currentUser.value?.lastWeight

        // Lấy tổng nước hôm nay từ DB
        viewModelScope.launch {
            val userId = _selectedUserId.value ?: return@launch
            if (userId <= 0) return@launch
            val now = java.time.Instant.now()
            val startOfDay = now.atZone(java.time.ZoneId.systemDefault())
                .toLocalDate().atStartOfDay(java.time.ZoneId.systemDefault())
                .toInstant().toEpochMilli()
            val endOfDay = startOfDay + 86400000L
            val totalWater = withContext(kotlinx.coroutines.Dispatchers.IO) {
                repository.getTotalWaterForDay(userId, startOfDay, endOfDay)
            }

            val calories = _stepsCalories.value ?: 0
            val stepGoal = currentUser.value?.dailyStepGoal ?: 10000
            val waterGoal = currentUser.value?.dailyWaterGoalMl ?: 2000
            FitLocketWidget.updateWidget(
                context = context,
                steps = steps,
                waterMl = totalWater,
                weightKg = weight,
                calories = calories,
                maxSteps = stepGoal,
                waterGoalMl = waterGoal
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        bleManager.disconnect()
    }
}
