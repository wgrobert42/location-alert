package com.miparada.core

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MapStyleTest {
    private fun parse(dark: Boolean): JsonObject = Json.parseToJsonElement(MapStyle.build(dark)).jsonObject

    private fun layers(style: JsonObject) = style["layers"]!!.jsonArray.map { it.jsonObject }

    @Test
    fun bothThemesAreValidJsonWithVersion8() {
        for (dark in listOf(false, true)) assertEquals("8", parse(dark)["version"]!!.jsonPrimitive.content)
    }

    @Test
    fun everyLayerUsesADeclaredSource() {
        for (dark in listOf(false, true)) {
            val style = parse(dark)
            val sources = style["sources"]!!.jsonObject.keys
            for (layer in layers(style)) {
                val src = layer["source"]?.jsonPrimitive?.content ?: continue
                assertTrue("layer ${layer["id"]} uses unknown source $src", src in sources)
            }
        }
    }

    @Test
    fun layerIdsAreUnique() {
        val ids = layers(parse(false)).map { it["id"]!!.jsonPrimitive.content }
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun usesFreeOpenFreeMapTiles() {
        val style = parse(false)
        val omt = style["sources"]!!.jsonObject["openmaptiles"]!!.jsonObject
        assertEquals("https://tiles.openfreemap.org/planet", omt["url"]!!.jsonPrimitive.content)
        assertTrue(style["glyphs"]!!.jsonPrimitive.content.startsWith("https://tiles.openfreemap.org/fonts/"))
    }

    @Test
    fun busStopsAreDrawnAndQueryable() {
        val layer = layers(parse(false)).first { it["id"]!!.jsonPrimitive.content == MapStyle.BUS_STOP_LAYER }
        assertEquals("poi", layer["source-layer"]!!.jsonPrimitive.content)
    }

    @Test
    fun overlaysAreOnTopInOrder() {
        val ids = layers(parse(false)).map { it["id"]!!.jsonPrimitive.content }
        val tail = ids.takeLast(8)
        assertEquals(
            listOf("radius-fill", "radius-line", "route-line", "dest-dot", "dest-center", "user-halo", "user-dot", MapStyle.BUS_LAYER),
            tail,
        )
    }

    @Test
    fun busLayerIsLastAndHidden() {
        val bus = layers(parse(true)).last()
        assertEquals(MapStyle.BUS_LAYER, bus["id"]!!.jsonPrimitive.content)
        assertEquals("symbol", bus["type"]!!.jsonPrimitive.content)
        assertEquals(MapStyle.SOURCE_USER, bus["source"]!!.jsonPrimitive.content)
        val layout = bus["layout"]!!.jsonObject
        assertEquals(MapStyle.BUS_IMAGE, layout["icon-image"]!!.jsonPrimitive.content)
        assertEquals("none", layout["visibility"]!!.jsonPrimitive.content)
    }

    @Test
    fun darkAndLightBackgroundsDiffer() {
        fun bg(dark: Boolean) = layers(parse(dark)).first()["paint"]!!.jsonObject["background-color"]!!.jsonPrimitive.content
        assertNotEquals(bg(false), bg(true))
    }
}
