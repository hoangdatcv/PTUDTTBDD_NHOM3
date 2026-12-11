package com.example.btl_android.appointment

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

class AppointmentCalendarViewModel(
    repository: AppointmentRepository,
    private val savedState: SavedStateHandle,
) : ViewModel() {
    private val today = LocalDate.now()
    private val selectedDay = savedState.getStateFlow(SELECTED_DAY, today.toEpochDay())
    private val now = MutableStateFlow(System.currentTimeMillis())

    val calendar = combine(selectedDay, repository.appointments, now) { day, appointments, moment ->
        val selected = LocalDate.ofEpochDay(day)
        val month = YearMonth.from(selected)
        val zone = ZoneId.systemDefault()
        val appointmentsByDay = appointments.groupBy {
            Instant.ofEpochMilli(it.startsAt).atZone(zone).toLocalDate()
        }
        CalendarState(
            selected,
            month.atDay(1).dayOfWeek.value - 1,
            appointmentsByDay.keys,
            appointmentsByDay[selected].orEmpty(),
            appointments.filter { it.startsAt > moment },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CalendarState(today))

    fun selectDay(date: LocalDate) {
        savedState[SELECTED_DAY] = date.toEpochDay()
    }

    fun moveMonth(delta: Long) {
        selectDay(LocalDate.ofEpochDay(selectedDay.value).plusMonths(delta))
    }

    fun updateClock() {
        now.value = System.currentTimeMillis()
    }

    private companion object {
        const val SELECTED_DAY = "appointmentSelectedDay"
    }
}

data class CalendarState(
    val selectedDay: LocalDate,
    val firstWeekday: Int = YearMonth.from(selectedDay).atDay(1).dayOfWeek.value - 1,
    val daysWithAppointments: Set<LocalDate> = emptySet(),
    val selectedAppointments: List<AppointmentEntity> = emptyList(),
    val upcoming: List<AppointmentEntity> = emptyList(),
)
