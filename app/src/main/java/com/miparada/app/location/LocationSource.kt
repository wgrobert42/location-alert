package com.miparada.app.location

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Looper
import android.util.Log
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

    /**
     * Every useful provider that is switched on. Listening to fused, GPS and network
     * together is the most robust across phones; duplicate fixes are dropped later
     * (a fix must be newer than the previous one).
     */
    private fun providers(): List<String> {
        val enabled = manager.getProviders(true)
        val wanted = buildList {
            if (Build.VERSION.SDK_INT >= 31) add(LocationManager.FUSED_PROVIDER)
            add(LocationManager.GPS_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
        }
        return wanted.filter { it in enabled }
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
                Log.d(TAG, "fix ${location.provider} acc=${location.accuracy} t=${location.time}")
                trySend(location.toFix())
            }

            @Deprecated("Deprecated in Java")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
            override fun onProviderEnabled(provider: String) = Unit
            override fun onProviderDisabled(provider: String) = Unit
        }
        lastKnown()?.let { trySend(it) }
        val providers = providers()
        Log.d(TAG, "requesting $providers every ${intervalMs}ms (enabled: ${manager.getProviders(true)})")
        for (provider in providers) {
            runCatching { manager.requestLocationUpdates(provider, intervalMs, 0f, listener, Looper.getMainLooper()) }
                .onFailure { Log.w(TAG, "cannot use $provider", it) }
        }
        awaitClose { manager.removeUpdates(listener) }
    }
}

private const val TAG = "MiParada"

fun Location.toFix() = Fix(
    pos = LatLon(latitude, longitude),
    // A fix without an accuracy value is treated as moderate, not discarded.
    accuracyM = if (hasAccuracy()) accuracy else 100f,
    speedMps = if (hasSpeed()) speed else null,
    timeMs = time,
)
