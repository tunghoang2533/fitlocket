package com.example.fitlocket.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.fitlocket.ble.ScaleData
import com.example.fitlocket.data.api.AiAnalysisManager
import com.example.fitlocket.data.database.AppDatabase
import com.example.fitlocket.data.model.ChatSession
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
    val isLoadingHistory: Boolean = false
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
            hasData = false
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
            messages = listOf(initialAiMessage)
        )

        val historyToSend = state.weightHistory.take(30) // gửi tối đa 30 bản ghi

        aiManager.startHealthChatWithHistoryStreaming(
            userName = user.name,
            userAge = user.actualAge,
            userHeight = user.height.toInt(),
            userGoal = user.goal.ifEmpty { "Cải thiện sức khỏe" },
            weightHistory = historyToSend,
            onChunk = { chunk ->
                val msgs = _state.value.messages.toMutableList()
                val lastIdx = msgs.lastIndex
                if (lastIdx >= 0) {
                    msgs[lastIdx] = msgs[lastIdx].copy(text = msgs[lastIdx].text + chunk)
                    _state.value = _state.value.copy(messages = msgs)
                }
            },
            onComplete = { _ ->
                _state.value = _state.value.copy(isLoading = false)
                saveCurrentSession()
            },
            onError = { error ->
                val msgs = _state.value.messages.toMutableList()
                val lastIdx = msgs.lastIndex
                if (lastIdx >= 0) {
                    msgs[lastIdx] = msgs[lastIdx].copy(text = error)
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
            hasData = true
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
        } catch (_: Exception) {}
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
            isLoading = true
        )

        viewModelScope.launch {
            aiManager.sendFollowUpStreaming(
                userQuestion = text,
                onChunk = { chunk ->
                    val msgs = _state.value.messages.toMutableList()
                    val lastIdx = msgs.lastIndex
                    if (lastIdx >= 0) {
                        msgs[lastIdx] = msgs[lastIdx].copy(text = msgs[lastIdx].text + chunk)
                        _state.value = _state.value.copy(messages = msgs)
                    }
                },
                onComplete = { _ ->
                    _state.value = _state.value.copy(isLoading = false)
                    saveCurrentSession()
                },
                onError = { error ->
                    val msgs = _state.value.messages.toMutableList()
                    val lastIdx = msgs.lastIndex
                    if (lastIdx >= 0) {
                        msgs[lastIdx] = msgs[lastIdx].copy(text = error)
                        _state.value = _state.value.copy(messages = msgs)
                    }
                    _state.value = _state.value.copy(isLoading = false)
                }
            )
        }
    }

    /** Bắt đầu phân tích sức khỏe với dữ liệu từ cân (streaming). */
    fun startAnalysis(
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
            messages = listOf(initialAiMessage)
        )

        viewModelScope.launch {
            aiManager.startHealthChatStreaming(
                scaleData = scaleData,
                userAge = userAge,
                userHeight = userHeight,
                userGoal = userGoal,
                onChunk = { chunk ->
                    val msgs = _state.value.messages.toMutableList()
                    val lastIdx = msgs.lastIndex
                    if (lastIdx >= 0) {
                        msgs[lastIdx] = msgs[lastIdx].copy(text = msgs[lastIdx].text + chunk)
                        _state.value = _state.value.copy(messages = msgs)
                    }
                },
                onComplete = { _ ->
                    _state.value = _state.value.copy(isLoading = false)
                    saveCurrentSession()
                },
                onError = { error ->
                    val msgs = _state.value.messages.toMutableList()
                    val lastIdx = msgs.lastIndex
                    if (lastIdx >= 0) {
                        msgs[lastIdx] = msgs[lastIdx].copy(text = error)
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
}
