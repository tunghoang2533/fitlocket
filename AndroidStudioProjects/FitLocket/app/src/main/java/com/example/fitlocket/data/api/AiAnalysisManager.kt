package com.example.fitlocket.data.api

import com.example.fitlocket.BuildConfig
import com.example.fitlocket.ble.ScaleData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

/**
 * Quản lý phiên chat với AI (Groq API via OpenAI-compatible endpoint).
 * Hỗ trợ streaming SSE để hiện chữ dần.
 *
 * 🔑 Lấy API Key tại: https://console.groq.com
 * Sau đó thêm vào file local.properties:
 *   GROQ_API_KEY=gsk_your_key_here
 *
 * Hoặc set biến môi trường:
 *   export GROQ_API_KEY="gsk_your_key_here"
 */
class AiAnalysisManager {

    private val apiKey: String = BuildConfig.GROQ_API_KEY
    private val apiUrl: String = BuildConfig.AI_API_URL
    private val model: String = BuildConfig.AI_MODEL

    // Lịch sử hội thoại: list messages theo format OpenAI
    private val chatMessages = mutableListOf<JSONObject>()

    /** Xoá lịch sử chat. */
    fun clearChat() {
        chatMessages.clear()
    }

    /**
     * Bắt đầu phiên tư vấn sức khoẻ — phân tích chỉ số.
     * Kết quả trả về theo dạng streaming (từng chunk).
     *
     * @param onChunk được gọi mỗi khi có chunk chữ mới từ AI.
     * @param onComplete được gọi khi hoàn tất, kèm toàn bộ nội dung.
     * @param onError được gọi khi có lỗi.
     */
    suspend fun startHealthChatStreaming(
        scaleData: ScaleData,
        userAge: Int,
        userHeight: Int,
        userGoal: String,
        onChunk: (String) -> Unit,
        onComplete: (String) -> Unit,
        onError: (String) -> Unit
    ) = withContext(Dispatchers.IO) {
        chatMessages.clear()
        try {
            val systemPrompt = buildString {
                appendLine("Bạn là một Chuyên gia dinh dưỡng và Huấn luyện viên cá nhân (PT) chuyên nghiệp, tên là **FitBot**.")
                appendLine("Hãy phân tích các chỉ số sức khỏe từ cân thông minh và đưa ra lời khuyên chi tiết, hữu ích.")
                appendLine()
                appendLine("THÔNG TIN NGƯỜI DÙNG:")
                appendLine("- Tuổi: ${userAge}, Chiều cao: ${userHeight} cm, Mục tiêu: ${userGoal}")
                appendLine()
                appendLine("CÁC CHỈ SỐ CƠ THỂ (đo từ cân thông minh):")
                appendLine("- Cân nặng: ${scaleData.weight} kg")
                appendLine("- BMI: ${scaleData.bmi}")
                appendLine("- Tỷ lệ mỡ: ${scaleData.fatPercentage}% (trọng lượng mỡ: ${scaleData.fatMass} kg)")
                appendLine("- Cơ bắp gắn xương: ${scaleData.skeletalMusclePercentage}% (${scaleData.skeletalMuscleMass} kg)")
                appendLine("- Tổng lượng cơ: ${scaleData.musclePercentage}% (${scaleData.muscleMass} kg)")
                appendLine("- Lượng nước: ${scaleData.waterPercentage}% (${scaleData.waterMass} kg)")
                appendLine("- Mỡ nội tạng: ${scaleData.visceralFat}")
                appendLine("- Lượng xương: ${scaleData.boneMass} kg")
                appendLine("- BMR (trao đổi chất cơ bản): ${scaleData.bmr} kcal")
                appendLine("- Chất đạm: ${scaleData.proteinPercentage}%")
                appendLine("- Béo phì: ${scaleData.obesityPercentage}%")
                appendLine("- Tuổi trao đổi chất: ${scaleData.metabolicAge}")
                appendLine("- LBM (khối lượng cơ thể không mỡ): ${scaleData.lbm} kg")
                appendLine()
                appendLine("YÊU CẦU PHẢN HỒI:")
                appendLine("Trả lời bằng tiếng Việt, ngắn gọn, chuyên nghiệp, chia làm 3 phần rõ ràng:")
                appendLine()
                appendLine("📊 **ĐÁNH GIÁ TIẾN ĐỘ**")
                appendLine("Nhận xét 1-2 câu về tình trạng hiện tại (dựa trên mỡ/cơ/BMR, không chỉ cân nặng).")
                appendLine()
                appendLine("🥗 **GỢI Ý THỰC ĐƠN**")
                appendLine("Tính toán lượng Calo mục tiêu và lượng Protein (gram) cần nạp dựa trên BMR và mục tiêu.")
                appendLine()
                appendLine("🏋️ **HƯỚNG DẪN BÀI TẬP**")
                appendLine("Đề xuất bài tập phù hợp với tỷ lệ cơ/mỡ hiện tại.")
                appendLine("Nếu mỡ nội tạng cao (${scaleData.visceralFat}) hoặc BMI cao, đặc biệt chú ý nhắc tránh chấn thương khớp gối.")
                appendLine()
                appendLine("⚠️ **Lưu ý:** Cuối tin nhắn, hãy gợi ý người dùng có thể hỏi thêm về các chủ đề như thực đơn chi tiết, bài tập cụ thể, hoặc giải thích chỉ số.")
            }

            val systemMsg = JSONObject().apply {
                put("role", "system")
                put("content", systemPrompt)
            }
            val userMsg = JSONObject().apply {
                put("role", "user")
                put("content", "Hãy phân tích chỉ số sức khỏe của tôi dựa trên thông tin trên.")
            }

            val fullText = callGrokApiStreaming(listOf(systemMsg, userMsg), onChunk)

            if (fullText.isNotEmpty()) {
                chatMessages.add(systemMsg)
                chatMessages.add(JSONObject().apply {
                    put("role", "assistant")
                    put("content", fullText)
                })
                onComplete(fullText)
            } else {
                onError("AI không có phản hồi.")
            }
        } catch (e: Exception) {
            onError("❌ **Lỗi kết nối AI:** ${e.localizedMessage}")
        }
    }

    /**
     * Bắt đầu phiên tư vấn dựa trên LỊCH SỬ CÂN của thành viên (không cần đo thực tế).
     * Gửi biểu đồ xu hướng cân nặng + chỉ số theo thời gian để AI phân tích.
     */
    suspend fun startHealthChatWithHistoryStreaming(
        userName: String,
        userAge: Int,
        userHeight: Int,
        userGoal: String,
        weightHistory: List<com.example.fitlocket.data.model.WeightMetric>,
        onChunk: (String) -> Unit,
        onComplete: (String) -> Unit,
        onError: (String) -> Unit
    ) = withContext(Dispatchers.IO) {
        chatMessages.clear()
        try {
            // Tính xu hướng
            val sortedHistory = weightHistory.sortedBy { it.timestamp }
            val first = sortedHistory.firstOrNull()
            val last = sortedHistory.lastOrNull()
            val weightChange = if (first != null && last != null) {
                String.format("%.1f", last.weight - first.weight)
            } else "?"
            val weightChangeDir = if (first != null && last != null) {
                when {
                    last.weight - first.weight > 1 -> "tăng"
                    last.weight - first.weight < -1 -> "giảm"
                    else -> "ổn định"
                }
            } else "?"

            // Tính trung bình
            val avgWeight = if (sortedHistory.isNotEmpty()) {
                String.format("%.1f", sortedHistory.map { it.weight }.average())
            } else "?"

            // Build bảng lịch sử (tối đa 30 dòng)
            val historyTable = buildString {
                appendLine("| STT | Ngày | Cân nặng | BMI | Mỡ % | Cơ % | Nước % |")
                appendLine("|-----|------|----------|-----|------|------|--------|")
                sortedHistory.takeLast(30).forEachIndexed { idx, m ->
                    val date = java.text.SimpleDateFormat("dd/MM", java.util.Locale.getDefault())
                        .format(java.util.Date(m.timestamp))
                    appendLine("| ${idx + 1} | $date | ${String.format("%.1f", m.weight)} kg | ${String.format("%.1f", m.bmi)} | ${String.format("%.1f", m.fatPercentage)}% | ${String.format("%.1f", m.musclePercentage)}% | ${String.format("%.1f", m.waterPercentage)}% |")
                }
            }

            val systemPrompt = buildString {
                appendLine("Bạn là một Chuyên gia dinh dưỡng và Huấn luyện viên cá nhân (PT) chuyên nghiệp, tên là **FitBot**.")
                appendLine("Hãy phân tích xu hướng sức khỏe dựa trên lịch sử cân nặng và đưa ra lời khuyên chi tiết.")
                appendLine()
                appendLine("THÔNG TIN NGƯỜI DÙNG:")
                appendLine("- Tên: $userName")
                appendLine("- Tuổi: $userAge, Chiều cao: $userHeight cm, Mục tiêu: $userGoal")
                appendLine()
                appendLine("TỔNG QUAN LỊCH SỬ (${sortedHistory.size} lần đo):")
                appendLine("- Cân nặng đầu: ${first?.weight?.let { String.format("%.1f", it) } ?: "?"} kg")
                appendLine("- Cân nặng hiện tại: ${last?.weight?.let { String.format("%.1f", it) } ?: "?"} kg")
                appendLine("- Trung bình: $avgWeight kg")
                appendLine("- Xu hướng: $weightChangeDir ($weightChange kg)")
                appendLine()
                appendLine("CHI TIẾT LỊCH SỬ (30 lần đo gần nhất):")
                appendLine(historyTable)
                appendLine()
                appendLine("YÊU CẦU PHẢN HỒI:")
                appendLine("Trả lời bằng tiếng Việt, ngắn gọn, chuyên nghiệp, chia làm 3 phần:")
                appendLine()
                appendLine("📊 **ĐÁNH GIÁ XU HƯỚNG**")
                appendLine("Nhận xét về xu hướng cân nặng (tăng/giảm/ổn định), tốc độ thay đổi.")
                appendLine("So sánh BMI và mỡ % qua thời gian.")
                appendLine()
                appendLine("🥗 **GỢI Ý DINH DƯỠNG**")
                appendLine("Dựa trên xu hướng hiện tại, đề xuất điều chỉnh chế độ ăn.")
                appendLine("Tính lượng calo và protein cần thiết.")
                appendLine()
                appendLine("🏋️ **BÀI TẬP PHÙ HỢP**")
                appendLine("Đề xuất bài tập dựa trên tình trạng cơ thể.")
                appendLine()
                appendLine("⚠️ **Lưu ý:** Cuối tin nhắn, hãy gợi ý người dùng có thể hỏi thêm về thực đơn chi tiết, bài tập cụ thể, hoặc so sánh các chỉ số.")
            }

            val systemMsg = JSONObject().apply {
                put("role", "system")
                put("content", systemPrompt)
            }
            val userMsg = JSONObject().apply {
                put("role", "user")
                put("content", "Hãy phân tích xu hướng sức khỏe của tôi dựa trên lịch sử trên.")
            }

            val fullText = callGrokApiStreaming(listOf(systemMsg, userMsg), onChunk)

            if (fullText.isNotEmpty()) {
                chatMessages.add(systemMsg)
                chatMessages.add(JSONObject().apply {
                    put("role", "assistant")
                    put("content", fullText)
                })
                onComplete(fullText)
            } else {
                onError("AI không có phản hồi.")
            }
        } catch (e: Exception) {
            onError("❌ **Lỗi kết nối AI:** ${e.localizedMessage}")
        }
    }

    /**
     * Tạo bài tập thể dục theo yêu cầu của người dùng (streaming).
     * Không dùng chat history — mỗi lần là một prompt riêng.
     */
    suspend fun generateWorkoutStreaming(
        userRequest: String,
        userName: String = "",
        userAge: Int = 0,
        userGoal: String = "",
        onChunk: (String) -> Unit,
        onComplete: (String) -> Unit,
        onError: (String) -> Unit
    ) = withContext(Dispatchers.IO) {
        try {
            val systemPrompt = buildString {
                appendLine("Bạn là Huấn luyện viên cá nhân (PT) chuyên nghiệp, tên FitBot.")
                appendLine("Tạo bài tập thể dục CHI TIẾT, CỤ THỂ dựa trên yêu cầu của người dùng.")
                if (userName.isNotEmpty()) {
                    appendLine("Người tập: $userName${if (userAge > 0) ", $userAge tuổi" else ""}")
                }
                if (userGoal.isNotEmpty()) {
                    appendLine("Mục tiêu: $userGoal")
                }
                appendLine()
                appendLine("YÊU CẦU ĐỊNH DẠNG:")
                appendLine("Trả lời bằng tiếng Việt, trình bày RÕ RÀNG với cấu trúc sau:")
                appendLine()
                appendLine("🏋️ **TÊN BÀI TẬP**")
                appendLine("- Mục tiêu: (ngắn gọn)")
                appendLine("- Thời gian: (phút)")
                appendLine("- Độ khó: Dễ/Trung bình/Khó")
                appendLine("- Dụng cụ: ...")
                appendLine()
                appendLine("📋 **CÁC ĐỘNG TÁC**")
                appendLine("Liệt kê từng động tác theo số thứ tự, mỗi động tác gồm:")
                appendLine("- Tên động tác")
                appendLine("- Số reps/hiệp")
                appendLine("- Hướng dẫn ngắn (1-2 câu)")
                appendLine("- Lưu ý kỹ thuật nếu có")
                appendLine()
                appendLine("⚠️ **LƯU Ý**")
                appendLine("- Cảnh báo an toàn nếu cần")
                appendLine("- Gợi ý điều chỉnh cho người mới")
                appendLine()
                appendLine("Cuối cùng hỏi người dùng có muốn điều chỉnh bài tập không.")
            }

            val systemMsg = JSONObject().apply {
                put("role", "system")
                put("content", systemPrompt)
            }
            val userMsg = JSONObject().apply {
                put("role", "user")
                put("content", userRequest)
            }

            val fullText = callGrokApiStreaming(listOf(systemMsg, userMsg), onChunk)

            if (fullText.isNotEmpty()) {
                onComplete(fullText)
            } else {
                onError("AI không tạo được bài tập. Vui lòng thử lại.")
            }
        } catch (e: Exception) {
            onError("❌ Lỗi kết nối AI: ${e.localizedMessage}")
        }
    }

    /**
     * Gửi tin nhắn follow-up trong phiên tư vấn hiện tại (streaming).
     *
     * @param onChunk được gọi mỗi khi có chunk chữ mới từ AI.
     * @param onComplete được gọi khi hoàn tất, kèm toàn bộ nội dung.
     * @param onError được gọi khi có lỗi.
     */
    suspend fun sendFollowUpStreaming(
        userQuestion: String,
        onChunk: (String) -> Unit,
        onComplete: (String) -> Unit,
        onError: (String) -> Unit
    ) = withContext(Dispatchers.IO) {
        try {
            val userMsg = JSONObject().apply {
                put("role", "user")
                put("content", userQuestion)
            }

            val allMessages = chatMessages.toList() + userMsg
            val fullText = callGrokApiStreaming(allMessages, onChunk)

            if (fullText.isNotEmpty()) {
                chatMessages.add(userMsg)
                chatMessages.add(JSONObject().apply {
                    put("role", "assistant")
                    put("content", fullText)
                })
                onComplete(fullText)
            } else {
                onError("AI không có phản hồi.")
            }
        } catch (e: Exception) {
            onError("❌ Lỗi: ${e.localizedMessage}")
        }
    }

    /**
     * Gọi Grok API ở chế độ streaming (SSE).
     * POST https://api.x.ai/v1/chat/completions với stream=true
     *
     * Đọc từng dòng: data: {"choices":[{"delta":{"content":"..."}}]}
     * Kết thúc: data: [DONE]
     */
    private suspend fun callGrokApiStreaming(
        messages: List<JSONObject>,
        onChunk: (String) -> Unit
    ): String {
        if (apiKey.isBlank() || apiKey == "YOUR_API_KEY") {
            onChunk("⚠️ Bạn cần nhập Grok API Key trước!")
            return ""
        }

        val requestBody = JSONObject().apply {
            put("model", model)
            put("messages", JSONArray(messages))
            put("temperature", 0.7)
            put("max_tokens", 2048)
            put("stream", true)
        }

        var connection: HttpURLConnection? = null
        return try {
            connection = URL(apiUrl).openConnection() as HttpURLConnection
            connection.apply {
                requestMethod = "POST"
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Authorization", "Bearer $apiKey")
                setRequestProperty("Accept", "text/event-stream")
                doOutput = true
                connectTimeout = 30000
                readTimeout = 60000
            }

            // Ghi body
            OutputStreamWriter(connection.outputStream).use { writer ->
                writer.write(requestBody.toString())
                writer.flush()
            }

            val responseCode = connection.responseCode
            if (responseCode !in 200..299) {
                val errorText = BufferedReader(InputStreamReader(connection.errorStream)).use { it.readText() }
                val errorMsg = try {
                    JSONObject(errorText).optJSONObject("error")?.optString("message") ?: errorText
                } catch (_: Exception) { errorText }
                val fullErrMsg = if (responseCode == 400) {
                    "❌ Lỗi API (400): Request không hợp lệ.\n" +
                    "🔍 Nguyên nhân có thể:\n" +
                    "1. Model '$model' không đúng — thử grok-2-1212 hoặc grok-beta\n" +
                    "2. Thiếu user message trong request\n" +
                    "3. API Key không có quyền truy cập model này\n" +
                    "📎 Chi tiết: $errorMsg"
                } else {
                    "❌ Lỗi API ($responseCode): $errorMsg"
                }
                onChunk(fullErrMsg)
                return fullErrMsg
            }

            val fullText = StringBuilder()
            val reader = BufferedReader(InputStreamReader(connection.inputStream))
            val startTime = System.currentTimeMillis()
            val maxWaitMs = 30000L
            var hasReceivedAnyChunk = false

            var line: String?
            while (reader.readLine().also { line = it } != null) {
                // Timeout tổng: 30s nếu không nhận được chunk nào, 60s nếu có rồi
                val elapsed = System.currentTimeMillis() - startTime
                if (!hasReceivedAnyChunk && elapsed > maxWaitMs) {
                    val errMsg = "⚠️ Hết thời gian chờ (30s) — API không phản hồi. Vui lòng thử lại sau."
                    onChunk(errMsg)
                    return errMsg
                }
                if (hasReceivedAnyChunk && elapsed > 60000) break
                val l = line ?: continue
                if (l.startsWith("data: ")) {
                    val data = l.removePrefix("data: ").trim()
                    if (data == "[DONE]") break

                    try {
                        val json = JSONObject(data)
                        val choices = json.optJSONArray("choices")
                        if (choices != null && choices.length() > 0) {
                            val delta = choices.getJSONObject(0).optJSONObject("delta")
                            val content = delta?.optString("content", "") ?: ""
                            if (content.isNotEmpty()) {
                                fullText.append(content)
                                onChunk(content)
                            }
                        }
                    } catch (_: Exception) { /* Bỏ qua dòng không parse được */ }
                }
            }

            fullText.toString()
        } catch (e: Exception) {
            val fullErrMsg = "❌ Lỗi kết nối: ${e.localizedMessage}"
            onChunk(fullErrMsg)
            fullErrMsg
        } finally {
            connection?.disconnect()
        }
    }
}
