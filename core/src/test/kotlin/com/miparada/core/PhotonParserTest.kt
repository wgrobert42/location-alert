package com.miparada.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PhotonParserTest {
    @Test
    fun searchUrlEncodesQueryAndBiasesToPosition() {
        assertEquals(
            "https://photon.komoot.io/api/?q=Calle+Mayor+5&limit=8&lat=40.416900&lon=-3.703500",
            photonSearchUrl("Calle Mayor 5", LatLon(40.4169, -3.7035)),
        )
    }

    @Test
    fun searchUrlWithoutPosition() {
        assertEquals("https://photon.komoot.io/api/?q=Atocha&limit=8", photonSearchUrl("Atocha", null))
    }

    @Test
    fun reverseUrl() {
        assertEquals(
            "https://photon.komoot.io/reverse?lat=40.416900&lon=-3.703500",
            photonReverseUrl(LatLon(40.4169, -3.7035)),
        )
    }

    private val fixture = """
        {"type":"FeatureCollection","features":[
          {"type":"Feature","geometry":{"type":"Point","coordinates":[-3.6930,40.4193]},
           "properties":{"osm_key":"highway","osm_value":"bus_stop","name":"Cibeles",
             "street":"Paseo del Prado","city":"Madrid","country":"España"}},
          {"type":"Feature","geometry":{"type":"Point","coordinates":[2.1734,41.3851]},
           "properties":{"osm_key":"building","street":"Carrer de Pelai","housenumber":"12",
             "city":"Barcelona","country":"España"}}
        ]}
    """.trimIndent()

    @Test
    fun parsesNamedPlace() {
        val p = parsePhoton(fixture)[0]
        assertEquals("Cibeles", p.name)
        assertEquals("Paseo del Prado, Madrid, España", p.address)
        assertEquals(40.4193, p.lat, 1e-9)
        assertEquals(-3.6930, p.lon, 1e-9)
    }

    @Test
    fun addressOnlyPlaceIsNamedByStreet() {
        val p = parsePhoton(fixture)[1]
        assertEquals("Carrer de Pelai 12", p.name)
        assertEquals("Barcelona, España", p.address)
    }

    @Test
    fun badJsonGivesNoResults() {
        assertTrue(parsePhoton("<html>oops</html>").isEmpty())
        assertTrue(parsePhoton("""{"features":[{"geometry":null}]}""").isEmpty())
    }
}
