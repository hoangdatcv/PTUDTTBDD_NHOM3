package com.example.btl_android.home

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.btl_android.MainActivity
import com.example.btl_android.R
import com.example.btl_android.metrics.HealthMetricsViewModel
import com.example.btl_android.navigation.Destination
import java.text.DateFormat
import java.text.NumberFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

class HomeFragment : Fragment(R.layout.fragment_home) {
    private val model: HealthMetricsViewModel by viewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        mapOf(
            R.id.home_medication to Destination.MEDICATION,
            R.id.home_appointment to Destination.APPOINTMENT,
            R.id.home_history to Destination.HISTORY,
            R.id.home_chat to Destination.CHAT,
            R.id.home_update_metrics to Destination.UPDATE_METRICS,
            R.id.home_metrics_chart to Destination.METRICS_CHART
        ).forEach { (id, destination) ->
            view.findViewById<View>(id).setOnClickListener {
                (requireActivity() as MainActivity).navigator.open(destination)
            }
        }

        val heartRate = view.findViewById<TextView>(R.id.home_heart_rate)
        val bloodPressure = view.findViewById<TextView>(R.id.home_pressure)
        val weight = view.findViewById<TextView>(R.id.home_weight)
        val measuredAt = view.findViewById<TextView>(R.id.home_measured_at)
        val locale = Locale.forLanguageTag("vi-VN")
        val formatter = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT, locale)
        val number = NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = 2 }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                model.latest.collect { metrics ->
                    heartRate.text = metrics.heartRate?.toString() ?: "—"
                    bloodPressure.text = metrics.systolic?.let { "$it/${metrics.diastolic}" } ?: "—"
                    weight.text = metrics.weight?.let { number.format(it) } ?: "—"
                    measuredAt.text = metrics.measuredAt?.let {
                        getString(R.string.home_last_measurement, formatter.format(Date(it)))
                    } ?: getString(R.string.home_no_measurements)
                }
            }
        }
    }
}
