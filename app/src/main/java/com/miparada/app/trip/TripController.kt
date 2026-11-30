package com.miparada.app.trip

import android.content.Context
import com.miparada.app.data.Repository
import com.miparada.core.ActiveTrip
import com.miparada.core.Place

/** What the screens call to start, cancel or end a trip. */
object TripController {
    fun start(context: Context, place: Place, radiusM: Int, favoriteLabel: String?) {
        Repository.update {
            it.copy(active = ActiveTrip(place, radiusM, System.currentTimeMillis(), origin = null, favoriteLabel = favoriteLabel))
        }
        TripService.start(context)
    }

    fun cancel(context: Context) = TripService.cancel(context)

    fun dismissAlarm(context: Context) = TripService.dismiss(context)
}
