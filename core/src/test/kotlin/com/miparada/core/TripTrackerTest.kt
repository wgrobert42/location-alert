package com.miparada.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TripTrackerTest {
    private val dest = LatLon(40.4169, -3.7035)

    /** A point [meters] due north of the destination. */
    private fun north(meters: Double) = LatLon(dest.lat + meters / 111_195.08, dest.lon)

    private fun fix(meters: Double, t: Long, speed: Float? = null, accuracy: Float = 15f) =
        Fix(north(meters), accuracy, speed, t)

    @Test
    fun arrivesWhenInsideRadius() {
        val tracker = TripTracker(dest, 400.0, preAlertEnabled = false)
        assertEquals(emptyList<TripEvent>(), tracker.onFix(fix(1000.0, 0)))
        assertEquals(listOf(TripEvent.Arrived), tracker.onFix(fix(350.0, 60_000)))
        assertTrue(tracker.snapshot!!.arrived)
    }

    @Test
    fun startInsideRadiusArrivesImmediately() {
        val tracker = TripTracker(dest, 400.0, preAlertEnabled = true)
        assertEquals(listOf(TripEvent.Arrived), tracker.onFix(fix(200.0, 0)))
    }

    @Test
    fun poorAccuracyNeedsTwoFixes() {
        val tracker = TripTracker(dest, 400.0, preAlertEnabled = false)
        tracker.onFix(fix(2000.0, 0))
        assertEquals(emptyList<TripEvent>(), tracker.onFix(fix(380.0, 10_000, accuracy = 200f)))
        assertEquals(listOf(TripEvent.Arrived), tracker.onFix(fix(360.0, 12_000, accuracy = 200f)))
    }

    @Test
    fun poorAccuracyStreakResetsWhenOutside() {
        val tracker = TripTracker(dest, 400.0, preAlertEnabled = false)
        tracker.onFix(fix(380.0, 0, accuracy = 200f))
        tracker.onFix(fix(500.0, 2_000, accuracy = 200f))
        assertEquals(emptyList<TripEvent>(), tracker.onFix(fix(390.0, 4_000, accuracy = 200f)))
    }

    @Test
    fun preAlertByEta() {
        val tracker = TripTracker(dest, 400.0, preAlertEnabled = true)
        assertEquals(emptyList<TripEvent>(), tracker.onFix(fix(1200.0, 0, speed = 12f)))
        assertEquals(listOf(TripEvent.PreAlert), tracker.onFix(fix(1100.0, 8_000, speed = 12f)))
        assertTrue(tracker.snapshot!!.preAlerted)
    }

    @Test
    fun etaUsesSpeedToReachRadius() {
        val tracker = TripTracker(dest, 400.0, preAlertEnabled = false)
        tracker.onFix(fix(1600.0, 0, speed = 10f))
        assertEquals(120.0, tracker.snapshot!!.etaSeconds!!, 0.5)
    }

    @Test
    fun speedIsDerivedFromFixesWhenMissing() {
        val tracker = TripTracker(dest, 400.0, preAlertEnabled = false)
        tracker.onFix(fix(2000.0, 0))
        tracker.onFix(fix(1900.0, 10_000))
        // 100 m in 10 s = 10 m/s; 1500 m to the radius -> 150 s
        assertEquals(150.0, tracker.snapshot!!.etaSeconds!!, 1.0)
    }

    @Test
    fun noEtaWhenStopped() {
        val tracker = TripTracker(dest, 400.0, preAlertEnabled = false)
        tracker.onFix(fix(2000.0, 0, speed = 0f))
        assertNull(tracker.snapshot!!.etaSeconds)
    }

    @Test
    fun preAlertByDistanceWhenSlow() {
        val tracker = TripTracker(dest, 400.0, preAlertEnabled = true)
        assertEquals(emptyList<TripEvent>(), tracker.onFix(fix(800.0, 0)))
        assertEquals(listOf(TripEvent.PreAlert), tracker.onFix(fix(650.0, 120_000)))
    }

    @Test
    fun preAlertDisabled() {
        val tracker = TripTracker(dest, 400.0, preAlertEnabled = false)
        assertEquals(emptyList<TripEvent>(), tracker.onFix(fix(1100.0, 0, speed = 12f)))
    }

    @Test
    fun preAlertSuppressedWhenArrivingOnSameFix() {
        val tracker = TripTracker(dest, 400.0, preAlertEnabled = true)
        tracker.onFix(fix(3000.0, 0, speed = 12f))
        assertEquals(listOf(TripEvent.Arrived), tracker.onFix(fix(390.0, 60_000, speed = 12f)))
    }

    @Test
    fun eventsFireOnce() {
        val tracker = TripTracker(dest, 400.0, preAlertEnabled = true)
        assertEquals(listOf(TripEvent.PreAlert), tracker.onFix(fix(600.0, 0)))
        assertEquals(emptyList<TripEvent>(), tracker.onFix(fix(550.0, 30_000)))
        assertEquals(listOf(TripEvent.Arrived), tracker.onFix(fix(300.0, 60_000)))
        assertEquals(emptyList<TripEvent>(), tracker.onFix(fix(200.0, 70_000)))
    }

    @Test
    fun progressGrows() {
        val tracker = TripTracker(dest, 400.0, preAlertEnabled = false)
        tracker.onFix(fix(2000.0, 0))
        assertEquals(0f, tracker.snapshot!!.progress, 0.01f)
        tracker.onFix(fix(1000.0, 60_000))
        assertEquals(0.5f, tracker.snapshot!!.progress, 0.01f)
        assertEquals(1000.0, tracker.snapshot!!.remainingM, 1.0)
    }

    @Test
    fun intervalPolicy() {
        assertEquals(30_000L, updateIntervalMs(6_000.0))
        assertEquals(15_000L, updateIntervalMs(5_000.0))
        assertEquals(15_000L, updateIntervalMs(3_000.0))
        assertEquals(5_000L, updateIntervalMs(1_000.0))
        assertEquals(2_000L, updateIntervalMs(800.0))
        assertEquals(2_000L, updateIntervalMs(100.0))
    }
}
