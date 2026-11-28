package ovh.gabrielhuav.pow.features.map_exterior.ui.iso

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import ovh.gabrielhuav.pow.domain.models.map.isoPointInPolygon

// Adornos de un edificio con estilo (IsoBuildingStyle): cornisas, toldo y vitrina en las paredes; pretil y equipos en la azotea.
// Se calculan una sola vez al hornear la capa del edificio (nada por cuadro).

private const val LEVEL_M = 3.2f
private const val BAND_HEIGHT_M = 0.25f
private const val AWNING_BOTTOM_M = 2.1f
private const val AWNING_TOP_M = 2.65f
private const val SHOP_WINDOW_BOTTOM_M = 0.35f
private const val SHOP_WINDOW_TOP_M = 1.95f
private const val AWNING_MIN_WALL_M = 4.0
private const val PARAPET_INSET = 0.9f
private const val BOX_MIN_AREA_M2 = 140.0
private const val BIG_ROOF_AREA_M2 = 420.0
private val ROOF_BOX = Color(0xFF7D8284)
private val ROOF_BOX_SHADE = Color(0xFF55595B)
private val SHOP_WINDOW = Color(0xFF4B6A7C)

/** Cornisa entre pisos, vitrina y toldo sobre la pared [i]→[j] (en píxeles de la capa). */
internal fun addStyleWallDetails(
    out: MutableList<Pair<Path, Color>>, style: IsoBuildingStyle, xs: FloatArray, ys: FloatArray, i: Int, j: Int,
    left: Float, top: Float, ppm: Float, wallMeters: Double, levels: Int,
) {
    style.band?.let { band ->
        for (level in 1..levels) {
            val h = level * LEVEL_M * ppm
            out.add(isoWallQuad(xs, ys, i, j, left, top, 0f, 1f, h - BAND_HEIGHT_M * ppm, h) to band)
        }
    }
    val awning = style.awning
    if (awning != null && wallMeters > AWNING_MIN_WALL_M) {
        out.add(isoWallQuad(xs, ys, i, j, left, top, 0.15f, 0.85f, SHOP_WINDOW_BOTTOM_M * ppm, SHOP_WINDOW_TOP_M * ppm) to SHOP_WINDOW)
        out.add(isoWallQuad(xs, ys, i, j, left, top, 0.1f, 0.9f, AWNING_BOTTOM_M * ppm, AWNING_TOP_M * ppm) to awning)
    }
}

/** Pretil (contorno hundido del techo) y equipos de la azotea. */
internal class IsoRoofDetail(val parapet: Path?, val parapetColor: Color, val boxes: List<Pair<Path, Color>>)

internal fun isoRoofDetail(
    style: IsoBuildingStyle, xs: FloatArray, ys: FloatArray, left: Float, top: Float, rise: Float, ppm: Float,
    areaM2: Double, seed: Int,
): IsoRoofDetail? {
    if (!style.flatRoof || xs.size < 3) return null
    var cx = 0f
    var cy = 0f
    var minX = Float.POSITIVE_INFINITY
    var maxX = Float.NEGATIVE_INFINITY
    var minY = Float.POSITIVE_INFINITY
    var maxY = Float.NEGATIVE_INFINITY
    for (k in xs.indices) {
        cx += xs[k]; cy += ys[k]
        minX = minOf(minX, xs[k]); maxX = maxOf(maxX, xs[k])
        minY = minOf(minY, ys[k]); maxY = maxOf(maxY, ys[k])
    }
    cx /= xs.size; cy /= xs.size
    val ix = FloatArray(xs.size) { cx + (xs[it] - cx) * PARAPET_INSET }
    val iy = FloatArray(xs.size) { cy + (ys[it] - cy) * PARAPET_INSET }
    val parapet = Path().apply {
        moveTo(ix[0] - left, iy[0] - top - rise)
        for (k in 1 until ix.size) lineTo(ix[k] - left, iy[k] - top - rise)
        close()
    }
    val boxes = ArrayList<Pair<Path, Color>>(3)
    if (areaM2 >= BOX_MIN_AREA_M2) {
        val count = if (areaM2 >= BIG_ROOF_AREA_M2) 3 else 1
        val w = 1.7f * ppm
        val h = 0.8f * ppm
        for (n in 0 until count) {
            val dx = ((((seed ushr (n * 5)) and 7) - 3.5f) / 3.5f) * (maxX - minX) * 0.22f
            val dy = ((((seed ushr (n * 5 + 3)) and 3) - 1.5f) / 1.5f) * (maxY - minY) * 0.18f
            val px = cx + dx
            val py = cy + dy
            if (!isoPointInPolygon(px, py, xs, ys)) continue
            val x0 = px - left - w / 2f
            val y0 = py - top - rise - h / 2f
            boxes.add(Path().apply { addRect(androidx.compose.ui.geometry.Rect(x0, y0, x0 + w, y0 + h)) } to ROOF_BOX)
            boxes.add(Path().apply { addRect(androidx.compose.ui.geometry.Rect(x0, y0 + h * 0.7f, x0 + w, y0 + h)) } to ROOF_BOX_SHADE)
        }
    }
    return IsoRoofDetail(parapet, style.dark.copy(alpha = 0.7f), boxes)
}
