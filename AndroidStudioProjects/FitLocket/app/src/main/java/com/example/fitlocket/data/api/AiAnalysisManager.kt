package com.example.fitlocket.data.api

import com.example.fitlocket.BuildConfig
import com.example.fitlocket.ble.ScaleData
import com.example.fitlocket.data.model.WorkoutSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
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
 *   export GROQ_API_KEY=\"gsk_your_key_here\"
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
     * Hướng dẫn định dạng JSON đề xuất bài tập — dùng chung cho tất cả system prompt.
     */
    private val suggestWorkoutInstruction: String
        get() = buildString {
            appendLine()
            appendLine("KHẢ NĂNG ĐẶC BIỆT — Đề xuất bài tập có cấu trúc:")
            appendLine("1. Nếu người dùng yêu cầu chỉnh sửa hoặc đề xuất bài tập mới cho ngày hiện tại (Hôm nay), hãy đính kèm khối JSON ở cuối:")
            appendLine("{\"action\":\"suggest_workout\",\"exercises\":[{\"name\":\"Tên bài tập\",\"sets\":3,\"reps\":12,\"durationSeconds\":null,\"restSeconds\":60,\"notes\":\"Hướng dẫn\",\"emoji\":\"💪\",\"muscleGroupEmoji\":\"🏋️\"}]}")
            appendLine()
            appendLine("2. Nếu người dùng yêu cầu bạn lên lịch tập luyện cho CẢ TUẦN hoặc TOÀN BỘ CÁC NGÀY trong tuần (ví dụ: 'lên lịch tập cả tuần', 'lên plan tuần', v.v.), hãy đính kèm khối JSON hành động cả tuần ở cuối:")
            appendLine("{\"action\":\"suggest_weekly_workout\",\"days\":[{\"dayIndex\":0,\"exercises\":[{\"name\":\"Tên bài tập\",\"sets\":3,\"reps\":12,\"durationSeconds\":null,\"restSeconds\":60,\"notes\":\"Hướng dẫn\",\"emoji\":\"💪\",\"muscleGroupEmoji\":\"🏋️\"}]},{\"dayIndex\":1,\"exercises\":[]}]}")
            appendLine()
            appendLine("LƯU Ý QUAN TRỌNG:")
            appendLine("- Chỉ đính kèm JSON phù hợp khi người dùng yêu cầu cụ thể")
            appendLine("- JSON phải luôn ở cuối phản hồi, trên một dòng riêng")
            appendLine("- dayIndex chạy từ 0 (Thứ hai) đến 6 (Chủ nhật). Nếu ngày nào là ngày nghỉ, hãy cho \"exercises\": []")
            appendLine("- reps=null nếu tính theo giây, durationSeconds=null nếu tính theo lần")
        }

    companion object {
        /**
         * R4: Helper suy luận trình độ thể lực dựa trên số buổi tập đã hoàn thành.
         */
        @JvmStatic
        fun inferFitnessLevel(completedSessions: Int): String {
            return when {
                completedSessions < 10 -> "Beginner (Mới bắt đầu)"
                completedSessions < 30 -> "Intermediate (Trung cấp)"
                completedSessions < 60 -> "Advanced (Nâng cao)"
                else -> "Professional (Chuyên nghiệp)"
            }
        }
    }



    /**
     * Bắt đầu phiên tư vấn sức khoẻ — phân tích chỉ số.
     * Kết quả trả về theo dạng streaming (từng chunk).
     */
    suspend fun startHealthChatStreaming(
        userName: String,
        scaleData: ScaleData,
        userAge: Int,
        userHeight: Int,
        userGoal: String,
        currentWorkoutsText: String, // ignored
        consumedTodayText: String,
        ingredientsText: String,
        recentMealsText: String = "",
        userAllergies: String? = null,
        userMedicalConditions: String? = null,
        userDietaryPreferences: String? = null,
        onChunk: (String) -> Unit,
        onComplete: (String) -> Unit,
        onError: (String) -> Unit
    ) = withContext(Dispatchers.IO) {
        try {
            val systemPrompt = buildString {
                appendLine("Bạn là một Siêu đầu bếp và Chuyên gia dinh dưỡng chuyên nghiệp, tên là **MasterChef AI**.")
                appendLine("Nhiệm vụ của bạn là nhận danh sách các nguyên liệu từ người dùng, đánh giá xem chúng có phù hợp với thể trạng, lượng calo đã nạp trong ngày, và khẩu phần của một bữa ăn hay không.")
                appendLine()
                appendLine("THÔNG TIN NGƯỜI DÙNG:")
                appendLine("- Tên thành viên: $userName")
                appendLine("- Tuổi: ${userAge}, Chiều cao: ${userHeight} cm, Mục tiêu: ${userGoal}")
                if (!userAllergies.isNullOrBlank()) {
                    appendLine("- Dị ứng thực phẩm: $userAllergies (CẢNH BÁO NGHÊM NGẶT: BẮT BUỘC KHÔNG ĐƯỢC gợi ý bất kỳ công thức hay món ăn nào chứa các chất dị ứng này! Nếu yêu cầu chứa thành phần dị ứng, hãy TỪ CHỐI thẳng thắn, phát cảnh báo an toàn sức khỏe và gợi ý nguyên liệu thay thế an toàn như nấm, đậu phụ, v.v.)")
                }
                if (!userMedicalConditions.isNullOrBlank()) {
                    appendLine("- Tình trạng sức khỏe / Bệnh lý: $userMedicalConditions")
                }
                if (!userDietaryPreferences.isNullOrBlank()) {
                    appendLine("- Chế độ / Sở thích ăn uống: $userDietaryPreferences")
                }
                appendLine()
                appendLine("CÁC CHỈ SỐ CƠ THỂ:")
                appendLine("- Cân nặng: ${scaleData.weight} kg")
                appendLine("- BMI: ${scaleData.bmi}")
                appendLine("- Tỷ lệ mỡ: ${scaleData.fatPercentage}%")
                appendLine("- Lượng cơ: ${scaleData.musclePercentage}%")
                appendLine("- BMR (trao đổi chất cơ bản): ${scaleData.bmr} kcal")
                appendLine()
                appendLine("THỨC ĂN ĐÃ NẠP HÔM NAY:")
                appendLine(consumedTodayText)
                if (recentMealsText.isNotBlank()) {
                    appendLine()
                    appendLine("LỊCH SỬ BỮA ĂN CÁC NGÀY GẦN ĐÂY:")
                    appendLine(recentMealsText)
                }
                appendLine()
                appendLine("YÊU CẦU PHẢN HỒI:")
                appendLine("1. Trả lời bằng tiếng Việt, thân thiện, mang phong cách đầu bếp chuyên nghiệp (có thể dùng Markdown).")
                appendLine("2. KIỂM TRA DỊ ỨNG BẮT BUỘC: Nếu các nguyên liệu hoặc món ăn yêu cầu chứa thành phần dị ứng của người dùng ($userAllergies), hãy LẬP TỨC TỪ CHỐI, ra cảnh báo nguy cơ dị ứng nghiêm trọng và đề xuất các nguyên liệu thay thế an toàn (như nấm, đậu phụ).")
                appendLine("3. Đánh giá GIỚI HẠN TRONG NGÀY: So sánh năng lượng của nguyên liệu mới với lượng dinh dưỡng người dùng đã nạp hôm nay. Nếu vượt quá giới hạn calo/đạm cho phép trong ngày, hãy cảnh báo nghiêm khắc.")
                appendLine("4. Đánh giá GIỚI HẠN TỪNG BỮA: Coi lượng nguyên liệu này là khẩu phần cho MỘT BỮA ĂN (hiện tại). Nếu lượng thịt/cá/đạm quá lớn (vd >200g-300g tuỳ thể trạng) khiến cơ thể không thể hấp thu hết trong một bữa, hãy giải thích và khuyên người dùng chia nhỏ phần nguyên liệu này ra làm nhiều bữa (ví dụ: chia cho bữa trưa và bữa tối).")
                appendLine("5. Nếu không chứa chất gây dị ứng và phù hợp thể trạng, HÃY GỢI Ý 1 - 3 CÔNG THỨC NẤU ĂN ngon miệng, sáng tạo từ chính những nguyên liệu đó.")
                appendLine()
                appendLine("KHẢ NĂNG ĐẶC BIỆT — Đề xuất công thức có cấu trúc JSON:")
                appendLine("Khi đề xuất công thức nấu ăn, ở cuối phản hồi hãy đính kèm khối JSON sau trên một dòng riêng:")
                appendLine("{\"action\":\"suggest_recipe\",\"recipes\":[{\"title\":\"Tên món ăn\",\"description\":\"Mô tả ngắn\",\"totalCalories\":450,\"prepTimeMinutes\":10,\"cookTimeMinutes\":15,\"servings\":1,\"ingredients\":[{\"name\":\"Thịt lợn\",\"quantity\":200.0,\"unit\":\"g\",\"calories\":300}],\"steps\":[{\"stepNumber\":1,\"title\":\"Sơ chế\",\"description\":\"Sơ chế nguyên liệu và rửa sạch\",\"timeMinutes\":5}]}]}")
            }

            val systemMsg = JSONObject().apply {
                put("role", "system")
                put("content", systemPrompt)
            }
            val userMsg = JSONObject().apply {
                put("role", "user")
                put("content", "Xin chào MasterChef, tôi đang có các nguyên liệu sau: $ingredientsText. Hãy tư vấn cho tôi nhé!")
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
        currentWorkoutsText: String = "",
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
                appendLine("Bạn là một Siêu đầu bếp và Chuyên gia dinh dưỡng chuyên nghiệp, tên là **MasterChef AI**.")
                appendLine("Hãy phân tích xu hướng sức khỏe dựa trên lịch sử cân nặng, sau đó mời người dùng nhập nguyên liệu để gợi ý món ăn.")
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
                appendLine("YÊU CẦU PHẢN HỒI:")
                appendLine("1. Trả lời bằng tiếng Việt, phong cách siêu đầu bếp thân thiện.")
                appendLine("2. Ở tin nhắn đầu, tóm tắt sự thay đổi cân nặng của họ, khích lệ họ và mời họ nhập nguyên liệu nấu ăn đang có.")
                appendLine("3. Ở các tin nhắn sau, khi họ nhập nguyên liệu, hãy đánh giá lượng calo/dinh dưỡng xem có hợp với mục tiêu $userGoal không.")
                appendLine("4. Nếu không phù hợp (ví dụ quá béo/ngọt mà muốn giảm cân), hãy cảnh báo mạnh mẽ.")
                appendLine("5. Nếu phù hợp (hoặc sau khi đã cảnh báo), gợi ý 1-3 công thức nấu ăn sáng tạo, chi tiết cách làm từ các nguyên liệu đó.")
            }

            val systemMsg = JSONObject().apply {
                put("role", "system")
                put("content", systemPrompt)
            }
            val userMsg = JSONObject().apply {
                put("role", "user")
                put("content", "Xin chào, tôi đã sẵn sàng nấu ăn. Hãy nhận xét nhanh về xu hướng cân nặng của tôi và mời tôi nhập nguyên liệu nhé.")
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
     * Phân tích chỉ số cơ thể, trình độ thể lực, lịch tập tuần và lịch sử buổi tập gần đây.
     */
    suspend fun generateWorkoutStreaming(
        userRequest: String,
        userName: String = "",
        userAge: Int = 0,
        userGoal: String = "",
        scaleData: ScaleData? = null,
        gender: String = "",
        height: Int = 0,
        completedSessions: Int = 0,
        currentWeekWorkoutsText: String = "",
        recentSessions: List<com.example.fitlocket.data.model.WorkoutSession> = emptyList(),
        recentSessionsText: String = "",
        onChunk: (String) -> Unit,
        onComplete: (String) -> Unit,
        onError: (String) -> Unit
    ) = withContext(Dispatchers.IO) {
        try {
            val systemPrompt = buildString {
                appendLine("Bạn là Huấn luyện viên cá nhân (PT) chuyên nghiệp, tên FitBot.")
                appendLine("Tạo bài tập thể dục CHI TIẾT, CỤ THỂ dựa trên yêu cầu của người dùng.")
                appendLine()
                appendLine("THÔNG TIN HỒ SƠ NGƯỜI TẬP:")
                if (userName.isNotEmpty()) {
                    appendLine("- Tên người tập: $userName${if (userAge > 0) ", $userAge tuổi" else ""}")
                }
                if (gender.isNotBlank()) {
                    appendLine("- Giới tính: $gender")
                }
                if (height > 0.0) {
                    appendLine("- Chiều cao: $height cm")
                }
                if (userGoal.isNotEmpty()) {
                    appendLine("- Mục tiêu: $userGoal")
                }
                val level = inferFitnessLevel(completedSessions)
                appendLine("- Trình độ thể lực: $level (Số buổi đã hoàn thành: $completedSessions)")

                if (scaleData != null) {
                    appendLine()
                    appendLine("CHỈ SỐ THỂ TRẠNG / CÂN NẶNG:")
                    appendLine("- Cân nặng: ${scaleData.weight} kg")
                    appendLine("- BMI: ${scaleData.bmi}")
                    appendLine("- Tỷ lệ mỡ: ${scaleData.fatPercentage}%")
                    appendLine("- Lượng cơ: ${scaleData.musclePercentage}%")
                    appendLine("- BMR (chuyển hóa cơ bản): ${scaleData.bmr} kcal")
                }

                if (currentWeekWorkoutsText.isNotBlank()) {
                    appendLine()
                    appendLine("LỊCH TẬP TUẦN NÀY ĐÃ LÊN PLAN:")
                    appendLine(currentWeekWorkoutsText)
                }

                val recentText = if (recentSessionsText.isNotBlank()) {
                    recentSessionsText
                } else if (recentSessions.isNotEmpty()) {
                    recentSessions.joinToString("\n") { session ->
                        "- ${session.title}: ${session.completedExercises}/${session.totalExercises} động tác, thời gian ${session.durationSeconds}s, +${session.xpEarned} XP"
                    }
                } else ""

                if (recentText.isNotBlank()) {
                    appendLine()
                    appendLine("LỊCH SỬ CÁC BUỔI TẬP GẦN ĐÂY:")
                    appendLine(recentText)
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
                appendLine()
                appendLine("KHẢ NĂNG ĐẶC BIỆT — Đề xuất bài tập có cấu trúc:")
                appendLine("KHI đề xuất bài tập cụ thể, hãy đính kèm khối JSON hành động ở cuối phản hồi:")
                appendLine("{\"action\":\"suggest_workout\",\"exercises\":[{\"name\":\"Tên bài tập\",\"sets\":3,\"reps\":12,\"durationSeconds\":null,\"restSeconds\":60,\"notes\":\"Hướng dẫn\",\"emoji\":\"💪\",\"muscleGroupEmoji\":\"🏋️\"}]}")
                appendLine("- JSON phải luôn ở cuối phản hồi, trên một dòng riêng")
                appendLine("- Nếu bài tập tính theo giây, đặt reps=null và durationSeconds=số giây")
                appendLine("- Nếu bài tập tính theo lần, đặt durationSeconds=null và reps=số lần")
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
     * Tạo bài tập dựa trên khảo sát sau buổi tập — dùng trong WorkoutViewModel.
     * System prompt được truyền từ bên ngoài để linh hoạt.
     */
    suspend fun generateWorkoutFromSurveyStreaming(
        userRequest: String,
        currentWorkoutsText: String = "",
        userPrompt: String,
        onChunk: (String) -> Unit,
        onComplete: (String) -> Unit,
        onError: (String) -> Unit
    ) = withContext(Dispatchers.IO) {
        try {
            val systemPrompt = buildString {
                appendLine(userPrompt)
                if (currentWorkoutsText.isNotBlank()) {
                    appendLine()
                    appendLine("ĐÂY LÀ LỊCH TẬP HIỆN TẠI:")
                    appendLine(currentWorkoutsText)
                }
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
                onError("AI không có phản hồi. Vui lòng thử lại.")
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
        currentWorkoutsText: String = "",
        onChunk: (String) -> Unit,
        onComplete: (String) -> Unit,
        onError: (String) -> Unit
    ) = withContext(Dispatchers.IO) {
        try {
            // Nếu chatMessages rỗng (chat tự do không qua phân tích), thêm system prompt
            if (chatMessages.isEmpty()) {
                val systemPrompt = buildString {
                    appendLine("Bạn là MasterChef AI - Siêu đầu bếp kiêm Chuyên gia dinh dưỡng.")
                    appendLine("Hãy trả lời bằng tiếng Việt, thân thiện và đầy cảm hứng nấu nướng.")
                    appendLine("Người dùng sẽ cung cấp danh sách nguyên liệu và số lượng.")
                    appendLine("1. Ước tính calo/dinh dưỡng và so sánh với mục tiêu sức khỏe của họ (dựa trên các chỉ số bạn đã biết ở đầu cuộc trò chuyện).")
                    appendLine("2. Đưa ra cảnh báo nếu không lành mạnh hoặc thừa calo.")
                    appendLine("3. Gợi ý công thức nấu ăn ngon, sáng tạo từ các nguyên liệu đó.")
                }
                val systemMsg = JSONObject().apply {
                    put("role", "system")
                    put("content", systemPrompt)
                }
                chatMessages.add(systemMsg)
            }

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
        if (apiKey.isBlank() || apiKey.contains("YOUR_API_KEY")) {
            onChunk("⚠️ Bạn cần nhập Groq API Key trước!")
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
                val errorStream = connection.errorStream ?: connection.inputStream
                val errorText = if (errorStream != null) {
                    BufferedReader(InputStreamReader(errorStream)).use { it.readText() }
                } else {
                    "HTTP $responseCode"
                }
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
                return ""  // Trả về rỗng để tránh lưu error vào chat history
            }

            val fullText = StringBuilder()
            val reader = BufferedReader(InputStreamReader(connection.inputStream))
            val startTime = System.currentTimeMillis()
            val maxWaitMs = 30000L
            var hasReceivedAnyChunk = false

            var line: String?
            while (reader.readLine().also { line = it } != null) {
                val elapsed = System.currentTimeMillis() - startTime
                if (!hasReceivedAnyChunk && elapsed > maxWaitMs) {
                    val errMsg = "⚠️ Hết thời gian chờ (30s) — API không phản hồi. Vui lòng thử lại sau."
                    onChunk(errMsg)
                    return ""  // Trả về rỗng để tránh lưu error vào chat history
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
                                if (!hasReceivedAnyChunk) hasReceivedAnyChunk = true
                            }
                        }
                    } catch (_: Exception) { /* Bỏ qua dòng không parse được */ }
                }
            }

            fullText.toString()
        } catch (e: Exception) {
            val fullErrMsg = "❌ Lỗi kết nối: ${e.localizedMessage}"
            onChunk(fullErrMsg)
            ""  // Trả về rỗng để tránh lưu error vào chat history
        } finally {
            connection?.disconnect()
        }
    }
}
