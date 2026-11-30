package com.miparada.app.ui

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val spanish = Locale.forLanguageTag("es-ES")

/** "Hoy · 09:14", "Ayer · 15:30", "12 may · 11:45". */
fun formatWhen(ms: Long): String {
    val zone = ZoneId.systemDefault()
    val t = Instant.ofEpochMilli(ms).atZone(zone)
    val today = LocalDate.now(zone)
    val day = when (t.toLocalDate()) {
        today -> "Hoy"
        today.minusDays(1) -> "Ayer"
        else -> t.format(DateTimeFormatter.ofPattern("d MMM", spanish)).trimEnd('.')
    }
    return "$day · ${t.format(DateTimeFormatter.ofPattern("HH:mm"))}"
}

fun greeting(hour: Int = java.time.LocalTime.now().hour): String = when (hour) {
    in 6..11 -> "Buenos días"
    in 12..19 -> "Buenas tardes"
    else -> "Buenas noches"
}
