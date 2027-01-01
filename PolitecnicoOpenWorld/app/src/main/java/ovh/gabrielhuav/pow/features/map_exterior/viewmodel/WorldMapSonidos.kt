package ovh.gabrielhuav.pow.features.map_exterior.viewmodel

import android.os.SystemClock
import ovh.gabrielhuav.pow.domain.models.geo.GeoPoint
import ovh.gabrielhuav.pow.domain.models.map.DoorAction
import ovh.gabrielhuav.pow.domain.models.map.Npc
import ovh.gabrielhuav.pow.domain.models.map.NpcType
import ovh.gabrielhuav.pow.domain.models.survival.BlackoutRules
import ovh.gabrielhuav.pow.domain.models.survival.DayRules
import ovh.gabrielhuav.pow.domain.models.survival.MeleeRules
import ovh.gabrielhuav.pow.domain.models.survival.StreetFood
import ovh.gabrielhuav.pow.domain.models.survival.Weather
import ovh.gabrielhuav.pow.domain.models.survival.WeaponKind
import ovh.gabrielhuav.pow.features.map_exterior.ui.components.PlayerSkin
import ovh.gabrielhuav.pow.features.map_exterior.world3d.MezclaSonido3d
import ovh.gabrielhuav.pow.features.map_exterior.world3d.ReglasGente
import ovh.gabrielhuav.pow.features.map_exterior.world3d.SonidoMundo3d
import kotlin.random.Random

// Qué suena con cada acción del jugador. Lo que pasa solo en el mundo 3D (motores, pasos, choques) lo decide MezclaSonido3d.

/** Nombre corto para pedir un sonido desde este paquete: `soundManager.playEffect(Son.MARTILLO)`. */
internal typealias Son = SonidoMundo3d

/** Dónde empieza la caída del golpe: el mismo momento en que pega. */
private const val GOLPE_MS = 300L
/** Edificios con puerta de madera; las escuelas, bodegas y cocheras la traen de metal. */
private val CON_MADERA = setOf("house", "residential", "apartments", "office", "library", "church")
private val CON_FILO = setOf(WeaponKind.CUCHILLO, WeaponKind.MACHETE, WeaponKind.HACHA)
private val DE_MADERA = setOf(WeaponKind.PALO, WeaponKind.PALO_CLAVOS, WeaponKind.BATE)

/** Hasta dónde llega cada cosa, en metros. */
private const val ALCANCE_DISPARO = 140.0
private const val ALCANCE_BALA = 40.0
private const val ALCANCE_PUERTA = 25.0
private const val ALCANCE_CAIDA = 30.0
private const val CERCA_DEL_GATO = 5.0

/** Los eventos del mapa estrenan sonidos en 3D y con supervivencia; el mapa plano clásico suena como siempre. */
internal val WorldMapViewModel.conSonidosNuevos: Boolean get() = en3d || survivalManager.state.value.enabled
/** ¿Se oye lo que pasa solo en la calle? El juego sigue corriendo detrás de los menús y los interiores. */
private val WorldMapViewModel.seOyeLaCalle: Boolean get() = worldMapForeground && conSonidosNuevos

/** Algo que pasa en [donde]: más bajito mientras más lejos; a [metros] ya no se oye. */
private fun WorldMapViewModel.sonarEn(donde: GeoPoint, metros: Double, primero: SonidoMundo3d) {
    val aqui = _uiState.value.currentLocation ?: return
    val fuerza = 1f - (aqui.distanceToAsDouble(donde) / metros).toFloat()
    if (seOyeLaCalle && fuerza > 0f) soundManager.playVariant(primero, volume = fuerza)
}

// ── Pelear ──────────────────────────────────────────────────────────────────
/** El primero de la familia que suena al pegar con [arma]: al aire (![dio]), contra la lámina de un [coche] o contra alguien. */
internal fun sonidoDeGolpe(arma: WeaponKind, dio: Boolean, coche: Boolean = false): SonidoMundo3d = when {
    !dio -> if (arma in CON_FILO) Son.FILO_AIRE_1 else Son.GOLPE_FALLADO_1
    arma == WeaponKind.PUNOS -> Son.GOLPE_PUNO_1
    coche -> Son.BATE_LAMINA_1
    arma in CON_FILO -> Son.FILO_GOLPE_1
    arma == WeaponKind.SARTEN -> Son.SARTEN_GOLPE_1
    arma == WeaponKind.PALO || arma == WeaponKind.PALO_CLAVOS -> Son.PALO_GOLPE_1
    else -> Son.BATE
}

/** Golpe cuerpo a cuerpo a lo más cercano que haya a [radio] grados; si no hay nada, al aire. Con puños, una de cada cuatro es patada. */
internal fun WorldMapViewModel.sonarGolpe(arma: WeaponKind, radio: Double) {
    val e = _uiState.value
    val aqui = e.currentLocation ?: return
    var cerca: Npc? = null
    var d = radio
    for (n in e.npcs) if (!n.isDying && distance(aqui, n.location) <= d) { cerca = n; d = distance(aqui, n.location) }
    val dio = cerca != null || prankedyManager.location?.let { distance(aqui, it) <= radio } == true
    val coche = cerca?.type == NpcType.CAR || cerca?.type == NpcType.POLICE_CAR
    val patada = dio && arma == WeaponKind.PUNOS && Random.nextInt(4) == 0
    soundManager.playVariant(if (patada) Son.GOLPE_PATADA_1 else sonidoDeGolpe(arma, dio, coche), if (dio) GOLPE_MS else GOLPE_MS / 2)
    if (conSonidosNuevos && e.selectedSkin == PlayerSkin.robot) soundManager.playEffect(Son.COMBATE_ROBOT_ATAQUE)
    bufarGato(aqui)
}

/** El palo o el bate se rompe con este golpe. */
internal fun WorldMapViewModel.sonarArmaRota(arma: WeaponKind) {
    if (arma in DE_MADERA) soundManager.playVariant(Son.MADERA_ROMPE_1, GOLPE_MS)
}

internal fun WorldMapViewModel.sonarDisparo() {
    soundManager.playVariant(Son.DISPARO_CERCANO_1)
    _uiState.value.currentLocation?.let { bufarGato(it) }
}

/** La bala que no le dio a nadie: a un coche si hay uno enfrente a [radio] grados; si no, al suelo. */
internal fun WorldMapViewModel.sonarBalaPerdida(desde: GeoPoint, radio: Double) {
    val derecha = _uiState.value.isPlayerFacingRight
    val coche = remoteEntities.values.filter {
        (it.type == NpcType.CAR || it.type == NpcType.POLICE_CAR) && distance(desde, it.location) <= radio &&
            MeleeRules.inFront(derecha, it.location.latitude - desde.latitude, it.location.longitude - desde.longitude)
    }.minByOrNull { distance(desde, it.location) }
    if (coche != null) sonarEn(coche.location, ALCANCE_BALA, Son.BALA_LAMINA_1) else if (seOyeLaCalle) soundManager.playVariant(Son.BALA_CONCRETO_1)
}

/** El gato le bufa a quien pega o dispara junto a él. */
private fun WorldMapViewModel.bufarGato(aqui: GeoPoint) {
    if (!conSonidosNuevos) return
    if (_uiState.value.npcs.any { it.type == NpcType.CAT && aqui.distanceToAsDouble(it.location) <= CERCA_DEL_GATO }) soundManager.playEffect(Son.GATO_BUFA, GOLPE_MS)
}

/** Lastimaron al jugador: de los personajes que se pueden escoger, solo el robot tiene voz. */
internal fun WorldMapViewModel.sonarDolor() {
    if (seOyeLaCalle && _uiState.value.selectedSkin == PlayerSkin.robot) soundManager.playEffect(Son.COMBATE_ROBOT_DOLOR)
}

/** Un policía a pie le pega al jugador. Solo en 3D se ve si es hombre o mujer: los mapas planos usan un solo dibujo. */
internal fun WorldMapViewModel.sonarPolicia(id: String) {
    if (!seOyeLaCalle) return
    val mujer = en3d && !ReglasGente.deGuion(id) && "mujer" in ReglasGente.policia(id)
    soundManager.playVariant(if (mujer) Son.COMBATE_POLICIA_M_ATAQUE_1 else Son.COMBATE_POLICIA_H_ATAQUE)
}

internal fun WorldMapViewModel.sonarDisparoLejano(desde: GeoPoint) = sonarEn(desde, ALCANCE_DISPARO, Son.DISPARO_LEJANO_1)

/** Hay un zombi cerca. */
internal fun WorldMapViewModel.sonarZombiCerca() {
    if (conSonidosNuevos) soundManager.playVariant(Son.ZOMBI_GEMIDO_1) else soundManager.playZombieNear()
}

internal fun WorldMapViewModel.sonarMordida() { if (seOyeLaCalle) soundManager.playVariant(Son.ZOMBI_ATAQUE_1) }

/** En 3D suena al verlo caer (`MezclaSonido3d`). */
internal fun WorldMapViewModel.sonarZombiMuerto(donde: GeoPoint) { if (!en3d) sonarEn(donde, ALCANCE_CAIDA, Son.ZOMBI_CAE_1) }

// ── Puertas ─────────────────────────────────────────────────────────────────
internal fun WorldMapViewModel.sonarPuerta(accion: DoorAction, puerta: String) {
    if (accion == DoorAction.FORCE) soundManager.playVariant(Son.REJA_GOLPE_1)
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
        delayMs = if (accion == DoorAction.FORCE) GOLPE_REJA_MS else 0L,
    )
}

/** Los zombis golpean las tablas de la puerta que está en [donde], o acaban de tirarla ([rota]). */
internal fun WorldMapViewModel.sonarTablas(donde: GeoPoint, rota: Boolean) =
    sonarEn(donde, ALCANCE_PUERTA, if (rota) Son.MADERA_ROMPE_1 else Son.BATE_MADERA_1)

// ── Dinero y comida ─────────────────────────────────────────────────────────
/** De aquí para arriba se paga con billete. */
private const val CON_BILLETE = 28
private const val PAGAR_MS = 650L
/** El dinero del marcador cambia después de que suena lo que lo dio o lo cobró. */
private const val DINERO_MS = 450L
/** El golpe de la palanca antes de que la reja ceda. */
private const val GOLPE_REJA_MS = 900L

/** Lo que se oye mientras sirven [comida] y cuánto tarda, en milisegundos. */
internal fun sonidoAlServir(comida: StreetFood): Pair<SonidoMundo3d, Long> = when (comida) {
    StreetFood.TAMAL -> Son.DESTAPAR_VAPORERA to 1_550L
    StreetFood.ATOLE -> Son.SERVIR_ATOLE to 1_750L
    else -> Son.SERVIR_PLATO_1 to 750L
}

/** Paga en el puesto, le sirven y se lo come; el atole se bebe. */
internal fun WorldMapViewModel.sonarCompra(comida: StreetFood) {
    val (servir, tarda) = sonidoAlServir(comida)
    soundManager.playVariant(if (comida.price >= CON_BILLETE) Son.BILLETE else Son.MONEDA)
    soundManager.playEffect(Son.COMPRAR_COMIDA, PAGAR_MS)
    soundManager.playVariant(servir, PAGAR_MS)
    soundManager.playVariant(if (comida == StreetFood.ATOLE) Son.BEBER else Son.COMER, PAGAR_MS + tarda)
}

internal fun WorldMapViewModel.sonarDinero(cuanto: Int) {
    if (conSonidosNuevos) soundManager.playEffect(if (cuanto > 0) Son.UI_DINERO_SUBE else Son.UI_DINERO_BAJA, DINERO_MS)
}

// ── El coche ────────────────────────────────────────────────────────────────
internal fun WorldMapViewModel.sonarMotorMuerto() { if (seOyeLaCalle) soundManager.playEffect(Son.MOTOR_MUERE) }

/** Sacan a alguien del coche: el jugador a quien manejaba, o al jugador. */
internal fun WorldMapViewModel.sonarJalon() { if (seOyeLaCalle) soundManager.playVariant(Son.ROBAR_COCHE_JALON_1) }

private var proximoRoce = 0L

/** El coche raspa una pared sin pararse. Se llama en cada vuelta mientras dura el roce. */
internal fun WorldMapViewModel.sonarRoce(fuerza: Float) {
    val ahora = SystemClock.elapsedRealtime()
    if (!worldMapForeground || ahora < proximoRoce) return
    proximoRoce = ahora + 1_500L
    soundManager.playEffect(Son.RASPON_LAMINA, volume = fuerza.coerceIn(0.3f, 1f))
}

// ── Avisos y clima ──────────────────────────────────────────────────────────
private var proximaZona = 0L

/** Cambió el nombre del lugar en pantalla. Descansa un minuto: en las orillas el nombre va y viene. */
internal fun WorldMapViewModel.sonarZonaNueva() {
    val ahora = SystemClock.elapsedRealtime()
    if (!worldMapForeground || !mundoListo || ahora < proximaZona) return
    proximaZona = ahora + 60_000L
    soundManager.playEffect(Son.UI_ZONA_NUEVA)
}

private var proximoTrueno = 0L

/**
 * Lluvia, truenos, fogata y noche sin luz del modo supervivencia en los mapas planos: con el mundo 3D a la vista todo eso lo pone su
 * mezcla. Se llama en cada vuelta: solo hace algo cuando cambian.
 */
internal fun WorldMapViewModel.sonarSupervivencia(enPausa: Boolean) {
    val s = survivalManager.state.value
    val activa = s.enabled && !enPausa
    val llueve = activa && s.weather == Weather.RAIN
    val aOscuras = activa && _uiState.value.nightAlpha > 0.05f && BlackoutRules.active(DayRules.daysSurvived(s.activeMs))
    val cielo = if (llueve) MezclaSonido3d.lluviaDe(_uiState.value.gameHour) else if (aOscuras) Son.AMBIENTE_APAGON else null
    soundManager.setWeatherSounds(cielo, llueve, activa && _uiState.value.survivalWarm)
    if (!llueve || en3d) { proximoTrueno = 0L; return }
    val ahora = SystemClock.elapsedRealtime()
    if (ahora < proximoTrueno) return
    if (proximoTrueno != 0L) soundManager.playVariant(Son.TRUENO_1, volume = 0.4f + Random.nextFloat() * 0.5f)
    proximoTrueno = ahora + 20_000L + Random.nextLong(40_000L)
}
