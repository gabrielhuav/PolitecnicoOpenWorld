package ovh.gabrielhuav.pow.features.map_exterior.ui.iso

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import ovh.gabrielhuav.pow.domain.models.survival.LootKind
import ovh.gabrielhuav.pow.platform.assets.PowAssets
import ovh.gabrielhuav.pow.platform.imagen.decodificarReducido

// Imágenes de los objetos del mapa isométrico (botín, construcciones del campamento y botiquín de la secundaria 1).
// Se cortan con tools/slice_campaign_extras.py. Ver README for IAS/MUNDO/04_MAP_EXTERIOR.md.

private const val OBJECTS_FOLDER = "SPRITES/OBJECTS"
internal const val MEDKIT_ASSET = "$OBJECTS_FOLDER/botiquin.webp"
/** 128 px por objeto: de sobra para el tamaño al que se ven. */
private const val OBJECT_REDUCTION = 2
private const val PICKUP_METERS = 1.0f
private const val STRUCTURE_METERS = 2.3f

/** Imagen de cada tipo de botín, o null para los que marcan algo que ya se ve (edificio, coche, cuerpo): siguen siendo un círculo. */
internal fun isoLootAsset(kind: LootKind): String? = when (kind) {
    LootKind.EDIFICIO, LootKind.COCHE, LootKind.CADAVER -> null
    else -> "$OBJECTS_FOLDER/${kind.name.lowercase()}.webp"
}

/** Lado en metros con el que se dibuja: lo que se recoge queda bien por debajo de una persona (1,7 m); lo construido es más grande. */
internal fun isoLootMeters(kind: LootKind): Float = when (kind) {
    LootKind.CONTENEDOR, LootKind.FOGATA, LootKind.TRAMPA, LootKind.HUERTO, LootKind.BARRIL, LootKind.VALLA -> STRUCTURE_METERS
    else -> PICKUP_METERS
}

/** [loot] va por `LootKind.ordinal`; un hueco (o que falle la carga) deja el círculo de color de siempre. */
internal class IsoLootArt(val loot: Array<ImageBitmap?>, val medkit: ImageBitmap?)

internal suspend fun loadIsoLootArt(): IsoLootArt = withContext(Dispatchers.Default) {
    fun load(path: String) = runCatching { decodificarReducido(PowAssets.bytes(path), OBJECT_REDUCTION) }.getOrNull()
    IsoLootArt(Array(LootKind.entries.size) { i -> isoLootAsset(LootKind.entries[i])?.let(::load) }, load(MEDKIT_ASSET))
}

/** Objeto de pie en ([x], [y]) del suelo, con su sombra. [side] es el lado del cuadro en píxeles del mapa. */
internal fun DrawScope.drawIsoObject(image: ImageBitmap, x: Float, y: Float, side: Float) {
    drawOval(Color(0x66000000), Offset(x - side * 0.42f, y - side * 0.17f), Size(side * 0.84f, side * 0.34f))
    drawImage(
        image, IntOffset.Zero, IntSize(image.width, image.height),
        IntOffset((x - side / 2f).toInt(), (y - side * 0.9f).toInt()), IntSize(side.toInt(), side.toInt()),
    )
}
