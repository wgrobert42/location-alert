package com.miparada.core

import org.junit.Assert.assertEquals
import org.junit.Test

class AlertPolicyTest {
    @Test
    fun headphonesInVibrateModePlayInHeadphones() =
        assertEquals(AlertPlan(SoundRoute.HEADPHONES, vibrate = true), planAlert(RingerMode.VIBRATE, headphones = true))

    @Test
    fun headphonesInNormalModePlayInHeadphonesNotSpeaker() =
        assertEquals(AlertPlan(SoundRoute.HEADPHONES, vibrate = true), planAlert(RingerMode.NORMAL, headphones = true))

    @Test
    fun headphonesInSilentModePlayInHeadphones() =
        assertEquals(AlertPlan(SoundRoute.HEADPHONES, vibrate = true), planAlert(RingerMode.SILENT, headphones = true))

    @Test
    fun vibrateModeOnlyVibrates() =
        assertEquals(AlertPlan(SoundRoute.NONE, vibrate = true), planAlert(RingerMode.VIBRATE, headphones = false))

    @Test
    fun normalModeUsesSpeakerAndVibrates() =
        assertEquals(AlertPlan(SoundRoute.SPEAKER, vibrate = true), planAlert(RingerMode.NORMAL, headphones = false))

    @Test
    fun silentModeVibratesByDefault() =
        assertEquals(AlertPlan(SoundRoute.NONE, vibrate = true), planAlert(RingerMode.SILENT, headphones = false))

    @Test
    fun silentModeCanBeFullySilent() =
        assertEquals(
            AlertPlan(SoundRoute.NONE, vibrate = false),
            planAlert(RingerMode.SILENT, headphones = false, vibrateWhenSilent = false),
        )
}
