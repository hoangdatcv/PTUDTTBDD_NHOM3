package com.example.btl_android.data

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

internal val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE medications ADD COLUMN endEpochDay INTEGER")
        db.execSQL("ALTER TABLE medications ADD COLUMN sourceVisitId INTEGER")
        db.execSQL("CREATE INDEX index_medications_sourceVisitId ON medications (sourceVisitId)")

        db.execSQL("ALTER TABLE appointments ADD COLUMN sourceVisitId INTEGER")
        db.execSQL("CREATE INDEX index_appointments_sourceVisitId ON appointments (sourceVisitId)")

        db.execSQL("ALTER TABLE medical_history ADD COLUMN appointmentId INTEGER")
        db.execSQL("ALTER TABLE medical_history ADD COLUMN startsAt INTEGER")
        db.execSQL("ALTER TABLE medical_history ADD COLUMN specialty TEXT")
        db.execSQL("ALTER TABLE medical_history ADD COLUMN doctor TEXT")
        db.execSQL("ALTER TABLE medical_history ADD COLUMN reason TEXT")
        db.execSQL("ALTER TABLE medical_history ADD COLUMN notes TEXT")
        db.execSQL("ALTER TABLE medical_history ADD COLUMN reminderEnabled INTEGER")
        db.execSQL("CREATE UNIQUE INDEX index_medical_history_appointmentId ON medical_history (appointmentId)")
    }
}
