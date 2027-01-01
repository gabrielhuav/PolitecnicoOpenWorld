package ovh.gabrielhuav.pow.features.interiores.escom.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import ovh.gabrielhuav.pow.features.interiores.escom.viewmodel.CollisionGrid
import ovh.gabrielhuav.pow.features.interiores.escom.viewmodel.InteriorViewModel

@Composable
fun DeportivoFutbolScreen(onExit: () -> Unit) {
    val grid = remember { DeportivoFutbolCollisionGrid }
    val viewModel: InteriorViewModel = androidx.hilt.navigation.compose.hiltViewModel<InteriorViewModel, InteriorViewModel.Factory>(
        creationCallback = { factory -> factory.create(grid) }
    )

    ovh.gabrielhuav.pow.features.audio.SonidoDeLugar(ovh.gabrielhuav.pow.features.map_exterior.world3d.SonidoMundo3d.AMBIENTE_CANCHA)
    InteriorScreenBase(
        viewModel = viewModel,
        backgroundAssetPath = "PLACES/deportivo_miguel_aleman/Campo_futbol.webp",
        title = androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.escom_football_field),
        onExit = onExit
    )
}

private val DeportivoFutbolCollisionGrid = CollisionGrid.emptyWithBorder()
