package com.example.fitlocket.data.model

/**
 * Kho bài tập toàn diện với phân loại theo nhóm cơ, độ khó, dụng cụ.
 * Mỗi bài tập có emoji, mô tả, mẹo tập đúng, và calo ước tính.
 */
enum class MuscleGroup(val displayName: String, val emoji: String) {
    CHEST("Ngực", "🏋️"),
    BACK("Lưng", "🔙"),
    SHOULDERS("Vai", "🔺"),
    BICEPS("Tay trước", "💪"),
    TRICEPS("Tay sau", "💪"),
    LEGS("Chân", "🦵"),
    GLUTES("Mông", "🍑"),
    CORE("Bụng & Core", "🔥"),
    CARDIO("Cardio", "⚡"),
    FULL_BODY("Toàn thân", "🌀"),
    WARMUP("Khởi động", "🏃"),
    STRETCH("Giãn cơ", "🧘")
}

enum class Difficulty(val displayName: String, val colorLong: Long) {
    BEGINNER("Cơ bản", 0xFF4CAF50),
    INTERMEDIATE("Trung bình", 0xFFFF9800),
    ADVANCED("Nâng cao", 0xFFF44336)
}

enum class Equipment(val displayName: String, val emoji: String) {
    NONE("Không cần", "🆓"),
    MAT("Thảm tập", "🧘"),
    DUMBBELL("Tạ đơn", "🏋️"),
    BARBELL("Tạ đòn", "🏋️"),
    BAND("Dây kháng lực", "🔄"),
    BENCH("Ghế tập", "🪑"),
    PULLUP_BAR("Xà đơn", "🤸"),
    KETTLEBELL("Tạ ấm", "🔔"),
    RESISTANCE_BAND("Dây kéo", "🔄")
}

/**
 * Thông tin chi tiết một bài tập.
 */
data class ExerciseInfo(
    val id: String,
    val name: String,
    val nameEn: String,
    val emoji: String,
    val muscleGroup: MuscleGroup,
    val secondaryMuscles: List<MuscleGroup> = emptyList(),
    val difficulty: Difficulty = Difficulty.BEGINNER,
    val equipment: Equipment = Equipment.NONE,
    val description: String,
    val tips: String = "",
    val defaultReps: Int? = 12,
    val defaultDurationSeconds: Int? = null,
    val defaultSets: Int = 3,
    val defaultRestSeconds: Int = 60,
    val caloriesPerMinute: Double = 5.0,  // Calo đốt cháy mỗi phút (ước tính)
    val isWarmupExercise: Boolean = false,
    val isStretchExercise: Boolean = false,
    val imageUrl: String? = null,  // URL ảnh/GIF minh hoạ từ free-exercise-db
    val lottieResId: Int? = null,
    val lottieUrl: String? = null,
    val videoUrl: String? = null
)

/**
 * Kho bài tập mẫu — tất cả bài tập phổ biến được phân loại.
 */
object ExerciseLibrary {

    /**
     * Map tên tiếng Anh → URL animated GIF từ jsDelivr CDN.
     * Nguồn: github.com/hasaneyldrm/exercises-dataset (GIF © Gym Visual, dùng với permission)
     * CDN: cdn.jsdelivr.net (miễn phí, ổn định, không cần API key)
     */
    private val gifUrlMap = mapOf(
        // ── Ngực ──
        "Push-ups"                  to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/0662-I4hDWkc.gif",
        "Diamond Push-ups"          to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/0283-soIB2rj.gif",
        "Wide Push-ups"             to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/0662-I4hDWkc.gif",
        "Incline Push-ups"          to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/0493-B1EVP9F.gif",
        "Decline Push-ups"          to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/0279-i5cEhka.gif",
        "Dumbbell Chest Press"      to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/0025-EIeI8Vf.gif",
        "Bench Dips"                to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/0129-RrLske5.gif",
        "T-Push-ups"                to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/0259-x6KpKpq.gif",
        "Close-grip Push-ups"       to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/0259-x6KpKpq.gif",
        "Push-up to Side Plank"     to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/3544-5VXmnV5.gif",
        // ── Lưng ──
        "Pull-ups"                  to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/0651-0V2YQjW.gif",
        "Chin-ups"                  to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/1326-T2mxWqc.gif",
        "Superman Hold"             to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/0803-4GqRrAk.gif",
        "Bent-over Rows"            to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/0027-eZyBC3j.gif",
        "Band Rows"                 to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/0027-eZyBC3j.gif",
        "Reverse Flyes"             to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/0993-sTfvVsG.gif",
        "Inverted Row"              to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/0499-bZGHsAZ.gif",
        // ── Vai ──
        "Shoulder Taps"             to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/3699-yRpV5TC.gif",
        "Arm Circles"               to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/1428-2zNKRUB.gif",
        "Front Raises"              to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/0978-TFA88iB.gif",
        "Lateral Raises"            to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/0977-sTg7iys.gif",
        "Overhead Press"            to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/0997-peAeMR3.gif",
        "Y-Raises"                  to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/0993-sTfvVsG.gif",
        "Rear Delt Flyes"           to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/0993-sTfvVsG.gif",
        // ── Tay trước ──
        "Bicep Curls"               to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/0031-25GPyDY.gif",
        "Hammer Curls"              to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/0165-HPlPoQA.gif",
        "Concentration Curls"       to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/0297-gvsWLQw.gif",
        "Cross-body Hammer Curls"   to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/0165-HPlPoQA.gif",
        // ── Tay sau ──
        "Tricep Kickbacks"          to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/1728-vvNjDJS.gif",
        "Overhead Tricep Extension" to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/1720-yg8Totb.gif",
        "Bench Dips (Triceps)"      to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/0129-RrLske5.gif",
        "Lying Tricep Extension"    to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/1720-yg8Totb.gif",
        // ── Chân ──
        "Bodyweight Squats"         to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/3543-wfotm7S.gif",
        "Goblet Squats"             to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/1760-yn8yg1r.gif",
        "Forward Lunges"            to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/3470-kMzUs9Y.gif",
        "Reverse Lunges"            to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/3470-kMzUs9Y.gif",
        "Jump Squats"               to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/3543-wfotm7S.gif",
        "Squat Jumps"               to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/3543-wfotm7S.gif",
        "Jump Squat Jacks"          to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/3543-wfotm7S.gif",
        "Calf Raises"               to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/1373-bJYHBIN.gif",
        "Wall Sit"                  to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/3543-wfotm7S.gif",
        "Step-ups"                  to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/1008-d5bTEPV.gif",
        "Sumo Squats"               to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/3142-dzz6BiV.gif",
        "Chair Squats"              to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/3543-wfotm7S.gif",
        // ── Mông ──
        "Glute Bridges"             to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/3561-GibBPPg.gif",
        "Single-leg Glute Bridge"   to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/3561-GibBPPg.gif",
        "Donkey Kicks"              to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/1728-vvNjDJS.gif",
        "Fire Hydrants"             to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/0459-UVo2Qs2.gif",
        "Weighted Hip Thrusts"      to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/3236-Pjbc0Kt.gif",
        // ── Bụng & Core ──
        "Crunches"                  to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/0262-rbu5UUb.gif",
        "Bicycle Crunches"          to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/0972-tZkGYZ9.gif",
        "Plank"                     to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/3544-5VXmnV5.gif",
        "Mountain Climbers"         to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/2466-9c6T1YX.gif",
        "Russian Twists"            to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/0687-XVDdcoj.gif",
        "Leg Raises"                to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/2963-weoDEpH.gif",
        "Flutter Kicks"             to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/0459-UVo2Qs2.gif",
        "Side Plank"                to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/3544-5VXmnV5.gif",
        // ── Cardio ──
        "Burpees"                   to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/1160-dK9394r.gif",
        "Jumping Jacks"             to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/0459-UVo2Qs2.gif",
        "High Knees"                to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/3636-ealLwvX.gif",
        "Butt Kicks"                to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/3636-ealLwvX.gif",
        "Jump Rope (Simulated)"     to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/0459-UVo2Qs2.gif",
        // ── Warmup & Stretch ──
        "Hip Circles"               to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/1428-2zNKRUB.gif",
        "Wrist & Ankle Circles"     to "https://cdn.jsdelivr.net/gh/hasaneyldrm/exercises-dataset@main/videos/1428-2zNKRUB.gif"
    )

    /**
     * Tra cứu URL animated GIF cho bài tập theo tên tiếng Anh.
     * @param nameEn Tên bài tập bằng tiếng Anh (khớp key trong gifUrlMap)
     * @return URL GIF, hoặc null nếu không có mapping
     */
    fun imageUrlFor(nameEn: String): String? = gifUrlMap[nameEn]

    /**
     * Tra cứu nhanh URL ảnh theo tên bài tập (O(n) nhưng nhanh hơn search).
     * @param name Tên bài tập (tiếng Việt hoặc tiếng Anh)
     */
    fun imageUrlByName(name: String): String? =
        allExercises.find { it.name == name || it.nameEn == name }?.imageUrl

    /** Tất cả bài tập trong thư viện — tự động gán imageUrl. */
    val allExercises: List<ExerciseInfo> by lazy {
        (chestExercises + backExercises + shoulderExercises +
                bicepExercises + tricepExercises + legExercises +
                gluteExercises + coreExercises + cardioExercises +
                fullBodyExercises + warmupExercises + stretchExercises
        ).map { ex ->
            if (ex.imageUrl == null) {
                ex.copy(imageUrl = imageUrlFor(ex.nameEn))
            } else ex
        }
    }

    /** Lọc bài tập theo nhóm cơ. */
    fun getByMuscleGroup(group: MuscleGroup): List<ExerciseInfo> =
        allExercises.filter { it.muscleGroup == group || group in it.secondaryMuscles }

    /** Tìm bài tập theo ID. */
    fun getById(id: String): ExerciseInfo? = allExercises.find { it.id == id }

    /** Tìm bài tập theo tên (không dấu). */
    fun search(query: String): List<ExerciseInfo> {
        val q = query.lowercase().replace("đ", "d").replace("á", "a")
        return allExercises.filter {
            it.name.lowercase().contains(q, ignoreCase = true) ||
                    it.nameEn.lowercase().contains(q, ignoreCase = true)
        }
    }

    /** Bài tập khởi động (warm-up). */
    val warmupExercises = listOf(
        ExerciseInfo("wu1", "Xoay cổ tay cổ chân", "Wrist & Ankle Circles", "🔄",
            MuscleGroup.WARMUP, equipment = Equipment.NONE,
            description = "Xoay nhẹ nhàng các khớp cổ tay, cổ chân theo chiều kim đồng hồ và ngược lại.",
            defaultDurationSeconds = 30, defaultReps = null, defaultSets = 1, defaultRestSeconds = 5,
            isWarmupExercise = true),
        ExerciseInfo("wu2", "Xoay khớp vai", "Arm Circles", "🔄",
            MuscleGroup.WARMUP, equipment = Equipment.NONE,
            description = "Giơ hai tay sang ngang, xoay tròn nhẹ nhàng theo chiều kim đồng hồ rồi ngược lại.",
            defaultDurationSeconds = 30, defaultReps = null, defaultSets = 1, defaultRestSeconds = 5,
            isWarmupExercise = true),
        ExerciseInfo("wu3", "Xoay hông", "Hip Circles", "🔄",
            MuscleGroup.WARMUP, equipment = Equipment.NONE,
            description = "Chống tay vào hông, xoay hông theo vòng tròn lớn.",
            defaultDurationSeconds = 30, defaultReps = null, defaultSets = 1, defaultRestSeconds = 5,
            isWarmupExercise = true),
        ExerciseInfo("wu4", "Nhảy nhẹ tại chỗ", "Light Jogging", "🏃",
            MuscleGroup.WARMUP, equipment = Equipment.NONE,
            description = "Nhảy nhẹ hoặc chạy tại chỗ để tăng nhịp tim.",
            defaultDurationSeconds = 60, defaultReps = null, defaultSets = 1, defaultRestSeconds = 5,
            isWarmupExercise = true),
        ExerciseInfo("wu5", "Nhảy dang tay chân", "Jumping Jacks", "🤸",
            MuscleGroup.WARMUP, equipment = Equipment.NONE,
            description = "Bật nhảy dang rộng tay chân, sau đó thu về.",
            defaultDurationSeconds = 45, defaultReps = null, defaultSets = 1, defaultRestSeconds = 5,
            caloriesPerMinute = 8.0, isWarmupExercise = true),
        ExerciseInfo("wu6", "Kéo giãn cơ liên sườn", "Side Stretches", "🧘",
            MuscleGroup.WARMUP, equipment = Equipment.NONE,
            description = "Đứng thẳng, một tay chống hông, tay kia vươn qua đầu và nghiêng người sang bên.",
            defaultDurationSeconds = 30, defaultReps = null, defaultSets = 1, defaultRestSeconds = 5,
            isWarmupExercise = true),
    )

    /** Bài tập giãn cơ (cool-down / stretch). */
    val stretchExercises = listOf(
        ExerciseInfo("st1", "Giãn cơ vai", "Shoulder Stretch", "🧘",
            MuscleGroup.STRETCH, equipment = Equipment.NONE,
            description = "Đưa một tay ngang ngực, tay kia kéo nhẹ nhàng về phía ngực.",
            defaultDurationSeconds = 30, defaultReps = null, defaultSets = 1, defaultRestSeconds = 5,
            isStretchExercise = true),
        ExerciseInfo("st2", "Giãn cơ tam đầu", "Triceps Stretch", "🧘",
            MuscleGroup.STRETCH, equipment = Equipment.NONE,
            description = "Gập tay ra sau đầu, tay kia nắm khuỷu tay và kéo nhẹ nhàng.",
            defaultDurationSeconds = 30, defaultReps = null, defaultSets = 1, defaultRestSeconds = 5,
            isStretchExercise = true),
        ExerciseInfo("st3", "Giãn cơ đùi trước", "Quad Stretch", "🧘",
            MuscleGroup.STRETCH, equipment = Equipment.NONE,
            description = "Đứng một chân, gập gối ra sau, tay nắm cổ chân kéo nhẹ.",
            defaultDurationSeconds = 30, defaultReps = null, defaultSets = 1, defaultRestSeconds = 5,
            isStretchExercise = true),
        ExerciseInfo("st4", "Giãn cơ đùi sau", "Hamstring Stretch", "🧘",
            MuscleGroup.STRETCH, equipment = Equipment.NONE,
            description = "Ngồi duỗi thẳng chân, cúi người về phía trước, hai tay chạm mũi chân.",
            defaultDurationSeconds = 30, defaultReps = null, defaultSets = 1, defaultRestSeconds = 5,
            isStretchExercise = true),
        ExerciseInfo("st5", "Giãn cơ lưng", "Cat-Cow Stretch", "🧘",
            MuscleGroup.STRETCH, equipment = Equipment.MAT,
            description = "Quỳ gối chống tay, cong lưng lên (cat) rồi võng lưng xuống (cow).",
            defaultDurationSeconds = 45, defaultReps = null, defaultSets = 1, defaultRestSeconds = 5,
            isStretchExercise = true),
        ExerciseInfo("st6", "Tư thế em bé", "Child's Pose", "🧘",
            MuscleGroup.STRETCH, equipment = Equipment.MAT,
            description = "Quỳ gối, hạ mông xuống gót chân, duỗi tay về phía trước, thở sâu.",
            defaultDurationSeconds = 30, defaultReps = null, defaultSets = 1, defaultRestSeconds = 5,
            isStretchExercise = true),
    )

    /** Bài tập cơ ngực. */
    val chestExercises = listOf(
        ExerciseInfo("ch1", "Hít đất (Push-ups)", "Push-ups", "💪",
            MuscleGroup.CHEST, listOf(MuscleGroup.TRICEPS, MuscleGroup.SHOULDERS),
            difficulty = Difficulty.BEGINNER,
            description = "Chống hai tay rộng bằng vai, hạ thấp người đến khi ngực gần chạm đất, đẩy lên.",
            tips = "Giữ lưng thẳng, siết cơ bụng, không để hông bị võng.",
            defaultReps = 12, defaultRestSeconds = 45, caloriesPerMinute = 7.0,
            videoUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4"),
        ExerciseInfo("ch2", "Hít đất kim cương", "Diamond Push-ups", "💎",
            MuscleGroup.CHEST, listOf(MuscleGroup.TRICEPS, MuscleGroup.SHOULDERS),
            difficulty = Difficulty.INTERMEDIATE,
            description = "Hai tay chống hình kim cương dưới ngực, hít đất với tay hẹp.",
            tips = "Tác động nhiều vào cơ tay sau và cơ ngực trong.",
            defaultReps = 10, defaultRestSeconds = 60, caloriesPerMinute = 8.0,
            lottieUrl = "https://assets9.lottiefiles.com/packages/lf20_96bov5ic.json"),
        ExerciseInfo("ch3", "Hít đất tay rộng", "Wide Push-ups", "📐",
            MuscleGroup.CHEST, listOf(MuscleGroup.SHOULDERS),
            difficulty = Difficulty.BEGINNER,
            description = "Chống hai tay rộng hơn vai, hạ người xuống thấp, tập trung vào cơ ngực ngoài.",
            defaultReps = 10, defaultRestSeconds = 45, caloriesPerMinute = 7.0),
        ExerciseInfo("ch4", "Hít đất dốc (Incline)", "Incline Push-ups", "📈",
            MuscleGroup.CHEST, listOf(MuscleGroup.SHOULDERS),
            difficulty = Difficulty.BEGINNER,
            description = "Chống tay lên ghế hoặc bậc thang, chân đặt dưới đất. Dễ hơn hít đất thường.",
            defaultReps = 15, defaultRestSeconds = 30, caloriesPerMinute = 5.0),
        ExerciseInfo("ch5", "Hít đất dốc ngược (Decline)", "Decline Push-ups", "📉",
            MuscleGroup.CHEST, listOf(MuscleGroup.SHOULDERS, MuscleGroup.TRICEPS),
            difficulty = Difficulty.ADVANCED,
            description = "Kê chân lên ghế, hai tay chống đất. Khó hơn hít đất thường.",
            defaultReps = 8, defaultRestSeconds = 60, caloriesPerMinute = 9.0),
        ExerciseInfo("ch6", "Ép ngực với tạ đơn", "Dumbbell Chest Press", "🏋️",
            MuscleGroup.CHEST, listOf(MuscleGroup.TRICEPS),
            difficulty = Difficulty.INTERMEDIATE, equipment = Equipment.DUMBBELL,
            description = "Nằm ngửa, hai tay cầm tạ đẩy thẳng lên trần, hạ xuống chậm rãi.",
            tips = "Hạ tạ đến khi khuỷu tay chạm sàn, đẩy lên mạnh.",
            defaultReps = 10, defaultRestSeconds = 60, caloriesPerMinute = 6.0),
        ExerciseInfo("ch7", "Hít xà kép (Dips)", "Bench Dips", "🪑",
            MuscleGroup.CHEST, listOf(MuscleGroup.TRICEPS),
            difficulty = Difficulty.INTERMEDIATE, equipment = Equipment.BENCH,
            description = "Chống hai tay ra sau ghế, hạ mông xuống thấp rồi đẩy lên.",
            defaultReps = 12, defaultRestSeconds = 45, caloriesPerMinute = 7.0),
    )

    /** Bài tập cơ lưng. */
    val backExercises = listOf(
        ExerciseInfo("ba1", "Kéo xà đơn (Pull-ups)", "Pull-ups", "🤸",
            MuscleGroup.BACK, listOf(MuscleGroup.BICEPS),
            difficulty = Difficulty.ADVANCED, equipment = Equipment.PULLUP_BAR,
            description = "Nắm xà rộng hơn vai, kéo người lên đến khi cằm qua xà, hạ xuống chậm.",
            tips = "Nếu chưa kéo được, dùng ghế hoặc dây kháng lực hỗ trợ.",
            defaultReps = 8, defaultRestSeconds = 90, caloriesPerMinute = 10.0),
        ExerciseInfo("ba2", "Kéo xà ngược (Chin-ups)", "Chin-ups", "🤸",
            MuscleGroup.BACK, listOf(MuscleGroup.BICEPS),
            difficulty = Difficulty.ADVANCED, equipment = Equipment.PULLUP_BAR,
            description = "Nắm xà với lòng bàn tay hướng về phía mặt, kéo người lên.",
            defaultReps = 8, defaultRestSeconds = 90, caloriesPerMinute = 10.0),
        ExerciseInfo("ba3", "Tư thế Siêu nhân", "Superman Hold", "🦸",
            MuscleGroup.BACK, equipment = Equipment.MAT,
            description = "Nằm sấp, duỗi thẳng tay chân, nâng tay chân lên khỏi mặt đất, giữ tư thế.",
            defaultDurationSeconds = 20, defaultReps = null, defaultRestSeconds = 30, caloriesPerMinute = 4.0),
        ExerciseInfo("ba4", "Đẩy tạ sau lưng", "Bent-over Rows", "🏋️",
            MuscleGroup.BACK, listOf(MuscleGroup.BICEPS),
            difficulty = Difficulty.INTERMEDIATE, equipment = Equipment.DUMBBELL,
            description = "Cúi người, lưng thẳng, kéo tạ từ dưới lên ngực.",
            defaultReps = 12, defaultRestSeconds = 60, caloriesPerMinute = 7.0),
        ExerciseInfo("ba5", "Kéo dây kháng lực", "Band Rows", "🔄",
            MuscleGroup.BACK, listOf(MuscleGroup.BICEPS),
            difficulty = Difficulty.BEGINNER, equipment = Equipment.RESISTANCE_BAND,
            description = "Ngồi duỗi chân, kéo dây kháng lực về phía ngực, siết cơ lưng.",
            defaultReps = 15, defaultRestSeconds = 45, caloriesPerMinute = 5.0),
        ExerciseInfo("ba6", "Cánh bướm bay ngược", "Reverse Flyes", "🦋",
            MuscleGroup.BACK, listOf(MuscleGroup.SHOULDERS),
            difficulty = Difficulty.INTERMEDIATE, equipment = Equipment.DUMBBELL,
            description = "Cúi người, hai tay cầm tạ dang rộng sang hai bên như cánh bướm.",
            defaultReps = 15, defaultRestSeconds = 45, caloriesPerMinute = 5.0),
        ExerciseInfo("ba7", "Chống đẩy chữ T", "T-Push-ups", "💪",
            MuscleGroup.BACK, listOf(MuscleGroup.CHEST, MuscleGroup.CORE),
            difficulty = Difficulty.ADVANCED,
            description = "Hít đất xong xoay người sang bên, giơ tay lên trần tạo thành chữ T.",
            defaultReps = 8, defaultRestSeconds = 60, caloriesPerMinute = 9.0),
    )

    /** Bài tập cơ vai. */
    val shoulderExercises = listOf(
        ExerciseInfo("sh1", "Chạm vai (Shoulder Taps)", "Shoulder Taps", "👆",
            MuscleGroup.SHOULDERS, listOf(MuscleGroup.CORE),
            difficulty = Difficulty.INTERMEDIATE,
            description = "Tư thế hít đất, một tay chạm vai bên kia, luân phiên hai bên.",
            defaultReps = 20, defaultRestSeconds = 30, caloriesPerMinute = 6.0),
        ExerciseInfo("sh2", "Xoay khớp vai", "Arm Circles", "🔄",
            MuscleGroup.SHOULDERS, difficulty = Difficulty.BEGINNER,
            description = "Giơ tay sang ngang, xoay tròn nhỏ rồi to dần.",
            defaultDurationSeconds = 30, defaultReps = null, defaultRestSeconds = 20, caloriesPerMinute = 3.0),
        ExerciseInfo("sh3", "Nâng tạ trước", "Front Raises", "🏋️",
            MuscleGroup.SHOULDERS, difficulty = Difficulty.BEGINNER, equipment = Equipment.DUMBBELL,
            description = "Đứng thẳng, hai tay cầm tạ, nâng thẳng tay lên trước đến ngang vai.",
            defaultReps = 12, defaultRestSeconds = 45, caloriesPerMinute = 5.0),
        ExerciseInfo("sh4", "Nâng tạ ngang", "Lateral Raises", "🏋️",
            MuscleGroup.SHOULDERS, difficulty = Difficulty.BEGINNER, equipment = Equipment.DUMBBELL,
            description = "Đứng thẳng, hai tay cầm tạ, dang rộng sang ngang đến ngang vai.",
            defaultReps = 12, defaultRestSeconds = 45, caloriesPerMinute = 5.0),
        ExerciseInfo("sh5", "Nâng tạ qua đầu", "Overhead Press", "🏋️",
            MuscleGroup.SHOULDERS, listOf(MuscleGroup.TRICEPS),
            difficulty = Difficulty.INTERMEDIATE, equipment = Equipment.DUMBBELL,
            description = "Đứng thẳng, đẩy tạ từ vai lên qua đầu, hạ xuống chậm.",
            defaultReps = 10, defaultRestSeconds = 60, caloriesPerMinute = 7.0),
        ExerciseInfo("sh6", "Đưa tay hình chữ Y", "Y-Raises", "🙆",
            MuscleGroup.SHOULDERS, difficulty = Difficulty.BEGINNER,
            description = "Đứng thẳng, nâng hai tay chéo lên trên tạo hình chữ Y.",
            defaultReps = 15, defaultRestSeconds = 30, caloriesPerMinute = 4.0),
        ExerciseInfo("sh7", "Bài tập vai sau", "Rear Delt Flyes", "🦋",
            MuscleGroup.SHOULDERS, difficulty = Difficulty.INTERMEDIATE, equipment = Equipment.DUMBBELL,
            description = "Cúi người, tay cầm tạ, dang rộng sang hai bên tập trung vào vai sau.",
            defaultReps = 15, defaultRestSeconds = 45, caloriesPerMinute = 5.0),
    )

    /** Bài tập tay trước (biceps). */
    val bicepExercises = listOf(
        ExerciseInfo("bi1", "Cuộn tạ tay trước", "Bicep Curls", "💪",
            MuscleGroup.BICEPS, difficulty = Difficulty.BEGINNER, equipment = Equipment.DUMBBELL,
            description = "Đứng thẳng, cuộn tạ từ dưới lên vai, siết cơ tay trước.",
            defaultReps = 12, defaultRestSeconds = 45, caloriesPerMinute = 5.0),
        ExerciseInfo("bi2", "Cuộn tạ búa", "Hammer Curls", "🔨",
            MuscleGroup.BICEPS, difficulty = Difficulty.BEGINNER, equipment = Equipment.DUMBBELL,
            description = "Tương tự cuộn tạ nhưng lòng bàn tay hướng vào nhau.",
            defaultReps = 12, defaultRestSeconds = 45, caloriesPerMinute = 5.0),
        ExerciseInfo("bi3", "Cuộn tạ tập trung", "Concentration Curls", "🎯",
            MuscleGroup.BICEPS, difficulty = Difficulty.INTERMEDIATE, equipment = Equipment.DUMBBELL,
            description = "Ngồi trên ghế, khuỷu tay tựa vào đùi trong, cuộn tạ lên.",
            defaultReps = 10, defaultRestSeconds = 45, caloriesPerMinute = 4.0),
        ExerciseInfo("bi4", "Hít đất tay hẹp ngược", "Inverted Row", "🤸",
            MuscleGroup.BICEPS, listOf(MuscleGroup.BACK),
            difficulty = Difficulty.INTERMEDIATE, equipment = Equipment.BENCH,
            description = "Nằm dưới ghế chắc chắn, nắm mép ghế kéo người lên.",
            defaultReps = 10, defaultRestSeconds = 60, caloriesPerMinute = 6.0),
        ExerciseInfo("bi5", "Cuộn búa chéo", "Cross-body Hammer Curls", "💪",
            MuscleGroup.BICEPS, difficulty = Difficulty.BEGINNER, equipment = Equipment.DUMBBELL,
            description = "Cuộn tạ chéo qua ngực, luân phiên hai bên.",
            defaultReps = 14, defaultRestSeconds = 40, caloriesPerMinute = 5.0),
    )

    /** Bài tập tay sau (triceps). */
    val tricepExercises = listOf(
        ExerciseInfo("tr1", "Đẩy tạ sau", "Tricep Kickbacks", "🏋️",
            MuscleGroup.TRICEPS, difficulty = Difficulty.BEGINNER, equipment = Equipment.DUMBBELL,
            description = "Cúi người, đẩy tạ ra sau thẳng tay, siết cơ tay sau.",
            defaultReps = 12, defaultRestSeconds = 45, caloriesPerMinute = 5.0),
        ExerciseInfo("tr2", "Đẩy tạ trên đầu", "Overhead Tricep Extension", "🏋️",
            MuscleGroup.TRICEPS, difficulty = Difficulty.INTERMEDIATE, equipment = Equipment.DUMBBELL,
            description = "Đứng thẳng, cầm tạ trên đầu, hạ xuống sau gáy rồi đẩy lên.",
            defaultReps = 10, defaultRestSeconds = 45, caloriesPerMinute = 5.0),
        ExerciseInfo("tr3", "Hít đất tay hẹp", "Close-grip Push-ups", "🔽",
            MuscleGroup.TRICEPS, listOf(MuscleGroup.CHEST),
            difficulty = Difficulty.INTERMEDIATE,
            description = "Hít đất với hai tay chụm sát nhau, khuỷu tay ép sát thân.",
            defaultReps = 10, defaultRestSeconds = 60, caloriesPerMinute = 7.0),
        ExerciseInfo("tr4", "Hít xà kép tay sau", "Bench Dips (Triceps)", "🪑",
            MuscleGroup.TRICEPS, equipment = Equipment.BENCH,
            description = "Ngồi trên ghế, chống tay xuống ghế, hạ mông xuống đẩy lên.",
            defaultReps = 15, defaultRestSeconds = 45, caloriesPerMinute = 6.0),
        ExerciseInfo("tr5", "Duỗi tạ nằm", "Lying Tricep Extension", "🏋️",
            MuscleGroup.TRICEPS, difficulty = Difficulty.INTERMEDIATE, equipment = Equipment.DUMBBELL,
            description = "Nằm ngửa, cầm tạ trên ngực, hạ tạ xuống sau đầu rồi duỗi thẳng.",
            defaultReps = 10, defaultRestSeconds = 45, caloriesPerMinute = 5.0),
    )

    /** Bài tập chân. */
    val legExercises = listOf(
        ExerciseInfo("le1", "Squat cơ bản", "Bodyweight Squats", "🦵",
            MuscleGroup.LEGS, listOf(MuscleGroup.GLUTES),
            difficulty = Difficulty.BEGINNER,
            description = "Đứng rộng bằng vai, hạ mông xuống như ngồi ghế, đẩy lên.",
            tips = "Giữ lưng thẳng, đầu gối không vượt quá mũi chân, đẩy hông về phía sau.",
            defaultReps = 15, defaultRestSeconds = 45, caloriesPerMinute = 7.0),
        ExerciseInfo("le2", "Squat có tạ", "Goblet Squats", "🏋️",
            MuscleGroup.LEGS, listOf(MuscleGroup.GLUTES),
            difficulty = Difficulty.INTERMEDIATE, equipment = Equipment.DUMBBELL,
            description = "Cầm tạ trước ngực, squat sâu xuống, đẩy lên bằng gót chân.",
            defaultReps = 12, defaultRestSeconds = 60, caloriesPerMinute = 8.0),
        ExerciseInfo("le3", "Chùng chân bước tới", "Forward Lunges", "🚶",
            MuscleGroup.LEGS, listOf(MuscleGroup.GLUTES),
            difficulty = Difficulty.BEGINNER,
            description = "Bước chân dài về phía trước, hạ gối sau xuống gần chạm đất.",
            defaultReps = 10, defaultRestSeconds = 45, caloriesPerMinute = 7.0),
        ExerciseInfo("le4", "Chùng chân bước lùi", "Reverse Lunges", "🚶",
            MuscleGroup.LEGS, listOf(MuscleGroup.GLUTES),
            difficulty = Difficulty.BEGINNER,
            description = "Bước chân dài ra sau, hạ gối trước xuống 90 độ.",
            defaultReps = 10, defaultRestSeconds = 45, caloriesPerMinute = 7.0),
        ExerciseInfo("le5", "Squat nhảy", "Jump Squats", "⬆️",
            MuscleGroup.LEGS, listOf(MuscleGroup.GLUTES, MuscleGroup.CARDIO),
            difficulty = Difficulty.ADVANCED,
            description = "Squat xuống rồi bật nhảy lên cao, tiếp đất nhẹ nhàng.",
            defaultReps = 10, defaultRestSeconds = 60, caloriesPerMinute = 12.0),
        ExerciseInfo("le6", "Nâng gót chân", "Calf Raises", "🦶",
            MuscleGroup.LEGS, difficulty = Difficulty.BEGINNER,
            description = "Đứng thẳng, nhón gót lên cao hết cỡ, giữ 1s rồi hạ xuống.",
            defaultReps = 20, defaultRestSeconds = 30, caloriesPerMinute = 4.0),
        ExerciseInfo("le7", "Tựa lưng vào tường", "Wall Sit", "🧱",
            MuscleGroup.LEGS, listOf(MuscleGroup.GLUTES),
            difficulty = Difficulty.INTERMEDIATE,
            description = "Tựa lưng vào tường, hạ mông xuống như ngồi ghế, giữ tư thế.",
            defaultDurationSeconds = 30, defaultReps = null, defaultRestSeconds = 30, caloriesPerMinute = 5.0),
        ExerciseInfo("le8", "Bước lên ghế", "Step-ups", "🪜",
            MuscleGroup.LEGS, listOf(MuscleGroup.GLUTES),
            difficulty = Difficulty.BEGINNER, equipment = Equipment.BENCH,
            description = "Bước chân lên ghế hoặc bục, đẩy người lên, bước xuống.",
            defaultReps = 12, defaultRestSeconds = 45, caloriesPerMinute = 7.0),
        ExerciseInfo("le9", "Squat sumo", "Sumo Squats", "🔻",
            MuscleGroup.LEGS, listOf(MuscleGroup.GLUTES),
            difficulty = Difficulty.BEGINNER,
            description = "Chân dang rộng hơn vai, mũi chân hướng ra ngoài, squat sâu.",
            defaultReps = 15, defaultRestSeconds = 45, caloriesPerMinute = 7.0),
    )

    /** Bài tập cơ mông. */
    val gluteExercises = listOf(
        ExerciseInfo("gl1", "Cầu mông", "Glute Bridges", "🌉",
            MuscleGroup.GLUTES, listOf(MuscleGroup.LEGS),
            difficulty = Difficulty.BEGINNER, equipment = Equipment.MAT,
            description = "Nằm ngửa, co gối, nâng hông lên cao, siết mông, hạ xuống.",
            defaultReps = 15, defaultRestSeconds = 30, caloriesPerMinute = 5.0),
        ExerciseInfo("gl2", "Cầu mông một chân", "Single-leg Glute Bridge", "🌉",
            MuscleGroup.GLUTES, listOf(MuscleGroup.LEGS),
            difficulty = Difficulty.INTERMEDIATE, equipment = Equipment.MAT,
            description = "Như cầu mông nhưng duỗi thẳng một chân lên cao.",
            defaultReps = 10, defaultRestSeconds = 45, caloriesPerMinute = 6.0),
        ExerciseInfo("gl3", "Đá chân sau (Donkey Kicks)", "Donkey Kicks", "🦵",
            MuscleGroup.GLUTES, equipment = Equipment.MAT,
            description = "Quỳ gối chống tay, đá chân lên cao, siết mông.",
            defaultReps = 15, defaultRestSeconds = 30, caloriesPerMinute = 5.0),
        ExerciseInfo("gl4", "Đá chân ngang (Fire Hydrants)", "Fire Hydrants", "🔥",
            MuscleGroup.GLUTES, equipment = Equipment.MAT,
            description = "Quỳ gối chống tay, đá chân sang ngang như chó tè bậy.",
            defaultReps = 15, defaultRestSeconds = 30, caloriesPerMinute = 5.0),
        ExerciseInfo("gl5", "Nâng hông tạ", "Weighted Hip Thrusts", "🏋️",
            MuscleGroup.GLUTES, difficulty = Difficulty.INTERMEDIATE, equipment = Equipment.DUMBBELL,
            description = "Ngồi dựa lưng vào ghế, đặt tạ lên hông, đẩy hông lên cao.",
            defaultReps = 12, defaultRestSeconds = 60, caloriesPerMinute = 7.0),
    )

    /** Bài tập cơ bụng & core. */
    val coreExercises = listOf(
        ExerciseInfo("co1", "Gập bụng", "Crunches", "🤸",
            MuscleGroup.CORE, difficulty = Difficulty.BEGINNER, equipment = Equipment.MAT,
            description = "Nằm ngửa, co gối, gập người lên, siết cơ bụng.",
            defaultReps = 15, defaultRestSeconds = 30, caloriesPerMinute = 5.0),
        ExerciseInfo("co2", "Gập bụng kiểu đạp xe", "Bicycle Crunches", "🚲",
            MuscleGroup.CORE, difficulty = Difficulty.INTERMEDIATE, equipment = Equipment.MAT,
            description = "Nằm ngửa, luân phiên kéo gối chạm khuỷu tay đối diện.",
            defaultReps = 20, defaultRestSeconds = 30, caloriesPerMinute = 7.0),
        ExerciseInfo("co3", "Plank", "Plank", "📏",
            MuscleGroup.CORE, difficulty = Difficulty.BEGINNER, equipment = Equipment.MAT,
            description = "Chống khuỷu tay và mũi chân, giữ thân người thành đường thẳng.",
            tips = "Siết cơ bụng, giữ hông không võng, thở đều.",
            defaultDurationSeconds = 30, defaultReps = null, defaultRestSeconds = 30, caloriesPerMinute = 4.0),
        ExerciseInfo("co4", "Leo núi tại chỗ", "Mountain Climbers", "🏔️",
            MuscleGroup.CORE, listOf(MuscleGroup.CARDIO),
            difficulty = Difficulty.INTERMEDIATE,
            description = "Tư thế hít đất, kéo đầu gối luân phiên về phía ngực nhanh nhất có thể.",
            defaultDurationSeconds = 30, defaultReps = null, defaultRestSeconds = 30, caloriesPerMinute = 10.0),
        ExerciseInfo("co5", "Vặn mình Nga", "Russian Twists", "🔃",
            MuscleGroup.CORE, difficulty = Difficulty.INTERMEDIATE, equipment = Equipment.MAT,
            description = "Ngồi, chân nhấc khỏi mặt đất, vặn người sang hai bên.",
            defaultReps = 20, defaultRestSeconds = 30, caloriesPerMinute = 6.0),
        ExerciseInfo("co6", "Đá chân bụng dưới", "Leg Raises", "⬆️",
            MuscleGroup.CORE, difficulty = Difficulty.INTERMEDIATE, equipment = Equipment.MAT,
            description = "Nằm ngửa, nâng hai chân thẳng lên cao 90 độ, hạ xuống chậm.",
            defaultReps = 12, defaultRestSeconds = 45, caloriesPerMinute = 5.0),
        ExerciseInfo("co7", "Đá chéo (Flutter Kicks)", "Flutter Kicks", "🦵",
            MuscleGroup.CORE, difficulty = Difficulty.INTERMEDIATE, equipment = Equipment.MAT,
            description = "Nằm ngửa, nhấc chân khỏi mặt đất, đá đan chéo lên xuống.",
            defaultDurationSeconds = 30, defaultReps = null, defaultRestSeconds = 30, caloriesPerMinute = 7.0),
        ExerciseInfo("co8", "Plank nghiêng", "Side Plank", "📐",
            MuscleGroup.CORE, difficulty = Difficulty.INTERMEDIATE, equipment = Equipment.MAT,
            description = "Nghiêng người, chống một khuỷu tay, giữ thân thẳng.",
            defaultDurationSeconds = 30, defaultReps = null, defaultRestSeconds = 20, caloriesPerMinute = 4.0),
    )

    /** Bài tập cardio. */
    val cardioExercises = listOf(
        ExerciseInfo("ca1", "Burpees", "Burpees", "⚡",
            MuscleGroup.CARDIO, listOf(MuscleGroup.FULL_BODY),
            difficulty = Difficulty.ADVANCED,
            description = "Đứng → hít đất → thu chân → đứng dậy → bật nhảy vỗ tay.",
            tips = "Động tác toàn thân đốt mỡ cực mạnh! Hít thở đều.",
            defaultReps = 8, defaultRestSeconds = 60, caloriesPerMinute = 15.0),
        ExerciseInfo("ca2", "Nhảy dang tay chân", "Jumping Jacks", "🤸",
            MuscleGroup.CARDIO, difficulty = Difficulty.BEGINNER,
            description = "Bật nhảy dang rộng tay chân sang ngang, thu về.",
            defaultDurationSeconds = 30, defaultReps = null, defaultRestSeconds = 20, caloriesPerMinute = 8.0),
        ExerciseInfo("ca3", "Chạy nâng cao đùi", "High Knees", "🏃",
            MuscleGroup.CARDIO, difficulty = Difficulty.INTERMEDIATE,
            description = "Chạy tại chỗ nâng đầu gối cao ngang hông.",
            defaultDurationSeconds = 30, defaultReps = null, defaultRestSeconds = 20, caloriesPerMinute = 10.0),
        ExerciseInfo("ca4", "Nhảy squat", "Squat Jumps", "⬆️",
            MuscleGroup.CARDIO, listOf(MuscleGroup.LEGS),
            difficulty = Difficulty.ADVANCED,
            description = "Squat sâu rồi bật nhảy lên cao, tiếp đất nhẹ nhàng.",
            defaultReps = 10, defaultRestSeconds = 60, caloriesPerMinute = 12.0),
        ExerciseInfo("ca5", "Đá mông", "Butt Kicks", "🦵",
            MuscleGroup.CARDIO, difficulty = Difficulty.BEGINNER,
            description = "Chạy tại chỗ đá gót chân chạm mông.",
            defaultDurationSeconds = 30, defaultReps = null, defaultRestSeconds = 20, caloriesPerMinute = 8.0),
        ExerciseInfo("ca6", "Nhảy dây (mô phỏng)", "Jump Rope (Simulated)", "🪢",
            MuscleGroup.CARDIO, difficulty = Difficulty.INTERMEDIATE,
            description = "Mô phỏng động tác nhảy dây bằng tay và chân.",
            defaultDurationSeconds = 45, defaultReps = null, defaultRestSeconds = 20, caloriesPerMinute = 12.0),
    )

    /** Bài tập toàn thân. */
    val fullBodyExercises = listOf(
        ExerciseInfo("fb1", "Burpees", "Burpees", "⚡",
            MuscleGroup.FULL_BODY, listOf(MuscleGroup.CARDIO, MuscleGroup.CHEST, MuscleGroup.LEGS),
            difficulty = Difficulty.ADVANCED,
            description = "Động tác toàn thân: đứng → hít đất → bật nhảy.",
            defaultReps = 8, defaultRestSeconds = 60, caloriesPerMinute = 15.0),
        ExerciseInfo("fb2", "Chống đẩy xoay người", "Push-up to Side Plank", "🔄",
            MuscleGroup.FULL_BODY, listOf(MuscleGroup.CHEST, MuscleGroup.CORE, MuscleGroup.SHOULDERS),
            difficulty = Difficulty.ADVANCED,
            description = "Hít đất xong xoay người sang plank nghiêng.",
            defaultReps = 8, defaultRestSeconds = 60, caloriesPerMinute = 9.0),
        ExerciseInfo("fb3", "Jumping Jacks + Squat", "Jump Squat Jacks", "🤸",
            MuscleGroup.FULL_BODY, listOf(MuscleGroup.CARDIO, MuscleGroup.LEGS),
            difficulty = Difficulty.INTERMEDIATE,
            description = "Jumping jack kết hợp squat khi đáp xuống.",
            defaultReps = 12, defaultRestSeconds = 45, caloriesPerMinute = 10.0),
        ExerciseInfo("fb4", "Đứng dậy ngồi xuống ghế", "Chair Squats", "🪑",
            MuscleGroup.FULL_BODY, listOf(MuscleGroup.LEGS),
            difficulty = Difficulty.BEGINNER, equipment = Equipment.BENCH,
            description = "Ngồi xuống ghế rồi đứng dậy, lặp lại liên tục.",
            defaultReps = 15, defaultRestSeconds = 30, caloriesPerMinute = 5.0),
    )
}
