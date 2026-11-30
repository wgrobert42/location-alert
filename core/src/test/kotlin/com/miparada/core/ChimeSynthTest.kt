package com.miparada.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ChimeSynthTest {
    private fun peak(samples: ShortArray) = samples.maxOf { abs(it.toInt()) }

    @Test
    fun lengthIsTwoPointTwoSeconds() {
        assertEquals((2.2 * ChimeSynth.SAMPLE_RATE).toInt(), ChimeSynth.chime(1f).size)
    }

    @Test
    fun startsAndEndsNearZeroSoTheLoopDoesNotClick() {
        val s = ChimeSynth.chime(1f)
        assertTrue("first sample ${s[0]}", abs(s[0].toInt()) < 50)
        for (i in s.size - 100 until s.size) assertTrue("sample $i = ${s[i]}", abs(s[i].toInt()) < 50)
    }

    @Test
    fun peakIsNormalizedAndNeverClips() {
        val target = 0.9 * 32767
        val p = peak(ChimeSynth.chime(1f))
        assertTrue("peak $p", p <= target + 1)
        assertTrue("peak $p", p >= 0.8 * target)
    }

    @Test
    fun gainScalesPeakLinearly() {
        val full = peak(ChimeSynth.chime(1f)).toDouble()
        val half = peak(ChimeSynth.chime(0.5f)).toDouble()
        assertEquals(0.5, half / full, 0.01)
    }

    @Test
    fun hasThreeNoteOnsets() {
        // Energy right after each onset is well above the energy just before it.
        val s = ChimeSynth.chime(1f)
        fun rms(fromS: Double, lenS: Double): Double {
            val a = (fromS * ChimeSynth.SAMPLE_RATE).toInt()
            val b = a + (lenS * ChimeSynth.SAMPLE_RATE).toInt()
            return kotlin.math.sqrt((a until b).sumOf { s[it].toDouble() * s[it] } / (b - a))
        }
        assertTrue(rms(0.16, 0.02) > rms(0.14, 0.02))
        assertTrue(rms(0.32, 0.02) > rms(0.30, 0.02))
    }

    @Test
    fun loopGainRisesThenHolds() {
        assertEquals(0.35f, ChimeSynth.loopGain(0), 1e-6f)
        assertEquals(0.5f, ChimeSynth.loopGain(1), 1e-6f)
        assertEquals(0.65f, ChimeSynth.loopGain(2), 1e-6f)
        assertEquals(0.8f, ChimeSynth.loopGain(3), 1e-6f)
        assertEquals(0.8f, ChimeSynth.loopGain(10), 1e-6f)
    }
}
