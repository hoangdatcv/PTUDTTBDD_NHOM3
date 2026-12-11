package com.example.btl_android.metrics

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.btl_android.R
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import java.text.NumberFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.launch

class HealthMetricsChartFragment : Fragment(R.layout.fragment_health_metrics_chart) {
    private val model: HealthMetricsChartViewModel by viewModels()
    private val locale = Locale.forLanguageTag("vi-VN")
    private val timeFormat = DateTimeFormatter.ofPattern("dd/MM/yyyy · HH:mm:ss", locale)
    private val number = NumberFormat.getNumberInstance(locale).apply { maximumFractionDigits = 4 }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val filters = view.findViewById<ChipGroup>(R.id.chart_filters)
        val chips = MetricSeries.entries.associateWith { metric ->
            (layoutInflater.inflate(R.layout.item_metric_filter, filters, false) as Chip).apply {
                id = View.generateViewId()
                setText(metric.label)
                setOnClickListener { model.selectMetric(metric) }
                filters.addView(this)
            }
        }
        val graph = view.findViewById<HealthMetricChartView>(R.id.metric_chart)
        graph.onPointSelected = model::selectPoint
        val empty = view.findViewById<View>(R.id.metric_chart_empty)
        val card = view.findViewById<View>(R.id.metric_chart_card)
        val legend = view.findViewById<View>(R.id.chart_pressure_legend)
        val unit = view.findViewById<TextView>(R.id.chart_unit)
        val timestamp = view.findViewById<TextView>(R.id.chart_time)
        val value = view.findViewById<TextView>(R.id.chart_value)
        val notes = view.findViewById<TextView>(R.id.chart_notes)
        val previous = view.findViewById<View>(R.id.chart_previous_point)
        val next = view.findViewById<View>(R.id.chart_next_point)

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                model.chart.collect { state ->
                    filters.check(chips.getValue(state.metric).id)
                    val point = state.points.getOrNull(state.index)
                    empty.isVisible = point == null
                    card.isVisible = point != null
                    graph.render(state.points, state.index)
                    if (point == null) return@collect

                    legend.isVisible = state.metric == MetricSeries.BLOOD_PRESSURE
                    unit.setText(state.metric.unit)
                    timestamp.text = Instant.ofEpochMilli(point.measuredAt)
                        .atZone(ZoneId.systemDefault()).format(timeFormat)
                    val amount = listOfNotNull(point.primary, point.secondary).joinToString("/") { number.format(it) }
                    value.text = getString(R.string.chart_value, amount, getString(state.metric.unit))
                    notes.isVisible = point.notes.isNotBlank()
                    notes.text = point.notes
                    val earlier = state.points.getOrNull(state.index - 1)
                    val later = state.points.getOrNull(state.index + 1)
                    previous.isEnabled = earlier != null
                    next.isEnabled = later != null
                    previous.setOnClickListener { earlier?.let { model.selectPoint(it.id) } }
                    next.setOnClickListener { later?.let { model.selectPoint(it.id) } }
                }
            }
        }
    }
}
