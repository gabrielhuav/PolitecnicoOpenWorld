package ovh.gabrielhuav.pow.features.settings.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import ovh.gabrielhuav.pow.data.repository.SettingsRepository
import ovh.gabrielhuav.pow.shared.recursos.Res
import ovh.gabrielhuav.pow.shared.recursos.tutorial_ext_title
import ovh.gabrielhuav.pow.shared.recursos.tutorial_int_title

/**
 * Puente Android para los flags de primera visita de los modos que aún son Android-only.
 * [onClosed] avisa cuando el jugador cierra el aviso (o el tutorial, si lo aceptó): el mundo abierto
 * espera a eso para arrancar la escolta de la M1 (D-18). No se llama si el aviso ya se había visto.
 */
@Composable
fun ControlsTutorialFirstRun(interior: Boolean, onClosed: () -> Unit = {}) {
    val context = LocalContext.current
    val repository = remember { SettingsRepository(context) }
    var showPrompt by remember {
        mutableStateOf(
            if (interior) {
                !repository.getTutorialInteriorSeen()
            } else {
                !repository.getTutorialExteriorSeen()
            },
        )
    }
    var showTutorial by remember { mutableStateOf(false) }
    val markSeen = {
        if (interior) repository.saveTutorialInteriorSeen()
        else repository.saveTutorialExteriorSeen()
    }
    // Si la pantalla se va con el tutorial abierto, el aviso ya quedó como visto y no volverá a salir:
    // se avisa igual, o la escolta de la M1 esperaría para siempre. Se lee `showTutorial` (el estado de
    // verdad) y no una copia de rememberUpdatedState: la copia solo se actualiza al recomponerse, y si se
    // acepta el aviso en el mismo frame en que el padre quita este componible, seguiría en false.
    val latestOnClosed by rememberUpdatedState(onClosed)
    DisposableEffect(Unit) { onDispose { if (showTutorial) latestOnClosed() } }
    if (showPrompt) {
        ControlsTutorialPrompt(
            onAccept = {
                showPrompt = false
                showTutorial = true
                markSeen()
            },
            onDecline = {
                showPrompt = false
                markSeen()
                onClosed()
            },
        )
    }
    if (showTutorial) {
        ControlsTutorialOverlay(
            titleRes = if (interior) Res.string.tutorial_int_title else Res.string.tutorial_ext_title,
            pages = if (interior) interiorTutorialPages() else exteriorTutorialPages(),
            onDismiss = {
                showTutorial = false
                onClosed()
            },
        )
    }
}
