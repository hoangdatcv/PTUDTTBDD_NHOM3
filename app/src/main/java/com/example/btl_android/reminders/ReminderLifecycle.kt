package com.example.btl_android.reminders

import android.content.Context
import android.util.Log
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

internal class ReminderLifecycle(private val context: Context) : DefaultLifecycleObserver {
    override fun onResume(owner: LifecycleOwner) {
        owner.lifecycleScope.launch {
            try {
                ReminderScheduler.refresh(context)
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (error: Exception) {
                Log.w("HealthReminders", "Unable to refresh reminders", error)
            }
        }
    }
}
