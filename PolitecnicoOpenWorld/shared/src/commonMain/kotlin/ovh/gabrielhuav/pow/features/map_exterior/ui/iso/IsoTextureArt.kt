package ovh.gabrielhuav.pow.features.map_exterior.ui.iso

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.hypot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ovh.gabrielhuav.pow.domain.models.map.BuildingMaterial
import ovh.gabrielhuav.pow.domain.models.map.IsoProjection
import ovh.gabrielhuav.pow.platform.assets.PowAssets
import ovh.gabrielhuav.pow.platform.imagen.decodificarReducido

// Texturas de paredes y techos de los edificios isométricos: UNA hoja WebP RGBA (4 x 4 celdas de 48 px) con el relieve en
// negro y blanco translúcidos que se dibuja con la mezcla normal sobre el color de cada edificio (así respeta el
// desvanecido del techo). Se hornea una sola vez en la capa del edificio (nada por cuadro). Se genera con
// tools/pack_iso_textures.py. Ver README for IAS/MUNDO/04_MAP_EXTERIOR.md.

private const val TEXTURE_SHEET = "SPRITES/TEXTURES/paredes_techos_sheet.webp"
private const val SHEET_GRID = 4

/** Celda de la hoja de texturas (fila a fila). */
internal object IsoTex {
    const val BRICK = 0
    const val CONCRETE = 1
    const val PLASTER = 2
    const val PANELS = 3
    const val CORRUGATED = 4
    const val BLOCK = 5
    const val SCHOOL = 6
    const val APARTMENT = 7
    const val GRAVEL = 8
    const val CONCRETE_JOINTS = 9
    const val ROOF_METAL = 10
    const val TILE = 11
    const val SHOPFRONT = 13
    const val SHUTTER = 14
    const val GRILLE = 15
    const val NONE = -1
}

internal const val ISO_TEX_WALL_ALPHA = 0.85f
internal const val ISO_TEX_ROOF_ALPHA = 0.9f

/** Pinceles (uno por celda) ya listos; null mientras la hoja carga o si falta. */
internal class IsoTextures(val brushes: Array<Brush?>, val cellPx: Float)

/** Un cuadrilátero con textura: [path] vive en el espacio de la textura y [matrix] lo lleva a la capa del edificio. */
internal class IsoTexQuad(val path: Path, val matrix: Matrix, val brush: Brush, val alpha: Float)

internal suspend fun loadIsoTextures(): IsoTextures? = withContext(Dispatchers.Default) {
    val sheet = runCatching { decodificarReducido(PowAssets.bytes(TEXTURE_SHEET), 1) }.getOrNull() ?: return@withContext null
    val cw = sheet.width / SHEET_GRID
    val ch = sheet.height / SHEET_GRID
    if (cw <= 0 || ch <= 0) return@withContext null
    val paint = Paint()
    val brushes = arrayOfNulls<Brush>(SHEET_GRID * SHEET_GRID)
    for (k in brushes.indices) {
        val cell = ImageBitmap(cw, ch)
        Canvas(cell).drawImageRect(sheet, IntOffset((k % SHEET_GRID) * cw, (k / SHEET_GRID) * ch), IntSize(cw, ch), IntOffset.Zero, IntSize(cw, ch), paint)
        brushes[k] = ShaderBrush(ImageShader(cell, TileMode.Repeated, TileMode.Repeated))
    }
    IsoTextures(brushes, cw.toFloat())
}

/** Metros que cubre una repetición de la celda [tex]. */
private fun tileMeters(tex: Int): Float = when (tex) {
    IsoTex.BRICK, IsoTex.BLOCK -> 2.4f
    IsoTex.CONCRETE_JOINTS -> 4f
    IsoTex.TILE, IsoTex.GRAVEL -> 3f
    else -> 3.2f
}

/** Textura de pared de un edificio con estilo; el color de la paleta decide el tono y la celda, el relieve. */
internal fun isoWallTexture(style: IsoBuildingStyle?, material: BuildingMaterial, id: Long): Int {
    if (style == null) return when (material) {
        BuildingMaterial.BRICK -> IsoTex.BRICK
        BuildingMaterial.CONCRETE -> IsoTex.CONCRETE
        BuildingMaterial.PLASTER -> IsoTex.PLASTER
        BuildingMaterial.DEFAULT -> IsoTex.NONE
    }
    val h = isoStyleHash(id)
    return when (style.kind) {
        IsoBuildingKind.HOUSE, IsoBuildingKind.COMMERCIAL -> IsoTex.PLASTER
        IsoBuildingKind.SCHOOL -> IsoTex.SCHOOL
        IsoBuildingKind.INDUSTRIAL -> IsoTex.CORRUGATED
        IsoBuildingKind.APARTMENTS -> when (h % 3) {
            0 -> IsoTex.BRICK
            1 -> IsoTex.PANELS
            else -> IsoTex.APARTMENT
        }
        IsoBuildingKind.GENERIC -> when (h % 3) {
            0 -> IsoTex.BRICK
            1 -> IsoTex.CONCRETE
            else -> IsoTex.PLASTER
        }
    }
}

/** Textura de techo: teja en casas, lámina en naves, concreto con juntas o gravilla en las azoteas. */
internal fun isoRoofTexture(style: IsoBuildingStyle?, id: Long): Int {
    if (style == null) return IsoTex.GRAVEL
    return when (style.kind) {
        IsoBuildingKind.HOUSE -> IsoTex.TILE
        IsoBuildingKind.INDUSTRIAL -> IsoTex.ROOF_METAL
        else -> if (isoStyleHash(id) % 2 == 0) IsoTex.CONCRETE_JOINTS else IsoTex.GRAVEL
    }
}

/** Pared i→j (en píxeles de la capa) con la textura [tex] pegada a lo largo; null si no hay textura o la pared no mide nada. */
internal fun isoWallTexQuad(
    textures: IsoTextures, tex: Int, xs: FloatArray, ys: FloatArray, i: Int, j: Int, left: Float, top: Float,
    rise: Float, heightM: Double, wallMeters: Double, ppm: Float,
): IsoTexQuad? {
    val brush = textures.brushes.getOrNull(tex) ?: return null
    val dx = xs[j] - xs[i]
    val dy = ys[j] - ys[i]
    val lengthPx = hypot(dx, dy)
    if (lengthPx < 1f || wallMeters <= 0.0 || rise < 1f || heightM <= 0.0) return null
    val tile = tileMeters(tex)
    val widthTex = (wallMeters / tile * textures.cellPx).toFloat()
    val heightTex = (heightM / tile * textures.cellPx).toFloat()
    val sU = lengthPx / widthTex
    val sV = ppm * tile / textures.cellPx
    val m = Matrix()
    m.values[0] = dx / lengthPx * sU
    m.values[1] = dy / lengthPx * sU
    m.values[5] = sV
    m.values[12] = xs[i] - left
    m.values[13] = ys[i] - top - rise
    return IsoTexQuad(Path().apply { addRect(Rect(0f, 0f, widthTex, heightTex)) }, m, brush, ISO_TEX_WALL_ALPHA)
}

/**
 * Techo [roof] (ya en píxeles de la capa) con la textura [tex] puesta sobre el plano del suelo: los ejes este y norte salen de
 * la proyección, así las hiladas de la teja se inclinan como el techo.
 */
internal fun isoRoofTexQuad(
    textures: IsoTextures, tex: Int, roof: Path, projection: IsoProjection, lat: Double, lon: Double,
    originX: Float, originY: Float,
): IsoTexQuad? {
    val brush = textures.brushes.getOrNull(tex) ?: return null
    val k = tileMeters(tex) / textures.cellPx
    val eastX = (projection.projectX(lat, lon + 1.0 / METERS_PER_DEG_LON) - projection.projectX(lat, lon)).toFloat()
    val eastY = (projection.projectY(lat, lon + 1.0 / METERS_PER_DEG_LON) - projection.projectY(lat, lon)).toFloat()
    val northX = (projection.projectX(lat + 1.0 / METERS_PER_DEG_LAT, lon) - projection.projectX(lat, lon)).toFloat()
    val northY = (projection.projectY(lat + 1.0 / METERS_PER_DEG_LAT, lon) - projection.projectY(lat, lon)).toFloat()
    val m = Matrix()
    m.values[0] = eastX * k
    m.values[1] = eastY * k
    m.values[4] = -northX * k
    m.values[5] = -northY * k
    m.values[12] = originX
    m.values[13] = originY
    val inverse = Matrix(m.values.copyOf())
    inverse.invert()
    val local = Path().apply { addPath(roof); transform(inverse) }
    return IsoTexQuad(local, m, brush, ISO_TEX_ROOF_ALPHA)
}

/**
 * Estampa UNA vez la celda [tex] sobre el rectángulo de la pared i→j entre las fracciones [t0, t1] y las alturas [h0, h1]
 * (píxeles sobre el suelo): vitrinas y cortinas de comercios.
 */
internal fun isoStampQuad(
    textures: IsoTextures, tex: Int, xs: FloatArray, ys: FloatArray, i: Int, j: Int, left: Float, top: Float,
    t0: Float, t1: Float, h0: Float, h1: Float,
): IsoTexQuad? {
    val brush = textures.brushes.getOrNull(tex) ?: return null
    val dx = xs[j] - xs[i]
    val dy = ys[j] - ys[i]
    val cell = textures.cellPx
    val m = Matrix()
    m.values[0] = dx * (t1 - t0) / cell
    m.values[1] = dy * (t1 - t0) / cell
    m.values[5] = (h1 - h0) / cell
    m.values[12] = xs[i] + dx * t0 - left
    m.values[13] = ys[i] + dy * t0 - top - h1
    return IsoTexQuad(Path().apply { addRect(Rect(0f, 0f, cell, cell)) }, m, brush, ISO_TEX_WALL_ALPHA)
}

private const val METERS_PER_DEG_LAT = 111_320.0
private const val METERS_PER_DEG_LON = 104_800.0
