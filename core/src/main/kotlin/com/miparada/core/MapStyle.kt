package com.miparada.core

/**
 * MapLibre style for the app: Google-Maps-like colors, minimalist (no shops or
 * POI clutter, only transit stops), on free OpenFreeMap vector tiles. Overlay
 * sources (user, dest, route, radius) start empty and are filled at runtime.
 */
object MapStyle {
    const val BUS_STOP_LAYER = "bus-stops"
    const val SOURCE_USER = "user"
    const val SOURCE_DEST = "dest"
    const val SOURCE_ROUTE = "route"
    const val SOURCE_RADIUS = "radius"
    const val BUS_IMAGE = "bus-marker"
    const val BUS_LAYER = "user-bus"
    const val USER_DOT_LAYER = "user-dot"
    const val USER_HALO_LAYER = "user-halo"

    private const val ORANGE = "#FF6A00"

    private class Palette(
        val land: String, val landuse: String, val park: String, val wood: String,
        val water: String, val building: String, val buildingLine: String,
        val minor: String, val minorCase: String, val major: String, val majorCase: String,
        val motorway: String, val motorwayCase: String, val path: String, val rail: String,
        val boundary: String, val roadLabel: String, val placeLabel: String, val minorPlaceLabel: String,
        val halo: String, val transit: String, val waterLabel: String, val user: String,
    )

    private val light = Palette(
        land = "#F5F5F2", landuse = "#EEEEEA", park = "#CDEBD1", wood = "#C3E5C8",
        water = "#A8D3F4", building = "#E7E5E2", buildingLine = "#DAD8D4",
        minor = "#FFFFFF", minorCase = "#E0E0DC", major = "#FFFFFF", majorCase = "#D2D2CD",
        motorway = "#FFE6A1", motorwayCase = "#E9C46A", path = "#D9D9D5", rail = "#CFCFCA",
        boundary = "#B5B5B0", roadLabel = "#5F6368", placeLabel = "#3C4043", minorPlaceLabel = "#80868B",
        halo = "#FFFFFF", transit = "#1A73E8", waterLabel = "#4A7FB5", user = "#1A73E8",
    )

    private val dark = Palette(
        land = "#141619", landuse = "#181A1E", park = "#15241A", wood = "#16271C",
        water = "#0E2236", building = "#1E2125", buildingLine = "#24272C",
        minor = "#2A2D32", minorCase = "#1B1D21", major = "#33373D", majorCase = "#1E2024",
        motorway = "#4A4436", motorwayCase = "#2A2721", path = "#25282C", rail = "#2C2F34",
        boundary = "#3A3D42", roadLabel = "#9AA0A6", placeLabel = "#D0D3D7", minorPlaceLabel = "#8A9097",
        halo = "#141619", transit = "#5B9BFF", waterLabel = "#5C86AD", user = "#4C8DFF",
    )

    private const val EMPTY_GEOJSON = """{"type":"geojson","data":{"type":"FeatureCollection","features":[]}}"""

    private fun classIn(vararg classes: String) =
        """["match",["get","class"],[${classes.joinToString(",") { "\"$it\"" }}],true,false]"""

    private val notTunnel = """["!=",["get","brunnel"],"tunnel"]"""

    private fun width(vararg stops: Pair<Int, Double>) =
        """["interpolate",["exponential",1.5],["zoom"],${stops.joinToString(",") { "${it.first},${it.second}" }}]"""

    private fun road(id: String, filterClasses: Array<String>, color: String, w: String, minzoom: Int) = """
        {"id":"$id","type":"line","source":"openmaptiles","source-layer":"transportation","minzoom":$minzoom,
         "filter":["all",${classIn(*filterClasses)},$notTunnel],
         "layout":{"line-cap":"round","line-join":"round"},
         "paint":{"line-color":"$color","line-width":$w}}"""

    private const val NAME = """["coalesce",["get","name:es"],["get","name"]]"""

    fun build(dark: Boolean): String {
        val p = if (dark) this.dark else light
        val minor = arrayOf("minor", "service", "track")
        val major = arrayOf("primary", "secondary", "tertiary")
        val motorway = arrayOf("motorway", "trunk")
        val layers = listOf(
            """{"id":"background","type":"background","paint":{"background-color":"${p.land}"}}""",
            """{"id":"landuse","type":"fill","source":"openmaptiles","source-layer":"landuse",
                "filter":${classIn("residential", "commercial", "industrial", "retail")},
                "paint":{"fill-color":"${p.landuse}"}}""",
            """{"id":"park","type":"fill","source":"openmaptiles","source-layer":"park",
                "paint":{"fill-color":"${p.park}"}}""",
            """{"id":"landcover","type":"fill","source":"openmaptiles","source-layer":"landcover",
                "filter":${classIn("grass", "wood")},
                "paint":{"fill-color":["match",["get","class"],"wood","${p.wood}","${p.park}"]}}""",
            """{"id":"landuse-green","type":"fill","source":"openmaptiles","source-layer":"landuse",
                "filter":${classIn("cemetery", "pitch", "playground")},
                "paint":{"fill-color":"${p.park}","fill-opacity":0.7}}""",
            """{"id":"water","type":"fill","source":"openmaptiles","source-layer":"water",
                "paint":{"fill-color":"${p.water}"}}""",
            """{"id":"waterway","type":"line","source":"openmaptiles","source-layer":"waterway",
                "paint":{"line-color":"${p.water}","line-width":${width(10 to 0.5, 16 to 3.0)}}}""",
            """{"id":"building","type":"fill","source":"openmaptiles","source-layer":"building","minzoom":15,
                "paint":{"fill-color":"${p.building}","fill-outline-color":"${p.buildingLine}",
                         "fill-opacity":["interpolate",["linear"],["zoom"],15,0,16,1]}}""",
            """{"id":"path","type":"line","source":"openmaptiles","source-layer":"transportation","minzoom":15,
                "filter":["all",${classIn("path")},$notTunnel],
                "paint":{"line-color":"${p.path}","line-width":1,"line-dasharray":[2,1.5]}}""",
            """{"id":"rail","type":"line","source":"openmaptiles","source-layer":"transportation","minzoom":12,
                "filter":["all",${classIn("rail", "transit")},$notTunnel],
                "paint":{"line-color":"${p.rail}","line-width":${width(12 to 1.0, 18 to 3.0)}}}""",
            road("road-minor-case", minor, p.minorCase, width(13 to 1.5, 16 to 9.0, 18 to 24.0), 13),
            road("road-major-case", major, p.majorCase, width(8 to 1.0, 12 to 4.0, 16 to 15.0, 18 to 32.0), 8),
            road("road-motorway-case", motorway, p.motorwayCase, width(6 to 1.0, 12 to 5.0, 16 to 17.0, 18 to 34.0), 6),
            road("road-minor", minor, p.minor, width(13 to 0.8, 16 to 7.0, 18 to 21.0), 13),
            road("road-major", major, p.major, width(8 to 0.5, 12 to 2.5, 16 to 12.5, 18 to 28.0), 8),
            road("road-motorway", motorway, p.motorway, width(6 to 0.6, 12 to 3.5, 16 to 14.0, 18 to 30.0), 6),
            """{"id":"boundary-country","type":"line","source":"openmaptiles","source-layer":"boundary",
                "filter":["all",["==",["get","admin_level"],2],["!=",["get","maritime"],1]],
                "paint":{"line-color":"${p.boundary}","line-width":1,"line-dasharray":[3,2]}}""",
            """{"id":"water-name","type":"symbol","source":"openmaptiles","source-layer":"water_name","minzoom":12,
                "layout":{"text-field":$NAME,"text-font":["Noto Sans Italic"],"text-size":12},
                "paint":{"text-color":"${p.waterLabel}","text-halo-color":"${p.halo}","text-halo-width":1.2}}""",
            """{"id":"road-label","type":"symbol","source":"openmaptiles","source-layer":"transportation_name","minzoom":13,
                "filter":${classIn("motorway", "trunk", "primary", "secondary", "tertiary", "minor")},
                "layout":{"symbol-placement":"line","text-field":$NAME,"text-font":["Noto Sans Regular"],
                          "text-size":["interpolate",["linear"],["zoom"],13,10,17,13]},
                "paint":{"text-color":"${p.roadLabel}","text-halo-color":"${p.halo}","text-halo-width":1.5}}""",
            """{"id":"rail-stations","type":"circle","source":"openmaptiles","source-layer":"poi","minzoom":13,
                "filter":${classIn("railway")},
                "paint":{"circle-radius":["interpolate",["linear"],["zoom"],13,3,18,7],"circle-color":"${p.transit}",
                         "circle-stroke-color":"${p.halo}","circle-stroke-width":1.5}}""",
            """{"id":"$BUS_STOP_LAYER","type":"circle","source":"openmaptiles","source-layer":"poi","minzoom":15,
                "filter":${classIn("bus")},
                "paint":{"circle-radius":["interpolate",["linear"],["zoom"],15,3.5,18,7],"circle-color":"${p.transit}",
                         "circle-stroke-color":"${p.halo}","circle-stroke-width":1.5}}""",
            """{"id":"transit-label","type":"symbol","source":"openmaptiles","source-layer":"poi","minzoom":16,
                "filter":${classIn("bus", "railway")},
                "layout":{"text-field":$NAME,"text-font":["Noto Sans Regular"],"text-size":11,
                          "text-offset":[0,1.0],"text-anchor":"top","text-optional":true,"text-max-width":8},
                "paint":{"text-color":"${p.transit}","text-halo-color":"${p.halo}","text-halo-width":1.5}}""",
            """{"id":"place-minor","type":"symbol","source":"openmaptiles","source-layer":"place","minzoom":12,
                "filter":${classIn("suburb", "quarter", "neighbourhood", "village", "hamlet")},
                "layout":{"text-field":$NAME,"text-font":["Noto Sans Regular"],
                          "text-size":["interpolate",["linear"],["zoom"],12,11,16,13],"text-max-width":8},
                "paint":{"text-color":"${p.minorPlaceLabel}","text-halo-color":"${p.halo}","text-halo-width":1.5}}""",
            """{"id":"place-major","type":"symbol","source":"openmaptiles","source-layer":"place",
                "filter":${classIn("city", "town")},
                "layout":{"text-field":$NAME,"text-font":["Noto Sans Bold"],
                          "text-size":["interpolate",["linear"],["zoom"],4,11,8,14,12,17],"text-max-width":8},
                "paint":{"text-color":"${p.placeLabel}","text-halo-color":"${p.halo}","text-halo-width":1.5}}""",
            """{"id":"radius-fill","type":"fill","source":"$SOURCE_RADIUS",
                "paint":{"fill-color":"$ORANGE","fill-opacity":0.10}}""",
            """{"id":"radius-line","type":"line","source":"$SOURCE_RADIUS",
                "paint":{"line-color":"$ORANGE","line-width":1.5,"line-opacity":0.6}}""",
            """{"id":"route-line","type":"line","source":"$SOURCE_ROUTE","layout":{"line-cap":"round"},
                "paint":{"line-color":"$ORANGE","line-width":3.5,"line-opacity":0.9,"line-dasharray":[1.2,1.4]}}""",
            """{"id":"dest-dot","type":"circle","source":"$SOURCE_DEST",
                "paint":{"circle-radius":10,"circle-color":"$ORANGE","circle-stroke-color":"#FFFFFF","circle-stroke-width":3}}""",
            """{"id":"dest-center","type":"circle","source":"$SOURCE_DEST",
                "paint":{"circle-radius":3.5,"circle-color":"#FFFFFF"}}""",
            """{"id":"$USER_HALO_LAYER","type":"circle","source":"$SOURCE_USER",
                "paint":{"circle-radius":18,"circle-color":"${p.user}","circle-opacity":0.18}}""",
            """{"id":"$USER_DOT_LAYER","type":"circle","source":"$SOURCE_USER",
                "paint":{"circle-radius":7,"circle-color":"${p.user}","circle-stroke-color":"#FFFFFF","circle-stroke-width":2.5}}""",
            """{"id":"$BUS_LAYER","type":"symbol","source":"$SOURCE_USER",
                "layout":{"icon-image":"$BUS_IMAGE","icon-allow-overlap":true,"icon-ignore-placement":true,
                          "icon-size":1,"visibility":"none"}}""",
        )
        return """
            {"version":8,"name":"Mi Parada ${if (dark) "oscuro" else "claro"}",
             "glyphs":"https://tiles.openfreemap.org/fonts/{fontstack}/{range}.pbf",
             "sources":{
               "openmaptiles":{"type":"vector","url":"https://tiles.openfreemap.org/planet"},
               "$SOURCE_RADIUS":$EMPTY_GEOJSON,"$SOURCE_ROUTE":$EMPTY_GEOJSON,
               "$SOURCE_DEST":$EMPTY_GEOJSON,"$SOURCE_USER":$EMPTY_GEOJSON},
             "layers":[${layers.joinToString(",")}]}
        """.trimIndent()
    }
}
