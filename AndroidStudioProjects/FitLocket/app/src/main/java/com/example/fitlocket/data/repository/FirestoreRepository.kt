package com.example.fitlocket.data.repository

import com.example.fitlocket.data.model.*
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.tasks.await

/**
 * Chịu trách nhiệm đồng bộ dữ liệu sức khỏe (không bao gồm ảnh nhật ký) lên Cloud Firestore.
 *
 * Cấu trúc Firestore:
 *   users/{uid}/profile              → thông tin User
 *   users/{uid}/weight_metrics/      → collection WeightMetric
 *   users/{uid}/workout_sessions/    → collection WorkoutSession
 *   users/{uid}/water_entries/       → collection WaterEntry
 *   users/{uid}/calorie_entries/     → collection CalorieEntry
 *   users/{uid}/meal_presets/        → collection MealPreset
 *   users/{uid}/fasting_sessions/    → collection FastingSession
 *   users/{uid}/weight_goals/        → collection WeightGoal
 *   users/{uid}/chat_sessions/       → collection ChatSession
 *   users/{uid}/custom_workout_days/ → collection CustomWorkoutDay
 *
 * media_posts (ảnh nhật ký) ❌ KHÔNG được lưu lên Firestore.
 */
class FirestoreRepository {

    private val db: FirebaseFirestore by lazy { FirebaseFirestore.getInstance() }
    private val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }

    /** Lấy UID hiện tại. Null nếu chưa đăng nhập. */
    private val uid: String? get() = auth.currentUser?.uid

    /** Root document của user hiện tại. */
    private fun userRoot() = uid?.let { db.collection("users").document(it) }

    // ─────────────────────────────────────────────────────────────────────────
    // PUSH — Ghi dữ liệu lên Firestore (fire-and-forget, gọi trong coroutine)
    // ─────────────────────────────────────────────────────────────────────────

    /** Đẩy thông tin hồ sơ người dùng lên Firestore. */
    suspend fun pushUser(user: User) {
        val root = userRoot() ?: return
        val data = mapOf(
            "name"                  to user.name,
            "height"                to user.height,
            "actualAge"             to user.actualAge,
            "gender"                to user.gender,
            "goal"                  to user.goal,
            "lastWeight"            to user.lastWeight,
            "neckCircumference"     to user.neckCircumference,
            "waistCircumference"    to user.waistCircumference,
            "hipCircumference"      to user.hipCircumference,
            "xpPoints"              to user.xpPoints,
            "workoutCount"          to user.workoutCount,
            "dailyStepGoal"         to user.dailyStepGoal,
            "dailyWaterGoalMl"      to user.dailyWaterGoalMl,
            "dailyCalorieGoal"      to user.dailyCalorieGoal,
            "allergies"             to user.allergies,
            "medicalConditions"     to user.medicalConditions,
            "dietaryPreferences"    to user.dietaryPreferences
        )
        try {
            root.collection("profile").document("main").set(data, SetOptions.merge()).await()
        } catch (e: Exception) {
            android.util.Log.e("FirestoreRepo", "pushUser failed: ${e.message}", e)
        }
    }

    /** Đẩy một chỉ số cân nặng lên Firestore. */
    suspend fun pushWeightMetric(metric: WeightMetric) {
        val root = userRoot() ?: return
        val data = mapOf(
            "userId"                    to metric.userId,
            "weight"                    to metric.weight,
            "bmi"                       to metric.bmi,
            "fatPercentage"             to metric.fatPercentage,
            "fatMass"                   to metric.fatMass,
            "skeletalMusclePercentage"  to metric.skeletalMusclePercentage,
            "skeletalMuscleMass"        to metric.skeletalMuscleMass,
            "musclePercentage"          to metric.musclePercentage,
            "muscleMass"                to metric.muscleMass,
            "waterPercentage"           to metric.waterPercentage,
            "waterMass"                 to metric.waterMass,
            "visceralFat"               to metric.visceralFat,
            "boneMass"                  to metric.boneMass,
            "bmr"                       to metric.bmr,
            "proteinPercentage"         to metric.proteinPercentage,
            "obesityPercentage"         to metric.obesityPercentage,
            "metabolicAge"              to metric.metabolicAge,
            "lbm"                       to metric.lbm,
            "timestamp"                 to metric.timestamp
        )
        try {
            root.collection("weight_metrics").document(metric.timestamp.toString()).set(data).await()
        } catch (e: Exception) {
            android.util.Log.e("FirestoreRepo", "pushWeightMetric failed: ${e.message}", e)
        }
    }

    /** Đẩy một buổi tập lên Firestore. */
    suspend fun pushWorkoutSession(session: WorkoutSession) {
        val root = userRoot() ?: return
        val data = mapOf(
            "userId"              to session.userId,
            "title"               to session.title,
            "totalExercises"      to session.totalExercises,
            "completedExercises"  to session.completedExercises,
            "xpEarned"            to session.xpEarned,
            "durationSeconds"     to session.durationSeconds,
            "timestamp"           to session.timestamp
        )
        try {
            root.collection("workout_sessions").document(session.timestamp.toString()).set(data).await()
        } catch (e: Exception) {
            android.util.Log.e("FirestoreRepo", "pushWorkoutSession failed: ${e.message}", e)
        }
    }

    /** Đẩy một lần uống nước lên Firestore. */
    suspend fun pushWaterEntry(entry: WaterEntry) {
        val root = userRoot() ?: return
        val data = mapOf(
            "userId"    to entry.userId,
            "amountMl"  to entry.amountMl,
            "timestamp" to entry.timestamp
        )
        try {
            root.collection("water_entries").document(entry.timestamp.toString()).set(data).await()
        } catch (e: Exception) {
            android.util.Log.e("FirestoreRepo", "pushWaterEntry failed: ${e.message}", e)
        }
    }

    /** Xoá một lần uống nước khỏi Firestore. */
    suspend fun deleteWaterEntry(entry: WaterEntry) {
        val root = userRoot() ?: return
        try {
            root.collection("water_entries").document(entry.timestamp.toString()).delete().await()
        } catch (e: Exception) {
            android.util.Log.e("FirestoreRepo", "deleteWaterEntry failed: ${e.message}", e)
        }
    }

    /** Đẩy một lần ăn/calo lên Firestore. */
    suspend fun pushCalorieEntry(entry: CalorieEntry) {
        val root = userRoot() ?: return
        val data = mapOf(
            "userId"          to entry.userId,
            "amountCalories"  to entry.amountCalories,
            "description"     to entry.description,
            "mealType"        to entry.mealType,
            "timestamp"       to entry.timestamp
        )
        try {
            root.collection("calorie_entries").document(entry.timestamp.toString()).set(data).await()
        } catch (e: Exception) {
            android.util.Log.e("FirestoreRepo", "pushCalorieEntry failed: ${e.message}", e)
        }
    }

    /** Xoá một entry calo khỏi Firestore. */
    suspend fun deleteCalorieEntry(entry: CalorieEntry) {
        val root = userRoot() ?: return
        try {
            root.collection("calorie_entries").document(entry.timestamp.toString()).delete().await()
        } catch (e: Exception) {
            android.util.Log.e("FirestoreRepo", "deleteCalorieEntry failed: ${e.message}", e)
        }
    }

    /** Đẩy một món ăn yêu thích lên Firestore. */
    suspend fun pushMealPreset(preset: MealPreset) {
        val root = userRoot() ?: return
        val docId = "${preset.userId}_${preset.name.hashCode()}"
        val data = mapOf(
            "userId"    to preset.userId,
            "name"      to preset.name,
            "calories"  to preset.calories,
            "mealType"  to preset.mealType,
            "emoji"     to preset.emoji,
            "sortOrder" to preset.sortOrder
        )
        try {
            root.collection("meal_presets").document(docId).set(data).await()
        } catch (e: Exception) {
            android.util.Log.e("FirestoreRepo", "pushMealPreset failed: ${e.message}", e)
        }
    }

    /** Xoá một món ăn yêu thích khỏi Firestore. */
    suspend fun deleteMealPreset(preset: MealPreset) {
        val root = userRoot() ?: return
        val docId = "${preset.userId}_${preset.name.hashCode()}"
        try {
            root.collection("meal_presets").document(docId).delete().await()
        } catch (e: Exception) {
            android.util.Log.e("FirestoreRepo", "deleteMealPreset failed: ${e.message}", e)
        }
    }

    /** Đẩy một phiên nhịn ăn lên Firestore. */
    suspend fun pushFastingSession(session: FastingSession) {
        val root = userRoot() ?: return
        val data = mapOf(
            "startTime"       to session.startTime,
            "endTime"         to session.endTime,
            "modeLabel"       to session.modeLabel,
            "fastingHours"    to session.fastingHours,
            "durationSeconds" to session.durationSeconds,
            "completed"       to session.completed
        )
        try {
            root.collection("fasting_sessions").document(session.startTime.toString()).set(data).await()
        } catch (e: Exception) {
            android.util.Log.e("FirestoreRepo", "pushFastingSession failed: ${e.message}", e)
        }
    }

    /** Đẩy một mục tiêu cân nặng lên Firestore. */
    suspend fun pushWeightGoal(goal: WeightGoal) {
        val root = userRoot() ?: return
        val data = mapOf(
            "userId"        to goal.userId,
            "targetWeight"  to goal.targetWeight,
            "startWeight"   to goal.startWeight,
            "startDate"     to goal.startDate,
            "targetDate"    to goal.targetDate,
            "note"          to goal.note,
            "isActive"      to goal.isActive
        )
        try {
            root.collection("weight_goals").document(goal.startDate.toString()).set(data).await()
        } catch (e: Exception) {
            android.util.Log.e("FirestoreRepo", "pushWeightGoal failed: ${e.message}", e)
        }
    }

    /** Xoá mục tiêu cân nặng khỏi Firestore. */
    suspend fun deleteWeightGoal(goal: WeightGoal) {
        val root = userRoot() ?: return
        try {
            root.collection("weight_goals").document(goal.startDate.toString()).delete().await()
        } catch (e: Exception) {
            android.util.Log.e("FirestoreRepo", "deleteWeightGoal failed: ${e.message}", e)
        }
    }

    /** Đẩy một phiên chat AI lên Firestore. */
    suspend fun pushChatSession(session: ChatSession) {
        val root = userRoot() ?: return
        val data = mapOf(
            "userId"       to session.userId,
            "title"        to session.title,
            "messagesJson" to session.messagesJson,
            "createdAt"    to session.createdAt
        )
        try {
            root.collection("chat_sessions").document(session.createdAt.toString()).set(data).await()
        } catch (e: Exception) {
            android.util.Log.e("FirestoreRepo", "pushChatSession failed: ${e.message}", e)
        }
    }

    /** Xoá phiên chat AI khỏi Firestore. */
    suspend fun deleteChatSession(session: ChatSession) {
        val root = userRoot() ?: return
        try {
            root.collection("chat_sessions").document(session.createdAt.toString()).delete().await()
        } catch (e: Exception) {
            android.util.Log.e("FirestoreRepo", "deleteChatSession failed: ${e.message}", e)
        }
    }

    /** Đẩy lịch tập custom của 1 ngày lên Firestore. */
    suspend fun pushCustomWorkoutDay(day: CustomWorkoutDay) {
        val root = userRoot() ?: return
        val data = mapOf(
            "dayIndex"      to day.dayIndex,
            "exercisesJson" to day.exercisesJson,
            "lastModified"  to day.lastModified
        )
        try {
            root.collection("custom_workout_days").document(day.dayIndex.toString()).set(data).await()
        } catch (e: Exception) {
            android.util.Log.e("FirestoreRepo", "pushCustomWorkoutDay failed: ${e.message}", e)
        }
    }

    /** Xoá lịch tập custom của 1 ngày khỏi Firestore. */
    suspend fun deleteCustomWorkoutDay(dayIndex: Int) {
        val root = userRoot() ?: return
        try {
            root.collection("custom_workout_days").document(dayIndex.toString()).delete().await()
        } catch (e: Exception) {
            android.util.Log.e("FirestoreRepo", "deleteCustomWorkoutDay failed: ${e.message}", e)
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // PULL — Đọc dữ liệu từ Firestore về Room (khi restore sau đăng nhập)
    // ─────────────────────────────────────────────────────────────────────────

    /** Đọc hồ sơ User từ Firestore. Trả về null nếu chưa có data hoặc chưa đăng nhập. */
    suspend fun pullUser(): User? {
        val root = userRoot() ?: return null
        return try {
            val doc = root.collection("profile").document("main").get().await()
            if (!doc.exists()) return null
            User(
                name                = doc.getString("name") ?: "Tôi",
                height              = doc.getDouble("height") ?: 170.0,
                actualAge           = (doc.getLong("actualAge") ?: 25L).toInt(),
                gender              = doc.getString("gender") ?: "NAM",
                goal                = doc.getString("goal") ?: "Cải thiện sức khỏe",
                lastWeight          = doc.getDouble("lastWeight"),
                neckCircumference   = doc.getDouble("neckCircumference"),
                waistCircumference  = doc.getDouble("waistCircumference"),
                hipCircumference    = doc.getDouble("hipCircumference"),
                xpPoints            = (doc.getLong("xpPoints") ?: 0L).toInt(),
                workoutCount        = (doc.getLong("workoutCount") ?: 0L).toInt(),
                dailyStepGoal       = (doc.getLong("dailyStepGoal") ?: 10000L).toInt(),
                dailyWaterGoalMl    = (doc.getLong("dailyWaterGoalMl") ?: 2000L).toInt(),
                dailyCalorieGoal    = (doc.getLong("dailyCalorieGoal") ?: 2200L).toInt(),
                allergies           = doc.getString("allergies"),
                medicalConditions   = doc.getString("medicalConditions"),
                dietaryPreferences  = doc.getString("dietaryPreferences")
            )
        } catch (e: Exception) {
            android.util.Log.e("FirestoreRepo", "pullUser failed: ${e.message}", e)
            null
        }
    }

    /** Đọc tất cả WeightMetric từ Firestore. */
    suspend fun pullWeightMetrics(localUserId: Int): List<WeightMetric> {
        val root = userRoot() ?: return emptyList()
        return try {
            val docs = root.collection("weight_metrics").get().await()
            docs.documents.mapNotNull { doc ->
                try {
                    WeightMetric(
                        userId                  = localUserId,
                        weight                  = doc.getDouble("weight") ?: 0.0,
                        bmi                     = doc.getDouble("bmi") ?: 0.0,
                        fatPercentage           = doc.getDouble("fatPercentage") ?: 0.0,
                        fatMass                 = doc.getDouble("fatMass") ?: 0.0,
                        skeletalMusclePercentage = doc.getDouble("skeletalMusclePercentage") ?: 0.0,
                        skeletalMuscleMass      = doc.getDouble("skeletalMuscleMass") ?: 0.0,
                        musclePercentage        = doc.getDouble("musclePercentage") ?: 0.0,
                        muscleMass              = doc.getDouble("muscleMass") ?: 0.0,
                        waterPercentage         = doc.getDouble("waterPercentage") ?: 0.0,
                        waterMass               = doc.getDouble("waterMass") ?: 0.0,
                        visceralFat             = doc.getDouble("visceralFat") ?: 0.0,
                        boneMass                = doc.getDouble("boneMass") ?: 0.0,
                        bmr                     = doc.getDouble("bmr") ?: 0.0,
                        proteinPercentage       = doc.getDouble("proteinPercentage") ?: 0.0,
                        obesityPercentage       = doc.getDouble("obesityPercentage") ?: 0.0,
                        metabolicAge            = (doc.getLong("metabolicAge") ?: 0L).toInt(),
                        lbm                     = doc.getDouble("lbm") ?: 0.0,
                        timestamp               = doc.getLong("timestamp") ?: 0L
                    )
                } catch (e: Exception) { null }
            }
        } catch (e: Exception) {
            android.util.Log.e("FirestoreRepo", "pullWeightMetrics failed: ${e.message}", e)
            emptyList()
        }
    }

    /** Đọc tất cả WorkoutSession từ Firestore. */
    suspend fun pullWorkoutSessions(localUserId: Int): List<WorkoutSession> {
        val root = userRoot() ?: return emptyList()
        return try {
            val docs = root.collection("workout_sessions").get().await()
            docs.documents.mapNotNull { doc ->
                try {
                    WorkoutSession(
                        userId              = localUserId,
                        title               = doc.getString("title") ?: "",
                        totalExercises      = (doc.getLong("totalExercises") ?: 0L).toInt(),
                        completedExercises  = (doc.getLong("completedExercises") ?: 0L).toInt(),
                        xpEarned            = (doc.getLong("xpEarned") ?: 0L).toInt(),
                        durationSeconds     = (doc.getLong("durationSeconds") ?: 0L).toInt(),
                        timestamp           = doc.getLong("timestamp") ?: 0L
                    )
                } catch (e: Exception) { null }
            }
        } catch (e: Exception) {
            android.util.Log.e("FirestoreRepo", "pullWorkoutSessions failed: ${e.message}", e)
            emptyList()
        }
    }

    /** Đọc tất cả WaterEntry từ Firestore. */
    suspend fun pullWaterEntries(localUserId: Int): List<WaterEntry> {
        val root = userRoot() ?: return emptyList()
        return try {
            val docs = root.collection("water_entries").get().await()
            docs.documents.mapNotNull { doc ->
                try {
                    WaterEntry(
                        userId      = localUserId,
                        amountMl    = (doc.getLong("amountMl") ?: 0L).toInt(),
                        timestamp   = doc.getLong("timestamp") ?: 0L
                    )
                } catch (e: Exception) { null }
            }
        } catch (e: Exception) {
            android.util.Log.e("FirestoreRepo", "pullWaterEntries failed: ${e.message}", e)
            emptyList()
        }
    }

    /** Đọc tất cả CalorieEntry từ Firestore. */
    suspend fun pullCalorieEntries(localUserId: Int): List<CalorieEntry> {
        val root = userRoot() ?: return emptyList()
        return try {
            val docs = root.collection("calorie_entries").get().await()
            docs.documents.mapNotNull { doc ->
                try {
                    CalorieEntry(
                        userId          = localUserId,
                        amountCalories  = (doc.getLong("amountCalories") ?: 0L).toInt(),
                        description     = doc.getString("description") ?: "",
                        mealType        = doc.getString("mealType") ?: "SNACK",
                        timestamp       = doc.getLong("timestamp") ?: 0L
                    )
                } catch (e: Exception) { null }
            }
        } catch (e: Exception) {
            android.util.Log.e("FirestoreRepo", "pullCalorieEntries failed: ${e.message}", e)
            emptyList()
        }
    }

    /** Đọc tất cả MealPreset từ Firestore. */
    suspend fun pullMealPresets(localUserId: Int): List<MealPreset> {
        val root = userRoot() ?: return emptyList()
        return try {
            val docs = root.collection("meal_presets").get().await()
            docs.documents.mapNotNull { doc ->
                try {
                    MealPreset(
                        userId      = localUserId,
                        name        = doc.getString("name") ?: "",
                        calories    = (doc.getLong("calories") ?: 0L).toInt(),
                        mealType    = doc.getString("mealType") ?: "SNACK",
                        emoji       = doc.getString("emoji") ?: "🍽️",
                        sortOrder   = (doc.getLong("sortOrder") ?: 0L).toInt()
                    )
                } catch (e: Exception) { null }
            }
        } catch (e: Exception) {
            android.util.Log.e("FirestoreRepo", "pullMealPresets failed: ${e.message}", e)
            emptyList()
        }
    }

    /** Đọc tất cả FastingSession từ Firestore. */
    suspend fun pullFastingSessions(): List<FastingSession> {
        val root = userRoot() ?: return emptyList()
        return try {
            val docs = root.collection("fasting_sessions").get().await()
            docs.documents.mapNotNull { doc ->
                try {
                    FastingSession(
                        startTime       = doc.getLong("startTime") ?: 0L,
                        endTime         = doc.getLong("endTime") ?: 0L,
                        modeLabel       = doc.getString("modeLabel") ?: "",
                        fastingHours    = (doc.getLong("fastingHours") ?: 0L).toInt(),
                        durationSeconds = doc.getLong("durationSeconds") ?: 0L,
                        completed       = doc.getBoolean("completed") ?: false
                    )
                } catch (e: Exception) { null }
            }
        } catch (e: Exception) {
            android.util.Log.e("FirestoreRepo", "pullFastingSessions failed: ${e.message}", e)
            emptyList()
        }
    }

    /** Đọc tất cả WeightGoal từ Firestore. */
    suspend fun pullWeightGoals(localUserId: Int): List<WeightGoal> {
        val root = userRoot() ?: return emptyList()
        return try {
            val docs = root.collection("weight_goals").get().await()
            docs.documents.mapNotNull { doc ->
                try {
                    WeightGoal(
                        userId          = localUserId,
                        targetWeight    = doc.getDouble("targetWeight") ?: 0.0,
                        startWeight     = doc.getDouble("startWeight") ?: 0.0,
                        startDate       = doc.getLong("startDate") ?: 0L,
                        targetDate      = doc.getLong("targetDate"),
                        note            = doc.getString("note") ?: "",
                        isActive        = doc.getBoolean("isActive") ?: false
                    )
                } catch (e: Exception) { null }
            }
        } catch (e: Exception) {
            android.util.Log.e("FirestoreRepo", "pullWeightGoals failed: ${e.message}", e)
            emptyList()
        }
    }

    /** Đọc tất cả ChatSession từ Firestore. */
    suspend fun pullChatSessions(localUserId: Int): List<ChatSession> {
        val root = userRoot() ?: return emptyList()
        return try {
            val docs = root.collection("chat_sessions").get().await()
            docs.documents.mapNotNull { doc ->
                try {
                    ChatSession(
                        userId       = localUserId,
                        title        = doc.getString("title") ?: "",
                        messagesJson = doc.getString("messagesJson") ?: "[]",
                        createdAt    = doc.getLong("createdAt") ?: 0L
                    )
                } catch (e: Exception) { null }
            }
        } catch (e: Exception) {
            android.util.Log.e("FirestoreRepo", "pullChatSessions failed: ${e.message}", e)
            emptyList()
        }
    }

    /** Đọc tất cả CustomWorkoutDay từ Firestore. */
    suspend fun pullCustomWorkoutDays(): List<CustomWorkoutDay> {
        val root = userRoot() ?: return emptyList()
        return try {
            val docs = root.collection("custom_workout_days").get().await()
            docs.documents.mapNotNull { doc ->
                try {
                    CustomWorkoutDay(
                        dayIndex        = (doc.getLong("dayIndex") ?: -1L).toInt().also { if (it < 0) return@mapNotNull null },
                        exercisesJson   = doc.getString("exercisesJson") ?: "[]",
                        lastModified    = doc.getLong("lastModified") ?: 0L
                    )
                } catch (e: Exception) { null }
            }
        } catch (e: Exception) {
            android.util.Log.e("FirestoreRepo", "pullCustomWorkoutDays failed: ${e.message}", e)
            emptyList()
        }
    }

    /** Kiểm tra có dữ liệu Cloud cho user hiện tại không. */
    suspend fun hasCloudData(): Boolean {
        val root = userRoot() ?: return false
        return try {
            val doc = root.collection("profile").document("main").get().await()
            doc.exists()
        } catch (e: Exception) {
            false
        }
    }
}
