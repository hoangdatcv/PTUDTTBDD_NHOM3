package com.example.btl_android.profile

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "personal_profile")
data class ProfileEntity(
    @PrimaryKey val id: Int = 1,
    val fullName: String = "",
    val birthDate: String = "",
    val gender: String = "",
    val phone: String = "",
    val email: String = "",
    val emergencyName: String = "",
    val emergencyPhone: String = "",
    val insuranceNumber: String = "",
    val insuranceValidity: String = "",
    val notificationsEnabled: Boolean = true
)
