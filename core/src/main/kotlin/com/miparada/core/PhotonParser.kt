package com.miparada.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.URLEncoder
import java.util.Locale

// Photon: free OpenStreetMap geocoder, no key. Without `lang` it returns local names.
private const val PHOTON = "https://photon.komoot.io"

private fun coord(v: Double) = String.format(Locale.ROOT, "%.6f", v)

fun photonSearchUrl(query: String, near: LatLon?): String {
    val q = URLEncoder.encode(query.trim(), Charsets.UTF_8)
    val bias = near?.let { "&lat=${coord(it.lat)}&lon=${coord(it.lon)}" } ?: ""
    return "$PHOTON/api/?q=$q&limit=8$bias"
}

fun photonReverseUrl(p: LatLon): String = "$PHOTON/reverse?lat=${coord(p.lat)}&lon=${coord(p.lon)}"

private val lenient = Json { ignoreUnknownKeys = true; isLenient = true }

fun parsePhoton(json: String): List<Place> = runCatching {
    lenient.parseToJsonElement(json).jsonObject["features"]!!.jsonArray.mapNotNull { feature ->
        runCatching { toPlace(feature.jsonObject) }.getOrNull()
    }
}.getOrDefault(emptyList())

private fun toPlace(feature: JsonObject): Place? {
    val coords = feature["geometry"]!!.jsonObject["coordinates"]!!.jsonArray
    val lon = coords[0].jsonPrimitive.doubleOrNull ?: return null
    val lat = coords[1].jsonPrimitive.doubleOrNull ?: return null
    val props = feature["properties"]?.jsonObject ?: JsonObject(emptyMap())
    fun prop(key: String) = props[key]?.jsonPrimitive?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }

    val streetLine = prop("street")?.let { s -> prop("housenumber")?.let { "$s $it" } ?: s }
    val name = prop("name") ?: streetLine ?: prop("city") ?: return null
    val address = listOf(streetLine, prop("city") ?: prop("district") ?: prop("county"), prop("country"))
        .filterNotNull()
        .filter { it != name }
        .distinct()
        .joinToString(", ")
    return Place(name, address, lat, lon)
}
