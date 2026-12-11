package com.example.btl_android.appointment

import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.btl_android.MainActivity
import com.example.btl_android.R
import com.example.btl_android.data.AppDatabase
import com.example.btl_android.navigation.Destination
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class AppointmentCalendarFragment : Fragment(R.layout.fragment_appointment_calendar) {
    private val model: AppointmentCalendarViewModel by viewModels {
        viewModelFactory {
            initializer {
                val repository = AppointmentRepository(AppDatabase.getInstance(requireContext()).appointmentDao())
                AppointmentCalendarViewModel(repository, createSavedStateHandle())
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        parentFragmentManager.setFragmentResultListener(APPOINTMENT_SAVED_RESULT, viewLifecycleOwner) { _, result ->
            model.selectDay(LocalDate.ofEpochDay(result.getLong(APPOINTMENT_SAVED_DAY)))
        }
        view.findViewById<View>(R.id.appointment_previous_month).setOnClickListener {
            model.moveMonth(-1)
        }
        view.findViewById<View>(R.id.appointment_next_month).setOnClickListener {
            model.moveMonth(1)
        }
        view.findViewById<View>(R.id.appointment_new_button).setOnClickListener {
            (requireActivity() as MainActivity).navigator.open(Destination.NEW_APPOINTMENT)
        }
        val weekdays = view.findViewById<LinearLayout>(R.id.appointment_weekdays)
        listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN").forEach { weekday ->
            weekdays.addView(TextView(requireContext()).apply {
                text = weekday
                textSize = 12f
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(color(R.color.health_blue))
                gravity = Gravity.CENTER
            }, LinearLayout.LayoutParams(0, 28.dp, 1f))
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                model.calendar.collect { render(view, it) }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        model.updateClock()
    }

    private fun render(view: View, state: CalendarState) {
        val month = YearMonth.from(state.selectedDay)
        view.findViewById<TextView>(R.id.appointment_month_title).text =
            "Tháng ${month.monthValue}, ${month.year}"
        view.findViewById<TextView>(R.id.appointment_day_heading).text =
            "Lịch khám ngày ${state.selectedDay.format(dateFormat)}"
        renderDays(view.findViewById(R.id.appointment_days), month, state)

        renderAppointments(
            view.findViewById(R.id.appointment_day_list),
            view.findViewById(R.id.appointment_day_empty),
            state.selectedAppointments,
        )
        renderAppointments(
            view.findViewById(R.id.appointment_upcoming_list),
            view.findViewById(R.id.appointment_upcoming_empty),
            state.upcoming,
        )
    }

    private fun renderDays(grid: GridLayout, month: YearMonth, state: CalendarState) {
        grid.removeAllViews()
        val rows = (state.firstWeekday + month.lengthOfMonth() + 6) / 7
        grid.rowCount = rows
        val today = LocalDate.now()
        repeat(rows * 7) { index ->
            val day = index - state.firstWeekday + 1
            val cell = FrameLayout(requireContext())
            val params = GridLayout.LayoutParams(
                GridLayout.spec(index / 7),
                GridLayout.spec(index % 7, 1f),
            ).apply {
                width = 0
                height = 44.dp
            }
            grid.addView(cell, params)
            if (day in 1..month.lengthOfMonth()) {
                val date = month.atDay(day)
                val selected = date == state.selectedDay
                val hasAppointment = date in state.daysWithAppointments
                cell.isFocusable = true
                cell.isSelected = selected
                cell.contentDescription = buildString {
                    append("Ngày ")
                    append(date.format(dateFormat))
                    if (hasAppointment) append(", có lịch khám")
                }
                cell.foreground = RippleDrawable(
                    ColorStateList.valueOf(color(R.color.health_blue_tint)),
                    null,
                    circle(color(android.R.color.white)),
                )
                cell.setOnClickListener { model.selectDay(date) }
                val label = TextView(requireContext()).apply {
                    text = day.toString()
                    textSize = 14f
                    gravity = Gravity.CENTER
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                    setTextColor(color(when {
                        selected -> R.color.health_white
                        date == today -> R.color.health_blue
                        else -> R.color.health_ink
                    }))
                    if (selected) background = circle(color(R.color.health_blue))
                    if (selected || date == today) setTypeface(typeface, Typeface.BOLD)
                }
                cell.addView(label, FrameLayout.LayoutParams(34.dp, 34.dp, Gravity.CENTER))
                if (hasAppointment) {
                    cell.addView(View(requireContext()).apply {
                        background = circle(color(if (selected) R.color.health_white else R.color.health_blue))
                        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                    }, FrameLayout.LayoutParams(4.dp, 4.dp, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply {
                        bottomMargin = if (selected) 9.dp else 4.dp
                    })
                }
            }
        }
    }

    private fun renderAppointments(holder: ViewGroup, empty: View, items: List<AppointmentEntity>) {
        empty.isVisible = items.isEmpty()
        holder.removeAllViews()
        items.forEach { item ->
            val row = layoutInflater.inflate(R.layout.item_appointment, holder, false)
            row.findViewById<TextView>(R.id.appointment_item_title).text = "Khám ${item.specialty}"
            row.findViewById<TextView>(R.id.appointment_item_date).text = displayTime(item.startsAt)
            row.setOnClickListener { showDetails(item) }
            holder.addView(row)
        }
    }

    private fun showDetails(appointment: AppointmentEntity) {
        val details = buildString {
            appendLine("Thời gian: ${displayTime(appointment.startsAt)}")
            appendLine("Bác sĩ: ${appointment.doctor}")
            appendLine("Cơ sở khám: ${appointment.clinic}")
            appendLine("Lý do: ${appointment.reason}")
            if (appointment.notes.isNotBlank()) appendLine("Ghi chú: ${appointment.notes}")
            append("Nhắc lịch: ")
            append(if (appointment.reminderEnabled) "trước 30 phút" else "đã tắt")
        }
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Khám ${appointment.specialty}")
            .setMessage(details)
            .setPositiveButton("Đóng", null)
            .show()
    }

    private fun displayTime(timestamp: Long) =
        Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).format(dateTimeFormat)

    private fun circle(fill: Int) = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(fill)
    }

    private fun color(id: Int) = ContextCompat.getColor(requireContext(), id)

    private val Int.dp get() = (this * resources.displayMetrics.density).roundToInt()

    private companion object {
        val dateFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.ROOT)
        val dateTimeFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy • HH:mm", Locale.ROOT)
    }
}

internal const val APPOINTMENT_SAVED_RESULT = "appointment_saved"
internal const val APPOINTMENT_SAVED_DAY = "appointment_saved_day"
