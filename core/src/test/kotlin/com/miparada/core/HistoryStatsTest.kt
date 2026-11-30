package com.miparada.core

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class HistoryStatsTest {
    private val madrid = ZoneId.of("Europe/Madrid")
    private val stop = Place("Parada", "", 40.0, -3.0)
    private fun at(y: Int, mo: Int, d: Int, h: Int, mi: Int) =
        LocalDateTime.of(y, mo, d, h, mi).atZone(madrid).toInstant().toEpochMilli()

    private fun trip(id: String, start: Long, status: TripStatus, m: Double = 1000.0) =
        TripRecord(id, null, stop, start, start + 600_000, m, status)

    private val now = at(2026, 11, 30, 10, 0)
    private val firstOfMonth = trip("a", at(2026, 11, 1, 0, 30), TripStatus.COMPLETED, 2500.0)
    private val lastMonth = trip("b", at(2026, 10, 31, 23, 30), TripStatus.CANCELLED, 1500.0)
    private val recent = trip("c", at(2026, 11, 29, 8, 0), TripStatus.CANCELLED, 500.0)
    private val all = listOf(firstOfMonth, lastMonth, recent)

    @Test
    fun allIsNewestFirst() =
        assertEquals(listOf("c", "a", "b"), filterTrips(all, TripFilter.ALL, now, madrid).map { it.id })

    @Test
    fun thisMonthUsesLocalCalendar() =
        assertEquals(listOf("c", "a"), filterTrips(all, TripFilter.THIS_MONTH, now, madrid).map { it.id })

    @Test
    fun completedOnly() =
        assertEquals(listOf("a"), filterTrips(all, TripFilter.COMPLETED, now, madrid).map { it.id })

    @Test
    fun cancelledOnly() =
        assertEquals(listOf("c", "b"), filterTrips(all, TripFilter.CANCELLED, now, madrid).map { it.id })

    @Test
    fun statsSumTripsKmAndOnTime() {
        val s = stats(all)
        assertEquals(3, s.trips)
        assertEquals(4.5, s.km, 1e-9)
        assertEquals(1, s.onTime)
    }

    @Test
    fun statsOfNothing() = assertEquals(Stats(0, 0.0, 0), stats(emptyList()))
}
