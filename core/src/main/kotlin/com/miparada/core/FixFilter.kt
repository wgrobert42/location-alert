package com.miparada.core

private const val MAX_AGE_MS = 120_000L
private const val MAX_ACCURACY_M = 500f

/**
 * Whether a location fix may be fed to [TripTracker]. Rejects stale "last known"
 * fixes (which can be hours old and from another place, e.g. next to today's stop),
 * very inaccurate ones, and fixes that are not newer than the previous one.
 */
fun acceptFix(fix: Fix, previous: Fix?, nowMs: Long): Boolean =
    fix.accuracyM <= MAX_ACCURACY_M &&
        nowMs - fix.timeMs <= MAX_AGE_MS &&
        (previous == null || fix.timeMs > previous.timeMs)
