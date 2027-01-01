package ovh.gabrielhuav.pow.features.map_exterior.viewmodel

import android.os.SystemClock
import ovh.gabrielhuav.pow.domain.models.map.DoorAction
import ovh.gabrielhuav.pow.domain.models.survival.StreetFood
import ovh.gabrielhuav.pow.domain.models.survival.Weather
import ovh.gabrielhuav.pow.domain.models.survival.WeaponKind
import ovh.gabrielhuav.pow.features.map_exterior.world3d.MezclaSonido3d
import ovh.gabrielhuav.pow.features.map_exterior.world3d.SonidoMundo3d
import kotlin.random.Random

// Qué suena con cada acción del jugador. Lo que pasa solo en el mundo 3D (motores, pasos, choques) lo decide MezclaSonido3d.

/** Nombre corto para pedir un sonido desde este paquete: `soundManager.playEffect(Son.MARTILLO)`. */
internal typealias Son = SonidoMundo3d

/** Dónde empieza la caída del golpe: el mismo momento en que pega. */
private const val GOLPE_MS = 300L
/** Edificios con puerta de madera; las escuelas, bodegas y cocheras la traen de metal. */
private val CON_MADERA = setOf("house", "residential", "apartments", "office", "library", "church")

/** Golpe cuerpo a cuerpo: con puños o patadas, o con lo que se traiga en la mano; si no hay nadie a [radio] grados, al aire. */
internal fun WorldMapViewModel.sonarGolpe(arma: WeaponKind, radio: Double) {
    val aqui = _uiState.value.currentLocation ?: return
    val alcanza = _uiState.value.npcs.any { !it.isDying && distance(aqui, it.location) <= radio } ||
        prankedyManager.location?.let { distance(aqui, it) <= radio } == true
    when {
        !alcanza -> soundManager.playEffect(SonidoMundo3d.variante(Son.GOLPE_FALLADO_1, Random.nextInt(2)), GOLPE_MS / 2)
        arma == WeaponKind.PUNOS && Random.nextInt(4) == 0 -> soundManager.playEffect(SonidoMundo3d.variante(Son.GOLPE_PATADA_1, Random.nextInt(2)), GOLPE_MS)
        arma == WeaponKind.PUNOS -> soundManager.playEffect(SonidoMundo3d.variante(Son.GOLPE_PUNO_1, Random.nextInt(3)), GOLPE_MS)
        arma == WeaponKind.CUCHILLO || arma == WeaponKind.MACHETE -> soundManager.playPunch()
        else -> soundManager.playEffect(Son.BATE, GOLPE_MS)
    }
}

internal fun WorldMapViewModel.sonarPuerta(accion: DoorAction, puerta: String) {
    val id = puerta.substringBefore("_e").toLongOrNull()
    val madera = campusBaseFootprints.firstOrNull { it.id == id }?.buildingType in CON_MADERA
    soundManager.playEffect(
        when (accion) {
            DoorAction.ENTER, DoorAction.OPEN -> if (madera) Son.PUERTA_MADERA_ABRIR else Son.PUERTA_METALICA_ABRIR
            DoorAction.CLOSE -> if (madera) Son.PUERTA_MADERA_CERRAR else Son.PUERTA_METALICA_CERRAR
            DoorAction.FORCE -> Son.REJA_OXIDADA
            DoorAction.LOCK, DoorAction.UNLOCK -> Son.TOCAR_PUERTA
            DoorAction.BARRICADE, DoorAction.DISMANTLE -> Son.MARTILLO
        },
    )
}

/** Paga en el puesto y se lo come; el atole se bebe. */
internal fun WorldMapViewModel.sonarCompra(comida: StreetFood) {
    soundManager.playEffect(Son.MONEDA)
    soundManager.playEffect(if (comida == StreetFood.ATOLE) Son.BEBER else Son.COMER, 500L)
}

private var proximoTrueno = 0L

/** Lluvia, truenos y fogata del modo supervivencia. Se llama en cada vuelta: solo hace algo cuando cambian. */
internal fun WorldMapViewModel.sonarSupervivencia(enPausa: Boolean) {
    val s = survivalManager.state.value
    val activa = s.enabled && !enPausa
    val llueve = activa && s.weather == Weather.RAIN
    soundManager.setWeatherSounds(if (llueve) MezclaSonido3d.lluviaDe(_uiState.value.gameHour) else null, activa && _uiState.value.survivalWarm)
    if (!llueve) { proximoTrueno = 0L; return }
    val ahora = SystemClock.elapsedRealtime()
    if (ahora < proximoTrueno) return
    if (proximoTrueno != 0L) soundManager.playEffect(SonidoMundo3d.variante(Son.TRUENO_1, Random.nextInt(3)), volume = 0.4f + Random.nextFloat() * 0.5f)
    proximoTrueno = ahora + 20_000L + Random.nextLong(40_000L)
}
