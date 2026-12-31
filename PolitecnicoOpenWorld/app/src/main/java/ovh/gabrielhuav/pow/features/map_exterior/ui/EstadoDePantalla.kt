package ovh.gabrielhuav.pow.features.map_exterior.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.transform
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.MapProvider
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.WorldMapState
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.WorldMapViewModel

/** Con el mundo 3D la pantalla solo dibuja botones, textos y avisos: diez veces por segundo bastan. */
private const val PAUSA_3D_MS = 100L

/** Deja pasar un valor y descansa lo que diga [pausa]. Sobre un StateFlow siempre se queda con el más nuevo. */
internal fun <T> Flow<T>.espaciado(pausa: (T) -> Long): Flow<T> = transform { emit(it); val p = pausa(it); if (p > 0) delay(p) }

/**
 * El estado del mundo para componer la pantalla. El juego lo cambia en cada cuadro; en 3D el mundo lo lee directo del flujo en
 * su hilo de dibujo, y rehacer toda la pantalla a ese ritmo solo le quita tiempo al hilo que le pide los cuadros.
 */
@Composable
internal fun WorldMapViewModel.estadoDePantalla(): State<WorldMapState> {
    val flujo = remember(this) { uiState.espaciado { if (it.mapProvider == MapProvider.WORLD_3D) PAUSA_3D_MS else 0L } }
    return flujo.collectAsState(uiState.value)
}
