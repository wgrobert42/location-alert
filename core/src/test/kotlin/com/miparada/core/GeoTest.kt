package com.miparada.core

import org.junit.Assert.assertEquals
import org.junit.Test

class GeoTest {
    @Test
    fun solToCibelesIsAbout930m() {
        val sol = LatLon(40.4169, -3.7035)
        val cibeles = LatLon(40.4193, -3.6930)
        assertEquals(930.0, distanceMeters(sol, cibeles), 10.0)
    }

    @Test
    fun samePointIsZero() {
        val p = LatLon(19.4326, -99.1332)
        assertEquals(0.0, distanceMeters(p, p), 1e-9)
    }

    @Test
    fun distanceIsSymmetric() {
        val a = LatLon(41.3851, 2.1734)
        val b = LatLon(41.4036, 2.1744)
        assertEquals(distanceMeters(a, b), distanceMeters(b, a), 1e-9)
    }
}
