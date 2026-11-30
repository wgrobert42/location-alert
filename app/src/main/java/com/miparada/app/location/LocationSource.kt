package com.miparada.app.location

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Looper
import com.miparada.core.Fix
import com.miparada.core.LatLon
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

/** Platform location (no Google Play Services): fused provider when present, else GPS + network. */
class LocationSource(context: Context) {
    private val manager = context.getSystemService(LocationManager::class.java)

    fun isLocationEnabled(): Boolean =
        if (Build.VERSION.SDK_INT >= 28) manager.isLocationEnabled
        else manager.isProviderEnabled(LocationManager.GPS_PROVIDER) || manager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)

    private fun providers(): List<String> {
        val enabled = manager.getProviders(true)
        if (Build.VERSION.SDK_INT >= 31 && LocationManager.FUSED_PROVIDER in enabled) return listOf(LocationManager.FUSED_PROVIDER)
        return listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER).filter { it in enabled }
    }

    @SuppressLint("MissingPermission")
    fun lastKnown(): Fix? = runCatching {
        manager.getProviders(true).mapNotNull { manager.getLastKnownLocation(it) }.maxByOrNull { it.time }?.toFix()
    }.getOrNull()

    @SuppressLint("MissingPermission")
    fun updates(intervalMs: Long): Flow<Fix> = callbackFlow {
        // All four methods implemented: before Android 11 they are abstract and a lambda would crash.
        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                trySend(location.toFix())
            }

            @Deprecated("Deprecated in Java")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
            override fun onProviderEnabled(provider: String) = Unit
            override fun onProviderDisabled(provider: String) = Unit
        }
        lastKnown()?.let { trySend(it) }
        runCatching {
            for (provider in providers()) {
                manager.requestLocationUpdates(provider, intervalMs, 0f, listener, Looper.getMainLooper())
            }
        }
        awaitClose { manager.removeUpdates(listener) }
    }
}

fun Location.toFix() = Fix(
    pos = LatLon(latitude, longitude),
    accuracyM = if (hasAccuracy()) accuracy else 999f,
    speedMps = if (hasSpeed()) speed else null,
    timeMs = time,
)
