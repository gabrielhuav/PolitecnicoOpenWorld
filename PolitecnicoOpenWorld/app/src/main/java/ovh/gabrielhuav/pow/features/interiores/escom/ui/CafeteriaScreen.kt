package ovh.gabrielhuav.pow.features.interiores.escom.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import ovh.gabrielhuav.pow.domain.models.map.InteriorBuilding
import ovh.gabrielhuav.pow.features.interiores.escom.viewmodel.CollisionGrid
import ovh.gabrielhuav.pow.features.interiores.escom.viewmodel.InteriorViewModel

@Composable
fun CafeteriaScreen(onExit: () -> Unit) {
    val grid = remember { CafeteriaCollisionGrid }
    val viewModel: InteriorViewModel = androidx.hilt.navigation.compose.hiltViewModel<InteriorViewModel, InteriorViewModel.Factory>(
        creationCallback = { factory -> factory.create(grid) }
    )

    ovh.gabrielhuav.pow.features.audio.SonidoDeLugar(ovh.gabrielhuav.pow.features.map_exterior.world3d.SonidoMundo3d.AMBIENTE_CAFETERIA, conPuerta = true)
    InteriorScreenBase(
        viewModel = viewModel,
        backgroundAssetPath = InteriorBuilding.CAFETERIA.backgroundAsset,
        title = InteriorBuilding.CAFETERIA.displayName,
        onExit = onExit
    )
}

private val CafeteriaCollisionGrid = CollisionGrid.emptyWithBorder()