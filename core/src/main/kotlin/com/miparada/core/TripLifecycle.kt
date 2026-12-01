package com.miparada.core

/** Closes the active trip and stores it in the history. Without an active trip nothing changes. */
fun finishTrip(data: AppData, status: TripStatus, endedAt: Long, distanceM: Double, id: String): AppData {
    val active = data.active ?: return data
    val record = TripRecord(
        id = id,
        origin = active.origin,
        destination = active.destination,
        startedAt = active.startedAt,
        endedAt = endedAt,
        distanceM = distanceM,
        status = status,
        favoriteLabel = active.favoriteLabel,
    )
    return data.copy(active = null, trips = data.trips + record)
}
