package com.example.btl_android.appointment

class AppointmentRepository(private val dao: AppointmentDao) {
    val appointments = dao.observeAll()

    suspend fun add(appointment: AppointmentEntity) = dao.insert(appointment)

    suspend fun upcomingReminders(afterMillis: Long) = dao.upcomingReminders(afterMillis)
}
