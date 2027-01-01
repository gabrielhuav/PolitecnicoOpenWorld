package ovh.gabrielhuav.pow.features.interiores.escom.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import ovh.gabrielhuav.pow.domain.models.map.InteriorBuilding
import ovh.gabrielhuav.pow.features.interiores.escom.viewmodel.CollisionGrid
import ovh.gabrielhuav.pow.features.interiores.escom.viewmodel.InteriorViewModel

@Composable
fun BibliotecaScreen(onExit: () -> Unit) {
    val grid = remember { BibliotecaCollisionGrid }
    val viewModel: InteriorViewModel = androidx.hilt.navigation.compose.hiltViewModel<InteriorViewModel, InteriorViewModel.Factory>(
        creationCallback = { factory -> factory.create(grid) }
    )

    ovh.gabrielhuav.pow.features.audio.SonidoDeLugar(ovh.gabrielhuav.pow.features.map_exterior.world3d.SonidoMundo3d.AMBIENTE_BIBLIOTECA, conPuerta = true)
    InteriorScreenBase(
        viewModel = viewModel,
        backgroundAssetPath = InteriorBuilding.BIBLIOTECA.backgroundAsset,
        title = InteriorBuilding.BIBLIOTECA.displayName,
        onExit = onExit
    )
}

private val BibliotecaCollisionGrid = CollisionGrid.emptyWithBorder()