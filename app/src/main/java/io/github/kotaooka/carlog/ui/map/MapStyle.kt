package io.github.kotaooka.carlog.ui.map

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import io.github.kotaooka.carlog.domain.drive.GeoPoint
import io.github.kotaooka.carlog.ui.theme.CarColors

const val MAP_CREDIT = "OpenFreeMap © OpenMapTiles © OpenStreetMap"

private fun Color.hex() = "#%06X".format(toArgb() and 0xFFFFFF)

private fun width(vararg stops: Pair<Int, Double>) =
    """["interpolate",["exponential",1.5],["zoom"],${stops.joinToString(",") { "${it.first},${it.second}" }}]"""

private fun road(id: String, classes: String, color: String, width: String, minZoom: Int) =
    """{"id":"$id","type":"line","source":"m","source-layer":"transportation","minzoom":$minZoom,
"filter":["all",["in",["get","class"],["literal",[$classes]]],["!=",["get","brunnel"],"tunnel"]],
"layout":{"line-cap":"round","line-join":"round"},"paint":{"line-color":"$color","line-width":$width}}"""

private fun label(id: String, layer: String, filter: String, size: String, color: String, halo: String, minZoom: Double, maxZoom: Double, line: Boolean = false) =
    """{"id":"$id","type":"symbol","source":"m","source-layer":"$layer","minzoom":$minZoom,"maxzoom":$maxZoom,"filter":$filter,
"layout":{"text-field":["coalesce",["get","name:ja"],["get","name"]],"text-font":["Noto Sans Regular"],"text-size":$size,"text-max-width":7${if (line) ""","symbol-placement":"line"""" else ""}},
"paint":{"text-color":"$color","text-halo-color":"$halo","text-halo-width":1.4}}"""

private fun line(id: String, color: String, width: Double) =
    """{"id":"$id","type":"line","source":"route","filter":["==",["geometry-type"],"LineString"],"layout":{"line-cap":"round","line-join":"round"},"paint":{"line-color":"$color","line-width":$width}}"""

private fun dot(id: String, kind: String, radius: Double, fill: String, stroke: String, width: Double) =
    """{"id":"$id","type":"circle","source":"route","filter":["==",["get","k"],"$kind"],"paint":{"circle-radius":$radius,"circle-color":"$fill","circle-stroke-color":"$stroke","circle-stroke-width":$width}}"""

private fun routeSource(route: List<GeoPoint>): String {
    fun at(p: GeoPoint) = "[${p.lon},${p.lat}]"
    fun point(p: GeoPoint, kind: String) = """{"type":"Feature","properties":{"k":"$kind"},"geometry":{"type":"Point","coordinates":${at(p)}}}"""
    val path = """{"type":"Feature","properties":{},"geometry":{"type":"LineString","coordinates":[${route.joinToString(",", transform = ::at)}]}}"""
    return """{"type":"geojson","data":{"type":"FeatureCollection","features":[$path,${point(route.first(), "start")},${point(route.last(), "end")}]}}"""
}

private fun roadsSource(roads: List<List<GeoPoint>>) = buildString {
    append("""{"type":"geojson","data":{"type":"FeatureCollection","features":[""")
    roads.forEachIndexed { i, road ->
        if (i > 0) append(',')
        append("""{"type":"Feature","properties":{},"geometry":{"type":"LineString","coordinates":[""")
        road.forEachIndexed { j, p ->
            if (j > 0) append(',')
            append('[').append(Math.round(p.lon * 1e5) / 1e5).append(',').append(Math.round(p.lat * 1e5) / 1e5).append(']')
        }
        append("]}}")
    }
    append("]}}")
}

fun mapStyle(c: CarColors, route: List<GeoPoint> = emptyList(), roads: List<List<GeoPoint>> = emptyList()): String {
    val major = "\"motorway\",\"trunk\",\"primary\""
    val middle = "\"secondary\",\"tertiary\""
    val minor = "\"minor\",\"service\",\"unclassified\",\"residential\""
    val building = lerp(c.land, if (c.dark) Color.White else Color.Black, if (c.dark) 0.035f else 0.03f).hex()
    val rail = lerp(c.land, c.lead, 0.45f).hex()
    val text = c.sub.hex()
    val halo = c.land.hex()
    val layers = listOf(
        """{"id":"land","type":"background","paint":{"background-color":"${c.land.hex()}"}}""",
        """{"id":"green","type":"fill","source":"m","source-layer":"landcover","filter":["in",["get","class"],["literal",["wood","grass","farmland"]]],"paint":{"fill-color":"${c.park.hex()}","fill-opacity":0.7}}""",
        """{"id":"park","type":"fill","source":"m","source-layer":"park","paint":{"fill-color":"${c.park.hex()}"}}""",
        """{"id":"water","type":"fill","source":"m","source-layer":"water","filter":["!=",["get","brunnel"],"tunnel"],"paint":{"fill-color":"${c.water.hex()}"}}""",
        """{"id":"river","type":"line","source":"m","source-layer":"waterway","paint":{"line-color":"${c.water.hex()}","line-width":${width(9 to 0.6, 14 to 2.0, 18 to 9.0)}}}""",
        """{"id":"building","type":"fill","source":"m","source-layer":"building","minzoom":14,"paint":{"fill-color":"$building"}}""",
        """{"id":"rail","type":"line","source":"m","source-layer":"transportation","minzoom":11,"filter":["==",["get","class"],"rail"],"paint":{"line-color":"$rail","line-width":${width(11 to 0.6, 16 to 2.0)}}}""",
        road("minor-edge", minor, c.roadCasing.hex(), width(13 to 0.6, 16 to 7.0, 18 to 20.0), 14),
        road("middle-edge", middle, c.roadCasing.hex(), width(10 to 0.8, 14 to 5.2, 18 to 30.0), 11),
        road("major-edge", major, c.roadCasing.hex(), width(6 to 0.8, 10 to 2.6, 14 to 8.4, 18 to 40.0), 7),
        road("minor", minor, c.roadMinor.hex(), width(12 to 0.4, 16 to 5.6, 18 to 17.0), 12),
        road("middle", middle, c.roadMajor.hex(), width(9 to 0.5, 14 to 4.0, 18 to 26.0), 9),
        road("major", major, c.roadMajor.hex(), width(5 to 0.5, 10 to 1.8, 14 to 6.6, 18 to 35.0), 5),
        label("road-name", "transportation_name", """["in",["get","class"],["literal",[$major,$middle]]]""", "11", text, halo, 14.0, 16.0, line = true),
        label("station", "poi", """["all",["==",["get","class"],"railway"],["==",["get","subclass"],"station"]]""", "11.5", text, halo, 13.0, 16.0),
        label("town", "place", """["in",["get","class"],["literal",["suburb","quarter","neighbourhood","village"]]]""", "12", text, halo, 11.5, 15.5),
        label("city", "place", """["in",["get","class"],["literal",["city","town"]]]""", "14", c.ink.hex(), halo, 5.0, 13.0),
    ) + (
        if (roads.isEmpty()) emptyList() else listOf(
            """{"id":"roads","type":"line","source":"roads","layout":{"line-cap":"round","line-join":"round"},"paint":{"line-color":"${c.accent.hex()}","line-opacity":0.55,"line-width":${width(6 to 1.8, 12 to 3.0, 16 to 7.0)}}}""",
        )
    ) + if (route.size < 2) emptyList() else listOf(
        line("route-edge", c.bg.hex(), 8.5),
        line("route-line", c.accent.hex(), 5.0),
        dot("route-start", "start", 5.0, c.surface.hex(), c.accent.hex(), 4.0),
        dot("route-end", "end", 6.5, c.ink.hex(), c.surface.hex(), 2.5),
    )
    val extra = if (route.size >= 2) ""","route":${routeSource(route)}""" else if (roads.isNotEmpty()) ""","roads":${roadsSource(roads)}""" else ""
    return """{"version":8,"glyphs":"https://tiles.openfreemap.org/fonts/{fontstack}/{range}.pbf",
"sources":{"m":{"type":"vector","url":"https://tiles.openfreemap.org/planet"}$extra},"layers":[${layers.joinToString(",")}]}"""
}
