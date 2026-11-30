package com.miparada.core

import kotlinx.serialization.Serializable

@Serializable
data class Place(val name: String, val address: String = "", val lat: Double, val lon: Double) {
    val latLon: LatLon get() = LatLon(lat, lon)
}

/** [icon] is one of "home", "work", "star". */
@Serializable
data class Favorite(val id: String, val label: String, val icon: String = "star", val place: Place)

@Serializable
enum class TripStatus { COMPLETED, CANCELLED }

@Serializable
data class TripRecord(
    val id: String,
    val origin: String? = null,
    val destination: Place,
    val startedAt: Long,
    val endedAt: Long,
    val distanceM: Double,
    val status: TripStatus,
    val favoriteLabel: String? = null,
)

/** [theme] is one of "system", "light", "dark". */
@Serializable
data class Settings(
    val name: String = "",
    val defaultRadiusM: Int = 400,
    val preAlert: Boolean = true,
    val vibrateWhenSilent: Boolean = true,
    val theme: String = "system",
)

@Serializable
data class ActiveTrip(
    val destination: Place,
    val radiusM: Int,
    val startedAt: Long,
    val origin: String? = null,
    val favoriteLabel: String? = null,
)

@Serializable
data class AppData(
    val favorites: List<Favorite> = emptyList(),
    val trips: List<TripRecord> = emptyList(),
    val settings: Settings = Settings(),
    val active: ActiveTrip? = null,
)
