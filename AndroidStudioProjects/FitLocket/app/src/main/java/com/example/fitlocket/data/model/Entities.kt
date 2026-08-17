package com.example.fitlocket.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Đại diện cho một thành viên trong gia đình / người dùng.
 * Mỗi thành viên có hồ sơ riêng (tên, chiều cao, tuổi, giới tính, mục tiêu, ảnh đại diện)
 * và cân nặng gần nhất để tiện theo dõi.
 */
@Entity(tableName = "user_table")
data class User(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val height: Double,
    val actualAge: Int,
    val gender: String = "NAM", // "NAM" hoặc "NU" - cần cho công thức BIA
    val goal: String = "Cải thiện sức khỏe",
    val avatar: String? = null,       // Đường dẫn ảnh đại diện (nullable)
    val lastWeight: Double? = null,   // Cân nặng gần nhất (nullable, cập nhật sau mỗi lần cân)
    val neckCircumference: Double? = null,  // Vòng cổ (cm) - dùng cho US Navy formula
    val waistCircumference: Double? = null, // Vòng eo (cm) - dùng cho US Navy formula
    val hipCircumference: Double? = null,   // Vòng hông (cm) - dùng cho US Navy formula (chủ yếu cho nữ)
    val xpPoints: Int = 0,           // Tổng điểm kinh nghiệm tích luỹ
    val workoutCount: Int = 0,       // Tổng số buổi tập đã hoàn thành
    val dailyStepGoal: Int = 10000,  // Mục tiêu bước chân mỗi ngày
    val dailyWaterGoalMl: Int = 2000, // Mục tiêu nước uống mỗi ngày (ml)
    val dailyCalorieGoal: Int = 2200, // Mục tiêu calo mỗi ngày (kcal)
    val allergies: String? = null,
    val medicalConditions: String? = null,
    val dietaryPreferences: String? = null
)

@Entity(tableName = "weight_metrics")
data class WeightMetric(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val userId: Int,
    val weight: Double,
    val bmi: Double,
    val fatPercentage: Double,
    val fatMass: Double,
    val skeletalMusclePercentage: Double,
    val skeletalMuscleMass: Double,
    val musclePercentage: Double,
    val muscleMass: Double,
    val waterPercentage: Double,
    val waterMass: Double,
    val visceralFat: Double,
    val boneMass: Double,
    val bmr: Double,
    val proteinPercentage: Double,
    val obesityPercentage: Double,
    val metabolicAge: Int,
    val lbm: Double,
    val timestamp: Long = System.currentTimeMillis()
)

/**
 * Phiên tư vấn AI đã lưu.
 * messagesJson lưu mảng JSON: [{"role":"USER|AI|SYSTEM","text":"...","timestamp":123}]
 */
@Entity(tableName = "chat_sessions")
data class ChatSession(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,                // Tự động sinh từ nội dung đầu tiên
    val messagesJson: String,         // JSON array of messages
    val userId: Int = 0,              // Thành viên được tư vấn
    val createdAt: Long = System.currentTimeMillis()
)
/**
 * Buổi tập đã hoàn thành — dùng để vẽ biểu đồ chăm chỉ.
 */
@Entity(tableName = "workout_sessions")
data class WorkoutSession(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val userId: Int,
    val title: String,                // Tên bài tập
    val totalExercises: Int,          // Tổng số động tác
    val completedExercises: Int,      // Số động tác đã làm
    val xpEarned: Int,                // XP nhận được
    val durationSeconds: Int,         // Thời gian tập (giây)
    val timestamp: Long = System.currentTimeMillis()
)

/**
 * Bài viết nhật ký (ăn uống / hình thể).
 * userId = 0 có nghĩa là bài viết chung (không gán cho thành viên cụ thể).
 */
@Entity(tableName = "media_posts")
data class MediaPost(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val userId: Int = 0,           // 0 = chung, >0 = của thành viên cụ thể
    val imagePath: String,
    val caption: String,
    val type: String,               // "FOOD" hoặc "BODY"
    val timestamp: Long = System.currentTimeMillis()
)

/**
 * Lượng nước uống trong ngày.
 * Mỗi entry là 1 lần uống, tính bằng ml.
 */
@Entity(tableName = "water_entries")
data class WaterEntry(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val userId: Int,
    val amountMl: Int,              // Số ml mỗi lần uống
    val timestamp: Long = System.currentTimeMillis()
)

/**
 * Lượng calo nạp vào (thức ăn / đồ uống).
 * Mỗi entry là 1 lần ăn/uống, ghi nhận số calo và mô tả.
 */
@Entity(tableName = "calorie_entries")
data class CalorieEntry(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val userId: Int,
    val amountCalories: Int,         // Số calo (kcal)
    val description: String,         // Mô tả món ăn (vd: "Bánh mì ốp la")
    val mealType: String = "SNACK",  // "BREAKFAST", "LUNCH", "DINNER", "SNACK"
    val timestamp: Long = System.currentTimeMillis()
)

/**
 * Món ăn yêu thích / preset — giúp thêm calo nhanh.
 */
@Entity(tableName = "meal_presets")
data class MealPreset(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val userId: Int,
    val name: String,                // Tên món (vd: "Phở bò")
    val calories: Int,               // Số calo (kcal)
    val mealType: String = "SNACK",  // "BREAKFAST", "LUNCH", "DINNER", "SNACK"
    val emoji: String = "🍽️",       // Emoji hiển thị
    val sortOrder: Int = 0           // Thứ tự sắp xếp
)

/**
 * Phiên nhịn ăn đã hoàn thành — dùng cho biểu đồ thống kê.
 */
@Entity(tableName = "fasting_sessions")
data class FastingSession(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val startTime: Long,
    val endTime: Long,
    val modeLabel: String,          // "16:8", "18:6", "20:4"
    val fastingHours: Int,           // 16, 18, 20
    val durationSeconds: Long,       // Tổng số giây đã nhịn
    val completed: Boolean = false   // true = nhịn đủ thời gian, false = kết thúc sớm
)

/**
 * Bài tập custom cho từng ngày trong tuần — lưu vào Room thay vì SharedPreferences.
 */
@Entity(tableName = "custom_workout_days")
data class CustomWorkoutDay(
    @PrimaryKey val dayIndex: Int,        // 0=Thứ2, 6=CN
    val exercisesJson: String,            // JSON array of ParsedExercise
    val lastModified: Long = System.currentTimeMillis()
)

/**
 * Mục tiêu cân nặng — mỗi user có thể có nhiều mục tiêu theo thời gian.
 * isActive = true cho mục tiêu hiện tại.
 */
@Entity(tableName = "weight_goals")
data class WeightGoal(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val userId: Int,
    val targetWeight: Double,       // Cân nặng mục tiêu (kg)
    val startWeight: Double,        // Cân nặng lúc bắt đầu (kg)
    val startDate: Long = System.currentTimeMillis(),
    val targetDate: Long? = null,   // Ngày hoàn thành mục tiêu (nullable)
    val note: String = "",          // Ghi chú
    val isActive: Boolean = true    // true = mục tiêu đang theo đuổi
)
