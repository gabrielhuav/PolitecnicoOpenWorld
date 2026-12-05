package ovh.gabrielhuav.pow.features.streetfighter.ui

import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfBonusKind
import ovh.gabrielhuav.pow.platform.assets.PowAssets
import ovh.gabrielhuav.pow.platform.imagen.decodificarReducido

// ────────────────────────────────────────────────────────────────────────────
// BONUS STAGES: arte real del blanco. Cada bonus trae un atlas WebP + un JSON en assets/STREETFIGHTER/BONUS/
// (`<nombre>.webp` + `<nombre>.json`, formato abajo) que el juego carga directo. Viven en una carpeta propia
// y NO en IMAGES/DATA porque no son atlas de peleadores (el CI exige receta para esos).
// Si el atlas no existe o falla al decodificar, `loadBonusArt` devuelve null y el renderer cae
// al placeholder dibujado por código: el bonus se juega igual.
// ────────────────────────────────────────────────────────────────────────────

/** Un cuadro del atlas: recorte `src` [x, y, w, h] y ancla `origin` [x, y] (centro-abajo del objeto). */
@Serializable
data class SfBonusAtlasFrame(val src: List<Int>, val origin: List<Int>)

/** JSON del atlas. `drawScale` = escala con que se dibuja (el atlas se guarda al doble del juego). */
@Serializable
data class SfBonusAtlasData(val drawScale: Float = 0.5f, val frames: Map<String, SfBonusAtlasFrame>)

/**
 * Arte cargado de un bonus: la imagen del atlas y la tabla de cuadros. [effects] es un segundo atlas
 * opcional con piezas de efectos (los dulces y el confeti de la piñata).
 */
class SfBonusArt(val image: ImageBitmap, val data: SfBonusAtlasData, val effects: SfBonusArt? = null)

private val bonusJson = Json { ignoreUnknownKeys = true }

private fun loadAtlas(name: String) = SfBonusArt(
    image = decodificarReducido(PowAssets.bytes("STREETFIGHTER/BONUS/$name.webp"), 1),
    data = bonusJson.decodeFromString(
        SfBonusAtlasData.serializer(),
        PowAssets.texto("STREETFIGHTER/BONUS/$name.json"),
    ),
)

/** Carga el atlas del bonus [kind]; null si aún no tiene arte o si algo falla (NUNCA tumba el juego). */
internal fun loadBonusArt(kind: SfBonusKind): SfBonusArt? = runCatching {
    when (kind) {
        SfBonusKind.IMPRESORA -> loadAtlas("impresora")
        SfBonusKind.PINATA -> {
            val body = loadAtlas("pinata")
            // Los dulces/confeti son un extra: si fallan, la piñata se dibuja igual sin ráfaga de dulces.
            val candy = runCatching { loadAtlas("dulces") }.getOrNull()
            SfBonusArt(body.image, body.data, effects = candy)
        }
        SfBonusKind.COSTAL -> loadAtlas("costal")
        SfBonusKind.EXAMENES -> loadAtlas("examen")
    }
}.getOrNull()
