package com.miparada.core

import java.util.Locale
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/** GeoJSON strings for the map overlays (user dot, destination, route, alert radius). */
object GeoJson {
    private const val EARTH_RADIUS_M = 6_371_008.8
    private const val EMPTY = """{"type":"FeatureCollection","features":[]}"""

    private fun xy(p: LatLon) = String.format(Locale.ROOT, "[%.7f,%.7f]", p.lon, p.lat)

    private fun collection(geometry: String) =
        """{"type":"FeatureCollection","features":[{"type":"Feature","properties":{},"geometry":$geometry}]}"""

    fun point(p: LatLon?): String = p?.let { collection("""{"type":"Point","coordinates":${xy(it)}}""") } ?: EMPTY

    fun line(a: LatLon?, b: LatLon?): String =
        if (a == null || b == null) EMPTY
        else collection("""{"type":"LineString","coordinates":[${xy(a)},${xy(b)}]}""")

    fun circle(center: LatLon?, radiusM: Double?, steps: Int = 64): String {
        if (center == null || radiusM == null) return EMPTY
        val lat1 = Math.toRadians(center.lat)
        val lon1 = Math.toRadians(center.lon)
        val d = radiusM / EARTH_RADIUS_M
        val ring = (0..steps).map { i ->
            val bearing = 2 * Math.PI * (i % steps) / steps
            val lat2 = asin(sin(lat1) * cos(d) + cos(lat1) * sin(d) * cos(bearing))
            val lon2 = lon1 + atan2(sin(bearing) * sin(d) * cos(lat1), cos(d) - sin(lat1) * sin(lat2))
            xy(LatLon(Math.toDegrees(lat2), Math.toDegrees(lon2)))
        }
        return collection("""{"type":"Polygon","coordinates":[[${ring.joinToString(",")}]]}""")
    }
}
