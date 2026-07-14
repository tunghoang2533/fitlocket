package com.example.fitlocket.data.repository

import com.example.fitlocket.data.dao.FitDao
import com.example.fitlocket.data.model.*
import kotlinx.coroutines.flow.Flow

class FitRepository(private val fitDao: FitDao) {
    // ─── User / Thành viên ───
    val allUsers: Flow<List<User>> = fitDao.getAllUsers()

    fun getUserById(userId: Int): Flow<User?> = fitDao.getUserById(userId)
    suspend fun insertUser(user: User) = fitDao.insertUser(user)
    /** Xoá thành viên + toàn bộ dữ liệu (cân, ảnh, nước, mục tiêu) của họ. */
    suspend fun deleteUser(user: User) {
        fitDao.deleteWeightMetricsByUserId(user.id)
        fitDao.deleteMediaPostsByUserId(user.id)
        fitDao.deleteWaterEntriesByUserId(user.id)
        fitDao.deleteWeightGoalsByUserId(user.id)
        fitDao.deleteUser(user)
    }
    suspend fun updateUser(user: User) = fitDao.updateUser(user)
    suspend fun updateLastWeight(userId: Int, weight: Double) = fitDao.updateLastWeight(userId, weight)

    // ─── Weight Metrics / Chỉ số cân ───
    val allWeightMetrics: Flow<List<WeightMetric>> = fitDao.getAllWeightMetrics()
    fun getWeightMetricsByUserId(userId: Int): Flow<List<WeightMetric>> = fitDao.getWeightMetricsByUserId(userId)
    suspend fun insertWeight(metric: WeightMetric) = fitDao.insertWeightMetric(metric)
    suspend fun updateWeightMetric(metric: WeightMetric) = fitDao.updateWeightMetric(metric)
    suspend fun deleteWeightMetric(metric: WeightMetric) = fitDao.deleteWeightMetric(metric)
    suspend fun getLastWeight(userId: Int): Double? = fitDao.getLastWeight(userId)

    // ─── Media Posts / Nhật ký ảnh ───
    val allPosts: Flow<List<MediaPost>> = fitDao.getAllPosts()
    fun getPostsByUserId(userId: Int): Flow<List<MediaPost>> = fitDao.getPostsByUserId(userId)
    suspend fun insertPost(post: MediaPost) = fitDao.insertMediaPost(post)
    suspend fun updatePostCaption(postId: Int, newCaption: String) = fitDao.updateMediaPostCaption(postId, newCaption)

    // ─── Chat Sessions / Lịch sử AI ───
    val allChatSessions: Flow<List<ChatSession>> = fitDao.getAllChatSessions()
    fun getChatSessionsByUserId(userId: Int): Flow<List<ChatSession>> = fitDao.getChatSessionsByUserId(userId)
    suspend fun insertChatSession(session: ChatSession) = fitDao.insertChatSession(session)
    suspend fun deleteChatSession(session: ChatSession) = fitDao.deleteChatSession(session)
    suspend fun deleteAllChatSessions() = fitDao.deleteAllChatSessions()

    // ─── Workout Sessions / Lịch sử tập luyện ───
    val allWorkoutSessions: Flow<List<WorkoutSession>> = fitDao.getAllWorkoutSessions()
    fun getWorkoutSessionsByUserId(userId: Int): Flow<List<WorkoutSession>> = fitDao.getWorkoutSessionsByUserId(userId)
    suspend fun insertWorkoutSession(session: WorkoutSession) = fitDao.insertWorkoutSession(session)
    suspend fun deleteWorkoutSession(session: WorkoutSession) = fitDao.deleteWorkoutSession(session)

    // ─── XP & Workout Count ───
    suspend fun addWorkoutXp(userId: Int, xp: Int) = fitDao.addWorkoutXp(userId, xp)

    // ─── Workout Reminder ───
    suspend fun getWorkoutCountSince(userId: Int, startOfDay: Long): Int = fitDao.getWorkoutCountSince(userId, startOfDay)

    // ─── Water Entries / Nước uống ───
    suspend fun insertWaterEntry(entry: WaterEntry) = fitDao.insertWaterEntry(entry)
    fun getWaterEntriesForDay(userId: Int, startOfDay: Long, endOfDay: Long): Flow<List<WaterEntry>> =
        fitDao.getWaterEntriesForDay(userId, startOfDay, endOfDay)
    suspend fun getTotalWaterForDay(userId: Int, startOfDay: Long, endOfDay: Long): Int =
        fitDao.getTotalWaterForDay(userId, startOfDay, endOfDay)
    fun getAllWaterEntries(userId: Int): Flow<List<WaterEntry>> = fitDao.getAllWaterEntries(userId)
    suspend fun deleteWaterEntry(entry: WaterEntry) = fitDao.deleteWaterEntry(entry)

    // ─── Weight Goals / Mục tiêu cân nặng ───
    suspend fun insertWeightGoal(goal: WeightGoal) = fitDao.insertWeightGoal(goal)
    fun getWeightGoalsByUserId(userId: Int): Flow<List<WeightGoal>> = fitDao.getWeightGoalsByUserId(userId)
    fun getActiveWeightGoal(userId: Int): Flow<WeightGoal?> = fitDao.getActiveWeightGoal(userId)
    suspend fun deactivateAllGoals(userId: Int) = fitDao.deactivateAllGoals(userId)
    suspend fun deleteWeightGoal(goal: WeightGoal) = fitDao.deleteWeightGoal(goal)

    // ─── Personal Goals / Mục tiêu cá nhân ───
    suspend fun updateDailyStepGoal(userId: Int, steps: Int) = fitDao.updateDailyStepGoal(userId, steps)
    suspend fun updateDailyWaterGoal(userId: Int, waterMl: Int) = fitDao.updateDailyWaterGoal(userId, waterMl)
}
