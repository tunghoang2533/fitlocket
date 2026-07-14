package com.example.fitlocket.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * BroadcastReceiver nhận sự kiện từ AlarmManager và hiển thị notification,
 * đồng thời xử lý action dismiss.
 */
class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_SHOW_REMINDER -> {
                // Giờ tập — hiển thị notification
                NotificationHelper.showWorkoutReminder(context)
            }
            ACTION_DISMISS_REMINDER -> {
                // Người dùng bấm "Đóng" — chỉ cần không làm gì thêm
                // Notification tự động bị dismiss do setAutoCancel(true)
            }
            ACTION_RESCHEDULE -> {
                // App khởi động lại — lên lịch lại
                val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val enabled = prefs.getBoolean(PREF_ENABLED, false)
                if (enabled) {
                    val hour = prefs.getInt(PREF_HOUR, 19)
                    val minute = prefs.getInt(PREF_MINUTE, 0)
                    ReminderScheduler.scheduleDailyReminder(context, hour, minute)
                }
            }
        }
    }

    companion object {
        const val ACTION_SHOW_REMINDER = "com.example.fitlocket.SHOW_WORKOUT_REMINDER"
        const val ACTION_DISMISS_REMINDER = "com.example.fitlocket.DISMISS_REMINDER"
        const val ACTION_RESCHEDULE = "com.example.fitlocket.RESCHEDULE_REMINDER"

        const val PREFS_NAME = "workout_reminder_prefs"
        const val PREF_ENABLED = "reminder_enabled"
        const val PREF_HOUR = "reminder_hour"
        const val PREF_MINUTE = "reminder_minute"
    }
}
