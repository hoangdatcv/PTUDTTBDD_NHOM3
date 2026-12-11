package com.example.btl_android.navigation

import android.os.Bundle
import android.view.View
import androidx.annotation.IdRes
import androidx.appcompat.content.res.AppCompatResources
import androidx.core.view.SoftwareKeyboardControllerCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.navigation.NavController
import androidx.navigation.navOptions
import com.example.btl_android.R
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.bottomnavigation.BottomNavigationView

enum class Destination(@param:IdRes @get:IdRes val id: Int, val tab: Boolean = false) {
    HOME(R.id.home, tab = true),
    MEDICATION(R.id.medication_schedule, tab = true),
    APPOINTMENT(R.id.appointment_calendar, tab = true),
    HISTORY(R.id.medical_history, tab = true),
    PROFILE(R.id.profile, tab = true),
    UPDATE_METRICS(R.id.update_metrics),
    METRICS_CHART(R.id.health_metrics_chart),
    HISTORY_DETAIL(R.id.medical_history_detail),
    ADD_MEDICATION(R.id.add_medication),
    MEDICATION_REMINDER(R.id.medication_reminder),
    NEW_APPOINTMENT(R.id.new_appointment),
    CHAT(R.id.health_chat);
}

class AppNavigator(
    private val controller: NavController,
    root: View,
    private val toolbar: MaterialToolbar,
    private val tabs: BottomNavigationView,
    private val tabDivider: View
) {
    private var keyboardVisible = false
    private var currentDestinationId: Int? = null

    init {
        tabs.setOnItemSelectedListener { item ->
            val destination = Destination.entries.firstOrNull { it.id == item.itemId }
                ?: return@setOnItemSelectedListener false
            open(destination)
            true
        }
        toolbar.setNavigationContentDescription(R.string.health_back)
        toolbar.setNavigationOnClickListener { back() }

        controller.addOnDestinationChangedListener { _, destination, _ ->
            if (currentDestinationId != null && currentDestinationId != destination.id && keyboardVisible) {
                SoftwareKeyboardControllerCompat(toolbar).hide()
            }
            currentDestinationId = destination.id
            toolbar.title = destination.label
            toolbar.navigationIcon = if (destination.id == Destination.HOME.id) null else {
                AppCompatResources.getDrawable(toolbar.context, R.drawable.ic_health_back)
            }
            tabs.menu.findItem(destination.id)?.isChecked = true
            updateTabVisibility()
        }

        ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
            val bars = insets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            keyboardVisible = insets.isVisible(WindowInsetsCompat.Type.ime())
            view.updatePadding(
                left = bars.left,
                top = bars.top,
                right = bars.right,
                bottom = maxOf(bars.bottom, ime.bottom)
            )
            updateTabVisibility()
            WindowInsetsCompat.CONSUMED
        }
        ViewCompat.requestApplyInsets(root)
    }

    fun open(destination: Destination, arguments: Bundle? = null) {
        if (controller.currentDestination?.id == destination.id) return
        if (destination.tab) {
            controller.navigate(destination.id, arguments, navOptions {
                launchSingleTop = true
                restoreState = true
                popUpTo(Destination.HOME.id) { saveState = true }
            })
        } else {
            controller.navigate(destination.id, arguments, navOptions { launchSingleTop = true })
        }
    }

    fun back() {
        controller.popBackStack()
    }

    private fun updateTabVisibility() {
        val showTabs = !keyboardVisible &&
            Destination.entries.any { it.tab && it.id == controller.currentDestination?.id }
        tabs.isVisible = showTabs
        tabDivider.isVisible = showTabs
    }
}
