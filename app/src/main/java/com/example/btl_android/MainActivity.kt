package com.example.btl_android

import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.navigation.fragment.NavHostFragment
import com.example.btl_android.history.MedicalHistoryLifecycle
import com.example.btl_android.navigation.AppNavigator
import com.example.btl_android.reminders.ReminderLifecycle

class MainActivity : AppCompatActivity() {
    lateinit var navigator: AppNavigator
        private set

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.DKGRAY)
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        setContentView(R.layout.activity_main)
        val host = supportFragmentManager.findFragmentById(R.id.health_nav_host) as NavHostFragment
        navigator = AppNavigator(
            host.navController,
            findViewById(R.id.main),
            findViewById(R.id.health_toolbar),
            findViewById(R.id.health_tabs),
            findViewById(R.id.health_tab_divider)
        )
        lifecycle.addObserver(ReminderLifecycle(applicationContext))
        lifecycle.addObserver(MedicalHistoryLifecycle(applicationContext))
    }
}
