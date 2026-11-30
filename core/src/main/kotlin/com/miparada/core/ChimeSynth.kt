package com.miparada.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * The app's own alert sound: a soft, marimba-like three-note rising chime
 * (C6–E6–G6). One buffer is one loop iteration, silence included, and it starts
 * and ends at zero so looping it never clicks.
 */
object ChimeSynth {
    const val SAMPLE_RATE = 44_100

    private const val LENGTH_S = 2.2
    private const val ATTACK_S = 0.006
    private const val DECAY_TAU_S = 0.35
    private const val FADE_OUT_S = 0.25
    private const val HEADROOM = 0.9

    private val notesHz = doubleArrayOf(1046.50, 1318.51, 1567.98)
    private val onsetsS = doubleArrayOf(0.0, 0.16, 0.32)
    private val partials = arrayOf(1.0 to 1.0, 2.0 to 0.25, 4.0 to 0.08) // ratio to weight

    fun chime(gain: Float): ShortArray {
        val n = (LENGTH_S * SAMPLE_RATE).toInt()
        val raw = DoubleArray(n)
        for (note in notesHz.indices) {
            val start = (onsetsS[note] * SAMPLE_RATE).toInt()
            for (i in start until n) {
                val t = (i - start).toDouble() / SAMPLE_RATE
                val attack = if (t < ATTACK_S) 0.5 - 0.5 * cos(PI * t / ATTACK_S) else 1.0
                val env = attack * exp(-t / DECAY_TAU_S)
                var v = 0.0
                for ((ratio, weight) in partials) v += weight * sin(2 * PI * notesHz[note] * ratio * t)
                raw[i] += env * v
            }
        }
        val fadeStart = n - (FADE_OUT_S * SAMPLE_RATE).toInt()
        for (i in fadeStart until n) {
            val x = (i - fadeStart).toDouble() / (n - 1 - fadeStart)
            raw[i] *= 0.5 + 0.5 * cos(PI * x)
        }
        val maxAbs = raw.maxOf { abs(it) }
        val scale = gain * HEADROOM * Short.MAX_VALUE / maxAbs
        return ShortArray(n) { (raw[it] * scale).toInt().toShort() }
    }

    /** Volume of each repetition: starts gentle and rises, then holds. */
    fun loopGain(iteration: Int): Float = when (iteration) {
        0 -> 0.35f
        1 -> 0.5f
        2 -> 0.65f
        else -> 0.8f
    }
}
