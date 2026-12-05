package ovh.gabrielhuav.pow.features.map_exterior.ui.iso

import androidx.compose.ui.graphics.Color
import ovh.gabrielhuav.pow.domain.models.map.BuildingMaterial
import ovh.gabrielhuav.pow.domain.models.map.CampusFootprint

// Estilos de edificio de la vista isométrica: del tipo de OSM (`building`, `amenity`, nombre) y del tamaño sale una
// paleta, un reparto de ventanas y detalles (cornisas, toldos, azotea). Solo para huellas SIN esquema propio: las del
// campus (con material, ventanas o techo en el esquema) conservan su arte. Todo sale de un hash estable del id.

internal enum class IsoBuildingKind { HOUSE, APARTMENTS, INDUSTRIAL, SCHOOL, COMMERCIAL, GENERIC }

/** Cómo se dibuja un edificio: colores, ventanas y qué adornos lleva. */
internal class IsoBuildingStyle(
    val kind: IsoBuildingKind,
    val roof: Color,
    val light: Color,
    val dark: Color,
    /** Separación entre ventanas en metros (0 = sin ventanas). */
    val windowSpacingM: Double,
    val window: Color,
    /** Cornisa y línea entre pisos; null = sin ellas. */
    val band: Color?,
    /** Toldo de la planta baja; null = sin toldo. */
    val awning: Color?,
    /** Azotea con pretil y equipos (edificios grandes de techo plano). */
    val flatRoof: Boolean,
)

private const val HOUSE_MAX_AREA_M2 = 170.0
private const val FLAT_ROOF_MIN_AREA_M2 = 140.0

private class WallPalette(val light: Long, val dark: Long, val roof: Long)

private val HOUSE_PALETTES = arrayOf(
    WallPalette(0xFFD8C9A6, 0xFF9F916F, 0xFFB2634A),
    WallPalette(0xFFA9BCC8, 0xFF76889A, 0xFF5F6B73),
    WallPalette(0xFFD49A86, 0xFF9C6A5B, 0xFF8A4B3C),
    WallPalette(0xFFE2DED3, 0xFFA8A398, 0xFF6F6A64),
    WallPalette(0xFFA9C4AA, 0xFF738C76, 0xFF9A5A42),
)
private val APARTMENT_PALETTES = arrayOf(
    WallPalette(0xFFC7A48A, 0xFF9A5F48, 0xFF8B8782),
    WallPalette(0xFFC9CBCB, 0xFF8E9296, 0xFF74797D),
    WallPalette(0xFFD3B98A, 0xFF9C8458, 0xFF8B8782),
)
private val SCHOOL_PALETTE = WallPalette(0xFFD9CFB0, 0xFFA29878, 0xFFA85A47)
private val INDUSTRIAL_PALETTE = WallPalette(0xFF9AA0A3, 0xFF686E72, 0xFF7C8387)
private val COMMERCIAL_PALETTES = arrayOf(
    WallPalette(0xFFD9CDB3, 0xFFB8A98C, 0xFF857964),
    WallPalette(0xFFE0D5C4, 0xFFAFA38F, 0xFF7A7064),
)
private val GENERIC_PALETTES = arrayOf(
    WallPalette(0xFF9A5F48, 0xFF6B3F31, 0xFFC7A48A),
    WallPalette(0xFF8E9296, 0xFF5D6165, 0xFFC9CBCB),
    WallPalette(0xFFB8A98C, 0xFF857964, 0xFFD9CDB3),
)
private val AWNINGS = longArrayOf(0xFFB4423A, 0xFF3F7F55, 0xFF3B6EA8, 0xFFD2A33A)

private val WINDOW_WARM = Color(0xFF38485A)
private val WINDOW_SHOP = Color(0xFF4B6A7C)

/** Mezcla estable del id (SplitMix64): mismo edificio, mismo estilo en cada arranque, sin `hashCode`. */
internal fun isoStyleHash(id: Long): Int {
    var z = id + -0x61c8864680b583ebL
    z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L
    z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L
    return ((z xor (z ushr 31)) ushr 33).toInt()
}

/** True si la huella ya trae su propio arte (material, ventanas o color de techo del esquema). */
internal fun hasOwnArt(f: CampusFootprint): Boolean =
    f.material != BuildingMaterial.DEFAULT || f.windowSpacingM > 0.0 || f.roofColor != null

/** Tipo de edificio a partir de las etiquetas de OSM, el nombre y el tamaño de la huella. */
internal fun isoBuildingKind(buildingType: String, amenity: String, name: String, areaM2: Double): IsoBuildingKind {
    val n = name.lowercase()
    return when {
        amenity == "school" || amenity == "university" || amenity == "college" || buildingType == "school" ||
            buildingType == "university" || buildingType == "college" -> IsoBuildingKind.SCHOOL
        buildingType == "industrial" || buildingType == "warehouse" || buildingType == "garage" -> IsoBuildingKind.INDUSTRIAL
        buildingType == "retail" || buildingType == "commercial" || buildingType == "supermarket" || amenity == "marketplace" ||
            n.contains("plaza") || n.contains("mercado") || n.contains("tienda") -> IsoBuildingKind.COMMERCIAL
        buildingType == "apartments" || buildingType == "dormitory" || buildingType == "residential" -> IsoBuildingKind.APARTMENTS
        buildingType == "house" || buildingType == "detached" || buildingType == "terrace" -> IsoBuildingKind.HOUSE
        buildingType == "yes" || buildingType.isEmpty() -> if (areaM2 in 1.0..HOUSE_MAX_AREA_M2) IsoBuildingKind.HOUSE else IsoBuildingKind.GENERIC
        else -> IsoBuildingKind.GENERIC
    }
}

/** Estilo de [f] (de [areaM2] metros cuadrados de huella), o null si ya trae arte propio. */
internal fun isoBuildingStyle(f: CampusFootprint, areaM2: Double): IsoBuildingStyle? {
    if (hasOwnArt(f)) return null
    val h = isoStyleHash(f.id)
    val kind = isoBuildingKind(f.buildingType, f.amenity, f.name, areaM2)
    val flat = areaM2 >= FLAT_ROOF_MIN_AREA_M2 && kind != IsoBuildingKind.HOUSE
    return when (kind) {
        IsoBuildingKind.HOUSE -> pick(kind, HOUSE_PALETTES[h % HOUSE_PALETTES.size], 3.2, WINDOW_WARM, null, null, false)
        IsoBuildingKind.APARTMENTS -> {
            val p = APARTMENT_PALETTES[h % APARTMENT_PALETTES.size]
            pick(kind, p, 2.8, ISO_WINDOW_DARK, Color(p.dark).copy(alpha = 0.55f), null, flat)
        }
        IsoBuildingKind.INDUSTRIAL -> pick(kind, INDUSTRIAL_PALETTE, 0.0, ISO_WINDOW_DARK, Color(INDUSTRIAL_PALETTE.dark).copy(alpha = 0.6f), null, true)
        IsoBuildingKind.SCHOOL -> pick(kind, SCHOOL_PALETTE, 3.0, WINDOW_WARM, Color(0xFF3E6A8A), null, flat)
        IsoBuildingKind.COMMERCIAL -> {
            val p = COMMERCIAL_PALETTES[h % COMMERCIAL_PALETTES.size]
            pick(kind, p, 4.0, WINDOW_SHOP, null, Color(AWNINGS[(h ushr 4) % AWNINGS.size]), flat)
        }
        IsoBuildingKind.GENERIC -> pick(kind, GENERIC_PALETTES[h % GENERIC_PALETTES.size], 3.6, ISO_WINDOW_DARK, null, null, flat)
    }
}

private val ISO_WINDOW_DARK = Color(0xFF2C3A47)

private fun pick(
    kind: IsoBuildingKind, p: WallPalette, spacing: Double, window: Color, band: Color?, awning: Color?, flat: Boolean,
) = IsoBuildingStyle(kind, Color(p.roof), Color(p.light), Color(p.dark), spacing, window, band, awning, flat)

private const val METERS_PER_DEG_LAT = 111_320.0
private const val METERS_PER_DEG_LON = 104_800.0

/** Superficie aproximada de la huella en m² (fórmula del topógrafo sobre metros locales). */
internal fun footprintAreaM2(f: CampusFootprint): Double {
    val pts = f.points
    if (pts.size < 3) return 0.0
    val lat0 = pts[0].latitude
    val lon0 = pts[0].longitude
    var twice = 0.0
    for (i in pts.indices) {
        val a = pts[i]
        val b = pts[(i + 1) % pts.size]
        val ax = (a.longitude - lon0) * METERS_PER_DEG_LON
        val ay = (a.latitude - lat0) * METERS_PER_DEG_LAT
        val bx = (b.longitude - lon0) * METERS_PER_DEG_LON
        val by = (b.latitude - lat0) * METERS_PER_DEG_LAT
        twice += ax * by - bx * ay
    }
    return kotlin.math.abs(twice) / 2.0
}
