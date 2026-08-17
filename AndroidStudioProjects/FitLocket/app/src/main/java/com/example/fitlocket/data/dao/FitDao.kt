package com.example.fitlocket.data.dao

import androidx.room.*
import androidx.paging.PagingSource
import com.example.fitlocket.data.model.*
import kotlinx.coroutines.flow.Flow

@Dao
interface FitDao {
    // ─── User / Thành viên ───

    /** Thêm mới hoặc cập nhật thông tin thành viên (REPLACE nếu trùng id). */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUser(user: User)

    /** Lấy tất cả thành viên, sắp xếp theo id (thứ tự thêm vào). */
    @Query("SELECT * FROM user_table ORDER BY id ASC")
    fun getAllUsers(): Flow<List<User>>

    /** Lấy thông tin một thành viên theo id. */
    @Query("SELECT * FROM user_table WHERE id = :userId")
    fun getUserById(userId: Int): Flow<User?>

    /** Xoá toàn bộ chỉ số cân của một thành viên. */
    @Query("DELETE FROM weight_metrics WHERE userId = :userId")
    suspend fun deleteWeightMetricsByUserId(userId: Int)

    /** Xoá toàn bộ nhật ký ảnh của một thành viên. */
    @Query("DELETE FROM media_posts WHERE userId = :userId")
    suspend fun deleteMediaPostsByUserId(userId: Int)

    /** Xoá một thành viên (cùng toàn bộ dữ liệu cân + ảnh của họ). */
    @Delete
    suspend fun deleteUser(user: User)

    /** Cập nhật thông tin thành viên (dùng khi sửa hồ sơ). */
    @Update
    suspend fun updateUser(user: User)

    /** Cập nhật cân nặng gần nhất cho thành viên. */
    @Query("UPDATE user_table SET lastWeight = :weight WHERE id = :userId")
    suspend fun updateLastWeight(userId: Int, weight: Double)

    /** Cập nhật thông tin dị ứng, bệnh lý và sở thích ăn uống cho thành viên. */
    @Query("UPDATE user_table SET allergies = :allergies, medicalConditions = :medicalConditions, dietaryPreferences = :dietaryPreferences WHERE id = :userId")
    suspend fun updateUserHealthProfile(userId: Int, allergies: String?, medicalConditions: String?, dietaryPreferences: String?)

    // ─── Weight Metrics / Chỉ số cân ───

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertWeightMetric(metric: WeightMetric)

    /** Cập nhật chỉ số cân (cho phép sửa số cân sau khi đã lưu). */
    @Update
    suspend fun updateWeightMetric(metric: WeightMetric)

    /** Lấy lịch sử chỉ số theo userId. */
    @Query("SELECT * FROM weight_metrics WHERE userId = :userId ORDER BY timestamp DESC")
    fun getWeightMetricsByUserId(userId: Int): Flow<List<WeightMetric>>

    /** Lấy tất cả chỉ số (không filter — dùng cho admin). */
    @Query("SELECT * FROM weight_metrics ORDER BY timestamp DESC")
    fun getAllWeightMetrics(): Flow<List<WeightMetric>>

    /** Xoá một lần đo trong lịch sử. */
    @Delete
    suspend fun deleteWeightMetric(metric: WeightMetric)

    /** Lấy cân nặng gần nhất của user (cho outlier detection). */
    @Query("SELECT lastWeight FROM user_table WHERE id = :userId")
    suspend fun getLastWeight(userId: Int): Double?

    // ─── Media Posts / Nhật ký ảnh ───

    @Insert
    suspend fun insertMediaPost(post: MediaPost)

    /** Lấy nhật ký ảnh theo userId. */
    @Query("SELECT * FROM media_posts WHERE userId = :userId ORDER BY timestamp DESC")
    fun getPostsByUserId(userId: Int): Flow<List<MediaPost>>

    /** Lấy tất cả nhật ký ảnh. */
    @Query("SELECT * FROM media_posts ORDER BY timestamp DESC")
    fun getAllPosts(): Flow<List<MediaPost>>

    /** Lọc nhật ký ảnh theo loại (FOOD / BODY). */
    @Query("SELECT * FROM media_posts WHERE type = :postType ORDER BY timestamp DESC")
    fun getPostsByType(postType: String): Flow<List<MediaPost>>

    /** Lọc nhật ký ảnh theo userId + loại. */
    @Query("SELECT * FROM media_posts WHERE userId = :userId AND type = :postType ORDER BY timestamp DESC")
    fun getPostsByUserIdAndType(userId: Int, postType: String): Flow<List<MediaPost>>

    /** Cập nhật caption của một bài viết. */
    @Query("UPDATE media_posts SET caption = :newCaption WHERE id = :postId")
    suspend fun updateMediaPostCaption(postId: Int, newCaption: String)

    // ─── Chat Sessions / Lịch sử AI ───

    @Insert
    suspend fun insertChatSession(session: ChatSession)

    @Query("SELECT * FROM chat_sessions ORDER BY createdAt DESC")
    fun getAllChatSessions(): Flow<List<ChatSession>>

    @Query("SELECT * FROM chat_sessions WHERE userId = :userId ORDER BY createdAt DESC")
    fun getChatSessionsByUserId(userId: Int): Flow<List<ChatSession>>

    @Delete
    suspend fun deleteChatSession(session: ChatSession)

    @Query("DELETE FROM chat_sessions")
    suspend fun deleteAllChatSessions()

    // ─── Workout Sessions / Lịch sử tập luyện ───

    @Insert
    suspend fun insertWorkoutSession(session: WorkoutSession)

    @Query("SELECT * FROM workout_sessions WHERE userId = :userId ORDER BY timestamp DESC")
    fun getWorkoutSessionsByUserId(userId: Int): Flow<List<WorkoutSession>>

    @Query("SELECT * FROM workout_sessions WHERE userId = :userId ORDER BY timestamp DESC LIMIT :limit")
    suspend fun getRecentWorkoutSessions(userId: Int, limit: Int): List<WorkoutSession>

    @Query("SELECT * FROM workout_sessions ORDER BY timestamp DESC")
    fun getAllWorkoutSessions(): Flow<List<WorkoutSession>>

    @Delete
    suspend fun deleteWorkoutSession(session: WorkoutSession)

    @Query("DELETE FROM workout_sessions WHERE userId = :userId")
    suspend fun deleteWorkoutSessionsByUserId(userId: Int)

    // ─── XP & Workout Count ───

    @Query("UPDATE user_table SET xpPoints = xpPoints + :xp, workoutCount = workoutCount + 1 WHERE id = :userId")
    suspend fun addWorkoutXp(userId: Int, xp: Int)

    // ─── Workout Reminder ───

    @Query("SELECT COUNT(*) FROM workout_sessions WHERE userId = :userId AND timestamp >= :startOfDay")
    suspend fun getWorkoutCountSince(userId: Int, startOfDay: Long): Int

    // ─── Water Entries / Nước uống ───

    @Insert
    suspend fun insertWaterEntry(entry: WaterEntry)

    @Query("SELECT * FROM water_entries WHERE userId = :userId AND timestamp >= :startOfDay AND timestamp < :endOfDay ORDER BY timestamp ASC")
    fun getWaterEntriesForDay(userId: Int, startOfDay: Long, endOfDay: Long): Flow<List<WaterEntry>>

    @Query("SELECT COALESCE(SUM(amountMl), 0) FROM water_entries WHERE userId = :userId AND timestamp >= :startOfDay AND timestamp < :endOfDay")
    suspend fun getTotalWaterForDay(userId: Int, startOfDay: Long, endOfDay: Long): Int

    @Query("SELECT * FROM water_entries WHERE userId = :userId ORDER BY timestamp DESC")
    fun getAllWaterEntries(userId: Int): Flow<List<WaterEntry>>

    @Delete
    suspend fun deleteWaterEntry(entry: WaterEntry)

    @Query("DELETE FROM water_entries WHERE userId = :userId")
    suspend fun deleteWaterEntriesByUserId(userId: Int)

    // ─── Weight Goals / Mục tiêu cân nặng ───

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWeightGoal(goal: WeightGoal)

    @Query("SELECT * FROM weight_goals WHERE userId = :userId ORDER BY startDate DESC")
    fun getWeightGoalsByUserId(userId: Int): Flow<List<WeightGoal>>

    @Query("SELECT * FROM weight_goals WHERE userId = :userId AND isActive = 1 LIMIT 1")
    fun getActiveWeightGoal(userId: Int): Flow<WeightGoal?>

    @Query("UPDATE weight_goals SET isActive = 0 WHERE userId = :userId")
    suspend fun deactivateAllGoals(userId: Int)

    @Delete
    suspend fun deleteWeightGoal(goal: WeightGoal)

    @Query("DELETE FROM weight_goals WHERE userId = :userId")
    suspend fun deleteWeightGoalsByUserId(userId: Int)

    // ─── Fasting Sessions / Lịch sử nhịn ăn ───

    @Insert
    suspend fun insertFastingSession(session: FastingSession)

    @Query("SELECT * FROM fasting_sessions WHERE startTime >= :startTime AND startTime < :endTime ORDER BY startTime DESC")
    fun getFastingSessionsInRange(startTime: Long, endTime: Long): Flow<List<FastingSession>>

    @Query("SELECT * FROM fasting_sessions ORDER BY startTime DESC")
    fun getAllFastingSessions(): Flow<List<FastingSession>>

    @Query("DELETE FROM fasting_sessions")
    suspend fun deleteAllFastingSessions()

    // ─── Personal Goals / Mục tiêu cá nhân ───

    @Query("UPDATE user_table SET dailyStepGoal = :steps WHERE id = :userId")
    suspend fun updateDailyStepGoal(userId: Int, steps: Int)

    @Query("UPDATE user_table SET dailyWaterGoalMl = :waterMl WHERE id = :userId")
    suspend fun updateDailyWaterGoal(userId: Int, waterMl: Int)

    @Query("UPDATE user_table SET dailyCalorieGoal = :calories WHERE id = :userId")
    suspend fun updateDailyCalorieGoal(userId: Int, calories: Int)

    // ─── Calorie Entries / Lịch sử calo ───

    @Insert
    suspend fun insertCalorieEntry(entry: CalorieEntry)

    @Query("SELECT * FROM calorie_entries WHERE userId = :userId AND timestamp >= :startOfDay AND timestamp < :endOfDay ORDER BY timestamp ASC")
    fun getCalorieEntriesForDay(userId: Int, startOfDay: Long, endOfDay: Long): Flow<List<CalorieEntry>>

    @Query("SELECT COALESCE(SUM(amountCalories), 0) FROM calorie_entries WHERE userId = :userId AND timestamp >= :startOfDay AND timestamp < :endOfDay")
    suspend fun getTotalCaloriesForDay(userId: Int, startOfDay: Long, endOfDay: Long): Int

    /** Lấy tất cả entries trong khoảng thời gian [startTime, endTime) — dùng cho weekly/monthly batch query */
    @Query("SELECT * FROM calorie_entries WHERE userId = :userId AND timestamp >= :startTime AND timestamp < :endTime ORDER BY timestamp ASC")
    suspend fun getCalorieEntriesInRange(userId: Int, startTime: Long, endTime: Long): List<CalorieEntry>

    @Query("SELECT * FROM calorie_entries WHERE userId = :userId ORDER BY timestamp DESC")
    fun getAllCalorieEntries(userId: Int): Flow<List<CalorieEntry>>

    @Update
    suspend fun updateCalorieEntry(entry: CalorieEntry)

    @Delete
    suspend fun deleteCalorieEntry(entry: CalorieEntry)

    @Query("DELETE FROM calorie_entries WHERE userId = :userId")
    suspend fun deleteCalorieEntriesByUserId(userId: Int)

    // ─── Meal Presets / Món ăn yêu thích ───

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMealPreset(preset: MealPreset)

    @Query("SELECT * FROM meal_presets WHERE userId = :userId ORDER BY sortOrder ASC, id ASC")
    fun getMealPresetsByUserId(userId: Int): Flow<List<MealPreset>>

    @Delete
    suspend fun deleteMealPreset(preset: MealPreset)

    @Query("DELETE FROM meal_presets WHERE userId = :userId")
    suspend fun deleteMealPresetsByUserId(userId: Int)

    @Query("UPDATE meal_presets SET sortOrder = :order WHERE id = :presetId")
    suspend fun updateMealPresetOrder(presetId: Int, order: Int)

    // ─── Custom Workout Days / Bài tập custom ───

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomWorkoutDay(day: CustomWorkoutDay)

    @Query("SELECT * FROM custom_workout_days WHERE dayIndex = :dayIndex")
    suspend fun getCustomWorkoutDay(dayIndex: Int): CustomWorkoutDay?

    @Query("SELECT * FROM custom_workout_days ORDER BY dayIndex ASC")
    fun getAllCustomWorkoutDays(): Flow<List<CustomWorkoutDay>>

    @Query("DELETE FROM custom_workout_days WHERE dayIndex = :dayIndex")
    suspend fun deleteCustomWorkoutDay(dayIndex: Int)

    @Query("DELETE FROM custom_workout_days")
    suspend fun deleteAllCustomWorkoutDays()

    // ─── Paging Queries ───

    @Query("SELECT * FROM weight_metrics WHERE userId = :userId ORDER BY timestamp DESC")
    fun getWeightMetricsPaging(userId: Int): PagingSource<Int, WeightMetric>

    @Query("SELECT * FROM calorie_entries WHERE userId = :userId ORDER BY timestamp DESC")
    fun getCalorieEntriesPaging(userId: Int): PagingSource<Int, CalorieEntry>

    @Query("SELECT * FROM water_entries WHERE userId = :userId ORDER BY timestamp DESC")
    fun getWaterEntriesPaging(userId: Int): PagingSource<Int, WaterEntry>

    @Query("SELECT * FROM media_posts WHERE userId = :userId ORDER BY timestamp DESC")
    fun getPostsPaging(userId: Int): PagingSource<Int, MediaPost>

    @Query("SELECT * FROM workout_sessions WHERE userId = :userId ORDER BY timestamp DESC")
    fun getWorkoutSessionsPaging(userId: Int): PagingSource<Int, WorkoutSession>
}
