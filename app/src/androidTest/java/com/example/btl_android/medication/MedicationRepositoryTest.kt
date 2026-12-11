package com.example.btl_android.medication

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.btl_android.data.AppDatabase
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MedicationRepositoryTest {
    @Test
    fun intakeStatusIsIndependentForEveryDoseAndDate() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
        try {
            val repository = MedicationRepository(database.medicationDao())
            val start = LocalDate.of(2026, 11, 29)
            val morning = 8 * 60
            val evening = 20 * 60
            repository.add(
                MedicationEntity(
                    name = "Thuốc thử nghiệm",
                    dosage = "1 mg",
                    pillsPerDose = 1.0,
                    startEpochDay = start.toEpochDay(),
                    note = "",
                    endEpochDay = start.plusDays(1).toEpochDay()
                ),
                listOf(morning, evening)
            )

            assertTrue(repository.observeDoses(start.minusDays(1)).first().isEmpty())
            assertTrue(repository.observeDoses(start.plusDays(2)).first().isEmpty())
            val original = repository.observeDoses(start).first()
            assertEquals(listOf(morning, evening), original.map { it.minuteOfDay })
            assertEquals(listOf(false, false), original.map { it.taken })

            repository.updateIntake(original.first(), true)
            val marked = repository.observeDoses(start).first()
            assertEquals(listOf(true, false), marked.map { it.taken })
            assertEquals(
                listOf(false, false),
                repository.observeDoses(start.plusDays(1)).first().map { it.taken }
            )

            repository.updateIntake(marked.first(), false)
            assertEquals(listOf(false, false), repository.observeDoses(start).first().map { it.taken })
        } finally {
            database.close()
        }
    }
}
