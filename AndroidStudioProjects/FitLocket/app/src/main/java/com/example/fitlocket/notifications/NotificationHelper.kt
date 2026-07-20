package com.example.fitlocket.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.fitlocket.MainActivity
import com.example.fitlocket.R

/**
 * Helper xử lý notification channel và tạo notification.
 */
object NotificationHelper {

    const val CHANNEL_ID = "workout_reminder"
    private const val CHANNEL_NAME = "Nhắc nhở tập luyện"
    private const val CHANNEL_DESC = "Nhắc nhở tập luyện hằng ngày"

    const val GOAL_CHANNEL_ID = "goal_achievement"
    private const val GOAL_CHANNEL_NAME = "Mục tiêu đạt được"
    private const val GOAL_CHANNEL_DESC = "Thông báo khi bạn đạt mục tiêu hàng ngày"

    const val FASTING_CHANNEL_ID = "fasting_reminder"
    private const val FASTING_CHANNEL_NAME = "Nhịn ăn gián đoạn"
    private const val FASTING_CHANNEL_DESC = "Nhắc nhở khi sắp kết thúc khung nhịn ăn"

    /** Rung ăn mừng: buzz-buzz (nghỉ) buzz-buzz-buzz! 🎉 */
    val GOAL_VIBRATION_PATTERN = longArrayOf(0, 200, 100, 200, 100, 300, 100, 500)

    /** Tạo notification channel (chạy 1 lần khi app khởi động). */
    fun createNotificationChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        // Workout reminder channel
        val workoutChannel = NotificationChannel(
            CHANNEL_ID,
            CHANNEL_NAME,
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = CHANNEL_DESC
            enableVibration(true)
        }
        manager.createNotificationChannel(workoutChannel)

        // Goal achievement channel — với rung đặc biệt (celebratory pattern)
        val goalChannel = NotificationChannel(
            GOAL_CHANNEL_ID,
            GOAL_CHANNEL_NAME,
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = GOAL_CHANNEL_DESC
            enableVibration(true)
            // Rung ăn mừng: buzz-buzz-buzz-buzz! 🎉
            vibrationPattern = GOAL_VIBRATION_PATTERN
            enableLights(true)
            lightColor = android.graphics.Color.GREEN
        }
        manager.createNotificationChannel(goalChannel)

        // Fasting reminder channel
        val fastingChannel = NotificationChannel(
            FASTING_CHANNEL_ID,
            FASTING_CHANNEL_NAME,
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = FASTING_CHANNEL_DESC
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 300, 200, 300)
            enableLights(true)
            lightColor = android.graphics.Color.argb(255, 255, 152, 0) // Orange
        }
        manager.createNotificationChannel(fastingChannel)
    }

    /** Xoá notification channel (khi tắt reminder). */
    fun deleteNotificationChannel(context: Context) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.deleteNotificationChannel(CHANNEL_ID)
    }

    /**
     * Tạo và hiển thị notification nhắc nhở tập luyện.
     * @param notificationId unique id để tránh trùng lặp
     */
    fun showWorkoutReminder(context: Context, notificationId: Int = 1001) {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            putExtra("open_tab", "workout")
        }
        val pendingIntent = PendingIntent.getActivity(
            context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Dismiss action — silent acknowledgement
        val dismissIntent = Intent(context, ReminderReceiver::class.java).apply {
            action = "ACTION_DISMISS_REMINDER"
        }
        val dismissPendingIntent = PendingIntent.getBroadcast(
            context, 1, dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Make sure channel exists (in case app was just updated)
        createNotificationChannel(context)

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("🏋️ Đã đến giờ tập luyện!")
            .setContentText("Dành 15 phút để vận động, giữ gìn sức khỏe bạn nhé! 💪")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("Dành 15 phút để vận động, giữ gìn sức khỏe bạn nhé! 💪\n\nMỗi buổi tập đều giúp bạn tiến gần hơn đến mục tiêu!")
            )
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Đóng", dismissPendingIntent)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .build()

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(notificationId, notification)
    }

    // ─── Goal Achievement Notifications ───

    /** Hiển thị notification khi đạt mục tiêu. */
    fun showGoalAchievedNotification(
        context: Context,
        type: String, // "steps", "water", "weight"
        value: String,
        message: String,
        notificationId: Int = 2001
    ) {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            when (type) {
                "steps" -> putExtra("open_tab", "activity")
                "water" -> putExtra("open_tab", "water")
                "weight" -> putExtra("open_tab", "weight")
            }
        }
        val pendingIntent = PendingIntent.getActivity(
            context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val (title, text) = when (type) {
            "steps" -> Pair(
                "🚶 Đã đạt mục tiêu bước chân!",
                "Bạn đã đi $value bước hôm nay — tuyệt vời! 💪"
            )
            "water" -> Pair(
                "💧 Đã đạt mục tiêu nước uống!",
                "Bạn đã uống $value nước hôm nay — giữ cơ thể đủ nước nhé! 💧"
            )
            "weight" -> Pair(
                "⚖️ Mục tiêu cân nặng đã đạt!",
                message
            )
            else -> Pair("🎉 Mục tiêu đã đạt!", message)
        }

        createNotificationChannel(context)

        val notification = NotificationCompat.Builder(context, GOAL_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .build()

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(notificationId, notification)
    }

    /**
     * Hiển thị notification nhắc nhở sắp kết thúc nhịn ăn.
     */
    fun showFastingReminder(context: Context, remainingMinutes: Long, modeLabel: String) {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingIntent = PendingIntent.getActivity(
            context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        createNotificationChannel(context)

        val title = "🥕 Sắp kết thúc nhịn ăn!"
        val text = "Còn $remainingMinutes phút nữa là kết thúc khung nhịn $modeLabel. " +
                "Chuẩn bị bữa ăn lành mạnh nhé!"

        val notification = NotificationCompat.Builder(context, FASTING_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .build()

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(3001, notification)
    }

    /**
     * Hiển thị notification chúc mừng hoàn thành nhịn ăn.
     */
    fun showFastingComplete(context: Context, hoursFasted: Long, modeLabel: String) {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingIntent = PendingIntent.getActivity(
            context, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        createNotificationChannel(context)

        val title = "🎉 Hoàn thành nhịn ăn $modeLabel!"
        val text = "Bạn đã nhịn ăn $hoursFasted giờ. Hãy ăn uống lành mạnh để nạp năng lượng nhé! 💪"

        val notification = NotificationCompat.Builder(context, FASTING_CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setCategory(NotificationCompat.CATEGORY_EVENT)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .build()

        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(3002, notification)
    }

    /** Kiểm tra đã gửi notif cho mục tiêu hôm nay chưa (dùng SharedPreferences). */
    fun hasNotifiedGoalToday(context: Context, goalKey: String): Boolean {
        val prefs = context.getSharedPreferences("goal_notifications", Context.MODE_PRIVATE)
        val today = java.time.LocalDate.now().toString()
        return prefs.getBoolean("${goalKey}_$today", false)
    }

    /** Đánh dấu đã gửi notif cho mục tiêu hôm nay. */
    fun markGoalNotified(context: Context, goalKey: String) {
        val prefs = context.getSharedPreferences("goal_notifications", Context.MODE_PRIVATE)
        val today = java.time.LocalDate.now().toString()
        prefs.edit().putBoolean("${goalKey}_$today", true).apply()
    }
}
