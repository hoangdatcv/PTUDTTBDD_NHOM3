package com.example.btl_android.history

import android.content.Context
import android.util.Log
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.btl_android.data.AppDatabase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal class MedicalHistoryLifecycle(context: Context) : DefaultLifecycleObserver {
    private val repository = MedicalHistoryRepository(AppDatabase.getInstance(context).medicalHistoryDao())

    override fun onCreate(owner: LifecycleOwner) {
        owner.lifecycleScope.launch {
            owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    try {
                        repository.archiveAppointmentsAsTheyBecomeDue()
                        break
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Exception) {
                        Log.w("MedicalHistory", "Could not update visit history", error)
                        delay(5_000)
                    }
                }
            }
        }
    }
}
