package com.example.fitlocket.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * BroadcastReceiver nhận sự kiện BOOT_COMPLETED để lên lịch lại
 * reminder sau khi thiết bị khởi động lại.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            // Gửi intent đến ReminderReceiver để re-schedule
            val rescheduleIntent = Intent(context, ReminderReceiver::class.java).apply {
                action = ReminderReceiver.ACTION_RESCHEDULE
            }
            context.sendBroadcast(rescheduleIntent)
        }
    }
}
