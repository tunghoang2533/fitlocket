package com.example.fitlocket.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.fitlocket.ble.BodyGender
import com.example.fitlocket.ble.BleScaleManager
import com.example.fitlocket.ble.BleStatus
import com.example.fitlocket.ble.ScaleData
import com.example.fitlocket.data.database.AppDatabase
import com.example.fitlocket.data.health.HealthSyncManager
import com.example.fitlocket.data.model.*
import com.example.fitlocket.data.repository.FirestoreRepository
import com.example.fitlocket.data.repository.FitRepository
import com.example.fitlocket.data.sync.FirebaseSyncManager
import com.example.fitlocket.notifications.NotificationHelper
import com.example.fitlocket.util.WaterGoalBus
import com.example.fitlocket.widget.FitLocketWidget
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

data class FitUiState(
    val allUsers: List<User> = emptyList(),
    val currentUser: User? = null,
    val selectedUserId: Int = 0,
    val weightMetrics: List<WeightMetric> = emptyList(),
    val posts: List<MediaPost> = emptyList(),
    val workoutSessions: List<WorkoutSession> = emptyList(),
    val currentScaleData: ScaleData? = null,
    val isBleScanning: Boolean = false,
    val bleStatus: BleStatus = BleStatus.IDLE,
    val healthConnectEnabled: Boolean = false,
    val healthConnectAvailable: Boolean = false,
    val healthSyncMessage: String? = null,
    val todaySteps: Long = 0L,
    val weeklySteps: Map<java.time.LocalDate, Long> = emptyMap(),
    val stepsCalories: Int = 0,
    val stepsDistance: Double = 0.0,
    val themeMode: String = "SYSTEM",
    val showAppTour: Boolean = false,
    val tourStep: Int = 1,
    val saveMessage: String? = null,
    val pendingConfirmation: PendingWeightConfirmation? = null,
    val isLoading: Boolean = true
)

class FitViewModel(application: Application) : AndroidViewModel(application) {
    private lateinit var repository: FitRepository
    private val bleManager = BleScaleManager(application)
    val healthSyncManager = HealthSyncManager(application)
    private var firebaseSyncManager: FirebaseSyncManager? = null
    private val firestoreRepo = FirestoreRepository()

    private val _uiState = MutableStateFlow(FitUiState())
    val uiState: StateFlow<FitUiState> = _uiState.asStateFlow()

    private val _selectedUserId = MutableStateFlow(0)

    private var lastSavedWeight: Double = 0.0
    private var hasSavedCurrent: Boolean = false
    private var autoStopJob: kotlinx.coroutines.Job? = null

    private val tourPrefs = application.getSharedPreferences("app_tour_prefs", android.content.Context.MODE_PRIVATE)

    companion object {
        private const val OUTLIER_THRESHOLD = 2.5
    }

    init {
        val dao = AppDatabase.getDatabase(application).fitDao()
        repository = FitRepository(dao)

        try {
            firebaseSyncManager = FirebaseSyncManager(repository, viewModelScope, application)
        } catch (e: Exception) {
            android.util.Log.e("FitViewModel", "Failed to initialize FirebaseSyncManager", e)
        }

        _uiState.update { it.copy(
            healthConnectAvailable = healthSyncManager.isAvailable
        ) }

        if (healthSyncManager.isAvailable) {
            viewModelScope.launch {
                val enabled = healthSyncManager.hasAllPermissions()
                _uiState.update { it.copy(healthConnectEnabled = enabled) }
            }
        }

        // Observe users + selected user
        viewModelScope.launch {
            combine(
                repository.allUsers,
                _selectedUserId
            ) { users, selectedId ->
                if (users.isEmpty()) {
                    repository.insertUser(
                        User(name = "Tôi", height = 170.0, actualAge = 25, gender = "NAM", goal = "Cải thiện sức khỏe")
                    )
                }
                val activeUser = users.find { it.id == selectedId } ?: users.firstOrNull()
                if (activeUser != null && _selectedUserId.value != activeUser.id) {
                    _selectedUserId.value = activeUser.id
                }
                Triple(users, activeUser, activeUser?.id ?: selectedId)
            }.collect { (users, current, selectedId) ->
                _uiState.update { it.copy(
                    allUsers = users,
                    currentUser = current,
                    selectedUserId = selectedId,
                    isLoading = false
                ) }
                // Send user profile to BLE when user changes
                current?.let { user ->
                    val gender = if (user.gender == "NU") BodyGender.FEMALE else BodyGender.MALE
                    bleManager.setUserProfile(
                        heightCm = user.height,
                        age = user.actualAge,
                        gender = gender,
                        neckCm = user.neckCircumference,
                        waistCm = user.waistCircumference,
                        hipCm = user.hipCircumference
                    )
                }
            }
        }

        // Observe weight metrics for selected user
        viewModelScope.launch {
            _selectedUserId.collectLatest { userId ->
                if (userId > 0) {
                    repository.getWeightMetricsByUserId(userId).collect { metrics ->
                        _uiState.update { it.copy(weightMetrics = metrics) }
                    }
                }
            }
        }

        // Observe posts for selected user
        viewModelScope.launch {
            _selectedUserId.collectLatest { userId ->
                if (userId > 0) {
                    repository.getPostsByUserId(userId).collect { posts ->
                        _uiState.update { it.copy(posts = posts) }
                    }
                }
            }
        }

        // Observe workout sessions
        viewModelScope.launch {
            repository.allWorkoutSessions.collect { sessions ->
                _uiState.update { it.copy(workoutSessions = sessions) }
            }
        }

        // Observe BLE data
        viewModelScope.launch {
            combine(
                bleManager.scaleData,
                bleManager.isScanning,
                bleManager.status
            ) { data, scanning, status ->
                Triple(data, scanning, status)
            }.collect { (data, scanning, status) ->
                _uiState.update { it.copy(
                    currentScaleData = data,
                    isBleScanning = scanning,
                    bleStatus = status
                ) }
            }
        }

        // Theme
        val prefs = application.getSharedPreferences("fit_locket_theme", android.content.Context.MODE_PRIVATE)
        val themeMode = prefs.getString("theme_mode", "SYSTEM") ?: "SYSTEM"
        _uiState.update { it.copy(themeMode = themeMode) }

        // Tour
        val hasSeenTour = tourPrefs.getBoolean("has_seen_app_tour", false)
        _uiState.update { it.copy(showAppTour = !hasSeenTour, tourStep = 1) }
    }

    // ─── Theme ───
    fun setThemeMode(mode: String) {
        _uiState.update { it.copy(themeMode = mode) }
        val context = getApplication<android.app.Application>()
        val prefs = context.getSharedPreferences("fit_locket_theme", android.content.Context.MODE_PRIVATE)
        prefs.edit().putString("theme_mode", mode).apply()
    }

    // ─── Tour ───
    fun nextTourStep() {
        val current = _uiState.value.tourStep
        if (current < 5) {
            _uiState.update { it.copy(tourStep = current + 1) }
        } else {
            completeTour()
        }
    }

    fun prevTourStep() {
        val current = _uiState.value.tourStep
        if (current > 1) {
            _uiState.update { it.copy(tourStep = current - 1) }
        }
    }

    fun setTourStep(step: Int) {
        _uiState.update { it.copy(tourStep = step) }
    }

    fun skipTour() { completeTour() }

    fun completeTour() {
        _uiState.update { it.copy(showAppTour = false) }
        tourPrefs.edit().putBoolean("has_seen_app_tour", true).apply()
    }

    fun startTour() {
        _uiState.update { it.copy(showAppTour = true, tourStep = 1) }
        tourPrefs.edit().putBoolean("has_seen_app_tour", false).apply()
    }

    // ─── User Management ───
    fun selectUser(userId: Int) {
        _selectedUserId.value = userId
    }

    fun saveUser(user: User) = viewModelScope.launch {
        if (user.id > 0) repository.updateUser(user) else repository.insertUser(user)
        try { firestoreRepo.pushUser(user) } catch (e: Exception) { android.util.Log.e("FitViewModel", "pushUser failed", e) }
    }

    fun deleteUser(user: User) = viewModelScope.launch {
        repository.deleteUser(user)
        if (_selectedUserId.value == user.id) _selectedUserId.value = 0
        // Không xoá data Firestore khi xoá user local để bảo toàn backup
    }

    fun addNewMember(
        name: String, height: Double, age: Int, gender: String,
        goal: String = "Cải thiện sức khỏe", avatarPath: String? = null,
        neckCircumference: Double? = null, waistCircumference: Double? = null,
        hipCircumference: Double? = null, allergies: String? = null,
        medicalConditions: String? = null, dietaryPreferences: String? = null
    ) = viewModelScope.launch {
        val trimmedName = name.trim()
        val newUser = User(
            name = trimmedName, height = height, actualAge = age, gender = gender,
            goal = goal.trim().ifEmpty { "Cải thiện sức khỏe" }, avatar = avatarPath,
            neckCircumference = neckCircumference, waistCircumference = waistCircumference,
            hipCircumference = hipCircumference, allergies = allergies,
            medicalConditions = medicalConditions, dietaryPreferences = dietaryPreferences
        )
        repository.insertUser(newUser)
        try {
            val userList = repository.allUsers.firstOrNull() ?: emptyList()
            val created = userList.firstOrNull { u -> u.name == trimmedName && u.actualAge == age }
            if (created != null) _selectedUserId.value = created.id
        } catch (e: Exception) {
            android.util.Log.e("FitViewModel", "Failed to select newly created user", e)
        }
    }

    fun updateUserHealthProfile(userId: Int, allergies: String?, medicalConditions: String?, dietaryPreferences: String?) =
        viewModelScope.launch {
            repository.updateUserHealthProfile(userId, allergies, medicalConditions, dietaryPreferences)
            val updated = repository.getUserById(userId).firstOrNull()
            updated?.let { try { firestoreRepo.pushUser(it) } catch (e: Exception) { android.util.Log.e("FitViewModel", "pushUser healthProfile failed", e) } }
        }

    fun addPost(imagePath: String, caption: String, type: String, userId: Int = 0) = viewModelScope.launch {
        repository.insertPost(MediaPost(userId = userId, imagePath = imagePath, caption = caption, type = type))
    }

    // ─── BLE Scale ───
    fun startScaleScan() {
        autoStopJob?.cancel(); autoStopJob = null
        hasSavedCurrent = false; lastSavedWeight = 0.0
        _uiState.update { it.copy(saveMessage = null, pendingConfirmation = null) }
        currentUser.value?.let {
            val gender = if (it.gender == "NU") BodyGender.FEMALE else BodyGender.MALE
            bleManager.setUserProfile(
                heightCm = it.height, age = it.actualAge, gender = gender,
                neckCm = it.neckCircumference, waistCm = it.waistCircumference, hipCm = it.hipCircumference
            )
        }
        bleManager.startScanning()
    }

    fun cancelScaleScan() { autoStopJob?.cancel(); autoStopJob = null; bleManager.cancelScanning() }
    fun stopScaleScan() { bleManager.stopScanning() }

    fun closeScaleResults() {
        bleManager.resetForNewScan(); hasSavedCurrent = false; lastSavedWeight = 0.0
        _uiState.update { it.copy(saveMessage = null, pendingConfirmation = null) }
        autoStopJob?.cancel(); autoStopJob = null
    }

    fun persistScaleData(data: ScaleData): Boolean {
        val targetUserId = _uiState.value.selectedUserId
        if (targetUserId <= 0) {
            _uiState.update { it.copy(saveMessage = "⚠️ Vui lòng chọn tài khoản trước khi cân") }
            return false
        }
        if (hasSavedCurrent && abs(data.weight - lastSavedWeight) < 0.2) return false

        val metric = buildMetric(targetUserId, data)
        viewModelScope.launch {
            val lastWeight = repository.getLastWeight(targetUserId)
            val diff = lastWeight?.let { data.weight - it }
            val memberName = _uiState.value.currentUser?.name ?: "Thành viên"

            if (diff != null && abs(diff) >= OUTLIER_THRESHOLD) {
                _uiState.update { it.copy(pendingConfirmation = PendingWeightConfirmation(
                    metric = metric, rawWeight = data.weight, lastWeight = lastWeight, diff = diff, memberName = memberName
                )) }
                hasSavedCurrent = false
            } else {
                hasSavedCurrent = true; lastSavedWeight = data.weight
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
        doSaveWeight(pending.metric.copy(weight = editedWeight), pending.memberName)
    }

    fun rejectSave() {
        _uiState.update { it.copy(pendingConfirmation = null, saveMessage = "⚠️ Đã huỷ lưu kết quả cân") }
        bleManager.resetForNewScan(); hasSavedCurrent = false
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

    fun clearSaveMessage() { _uiState.update { it.copy(saveMessage = null) } }

    private fun buildMetric(userId: Int, data: ScaleData) = WeightMetric(
        userId = userId, weight = data.weight, bmi = data.bmi, fatPercentage = data.fatPercentage,
        fatMass = data.fatMass, skeletalMusclePercentage = data.skeletalMusclePercentage,
        skeletalMuscleMass = data.skeletalMuscleMass, musclePercentage = data.musclePercentage,
        muscleMass = data.muscleMass, waterPercentage = data.waterPercentage, waterMass = data.waterMass,
        visceralFat = data.visceralFat, boneMass = data.boneMass, bmr = data.bmr,
        proteinPercentage = data.proteinPercentage, obesityPercentage = data.obesityPercentage,
        metabolicAge = data.metabolicAge, lbm = data.lbm
    )

    private fun doSaveWeight(metric: WeightMetric, memberName: String) {
        autoStopJob?.cancel()
        autoStopJob = viewModelScope.launch {
            try {
                repository.insertWeight(metric)
                repository.updateLastWeight(metric.userId, metric.weight)
                _uiState.update { it.copy(saveMessage = "Đã lưu chỉ số vào tài khoản của $memberName (${metric.weight} kg)") }
                if (healthSyncManager.isAvailable) syncWeightToHealthConnect(metric)
                refreshWidget()
                checkWeightGoalNotification(metric.userId, metric.weight)
                // Push lên Firestore
                try { firestoreRepo.pushWeightMetric(metric) } catch (e: Exception) { android.util.Log.e("FitViewModel", "pushWeightMetric failed", e) }
                val updatedUser = repository.getUserById(metric.userId).firstOrNull()
                updatedUser?.let { try { firestoreRepo.pushUser(it) } catch (e: Exception) { android.util.Log.e("FitViewModel", "pushUser after weight failed", e) } }
            } catch (e: Exception) {
                _uiState.update { it.copy(saveMessage = "⚠️ Lỗi lưu dữ liệu: ${e.message}") }
            }
            kotlinx.coroutines.delay(3000)
            stopScaleScan(); autoStopJob = null
        }
    }

    private suspend fun syncWeightToHealthConnect(metric: WeightMetric) {
        if (!healthSyncManager.isAvailable || !healthSyncManager.hasAllPermissions()) return
        try {
            healthSyncManager.writeBodyComposition(weightKg = metric.weight, fatPercentage = metric.fatPercentage, lbmKg = metric.lbm)
        } catch (e: Exception) { android.util.Log.e("FitViewModel", "Lỗi sync Health Connect: ${e.message}") }
    }

    private suspend fun checkWeightGoalNotification(userId: Int, currentWeight: Double) {
        try {
            val goal = repository.getActiveWeightGoal(userId).firstOrNull() ?: return
            if (!goal.isActive) return
            val context = getApplication<android.app.Application>()
            if (NotificationHelper.hasNotifiedGoalToday(context, "weight_goal")) return
            val target = goal.targetWeight; val start = goal.startWeight; val isLosing = target < start
            val reached = if (isLosing) currentWeight <= target + 0.3 else currentWeight >= target - 0.3
            if (reached) {
                val direction = if (isLosing) "giảm" else "tăng"
                val achieved = String.format("%.1f", kotlin.math.abs(currentWeight - start))
                NotificationHelper.showGoalAchievedNotification(
                    context = context, type = "weight",
                    value = "${String.format("%.1f", currentWeight)} kg",
                    message = "🎉 Chúc mừng! Bạn đã đạt mục tiêu cân nặng!\n$direction $achieved kg (từ ${String.format("%.1f", start)} kg đến ${String.format("%.1f", currentWeight)} kg)",
                    notificationId = 2003
                )
                NotificationHelper.markGoalNotified(context, "weight_goal")
            }
        } catch (e: Exception) { android.util.Log.e("FitViewModel", "Failed to check weight goal achievement", e) }
    }

    // ─── Weight Goals ───
    fun getWeightGoals(userId: Int, callback: (List<WeightGoal>) -> Unit) {
        viewModelScope.launch {
            val goals = withContext(Dispatchers.IO) {
                repository.getWeightGoalsByUserId(userId).firstOrNull() ?: emptyList()
            }
            callback(goals)
        }
    }

    fun setWeightGoal(userId: Int, targetWeight: Double, startWeight: Double, note: String, targetDate: Long? = null) {
        viewModelScope.launch {
            repository.deactivateAllGoals(userId)
            val goal = WeightGoal(userId = userId, targetWeight = targetWeight, startWeight = startWeight, targetDate = targetDate, note = note, isActive = true)
            withContext(Dispatchers.IO) { repository.insertWeightGoal(goal) }
            try { firestoreRepo.pushWeightGoal(goal) } catch (e: Exception) { android.util.Log.e("FitViewModel", "pushWeightGoal failed", e) }
        }
    }

    fun deleteWeightGoal(goal: WeightGoal) = viewModelScope.launch {
        repository.deleteWeightGoal(goal)
        try { firestoreRepo.deleteWeightGoal(goal) } catch (e: Exception) { android.util.Log.e("FitViewModel", "deleteWeightGoal failed", e) }
    }

    fun getActiveWeightGoal(userId: Int, callback: (WeightGoal?) -> Unit) {
        viewModelScope.launch {
            val goal = withContext(Dispatchers.IO) { repository.getActiveWeightGoal(userId).firstOrNull() }
            callback(goal)
        }
    }

    fun setDailyStepGoal(userId: Int, steps: Int) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { repository.updateDailyStepGoal(userId, steps) }
            refreshWidget()
            val updated = repository.getUserById(userId).firstOrNull()
            updated?.let { try { firestoreRepo.pushUser(it) } catch (e: Exception) { android.util.Log.e("FitViewModel", "pushUser stepGoal failed", e) } }
        }
    }

    fun setDailyWaterGoal(userId: Int, waterMl: Int) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { repository.updateDailyWaterGoal(userId, waterMl) }
            WaterGoalBus.notifyGoalChanged(userId, waterMl); refreshWidget()
            val updated = repository.getUserById(userId).firstOrNull()
            updated?.let { try { firestoreRepo.pushUser(it) } catch (e: Exception) { android.util.Log.e("FitViewModel", "pushUser waterGoal failed", e) } }
        }
    }

    fun checkWorkoutToday(callback: (Boolean) -> Unit) {
        viewModelScope.launch {
            val allUsers = repository.allUsers.firstOrNull() ?: emptyList()
            val userId = allUsers.firstOrNull()?.id ?: return@launch
            if (userId <= 0) { callback(false); return@launch }
            val cal = java.util.Calendar.getInstance()
            cal.set(java.util.Calendar.HOUR_OF_DAY, 0); cal.set(java.util.Calendar.MINUTE, 0)
            cal.set(java.util.Calendar.SECOND, 0); cal.set(java.util.Calendar.MILLISECOND, 0)
            val count = withContext(Dispatchers.IO) { repository.getWorkoutCountSince(userId, cal.timeInMillis) }
            callback(count > 0)
        }
    }

    // ─── Health Connect ───
    fun checkHealthPermissions() {
        viewModelScope.launch {
            _uiState.update { it.copy(healthConnectAvailable = healthSyncManager.isAvailable) }
            if (healthSyncManager.isAvailable) {
                _uiState.update { it.copy(healthConnectEnabled = healthSyncManager.hasAllPermissions()) }
            }
        }
    }

    fun getHealthPermissionsToRequest(): Set<String> = healthSyncManager.getPermissionsToRequest()

    fun onHealthPermissionsResult() {
        viewModelScope.launch {
            val enabled = healthSyncManager.hasAllPermissions()
            _uiState.update { it.copy(
                healthConnectEnabled = enabled,
                healthSyncMessage = if (enabled) "✅ Đã kết nối Health Connect thành công!" else "⚠️ Chưa cấp đầy đủ quyền cho Health Connect"
            ) }
            kotlinx.coroutines.delay(3000)
            _uiState.update { it.copy(healthSyncMessage = null) }
        }
    }

    fun readTodaySteps(callback: (Long) -> Unit) {
        viewModelScope.launch {
            if (!healthSyncManager.isAvailable) { callback(0L); return@launch }
            callback(healthSyncManager.readTodaySteps())
        }
    }

    fun readWeeklySteps(callback: (Map<java.time.LocalDate, Long>) -> Unit) {
        viewModelScope.launch {
            if (!healthSyncManager.isAvailable) { callback(emptyMap()); return@launch }
            callback(healthSyncManager.readWeeklySteps())
        }
    }

    // ─── Steps ───
    fun loadStepsData() {
        viewModelScope.launch {
            val userId = _uiState.value.selectedUserId
            val context = getApplication<android.app.Application>()
            val prefs = context.getSharedPreferences("fit_locket_mock_steps", android.content.Context.MODE_PRIVATE)
            val today = java.time.LocalDate.now()
            val manualStepsToday = prefs.getLong("steps_${userId}_$today", 0L)
            val hasPermission = healthSyncManager.hasStepsReadPermission()

            val steps: Long; val filledWeekly: Map<java.time.LocalDate, Long>
            if (healthSyncManager.isAvailable && hasPermission) {
                val hcSteps = healthSyncManager.readTodaySteps()
                steps = if (hcSteps > 0) hcSteps else manualStepsToday
                val hcWeekly = healthSyncManager.readWeeklySteps()
                filledWeekly = (0..6).associate { d -> today.minusDays(d.toLong()) to (hcWeekly[today.minusDays(d.toLong())] ?: prefs.getLong("steps_${userId}_${today.minusDays(d.toLong())}", 0L)) }
            } else {
                steps = manualStepsToday
                filledWeekly = (0..6).associate { d -> today.minusDays(d.toLong()) to prefs.getLong("steps_${userId}_${today.minusDays(d.toLong())}", 0L) }
            }

            FitLocketWidget.setWidgetLoadingState(context, true)
            val calories = (steps * 0.04).toInt().coerceAtLeast(0)
            val distanceKm = kotlin.math.round((steps * 0.75) / 10.0) / 100.0
            _uiState.update { it.copy(todaySteps = steps, weeklySteps = filledWeekly, stepsCalories = calories, stepsDistance = distanceKm) }
            refreshWidget()

            if (steps > 0) {
                val user = withContext(Dispatchers.IO) { repository.getUserById(userId).firstOrNull() }
                val stepGoal = user?.dailyStepGoal ?: 10000
                if (steps >= stepGoal && !NotificationHelper.hasNotifiedGoalToday(context, "steps")) {
                    val stepsFormatted = if (steps >= 1000) "${steps / 1000},${(steps % 1000) / 100}K" else "$steps"
                    NotificationHelper.showGoalAchievedNotification(context, "steps", stepsFormatted, "Bạn đã đi $stepsFormatted bước hôm nay — tuyệt vời!", 2001)
                    NotificationHelper.markGoalNotified(context, "steps")
                }
            }
            FitLocketWidget.setWidgetLoadingState(context, false)
        }
    }

    fun setManualSteps(userId: Int, steps: Long) {
        viewModelScope.launch {
            val context = getApplication<android.app.Application>()
            val dateStr = java.time.LocalDate.now().toString()
            val prefs = context.getSharedPreferences("fit_locket_mock_steps", android.content.Context.MODE_PRIVATE)
            prefs.edit().putLong("steps_${userId}_$dateStr", steps).apply()

            val today = java.time.LocalDate.now()
            val calories = (steps * 0.04).toInt().coerceAtLeast(0)
            val distanceKm = kotlin.math.round((steps * 0.75) / 10.0) / 100.0
            _uiState.update { state ->
                val weeklyMap = state.weeklySteps.toMutableMap()
                weeklyMap[today] = steps
                state.copy(todaySteps = steps, weeklySteps = weeklyMap, stepsCalories = calories, stepsDistance = distanceKm)
            }
            refreshWidget()

            if (steps > 0) {
                val user = withContext(Dispatchers.IO) { repository.getUserById(userId).firstOrNull() }
                val stepGoal = user?.dailyStepGoal ?: 10000
                if (steps >= stepGoal && !NotificationHelper.hasNotifiedGoalToday(context, "steps")) {
                    val stepsFormatted = if (steps >= 1000) "${steps / 1000},${(steps % 1000) / 100}K" else "$steps"
                    NotificationHelper.showGoalAchievedNotification(context, "steps", stepsFormatted, "Bạn đã đi $stepsFormatted bước hôm nay — tuyệt vời!", 2001)
                    NotificationHelper.markGoalNotified(context, "steps")
                }
            }
        }
    }

    fun refreshWidget() {
        val context = getApplication<android.app.Application>()
        val state = _uiState.value
        viewModelScope.launch {
            val userId = state.selectedUserId
            if (userId <= 0) return@launch
            val now = java.time.Instant.now()
            val startOfDay = now.atZone(java.time.ZoneId.systemDefault()).toLocalDate().atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
            val totalWater = withContext(Dispatchers.IO) { repository.getTotalWaterForDay(userId, startOfDay, startOfDay + 86400000L) }
            val userFromDb = withContext(Dispatchers.IO) { repository.getUserById(userId).firstOrNull() }
            FitLocketWidget.updateWidget(
                context = context, steps = state.todaySteps, waterMl = totalWater,
                weightKg = userFromDb?.lastWeight ?: state.currentUser?.lastWeight,
                calories = state.stepsCalories,
                maxSteps = userFromDb?.dailyStepGoal ?: 10000,
                waterGoalMl = userFromDb?.dailyWaterGoalMl ?: 2000
            )
        }
    }

    fun pauseBleScanning() { bleManager.pauseScanning() }
    fun resumeBleScanning() { bleManager.resumeScanning() }
    fun exportWeightHistory() {
        _uiState.update { it.copy(saveMessage = "📤 Tính năng xuất dữ liệu sắp ra mắt!") }
        viewModelScope.launch { kotlinx.coroutines.delay(2000); _uiState.update { it.copy(saveMessage = null) } }
    }

    // ─── Backward-compatible LiveData accessors ───
    val currentUser: StateFlow<User?> get() = uiState.map { it.currentUser }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val allUsers: StateFlow<List<User>> get() = uiState.map { it.allUsers }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    override fun onCleared() {
        bleManager.disconnect()
        firebaseSyncManager?.stopSync()
        super.onCleared()
    }
}
