package com.miparada.app.alarm

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.miparada.app.data.Repository
import com.miparada.app.trip.TripController
import com.miparada.app.trip.TripState
import com.miparada.app.ui.alarm.AlarmScreen
import com.miparada.app.ui.theme.MiParadaTheme

/** Shown over the lock screen by the alarm notification's full-screen intent. */
class AlarmActivity : ComponentActivity() {
    override fun onResume() {
        super.onResume()
        com.miparada.app.trip.AppVisibility.foreground.value = true
    }

    override fun onPause() {
        com.miparada.app.trip.AppVisibility.foreground.value = false
        super.onPause()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON)
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent {
            val ui by TripState.ui.collectAsStateWithLifecycle()
            val settings by Repository.data.collectAsStateWithLifecycle()
            LaunchedEffect(ui?.ringing) { if (ui?.ringing != true) finish() }
            val dark = when (settings.settings.theme) {
                "light" -> false
                "dark" -> true
                else -> isSystemInDarkTheme()
            }
            MiParadaTheme(dark) {
                AlarmScreen(ui?.active?.destination, ui?.snapshot?.remainingM, ui?.arrivedAt ?: System.currentTimeMillis()) {
                    TripController.dismissAlarm(this)
                    finish()
                }
            }
        }
    }
}
