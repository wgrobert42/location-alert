package com.miparada.app.search

import android.content.Context
import android.location.Address
import android.location.Geocoder
import com.miparada.core.LatLon
import com.miparada.core.Place
import com.miparada.core.parsePhoton
import com.miparada.core.photonReverseUrl
import com.miparada.core.photonSearchUrl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

/** Address search: Photon (OpenStreetMap, free) first, Android's Geocoder as fallback. */
object PlaceSearch {
    private val spanish = Locale.forLanguageTag("es-ES")

    suspend fun search(context: Context, query: String, near: LatLon?): List<Place> = withContext(Dispatchers.IO) {
        val photon = runCatching { parsePhoton(get(photonSearchUrl(query, near))) }.getOrDefault(emptyList())
        photon.ifEmpty { geocoderSearch(context, query) }
    }

    suspend fun reverse(context: Context, p: LatLon): Place? = withContext(Dispatchers.IO) {
        runCatching { parsePhoton(get(photonReverseUrl(p))).firstOrNull() }.getOrNull()
            ?.copy(lat = p.lat, lon = p.lon)
            ?: geocoderReverse(context, p)
    }

    private fun get(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 8_000
        c.readTimeout = 8_000
        c.setRequestProperty("User-Agent", "MiParada/1.0 (Android)")
        return try {
            c.inputStream.bufferedReader().use { it.readText() }
        } finally {
            c.disconnect()
        }
    }

    @Suppress("DEPRECATION")
    private fun geocoderSearch(context: Context, query: String): List<Place> = runCatching {
        if (!Geocoder.isPresent()) return emptyList()
        Geocoder(context, spanish).getFromLocationName(query, 8).orEmpty().map { it.toPlace(query) }
    }.getOrDefault(emptyList())

    @Suppress("DEPRECATION")
    private fun geocoderReverse(context: Context, p: LatLon): Place? = runCatching {
        if (!Geocoder.isPresent()) return null
        Geocoder(context, spanish).getFromLocation(p.lat, p.lon, 1)?.firstOrNull()?.toPlace("Punto en el mapa")
            ?.copy(lat = p.lat, lon = p.lon)
    }.getOrNull()

    private fun Address.toPlace(fallback: String): Place {
        val street = thoroughfare?.let { t -> subThoroughfare?.let { "$t $it" } ?: t }
        val name = featureName?.takeIf { it != subThoroughfare } ?: street ?: fallback
        val address = listOfNotNull(street, locality, countryName).filter { it != name }.joinToString(", ")
        return Place(name, address, latitude, longitude)
    }
}
