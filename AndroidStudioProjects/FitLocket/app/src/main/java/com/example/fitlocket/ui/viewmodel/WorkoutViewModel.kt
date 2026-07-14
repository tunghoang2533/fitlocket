package com.example.fitlocket.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.fitlocket.data.api.AiAnalysisManager
import com.example.fitlocket.data.database.AppDatabase
import com.example.fitlocket.data.model.User
import com.example.fitlocket.data.model.WorkoutSession
import com.example.fitlocket.data.repository.FitRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

// ========================================================================
//  DATA CLASSES
// ========================================================================

/** Trạng thái của Workout Player. */
enum class WorkoutPlayerState {
    IDLE,      // Chưa bắt đầu
    PLAYING,   // Đang tập
    RESTING,   // Nghỉ giữa hiệp
    PAUSED,    // Tạm dừng
    COMPLETED  // Hoàn thành
}

/** Một động tác đã parse từ text AI. */
data class ParsedExercise(
    val name: String,
    val sets: Int = 3,
    val reps: Int? = 15,              // null nếu tính theo giây
    val durationSeconds: Int? = null, // null nếu tính theo reps
    val restSeconds: Int = 15,
    val notes: String = ""
)

/** Dữ liệu điều khiển Workout Player. */
data class WorkoutPlayerData(
    val exercises: List<ParsedExercise> = emptyList(),
    val currentExerciseIndex: Int = 0,
    val currentSet: Int = 1,
    val playerState: WorkoutPlayerState = WorkoutPlayerState.IDLE,
    val timerSeconds: Int = 0,            // Đếm ngược (exercise hoặc rest)
    val totalElapsedSeconds: Int = 0,     // Tổng thời gian tập
    val xpEarned: Int = 0,
    val totalSetsCompleted: Int = 0,
    val totalSets: Int = 0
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

/** Trạng thái toàn bộ màn hình Tập luyện. */
data class WorkoutUiState(
    val inputText: String = "",
    val generatedWorkout: String = "",
    val isLoading: Boolean = false,
    val isStreaming: Boolean = false,
    val adminUser: User? = null,          // Tài khoản Admin (user đầu tiên)
    val error: String? = null,
    val playerData: WorkoutPlayerData = WorkoutPlayerData()
)

// ========================================================================
//  VIEWMODEL
// ========================================================================

class WorkoutViewModel(application: Application) : AndroidViewModel(application) {
    private val aiManager = AiAnalysisManager()
    private val repository: FitRepository

    private val _state = MutableStateFlow(WorkoutUiState())
    val state: StateFlow<WorkoutUiState> = _state.asStateFlow()

    private var timerJob: Job? = null

    private val workoutTemplates = listOf(
        "Tập toàn thân tại nhà (không tạ)",
        "Tập chân + mông cho nữ",
        "Tập vai + tay trước",
        "Giảm mỡ bụng trong 20 phút",
        "Tập lưng + xô tại phòng gym",
        "Yoga giãn cơ 15 phút",
        "HIIT đốt mỡ toàn thân",
        "Tập ngực + tay sau"
    )

    init {
        val db = AppDatabase.getDatabase(application)
        repository = FitRepository(db.fitDao())
        loadMembers()
    }

    fun getTemplates(): List<String> = workoutTemplates

    private fun loadMembers() {
        viewModelScope.launch {
            repository.allUsers.collect { users ->
                // Chỉ lấy user đầu tiên (Admin) — workout chỉ dành cho tài khoản chính
                if (users.isNotEmpty()) {
                    _state.value = _state.value.copy(adminUser = users.first())
                }
            }
        }
    }

    fun updateInput(text: String) {
        _state.value = _state.value.copy(inputText = text)
    }

    fun selectTemplate(template: String) {
        _state.value = _state.value.copy(inputText = template)
        generateWorkout(template)
    }

    fun generateWorkout(customText: String? = null) {
        val text = (customText ?: _state.value.inputText).trim()
        if (text.isBlank() || _state.value.isLoading) return

        val admin = _state.value.adminUser
        val memberName = admin?.name ?: ""
        val memberAge = admin?.actualAge ?: 0
        val memberGoal = admin?.goal ?: ""

        _state.value = _state.value.copy(
            isLoading = true,
            isStreaming = true,
            error = null,
            generatedWorkout = "",
            inputText = if (customText != null) _state.value.inputText else ""
        )

        viewModelScope.launch {
            aiManager.generateWorkoutStreaming(
                userRequest = text,
                userName = memberName,
                userAge = memberAge,
                userGoal = memberGoal,
                onChunk = { chunk ->
                    _state.value = _state.value.copy(
                        generatedWorkout = _state.value.generatedWorkout + chunk
                    )
                },
                onComplete = { _ ->
                    _state.value = _state.value.copy(
                        isLoading = false,
                        isStreaming = false
                    )
                },
                onError = { error ->
                    _state.value = _state.value.copy(
                        isLoading = false,
                        isStreaming = false,
                        error = error
                    )
                }
            )
        }
    }

    fun clearWorkout() {
        stopTimer()
        _state.value = _state.value.copy(
            generatedWorkout = "",
            error = null,
            inputText = "",
            playerData = WorkoutPlayerData()
        )
    }

    // ========================================================================
    //  EXERCISE PARSER
    // ========================================================================

    /** Parse text AI thành danh sách động tác có cấu trúc. */
    fun parseExercisesFromText(text: String): List<ParsedExercise> {
        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val exercises = mutableListOf<ParsedExercise>()

        // Regex patterns
        val numberedPattern = Regex("""^\d+[\.\)]\s*(.+?)(?:\s*[-–—:]\s*(\d+)\s*[xX×]\s*(\d+)\s*(reps|lần|giây|s)?)?\s*$""")
        val simplePattern = Regex("""^[-•*]\s*(.+?)(?:\s*[-–—:]\s*(\d+)\s*(?:sets|hiệp|set)?\s*[xX×]\s*(\d+)\s*(reps|lần|giây|s)?)?\s*$""")
        val altPattern = Regex("""^(.+?)\s*[-–—:]\s*(\d+)\s*[xX×]\s*(\d+)\s*(reps|lần|giây|s)?$""")

        // First try to find exercises in numbered/simple format
        for (line in lines) {
            // Skip header/instruction lines
            if (line.startsWith("🏋️") || line.startsWith("📋") || line.startsWith("⚠️") ||
                line.startsWith("**") || line.startsWith("#") ||
                line.contains("TÊN BÀI TẬP") || line.contains("CÁC ĐỘNG TÁC") ||
                line.contains("LƯU Ý") || line.startsWith("|") ||
                line.startsWith("Cuối") || line.contains("điều chỉnh") ||
                line.startsWith("---") || line.contains("STT")) continue

            // Try each pattern
            var match: MatchResult? = numberedPattern.find(line)
            var name: String? = null
            var sets: Int? = null
            var count: Int? = null
            var isTimed = false

            if (match != null) {
                name = match.groupValues[1].trim()
                sets = match.groupValues[2].toIntOrNull()
                count = match.groupValues[3].toIntOrNull()
                val suffix = match.groupValues[4].lowercase()
                isTimed = suffix == "giây" || suffix == "s"
            } else {
                match = simplePattern.find(line)
                if (match != null) {
                    name = match.groupValues[1].trim()
                    sets = match.groupValues[2].toIntOrNull()
                    count = match.groupValues[3].toIntOrNull()
                    val suffix = match.groupValues[4].lowercase()
                    isTimed = suffix == "giây" || suffix == "s"
                } else {
                    match = altPattern.find(line)
                    if (match != null) {
                        name = match.groupValues[1].trim()
                        sets = match.groupValues[2].toIntOrNull()
                        count = match.groupValues[3].toIntOrNull()
                        val suffix = match.groupValues[4].lowercase()
                        isTimed = suffix == "giây" || suffix == "s"
                    }
                }
            }

            if (name != null && !name.contains("Tập") && name.length > 2) {
                exercises.add(
                    ParsedExercise(
                        name = name,
                        sets = sets ?: 3,
                        reps = if (!isTimed) count else null,
                        durationSeconds = if (isTimed) count else null,
                        restSeconds = if (count != null && count > 30) 30 else 15
                    )
                )
            }
        }

        // Fallback: nếu không parse được gì, tách dòng và dùng mỗi dòng là 1 động tác
        if (exercises.isEmpty()) {
            for (line in lines) {
                if (line.length > 5 && !line.startsWith("🏋️") && !line.startsWith("📋") &&
                    !line.startsWith("⚠️") && !line.startsWith("**") && !line.startsWith("#") &&
                    !line.contains("TÊN BÀI TẬP") && line.length < 80) {
                    exercises.add(
                        ParsedExercise(
                            name = line.replace(Regex("""^[\d\.\)\s\-•*]+"""), "").take(40),
                            sets = 3,
                            reps = 12,
                            durationSeconds = null
                        )
                    )
                }
            }
        }

        return exercises.take(15) // Tối đa 15 động tác
    }

    // ========================================================================
    //  WORKOUT PLAYER
    // ========================================================================

    /** Bắt đầu tập — parse exercises và vào chế độ PLAYING. */
    fun startWorkout() {
        val text = _state.value.generatedWorkout
        val exercises = parseExercisesFromText(text)
        if (exercises.isEmpty()) return

        val totalSets = exercises.sumOf { it.sets }
        _state.value = _state.value.copy(
            playerData = WorkoutPlayerData(
                exercises = exercises,
                currentExerciseIndex = 0,
                currentSet = 1,
                playerState = WorkoutPlayerState.PLAYING,
                totalElapsedSeconds = 0,
                xpEarned = 0,
                totalSetsCompleted = 0,
                totalSets = totalSets
            )
        )
        // Bắt đầu timer cho exercise
        val firstEx = exercises.first()
        startExerciseTimer(firstEx)
    }

    /** Tạm dừng / Tiếp tục. */
    fun togglePause() {
        val pd = _state.value.playerData
        when (pd.playerState) {
            WorkoutPlayerState.PLAYING -> {
                stopTimer()
                _state.value = _state.value.copy(
                    playerData = pd.copy(playerState = WorkoutPlayerState.PAUSED)
                )
            }
            WorkoutPlayerState.PAUSED -> {
                // Kiểm tra trạng thái trước khi pause là PLAYING hay RESTING
                // Dùng timerSeconds: nếu đang trong rest thì state phải là RESTING
                val ex = pd.currentExercise ?: return
                _state.value = _state.value.copy(
                    playerData = pd.copy(playerState = WorkoutPlayerState.PLAYING)
                )
                startExerciseTimer(ex, preserveTimer = true)
            }
            WorkoutPlayerState.RESTING -> {
                stopTimer()
                _state.value = _state.value.copy(
                    playerData = pd.copy(playerState = WorkoutPlayerState.PAUSED)
                )
            }
            else -> {}
        }
    }

    /** Bỏ qua động tác hiện tại, chuyển sang động tác kế. */
    fun skipExercise() {
        stopTimer()
        val pd = _state.value.playerData
        val nextIdx = pd.currentExerciseIndex + 1
        if (nextIdx >= pd.exercises.size) {
            completeWorkout()
        } else {
            val nextEx = pd.exercises[nextIdx]
            _state.value = _state.value.copy(
                playerData = pd.copy(
                    currentExerciseIndex = nextIdx,
                    currentSet = 1,
                    playerState = WorkoutPlayerState.RESTING,
                    timerSeconds = 5 // Nghỉ nhanh 5s khi skip
                )
            )
            startRestTimer(nextEx)
        }
    }

    /** Hoàn thành sớm (kết thúc bài tập dù chưa hết). */
    fun doneEarly() {
        stopTimer()
        completeWorkout()
    }

    /** Đánh dấu hoàn thành 1 set hiện tại. */
    fun completeCurrentSet() {
        val pd = _state.value.playerData
        val ex = pd.currentExercise ?: return

        val newSet = pd.currentSet + 1
        val newCompleted = pd.totalSetsCompleted + 1

        if (newSet > ex.sets) {
            // Đã hết set của động tác này → chuyển động tác kế hoặc rest
            val nextIdx = pd.currentExerciseIndex + 1
            if (nextIdx >= pd.exercises.size) {
                // Hết tất cả bài tập
                stopTimer()
                _state.value = _state.value.copy(
                    playerData = pd.copy(
                        currentSet = ex.sets,
                        totalSetsCompleted = newCompleted,
                        playerState = WorkoutPlayerState.RESTING,
                        timerSeconds = 3
                    )
                )
                delayThenComplete(1500)
            } else {
                // Chuyển sang rest rồi đến động tác kế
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
            // Còn set cho động tác hiện tại
            stopTimer()
            _state.value = _state.value.copy(
                playerData = pd.copy(
                    currentSet = newSet,
                    totalSetsCompleted = newCompleted,
                    playerState = WorkoutPlayerState.RESTING,
                    timerSeconds = ex.restSeconds
                )
            )
            // Rest rồi tập lại động tác này
            val currentEx = ex
            startRestTimer(currentEx, sameExercise = true)
        }
    }

    /** Kết thúc bài tập — tính XP, lưu session. */
    private fun completeWorkout() {
        stopTimer()
        val pd = _state.value.playerData
        if (pd.playerState == WorkoutPlayerState.COMPLETED) return

        // Tính XP: 10 XP mỗi set, bonus 20 nếu hoàn thành hết
        val xp = (pd.totalSetsCompleted * 10) + if (pd.totalSetsCompleted >= pd.totalSets) 20 else 0
        val cappedXp = xp.coerceIn(0, 100)

        _state.value = _state.value.copy(
            playerData = pd.copy(
                playerState = WorkoutPlayerState.COMPLETED,
                xpEarned = cappedXp
            )
        )

        // Lưu session + cập nhật XP cho Admin
        val userId = _state.value.adminUser?.id ?: 0
        if (userId > 0) {
            viewModelScope.launch {
                val session = WorkoutSession(
                    userId = userId,
                    title = "Buổi tập ${pd.exercises.firstOrNull()?.name?.take(30) ?: "Thể dục"}",
                    totalExercises = pd.exercises.size,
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

    /** Đóng màn hình chúc mừng, quay về màn hình chính. */
    fun closeCelebration() {
        stopTimer()
        _state.value = _state.value.copy(
            playerData = WorkoutPlayerData()
        )
    }

    // ========================================================================
    //  TIMERS
    // ========================================================================

    private fun startExerciseTimer(exercise: ParsedExercise, preserveTimer: Boolean = false) {
        stopTimer()
        if (!preserveTimer) {
            val seconds = exercise.durationSeconds ?: 30 // Default 30s nếu bài tập theo reps
            _state.value = _state.value.copy(
                playerData = _state.value.playerData.copy(timerSeconds = seconds)
            )
        }
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000)
                val pd = _state.value.playerData
                if (pd.playerState != WorkoutPlayerState.PLAYING) break
                val newTimer = pd.timerSeconds - 1
                val newElapsed = pd.totalElapsedSeconds + 1
                if (newTimer <= 0) {
                    // Hết giờ → tự động chuyển set
                    _state.value = _state.value.copy(
                        playerData = pd.copy(
                            timerSeconds = 0,
                            totalElapsedSeconds = newElapsed
                        )
                    )
                    completeCurrentSet()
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

    private fun startRestTimer(nextExercise: ParsedExercise, sameExercise: Boolean = false) {
        stopTimer()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000)
                val pd = _state.value.playerData
                if (pd.playerState == WorkoutPlayerState.PAUSED) continue
                if (pd.playerState != WorkoutPlayerState.RESTING) break
                val newRest = pd.timerSeconds - 1
                val newElapsed = pd.totalElapsedSeconds + 1
                if (newRest <= 0) {
                    // Hết nghỉ → chuyển sang tập
                    _state.value = _state.value.copy(
                        playerData = pd.copy(
                            timerSeconds = if (sameExercise) {
                                (pd.currentExercise?.durationSeconds ?: 30)
                            } else {
                                (nextExercise.durationSeconds ?: 30)
                            },
                            totalElapsedSeconds = newElapsed,
                            playerState = WorkoutPlayerState.PLAYING
                        )
                    )
                    val ex = _state.value.playerData.currentExercise ?: break
                    startExerciseTimer(ex)
                    break
                } else {
                    _state.value = _state.value.copy(
                        playerData = pd.copy(
                            timerSeconds = newRest,
                            totalElapsedSeconds = newElapsed
                        )
                    )
                }
            }
        }
    }

    /** Bỏ qua thời gian nghỉ — tập tiếp ngay. */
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

    override fun onCleared() {
        super.onCleared()
        stopTimer()
    }
}
