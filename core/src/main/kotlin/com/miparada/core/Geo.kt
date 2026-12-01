package com.miparada.core

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class LatLon(val lat: Double, val lon: Double)

private const val EARTH_RADIUS_M = 6_371_008.8

/** Great-circle (haversine) distance in meters. */
fun distanceMeters(a: LatLon, b: LatLon): Double {
    val dLat = Math.toRadians(b.lat - a.lat)
    val dLon = Math.toRadians(b.lon - a.lon)
    val h = sin(dLat / 2).let { it * it } +
        cos(Math.toRadians(a.lat)) * cos(Math.toRadians(b.lat)) * sin(dLon / 2).let { it * it }
    return 2 * EARTH_RADIUS_M * asin(sqrt(h.coerceIn(0.0, 1.0)))
}

/** Linear interpolation between two positions (t clamped to 0..1), for smooth marker motion. */
fun lerp(a: LatLon, b: LatLon, t: Double): LatLon {
    val k = t.coerceIn(0.0, 1.0)
    if (k == 0.0) return a
    if (k == 1.0) return b
    return LatLon(a.lat + (b.lat - a.lat) * k, a.lon + (b.lon - a.lon) * k)
}
