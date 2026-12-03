package ovh.gabrielhuav.pow.features.map_exterior.ui.iso

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import ovh.gabrielhuav.pow.domain.models.geo.GeoPoint
import ovh.gabrielhuav.pow.domain.models.map.CampusFootprint
import ovh.gabrielhuav.pow.domain.models.map.FootprintKind
import ovh.gabrielhuav.pow.domain.models.map.IsoProjection
import ovh.gabrielhuav.pow.domain.models.map.isoPointInPolygon

// Árboles procedurales de los parques de la vista isométrica: el mapa no trae árboles como dato, así que cada parque se
// rellena con una rejilla de ~9 m con jitter y un hash estable por id decide dónde va uno. Solo se dibujan (sin colisión).

/** Un árbol: base (x, y) en píxeles del mundo horneado, tamaño relativo 0..1 y tono de follaje. */
internal class IsoTree(val x: Float, val y: Float, val size: Float, val tone: Int, val depth: Double)

private const val GRID_M = 9.0
private const val KEEP_PERCENT = 38
private const val MAX_TREES_PER_PARK = 60
private const val MAX_TREES = 400
private const val METERS_PER_DEG_LAT = 111_320.0
private const val METERS_PER_DEG_LON = 104_800.0
private val TRUNK = Color(0xFF4A3A2A)
private val FOLIAGE = arrayOf(Color(0xFF3F6B45), Color(0xFF4C7A48), Color(0xFF365F40))
private val FOLIAGE_LIGHT = Color(0x3379A86A)
private val TREE_SHADOW = Color(0x33101510)

internal fun isoTrees(footprints: List<CampusFootprint>, projection: IsoProjection): List<IsoTree> {
    val out = ArrayList<IsoTree>()
    for (park in footprints) {
        if (park.kind != FootprintKind.PARK || park.points.size < 3) continue
        val xs = FloatArray(park.points.size) { projection.projectX(park.points[it].latitude, park.points[it].longitude).toFloat() }
        val ys = FloatArray(park.points.size) { projection.projectY(park.points[it].latitude, park.points[it].longitude).toFloat() }
        var minLat = Double.POSITIVE_INFINITY; var maxLat = Double.NEGATIVE_INFINITY
        var minLon = Double.POSITIVE_INFINITY; var maxLon = Double.NEGATIVE_INFINITY
        for (p in park.points) {
            minLat = minOf(minLat, p.latitude); maxLat = maxOf(maxLat, p.latitude)
            minLon = minOf(minLon, p.longitude); maxLon = maxOf(maxLon, p.longitude)
        }
        val stepLat = GRID_M / METERS_PER_DEG_LAT
        val stepLon = GRID_M / METERS_PER_DEG_LON
        var inPark = 0
        var iy = 0
        var lat = minLat + stepLat / 2
        while (lat < maxLat && inPark < MAX_TREES_PER_PARK) {
            var ix = 0
            var lon = minLon + stepLon / 2
            while (lon < maxLon && inPark < MAX_TREES_PER_PARK) {
                val h = isoStyleHash(park.id * 1_000_003L + iy * 4099L + ix)
                if (h % 100 < KEEP_PERCENT) {
                    val jLat = lat + (((h ushr 8) and 255) / 255.0 - 0.5) * stepLat * 0.8
                    val jLon = lon + (((h ushr 16) and 255) / 255.0 - 0.5) * stepLon * 0.8
                    val px = projection.projectX(jLat, jLon).toFloat()
                    val py = projection.projectY(jLat, jLon).toFloat()
                    if (isoPointInPolygon(px, py, xs, ys)) {
                        out.add(IsoTree(px, py, 0.7f + (h % 7) / 14f, h % FOLIAGE.size, projection.depth(GeoPoint(jLat, jLon))))
                        inPark++
                        if (out.size >= MAX_TREES) return out.sortedByDescending { it.depth }
                    }
                }
                lon += stepLon; ix++
            }
            lat += stepLat; iy++
        }
    }
    return out.sortedByDescending { it.depth }
}

/**
 * Dibuja, desde [from], los árboles (ordenados de lejos a cerca) más lejanos que [depth] y devuelve el índice siguiente:
 * así se intercalan con los actores y los edificios según su profundidad y un jugador queda delante o detrás del tronco.
 */
internal fun DrawScope.drawIsoTreesBehind(
    trees: List<IsoTree>, from: Int, depth: Double, ppm: Float, left: Float, top: Float, right: Float, bottom: Float,
): Int {
    var i = from
    while (i < trees.size && trees[i].depth > depth) {
        val t = trees[i++]
        if (t.x >= left - 40f && t.x <= right + 40f && t.y >= top - 40f && t.y <= bottom + 60f) drawIsoTree(t, ppm)
    }
    return i
}

/** Sombra, tronco y copa (dos óvalos con un reflejo arriba a la izquierda). */
internal fun DrawScope.drawIsoTree(tree: IsoTree, ppm: Float) {
    val s = tree.size
    val crownW = 4.2f * ppm * s
    val crownH = 3.2f * ppm * s
    val trunkH = 2.4f * ppm * s
    drawOval(TREE_SHADOW, Offset(tree.x - crownW * 0.45f, tree.y - crownH * 0.2f), Size(crownW * 1.05f, crownH * 0.5f))
    drawLine(TRUNK, Offset(tree.x, tree.y), Offset(tree.x, tree.y - trunkH), strokeWidth = 0.45f * ppm * s)
    val top = tree.y - trunkH - crownH * 0.55f
    drawOval(FOLIAGE[tree.tone], Offset(tree.x - crownW / 2f, top), Size(crownW, crownH))
    drawOval(FOLIAGE_LIGHT, Offset(tree.x - crownW * 0.38f, top + crownH * 0.08f), Size(crownW * 0.5f, crownH * 0.4f))
}
