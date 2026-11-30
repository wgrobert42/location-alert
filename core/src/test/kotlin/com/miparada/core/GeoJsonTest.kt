package com.miparada.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

class GeoJsonTest {
    private fun features(json: String) = Json.parseToJsonElement(json).jsonObject["features"]!!.jsonArray

    @Test
    fun nullGivesEmptyCollection() {
        assertEquals(0, features(GeoJson.point(null)).size)
        assertEquals(0, features(GeoJson.line(null, LatLon(1.0, 2.0))).size)
        assertEquals(0, features(GeoJson.circle(null, 400.0)).size)
    }

    @Test
    fun pointHasLonLatOrder() {
        val coords = features(GeoJson.point(LatLon(40.5, -3.25)))[0].jsonObject["geometry"]!!.jsonObject["coordinates"]!!.jsonArray
        assertEquals(-3.25, coords[0].jsonPrimitive.double, 1e-9)
        assertEquals(40.5, coords[1].jsonPrimitive.double, 1e-9)
    }

    @Test
    fun circleIsClosedRingAtRadius() {
        val center = LatLon(40.4169, -3.7035)
        val ring = features(GeoJson.circle(center, 400.0))[0].jsonObject["geometry"]!!.jsonObject["coordinates"]!!.jsonArray[0].jsonArray
        assertEquals(65, ring.size)
        assertEquals(ring.first(), ring.last())
        for (c in ring) {
            val p = LatLon(c.jsonArray[1].jsonPrimitive.double, c.jsonArray[0].jsonPrimitive.double)
            assertEquals(400.0, distanceMeters(center, p), 0.5)
        }
    }
}
