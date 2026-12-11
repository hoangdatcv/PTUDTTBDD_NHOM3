package com.example.btl_android.reminders

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action == ReminderNotifications.ACTION_DISMISS) {
            intent.data?.takeIf { it.host == "dismiss" }?.lastPathSegment?.let {
                ReminderNotifications(context).dismiss(it)
            }
            return
        }
        if (action !in handledActions) return
        val pending = goAsync()
        val app = context.applicationContext

        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (action == ReminderScheduler.ACTION_REMIND) {
                    ReminderScheduler.deliver(app, intent)
                } else {
                    ReminderScheduler.refresh(app)
                }
            } catch (error: Exception) {
                Log.e("HealthReminders", "Không thể cập nhật nhắc lịch", error)
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        val handledActions = setOf(
            ReminderScheduler.ACTION_REMIND,
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED
        )
    }
}
