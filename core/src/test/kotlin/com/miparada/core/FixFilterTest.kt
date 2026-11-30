package com.miparada.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FixFilterTest {
    private val now = 1_000_000_000L
    private fun fix(ageMs: Long, accuracy: Float = 20f) = Fix(LatLon(40.0, -3.0), accuracy, null, now - ageMs)

    @Test
    fun freshAccurateFixIsAccepted() = assertTrue(acceptFix(fix(5_000), previous = null, nowMs = now))

    @Test
    fun staleLastKnownFixIsRejected() = assertFalse(acceptFix(fix(3 * 60_000), previous = null, nowMs = now))

    @Test
    fun veryInaccurateFixIsRejected() = assertFalse(acceptFix(fix(1_000, accuracy = 800f), previous = null, nowMs = now))

    @Test
    fun repeatedOrOlderFixIsRejected() {
        val prev = fix(1_000)
        assertFalse(acceptFix(prev, previous = prev, nowMs = now))
        assertFalse(acceptFix(fix(2_000), previous = prev, nowMs = now))
        assertTrue(acceptFix(fix(0), previous = prev, nowMs = now))
    }
}
