package ovh.gabrielhuav.pow.features.audio

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import ovh.gabrielhuav.pow.features.map_exterior.world3d.SonidoMundo3d

// Sonidos de las pantallas que no son el mapa. Ninguna dibuja nada: se ponen una vez en la pantalla y suenan mientras esté a la vista.

/** El ruido de fondo de un interior. Con [conPuerta] se oye la puerta de madera al entrar y al salir. */
@Composable
fun SonidoDeLugar(sonido: SonidoMundo3d, conPuerta: Boolean = false) {
    val audio = SoundManager.getInstance(LocalContext.current)
    val duenio = remember { Any() }
    LaunchedEffect(sonido) { audio.enterPlace(duenio, sonido) }
    DisposableEffect(Unit) {
        if (conPuerta) audio.playEffect(SonidoMundo3d.PUERTA_MADERA_CERRAR, volume = 0.7f)
        onDispose {
            audio.leavePlace(duenio)
            if (conPuerta) audio.playEffect(SonidoMundo3d.PUERTA_MADERA_ABRIR)
        }
    }
}

/** La cantina: el ruido del lugar y cada bebida, que se destapa y se toma. */
@Composable
fun SonidoDeCantina(bebidas: Int) {
    SonidoDeLugar(SonidoMundo3d.AMBIENTE_CANTINA)
    val audio = SoundManager.getInstance(LocalContext.current)
    var antes by remember { mutableIntStateOf(bebidas) }
    LaunchedEffect(bebidas) {
        if (bebidas > antes) {
            audio.playEffect(SonidoMundo3d.ABRIR_REFRESCO)
            audio.playEffect(SonidoMundo3d.BEBER, delayMs = 700L)
        }
        antes = bebidas
    }
}

/**
 * Una estación de metro o metrobús: el andén, la recarga ([conBoleto]), el torniquete ([cruzando]: el juego lleva al jugador), el
 * aviso y las puertas al subir ([abordando]) y el vagón mientras se escoge a dónde ir ([viajando]).
 */
@Composable
fun SonidoDeEstacion(conBoleto: Boolean, cruzando: Boolean, abordando: Boolean, viajando: Boolean) {
    SonidoDeLugar(if (viajando) SonidoMundo3d.AMBIENTE_VAGON_MOVIMIENTO else SonidoMundo3d.AMBIENTE_ANDEN_METRO)
    val audio = SoundManager.getInstance(LocalContext.current)
    AlPasar(conBoleto) { audio.playEffect(SonidoMundo3d.MONEDA) }
    AlPasar(cruzando) { audio.playEffect(SonidoMundo3d.TORNIQUETE, delayMs = 250L) }
    AlPasar(abordando) { audio.playEffect(SonidoMundo3d.AVISO_METRO) }
    AlPasar(viajando) { audio.playEffect(SonidoMundo3d.PUERTAS_METRO) }
}

/** Un aviso cuando queda poca vida: suena al bajar de la raya y no se repite hasta recuperarse. */
@Composable
fun SonidoDePocaVida(vida: Float) {
    val audio = SoundManager.getInstance(LocalContext.current)
    AlPasar(vida > 0f && vida < 25f) { audio.playEffect(SonidoMundo3d.ENERGIA_BAJA) }
}

/** Corre [hacer] cuando [pasa] cambia de falso a verdadero; si ya empezó verdadero, no. */
@Composable
private fun AlPasar(pasa: Boolean, hacer: () -> Unit) {
    var antes by remember { mutableStateOf(pasa) }
    LaunchedEffect(pasa) {
        if (pasa && !antes) hacer()
        antes = pasa
    }
}
