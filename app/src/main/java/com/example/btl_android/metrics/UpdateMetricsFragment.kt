package com.example.btl_android.metrics

import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.btl_android.MainActivity
import com.example.btl_android.R
import com.example.btl_android.navigation.Destination
import kotlinx.coroutines.launch

class UpdateMetricsFragment : Fragment(R.layout.fragment_update_metrics) {
    private val model: HealthMetricsViewModel by viewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        view.findViewById<View>(R.id.update_open_chart).setOnClickListener {
            (requireActivity() as MainActivity).navigator.open(Destination.METRICS_CHART)
        }
        val heartRate = view.findViewById<EditText>(R.id.metric_heart_input)
        val pressure = view.findViewById<EditText>(R.id.metric_pressure_input)
        val glucose = view.findViewById<EditText>(R.id.metric_glucose_input)
        val weight = view.findViewById<EditText>(R.id.metric_weight_input)
        val sleep = view.findViewById<EditText>(R.id.metric_sleep_input)
        val notes = view.findViewById<EditText>(R.id.metric_notes_input)
        val save = view.findViewById<View>(R.id.save_metrics)
        val cancel = view.findViewById<View>(R.id.cancel_metrics)
        val message = view.findViewById<TextView>(R.id.metrics_error)
        val fields = mapOf(
            MetricField.HEART_RATE to heartRate,
            MetricField.BLOOD_PRESSURE to pressure,
            MetricField.GLUCOSE to glucose,
            MetricField.WEIGHT to weight,
            MetricField.SLEEP to sleep
        )

        save.setOnClickListener {
            model.save(
                HealthMetricsDraft(
                    heartRate.text.toString(),
                    pressure.text.toString(),
                    glucose.text.toString(),
                    weight.text.toString(),
                    sleep.text.toString(),
                    notes.text.toString()
                )
            )
        }
        cancel.setOnClickListener { (requireActivity() as MainActivity).navigator.back() }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                model.saveState.collect { state ->
                    if (state.saved) {
                        (requireActivity() as MainActivity).navigator.back()
                        return@collect
                    }
                    save.isEnabled = !state.saving
                    cancel.isEnabled = !state.saving
                    fields.forEach { (field, input) -> input.error = state.errors[field] }
                    message.text = state.message
                    message.isVisible = state.message != null
                    state.errors.keys.firstOrNull()?.let { fields[it]?.requestFocus() }
                }
            }
        }
    }
}
