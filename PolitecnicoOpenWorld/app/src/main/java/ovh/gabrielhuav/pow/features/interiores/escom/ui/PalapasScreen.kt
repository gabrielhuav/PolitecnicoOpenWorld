package ovh.gabrielhuav.pow.features.interiores.escom.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import ovh.gabrielhuav.pow.domain.models.map.InteriorBuilding
import ovh.gabrielhuav.pow.features.interiores.escom.viewmodel.CollisionGrid
import ovh.gabrielhuav.pow.features.interiores.escom.viewmodel.InteriorViewModel

@Composable
fun PalapasScreen(onExit: () -> Unit) {
    val grid = remember { PalapasCollisionGrid }
    val viewModel: InteriorViewModel = androidx.hilt.navigation.compose.hiltViewModel<InteriorViewModel, InteriorViewModel.Factory>(
        creationCallback = { factory -> factory.create(grid) }
    )

    ovh.gabrielhuav.pow.features.audio.SonidoDeLugar(ovh.gabrielhuav.pow.features.map_exterior.world3d.SonidoMundo3d.AMBIENTE_CAFETERIA)
    InteriorScreenBase(
        viewModel = viewModel,
        backgroundAssetPath = InteriorBuilding.PALAPAS.backgroundAsset,
        title = InteriorBuilding.PALAPAS.displayName,
        onExit = onExit
    )
}

private val PalapasCollisionGrid = CollisionGrid.emptyWithBorder()