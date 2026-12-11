package com.example.btl_android.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.btl_android.appointment.AppointmentDao
import com.example.btl_android.appointment.AppointmentEntity
import com.example.btl_android.history.MedicalHistoryDao
import com.example.btl_android.history.MedicalHistoryEntity
import com.example.btl_android.medication.MedicationDao
import com.example.btl_android.medication.MedicationEntity
import com.example.btl_android.medication.MedicationIntakeEntity
import com.example.btl_android.medication.MedicationTimeEntity
import com.example.btl_android.metrics.HealthMetricDao
import com.example.btl_android.metrics.HealthMetricEntity
import com.example.btl_android.profile.ProfileDao
import com.example.btl_android.profile.ProfileEntity

@Database(
    entities = [
        HealthMetricEntity::class,
        MedicationEntity::class,
        MedicationTimeEntity::class,
        MedicationIntakeEntity::class,
        AppointmentEntity::class,
        MedicalHistoryEntity::class,
        ProfileEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun healthMetricDao(): HealthMetricDao
    abstract fun medicationDao(): MedicationDao
    abstract fun appointmentDao(): AppointmentDao
    abstract fun medicalHistoryDao(): MedicalHistoryDao
    abstract fun profileDao(): ProfileDao

    companion object {
        @Volatile
        private var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext, AppDatabase::class.java, "personal_health.db"
            ).addMigrations(MIGRATION_1_2).build().also { instance = it }
        }
    }
}
