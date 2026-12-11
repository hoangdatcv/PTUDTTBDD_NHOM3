package com.example.btl_android.metrics

class HealthMetricsRepository(private val dao: HealthMetricDao) {
    val latest = dao.observeLatest()
    val readings = dao.observeHistory()

    suspend fun save(metric: HealthMetricEntity) = dao.insert(metric)
}
