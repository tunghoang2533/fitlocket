package com.example.fitlocket.ui.viewmodel

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.fitlocket.data.api.AiAnalysisManager
import com.example.fitlocket.data.database.AppDatabase
import com.example.fitlocket.data.model.*
import com.example.fitlocket.data.repository.FitRepository
import com.example.fitlocket.util.WorkoutSoundManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

// ========================================================================
//  DATA CLASSES
// ========================================================================

/** Trạng thái của Workout Player. */
enum class WorkoutPlayerState {
    IDLE,           // Chưa bắt đầu
    WARMING_UP,     // Đang khởi động
    PLAYING,        // Đang tập
    RESTING,        // Nghỉ giữa hiệp
    PAUSED,         // Tạm dừng
    COOLING_DOWN,   // Đang thư giãn
    COMPLETED       // Hoàn thành
}

/** Một động tác đã parse từ text AI. */
data class ParsedExercise(
    val name: String,
    val sets: Int = 3,
    val reps: Int? = 15,              // null nếu tính theo giây
    val durationSeconds: Int? = null, // null nếu tính theo reps
    val restSeconds: Int = 60,
    val notes: String = "",
    val weightKg: Double? = null,      // Cân nặng (kg) — progressive overload
    val emoji: String = "💪",
    val muscleGroupEmoji: String = "💪",
    val exerciseId: String? = null     // ID từ ExerciseLibrary
)

/** Dữ liệu điều khiển Workout Player. */
data class WorkoutPlayerData(
    val exercises: List<ParsedExercise> = emptyList(),
    val dayIndex: Int? = null,          // Ngày tập nào đang được thực hiện (0=Thứ2, 6=CN)
    val currentExerciseIndex: Int = 0,
    val currentSet: Int = 1,
    val playerState: WorkoutPlayerState = WorkoutPlayerState.IDLE,
    val timerSeconds: Int = 0,            // Đếm ngược (exercise hoặc rest)
    val totalElapsedSeconds: Int = 0,     // Tổng thời gian tập
    val xpEarned: Int = 0,
    val totalSetsCompleted: Int = 0,
    val totalSets: Int = 0,
    val phaseName: String = "",           // Tên phase hiện tại (Warm-up, Tập chính, Cool-down)
    val currentPhase: WorkoutPhase = WorkoutPhase.MAIN,
    val warmupExercises: List<ParsedExercise> = emptyList(),
    val cooldownExercises: List<ParsedExercise> = emptyList()
) {
    val currentExercise: ParsedExercise?
        get() = exercises.getOrNull(currentExerciseIndex)

    val progressFraction: Float
        get() = if (totalSets > 0) totalSetsCompleted.toFloat() / totalSets else 0f

    val isLastExercise: Boolean
        get() = currentExerciseIndex >= exercises.lastIndex

    val nextExerciseName: String
        get() = exercises.getOrNull(currentExerciseIndex + 1)?.name ?: "Kết thúc"
}

enum class WorkoutPhase { WARMUP, MAIN, COOLDOWN }

data class PredefinedDayWorkout(
    val dayName: String,
    val title: String,
    val description: String,
    val isRestDay: Boolean = false,
    val emoji: String,
    val colorLong: Long,
    val exercises: List<ParsedExercise> = emptyList(),
    val warmupExercises: List<ParsedExercise> = emptyList(),
    val cooldownExercises: List<ParsedExercise> = emptyList()
)

/** Các mức nghỉ ngơi. */
enum class RestDuration(val seconds: Int, val label: String) {
    SHORT(30, "30s — Nghỉ nhanh"),
    MEDIUM(60, "60s — Trung bình"),
    LONG(90, "90s — Nghỉ dài"),
    EXTRA(120, "120s — Thêm thời gian")
}

val defaultWeeklyWorkouts = listOf(
    PredefinedDayWorkout(
        dayName = "Thứ hai",
        title = "Chưa thiết lập",
        description = "Ngày nghỉ hoặc chưa có bài tập",
        isRestDay = true,
        emoji = "💪",
        colorLong = 0xFFFFEBEEL,
        exercises = emptyList()
    ),
    PredefinedDayWorkout(
        dayName = "Thứ ba",
        title = "Chưa thiết lập",
        description = "Ngày nghỉ hoặc chưa có bài tập",
        isRestDay = true,
        emoji = "🏋️",
        colorLong = 0xFFE3F2FDL,
        exercises = emptyList()
    ),
    PredefinedDayWorkout(
        dayName = "Thứ tư",
        title = "Chưa thiết lập",
        description = "Ngày nghỉ hoặc chưa có bài tập",
        isRestDay = true,
        emoji = "🧘",
        colorLong = 0xFFE8F5E9L,
        exercises = emptyList()
    ),
    PredefinedDayWorkout(
        dayName = "Thứ năm",
        title = "Chưa thiết lập",
        description = "Ngày nghỉ hoặc chưa có bài tập",
        isRestDay = true,
        emoji = "🔥",
        colorLong = 0xFFFFF3E0L,
        exercises = emptyList()
    ),
    PredefinedDayWorkout(
        dayName = "Thứ sáu",
        title = "Chưa thiết lập",
        description = "Ngày nghỉ hoặc chưa có bài tập",
        isRestDay = true,
        emoji = "🦵",
        colorLong = 0xFFEDE7F6L,
        exercises = emptyList()
    ),
    PredefinedDayWorkout(
        dayName = "Thứ bảy",
        title = "Chưa thiết lập",
        description = "Ngày nghỉ hoặc chưa có bài tập",
        isRestDay = true,
        emoji = "⚡",
        colorLong = 0xFFFFFDE7L,
        exercises = emptyList()
    ),
    PredefinedDayWorkout(
        dayName = "Chủ nhật",
        title = "Chưa thiết lập",
        description = "Ngày nghỉ hoặc chưa có bài tập",
        isRestDay = true,
        emoji = "🛌",
        colorLong = 0xFFECEFF1L,
        exercises = emptyList()
    )
)

/** Trạng thái toàn bộ màn hình Tập luyện. */
data class WorkoutUiState(
    val adminUser: User? = null,
    val playerData: WorkoutPlayerData = WorkoutPlayerData(),
    val weeklyProgress: Float = 0.07f,
    val weeklyWorkouts: List<PredefinedDayWorkout> = emptyList(),
    val selectedRestDuration: RestDuration = RestDuration.MEDIUM, // Tùy chỉnh nghỉ
    val showExerciseLibrary: Boolean = false,                      // Hiển thị kho bài tập
    val showRestPicker: Boolean = false,                           // Hiển thị chọn nghỉ
    val context: Context? = null,
    // ─── Khảo sát sau tập ───
    val showSurveyDialog: Boolean = false,                         // Hiển thị dialog khảo sát
    val surveyDayIndex: Int = -1,                                  // Ngày tập vừa hoàn thành
    val surveyExercises: List<ParsedExercise> = emptyList(),       // Bài tập của ngày đó
    val isSubmittingSurvey: Boolean = false,                       // Đang gửi khảo sát
    val surveyAiResponse: String? = null,                          // Phản hồi từ AI
    val showSurveyResultDialog: Boolean = false,                   // Hiển thị kết quả điều chỉnh
    // ─── Đánh giá thể chất ban đầu ───
    val hasCompletedAssessment: Boolean = false,
    val showAssessmentWizard: Boolean = false,
    val isSubmittingAssessment: Boolean = false,
    val assessmentAiResponse: String? = null,
    val showAssessmentResultDialog: Boolean = false
)

// ========================================================================
//  VIEWMODEL
// ========================================================================

class WorkoutViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: FitRepository
    private val aiManager = AiAnalysisManager()
    private val prefs = application.getSharedPreferences("workout_prefs", Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(WorkoutUiState())
    val state: StateFlow<WorkoutUiState> = _state.asStateFlow()

    private var timerJob: Job? = null
    private var soundInitialized = false

    init {
        val db = AppDatabase.getDatabase(application)
        repository = FitRepository(db.fitDao())
        val hasCompleted = prefs.getBoolean("has_completed_workout_assessment", false)
        _state.value = _state.value.copy(
            context = application,
            hasCompletedAssessment = hasCompleted
        )
        loadMembers()
        loadWorkoutHistory()
        loadWeeklyWorkouts()
    }

    private fun loadMembers() {
        viewModelScope.launch {
            repository.allUsers.collect { users ->
                if (users.isNotEmpty()) {
                    _state.value = _state.value.copy(adminUser = users.first())
                }
            }
        }
    }

    private fun loadWorkoutHistory() {
        viewModelScope.launch {
            repository.allWorkoutSessions.collect { sessions ->
                val startOfWeek = java.time.LocalDate.now()
                    .with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
                    .atStartOfDay(java.time.ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli()
                val workoutsThisWeek = sessions.filter { it.timestamp >= startOfWeek }
                val count = workoutsThisWeek.size
                val progress = (count / 5f).coerceIn(0f, 1f)
                _state.value = _state.value.copy(weeklyProgress = progress)
            }
        }
    }

    fun loadWeeklyWorkouts() {
        viewModelScope.launch {
            repository.getAllCustomWorkoutDays().collect { customDays ->
                val list = withContext(Dispatchers.Default) {
                    val resultList = mutableListOf<PredefinedDayWorkout>()
                    val customMap = customDays.associateBy { it.dayIndex }

                    for (i in 0..6) {
                        val dayDefault = defaultWeeklyWorkouts[i]
                        val customDay = customMap[i]

                        if (customDay != null) {
                            // Đọc từ Room DB
                            val customExs = parseExercisesFromJson(customDay.exercisesJson)
                            if (customExs.isNotEmpty()) {
                                val countText = "${customExs.size} bài tập"
                                val estMinutes = customExs.size * 2 + 3 // + warmup/cooldown
                                resultList.add(
                                    dayDefault.copy(
                                        title = "Lịch tập riêng",
                                        description = "$estMinutes phút · $countText",
                                        isRestDay = false,
                                        exercises = customExs
                                    )
                                )
                            } else {
                                resultList.add(dayDefault)
                            }
                        } else {
                            resultList.add(dayDefault)
                        }
                    }
                    resultList
                }
                _state.value = _state.value.copy(weeklyWorkouts = list)
            }
        }
    }

    /** Chọn thời gian nghỉ. */
    fun selectRestDuration(duration: RestDuration) {
        _state.value = _state.value.copy(selectedRestDuration = duration, showRestPicker = false)
    }

    /** Bật/tắt kho bài tập. */
    fun toggleExerciseLibrary() {
        _state.value = _state.value.copy(showExerciseLibrary = !_state.value.showExerciseLibrary)
    }

    /** Mở/tắt chọn nghỉ. */
    fun toggleRestPicker() {
        _state.value = _state.value.copy(showRestPicker = !_state.value.showRestPicker)
    }

    // ─── Đánh giá thể chất ban đầu ───

    fun startAssessment() {
        _state.value = _state.value.copy(showAssessmentWizard = true)
    }

    fun dismissAssessmentWizard() {
        _state.value = _state.value.copy(showAssessmentWizard = false)
    }

    fun dismissAssessmentResult() {
        _state.value = _state.value.copy(
            showAssessmentResultDialog = false,
            assessmentAiResponse = null,
            isSubmittingAssessment = false
        )
    }

    fun finishAssessment() {
        prefs.edit().putBoolean("has_completed_workout_assessment", true).apply()
        _state.value = _state.value.copy(
            hasCompletedAssessment = true,
            showAssessmentResultDialog = false,
            assessmentAiResponse = null
        )
    }

    fun retakeAssessment() {
        _state.value = _state.value.copy(
            showAssessmentWizard = true,
            hasCompletedAssessment = false
        )
    }

    fun submitAssessment(
        goal: String,
        level: String,
        conditions: List<String>,
        equipment: String
    ) {
        _state.value = _state.value.copy(
            isSubmittingAssessment = true,
            showAssessmentWizard = false,
            showAssessmentResultDialog = true,
            assessmentAiResponse = null
        )

        viewModelScope.launch {
            val user = _state.value.adminUser
            val userWeightText = user?.lastWeight?.let { "$it kg" } ?: "Chưa rõ"
            val userHeightText = user?.height?.let { "$it cm" } ?: "Chưa rõ"
            val userAgeText = user?.actualAge?.let { "$it tuổi" } ?: "Chưa rõ"
            val userGenderText = user?.gender ?: "Chưa rõ"

            val systemPrompt = buildString {
                appendLine("Bạn là một Chuyên gia dinh dưỡng và Huấn luyện viên cá nhân PT AI chuyên nghiệp.")
                appendLine("Hãy thiết kế 1 lịch tập luyện cá nhân hóa hoàn chỉnh trong 7 ngày (từ Thứ hai đến Chủ nhật) cho người tập dựa trên thể trạng và khảo sát sức khỏe thể chất.")
                appendLine()
                appendLine("THÔNG TIN CƠ THỂ NGƯỜI TẬP:")
                appendLine("- Giới tính: $userGenderText")
                appendLine("- Tuổi: $userAgeText")
                appendLine("- Chiều cao: $userHeightText")
                appendLine("- Cân nặng: $userWeightText")
                appendLine()
                appendLine("THÔNG TIN KHẢO SÁT THỂ CHẤT:")
                appendLine("- Mục tiêu tập luyện: $goal")
                appendLine("- Kinh nghiệm/Thể lực: $level")
                if (conditions.isNotEmpty() && !conditions.contains("Bình thường, không chấn thương")) {
                    appendLine("- Tình trạng sức khỏe & hạn chế: ${conditions.joinToString(", ")}")
                } else {
                    appendLine("- Sức khỏe bình thường, không có chấn thương.")
                }
                appendLine("- Dụng cụ tập luyện: $equipment")
                appendLine()
                appendLine("NHIỆM VỤ CỦA BẠN:")
                appendLine("1. Tạo lịch tập luyện tuần (7 ngày) phù hợp nhất với các thông số cơ thể (cân nặng, chiều cao, BMI) và các hạn chế chấn thương của họ.")
                appendLine("   - Ví dụ: Nếu đau khớp gối, tuyệt đối tránh các bài tập bật nhảy như Burpees, Jump Squats và không gánh tạ quá nặng. Hãy ưu tiên các bài tập tác động thấp (low-impact) như Plank, Glute Bridges, Lying Leg Raises, Wall Sit (nếu chịu được) hoặc hít đất nhẹ.")
                appendLine("   - Ví dụ: Nếu đau lưng, tránh các bài tập gập lưng sâu, gánh tạ đòn. Ưu tiên các bài bảo vệ cột sống như Bird Dog, Plank, Superman Hold.")
                appendLine("2. Giải thích chi tiết bằng tiếng Việt, ngắn gọn về lịch tập bạn thiết kế, giải thích vì sao nó phù hợp với cân nặng của họ và tại sao bạn chọn các bài tập này tránh chấn thương cho họ.")
                appendLine("3. Đính kèm khối JSON chứa lịch tập tuần MỚI với định dạng sau ở cuối phản hồi:")
                appendLine("{\"action\":\"suggest_weekly_workout\",\"days\":[{\"dayIndex\":0,\"exercises\":[{\"name\":\"Tên bài tập\",\"sets\":3,\"reps\":12,\"durationSeconds\":null,\"restSeconds\":60,\"notes\":\"Hướng dẫn\",\"emoji\":\"💪\",\"muscleGroupEmoji\":\"🏋️\"}]},{\"dayIndex\":1,\"exercises\":[]}]}")
                appendLine()
                appendLine("⚠️ QUAN TRỌNG:")
                appendLine("- dayIndex chạy từ 0 (Thứ hai) đến 6 (Chủ nhật)")
                appendLine("- Cố gắng thiết lập 3-5 ngày tập chính, các ngày còn lại để trống exercises: [] để làm ngày nghỉ phục hồi (Rest Day) giúp cơ phục hồi.")
                appendLine("- reps=null nếu tính theo giây, durationSeconds=null nếu tính theo lần")
                appendLine("- JSON phải luôn ở cuối phản hồi, trên một dòng riêng")
            }

            val userRequest = "Hãy lập lịch tập luyện 7 ngày phù hợp với các khảo sát và thể trạng cơ thể của tôi."

            aiManager.generateWorkoutFromSurveyStreaming(
                userRequest = userRequest,
                currentWorkoutsText = "",
                userPrompt = systemPrompt,
                onChunk = { chunk ->
                    val current = _state.value.assessmentAiResponse ?: ""
                    _state.value = _state.value.copy(assessmentAiResponse = current + chunk)
                },
                onComplete = { fullText ->
                    val (cleanText, suggestion) = parseSuggestedWorkoutFromText(fullText)
                    val finalText = if (cleanText.isNotBlank()) cleanText else fullText
                    _state.value = _state.value.copy(assessmentAiResponse = finalText)

                    if (suggestion?.weeklyWorkouts != null && suggestion.weeklyWorkouts.isNotEmpty()) {
                        viewModelScope.launch {
                            withContext(Dispatchers.IO) {
                                suggestion.weeklyWorkouts.forEach { (dayIndex, exercises) ->
                                    val json = exercisesToJson(exercises)
                                    repository.upsertCustomWorkoutDay(
                                        CustomWorkoutDay(dayIndex = dayIndex, exercisesJson = json)
                                    )
                                }
                            }
                            loadWeeklyWorkouts()
                        }
                    }
                    _state.value = _state.value.copy(isSubmittingAssessment = false)
                },
                onError = { error ->
                    _state.value = _state.value.copy(
                        assessmentAiResponse = "❌ $error",
                        isSubmittingAssessment = false
                    )
                }
            )
        }
    }

    // ─── Room DB (thay SharedPreferences) ───

    fun saveCustomWorkout(dayIndex: Int, exercises: List<ParsedExercise>) {
        if (dayIndex < 0 || dayIndex > 6) return
        viewModelScope.launch {
            val json = exercisesToJson(exercises)
            withContext(Dispatchers.IO) {
                repository.upsertCustomWorkoutDay(
                    CustomWorkoutDay(dayIndex = dayIndex, exercisesJson = json)
                )
            }
            loadWeeklyWorkouts()
        }
    }

    fun resetWorkoutToDefault(dayIndex: Int) {
        if (dayIndex < 0 || dayIndex > 6) return
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                repository.deleteCustomWorkoutDay(dayIndex)
            }
            loadWeeklyWorkouts()
        }
    }

    /** Thêm bài tập từ thư viện vào danh sách. */
    fun addExerciseFromLibrary(dayIndex: Int, exerciseInfo: ExerciseInfo) {
        viewModelScope.launch {
            val day = _state.value.weeklyWorkouts.getOrNull(dayIndex) ?: return@launch
            val newEx = ParsedExercise(
                name = exerciseInfo.name,
                sets = exerciseInfo.defaultSets,
                reps = exerciseInfo.defaultReps,
                durationSeconds = exerciseInfo.defaultDurationSeconds,
                restSeconds = exerciseInfo.defaultRestSeconds,
                emoji = exerciseInfo.emoji,
                muscleGroupEmoji = exerciseInfo.muscleGroup.emoji,
                exerciseId = exerciseInfo.id
            )
            val updatedExercises = day.exercises + newEx
            saveCustomWorkout(dayIndex, updatedExercises)
        }
    }

    /** Điều chỉnh cân nặng cho bài tập (progressive overload). */
    fun updateExerciseWeight(dayIndex: Int, exerciseIndex: Int, weightKg: Double) {
        viewModelScope.launch {
            val day = _state.value.weeklyWorkouts.getOrNull(dayIndex) ?: return@launch
            val ex = day.exercises.getOrNull(exerciseIndex) ?: return@launch
            val updated = day.exercises.toMutableList().apply {
                this[exerciseIndex] = ex.copy(weightKg = weightKg)
            }
            saveCustomWorkout(dayIndex, updated)
        }
    }

    // ─── Bắt đầu bài tập ───

    fun startPredefinedWorkout(day: PredefinedDayWorkout, dayIndex: Int = -1) {
        val allExercises = day.exercises
        if (allExercises.isEmpty()) return

        val warmup = day.warmupExercises.ifEmpty {
            listOf(
                ParsedExercise("Xoay khớp vai", 1, null, 30, 5, emoji = "🔄"),
                ParsedExercise("Nhảy dang tay chân", 1, null, 20, 5, emoji = "🤸")
            )
        }
        val cooldown = day.cooldownExercises.ifEmpty {
            listOf(
                ParsedExercise("Giãn cơ vai", 1, null, 30, 5, emoji = "🧘"),
                ParsedExercise("Hít thở sâu", 1, null, 20, 5, emoji = "🧘")
            )
        }

        val restSec = _state.value.selectedRestDuration.seconds
        val exercisesWithRest = allExercises.map { it.copy(restSeconds = restSec) }

        // Tính tổng sets: warmup (1 set mỗi bài) + main + cooldown (1 set mỗi bài)
        val warmupSets = warmup.size
        val mainSets = exercisesWithRest.sumOf { it.sets }
        val cooldownSets = cooldown.size
        val totalSets = warmupSets + mainSets + cooldownSets

        // Khởi tạo sound
        initSound()

        _state.value = _state.value.copy(
            playerData = WorkoutPlayerData(
                exercises = exercisesWithRest,
                dayIndex = dayIndex,
                currentExerciseIndex = 0,
                currentSet = 1,
                playerState = WorkoutPlayerState.WARMING_UP,
                totalElapsedSeconds = 0,
                xpEarned = 0,
                totalSetsCompleted = 0,
                totalSets = totalSets,
                phaseName = "🔥 KHỞI ĐỘNG",
                currentPhase = WorkoutPhase.WARMUP,
                warmupExercises = warmup,
                cooldownExercises = cooldown
            )
        )
        // Bắt đầu với bài warmup đầu tiên
        val firstWarmup = warmup.first()
        startPhaseTimer(firstWarmup, phase = WorkoutPhase.WARMUP, index = 0)
    }

    /** Bắt đầu bài tập từ danh sách exercises (giữ nguyên, không warmup). */
    fun startPredefinedWorkout(exercises: List<ParsedExercise>) {
        if (exercises.isEmpty()) return
        val restSec = _state.value.selectedRestDuration.seconds
        val updatedExercises = exercises.map { it.copy(restSeconds = it.restSeconds.let { r -> if (r == 15) restSec else r }) }
        val totalSets = updatedExercises.sumOf { it.sets }

        initSound()

        _state.value = _state.value.copy(
            playerData = WorkoutPlayerData(
                exercises = updatedExercises,
                currentExerciseIndex = 0,
                currentSet = 1,
                playerState = WorkoutPlayerState.PLAYING,
                totalElapsedSeconds = 0,
                xpEarned = 0,
                totalSetsCompleted = 0,
                totalSets = totalSets,
                phaseName = "💪 TẬP CHÍNH",
                currentPhase = WorkoutPhase.MAIN
            )
        )
        val firstEx = updatedExercises.first()
        startExerciseTimer(firstEx)
        speakExerciseName(firstEx.name)
    }

    private fun startPhaseTimer(exercise: ParsedExercise, phase: WorkoutPhase, index: Int) {
        stopTimer()
        val seconds = exercise.durationSeconds ?: 15
        _state.value = _state.value.copy(
            playerData = _state.value.playerData.copy(timerSeconds = seconds)
        )
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000)
                val pd = _state.value.playerData
                if (pd.playerState != WorkoutPlayerState.WARMING_UP &&
                    pd.playerState != WorkoutPlayerState.COOLING_DOWN &&
                    pd.playerState != WorkoutPlayerState.PLAYING) break
                val newTimer = pd.timerSeconds - 1
                val newElapsed = pd.totalElapsedSeconds + 1
                if (newTimer <= 0) {
                    // Rung + beep khi hết giờ
                    val ctx = _state.value.context
                    if (ctx != null) {
                        WorkoutSoundManager.vibrate(ctx, 150)
                    }
                    _state.value = _state.value.copy(
                        playerData = pd.copy(
                            timerSeconds = 0,
                            totalElapsedSeconds = newElapsed
                        )
                    )
                    advancePhase(phase, index)
                    break
                } else {
                    _state.value = _state.value.copy(
                        playerData = pd.copy(
                            timerSeconds = newTimer,
                            totalElapsedSeconds = newElapsed
                        )
                    )
                }
            }
        }
    }

    private fun advancePhase(phase: WorkoutPhase, index: Int) {
        val pd = _state.value.playerData
        when (phase) {
            WorkoutPhase.WARMUP -> {
                val nextIdx = index + 1
                if (nextIdx >= pd.warmupExercises.size) {
                    // Chuyển sang tập chính
                    val mainEx = pd.exercises.firstOrNull() ?: return
                    _state.value = _state.value.copy(
                        playerData = pd.copy(
                            playerState = WorkoutPlayerState.PLAYING,
                            phaseName = "💪 TẬP CHÍNH",
                            currentPhase = WorkoutPhase.MAIN,
                            currentExerciseIndex = 0,
                            currentSet = 1
                        )
                    )
                    speakExerciseName(mainEx.name)
                    startExerciseTimer(mainEx)
                } else {
                    // Bài warmup tiếp theo
                    val nextEx = pd.warmupExercises[nextIdx]
                    _state.value = _state.value.copy(
                        playerData = pd.copy(
                            timerSeconds = nextEx.durationSeconds ?: 20,
                            currentExerciseIndex = nextIdx
                        )
                    )
                    startPhaseTimer(nextEx, WorkoutPhase.WARMUP, nextIdx)
                }
            }
            WorkoutPhase.MAIN -> {
                // Tự động chuyển set (giống completeCurrentSet)
                completeCurrentSet()
            }
            WorkoutPhase.COOLDOWN -> {
                val nextIdx = index + 1
                if (nextIdx >= pd.cooldownExercises.size) {
                    // Hoàn thành
                    completeWorkout()
                } else {
                    val nextEx = pd.cooldownExercises[nextIdx]
                    _state.value = _state.value.copy(
                        playerData = pd.copy(
                            timerSeconds = nextEx.durationSeconds ?: 20,
                            currentExerciseIndex = nextIdx
                        )
                    )
                    startPhaseTimer(nextEx, WorkoutPhase.COOLDOWN, nextIdx)
                }
            }
        }
    }

    /** Chuyển sang cool-down phase. */
    private fun startCooldown() {
        val pd = _state.value.playerData
        val cooldown = pd.cooldownExercises.ifEmpty {
            listOf(ParsedExercise("Giãn cơ", 1, null, 30, 5, emoji = "🧘"))
        }
        _state.value = _state.value.copy(
            playerData = pd.copy(
                playerState = WorkoutPlayerState.COOLING_DOWN,
                phaseName = "🧘 THƯ GIÃN",
                currentPhase = WorkoutPhase.COOLDOWN,
                timerSeconds = cooldown.first().durationSeconds ?: 30
            )
        )
        startPhaseTimer(cooldown.first(), WorkoutPhase.COOLDOWN, 0)
    }

    /** Tạm dừng / Tiếp tục. */
    fun togglePause() {
        val pd = _state.value.playerData
        when (pd.playerState) {
            WorkoutPlayerState.PLAYING,
            WorkoutPlayerState.WARMING_UP,
            WorkoutPlayerState.COOLING_DOWN,
            WorkoutPlayerState.RESTING -> {
                stopTimer()
                _state.value = _state.value.copy(
                    playerData = pd.copy(playerState = WorkoutPlayerState.PAUSED)
                )
            }
            WorkoutPlayerState.PAUSED -> {
                val ex = when (pd.currentPhase) {
                    WorkoutPhase.WARMUP -> pd.warmupExercises.getOrNull(pd.currentExerciseIndex)
                    WorkoutPhase.COOLDOWN -> pd.cooldownExercises.getOrNull(pd.currentExerciseIndex)
                    else -> pd.currentExercise
                } ?: return
                when (pd.currentPhase) {
                    WorkoutPhase.WARMUP -> {
                        _state.value = _state.value.copy(
                            playerData = pd.copy(playerState = WorkoutPlayerState.WARMING_UP)
                        )
                        startPhaseTimer(ex, WorkoutPhase.WARMUP, pd.currentExerciseIndex)
                    }
                    WorkoutPhase.MAIN -> {
                        _state.value = _state.value.copy(
                            playerData = pd.copy(playerState = WorkoutPlayerState.PLAYING)
                        )
                        startExerciseTimer(ex, preserveTimer = true)
                    }
                    WorkoutPhase.COOLDOWN -> {
                        _state.value = _state.value.copy(
                            playerData = pd.copy(playerState = WorkoutPlayerState.COOLING_DOWN)
                        )
                        startPhaseTimer(ex, WorkoutPhase.COOLDOWN, pd.currentExerciseIndex)
                    }
                }
            }
            else -> {}
        }
    }

    /** Bỏ qua động tác hiện tại. */
    fun skipExercise() {
        stopTimer()
        val pd = _state.value.playerData
        when (pd.currentPhase) {
            WorkoutPhase.WARMUP -> {
                // Bỏ qua warmup → chuyển sang tập chính
                val mainEx = pd.exercises.firstOrNull() ?: return
                _state.value = _state.value.copy(
                    playerData = pd.copy(
                        playerState = WorkoutPlayerState.PLAYING,
                        phaseName = "💪 TẬP CHÍNH",
                        currentPhase = WorkoutPhase.MAIN,
                        currentExerciseIndex = 0,
                        currentSet = 1
                    )
                )
                speakExerciseName(mainEx.name)
                startExerciseTimer(mainEx)
            }
            WorkoutPhase.MAIN -> {
                val nextIdx = pd.currentExerciseIndex + 1
                if (nextIdx >= pd.exercises.size) {
                    startCooldown()
                } else {
                    val nextEx = pd.exercises[nextIdx]
                    _state.value = _state.value.copy(
                        playerData = pd.copy(
                            currentExerciseIndex = nextIdx,
                            currentSet = 1,
                            playerState = WorkoutPlayerState.RESTING,
                            timerSeconds = 5
                        )
                    )
                    startRestTimer(nextEx)
                }
            }
            WorkoutPhase.COOLDOWN -> {
                // Bỏ qua cooldown → hoàn thành
                completeWorkout()
            }
        }
    }

    /** Hoàn thành sớm. */
    fun doneEarly() {
        stopTimer()
        // Nếu đang warmup/cooldown → chuyển về IDLE
        val pd = _state.value.playerData
        if (pd.currentPhase == WorkoutPhase.WARMUP) {
            _state.value = _state.value.copy(playerData = WorkoutPlayerData())
            return
        }
        completeWorkout()
    }

    /** Đánh dấu hoàn thành 1 set. */
    fun completeCurrentSet() {
        val pd = _state.value.playerData
        val ctx = _state.value.context
        if (ctx != null) {
            WorkoutSoundManager.vibrate(ctx, 80)
        }

        if (pd.currentPhase == WorkoutPhase.WARMUP) {
            stopTimer()
            advancePhase(WorkoutPhase.WARMUP, pd.currentExerciseIndex)
            return
        }
        if (pd.currentPhase == WorkoutPhase.COOLDOWN) {
            stopTimer()
            advancePhase(WorkoutPhase.COOLDOWN, pd.currentExerciseIndex)
            return
        }

        if (pd.currentPhase != WorkoutPhase.MAIN) return
        val ex = pd.currentExercise ?: return

        val newSet = pd.currentSet + 1
        val newCompleted = pd.totalSetsCompleted + 1

        if (newSet > ex.sets) {
            val nextIdx = pd.currentExerciseIndex + 1
            if (nextIdx >= pd.exercises.size) {
                // Hết tất cả → Cool-down
                stopTimer()
                _state.value = _state.value.copy(
                    playerData = pd.copy(
                        currentSet = ex.sets,
                        totalSetsCompleted = newCompleted,
                        timerSeconds = 3
                    )
                )
                startCooldown()
            } else {
                val nextEx = pd.exercises[nextIdx]
                stopTimer()
                _state.value = _state.value.copy(
                    playerData = pd.copy(
                        currentExerciseIndex = nextIdx,
                        currentSet = 1,
                        totalSetsCompleted = newCompleted,
                        playerState = WorkoutPlayerState.RESTING,
                        timerSeconds = ex.restSeconds
                    )
                )
                startRestTimer(nextEx)
            }
        } else {
            stopTimer()
            _state.value = _state.value.copy(
                playerData = pd.copy(
                    currentSet = newSet,
                    totalSetsCompleted = newCompleted,
                    playerState = WorkoutPlayerState.RESTING,
                    timerSeconds = ex.restSeconds
                )
            )
            startRestTimer(ex, sameExercise = true)
        }
    }

    /** Kết thúc bài tập — tính XP, lưu session, phát âm thanh. */
    private fun completeWorkout() {
        stopTimer()
        val pd = _state.value.playerData
        if (pd.playerState == WorkoutPlayerState.COMPLETED) return

        val xp = (pd.totalSetsCompleted * 10) + if (pd.totalSetsCompleted >= pd.totalSets) 20 else 0
        val cappedXp = xp.coerceIn(0, 100)

        _state.value = _state.value.copy(
            playerData = pd.copy(
                playerState = WorkoutPlayerState.COMPLETED,
                xpEarned = cappedXp
            )
        )

        // Sound + vibration celebration
        val ctx = _state.value.context
        if (ctx != null) {
            WorkoutSoundManager.vibrateCelebration(ctx)
        }

        val userId = _state.value.adminUser?.id ?: 0
        if (userId > 0) {
            viewModelScope.launch {
                val session = WorkoutSession(
                    userId = userId,
                    title = "Buổi tập ${pd.exercises.firstOrNull()?.name?.take(30) ?: "Thể dục"}",
                    totalExercises = pd.exercises.size + pd.warmupExercises.size + pd.cooldownExercises.size,
                    completedExercises = pd.totalSetsCompleted,
                    xpEarned = cappedXp,
                    durationSeconds = pd.totalElapsedSeconds
                )
                withContext(Dispatchers.IO) {
                    repository.insertWorkoutSession(session)
                    repository.addWorkoutXp(userId, cappedXp)
                }
            }
        }
    }

    /** Đóng màn hình chúc mừng và hiển thị khảo sát nếu có dayIndex. */
    fun closeCelebration() {
        val pd = _state.value.playerData
        val dayIdx = pd.dayIndex
        if (dayIdx != null && dayIdx in 0..6) {
            // Lấy danh sách bài tập của ngày vừa tập
            val dayWorkout = _state.value.weeklyWorkouts.getOrNull(dayIdx)
            val exercises = dayWorkout?.exercises?.filter { !it.name.isBlank() } ?: emptyList()
            if (exercises.isNotEmpty()) {
                stopTimer()
                _state.value = _state.value.copy(
                    playerData = WorkoutPlayerData(),
                    showSurveyDialog = true,
                    surveyDayIndex = dayIdx,
                    surveyExercises = exercises
                )
                return
            }
        }
        // Không có dayIndex hoặc bài tập rỗng → về trực tiếp
        stopTimer()
        _state.value = _state.value.copy(playerData = WorkoutPlayerData())
    }

    /** Huỷ khảo sát — không mở dialog mà về thẳng màn hình chính. */
    fun dismissSurvey() {
        _state.value = _state.value.copy(
            showSurveyDialog = false,
            surveyDayIndex = -1,
            surveyExercises = emptyList(),
            isSubmittingSurvey = false,
            surveyAiResponse = null,
            showSurveyResultDialog = false
        )
    }

    /**
     * Gửi phản hồi khảo sát đến AI để điều chỉnh lịch tập.
     */
    fun submitSurvey(
        difficulty: String,
        painLocations: List<String>,
        increaseSetsExercises: List<String>,
        otherFeedback: String
    ) {
        val dayIdx = _state.value.surveyDayIndex
        if (dayIdx < 0 || dayIdx > 6) {
            dismissSurvey()
            return
        }

        _state.value = _state.value.copy(
            isSubmittingSurvey = true,
            showSurveyDialog = false,
            showSurveyResultDialog = true,
            surveyAiResponse = null
        )

        viewModelScope.launch {
            // Lấy lịch tập cả tuần hiện tại
            val currentWorkoutsText = getCurrentWorkoutsTextForSurvey()
            val dayNames = listOf("Thứ hai", "Thứ ba", "Thứ tư", "Thứ năm", "Thứ sáu", "Thứ bảy", "Chủ nhật")
            val dayName = dayNames.getOrElse(dayIdx) { "Hôm nay" }
            val systemPrompt = buildString {
                appendLine("Bạn là FitBot - Huấn luyện viên cá nhân AI chuyên nghiệp.")
                appendLine("Người dùng vừa hoàn thành buổi tập ngày $dayName và gửi phản hồi khảo sát sau buổi tập.")
                appendLine()
                appendLine("THÔNG TIN KHẢO SÁT:")
                appendLine("- Độ khó tổng thể: $difficulty")
                if (painLocations.isNotEmpty() && !(painLocations.size == 1 && painLocations.contains("Không đau nhức"))) {
                    appendLine("- Vị trí đau nhức: ${painLocations.joinToString(", ")}")
                } else {
                    appendLine("- Không có đau nhức.")
                }
                if (increaseSetsExercises.isNotEmpty()) {
                    appendLine("- Bài tập muốn tăng hiệp: ${increaseSetsExercises.joinToString(", ")}")
                }
                if (otherFeedback.isNotBlank()) {
                    appendLine("- Ý kiến khác: $otherFeedback")
                }
                appendLine()
                appendLine("NHIỆM VỤ CỦA BẠN:")
                appendLine("1. Dựa trên phản hồi khảo sát, phân tích và điều chỉnh lịch tập CỦA TOÀN BỘ TUẦN (tất cả các ngày) cho phù hợp hơn với thể trạng và mong muốn của người dùng.")
                appendLine("2. Giải thích CHI TIẾT bằng tiếng Việt về những thay đổi bạn đã thực hiện (ví dụ: thay thế bài tập gây áp lực lên khớp gối, tăng thêm hiệp cho bài tập quá dễ, điều chỉnh độ khó, v.v.).")
                appendLine()
                appendLine("3. Cuối cùng, đính kèm khối JSON chứa lịch tập tuần MỚI với định dạng sau:")
                appendLine("{\"action\":\"suggest_weekly_workout\",\"days\":[{\"dayIndex\":0,\"exercises\":[{\"name\":\"Tên bài tập\",\"sets\":3,\"reps\":12,\"durationSeconds\":null,\"restSeconds\":60,\"notes\":\"Hướng dẫn\",\"emoji\":\"💪\",\"muscleGroupEmoji\":\"🏋️\"}]},{\"dayIndex\":1,\"exercises\":[]}]}")
                appendLine()
                appendLine("⚠️ QUAN TRỌNG:")
                appendLine("- dayIndex chạy từ 0 (Thứ hai) đến 6 (Chủ nhật)")
                appendLine("- Nếu ngày nào là ngày nghỉ, hãy để exercises: []")
                appendLine("- reps=null nếu tính theo giây, durationSeconds=null nếu tính theo lần")
                appendLine("- JSON phải luôn ở cuối phản hồi, trên một dòng riêng")
                appendLine("- KHÔNG giữ lại các bài tập gây đau khớp gối/lưng/vai/cổ tay mà hãy thay thế bằng bài tập an toàn hơn")
                appendLine("- Điều chỉnh độ khó cho toàn bộ tuần nếu cần")
            }

            val userMessage = buildString {
                appendLine("Tôi vừa tập xong ngày $dayName và đây là phản hồi của tôi:")
                appendLine("- Độ khó: $difficulty")
                if (painLocations.isNotEmpty() && !(painLocations.size == 1 && painLocations.contains("Không đau nhức"))) {
                    appendLine("- Tôi bị đau ở: ${painLocations.joinToString(", ")}")
                }
                if (increaseSetsExercises.isNotEmpty()) {
                    appendLine("- Tôi muốn tăng hiệp cho: ${increaseSetsExercises.joinToString(", ")}")
                }
                if (otherFeedback.isNotBlank()) {
                    appendLine("- $otherFeedback")
                }
                appendLine()
                appendLine("Hãy phân tích và điều chỉnh lịch tập của tôi dựa trên phản hồi này.")
            }

            aiManager.generateWorkoutFromSurveyStreaming(
                userRequest = userMessage,
                currentWorkoutsText = currentWorkoutsText,
                userPrompt = systemPrompt,
                onChunk = { chunk ->
                    val current = _state.value.surveyAiResponse ?: ""
                    _state.value = _state.value.copy(surveyAiResponse = current + chunk)
                },
                onComplete = { fullText ->
                    // Parse JSON suggest_weekly_workout và tự động lưu
                    val (cleanText, suggestion) = parseSuggestedWorkoutFromText(fullText)
                    val finalText = if (cleanText.isNotBlank()) cleanText else fullText
                    _state.value = _state.value.copy(surveyAiResponse = finalText)

                    // Tự động lưu lịch tập mới vào Room DB
                    if (suggestion?.weeklyWorkouts != null && suggestion.weeklyWorkouts.isNotEmpty()) {
                        viewModelScope.launch {
                            withContext(Dispatchers.IO) {
                                suggestion.weeklyWorkouts.forEach { (dayIndex, exercises) ->
                                    val json = exercisesToJson(exercises)
                                    repository.upsertCustomWorkoutDay(
                                        CustomWorkoutDay(dayIndex = dayIndex, exercisesJson = json)
                                    )
                                }
                            }
                            // Reload weekly workouts
                            loadWeeklyWorkouts()
                        }
                    }
                    _state.value = _state.value.copy(isSubmittingSurvey = false)
                },
                onError = { error ->
                    _state.value = _state.value.copy(
                        surveyAiResponse = "❌ $error",
                        isSubmittingSurvey = false
                    )
                }
            )
        }
    }

    /** Đóng dialog kết quả khảo sát và trở về màn hình chính. */
    fun closeSurveyResult() {
        _state.value = _state.value.copy(
            showSurveyDialog = false,
            showSurveyResultDialog = false,
            surveyDayIndex = -1,
            surveyExercises = emptyList(),
            isSubmittingSurvey = false,
            surveyAiResponse = null
        )
    }

    /** Lấy lịch tập cả tuần dạng text (dùng cho survey). */
    private suspend fun getCurrentWorkoutsTextForSurvey(): String {
        return withContext(Dispatchers.IO) {
            try {
                val customDays = repository.getAllCustomWorkoutDays().first()
                val customMap = customDays.associateBy { it.dayIndex }

                buildString {
                    for (i in 0..6) {
                        val dayDefault = defaultWeeklyWorkouts[i]
                        val customDay = customMap[i]
                        val exercises = if (customDay != null && !dayDefault.isRestDay) {
                            parseExercisesFromJson(customDay.exercisesJson)
                        } else {
                            dayDefault.exercises
                        }
                        appendLine("Ngày ${i} (${dayDefault.dayName}):")
                        if (dayDefault.isRestDay) {
                            appendLine("  Ngày nghỉ phục hồi")
                        } else {
                            if (exercises.isEmpty()) {
                                appendLine("  (Không có bài tập)")
                            } else {
                                exercises.forEach { ex ->
                                    val repsText = if (ex.reps != null) "${ex.reps} lần" else "${ex.durationSeconds}s"
                                    val weightText = if (ex.weightKg != null) " @ ${ex.weightKg}kg" else ""
                                    appendLine("  - ${ex.emoji} ${ex.name}: ${ex.sets} hiệp x $repsText (nghỉ ${ex.restSeconds}s)$weightText")
                                }
                            }
                        }
                    }
                }
            } catch (_: Exception) { "" }
        }
    }

    // ========================================================================
    //  TIMERS
    // ========================================================================

    private fun startExerciseTimer(exercise: ParsedExercise, preserveTimer: Boolean = false) {
        stopTimer()
        if (!preserveTimer) {
            val seconds = exercise.durationSeconds ?: 30
            _state.update { current ->
                current.copy(
                    playerData = current.playerData.copy(timerSeconds = seconds)
                )
            }
        }
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000)
                var reachedZero = false
                _state.update { current ->
                    val pd = current.playerData
                    if (pd.playerState != WorkoutPlayerState.PLAYING) return@update current
                    val newTimer = pd.timerSeconds - 1
                    val newElapsed = pd.totalElapsedSeconds + 1
                    if (newTimer <= 0) {
                        reachedZero = true
                        current.copy(
                            playerData = pd.copy(
                                timerSeconds = 0,
                                totalElapsedSeconds = newElapsed
                            )
                        )
                    } else {
                        current.copy(
                            playerData = pd.copy(
                                timerSeconds = newTimer,
                                totalElapsedSeconds = newElapsed
                            )
                        )
                    }
                }
                
                if (reachedZero) {
                    val ctx = _state.value.context
                    if (ctx != null) {
                        WorkoutSoundManager.vibrate(ctx, 150)
                    }
                    completeCurrentSet()
                    break
                }
            }
        }
    }

    private fun startRestTimer(nextExercise: ParsedExercise, sameExercise: Boolean = false) {
        stopTimer()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000)
                var reachedZero = false
                var nextExToSpeak: ParsedExercise? = null
                _state.update { current ->
                    val pd = current.playerData
                    if (pd.playerState == WorkoutPlayerState.PAUSED) return@update current
                    if (pd.playerState != WorkoutPlayerState.RESTING) return@update current
                    val newRest = pd.timerSeconds - 1
                    val newElapsed = pd.totalElapsedSeconds + 1
                    if (newRest <= 0) {
                        reachedZero = true
                        val nextEx = if (sameExercise) pd.currentExercise else nextExercise
                        val sec = nextEx?.durationSeconds ?: 30
                        nextExToSpeak = nextEx
                        current.copy(
                            playerData = pd.copy(
                                timerSeconds = sec,
                                totalElapsedSeconds = newElapsed,
                                playerState = WorkoutPlayerState.PLAYING
                            )
                        )
                    } else {
                        current.copy(
                            playerData = pd.copy(
                                timerSeconds = newRest,
                                totalElapsedSeconds = newElapsed
                            )
                        )
                    }
                }

                if (reachedZero) {
                    val ctx = _state.value.context
                    if (ctx != null) {
                        WorkoutSoundManager.vibrate(ctx, 200)
                    }
                    nextExToSpeak?.let { ex ->
                        speakExerciseName(ex.name)
                        startExerciseTimer(ex)
                    }
                    break
                }
            }
        }
    }

    /** Bỏ qua thời gian nghỉ. */
    fun skipRest() {
        stopTimer()
        val pd = _state.value.playerData
        val ex = pd.currentExercise ?: return
        _state.value = _state.value.copy(
            playerData = pd.copy(
                timerSeconds = ex.durationSeconds ?: 30,
                playerState = WorkoutPlayerState.PLAYING
            )
        )
        speakExerciseName(ex.name)
        startExerciseTimer(ex)
    }

    private fun delayThenComplete(ms: Long) {
        timerJob = viewModelScope.launch {
            delay(ms)
            completeWorkout()
        }
    }

    private fun stopTimer() {
        timerJob?.cancel()
        timerJob = null
    }

    // ========================================================================
    //  SOUND / TTS
    // ========================================================================

    private fun initSound() {
        if (!soundInitialized) {
            _state.value.context?.let { WorkoutSoundManager.init(it) }
            soundInitialized = true
        }
    }

    private fun speakExerciseName(name: String) {
        val shortName = name.substringBefore(" (").substringBefore("(").trim()
        WorkoutSoundManager.speak(shortName)
    }

    // ========================================================================
    //  JSON HELPERS
    // ========================================================================

    // ─── (Package-level JSON helpers moved outside class) ───

    override fun onCleared() {
        super.onCleared()
        stopTimer()
        WorkoutSoundManager.release()
    }
}

// ========================================================================
//  PACKAGE-LEVEL JSON HELPERS (reused by AiViewModel)
// ========================================================================

fun exercisesToJson(exercises: List<ParsedExercise>): String {
    val arr = JSONArray()
    exercises.forEach { ex ->
        val obj = JSONObject()
        obj.put("name", ex.name)
        obj.put("sets", ex.sets)
        obj.put("reps", ex.reps ?: JSONObject.NULL)
        obj.put("durationSeconds", ex.durationSeconds ?: JSONObject.NULL)
        obj.put("restSeconds", ex.restSeconds)
        obj.put("notes", ex.notes)
        obj.put("weightKg", ex.weightKg ?: JSONObject.NULL)
        obj.put("emoji", ex.emoji)
        obj.put("muscleGroupEmoji", ex.muscleGroupEmoji)
        obj.put("exerciseId", ex.exerciseId ?: JSONObject.NULL)
        arr.put(obj)
    }
    return arr.toString()
}

fun parseExercisesFromJson(json: String): List<ParsedExercise> {
    try {
        val arr = JSONArray(json)
        val list = mutableListOf<ParsedExercise>()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            list.add(
                ParsedExercise(
                    name = obj.optString("name", "Bài tập"),
                    sets = obj.optInt("sets", 3),
                    reps = if (obj.isNull("reps")) null else obj.optInt("reps", -1).let { if (it < 0) null else it },
                    durationSeconds = if (obj.isNull("durationSeconds")) null else obj.optInt("durationSeconds", -1).let { if (it < 0) null else it },
                    restSeconds = obj.optInt("restSeconds", 60),
                    notes = obj.optString("notes", ""),
                    weightKg = if (obj.isNull("weightKg")) null else obj.optDouble("weightKg", -1.0).let { if (it < 0) null else it },
                    emoji = obj.optString("emoji", "💪"),
                    muscleGroupEmoji = obj.optString("muscleGroupEmoji", "💪"),
                    exerciseId = if (obj.isNull("exerciseId")) null else obj.optString("exerciseId")
                )
            )
        }
        return list
    } catch (_: Exception) {
        return emptyList()
    }
}
