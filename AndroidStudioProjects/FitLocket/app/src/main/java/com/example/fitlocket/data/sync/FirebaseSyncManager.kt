package com.example.fitlocket.data.sync

import android.content.Context
import com.example.fitlocket.data.repository.FitRepository
import com.example.fitlocket.data.repository.FirestoreRepository
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuth.AuthStateListener
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

/**
 * Quản lý đồng bộ dữ liệu với Firestore.
 *
 * - Khi user đăng nhập: so sánh UID mới với UID cũ (lưu trong SharedPreferences).
 *   - Nếu UID KHÁC → xoá toàn bộ Room data cũ, restore data của UID mới từ Firestore.
 *   - Nếu UID GIỐNG → chỉ merge thêm data còn thiếu từ Firestore (tránh duplicate).
 * - Expose [firestoreRepo] để các ViewModel dùng push data ngay sau khi ghi vào Room.
 */
class FirebaseSyncManager(
    private val repository: FitRepository,
    private val scope: CoroutineScope,
    private val context: Context
) {
    val firestoreRepo = FirestoreRepository()

    private val auth: FirebaseAuth by lazy { FirebaseAuth.getInstance() }
    private val prefs by lazy {
        context.getSharedPreferences("firebase_sync_prefs", Context.MODE_PRIVATE)
    }

    /** UID đã đăng nhập lần trước (lưu trong SharedPreferences). */
    private val PREF_LAST_UID = "last_logged_in_uid"

    private val authStateListener = AuthStateListener { firebaseAuth ->
        val uid = firebaseAuth.currentUser?.uid
        if (uid != null) {
            scope.launch {
                try {
                    val lastUid = prefs.getString(PREF_LAST_UID, null)
                    if (lastUid != null && lastUid != uid) {
                        // UID KHÁC → đổi tài khoản → xoá data cũ trước khi restore
                        android.util.Log.i("FirebaseSync", "Đổi tài khoản ($lastUid → $uid) → xoá Room data cũ...")
                        clearAllLocalData()
                    }
                    // Lưu UID mới
                    prefs.edit().putString(PREF_LAST_UID, uid).apply()
                    restoreFromFirestore()
                } catch (e: Exception) {
                    android.util.Log.e("FirebaseSync", "Lỗi sync: ${e.message}", e)
                }
            }
        } else {
            // Đăng xuất → xoá lastUid để lần sau đăng nhập lại sẽ restore sạch
            prefs.edit().remove(PREF_LAST_UID).apply()
        }
    }

    init {
        try {
            auth.addAuthStateListener(authStateListener)
        } catch (e: Exception) {
            android.util.Log.e("FirebaseSync", "Lỗi addAuthStateListener: ${e.message}", e)
        }
    }

    fun stopSync() {
        try {
            auth.removeAuthStateListener(authStateListener)
        } catch (e: Exception) {
            android.util.Log.e("FirebaseSync", "Lỗi removeAuthStateListener: ${e.message}", e)
        }
    }

    /**
     * Xoá toàn bộ dữ liệu trong Room khi đổi tài khoản Firebase.
     * Ảnh nhật ký (imagePath trong MediaPost) vẫn giữ nguyên trên thiết bị.
     */
    private suspend fun clearAllLocalData() {
        try {
            val users = repository.allUsers.firstOrNull() ?: emptyList()
            users.forEach { user ->
                repository.deleteUser(user) // Xoá user + toàn bộ data liên kết (weight, water, calorie, workout...)
            }
            repository.deleteAllChatSessions()
            repository.deleteAllFastingSessions()
            repository.deleteAllCustomWorkoutDays()
            android.util.Log.i("FirebaseSync", "Đã xoá toàn bộ Room data cũ.")
        } catch (e: Exception) {
            android.util.Log.e("FirebaseSync", "Lỗi xoá Room data: ${e.message}", e)
        }
    }

    /**
     * Kéo toàn bộ dữ liệu từ Firestore về Room.
     * Chỉ insert những bản ghi chưa có local (merge, không duplicate).
     */
    private suspend fun restoreFromFirestore() {
        if (!firestoreRepo.hasCloudData()) {
            android.util.Log.i("FirebaseSync", "Chưa có data Cloud → bỏ qua restore.")
            return
        }

        android.util.Log.i("FirebaseSync", "Bắt đầu restore dữ liệu từ Firestore...")

        // 1. Restore User profile
        val cloudUser = firestoreRepo.pullUser()
        if (cloudUser != null) {
            val localUsers = repository.allUsers.firstOrNull() ?: emptyList()
            if (localUsers.isEmpty()) {
                repository.insertUser(cloudUser)
            } else {
                val updatedUser = cloudUser.copy(id = localUsers.first().id)
                repository.updateUser(updatedUser)
            }
        }

        val localUser = repository.allUsers.firstOrNull()?.firstOrNull() ?: return
        val localUserId = localUser.id

        // 2. Restore WeightMetrics
        val cloudMetrics = firestoreRepo.pullWeightMetrics(localUserId)
        val localMetrics = repository.getWeightMetricsByUserId(localUserId).firstOrNull() ?: emptyList()
        val localTimestamps = localMetrics.map { it.timestamp }.toSet()
        cloudMetrics.filter { it.timestamp !in localTimestamps }.forEach { metric ->
            try { repository.insertWeight(metric) } catch (_: Exception) {}
        }

        // 3. Restore WorkoutSessions
        val cloudWorkouts = firestoreRepo.pullWorkoutSessions(localUserId)
        val localWorkouts = repository.getWorkoutSessionsByUserId(localUserId).firstOrNull() ?: emptyList()
        val localWorkoutTs = localWorkouts.map { it.timestamp }.toSet()
        cloudWorkouts.filter { it.timestamp !in localWorkoutTs }.forEach { session ->
            try { repository.insertWorkoutSession(session) } catch (_: Exception) {}
        }

        // 4. Restore WaterEntries
        val cloudWater = firestoreRepo.pullWaterEntries(localUserId)
        val localWater = repository.getAllWaterEntries(localUserId).firstOrNull() ?: emptyList()
        val localWaterTs = localWater.map { it.timestamp }.toSet()
        cloudWater.filter { it.timestamp !in localWaterTs }.forEach { entry ->
            try { repository.insertWaterEntry(entry) } catch (_: Exception) {}
        }

        // 5. Restore CalorieEntries
        val cloudCalories = firestoreRepo.pullCalorieEntries(localUserId)
        val localCalories = repository.getAllCalorieEntries(localUserId).firstOrNull() ?: emptyList()
        val localCalTs = localCalories.map { it.timestamp }.toSet()
        cloudCalories.filter { it.timestamp !in localCalTs }.forEach { entry ->
            try { repository.insertCalorieEntry(entry) } catch (_: Exception) {}
        }

        // 6. Restore MealPresets
        val cloudPresets = firestoreRepo.pullMealPresets(localUserId)
        val localPresets = repository.getMealPresetsByUserId(localUserId).firstOrNull() ?: emptyList()
        val localPresetNames = localPresets.map { it.name }.toSet()
        cloudPresets.filter { it.name !in localPresetNames }.forEach { preset ->
            try { repository.insertMealPreset(preset) } catch (_: Exception) {}
        }

        // 7. Restore FastingSessions
        val cloudFasting = firestoreRepo.pullFastingSessions()
        val localFasting = repository.getAllFastingSessions().firstOrNull() ?: emptyList()
        val localFastingTs = localFasting.map { it.startTime }.toSet()
        cloudFasting.filter { it.startTime !in localFastingTs }.forEach { session ->
            try { repository.insertFastingSession(session) } catch (_: Exception) {}
        }

        // 8. Restore WeightGoals
        val cloudGoals = firestoreRepo.pullWeightGoals(localUserId)
        val localGoals = repository.getWeightGoalsByUserId(localUserId).firstOrNull() ?: emptyList()
        val localGoalDates = localGoals.map { it.startDate }.toSet()
        cloudGoals.filter { it.startDate !in localGoalDates }.forEach { goal ->
            try { repository.insertWeightGoal(goal) } catch (_: Exception) {}
        }

        // 9. Restore ChatSessions
        val cloudChats = firestoreRepo.pullChatSessions(localUserId)
        val localChats = repository.getChatSessionsByUserId(localUserId).firstOrNull() ?: emptyList()
        val localChatTs = localChats.map { it.createdAt }.toSet()
        cloudChats.filter { it.createdAt !in localChatTs }.forEach { session ->
            try { repository.insertChatSession(session) } catch (_: Exception) {}
        }

        // 10. Restore CustomWorkoutDays
        val cloudDays = firestoreRepo.pullCustomWorkoutDays()
        val localDays = repository.getAllCustomWorkoutDays().firstOrNull() ?: emptyList()
        val localDayIndexes = localDays.map { it.dayIndex }.toSet()
        cloudDays.filter { it.dayIndex !in localDayIndexes }.forEach { day ->
            try { repository.upsertCustomWorkoutDay(day) } catch (_: Exception) {}
        }

        android.util.Log.i("FirebaseSync", "Restore hoàn tất!")
    }
}
