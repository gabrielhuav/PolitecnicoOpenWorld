package ovh.gabrielhuav.pow.features.interiores.escom.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import ovh.gabrielhuav.pow.domain.models.map.InteriorBuilding
import ovh.gabrielhuav.pow.features.interiores.escom.viewmodel.CollisionGrid
import ovh.gabrielhuav.pow.features.interiores.escom.viewmodel.InteriorViewModel

@Composable
fun AuditorioScreen(onExit: () -> Unit) {
    val grid = remember { AuditorioCollisionGrid }
    val viewModel: InteriorViewModel = androidx.hilt.navigation.compose.hiltViewModel<InteriorViewModel, InteriorViewModel.Factory>(
        creationCallback = { factory -> factory.create(grid) }
    )

    ovh.gabrielhuav.pow.features.audio.SonidoDeLugar(ovh.gabrielhuav.pow.features.map_exterior.world3d.SonidoMundo3d.AMBIENTE_SALON_CLASES_VACIO, conPuerta = true)
    InteriorScreenBase(
        viewModel = viewModel,
        backgroundAssetPath = InteriorBuilding.AUDITORIO.backgroundAsset,
        title = InteriorBuilding.AUDITORIO.displayName,
        onExit = onExit
    )
}

/**
 * Matriz 20×30 del auditorio.
 * Punto de partida: borde de paredes, interior caminable.
 * Reemplaza por el layout real cuando lo definas.
 */
private val AuditorioCollisionGrid = CollisionGrid.emptyWithBorder()