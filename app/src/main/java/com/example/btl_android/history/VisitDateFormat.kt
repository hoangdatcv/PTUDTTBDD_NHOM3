package com.example.btl_android.history

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dateFormat = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.ROOT)
private val dateTimeFormat = DateTimeFormatter.ofPattern("dd/MM/yyyy · HH:mm", Locale.ROOT)

internal fun MedicalHistoryEntity.displayDate(): String =
    startsAt?.let(::formatVisitTime) ?: LocalDate.ofEpochDay(visitedOn).format(dateFormat)

internal fun formatVisitTime(millis: Long): String =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).format(dateTimeFormat)
