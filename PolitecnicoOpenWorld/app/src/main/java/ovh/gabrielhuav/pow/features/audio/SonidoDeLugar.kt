package ovh.gabrielhuav.pow.features.audio

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import ovh.gabrielhuav.pow.domain.models.interior.PowerRules
import ovh.gabrielhuav.pow.domain.models.survival.SearchProfile
import ovh.gabrielhuav.pow.domain.models.zombie.GeneratedInteriors
import ovh.gabrielhuav.pow.domain.models.zombie.ZombieRoomCatalog
import ovh.gabrielhuav.pow.features.map_exterior.world3d.SonidoMundo3d

// Sonidos de las pantallas que no son el mapa. Ninguna dibuja nada: se ponen una vez en la pantalla y suenan mientras esté a la vista.

/** El ruido de fondo de un interior (`null` = ninguno). Con [conPuerta] se oye la puerta de madera al entrar y al salir. */
@Composable
fun SonidoDeLugar(sonido: SonidoMundo3d?, conPuerta: Boolean = false) {
    val audio = SoundManager.getInstance(LocalContext.current)
    val duenio = remember { Any() }
    LaunchedEffect(sonido) { if (sonido == null) audio.leavePlace(duenio) else audio.enterPlace(duenio, sonido) }
    DisposableEffect(Unit) {
        if (conPuerta) audio.playEffect(SonidoMundo3d.PUERTA_MADERA_CERRAR, volume = 0.7f)
        onDispose {
            audio.leavePlace(duenio)
            if (conPuerta) audio.playEffect(SonidoMundo3d.PUERTA_MADERA_ABRIR)
        }
    }
}

/** A qué suena en paz cada sala de [ZombieRoomCatalog]; `null` = a nada (los vestíbulos, la ENCB con su música y lo que no es escuela). */
internal fun fondoDeSala(sala: String, supervivencia: Boolean): SonidoMundo3d? = when (sala) {
    "za_auditorio", ZombieRoomCatalog.ESCOM_SALON_M2_ID -> SonidoMundo3d.AMBIENTE_SALON_CLASES_VACIO
    "za_biblioteca" -> SonidoMundo3d.AMBIENTE_BIBLIOTECA
    "za_cafeteria", "za_palapas" -> SonidoMundo3d.AMBIENTE_CAFETERIA
    "za_edificio", "fes_edificio" -> SonidoMundo3d.AMBIENTE_CAMPUS_PASILLO
    "za_canchas_futbol" -> SonidoMundo3d.AMBIENTE_CANCHA
    // Los edificios del campus a los que se entra desde el mundo 3D; con supervivencia nadie anda por los pasillos.
    else -> SonidoMundo3d.AMBIENTE_CAMPUS_PASILLO.takeIf { !supervivencia && GeneratedInteriors.parse(sala)?.profile == SearchProfile.ESCUELA }
}

/** Lo que dura el arranque de la planta de luz: después sigue el ruido de la marcha. */
private const val ARRANQUE_PLANTA_MS = 1_850L

/** Cuánto falta para oír la marcha de una planta a la que le [queda] este tiempo de gasolina (ms): 0 si ya llevaba rato encendida. */
internal fun faltaParaLaMarcha(queda: Long): Long = (ARRANQUE_PLANTA_MS - (PowerRules.GENERATOR_MS - queda)).coerceAtLeast(0L)

/**
 * El fondo de la sala de un edificio: la planta de luz mientras tenga gasolina ([plantaHasta], reloj real) y, si no, el del lugar
 * cuando está [enPaz]. [callado] = el jugador murió.
 */
@Composable
fun SonidoDeSala(sala: String, enPaz: Boolean, callado: Boolean, supervivencia: Boolean, plantaHasta: Long) {
    var conPlanta by remember { mutableStateOf(false) }
    LaunchedEffect(plantaHasta) {
        val queda = plantaHasta - SystemClock.elapsedRealtime()
        if (queda > 0L) {
            delay(faltaParaLaMarcha(queda))
            conPlanta = true
            while (SystemClock.elapsedRealtime() < plantaHasta) delay(500L)
        }
        conPlanta = false
    }
    val fondo = remember(sala, supervivencia) { fondoDeSala(sala, supervivencia) }
    SonidoDeLugar(if (callado) null else if (conPlanta) SonidoMundo3d.PLANTA_LUZ_MARCHA else fondo.takeIf { enPaz })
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

/** El fondo de una estación: el vagón, el tren que entra, el andén o, antes del torniquete, la taquilla. */
internal fun fondoDeEstacion(viajando: Boolean, llegaTren: Boolean, enAnden: Boolean): SonidoMundo3d = when {
    viajando -> SonidoMundo3d.AMBIENTE_VAGON_MOVIMIENTO
    llegaTren -> SonidoMundo3d.AMBIENTE_METRO_FRENADO
    enAnden -> SonidoMundo3d.AMBIENTE_ANDEN_METRO
    else -> SonidoMundo3d.AMBIENTE_METRO_TAQUILLA
}

/**
 * Una estación de metro o metrobús: su fondo, la recarga ([conBoleto]), el torniquete ([cruzando]: el juego lleva al jugador), el
 * aviso y las puertas al subir ([abordando]) y el mapa mientras se escoge a dónde ir ([viajando]).
 */
@Composable
fun SonidoDeEstacion(conBoleto: Boolean, cruzando: Boolean, abordando: Boolean, viajando: Boolean, llegaTren: Boolean = false) {
    // Quien llega en tren ya trae boleto y aparece en el andén; al salir por el torniquete el boleto se acaba.
    var enAnden by remember { mutableStateOf(conBoleto) }
    LaunchedEffect(conBoleto, cruzando) { enAnden = conBoleto && (enAnden || cruzando) }
    SonidoDeLugar(fondoDeEstacion(viajando, llegaTren, enAnden))
    val audio = SoundManager.getInstance(LocalContext.current)
    AlPasar(conBoleto) { audio.playVariant(SonidoMundo3d.MONEDA) }
    AlPasar(cruzando) { audio.playEffect(SonidoMundo3d.TORNIQUETE, delayMs = 250L) }
    AlPasar(abordando) { audio.playEffect(SonidoMundo3d.AVISO_METRO) }
    AlPasar(viajando) {
        audio.playEffect(SonidoMundo3d.PUERTAS_METRO)
        audio.playEffect(SonidoMundo3d.UI_MAPA_ABRIR, delayMs = 500L)
    }
    AlPasar(!viajando) { audio.playEffect(SonidoMundo3d.UI_MAPA_CERRAR) }
}

/** Sale la pantalla de misión fallida. */
@Composable
fun SonidoDeMisionFallida(falla: Boolean) {
    val audio = SoundManager.getInstance(LocalContext.current)
    LaunchedEffect(falla) { if (falla) audio.playEffect(SonidoMundo3d.UI_MISION_FALLA) }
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
