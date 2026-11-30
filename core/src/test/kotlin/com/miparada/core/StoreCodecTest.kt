package com.miparada.core

import org.junit.Assert.assertEquals
import org.junit.Test

class StoreCodecTest {
    private val stop = Place("Parada Cibeles", "Plaza de Cibeles, Madrid", 40.4193, -3.6930)

    @Test
    fun roundTrip() {
        val data = AppData(
            favorites = listOf(Favorite("f1", "Casa", "home", stop)),
            trips = listOf(TripRecord("t1", "Calle Mayor", stop, 1_000, 2_000, 3_400.0, TripStatus.COMPLETED, "Casa")),
            settings = Settings(name = "Alex", defaultRadiusM = 500, preAlert = false, vibrateWhenSilent = false, theme = "dark"),
            active = ActiveTrip(stop, 400, 5_000, "Sol", null),
        )
        assertEquals(data, StoreCodec.decode(StoreCodec.encode(data)))
    }

    @Test
    fun corruptJsonFallsBackToEmpty() {
        assertEquals(AppData(), StoreCodec.decode("{not json"))
        assertEquals(AppData(), StoreCodec.decode(null))
        assertEquals(AppData(), StoreCodec.decode(""))
    }

    @Test
    fun unknownFieldsAreIgnored() {
        val data = StoreCodec.decode("""{"settings":{"name":"Ana","futureFlag":true},"x":1}""")
        assertEquals("Ana", data.settings.name)
        assertEquals(400, data.settings.defaultRadiusM)
    }
}
