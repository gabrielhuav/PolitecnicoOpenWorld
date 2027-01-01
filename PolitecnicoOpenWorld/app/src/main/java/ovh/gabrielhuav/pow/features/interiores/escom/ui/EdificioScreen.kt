package ovh.gabrielhuav.pow.features.interiores.escom.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import ovh.gabrielhuav.pow.domain.models.map.InteriorBuilding
import ovh.gabrielhuav.pow.features.interiores.escom.viewmodel.CollisionGrid
import ovh.gabrielhuav.pow.features.interiores.escom.viewmodel.InteriorViewModel

@Composable
fun EdificioScreen(onExit: () -> Unit) {
    val grid = remember { EdificioCollisionGrid }
    val viewModel: InteriorViewModel = androidx.hilt.navigation.compose.hiltViewModel<InteriorViewModel, InteriorViewModel.Factory>(
        creationCallback = { factory -> factory.create(grid) }
    )

    ovh.gabrielhuav.pow.features.audio.SonidoDeLugar(ovh.gabrielhuav.pow.features.map_exterior.world3d.SonidoMundo3d.AMBIENTE_SALON_CLASES_VACIO, conPuerta = true)
    InteriorScreenBase(
        viewModel = viewModel,
        backgroundAssetPath = InteriorBuilding.EDIFICIO.backgroundAsset,
        title = InteriorBuilding.EDIFICIO.displayName,
        onExit = onExit
    )
}

private val EdificioCollisionGrid = CollisionGrid.emptyWithBorder()