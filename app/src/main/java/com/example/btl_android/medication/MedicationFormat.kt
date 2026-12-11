package com.example.btl_android.medication

import java.text.NumberFormat
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)
private val dateFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.ROOT)
private val vietnamese = Locale.forLanguageTag("vi-VN")

internal fun formatMedicationTime(minuteOfDay: Int): String =
    LocalTime.of(minuteOfDay / 60, minuteOfDay % 60).format(timeFormatter)

internal fun formatMedicationDate(date: LocalDate): String = date.format(dateFormatter)

internal fun formatPills(pills: Double): String =
    NumberFormat.getNumberInstance(vietnamese).format(pills)
