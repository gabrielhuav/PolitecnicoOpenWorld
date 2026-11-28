package ovh.gabrielhuav.pow.features.map_exterior.ui.iso

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.hypot
import ovh.gabrielhuav.pow.domain.models.map.IsoProjection
import ovh.gabrielhuav.pow.domain.models.map.MapNode
import ovh.gabrielhuav.pow.domain.models.map.MapWay

// Detalles de calle de la vista isométrica: banqueta, línea central discontinua y cruces peatonales en las esquinas.
// Todo se arma una vez al hornear (no hay asignaciones por cuadro). Ver README for IAS/MUNDO/04_MAP_EXTERIOR.md.

internal val ISO_SIDEWALK = Color(0xFFB6B2A6)
internal val ISO_CENTER_LINE = Color(0xB3E8DDA2)
internal val ISO_CROSSWALK = Color(0xCCEDEBE3)

/** Ancho de banqueta a cada lado del asfalto (m), el trazo de la línea central y la cebra del cruce. */
internal const val ISO_SIDEWALK_EXTRA_M = 3.4
private const val CENTER_LINE_WIDTH_M = 0.16f
private const val CENTER_DASH_ON_M = 2.2f
private const val CENTER_DASH_OFF_M = 3.0f
private const val CROSSING_OFFSET_M = 5.2
private const val CROSSING_HALF_SPAN_M = 2.5
private const val CROSSING_BAND_M = 2.2f
private const val CROSSING_STRIPE_M = 0.55f
private const val MIN_APPROACH_M = 18.0
private const val MAX_CROSSINGS = 400
private const val METERS_PER_DEG_LAT = 111_320.0
private const val METERS_PER_DEG_LON = 104_800.0

internal class IsoCrossing(val path: Path, val bounds: Rect)

internal fun isoCenterLineStroke(ppm: Float) = Stroke(
    width = CENTER_LINE_WIDTH_M * ppm, cap = StrokeCap.Butt,
    pathEffect = PathEffect.dashPathEffect(floatArrayOf(CENTER_DASH_ON_M * ppm, CENTER_DASH_OFF_M * ppm)),
)

internal fun isoCrossingStroke(ppm: Float) = Stroke(
    width = CROSSING_BAND_M * ppm, cap = StrokeCap.Butt,
    pathEffect = PathEffect.dashPathEffect(floatArrayOf(CROSSING_STRIPE_M * ppm, CROSSING_STRIPE_M * ppm)),
)

/** Nodos de calles para coches donde se juntan al menos 3 tramos: ahí van los cruces peatonales. */
internal fun isoIntersectionNodes(roads: List<MapWay>): Set<Long> {
    val ways = HashMap<Long, Int>()
    for (road in roads) {
        if (!road.isForCars || road.nodes.size < 2) continue
        for (node in road.nodes.distinctBy { it.id }) ways[node.id] = (ways[node.id] ?: 0) + 1
    }
    return ways.filterValues { it >= 3 }.keys
}

/** Una cebra a [CROSSING_OFFSET_M] del cruce por cada tramo que llega, si el tramo mide lo suficiente. */
internal fun isoCrossings(roads: List<MapWay>, projection: IsoProjection): List<IsoCrossing> {
    val junctions = isoIntersectionNodes(roads)
    if (junctions.isEmpty()) return emptyList()
    val out = ArrayList<IsoCrossing>()
    for (road in roads) {
        if (!road.isForCars) continue
        val nodes = road.nodes
        for (k in nodes.indices) {
            val node = nodes[k]
            if (node.id !in junctions) continue
            if (k > 0) addCrossing(out, node, nodes[k - 1], projection)
            if (k < nodes.size - 1) addCrossing(out, node, nodes[k + 1], projection)
            if (out.size >= MAX_CROSSINGS) return out
        }
    }
    return out
}

private fun addCrossing(out: MutableList<IsoCrossing>, node: MapNode, toward: MapNode, projection: IsoProjection) {
    val east = (toward.lon - node.lon) * METERS_PER_DEG_LON
    val north = (toward.lat - node.lat) * METERS_PER_DEG_LAT
    val length = hypot(east, north)
    if (length < MIN_APPROACH_M) return
    val ue = east / length
    val un = north / length
    val cLat = node.lat + un * CROSSING_OFFSET_M / METERS_PER_DEG_LAT
    val cLon = node.lon + ue * CROSSING_OFFSET_M / METERS_PER_DEG_LON
    val dLat = ue * CROSSING_HALF_SPAN_M / METERS_PER_DEG_LAT
    val dLon = -un * CROSSING_HALF_SPAN_M / METERS_PER_DEG_LON
    val x0 = projection.projectX(cLat - dLat, cLon - dLon).toFloat()
    val y0 = projection.projectY(cLat - dLat, cLon - dLon).toFloat()
    val x1 = projection.projectX(cLat + dLat, cLon + dLon).toFloat()
    val y1 = projection.projectY(cLat + dLat, cLon + dLon).toFloat()
    val path = Path().apply { moveTo(x0, y0); lineTo(x1, y1) }
    out.add(IsoCrossing(path, Rect(minOf(x0, x1), minOf(y0, y1), maxOf(x0, x1), maxOf(y0, y1))))
}

private const val CHUNK_METERS = 70.0

/**
 * Parte la calle en tramos de ~[CHUNK_METERS] (cada uno empieza donde acabó el anterior): así el recorte por pantalla
 * descarta los tramos lejanos y no se vuelve a trazar toda la calle (ni su discontinua) en cada cuadro.
 */
internal fun isoRoadChunks(road: MapWay, projection: IsoProjection): List<Path> {
    val limit = CHUNK_METERS * projection.pixelsPerMeter
    val out = ArrayList<Path>()
    var path = Path()
    var acc = 0.0
    var px = 0f
    var py = 0f
    for ((i, node) in road.nodes.withIndex()) {
        val x = projection.projectX(node.lat, node.lon).toFloat()
        val y = projection.projectY(node.lat, node.lon).toFloat()
        if (i == 0) {
            path.moveTo(x, y)
        } else {
            path.lineTo(x, y)
            acc += hypot((x - px).toDouble(), (y - py).toDouble())
            if (acc >= limit && i < road.nodes.size - 1) {
                out.add(path)
                path = Path().apply { moveTo(x, y) }
                acc = 0.0
            }
        }
        px = x
        py = y
    }
    out.add(path)
    return out
}
