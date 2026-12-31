package ovh.gabrielhuav.pow.features.streetfighter.ui

import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfFighterData
import ovh.gabrielhuav.pow.domain.models.streetfighter.SfFighterId
import ovh.gabrielhuav.pow.features.streetfighter.data.SfFrameCatalog
import ovh.gabrielhuav.pow.features.streetfighter.data.SfRecorte
import ovh.gabrielhuav.pow.features.streetfighter.data.SfSharedSheets
import ovh.gabrielhuav.pow.features.streetfighter.data.recortarCuadros
import ovh.gabrielhuav.pow.platform.imagen.liberarImagen
import ovh.gabrielhuav.pow.platform.imagen.recortarAtlas
import ovh.gabrielhuav.pow.platform.imagen.subirAGpu

// ────────────────────────────────────────────────────────────────────────────
// 🧠 HOJAS DE PELEA: cómo se carga cada atlas y cuánta memoria se le permite.
//
// Es lo que más memoria usa de todo el juego. Medido el 2026-12-30 en el simulador, "3 golpes y a
// dormir" llegaba a 2 GB entre RAM y GPU. Un iPhone de 2-3 GB cierra la app bastante antes.
// La historia completa y las medidas: README for IAS/09 §14.
// ────────────────────────────────────────────────────────────────────────────

/** Los dibujos de un peleador listos para pintar, con lo que hace falta para leerlos bien. */
class SfHojaDePelea(
    val data: SfFighterData,
    /** 1f = resolución completa; 0.5f = la mitad de ancho y de alto. */
    val escala: Float,
    /** Altura del dibujo en cada cuadro. Vacío si no se midió (gama baja o atlas calibrado). */
    val alturas: Map<String, Int>,
    /** La hoja entera. Null si se partió en [recortes], que es lo normal en iOS. */
    val atlas: ImageBitmap?,
    /** Un cuadro = una imagen, por su `src` (ver `recortarCuadros`). Vacío si se usa [atlas]. */
    val recortes: Map<List<Int>, SfRecorte> = emptyMap(),
)

/** ¿El atlas es de los de DOBLE resolución (los 8 peleadores más nuevos)? */
internal fun SfFighterData.esDobleResolucion(): Boolean = frames.values.any { it.pixelDensity > 1 }

// ═══════════════════════════════ cuánta resolución ═══════════════════════════════

/** RAM por debajo de la cual un iPhone va justo. Deja dentro los de 2 y 3 GB y fuera los de 4. */
private const val MEMORIA_JUSTA_BYTES = 3_500_000_000L

/** [bytes] es la RAM total del teléfono; 0 = no se sabe, y entonces no se recorta nada. */
internal fun esMemoriaJusta(bytes: Long): Boolean = bytes in 1 until MEMORIA_JUSTA_BYTES

/**
 * Cuánto reducir el atlas de [id] (1 = completo, 2 = la mitad de ancho y alto, ¼ de memoria).
 *
 * [muestra] es la que toca por la gama del teléfono. Con [memoriaJusta] además se reducen los atlas
 * de doble resolución: a la mitad quedan igual de nítidos que los demás peleadores y pasan de
 * ~50 MB a ~13 MB. Los otros no se tocan, porque a ellos sí se les notaría.
 */
internal fun muestraDelAtlas(id: SfFighterId, muestra: Int, memoriaJusta: Boolean): Int =
    if (memoriaJusta && SfFrameCatalog.load(id).esDobleResolucion()) maxOf(muestra, 2) else muestra

// ═══════════════════════════════════ la carga ═══════════════════════════════════

/**
 * Decodifica la hoja de [id] y la deja como más barata sea de dibujar en esta plataforma.
 *
 * ⚠️ Tarda (de 0.2 a 1 s) y usa ~130 MB mientras trabaja (la hoja y la copia interna del códec
 * WebP): llamar FUERA del hilo de la pantalla y de una en una. De las dos cosas se encarga [SfAlmacenDeHojas].
 */
internal fun cargarHojaDePelea(id: SfFighterId, muestra: Int, medirAlturas: Boolean): SfHojaDePelea {
    val data = SfFrameCatalog.load(id)
    val escala = 1f / muestra
    if (!medirAlturas && !recortarAtlas) {
        return SfHojaDePelea(data, escala, emptyMap(), SfSharedSheets.sheetFor(id, muestra, gpu = true))
    }
    // Para medir o recortar hay que leer píxeles (imposible en HARDWARE): se decodifica en RAM y,
    // si se va a usar entera, al final se copia a la GPU liberando la copia en RAM.
    val ram = SfSharedSheets.sheetFor(id, muestra, gpu = false)
    val alturas = if (medirAlturas) measureFrameContentHeights(ram, data.frames) else emptyMap()
    // Las hojas compartidas viven en la caché de SfSharedSheets: no se liberan a mano.
    val propia = id.sharedSet == null
    val recortes = if (recortarAtlas) recortarCuadros(ram, data, escala) else null
    if (recortes != null) {
        if (propia) liberarImagen(ram) else SfSharedSheets.olvidar(id)
        return SfHojaDePelea(data, escala, alturas, atlas = null, recortes)
    }
    return SfHojaDePelea(data, escala, alturas, subirAGpu(ram, liberarOriginal = propia))
}

/**
 * Las hojas ya decodificadas de la pelea en curso.
 *
 * ⚠️ **Solo se toca desde el hilo de la pantalla.** Hasta el 2026-12-30 eran dos mapas que se
 * llenaban desde el hilo de fondo mientras la pantalla los vaciaba: si salías de la pelea (o había
 * un relevo) a media carga, dos hilos modificaban el mismo mapa a la vez, y eso puede cerrar la app.
 * Ahora el hilo de fondo solo decodifica y devuelve la hoja; quien la guarda es siempre la pantalla.
 */
internal class SfAlmacenDeHojas {
    private val hojas = mutableMapOf<SfFighterId, SfHojaDePelea>()

    // Una decodificación a la vez: cada una necesita ~130 MB mientras trabaja.
    private val turno = Mutex()

    // Cambia al vaciar: así una hoja que termina de cargar tarde no se cuela en la pelea siguiente.
    private var pelea = 0

    operator fun contains(id: SfFighterId): Boolean = id in hojas

    /** Copia (no vista) de las hojas pedidas que ya están cargadas. */
    fun de(ids: Set<SfFighterId>): Map<SfFighterId, SfHojaDePelea> =
        hojas.filterKeys { it in ids }

    fun conservarSolo(ids: Set<SfFighterId>) {
        hojas.keys.retainAll(ids)
    }

    fun vaciar() {
        pelea++
        hojas.clear()
    }

    /**
     * Carga la hoja de [id] si falta. [decodificar] es quien cambia al hilo de fondo; `null` = no
     * se pudo, y entonces la pelea sigue sin esa hoja.
     *
     * No se interrumpe a medias: si un relevo cancela la carga, la hoja que ya se estaba
     * decodificando se guarda igual en vez de tirarla y volver a empezar.
     */
    suspend fun cargar(id: SfFighterId, decodificar: suspend () -> SfHojaDePelea?) {
        turno.withLock {
            // `lock()` no mira si la carga ya se canceló: sin esto, salir a media carga seguiría
            // decodificando a los que faltan.
            currentCoroutineContext().ensureActive()
            if (id in hojas) return
            val paraEsta = pelea
            withContext(NonCancellable) {
                val hoja = decodificar()
                if (hoja != null && paraEsta == pelea) hojas[id] = hoja
            }
        }
    }
}
