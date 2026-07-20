package com.example.fitlocket.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.util.Calendar

/**
 * Scheduler dùng AlarmManager để lên lịch nhắc nhở tập luyện hằng ngày.
 */
object ReminderScheduler {

    private val pendingIntentFlags =
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

    /**
     * Lên lịch nhắc nhở hằng ngày vào [hour]:[minute].
     * Sử dụng [setInexactRepeating] để Android tối ưu pin.
     */
    fun scheduleDailyReminder(context: Context, hour: Int, minute: Int) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_SHOW_REMINDER
        }
        val pendingIntent = PendingIntent.getBroadcast(context, 0, intent, pendingIntentFlags)

        // Tính thời điểm đầu tiên kể từ bây giờ
        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (before(Calendar.getInstance())) {
                // Nếu giờ đã qua hôm nay, hẹn sang ngày mai
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }

        val intervalMillis = AlarmManager.INTERVAL_DAY

        // Android 12+ cần SCHEDULE_EXACT_ALARM cho setExact, dùng inexact để đơn giản
        alarmManager.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            calendar.timeInMillis,
            intervalMillis,
            pendingIntent
        )

        // Lưu trạng thái đã bật
        val prefs = context.getSharedPreferences(ReminderReceiver.PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putBoolean(ReminderReceiver.PREF_ENABLED, true)
            .putInt(ReminderReceiver.PREF_HOUR, hour)
            .putInt(ReminderReceiver.PREF_MINUTE, minute)
            .apply()
    }

    /** Huỷ lịch nhắc nhở. */
    fun cancelDailyReminder(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_SHOW_REMINDER
        }
        val pendingIntent = PendingIntent.getBroadcast(context, 0, intent, pendingIntentFlags)
        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()

        // KHÔNG xoá channel — giữ nguyên để các notification khác (như goal achievement) vẫn hoạt động

        // Lưu trạng thái đã tắt
        val prefs = context.getSharedPreferences(ReminderReceiver.PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putBoolean(ReminderReceiver.PREF_ENABLED, false)
            .apply()
    }

    /** Kiểm tra reminder đang bật hay không từ SharedPreferences. */
    fun isReminderEnabled(context: Context): Boolean {
        val prefs = context.getSharedPreferences(ReminderReceiver.PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(ReminderReceiver.PREF_ENABLED, false)
    }

    /** Lấy giờ nhắc từ SharedPreferences. */
    fun getReminderTime(context: Context): Pair<Int, Int> {
        val prefs = context.getSharedPreferences(ReminderReceiver.PREFS_NAME, Context.MODE_PRIVATE)
        val hour = prefs.getInt(ReminderReceiver.PREF_HOUR, 19)
        val minute = prefs.getInt(ReminderReceiver.PREF_MINUTE, 0)
        return Pair(hour, minute)
    }
}
