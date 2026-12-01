package com.miparada.core

import java.util.Locale
import kotlin.math.roundToInt

private val spanish: Locale = Locale.forLanguageTag("es-ES")

/** "350 m", "1,2 km", "12 km". */
fun formatDistance(meters: Double): String = when {
    meters < 995 -> "${(meters / 10).roundToInt() * 10} m"
    meters < 9_950 -> String.format(spanish, "%.1f km", meters / 1000)
    else -> "${(meters / 1000).roundToInt()} km"
}

/** "< 1 min", "4 min", "1 h 05 min". */
fun formatDuration(seconds: Double): String {
    if (seconds < 60) return "< 1 min"
    val minutes = (seconds / 60).roundToInt()
    if (minutes < 60) return "$minutes min"
    return String.format(spanish, "%d h %02d min", minutes / 60, minutes % 60)
}

/** Estimated time of arrival: "< 1 min", "~4 min". */
fun formatEta(seconds: Double): String {
    val d = formatDuration(seconds)
    return if (d.startsWith("<")) d else "~$d"
}
