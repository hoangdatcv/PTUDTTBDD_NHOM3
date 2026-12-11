package com.example.btl_android.medication

import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.widget.ImageViewCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.example.btl_android.MainActivity
import com.example.btl_android.R
import com.example.btl_android.navigation.Destination
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import java.time.LocalDate
import kotlinx.coroutines.launch

class MedicationScheduleFragment : Fragment(R.layout.fragment_medication_schedule) {
    private val viewModel: MedicationScheduleViewModel by viewModels()

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        val navigator = (requireActivity() as MainActivity).navigator
        view.findViewById<View>(R.id.open_add_medication).setOnClickListener {
            navigator.open(Destination.ADD_MEDICATION)
        }
        view.findViewById<View>(R.id.open_medication_reminder).setOnClickListener {
            navigator.open(Destination.MEDICATION_REMINDER)
        }
        view.findViewById<View>(R.id.medication_previous_week).setOnClickListener {
            viewModel.moveWeek(-1)
        }
        view.findViewById<View>(R.id.medication_next_week).setOnClickListener {
            viewModel.moveWeek(1)
        }

        findNavController().currentBackStackEntry?.savedStateHandle?.let { handle ->
            handle.getLiveData<Long>(MEDICATION_START_DATE_RESULT).observe(viewLifecycleOwner) { day ->
                viewModel.select(LocalDate.ofEpochDay(day))
                handle.remove<Long>(MEDICATION_START_DATE_RESULT)
            }
        }

        val weekDays = view.findViewById<LinearLayout>(R.id.medication_week_days)
        val selected = view.findViewById<TextView>(R.id.medication_selected_date)
        val doses = view.findViewById<LinearLayout>(R.id.medication_doses)
        var drawnDay: LocalDate? = null

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.schedule.collect { schedule ->
                        if (drawnDay != schedule.date) {
                            renderWeek(weekDays, schedule.date)
                            selected.text = formatMedicationDate(schedule.date)
                            drawnDay = schedule.date
                        }
                        renderDoses(doses, schedule)
                    }
                }
                launch {
                    viewModel.messages.collect { message ->
                        Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    private fun renderWeek(container: LinearLayout, date: LocalDate) {
        val labels = listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN")
        val start = date.minusDays((date.dayOfWeek.value - 1).toLong())
        container.removeAllViews()

        labels.forEachIndexed { index, label ->
            val day = start.plusDays(index.toLong())
            val selected = date == day
            val cell = TextView(requireContext()).apply {
                layoutParams = LinearLayout.LayoutParams(0, dp(48), 1f).apply {
                    marginStart = dp(1)
                    marginEnd = dp(1)
                }
                isSelected = selected
                text = "$label\n${day.dayOfMonth}"
                textSize = 12f
                setTypeface(typeface, if (selected) Typeface.BOLD else Typeface.NORMAL)
                setTextColor(color(if (selected) R.color.health_white else R.color.health_ink))
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    cornerRadius = dp(8).toFloat()
                    setColor(color(if (selected) R.color.health_blue else R.color.health_blue_tint))
                }
                val selectable = android.util.TypedValue()
                context.theme.resolveAttribute(android.R.attr.selectableItemBackground, selectable, true)
                if (selectable.resourceId != 0) foreground = ContextCompat.getDrawable(context, selectable.resourceId)
                contentDescription = formatMedicationDate(day)
                setOnClickListener { viewModel.select(day) }
            }
            container.addView(cell)
        }
    }

    private fun renderDoses(container: LinearLayout, schedule: MedicationDay) {
        container.removeAllViews()
        if (schedule.doses.isEmpty()) {
            container.addView(TextView(requireContext()).apply {
                text = schedule.error ?: if (schedule.loading) "Đang tải lịch…" else "Không có lần uống thuốc nào trong ngày này."
                setTextColor(color(R.color.health_muted))
                textSize = 15f
                gravity = Gravity.CENTER
                setPadding(0, dp(30), 0, dp(30))
            })
            return
        }
        schedule.doses.forEach { dose ->
            container.addView(doseCard(dose))
        }
    }

    private fun doseCard(dose: MedicationDose): View {
        val context = requireContext()
        val row = LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(6), dp(8), dp(6))
        }
        row.addView(ImageView(context).apply {
            setImageResource(R.drawable.ic_health_pill)
            ImageViewCompat.setImageTintList(this, ColorStateList.valueOf(color(R.color.health_blue)))
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }, LinearLayout.LayoutParams(dp(24), dp(24)).apply { marginEnd = dp(10) })

        val medication = dose.medication
        val time = formatMedicationTime(dose.minuteOfDay)
        val labels = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(TextView(context).apply {
                text = "${medication.name} · ${medication.dosage}"
                textSize = 15f
                setTextColor(color(R.color.health_ink))
                setTypeface(typeface, Typeface.BOLD)
            })
            addView(TextView(context).apply {
                text = "$time · ${formatPills(medication.pillsPerDose)} viên"
                textSize = 13f
                setTextColor(color(R.color.health_muted))
            })
            medication.endEpochDay?.let { end ->
                addView(TextView(context).apply {
                    text = getString(R.string.medication_end_label, formatMedicationDate(LocalDate.ofEpochDay(end)))
                    textSize = 13f
                    setTextColor(color(R.color.health_muted))
                })
            }
            if (medication.note.isNotBlank()) {
                addView(TextView(context).apply {
                    text = medication.note
                    textSize = 13f
                    setTextColor(color(R.color.health_muted))
                })
            }
        }
        row.addView(labels, LinearLayout.LayoutParams(0, -2, 1f))

        val takenBackground = 0xFFE4F4E9.toInt()
        val takenText = 0xFF235D3A.toInt()
        val status = MaterialButton(context).apply {
            text = if (dose.taken) "✓ Đã uống" else "Chưa uống"
            textSize = 12f
            isAllCaps = false
            minWidth = 0
            minimumWidth = 0
            cornerRadius = dp(14)
            setPadding(dp(10), 0, dp(10), 0)
            backgroundTintList = ColorStateList.valueOf(if (dose.taken) takenBackground else color(R.color.health_blue_tint))
            setTextColor(if (dose.taken) takenText else color(R.color.health_blue))
            contentDescription = "${medication.name}, $time, $text"
            setOnClickListener { viewModel.setTaken(dose, !dose.taken) }
        }
        row.addView(status, LinearLayout.LayoutParams(-2, dp(48)).apply { marginStart = dp(4) })

        return MaterialCardView(context).apply {
            layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) }
            radius = dp(12).toFloat()
            cardElevation = 0f
            strokeWidth = dp(1)
            strokeColor = color(R.color.health_border)
            setCardBackgroundColor(color(R.color.health_white))
            addView(row)
        }
    }

    private fun color(id: Int) = ContextCompat.getColor(requireContext(), id)

    private fun dp(value: Int) = (value * resources.displayMetrics.density + 0.5f).toInt()
}
