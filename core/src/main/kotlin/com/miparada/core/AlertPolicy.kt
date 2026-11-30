package com.miparada.core

enum class RingerMode { NORMAL, VIBRATE, SILENT }

enum class SoundRoute { NONE, HEADPHONES, SPEAKER }

data class AlertPlan(val sound: SoundRoute, val vibrate: Boolean)

/**
 * The user's rules: with headphones the soft sound plays only in them; in vibrate
 * mode the phone only vibrates; in normal mode the sound uses the speaker. Silent
 * mode still vibrates unless the user turned that off.
 */
fun planAlert(ringer: RingerMode, headphones: Boolean, vibrateWhenSilent: Boolean = true): AlertPlan {
    val sound = when {
        headphones -> SoundRoute.HEADPHONES
        ringer == RingerMode.NORMAL -> SoundRoute.SPEAKER
        else -> SoundRoute.NONE
    }
    val vibrate = ringer != RingerMode.SILENT || vibrateWhenSilent
    return AlertPlan(sound, vibrate)
}
