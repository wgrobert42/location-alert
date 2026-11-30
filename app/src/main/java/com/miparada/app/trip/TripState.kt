package com.miparada.app.trip

import com.miparada.core.ActiveTrip
import com.miparada.core.AlertPlan
import com.miparada.core.Fix
import com.miparada.core.TripSnapshot
import kotlinx.coroutines.flow.MutableStateFlow

/** What the screens show about the running trip. Written only by [TripService]. */
data class TripUi(
    val active: ActiveTrip,
    val snapshot: TripSnapshot? = null,
    val fix: Fix? = null,
    val ringing: Boolean = false,
    val plan: AlertPlan? = null,
)

object TripState {
    val ui = MutableStateFlow<TripUi?>(null)
}

/** Latest known position, from the trip service or from the screens while visible. */
object LiveLocation {
    val fix = MutableStateFlow<Fix?>(null)
}
