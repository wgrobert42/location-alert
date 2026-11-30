package com.miparada.core

import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

enum class TripFilter { ALL, THIS_MONTH, COMPLETED, CANCELLED }

/** Trips matching [filter], newest first. "This month" is the calendar month in [zone]. */
fun filterTrips(trips: List<TripRecord>, filter: TripFilter, nowMs: Long, zone: ZoneId): List<TripRecord> {
    val thisMonth = YearMonth.from(Instant.ofEpochMilli(nowMs).atZone(zone))
    return trips.filter {
        when (filter) {
            TripFilter.ALL -> true
            TripFilter.THIS_MONTH -> YearMonth.from(Instant.ofEpochMilli(it.startedAt).atZone(zone)) == thisMonth
            TripFilter.COMPLETED -> it.status == TripStatus.COMPLETED
            TripFilter.CANCELLED -> it.status == TripStatus.CANCELLED
        }
    }.sortedByDescending { it.startedAt }
}

/** [onTime] counts trips where the alarm went off (the user did not miss the stop). */
data class Stats(val trips: Int, val km: Double, val onTime: Int)

fun stats(trips: List<TripRecord>): Stats = Stats(
    trips = trips.size,
    km = trips.sumOf { it.distanceM } / 1000,
    onTime = trips.count { it.status == TripStatus.COMPLETED },
)
