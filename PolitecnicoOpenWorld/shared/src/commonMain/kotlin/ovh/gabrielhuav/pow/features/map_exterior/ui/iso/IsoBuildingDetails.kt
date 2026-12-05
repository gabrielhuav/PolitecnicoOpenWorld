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
private val SHUTTER = Color(0xFF7C7F82)
private const val SHUTTER_ONE_IN = 3
private const val SHUTTER_TOP_M = 2.4f
private const val GRILLE_ONE_IN = 4
private const val GRILLE_MIN_WALL_M = 3.0
private const val GRILLE_BOTTOM_M = 0.9f
private const val GRILLE_TOP_M = 2.1f

/** Cornisa entre pisos, vitrina y toldo sobre la pared [i]→[j] (en píxeles de la capa). */
internal fun addStyleWallDetails(
    out: MutableList<Pair<Path, Color>>, style: IsoBuildingStyle, xs: FloatArray, ys: FloatArray, i: Int, j: Int,
    left: Float, top: Float, ppm: Float, wallMeters: Double, levels: Int,
    textures: IsoTextures? = null, stamps: MutableList<IsoTexQuad>? = null, seed: Long = 0L,
) {
    style.band?.let { band ->
        for (level in 1..levels) {
            val h = level * LEVEL_M * ppm
            out.add(isoWallQuad(xs, ys, i, j, left, top, 0f, 1f, h - BAND_HEIGHT_M * ppm, h) to band)
        }
    }
    if (style.kind == IsoBuildingKind.HOUSE && wallMeters > GRILLE_MIN_WALL_M && isoStyleHash(seed + 7) % GRILLE_ONE_IN == 0) {
        // Una pared de casa de cada cuatro lleva una reja en la planta baja.
        textures?.let { stamps?.add(isoStampQuad(it, IsoTex.GRILLE, xs, ys, i, j, left, top, 0.3f, 0.7f, GRILLE_BOTTOM_M * ppm, GRILLE_TOP_M * ppm) ?: return@let) }
    }
    val awning = style.awning
    if (awning != null && wallMeters > AWNING_MIN_WALL_M) {
        // Un comercio de cada tres está cerrado con la cortina metálica bajada (ambiente de apocalipsis).
        if (isoStyleHash(seed) % SHUTTER_ONE_IN == 0) {
            out.add(isoWallQuad(xs, ys, i, j, left, top, 0.12f, 0.88f, 0f, SHUTTER_TOP_M * ppm) to SHUTTER)
            textures?.let { stamps?.add(isoStampQuad(it, IsoTex.SHUTTER, xs, ys, i, j, left, top, 0.12f, 0.88f, 0f, SHUTTER_TOP_M * ppm) ?: return@let) }
        } else {
            out.add(isoWallQuad(xs, ys, i, j, left, top, 0.15f, 0.85f, SHOP_WINDOW_BOTTOM_M * ppm, SHOP_WINDOW_TOP_M * ppm) to SHOP_WINDOW)
            textures?.let { stamps?.add(isoStampQuad(it, IsoTex.SHOPFRONT, xs, ys, i, j, left, top, 0.15f, 0.85f, SHOP_WINDOW_BOTTOM_M * ppm, SHOP_WINDOW_TOP_M * ppm) ?: return@let) }
            out.add(isoWallQuad(xs, ys, i, j, left, top, 0.1f, 0.9f, AWNING_BOTTOM_M * ppm, AWNING_TOP_M * ppm) to awning)
        }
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

private val RIDGE_LIGHT = Color(0x55FFFFFF)
private val RIDGE_SHADE = Color(0x40000000)
private const val RIDGE_SPAN = 0.8f

/** Cumbrera de una casa a dos aguas: una línea clara a lo largo de su lado más largo y otra oscura pegada abajo. */
internal fun isoRidgeLines(xs: FloatArray, ys: FloatArray, left: Float, top: Float, rise: Float): List<Pair<Path, Color>> {
    if (xs.size < 3) return emptyList()
    var best = 0
    var bestLen = -1f
    for (i in xs.indices) {
        val j = (i + 1) % xs.size
        val len = kotlin.math.hypot(xs[j] - xs[i], ys[j] - ys[i])
        if (len > bestLen) { bestLen = len; best = i }
    }
    if (bestLen < 1f) return emptyList()
    val j = (best + 1) % xs.size
    val ux = (xs[j] - xs[best]) / bestLen
    val uy = (ys[j] - ys[best]) / bestLen
    var cx = 0f
    var cy = 0f
    for (k in xs.indices) { cx += xs[k]; cy += ys[k] }
    cx /= xs.size; cy /= xs.size
    var tMin = Float.POSITIVE_INFINITY
    var tMax = Float.NEGATIVE_INFINITY
    for (k in xs.indices) {
        val t = (xs[k] - cx) * ux + (ys[k] - cy) * uy
        tMin = minOf(tMin, t); tMax = maxOf(tMax, t)
    }
    val ax = cx + ux * tMin * RIDGE_SPAN - left
    val ay = cy + uy * tMin * RIDGE_SPAN - top - rise
    val bx = cx + ux * tMax * RIDGE_SPAN - left
    val by = cy + uy * tMax * RIDGE_SPAN - top - rise
    val light = Path().apply { moveTo(ax, ay); lineTo(bx, by) }
    val shade = Path().apply { moveTo(ax, ay + 1.6f); lineTo(bx, by + 1.6f) }
    return listOf(shade to RIDGE_SHADE, light to RIDGE_LIGHT)
}
