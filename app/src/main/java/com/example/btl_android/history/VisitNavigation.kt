package com.example.btl_android.history

import android.os.Bundle
import com.example.btl_android.navigation.AppNavigator
import com.example.btl_android.navigation.Destination

internal const val VISIT_ID_ARG = "visitId"
internal const val SOURCE_VISIT_ARG = "sourceVisitId"
internal const val SPECIALTY_ARG = "specialty"
internal const val DOCTOR_ARG = "doctor"
internal const val CLINIC_ARG = "clinic"

internal fun AppNavigator.openVisit(id: Long) {
    open(Destination.HISTORY_DETAIL, Bundle().apply { putLong(VISIT_ID_ARG, id) })
}

internal fun AppNavigator.scheduleVisitMedication(id: Long) {
    open(Destination.ADD_MEDICATION, Bundle().apply { putLong(SOURCE_VISIT_ARG, id) })
}

internal fun AppNavigator.scheduleFollowUp(visit: MedicalHistoryEntity) {
    open(Destination.NEW_APPOINTMENT, Bundle().apply {
        putLong(SOURCE_VISIT_ARG, visit.id)
        putString(SPECIALTY_ARG, visit.specialty)
        putString(DOCTOR_ARG, visit.doctor)
        putString(CLINIC_ARG, visit.clinic)
    })
}
