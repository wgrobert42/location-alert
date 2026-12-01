package com.miparada.core

import org.junit.Assert.assertEquals
import org.junit.Test

class FormatTest {
    @Test fun metersRoundedToTen() = assertEquals("350 m", formatDistance(349.6))
    @Test fun smallMeters() = assertEquals("40 m", formatDistance(41.0))
    @Test fun kilometersOneDecimalWithComma() = assertEquals("1,2 km", formatDistance(1234.0))
    @Test fun nearlyOneKmShowsKm() = assertEquals("1,0 km", formatDistance(995.0))
    @Test fun tenKmOrMoreNoDecimals() = assertEquals("12 km", formatDistance(12345.0))
    @Test fun underAMinute() = assertEquals("< 1 min", formatDuration(30.0))
    @Test fun minutes() = assertEquals("4 min", formatDuration(240.0))
    @Test fun hoursAndMinutes() = assertEquals("1 h 05 min", formatDuration(3900.0))
}

class EtaFormatTest {
    @Test fun underAMinuteHasNoTilde() = assertEquals("< 1 min", formatEta(30.0))
    @Test fun minutesAreApproximate() = assertEquals("~4 min", formatEta(240.0))
    @Test fun hoursAreApproximate() = assertEquals("~1 h 05 min", formatEta(3900.0))
}
