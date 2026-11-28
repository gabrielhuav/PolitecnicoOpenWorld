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

internal val ISO_CURB = Color(0xFFD4D0C4)
internal const val ISO_CURB_EXTRA_M = 1.9
private val POLE_COLOR = Color(0xFF3A3F44)
private val LAMP_COLOR = Color(0xFFF2E3A8)
private val BENCH_COLOR = Color(0xFF6B4E34)
private const val PROP_SPACING_M = 38.0
private const val PROP_SIDE_OFFSET_M = 4.4
private const val MAX_PROPS = 900
private const val POLE_HEIGHT_M = 5.0f
private const val BENCH_EVERY = 4

/** Mobiliario de banqueta: [kind] 0 = poste de luz, 1 = banca. (x, y) es la base, en píxeles del mundo horneado. */
internal class IsoProp(val x: Float, val y: Float, val kind: Int)

/** Postes (y alguna banca) cada ~[PROP_SPACING_M] a un lado de las calles para coches, alternando de lado. */
internal fun isoStreetProps(roads: List<MapWay>, projection: IsoProjection): List<IsoProp> {
    val out = ArrayList<IsoProp>()
    var count = 0
    for (road in roads) {
        if (!road.isForCars || road.nodes.size < 2) continue
        var carry = PROP_SPACING_M / 2
        var side = if (road.id % 2L == 0L) 1.0 else -1.0
        for (k in 0 until road.nodes.size - 1) {
            val a = road.nodes[k]
            val b = road.nodes[k + 1]
            val east = (b.lon - a.lon) * METERS_PER_DEG_LON
            val north = (b.lat - a.lat) * METERS_PER_DEG_LAT
            val length = hypot(east, north)
            if (length < 1.0) continue
            val ue = east / length
            val un = north / length
            var d = carry
            while (d < length) {
                val lat = a.lat + un * d / METERS_PER_DEG_LAT + ue * side * PROP_SIDE_OFFSET_M / METERS_PER_DEG_LAT
                val lon = a.lon + ue * d / METERS_PER_DEG_LON - un * side * PROP_SIDE_OFFSET_M / METERS_PER_DEG_LON
                val kind = if (count % BENCH_EVERY == BENCH_EVERY - 1) 1 else 0
                out.add(IsoProp(projection.projectX(lat, lon).toFloat(), projection.projectY(lat, lon).toFloat(), kind))
                count++
                if (out.size >= MAX_PROPS) return out
                side = -side
                d += PROP_SPACING_M
            }
            carry = d - length
        }
    }
    return out
}

private val MANHOLE = Color(0xFF4A4D4A)
private val MANHOLE_RING = Color(0xFF2B2D2B)
private val STAIN = Color(0x24000000)
private const val MANHOLE_SPACING_M = 63.0
private const val STAIN_SPACING_M = 27.0
private const val MAX_MARKS_TOTAL = 1400

/** Marcas del asfalto sobre el eje de la calle: tapas de alcantarilla (kind 2) y manchas de aceite o parches (kind 3). */
internal fun isoRoadMarks(roads: List<MapWay>, projection: IsoProjection): List<IsoProp> {
    val out = ArrayList<IsoProp>()
    for (road in roads) {
        if (!road.isForCars || road.nodes.size < 2) continue
        var manholeAt = MANHOLE_SPACING_M / 2 + (road.id % 7) * 3.0
        var stainAt = STAIN_SPACING_M / 2 + (road.id % 5) * 2.0
        var walked = 0.0
        for (k in 0 until road.nodes.size - 1) {
            val a = road.nodes[k]
            val b = road.nodes[k + 1]
            val east = (b.lon - a.lon) * METERS_PER_DEG_LON
            val north = (b.lat - a.lat) * METERS_PER_DEG_LAT
            val length = hypot(east, north)
            if (length < 1.0) continue
            val ue = east / length
            val un = north / length
            while (manholeAt < walked + length || stainAt < walked + length) {
                val isManhole = manholeAt <= stainAt
                val at = if (isManhole) manholeAt else stainAt
                val d = at - walked
                val side = if (isManhole) 0.9 else ((at.toInt() % 3) - 1) * 1.1
                val lat = a.lat + un * d / METERS_PER_DEG_LAT + ue * side / METERS_PER_DEG_LAT
                val lon = a.lon + ue * d / METERS_PER_DEG_LON - un * side / METERS_PER_DEG_LON
                out.add(IsoProp(projection.projectX(lat, lon).toFloat(), projection.projectY(lat, lon).toFloat(), if (isManhole) 2 else 3))
                if (out.size >= MAX_MARKS_TOTAL) return out
                if (isManhole) manholeAt += MANHOLE_SPACING_M else stainAt += STAIN_SPACING_M
            }
            walked += length
        }
    }
    return out
}

/** Dibuja una tapa de alcantarilla (kind 2) o una mancha del asfalto (kind 3), aplastadas como el suelo isométrico. */
internal fun androidx.compose.ui.graphics.drawscope.DrawScope.drawIsoMark(prop: IsoProp, ppm: Float) {
    if (prop.kind == 2) {
        val w = 1.0f * ppm
        val h = 0.5f * ppm
        drawOval(MANHOLE_RING, androidx.compose.ui.geometry.Offset(prop.x - w * 0.55f, prop.y - h * 0.55f), androidx.compose.ui.geometry.Size(w * 1.1f, h * 1.1f))
        drawOval(MANHOLE, androidx.compose.ui.geometry.Offset(prop.x - w / 2f, prop.y - h / 2f), androidx.compose.ui.geometry.Size(w, h))
    } else {
        val w = 2.6f * ppm
        val h = 1.3f * ppm
        drawOval(STAIN, androidx.compose.ui.geometry.Offset(prop.x - w / 2f, prop.y - h / 2f), androidx.compose.ui.geometry.Size(w, h))
    }
}

/** Dibuja un poste de luz o una banca (el poste se levanta [POLE_HEIGHT_M] m sobre su base). */
internal fun androidx.compose.ui.graphics.drawscope.DrawScope.drawIsoProp(prop: IsoProp, ppm: Float) {
    if (prop.kind == 0) {
        val h = POLE_HEIGHT_M * ppm
        drawLine(POLE_COLOR, androidx.compose.ui.geometry.Offset(prop.x, prop.y), androidx.compose.ui.geometry.Offset(prop.x, prop.y - h), strokeWidth = 0.22f * ppm)
        drawCircle(LAMP_COLOR, 0.34f * ppm, androidx.compose.ui.geometry.Offset(prop.x, prop.y - h))
    } else {
        val w = 1.6f * ppm
        val d = 0.5f * ppm
        drawRect(BENCH_COLOR, androidx.compose.ui.geometry.Offset(prop.x - w / 2f, prop.y - d), androidx.compose.ui.geometry.Size(w, d))
    }
}
