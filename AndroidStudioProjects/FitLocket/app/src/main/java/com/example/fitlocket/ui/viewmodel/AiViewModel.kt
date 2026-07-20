package com.example.fitlocket.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.fitlocket.ble.ScaleData
import com.example.fitlocket.data.api.AiAnalysisManager
import com.example.fitlocket.data.database.AppDatabase
import com.example.fitlocket.data.model.ChatSession
import com.example.fitlocket.data.model.CustomWorkoutDay
import com.example.fitlocket.data.model.User
import com.example.fitlocket.data.model.WeightMetric
import com.example.fitlocket.data.repository.FitRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** Vai trò của người gửi trong chat. */
enum class MessageRole { USER, AI, SYSTEM }

/** Một tin nhắn trong hội thoại. */
data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val role: MessageRole,
    val timestamp: Long = System.currentTimeMillis()
)

data class ParsedSuggestion(
    val singleDayExercises: List<ParsedExercise>? = null,
    val weeklyWorkouts: Map<Int, List<ParsedExercise>>? = null
)

/** Trạng thái toàn bộ màn hình AI Chat. */
data class AiChatState(
    val messages: List<ChatMessage> = emptyList(),
    val isLoading: Boolean = false,
    val inputText: String = "",
    val hasData: Boolean = false,
    val sessions: List<ChatSession> = emptyList(),
    val selectedMemberId: Int = 0,
    val selectedMemberName: String = "",
    val weightHistory: List<WeightMetric> = emptyList(),
    val members: List<User> = emptyList(),
    val isLoadingHistory: Boolean = false,
    // Bài tập được AI đề xuất (nếu có)
    val suggestedWorkoutExercises: List<ParsedExercise>? = null,
    val suggestedWeeklyWorkouts: Map<Int, List<ParsedExercise>>? = null
)

class AiViewModel(application: Application) : AndroidViewModel(application) {
    private val aiManager = AiAnalysisManager()
    private val repository: FitRepository

    private val _state = MutableStateFlow(AiChatState())
    val state: StateFlow<AiChatState> = _state.asStateFlow()

    init {
        val db = AppDatabase.getDatabase(application)
        repository = FitRepository(db.fitDao())
        loadSessions()
        loadMembers()
    }

    /** Tải danh sách session đã lưu. */
    private fun loadSessions() {
        viewModelScope.launch {
            repository.allChatSessions.collect { sessions ->
                _state.value = _state.value.copy(sessions = sessions)
            }
        }
    }

    /** Tải danh sách thành viên để chọn. */
    private fun loadMembers() {
        viewModelScope.launch {
            repository.allUsers.collect { users ->
                _state.value = _state.value.copy(members = users)
                // Tự động chọn thành viên đầu tiên nếu chưa chọn ai
                if (_state.value.selectedMemberId == 0 && users.isNotEmpty()) {
                    selectMember(users.first().id, users.first().name)
                }
            }
        }
    }

    /** Chọn thành viên cho AI tư vấn. */
    fun selectMember(userId: Int, userName: String) {
        if (_state.value.selectedMemberId == userId) return
        // Xoá chat cũ + AI history khi chuyển member
        aiManager.clearChat()
        _state.value = _state.value.copy(
            selectedMemberId = userId,
            selectedMemberName = userName,
            messages = emptyList(),
            isLoadingHistory = true,
            hasData = false,
            suggestedWorkoutExercises = null
        )
        viewModelScope.launch {
            val metrics = withContext(Dispatchers.IO) {
                try {
                    repository.getWeightMetricsByUserId(userId).first()
                } catch (_: Exception) { emptyList() }
            }
            _state.value = _state.value.copy(
                weightHistory = metrics,
                isLoadingHistory = false
            )
            // Tự động phân tích với lịch sử
            startAnalysisWithHistory(userId)
        }
    }

    /**
     * Bắt đầu phân tích dựa trên lịch sử cân của thành viên (không cần cân thực tế).
     */
    private suspend fun startAnalysisWithHistory(userId: Int) {
        val state = _state.value
        if (state.weightHistory.isEmpty()) return

        // Lấy thông tin user từ members list
        val user = state.members.find { it.id == userId } ?: return

        val initialAiMessage = ChatMessage(text = "", role = MessageRole.AI)
        _state.value = _state.value.copy(
            hasData = true,
            isLoading = true,
            messages = listOf(initialAiMessage),
            suggestedWorkoutExercises = null
        )

        val historyToSend = state.weightHistory.take(30) // gửi tối đa 30 bản ghi
        val currentWorkouts = getCurrentWorkoutsText()

        aiManager.startHealthChatWithHistoryStreaming(
            userName = user.name,
            userAge = user.actualAge,
            userHeight = user.height.toInt(),
            userGoal = user.goal.ifEmpty { "Cải thiện sức khỏe" },
            weightHistory = historyToSend,
            currentWorkoutsText = currentWorkouts,
            onChunk = { chunk ->
                val msgs = _state.value.messages.toMutableList()
                val lastIdx = msgs.lastIndex
                if (lastIdx >= 0) {
                    msgs[lastIdx] = msgs[lastIdx].copy(text = msgs[lastIdx].text + chunk)
                    _state.value = _state.value.copy(messages = msgs)
                }
            },
            onComplete = { fullText ->
                // Parse workout suggestion from response
                val (cleanText, suggestion) = parseSuggestedWorkoutFromText(fullText)
                val msgs = _state.value.messages.toMutableList()
                val lastIdx = msgs.lastIndex
                if (lastIdx >= 0) {
                    msgs[lastIdx] = msgs[lastIdx].copy(text = cleanText)
                }
                _state.value = _state.value.copy(
                    messages = msgs,
                    isLoading = false,
                    suggestedWorkoutExercises = suggestion?.singleDayExercises,
                    suggestedWeeklyWorkouts = suggestion?.weeklyWorkouts
                )
                saveCurrentSession()
            },
            onError = { error ->
                val msgs = _state.value.messages.toMutableList()
                val lastIdx = msgs.lastIndex
                if (lastIdx >= 0) {
                    val currentText = msgs[lastIdx].text
                    val newText = if (currentText.isBlank()) error else currentText
                    msgs[lastIdx] = msgs[lastIdx].copy(text = newText)
                    _state.value = _state.value.copy(messages = msgs)
                }
                _state.value = _state.value.copy(isLoading = false)
            }
        )
    }

    /** Lưu messages hiện tại thành một session. */
    private fun saveCurrentSession() {
        val msgsToSave = _state.value.messages
        viewModelScope.launch {
            if (msgsToSave.isEmpty()) return@launch

            val hasContent = msgsToSave.any { it.role == MessageRole.AI && it.text.isNotBlank() }
            if (!hasContent) return@launch

            val json = JSONArray().apply {
                msgsToSave.forEach { msg ->
                    put(JSONObject().apply {
                        put("role", msg.role.name)
                        put("text", msg.text)
                        put("timestamp", msg.timestamp)
                    })
                }
            }
            val title = msgsToSave.firstOrNull { it.text.isNotBlank() }
                ?.text?.take(60)?.replace("\n", " ")?.trim()
                ?: "Tư vấn sức khỏe"

            val session = ChatSession(
                title = title,
                messagesJson = json.toString(),
                userId = _state.value.selectedMemberId
            )
            repository.insertChatSession(session)
        }
    }

    /** Xem một session cũ — load messages vào current chat. */
    fun loadSession(session: ChatSession) {
        aiManager.clearChat()
        val messages = parseMessagesJson(session.messagesJson)
        _state.value = _state.value.copy(
            messages = messages,
            isLoading = false,
            hasData = true,
            suggestedWorkoutExercises = null
        )
    }

    /** Parse JSON string → List<ChatMessage> */
    private fun parseMessagesJson(json: String): List<ChatMessage> {
        val list = mutableListOf<ChatMessage>()
        try {
            val arr = JSONArray(json)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list.add(
                    ChatMessage(
                        text = obj.optString("text", ""),
                        role = try {
                            MessageRole.valueOf(obj.optString("role", "AI"))
                        } catch (_: Exception) { MessageRole.AI },
                        timestamp = obj.optLong("timestamp", System.currentTimeMillis())
                    )
                )
            }
        } catch (e: Exception) {
            android.util.Log.e("AiViewModel", "Error parsing chat messages json", e)
        }
        return list
    }

    /** Xoá một session. */
    fun deleteSession(session: ChatSession) {
        viewModelScope.launch {
            repository.deleteChatSession(session)
        }
    }

    /** Gửi tin nhắn từ người dùng → AI trả lời (streaming). */
    fun sendMessage(text: String) {
        if (text.isBlank()) return

        val userMessage = ChatMessage(text = text, role = MessageRole.USER)
        val pendingAiMessage = ChatMessage(text = "", role = MessageRole.AI)

        _state.value = _state.value.copy(
            messages = _state.value.messages + userMessage + pendingAiMessage,
            inputText = "",
            isLoading = true,
            suggestedWorkoutExercises = null
        )

        viewModelScope.launch {
            val currentWorkouts = getCurrentWorkoutsText()
            aiManager.sendFollowUpStreaming(
                userQuestion = text,
                currentWorkoutsText = currentWorkouts,
                onChunk = { chunk ->
                    val msgs = _state.value.messages.toMutableList()
                    val lastIdx = msgs.lastIndex
                    if (lastIdx >= 0) {
                        msgs[lastIdx] = msgs[lastIdx].copy(text = msgs[lastIdx].text + chunk)
                        _state.value = _state.value.copy(messages = msgs)
                    }
                },
                onComplete = { fullText ->
                    // Parse workout suggestion from response
                    val (cleanText, suggestion) = parseSuggestedWorkoutFromText(fullText)
                    val msgs = _state.value.messages.toMutableList()
                    val lastIdx = msgs.lastIndex
                    if (lastIdx >= 0) {
                        msgs[lastIdx] = msgs[lastIdx].copy(text = cleanText)
                    }
                    _state.value = _state.value.copy(
                        messages = msgs,
                        isLoading = false,
                        suggestedWorkoutExercises = suggestion?.singleDayExercises,
                        suggestedWeeklyWorkouts = suggestion?.weeklyWorkouts
                    )
                    saveCurrentSession()
                },
                onError = { error ->
                    val msgs = _state.value.messages.toMutableList()
                    val lastIdx = msgs.lastIndex
                    if (lastIdx >= 0) {
                        val currentText = msgs[lastIdx].text
                        val newText = if (currentText.isBlank()) error else currentText
                        msgs[lastIdx] = msgs[lastIdx].copy(text = newText)
                        _state.value = _state.value.copy(messages = msgs)
                    }
                    _state.value = _state.value.copy(isLoading = false)
                }
            )
        }
    }

    /** Bắt đầu phân tích sức khỏe với dữ liệu từ cân (streaming). */
    fun startAnalysis(
        userName: String,
        scaleData: ScaleData,
        userAge: Int,
        userHeight: Int,
        userGoal: String
    ) {
        if (_state.value.messages.isNotEmpty()) return

        val initialAiMessage = ChatMessage(text = "", role = MessageRole.AI)

        _state.value = _state.value.copy(
            hasData = true,
            isLoading = true,
            messages = listOf(initialAiMessage),
            suggestedWorkoutExercises = null
        )

        viewModelScope.launch {
            val currentWorkouts = getCurrentWorkoutsText()
            aiManager.startHealthChatStreaming(
                userName = userName,
                scaleData = scaleData,
                userAge = userAge,
                userHeight = userHeight,
                userGoal = userGoal,
                currentWorkoutsText = currentWorkouts,
                onChunk = { chunk ->
                    val msgs = _state.value.messages.toMutableList()
                    val lastIdx = msgs.lastIndex
                    if (lastIdx >= 0) {
                        msgs[lastIdx] = msgs[lastIdx].copy(text = msgs[lastIdx].text + chunk)
                        _state.value = _state.value.copy(messages = msgs)
                    }
                },
                onComplete = { fullText ->
                    // Parse workout suggestion from response
                    val (cleanText, suggestion) = parseSuggestedWorkoutFromText(fullText)
                    val msgs = _state.value.messages.toMutableList()
                    val lastIdx = msgs.lastIndex
                    if (lastIdx >= 0) {
                        msgs[lastIdx] = msgs[lastIdx].copy(text = cleanText)
                    }
                    _state.value = _state.value.copy(
                        messages = msgs,
                        isLoading = false,
                        suggestedWorkoutExercises = suggestion?.singleDayExercises,
                        suggestedWeeklyWorkouts = suggestion?.weeklyWorkouts
                    )
                    saveCurrentSession()
                },
                onError = { error ->
                    val msgs = _state.value.messages.toMutableList()
                    val lastIdx = msgs.lastIndex
                    if (lastIdx >= 0) {
                        val currentText = msgs[lastIdx].text
                        val newText = if (currentText.isBlank()) error else currentText
                        msgs[lastIdx] = msgs[lastIdx].copy(text = newText)
                        _state.value = _state.value.copy(messages = msgs)
                    }
                    _state.value = _state.value.copy(isLoading = false)
                }
            )
        }
    }

    /** Cập nhật input text. */
    fun updateInput(text: String) {
        _state.value = _state.value.copy(inputText = text)
    }

    /** Xoá toàn bộ hội thoại và bắt đầu lại. */
    fun clearChat() {
        aiManager.clearChat()
        val currentMemberId = _state.value.selectedMemberId
        val currentMembers = _state.value.members
        val currentMemberName = _state.value.selectedMemberName
        _state.value = AiChatState(
            hasData = currentMemberId > 0,
            sessions = _state.value.sessions,
            members = currentMembers,
            selectedMemberId = currentMemberId,
            selectedMemberName = currentMemberName,
            weightHistory = _state.value.weightHistory
        )
        // Tự động phân tích lại dựa trên lịch sử
        if (currentMemberId > 0 && _state.value.weightHistory.isNotEmpty()) {
            viewModelScope.launch {
                startAnalysisWithHistory(currentMemberId)
            }
        }
    }

    /** Đặt trạng thái hasData. */
    fun setHasData(has: Boolean) {
        _state.value = _state.value.copy(hasData = has)
    }

    // ========================================================================
    //  WORKOUT SUGGESTION INTEGRATION
    // ========================================================================

    /**
     * Lấy lịch tập hiện tại (từ Room DB) và định dạng thành text để gửi cho AI.
     */
    private suspend fun getCurrentWorkoutsText(): String {
        return withContext(Dispatchers.IO) {
            try {
                val customDays = repository.getAllCustomWorkoutDays().first()
                val customMap = customDays.associateBy { it.dayIndex }

                buildString {
                    val todayOfWeek = java.time.LocalDate.now().dayOfWeek.value
                    val dayNames = listOf("Thứ hai", "Thứ ba", "Thứ tư", "Thứ năm", "Thứ sáu", "Thứ bảy", "Chủ nhật")
                    val todayName = dayNames.getOrElse(todayOfWeek - 1) { "Thứ hai" }
                    appendLine("Hôm nay là: $todayName.")
                    appendLine("📋 LỊCH TẬP LUYỆN HIỆN TẠI:")
                    for (i in 0..6) {
                        val dayDefault = defaultWeeklyWorkouts[i]
                        val customDay = customMap[i]
                        val exercises = if (customDay != null && !dayDefault.isRestDay) {
                            parseExercisesFromJson(customDay.exercisesJson)
                        } else {
                            dayDefault.exercises
                        }
                        appendLine("- ${dayDefault.dayName} (${dayDefault.title}):")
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
            } catch (_: Exception) {
                ""
            }
        }
    }

    /**
     * Áp dụng bài tập AI đề xuất vào một ngày cụ thể.
     * Lưu vào Room DB (custom_workout_days).
     */
    fun applySuggestedWorkout(dayIndex: Int, exercises: List<ParsedExercise>) {
        if (exercises.isEmpty() || dayIndex < 0 || dayIndex > 6) return
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                val json = exercisesToJson(exercises)
                repository.upsertCustomWorkoutDay(
                    CustomWorkoutDay(dayIndex = dayIndex, exercisesJson = json)
                )
            }
            // Xoá suggestion sau khi áp dụng
            _state.value = _state.value.copy(suggestedWorkoutExercises = null)
        }
    }

    /**
     * Áp dụng toàn bộ lịch tập tuần do AI đề xuất.
     */
    fun applySuggestedWeeklyWorkout(weeklyMap: Map<Int, List<ParsedExercise>>) {
        if (weeklyMap.isEmpty()) return
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                weeklyMap.forEach { (dayIndex, exercises) ->
                    val json = exercisesToJson(exercises)
                    repository.upsertCustomWorkoutDay(
                        CustomWorkoutDay(dayIndex = dayIndex, exercisesJson = json)
                    )
                }
            }
            dismissSuggestedWorkout()
        }
    }

    /** Xoá đề xuất bài tập mà không lưu gì. */
    fun dismissSuggestedWorkout() {
        _state.value = _state.value.copy(
            suggestedWorkoutExercises = null,
            suggestedWeeklyWorkouts = null
        )
    }
}

// ========================================================================
//  PACKAGE-LEVEL HELPERS (reused by WorkoutViewModel for survey flow)
// ========================================================================

/**
 * Phân tích khối JSON đề xuất bài tập từ phản hồi của AI.
 * Trả về (text_sạch, danh_sách_bài_tập_hoặc_null).
 *
 * Định dạng JSON ở cuối phản hồi:
 * {"action":"suggest_workout","exercises":[...]}
 */
fun parseExercisesFromJsonArray(arr: org.json.JSONArray?): List<ParsedExercise> {
    if (arr == null) return emptyList()
    val exercises = mutableListOf<ParsedExercise>()
    for (i in 0 until arr.length()) {
        val obj = arr.getJSONObject(i)
        exercises.add(
            ParsedExercise(
                name = obj.optString("name", "Bài tập"),
                sets = obj.optInt("sets", 3),
                reps = if (obj.isNull("reps")) null else obj.optInt("reps", -1).let { if (it < 0) null else it },
                durationSeconds = if (obj.isNull("durationSeconds")) null else obj.optInt("durationSeconds", -1).let { if (it < 0) null else it },
                restSeconds = obj.optInt("restSeconds", 60),
                notes = obj.optString("notes", ""),
                weightKg = if (obj.isNull("weightKg")) null else obj.optDouble("weightKg", -1.0).let { if (it < 0) null else it },
                emoji = obj.optString("emoji", "💪"),
                muscleGroupEmoji = obj.optString("muscleGroupEmoji", "💪")
            )
        )
    }
    return exercises
}

fun parseSuggestedWorkoutFromText(text: String): Pair<String, ParsedSuggestion?> {
    if (text.isBlank()) return text to null

    val actionMarker1 = "\"action\":\"suggest_workout\""
    val actionMarker2 = "\"action\":\"suggest_weekly_workout\""
    val hasAction1 = text.contains(actionMarker1)
    val hasAction2 = text.contains(actionMarker2)
    if (!hasAction1 && !hasAction2) return text to null

    val jsonStart = if (hasAction1) text.indexOf(actionMarker1) else text.indexOf(actionMarker2)
    if (jsonStart < 0) return text to null

    // Tìm dấu { mở đầu — lùi về phía trước
    val braceStart = text.lastIndexOf('{', jsonStart)
    if (braceStart < 0) return text to null

    // Tìm dấu } kết thúc khớp với dấu { bắt đầu bằng cách đếm số lượng ngoặc nhọn lồng nhau
    var braceEnd = -1
    var openBracesCount = 0
    for (i in braceStart until text.length) {
        if (text[i] == '{') {
            openBracesCount++
        } else if (text[i] == '}') {
            openBracesCount--
            if (openBracesCount == 0) {
                braceEnd = i
                break
            }
        }
    }
    if (braceEnd < 0) return text to null

    // Lấy khối JSON
    val jsonStr = text.substring(braceStart, braceEnd + 1)
    val cleanText = text.substring(0, braceStart).trimEnd() + text.substring(braceEnd + 1).trimEnd()

    return try {
        val json = JSONObject(jsonStr)
        val action = json.optString("action", "")
        if (action == "suggest_workout") {
            val exercisesArr = json.optJSONArray("exercises")
            val exercises = parseExercisesFromJsonArray(exercisesArr)
            cleanText to ParsedSuggestion(singleDayExercises = exercises)
        } else if (action == "suggest_weekly_workout") {
            val daysArr = json.optJSONArray("days")
            val weeklyMap = mutableMapOf<Int, List<ParsedExercise>>()
            if (daysArr != null) {
                for (i in 0 until daysArr.length()) {
                    val dayObj = daysArr.getJSONObject(i)
                    val dayIndex = dayObj.optInt("dayIndex", -1)
                    val exercisesArr = dayObj.optJSONArray("exercises")
                    val exercises = parseExercisesFromJsonArray(exercisesArr)
                    if (dayIndex in 0..6) {
                        weeklyMap[dayIndex] = exercises
                    }
                }
            }
            cleanText to ParsedSuggestion(weeklyWorkouts = weeklyMap)
        } else {
            cleanText to null
        }
    } catch (_: Exception) {
        cleanText to null
    }
}
