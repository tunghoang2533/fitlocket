package com.example.fitlocket.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build

/**
 * BroadcastReceiver nhận sự kiện từ AlarmManager khi sắp kết thúc
 * khung nhịn ăn hoặc đã hoàn thành nhịn ăn.
 */
class FastingReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ACTION_FASTING_REMINDER -> {
                val remainingMinutes = intent.getLongExtra(EXTRA_REMAINING_MINUTES, 30)
                val modeLabel = intent.getStringExtra(EXTRA_MODE_LABEL) ?: "16:8"
                NotificationHelper.showFastingReminder(context, remainingMinutes, modeLabel)
            }
            ACTION_FASTING_COMPLETE -> {
                val hoursFasted = intent.getLongExtra(EXTRA_HOURS_FASTED, 0)
                val modeLabel = intent.getStringExtra(EXTRA_MODE_LABEL) ?: "16:8"
                NotificationHelper.showFastingComplete(context, hoursFasted, modeLabel)
            }
        }
    }

    companion object {
        const val ACTION_FASTING_REMINDER = "com.example.fitlocket.FASTING_REMINDER"
        const val ACTION_FASTING_COMPLETE = "com.example.fitlocket.FASTING_COMPLETE"

        const val EXTRA_REMAINING_MINUTES = "remaining_minutes"
        const val EXTRA_MODE_LABEL = "mode_label"
        const val EXTRA_HOURS_FASTED = "hours_fasted"

        private val pendingIntentFlags =
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE

        /**
         * Lên lịch notification nhắc nhở khi sắp kết thúc nhịn ăn.
         * Gửi thông báo tại thời điểm [reminderTimeMillis].
         */
        fun scheduleFastingReminder(
            context: Context,
            reminderTimeMillis: Long,
            remainingMinutes: Long,
            modeLabel: String
        ) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val intent = Intent(context, FastingReceiver::class.java).apply {
                action = ACTION_FASTING_REMINDER
                putExtra(EXTRA_REMAINING_MINUTES, remainingMinutes)
                putExtra(EXTRA_MODE_LABEL, modeLabel)
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context, 100, intent, pendingIntentFlags
            )

            // Sử dụng exact alarm fallback dựa trên API level + permission
            val scheduleReminder = { manager: AlarmManager, pi: PendingIntent ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !manager.canScheduleExactAlarms()) {
                    manager.setWindow(AlarmManager.RTC_WAKEUP, reminderTimeMillis, 60000, pi)
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, reminderTimeMillis, pi)
                } else {
                    manager.setExact(AlarmManager.RTC_WAKEUP, reminderTimeMillis, pi)
                }
            }
            scheduleReminder(alarmManager, pendingIntent)
        }

        /**
         * Lên lịch notification chúc mừng hoàn thành nhịn ăn.
         * Gửi thông báo tại thời điểm [completeTimeMillis].
         */
        fun scheduleFastingComplete(
            context: Context,
            completeTimeMillis: Long,
            hoursFasted: Long,
            modeLabel: String
        ) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val intent = Intent(context, FastingReceiver::class.java).apply {
                action = ACTION_FASTING_COMPLETE
                putExtra(EXTRA_HOURS_FASTED, hoursFasted)
                putExtra(EXTRA_MODE_LABEL, modeLabel)
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context, 101, intent, pendingIntentFlags
            )

            val scheduleComplete = { manager: AlarmManager, pi: PendingIntent ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !manager.canScheduleExactAlarms()) {
                    manager.setWindow(AlarmManager.RTC_WAKEUP, completeTimeMillis, 60000, pi)
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, completeTimeMillis, pi)
                } else {
                    manager.setExact(AlarmManager.RTC_WAKEUP, completeTimeMillis, pi)
                }
            }
            scheduleComplete(alarmManager, pendingIntent)
        }

        /** Huỷ toàn bộ alarm nhịn ăn đã lên lịch. */
        fun cancelFastingAlarms(context: Context) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

            val reminderIntent = Intent(context, FastingReceiver::class.java).apply {
                action = ACTION_FASTING_REMINDER
            }
            val reminderPending = PendingIntent.getBroadcast(
                context, 100, reminderIntent, pendingIntentFlags
            )
            alarmManager.cancel(reminderPending)
            reminderPending.cancel()

            val completeIntent = Intent(context, FastingReceiver::class.java).apply {
                action = ACTION_FASTING_COMPLETE
            }
            val completePending = PendingIntent.getBroadcast(
                context, 101, completeIntent, pendingIntentFlags
            )
            alarmManager.cancel(completePending)
            completePending.cancel()
        }
    }
}
