package ovh.gabrielhuav.pow.features.map_exterior.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.transform
import kotlinx.coroutines.withTimeoutOrNull
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.MapProvider
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.WorldMapState
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.WorldMapViewModel

/** Con el mundo 3D la pantalla solo dibuja botones, textos y avisos: diez veces por segundo bastan. */
private const val PAUSA_3D_MS = 100L

/**
 * Deja pasar un valor y descansa lo que diga [pausa], salvo que antes cambie su [clave]. Pensado para un StateFlow: siempre se
 * queda con el más nuevo.
 */
internal fun <T> Flow<T>.espaciado(clave: (T) -> Any? = { null }, pausa: (T) -> Long): Flow<T> = transform { v ->
    emit(v)
    val p = pausa(v)
    if (p > 0) { val k = clave(v); withTimeoutOrNull(p) { this@espaciado.firstOrNull { clave(it) != k } ?: awaitCancellation() } }
}

/** Lo que cambia QUÉ hay en pantalla (cargar, subirse a un coche, morir, cruzar una puerta) no espera la pausa. */
private fun WorldMapState.escena() = listOf(
    mapProvider, isMapReady, isRoadNetworkReady, npcsWarmedUp, isDriving, showWastedScreen, showMissionFailed, escomDoorFadeComplete,
)

/**
 * El estado del mundo para componer la pantalla. El juego lo cambia en cada cuadro; en 3D el mundo lo lee directo del flujo en
 * su hilo de dibujo, y rehacer toda la pantalla a ese ritmo solo le quita tiempo al hilo que le pide los cuadros.
 */
@Composable
internal fun WorldMapViewModel.estadoDePantalla(): State<WorldMapState> {
    val flujo = remember(this) { uiState.espaciado(WorldMapState::escena) { if (it.mapProvider == MapProvider.WORLD_3D) PAUSA_3D_MS else 0L } }
    return flujo.collectAsState(uiState.value)
}
