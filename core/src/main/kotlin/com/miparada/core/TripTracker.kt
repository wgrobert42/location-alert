package com.miparada.core

/** One location reading. [speedMps] is null when the provider gives none. */
data class Fix(val pos: LatLon, val accuracyM: Float, val speedMps: Float?, val timeMs: Long)

sealed interface TripEvent {
    data object PreAlert : TripEvent
    data object Arrived : TripEvent
}

data class TripSnapshot(
    val remainingM: Double,
    val etaSeconds: Double?,
    val progress: Float,
    val preAlerted: Boolean,
    val arrived: Boolean,
)

private const val GOOD_ACCURACY_M = 150f
private const val MIN_TRUSTED_SPEED_MPS = 0.5f
private const val MOVING_SPEED_MPS = 2.0
private const val PRE_ALERT_SECONDS = 60.0
private const val PRE_ALERT_EXTRA_M = 300.0

/**
 * Decides when to warn the user, from a stream of location fixes. Pure logic:
 * the Android service feeds it fixes and reacts to the events it returns.
 */
class TripTracker(
    private val destination: LatLon,
    private val radiusM: Double,
    private val preAlertEnabled: Boolean,
) {
    private var initialM: Double? = null
    private var last: Fix? = null
    private var insideStreak = 0
    private var preAlerted = false
    private var arrived = false

    var snapshot: TripSnapshot? = null
        private set

    fun onFix(fix: Fix): List<TripEvent> {
        val remaining = distanceMeters(fix.pos, destination)
        val initial = initialM ?: remaining.also { initialM = it }
        val speed = speedOf(fix)
        last = fix

        val eta = if (speed != null && speed > MOVING_SPEED_MPS) {
            (remaining - radiusM).coerceAtLeast(0.0) / speed
        } else null

        val inside = remaining <= radiusM
        insideStreak = if (inside) insideStreak + 1 else 0

        val events = mutableListOf<TripEvent>()
        if (!arrived && inside && (fix.accuracyM <= GOOD_ACCURACY_M || insideStreak >= 2)) {
            arrived = true
            events += TripEvent.Arrived
        }
        if (preAlertEnabled && !preAlerted && !arrived) {
            val soon = if (eta != null) eta <= PRE_ALERT_SECONDS else remaining <= radiusM + PRE_ALERT_EXTRA_M
            if (soon) {
                preAlerted = true
                events += TripEvent.PreAlert
            }
        }

        val progress = when {
            initial <= radiusM -> 1f
            else -> (1 - remaining / initial).toFloat().coerceIn(0f, 1f)
        }
        snapshot = TripSnapshot(remaining, eta, progress, preAlerted, arrived)
        return events
    }

    private fun speedOf(fix: Fix): Double? {
        fix.speedMps?.takeIf { it > MIN_TRUSTED_SPEED_MPS }?.let { return it.toDouble() }
        val prev = last ?: return null
        val dtSeconds = (fix.timeMs - prev.timeMs) / 1000.0
        if (dtSeconds < 1.0) return null
        return distanceMeters(prev.pos, fix.pos) / dtSeconds
    }
}

/** How often to ask for a location: rarely when far away, often when close. */
fun updateIntervalMs(remainingM: Double): Long = when {
    remainingM > 5_000 -> 30_000L
    remainingM > 2_000 -> 15_000L
    remainingM > 800 -> 5_000L
    else -> 2_000L
}
