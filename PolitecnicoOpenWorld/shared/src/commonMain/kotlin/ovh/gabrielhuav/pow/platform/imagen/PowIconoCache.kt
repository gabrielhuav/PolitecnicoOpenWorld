package ovh.gabrielhuav.pow.platform.imagen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import ovh.gabrielhuav.pow.platform.assets.PowAssets
import ovh.gabrielhuav.pow.platform.concurrencia.PowCerrojo

/**
 * Los iconos de la interfaz (`SPRITES/ICONS`, 192x192 leídos a la mitad: 36 KB cada uno), aparte de [PowImagenCache]: aquella
 * guarda 12 imágenes y entre iconos y coleccionables se sacaban unos a otros.
 *
 * Quienes piden la misma ruta a la vez esperan una sola lectura (las cinco estrellas de búsqueda).
 */
internal class CacheIconos(private val tope: Int, private val leer: (String) -> ImageBitmap?) {
    private val listos = mutableMapOf<String, ImageBitmap>()
    private val enCurso = mutableMapOf<String, Deferred<ImageBitmap?>>()
    private val cerrojo = PowCerrojo()
    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** Solo si ya está leído: se puede llamar al componer. */
    fun enMemoria(ruta: String): ImageBitmap? = cerrojo.ejecutar { listos[ruta] }

    /** `null` si el archivo falta o no se entiende; en ese caso se volverá a intentar la próxima vez. */
    suspend fun cargar(ruta: String): ImageBitmap? {
        enMemoria(ruta)?.let { return it }
        return cerrojo.ejecutar {
            enCurso.getOrPut(ruta) {
                alcance.async {
                    val imagen = runCatching { leer(ruta) }.getOrNull()
                    cerrojo.ejecutar {
                        enCurso.remove(ruta)
                        if (imagen != null) {
                            listos[ruta] = imagen
                            if (listos.size > tope) listos.remove(listos.keys.first())
                        }
                    }
                    imagen
                }
            }
        }.await()
    }

    fun limpiar() = cerrojo.ejecutar { listos.clear() }

    fun tamano(): Int = cerrojo.ejecutar { listos.size }
}

/** Caben todos los iconos que usa el juego (1.7 MB); el tope es por si alguien pide rutas que no son iconos. */
internal const val TOPE_ICONOS = 48

internal val PowIconoCache = CacheIconos(TOPE_ICONOS) { decodificarReducido(PowAssets.bytes(it), 2) }

/** Como [rememberImagenDeAsset], pero para `SPRITES/ICONS`: `null` mientras carga o si falta. */
@Composable
fun rememberIcono(ruta: String): ImageBitmap? {
    var imagen by remember(ruta) { mutableStateOf(PowIconoCache.enMemoria(ruta)) }
    LaunchedEffect(ruta) {
        if (imagen == null) imagen = PowIconoCache.cargar(ruta)
    }
    return imagen
}
