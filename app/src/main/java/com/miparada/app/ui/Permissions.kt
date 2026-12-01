package com.miparada.app.ui

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.miparada.app.location.LocationSource
import com.miparada.app.trip.LiveLocation
import com.miparada.app.trip.Notifications

data class PermissionStatus(
    val location: Boolean,
    val notifications: Boolean,
    val fullScreen: Boolean,
    val batteryUnrestricted: Boolean,
    val locationOn: Boolean,
    /** "Mostrar sobre otras apps": lets the alarm fill the screen while another app is open. */
    val overlay: Boolean,
) {
    companion object {
        fun read(context: Context): PermissionStatus {
            fun granted(p: String) = ContextCompat.checkSelfPermission(context, p) == PackageManager.PERMISSION_GRANTED
            val fullScreen = if (Build.VERSION.SDK_INT >= 34) {
                context.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()
            } else true
            return PermissionStatus(
                location = granted(Manifest.permission.ACCESS_FINE_LOCATION) || granted(Manifest.permission.ACCESS_COARSE_LOCATION),
                notifications = Notifications.canPost(context),
                fullScreen = fullScreen,
                batteryUnrestricted = context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName),
                locationOn = LocationSource(context).isLocationEnabled(),
                overlay = Settings.canDrawOverlays(context),
            )
        }

        fun runtimeRequest(): Array<String> = buildList {
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.POST_NOTIFICATIONS)
        }.toTypedArray()
    }
}

private fun Context.launch(intent: Intent) {
    runCatching { startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

fun openAppSettings(context: Context) =
    context.launch(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")))

fun openOverlaySettings(context: Context) =
    context.launch(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}")))

fun openLocationSettings(context: Context) = context.launch(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))

fun openFullScreenSettings(context: Context) {
    if (Build.VERSION.SDK_INT >= 34) {
        context.launch(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:${context.packageName}")))
    }
}

@SuppressLint("BatteryLife")
fun requestBatteryExemption(context: Context) {
    val direct = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${context.packageName}"))
    runCatching { context.startActivity(direct.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        .onFailure { context.launch(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
}

/** Keeps [LiveLocation] fresh while a screen is visible and no trip is running. */
@Composable
fun CollectLocationWhileVisible(enabled: Boolean) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    LaunchedEffect(enabled, owner) {
        if (!enabled) return@LaunchedEffect
        val source = LocationSource(context)
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            source.updates(4_000).collect { LiveLocation.fix.value = it }
        }
    }
}
