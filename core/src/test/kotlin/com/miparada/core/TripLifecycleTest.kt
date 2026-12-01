package com.miparada.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TripLifecycleTest {
    private val stop = Place("Cibeles", "Madrid", 40.4193, -3.6930)

    @Test
    fun finishTripMovesActiveToHistory() {
        val data = AppData(active = ActiveTrip(stop, 400, startedAt = 1_000, origin = "Sol", favoriteLabel = "Casa"))
        val done = finishTrip(data, TripStatus.COMPLETED, endedAt = 9_000, distanceM = 930.0, id = "t1")
        assertNull(done.active)
        assertEquals(
            listOf(TripRecord("t1", "Sol", stop, 1_000, 9_000, 930.0, TripStatus.COMPLETED, "Casa")),
            done.trips,
        )
    }

    @Test
    fun finishKeepsEarlierTripsAndSettings() {
        val old = TripRecord("t0", null, stop, 1, 2, 10.0, TripStatus.CANCELLED)
        val data = AppData(trips = listOf(old), settings = Settings(name = "Ana"), active = ActiveTrip(stop, 300, 5))
        val done = finishTrip(data, TripStatus.CANCELLED, 6, 0.0, "t1")
        assertEquals(listOf("t0", "t1"), done.trips.map { it.id })
        assertEquals("Ana", done.settings.name)
    }

    @Test
    fun finishWithoutActiveTripIsNoOp() {
        val data = AppData(settings = Settings(name = "Ana"))
        assertEquals(data, finishTrip(data, TripStatus.COMPLETED, 9, 1.0, "x"))
    }
}
