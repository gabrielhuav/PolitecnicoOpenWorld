package ovh.gabrielhuav.pow.features.map_exterior.viewmodel

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import ovh.gabrielhuav.pow.domain.models.ai.Cajones3d
import ovh.gabrielhuav.pow.domain.models.ai.PrankedyPhase
import ovh.gabrielhuav.pow.domain.models.geo.GeoPoint
import ovh.gabrielhuav.pow.domain.models.map.ActiveCollectible
import ovh.gabrielhuav.pow.domain.models.map.CarModel
import ovh.gabrielhuav.pow.domain.models.map.CarVariantRules
import ovh.gabrielhuav.pow.domain.models.map.CollisionPolygon
import ovh.gabrielhuav.pow.domain.models.map.CollisionWall
import ovh.gabrielhuav.pow.domain.models.map.DriveInput
import ovh.gabrielhuav.pow.domain.models.map.DriveState
import ovh.gabrielhuav.pow.domain.models.map.ExteriorCollisionsConfig
import ovh.gabrielhuav.pow.domain.models.map.MapWay
import ovh.gabrielhuav.pow.domain.models.map.VehicleDimensions
import ovh.gabrielhuav.pow.domain.models.map.VehicleDriving
import ovh.gabrielhuav.pow.domain.models.map.isoInputToWorldAngle
import ovh.gabrielhuav.pow.domain.models.survival.SearchProfile
import ovh.gabrielhuav.pow.domain.models.zombie.GeneratedInteriors
import ovh.gabrielhuav.pow.features.interiores.zombies.viewmodel.InteriorLootBridge
import ovh.gabrielhuav.pow.features.map_exterior.world3d.Atorado3d
import ovh.gabrielhuav.pow.features.map_exterior.world3d.Calidad3d
import ovh.gabrielhuav.pow.features.map_exterior.world3d.Colonias3d
import ovh.gabrielhuav.pow.features.map_exterior.world3d.Letrero3d
import ovh.gabrielhuav.pow.features.map_exterior.world3d.METROS_POR_GRADO
import ovh.gabrielhuav.pow.features.map_exterior.world3d.Movimiento3d
import ovh.gabrielhuav.pow.features.map_exterior.world3d.Mundo3d
import ovh.gabrielhuav.pow.features.map_exterior.world3d.PaqueteCalles
import ovh.gabrielhuav.pow.features.map_exterior.world3d.anguloMundoDeJoystick
import ovh.gabrielhuav.pow.features.map_exterior.world3d.haciaLaCalle
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

// PARCIAL del WorldMapViewModel: MUNDO 3D (estilo de juego MUNDO_3D, proveedor WORLD_3D).
// El 3D es una VISTA más sobre el mismo estado: tráfico, policía, campaña y coleccionables corren igual que en los
// otros mapas. Aquí vive solo lo que cambia al verse desde el piso: velocidades reales, movimiento libre sin pegarse a
// la calle, choques contra las casas que se dibujan y la compuerta de carga. Ver README for IAS/MUNDO/04_MAP_EXTERIOR.md.

/** Dónde empieza el mundo abierto en 3D: la UAM Azcapotzalco. El punto fino (la plaza) viene en el campus horneado. */
object Inicio3d {
    const val LAT = 19.50325
    const val LON = -99.18730
    /** Metros alrededor de ese punto en los que se considera que el jugador acaba de aparecer. */
    const val RADIO = 25.0
}

/** Lo que el mundo 3D recuerda entre ticks. Lo posee el ViewModel. */
internal class Estado3d {
    /** Colisión que puso el 3D: si otro sistema la cambia, se vuelve a sumar la suya. */
    @Volatile var colisiones: ExteriorCollisionsConfig? = null
    var version = -1
    var lat = 0.0
    var lon = 0.0
    var campus: Pair<List<CollisionPolygon>, List<CollisionWall>> = Pair(emptyList(), emptyList())
    var aparecio = false
    /** El mundo ya se vio alguna vez en esta sesión: hasta entonces no se carga nada de 3D. */
    var abierto = false
    /** Mundo con el que se ajustó la población; `null` = la de los mapas planos. */
    var poblado: Mundo3d? = null
    var calidad: Calidad3d? = null
    /** Calles y mundo con los que se trazaron las rutas de las patrullas; `null` = las de los mapas planos. */
    var redPatrullas: List<MapWay>? = null
    var mundoPatrullas: Mundo3d? = null
    var callesPatrullas: List<MapWay>? = null
    var grafoPatrullas: GrafoCalles? = null
    var ticks = 0
    /** Mundo y lugar del tick anterior: con un mundo nuevo o un salto de lugar se revisa que no haya quedado dentro de una casa. */
    var revisado: Mundo3d? = null
    var antes: GeoPoint? = null
    /** Atropellos de gente de la calle que ya se cobraron (ver `Escena3d.atropellos`). */
    var atropellos = 0
    /** Puertas de los edificios del mundo cargado, ya como objetos con los que se interactúa. */
    var mundoPuertas: Mundo3d? = null
    var puertas: List<ActiveCollectible> = emptyList()
    /** Modelo del puesto de comida que está al alcance y cuándo se buscó (WorldMapStreetFood.kt). */
    @Volatile var puestoComida: String? = null
    var puestoBuscadoMs = 0L
    val avisoPrevio = EsperaAviso()
    /** Cuánto empuja la palanca quien va a pie (0..1; la cruceta cuenta como a fondo) y si con eso va trotando. */
    @Volatile var palancaAPie = 1f
    var trota = true
    /** Dónde va el volante (-1 izquierda, 1 derecha), si el coche está atorado y si el jugador ya pidió bajarse pero falta frenar. */
    var volante = 0f
    val atorado = Atorado3d()
    @Volatile var bajando = false
    /** Nombre del lugar o la calle donde está el jugador, para el letrero de la pantalla. */
    val lugar = MutableStateFlow("")
    val letrero = Letrero3d()
}

internal val WorldMapViewModel.en3d: Boolean get() = _uiState.value.mapProvider == MapProvider.WORLD_3D

/** Letrero del lugar para la pantalla (campus, plaza o calle). */
val WorldMapViewModel.lugar3d: StateFlow<String> get() = estado3d.lugar

/** Convierte la dirección del control en pantalla a la del mundo, según cómo se esté viendo el mapa. */
internal fun WorldMapViewModel.anguloDeMundo(angulo: Double): Double = when (_uiState.value.mapProvider) {
    MapProvider.ISOMETRIC -> isoInputToWorldAngle(angulo)
    MapProvider.WORLD_3D -> anguloMundoDeJoystick(angulo, motor3d.camara.yaw)
    else -> angulo
}

/** Velocidad máxima del coche del jugador en la vista actual (grados por tick). */
internal val WorldMapViewModel.topeCoche: Double get() = if (en3d) Movimiento3d.COCHE_MAX_GRADOS else MAX_SPEED

/** Cuánto se encoge el paso de policías, multitudes y zombis en 3D, para que corran como personas. */
internal val WorldMapViewModel.pasoNpc: Double get() = if (en3d) Movimiento3d.ESCALA_A_PIE else 1.0

private const val METROS_REFRESCO = 28.0
private const val RADIO_CHOQUES = 115f
private const val ESPERA_MUNDO_MS = 30_000L
/** Rumbos que se prueban al rozar una pared con el coche, en grados. */
private val ROCES = floatArrayOf(10f, -10f, 22f, -22f, 38f, -38f)

private fun metros(a: GeoPoint, lat: Double, lon: Double): Double {
    val dy = (a.latitude - lat) * METROS_POR_GRADO
    val dx = (a.longitude - lon) * METROS_POR_GRADO * cos(Math.toRadians(lat))
    return kotlin.math.sqrt(dx * dx + dy * dy)
}

/** Tras una carga, lo que se tarda de más en que un granadero descubra al jugador. */
internal const val GRACIA_SIGILO_MS = 6000L

/** ¿Ya terminó de cargar el mundo (calles, mapa y gente)? Hasta entonces nada persigue ni descubre al jugador. */
internal val WorldMapViewModel.mundoListo: Boolean
    get() = _uiState.value.run { isRoadNetworkReady && isMapReady && npcsWarmedUp }

/** Mantiene el mundo 3D al día: ciudad alrededor del jugador, choques y letrero. Corre en cada tick del juego. */
internal fun WorldMapViewModel.mundo3dTick(location: GeoPoint) {
    val s = estado3d
    policeManager.escalaPaso = pasoNpc
    policeManager.escalaCoche = if (en3d) Movimiento3d.ESCALA_PATRULLA else 1.0
    policeManager.directoCerca = en3d
    campaignEscortPolice.escalaPaso = pasoNpc
    prankedyManager.escalaPaso = pasoNpc
    // En 3D el coche suena con su propio motor (Sonido3d); en los mapas planos sigue el de siempre.
    soundManager.setExternalCarEngine(en3d && s.abierto && motor3d.sonido.disponible)
    if (!en3d) { quitarChoques3d(); poblar3d(null); patrullasPorLaCalle(null); return }
    if (!_uiState.value.isRoadNetworkReady) return
    // El juego corre desde el menú: quien solo entra a las peleas no debe pagar la memoria de la ciudad.
    if (!s.abierto && !worldMapForeground) return
    s.abierto = true
    val motor = motor3d
    motor.asegurar(location, roadNetwork, _uiState.value.campusFootprints)
    val mundo = motor.mundo ?: return
    if (!s.aparecio) { s.aparecio = true; if (colocarEnPlaza(location)) return }
    refrescarChoques3d(mundo, motor.version, location)
    if (sacarDeCasa(mundo, location)) return
    poblar3d(mundo)
    patrullasPorLaCalle(mundo)
    if (!_uiState.value.isDriving) { s.bajando = false; s.volante = 0f }
    if (s.ticks % 60 == 0) motor.levantar(mundo, mundo.proy.x(location.longitude), mundo.proy.z(location.latitude))
    if (s.ticks++ % 9 == 0) {
        val x = mundo.proy.x(location.longitude); val z = mundo.proy.z(location.latitude)
        val nombre = mundo.lugar(x, z, s.letrero.texto)
        val colonia = if (nombre == null) Colonias3d.cerca(location.latitude, location.longitude) else null
        if (s.letrero.poner(nombre, colonia, x, z, System.currentTimeMillis())) sonarZonaNueva()
        s.lugar.value = s.letrero.texto
    }
}

/** Quien llega de otro mapa, de una partida guardada o de un viaje puede caer dentro de una casa que allá no existía: sale a la calle. */
private fun WorldMapViewModel.sacarDeCasa(mundo: Mundo3d, location: GeoPoint): Boolean {
    val s = estado3d; val antes = s.antes
    val igual = s.revisado === mundo && antes != null && metros(antes, location.latitude, location.longitude) < METROS_SALTO
    s.revisado = mundo; s.antes = location
    // En la campaña los guiones ponen al jugador donde lo necesitan.
    if (igual || inCampaign) return false
    val libre = mundo.afuera(mundo.proy.x(location.longitude), mundo.proy.z(location.latitude), _uiState.value.isDriving) ?: return false
    val punto = mundo.proy.geo(libre[0], libre[1])
    s.antes = punto
    _uiState.update { it.copy(currentLocation = punto, vehicleSpeed = 0.0) }
    return true
}
private const val METROS_SALTO = 8.0

/** Primera aparición: del punto aproximado a la plaza del campus, mirando hacia donde se ve bien. */
private fun WorldMapViewModel.colocarEnPlaza(location: GeoPoint): Boolean {
    if (metros(location, Inicio3d.LAT, Inicio3d.LON) > Inicio3d.RADIO) return false
    val (punto, rumbo) = motor3d.recursos?.aparicion() ?: return false
    _uiState.update { it.copy(currentLocation = punto, playerMoveAngle = (Math.PI / 2 - rumbo).toFloat()) }
    motor3d.camara.mirarA(rumbo)
    return true
}

/** Gente y tráfico para una vista que alcanza cientos de metros; `null` devuelve la población normal de los demás mapas. */
private fun WorldMapViewModel.poblar3d(mundo: Mundo3d?) {
    if (mundo === estado3d.poblado && motor3d.calidad == estado3d.calidad) return
    estado3d.poblado = mundo; estado3d.calidad = motor3d.calidad
    npcAiManager.densidad3d = if (mundo == null) 0f else if (motor3d.calidad == Calidad3d.BAJA) 0.6f else 1f
    npcAiManager.sinCoches = mundo?.callesDeCampus.orEmpty()
    npcAiManager.cajones3d = mundo?.takeIf { it.cajones.isNotEmpty() }?.let { Cajones3d(it.cajones) }
    npcAiManager.banquetaDe = mundo?.let { m -> { id -> m.banquetaDe(id) } }
    npcAiManager.aLaVista = mundo?.let { m -> { lat, lon -> motor3d.camara.veria(m.proy.x(lon), m.proy.z(lat), DISTANCIA_APARECER) } }
}

/**
 * En 3D las patrullas siguen solo calles de coches: por los andadores y por lo que quedó dentro de un campus se topaban con una barda y nunca
 * llegaban. Con `null` (mapas planos) usan la red completa.
 */
private fun WorldMapViewModel.patrullasPorLaCalle(mundo: Mundo3d?) {
    val s = estado3d; val red = roadNetwork
    if (mundo == null) {
        if (s.mundoPatrullas != null) { s.mundoPatrullas = null; s.redPatrullas = null; s.callesPatrullas = null; s.grafoPatrullas = null; indexedRefForCars = null }
        return
    }
    if (s.mundoPatrullas === mundo && s.redPatrullas === red) return
    s.mundoPatrullas = mundo; s.redPatrullas = red
    val calles = red.filter { it.isForCars && it.id !in mundo.callesDeCampus }
    s.callesPatrullas = calles; s.grafoPatrullas = trazarGrafo(calles); indexedRefForCars = null
}

/** Puertas de los edificios del campus: id = prefijo + número del edificio. */
internal const val PUERTA_3D = "puerta3d_"
internal const val METROS_PUERTA_3D = 3.5

/** Puertas de los campus como objetos con los que se interactúa (X); vacío fuera del 3D. */
internal fun WorldMapViewModel.puertas3d(): List<ActiveCollectible> {
    if (!en3d) return emptyList()
    val mundo = motor3d.mundo ?: return emptyList()
    val s = estado3d
    if (s.mundoPuertas !== mundo) {
        s.mundoPuertas = mundo
        s.puertas = mundo.puertas.map { ActiveCollectible(PUERTA_3D + it.edificio, it.nombre, "", "", it.lugar.latitude, it.lugar.longitude) }
    }
    return s.puertas
}

/** Entra al interior generado del edificio; al salir se vuelve al mismo punto. Los muebles solo dan cosas en supervivencia. */
internal fun WorldMapViewModel.entrarPorPuerta3d(id: String) {
    val p = motor3d.mundo?.puertas?.firstOrNull { PUERTA_3D + it.edificio == id } ?: return
    if (_uiState.value.isDriving) return
    if (survivalManager.state.value.enabled) connectInteriorLoot() else InteriorLootBridge.detach()
    val sala = GeneratedInteriors.idFor(p.edificio, SearchProfile.ESCUELA, p.ancho.toDouble(), p.fondo.toDouble())
    transitTeleportManager.beginEscomDoorFade("interiores_zombies?startRoom=$sala")
}

/** Más lejos que esto ya no se nota que alguien aparece de la nada. */
private const val DISTANCIA_APARECER = 95f

private fun WorldMapViewModel.refrescarChoques3d(mundo: Mundo3d, version: Int, location: GeoPoint) {
    val s = estado3d
    val actual = exteriorCollisions
    if (actual === s.colisiones && s.version == version && metros(location, s.lat, s.lon) < METROS_REFRESCO) return
    if (s.version != version) s.campus = mundo.colisionesCampus()
    val cerca = mundo.colisionesCiudad(mundo.proy.x(location.longitude), mundo.proy.z(location.latitude), RADIO_CHOQUES)
    val base = sinChoques3d(actual ?: ExteriorCollisionsConfig())
    val nueva = ExteriorCollisionsConfig(base.polygons + s.campus.first + cerca, base.walls + s.campus.second)
    s.version = version; s.lat = location.latitude; s.lon = location.longitude
    s.colisiones = nueva
    exteriorCollisions = nueva
}

private fun sinChoques3d(c: ExteriorCollisionsConfig) = ExteriorCollisionsConfig(
    c.polygons.filterNot { it.name.startsWith(Mundo3d.PREFIJO) }, c.walls.filterNot { it.name.startsWith(Mundo3d.PREFIJO) },
)

/** Al volver a otro mapa, las casas inventadas del 3D dejan de estorbar. */
private fun WorldMapViewModel.quitarChoques3d() {
    val s = estado3d
    if (s.colisiones == null) return
    exteriorCollisions = exteriorCollisions?.let(::sinChoques3d)
    s.colisiones = null; s.version = -1
}

/** Calles incluidas en la app para la zona, solo en 3D: el mundo abre igual sin internet. Bloqueante. */
internal fun WorldMapViewModel.callesIncluidas3d(location: GeoPoint): List<MapWay>? {
    if (!en3d) return null
    return PaqueteCalles.en(location.latitude, location.longitude)?.red?.takeIf { it.isNotEmpty() }
}

/** Compuerta de carga: espera a que la ciudad 3D alrededor del jugador esté lista, con su avance real. */
internal suspend fun WorldMapViewModel.esperarMundo3d() {
    withTimeoutOrNull(ESPERA_MUNDO_MS) {
        while (true) {
            val e = _uiState.value
            val l = e.currentLocation
            if (l != null && e.isRoadNetworkReady && motor3d.listoEn(l)) break
            val avance = motor3d.avance.coerceAtMost(0.98f)
            if (avance > e.mapLoadProgress) _uiState.update { it.copy(mapLoadProgress = avance) }
            delay(80)
        }
    }
}

/** Un paso a pie en 3D: velocidad de persona, dirección libre y resbalar por las paredes. */
internal fun WorldMapViewModel.caminar3d(location: GeoPoint, angulo: Double) {
    startMovementAction(null)
    val antes = _uiState.value.playerMoveAngle
    if (antes == null || abs(antes - angulo.toFloat()) > 0.02f) _uiState.update { it.copy(playerMoveAngle = angulo.toFloat()) }
    estado3d.trota = Movimiento3d.trota(estado3d.palancaAPie, estado3d.trota)
    val metros = (if (_uiState.value.isRunning) Movimiento3d.CORRER else if (estado3d.trota) Movimiento3d.TROTAR else Movimiento3d.CAMINAR) * Movimiento3d.TICK
    val mundo = motor3d.mundo; val escena = motor3d.escena
    val coches = worldVehicleColliders(location)
    val destino = Movimiento3d.paso(location, angulo, metros) {
        isFootMoveBlocked(location, it, coches) || mundo != null && (mundo.topaPie(location, it) ||
            escena.topaGente(mundo.proy.x(location.longitude), mundo.proy.z(location.latitude), mundo.proy.x(it.longitude), mundo.proy.z(it.latitude)))
    } ?: return
    _uiState.update { it.copy(currentLocation = destino) }
}

/** Un tick al volante en 3D: velocidades de ciudad, sin carril forzado, y las paredes raspan en vez de clavar el coche. */
internal fun WorldMapViewModel.conducir3dTick(location: GeoPoint) {
    val e = _uiState.value
    var abordando = e.prankedyBoarding
    if (abordando && System.currentTimeMillis() - prankedyBoardingStartMs > ESPERA_ABORDAR_MS) {
        _uiState.update { it.copy(prankedyBoarding = false) }
        abordando = false
    }
    val s = estado3d
    val palanca = Movimiento3d.palanca(stickX, stickY)
    val va = Movimiento3d.metrosPorSegundo(e.vehicleSpeed)
    // Pidió bajarse yendo rápido: el coche frena solo y, ya despacio, se baja.
    if (s.bajando && abs(va) <= Movimiento3d.PARA_BAJAR) { s.bajando = false; viewModelScope.launch(Dispatchers.Main) { onInteractButtonPressed() } }
    val gas = !s.bajando && (isGasPressed || palanca?.gas == true)
    val freno = if (s.bajando) va > 0.0 else isBrakePressed || palanca?.brake == true
    // El volante llega poco a poco a donde se le pide y a más velocidad gira menos: así no da latigazos en una recta.
    val pide = (palanca?.steerAmount ?: steerAmount).coerceIn(0f, 1f) *
        ((if (isSteeringRightPressed || palanca?.steerRight == true) 1f else 0f) - (if (isSteeringLeftPressed || palanca?.steerLeft == true) 1f else 0f))
    s.volante = Movimiento3d.volante(s.volante, pide)
    val cabe = Movimiento3d.giroMaximo(va) / VehicleDriving.steerDegrees(e.vehicleSpeed, Movimiento3d.COCHE_MAX_GRADOS)
    val paso = VehicleDriving.step(
        DriveState(e.vehicleSpeed, e.vehicleRotation),
        DriveInput(
            gas = gas, brake = freno, steerLeft = s.volante < 0f, steerRight = s.volante > 0f,
            holdForBoarding = abordando,
            reverseOnly = debeBajarseCercaDeEscom(location),
            steerAmount = minOf(abs(s.volante), cabe),
        ),
        Movimiento3d.COCHE_MAX_GRADOS, Movimiento3d.COCHE_ACELERA_GRADOS, Movimiento3d.COCHE_FRENA_GRADOS,
    )
    val medidas = CarVariantRules.dimensionsFor(e.currentVehicleModel ?: CarModel.SEDAN, e.currentVehicleId.orEmpty())
    var velocidad = paso.speed
    var rumbo = paso.rotationDegrees
    var destino = pasoCoche3d(location, velocidad, rumbo, medidas)
    if (destino == null && velocidad != 0.0) {
        for (d in ROCES) {
            val r = rumbo + d
            val libre = pasoCoche3d(location, velocidad * 0.7, r, medidas) ?: continue
            destino = libre; rumbo = r; velocidad *= 0.93
            sonarRoce((abs(velocidad) / (Movimiento3d.COCHE_MAX_GRADOS * 0.5)).toFloat())
            break
        }
    }
    val mundo = motor3d.mundo
    if (mundo != null && s.atorado.revisar(mundo.proy.x(location.longitude), mundo.proy.z(location.latitude), (gas || freno) && !abordando)) {
        zafar(mundo, location, rumbo, medidas)?.let { ponerCoche(it, 0.0, rumbo); return }
    }
    if (destino == null) {
        // De frente contra la pared: sacude según el golpe y rebota un poco para poder girar.
        val golpazo = Movimiento3d.sacudida(Movimiento3d.metrosPorSegundo(velocidad))
        if (golpazo > 0f) { logVehicleCollision("mundo3d"); motor3d.camara.sacudir(golpazo) }
        ponerCoche(location, -velocidad * 0.12, rumbo)
        return
    }
    velocidad *= tumbarCosas(destino, velocidad, rumbo, medidas)
    val van = motor3d.escena.atropellos
    if (van != estado3d.atropellos) {
        estado3d.atropellos = van
        raiseWantedLevel(1)
        viewModelScope.launch(Dispatchers.Main) { fireImpactEffect() }
    }
    // El daño y los empujones se calibraron con la velocidad del mapa plano: se pasa la equivalente.
    val golpe = runOverNpcs(location, destino, velocidad * (MAX_SPEED / Movimiento3d.COCHE_MAX_GRADOS))
    if (golpe != null) {
        velocidad *= golpe.playerSpeedMultiplier
        val empujado = golpe.playerCenter
        val cabe = resolveVehicleStaticMovement(exteriorCollisions, location, empujado, rumbo, medidas).reachedTarget
        destino = if (cabe) empujado else location
    }
    ponerCoche(destino, velocidad, rumbo)
}

private const val ESPERA_ABORDAR_MS = 10_000L

/** Lugar a donde empujar un coche atorado: hacia el centro de la calle y, si ahí no cabe, hacia donde quepa. `null` = ni así. */
private fun WorldMapViewModel.zafar(mundo: Mundo3d, desde: GeoPoint, rumbo: Float, medidas: VehicleDimensions): GeoPoint? {
    val x = mundo.proy.x(desde.longitude); val z = mundo.proy.z(desde.latitude)
    val calle = mundo.plan.haciaLaCalle(x, z)
    for (giro in EMPUJONES) {
        val a = calle + giro
        val meta = mundo.proy.geo(x + sin(a) * Atorado3d.EMPUJON, z - cos(a) * Atorado3d.EMPUJON)
        if (mundo.topaCoche(desde, meta, rumbo, medidas.widthMeters, medidas.lengthMeters)) continue
        if (resolveVehicleStaticMovement(exteriorCollisions, desde, meta, rumbo, medidas).reachedTarget) return meta
    }
    return null
}
private val EMPUJONES = floatArrayOf(0f, 0.7f, -0.7f, 1.5f, -1.5f, 2.3f, -2.3f, 3.1f)

/** Bajarse en marcha: a más de 10 km/h primero frena. Verdadero = todavía no se baja. */
internal fun WorldMapViewModel.frenarParaBajar3d(): Boolean {
    if (!en3d || abs(Movimiento3d.metrosPorSegundo(_uiState.value.vehicleSpeed)) <= Movimiento3d.PARA_BAJAR) { estado3d.bajando = false; return false }
    estado3d.bajando = true
    return true
}

/** Cuánto empuja la palanca quien va a pie; al soltarla vuelve a 1, que es lo que vale la cruceta. */
fun WorldMapViewModel.palancaAPie3d(fuerza: Float) { estado3d.palancaAPie = fuerza }

/** Botes, letreros y puestos que el coche se lleva por delante. Devuelve qué fracción de la velocidad conserva. */
private fun WorldMapViewModel.tumbarCosas(donde: GeoPoint, velocidad: Double, rumbo: Float, medidas: VehicleDimensions): Double {
    val ms = velocidad * METROS_POR_GRADO / Movimiento3d.TICK
    if (abs(ms) < 0.6) return 1.0
    val motor = motor3d; val mundo = motor.mundo ?: return 1.0
    val queda = motor.derribar(
        mundo, mundo.proy.x(donde.longitude), mundo.proy.z(donde.latitude), Math.toRadians(rumbo.toDouble()).toFloat(),
        medidas.widthMeters.toFloat(), medidas.lengthMeters.toFloat(), ms.toFloat(),
    )
    if (queda < 0.88f) viewModelScope.launch(Dispatchers.Main) { fireImpactEffect() }
    return queda.toDouble()
}

private fun WorldMapViewModel.ponerCoche(donde: GeoPoint, velocidad: Double, rumbo: Float) = _uiState.update {
    it.copy(currentLocation = donde, vehicleSpeed = velocidad, vehicleRotation = (rumbo + 360f) % 360f)
}

/** Destino del coche si el paso cabe; `null` si choca con una pared, un edificio, un poste o un puesto. */
private fun WorldMapViewModel.pasoCoche3d(desde: GeoPoint, velocidad: Double, rumbo: Float, medidas: VehicleDimensions): GeoPoint? {
    val a = Math.toRadians(rumbo.toDouble())
    val meta = GeoPoint(
        desde.latitude + cos(a) * velocidad,
        desde.longitude + sin(a) * velocidad * VehicleDriving.longitudeScale(desde.latitude),
    )
    if (motor3d.mundo?.topaCoche(desde, meta, rumbo, medidas.widthMeters, medidas.lengthMeters) == true) return null
    val r = exteriorCollisions.resolveVehicleDrivingStep(from = desde, headingTarget = meta, roadAdjustedTarget = meta, headingDegrees = rumbo, dimensions = medidas)
    return if (r.reachedTarget) r.position else null
}

/** Escolta de la misión 1: a menos de 50 m de la ESCOM el coche solo da reversa, hay que entrar a pie. */
private fun WorldMapViewModel.debeBajarseCercaDeEscom(location: GeoPoint): Boolean {
    if (!inCampaign) return false
    val c = ovh.gabrielhuav.pow.domain.models.campaign.MissionCatalog
    val id = _uiState.value.currentObjective?.id
    if (id != c.ESCOLTAR_PRANKEDY.id && id != c.INGRESAR_ESCOM.id) return false
    return location.distanceToAsDouble(GeoPoint(c.ESCOM_FORCEWALK_LAT, c.ESCOM_FORCEWALK_LON)) <= c.ESCOM_FORCEWALK_RADIUS_M
}

/** Mundo libre en 3D: después de una campaña se vuelve a empezar en la UAM Azcapotzalco. */
fun WorldMapViewModel.volverAlInicio3d() {
    if (!en3d) return
    if (!inCampaign && prankedyManager.phase == PrankedyPhase.HIRED) {
        // El acompañante es de la campaña: no se queda en el mundo libre.
        prankedyManager.deactivate()
        _uiState.update { it.copy(prankedyEnabled = false, prankedyLocation = null, prankedyVisible = false, prankedyPhase = prankedyManager.phase) }
    }
    _uiState.update { it.copy(isDriving = false, vehicleSpeed = 0.0) }
    teleportTo(Inicio3d.LAT, Inicio3d.LON)
    estado3d.aparecio = false
}
