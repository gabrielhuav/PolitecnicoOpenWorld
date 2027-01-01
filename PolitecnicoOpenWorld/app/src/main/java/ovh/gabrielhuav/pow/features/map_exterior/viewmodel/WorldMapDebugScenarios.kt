package ovh.gabrielhuav.pow.features.map_exterior.viewmodel

import android.util.Log
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.update
import ovh.gabrielhuav.pow.BuildConfig
import ovh.gabrielhuav.pow.domain.models.geo.GeoPoint
import ovh.gabrielhuav.pow.domain.models.map.CarModel
import ovh.gabrielhuav.pow.domain.models.map.Npc
import ovh.gabrielhuav.pow.domain.models.map.NpcNavState
import ovh.gabrielhuav.pow.domain.models.map.NpcType
import ovh.gabrielhuav.pow.domain.models.map.distanceMetersTo
import ovh.gabrielhuav.pow.domain.models.map.offsetMeters

// Escenarios SOLO de depuración (build debug) para probar el juego sin multitoque: `adb shell am broadcast
// -a ovh.gabrielhuav.pow.DEBUG_SCENARIO --es name <escenario> [--es gas 1 --es steer right ...]`.
// Se aplican con el mundo ya abierto. En release no hacen nada. Ver README for IAS/MUNDO/04_MAP_EXTERIOR.md.

private const val TAG = "DebugScenario"
private const val METERS_PER_DEGREE = 111_320.0

// Coche aparcado de cara a la pared este del techo central de ESCOM ("ESCOM techo 3" de
// CONFIG/escom_osm_footprints.json, techos sacados del arte) para DEV-08. La pared corre a 26°/206° (el
// campus está girado), así que mirarla de frente es 296°. El punto está 7.5 m al este del cruce de esa pared
// con esta latitud (-99.1464287): medido con las colisiones reales, ahí la carrocería NO toca el edificio pero
// 3 m adelante sí, que es justo el caso que `safeBoardingHeading` corrige (devuelve ~356°). Más cerca (≤ 6 m)
// la carrocería ya lo toca, todos los rumbos salen bloqueados y se devuelve el preferido sin corregir nada; a
// ≥ 9.5 m ya no hay pared que esquivar.
// ⚠️ El punto anterior (19.504536, -99.146601) quedó 4 m DENTRO de ese techo al cambiar a los techos del arte.
// Si se regeneran los techos, vuelve a medirlo (obstacleAt libre y barrido de 3 m bloqueado).
private const val BUILDING_SPOT_LAT = 19.504536
private const val BUILDING_SPOT_LON = -99.1463572
private const val BUILDING_SPOT_HEADING = 295.95f

/** Aplica el escenario [name]; devuelve un texto con lo ocurrido (también va al logcat con la etiqueta DebugScenario). */
internal fun WorldMapViewModel.applyDebugScenario(name: String, extras: Map<String, String>): String {
    if (!BuildConfig.DEBUG) return "ignorado: solo build debug"
    val result = when (name) {
        "controls" -> "controles actualizados"
        "drive_open" -> debugDriveOpen(extras)
        "board_facing_building" -> debugBoardFacingBuilding()
        "steal_parked" -> debugStealParked()
        "overlay" -> debugOverlay(extras)
        "footprints" -> debugFootprints(extras)
        "mundo3d" -> debugMundo3d(extras)
        else -> "escenario desconocido: $name (controls, drive_open, board_facing_building, steal_parked, overlay, footprints, mundo3d)"
    }
    applyDebugControls(extras)
    extras["trace"]?.toIntOrNull()?.let { traceDriving(it) }
    Log.d(TAG, "$name -> $result | gas=$isGasPressed steer=${steerLabel()} brake=$isBrakePressed driving=${_uiState.value.isDriving} rot=${_uiState.value.vehicleRotation}")
    return result
}

private fun WorldMapViewModel.steerLabel(): String = when {
    isSteeringLeftPressed -> "left"
    isSteeringRightPressed -> "right"
    else -> "none"
}

/** gas=1|0, brake=1|0, steer=left|right|none: mantienen el control pulsado hasta que se cambie. */
private fun WorldMapViewModel.applyDebugControls(extras: Map<String, String>) {
    extras["gas"]?.let { isGasPressed = it == "1" }
    extras["brake"]?.let { isBrakePressed = it == "1" }
    extras["steer"]?.let {
        isSteeringLeftPressed = it == "left"
        isSteeringRightPressed = it == "right"
    }
}

private fun WorldMapViewModel.debugDriveOpen(extras: Map<String, String>): String {
    val spawn = _uiState.value.currentLocation ?: GeoPoint(BUILDING_SPOT_LAT, BUILDING_SPOT_LON)
    val lat = extras["lat"]?.toDoubleOrNull() ?: spawn.latitude
    val lon = extras["lon"]?.toDoubleOrNull() ?: spawn.longitude
    val heading = extras["heading"]?.toFloatOrNull() ?: 0f
    val speedPct = (extras["speedPct"]?.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 100.0)
    _uiState.update {
        it.copy(
            currentLocation = GeoPoint(lat, lon),
            isLoadingLocation = false,
            isDriving = true,
            currentVehicleModel = CarModel.SEDAN,
            currentVehicleColor = 0xFFE53935.toInt(),
            vehicleRotation = heading,
            vehicleSpeed = MAX_SPEED * speedPct / 100.0,
            vehicleIsFirstTimeBoarded = false,
            isDrivingPoliceCar = false,
        )
    }
    return "conduciendo en ($lat, $lon) rumbo $heading velocidad $speedPct %"
}

/** Coloca un coche aparcado de cara al edificio y sube a él: comprueba el rumbo corregido al abordar (DEV-08). */
private fun WorldMapViewModel.debugBoardFacingBuilding(): String {
    val spot = GeoPoint(BUILDING_SPOT_LAT, BUILDING_SPOT_LON)
    val carRotation = (BUILDING_SPOT_HEADING - 90f + 360f) % 360f // al subir se le suma 90°
    val car = Npc(
        type = NpcType.CAR,
        location = spot,
        rotationAngle = carRotation,
        speed = 0.0,
        carModel = CarModel.SEDAN,
        navState = NpcNavState.PARKED,
    )
    remoteEntities[car.id] = car
    _uiState.update { it.copy(currentLocation = spot, isLoadingLocation = false, isDriving = false) }
    onInteractButtonPressed()
    return "abordado un coche aparcado de cara al edificio; rumbo de entrada $BUILDING_SPOT_HEADING, " +
        "rumbo resultante ${_uiState.value.vehicleRotation}"
}

/** Lleva al jugador junto al coche aparcado más cercano y lo roba (estrella y conductor desalojado). */
private fun WorldMapViewModel.debugStealParked(): String {
    val player = _uiState.value.currentLocation ?: return "sin ubicación del jugador"
    val target = remoteEntities.values
        .filter { it.type == NpcType.CAR && it.navState == NpcNavState.PARKED }
        .minByOrNull { it.location.distanceMetersTo(player) }
        ?: return "no hay coches aparcados cerca"
    _uiState.update {
        it.copy(currentLocation = target.location.offsetMeters(north = 1.5, east = 0.0), isDriving = false)
    }
    onInteractButtonPressed()
    return "robado el coche aparcado ${target.id}"
}

/** Activa el overlay "Debug Interiores" (formas de colisión) y, si hay lat/lon, mueve ahí al jugador a pie. */
private fun WorldMapViewModel.debugOverlay(extras: Map<String, String>): String {
    val lat = extras["lat"]?.toDoubleOrNull()
    val lon = extras["lon"]?.toDoubleOrNull()
    if (lat != null && lon != null) {
        _uiState.update { it.copy(currentLocation = GeoPoint(lat, lon), isLoadingLocation = false, isDriving = false) }
    }
    toggleInteriorDebugOverlay(extras["on"] != "0")
    return "overlay de colisiones ${if (extras["on"] != "0") "activado" else "desactivado"}"
}

/** trace=<segundos>: registra cada 250 ms posición, velocidad, rumbo y metros a la vía de coches más cercana. */
private fun WorldMapViewModel.traceDriving(seconds: Int) {
    viewModelScope.launch {
        repeat(seconds.coerceIn(1, 30) * 4) { i ->
            val s = _uiState.value
            val loc = s.currentLocation
            val roadM = loc?.let { distance(it, getNearestCarRoadPoint(it)) * METERS_PER_DEGREE }
            Log.d(TAG, "trace t=${i * 250}ms loc=${loc?.latitude},${loc?.longitude} speed=${s.vehicleSpeed} rot=${s.vehicleRotation} roadM=$roadM")
            delay(250)
        }
    }
}

/** Activa el prototipo de mapa cenital estilizado (on=0 lo apaga) y, con lat/lon, mueve ahí al jugador a pie. */
private fun WorldMapViewModel.debugFootprints(extras: Map<String, String>): String {
    val lat = extras["lat"]?.toDoubleOrNull()
    val lon = extras["lon"]?.toDoubleOrNull()
    if (lat != null && lon != null) {
        _uiState.update { it.copy(currentLocation = GeoPoint(lat, lon), isLoadingLocation = false, isDriving = false) }
    }
    extras["zoom"]?.toDoubleOrNull()?.let { z -> targetZoomLevel = z; _uiState.update { it.copy(zoomLevel = z) } }
    extras["fpstyle"]?.toIntOrNull()?.let { ovh.gabrielhuav.pow.features.map_exterior.ui.components.campusFootprintDebugStyle = it }
    val on = extras["on"] != "0"
    setCampusFootprints(on)
    return "huellas del campus ${if (on) "activadas" else "desactivadas"}"
}

/**
 * Mundo 3D: vista=tercera|primera|chinatown, mirar=<grados, 0 norte>, pitch=<grados>, hora=<0..24|-1 para soltarla>,
 * x/z=<metros desde el centro del campus> o lat/lon, coche=<CarModel>|no, estrellas=<0..5>, calidad=baja|media|alta, lineas=<alto de la imagen interna; 0 = la de la calidad>.
 */
private fun WorldMapViewModel.debugMundo3d(extras: Map<String, String>): String {
    val motor = motor3d
    val mundo = motor.mundo ?: return "el mundo 3D no está cargado"
    val x = extras["x"]?.toFloatOrNull(); val z = extras["z"]?.toFloatOrNull()
    val lat = extras["lat"]?.toDoubleOrNull() ?: z?.let { mundo.proy.lat(it) }
    val lon = extras["lon"]?.toDoubleOrNull() ?: x?.let { mundo.proy.lon(it) }
    if (lat != null && lon != null) _uiState.update { it.copy(currentLocation = GeoPoint(lat, lon), vehicleSpeed = 0.0) }
    extras["mirar"]?.toDoubleOrNull()?.let { g ->
        motor.camara.mirarA(Math.toRadians(g).toFloat())
        _uiState.update { it.copy(playerMoveAngle = Math.toRadians(90.0 - g).toFloat(), vehicleRotation = ((g + 360.0) % 360.0).toFloat()) }
    }
    extras["vista"]?.let { v ->
        ovh.gabrielhuav.pow.features.map_exterior.world3d.Vista3d.entries.firstOrNull { it.name.equals(v, true) }?.let(motor.camara::cambiarVista)
    }
    extras["pitch"]?.toDoubleOrNull()?.let { motor.camara.girar(0f, Math.toRadians(it).toFloat()) }
    extras["hora"]?.toFloatOrNull()?.let { motor.horaFija = it }
    extras["clima"]?.let { c -> motor.climaFijo = ovh.gabrielhuav.pow.domain.models.survival.Weather.entries.firstOrNull { it.name.equals(c, true) } }
    extras["lineas"]?.toIntOrNull()?.let { motor.lineasPrueba = it }
    extras["calidad"]?.let { c ->
        ovh.gabrielhuav.pow.features.map_exterior.world3d.Calidad3d.entries.firstOrNull { it.name.equals(c, true) }?.let { motor.calidad = it }
    }
    extras["coche"]?.let { c ->
        val modelo = CarModel.entries.firstOrNull { it.name.equals(c, true) }
        _uiState.update {
            it.copy(isDriving = modelo != null, currentVehicleModel = modelo ?: it.currentVehicleModel, currentVehicleColor = 0xFFC62828.toInt(), vehicleSpeed = 0.0, vehicleIsFirstTimeBoarded = false)
        }
    }
    // atropellar=<metros>: sube al jugador a un coche a esa distancia de la persona más cercana, apuntándole.
    extras["atropellar"]?.toDoubleOrNull()?.let { m ->
        val yo = _uiState.value.currentLocation ?: return "sin ubicación"
        val gente = remoteEntities.values.filter { it.type == NpcType.PERSON && it.health > 0f }.minByOrNull { it.location.distanceMetersTo(yo) } ?: return "no hay nadie"
        motor.camara.mirarA(0f)
        _uiState.update {
            it.copy(currentLocation = gente.location.offsetMeters(north = -m, east = 0.0), isDriving = true, currentVehicleModel = CarModel.SEDAN, vehicleRotation = 0f, vehicleSpeed = MAX_SPEED / 20)
        }
        return "atropellar a ${gente.id} a $m m, vida ${gente.health}"
    }
    extras["persona"]?.let { id -> return "persona $id vida ${remoteEntities[id]?.health}" }
    extras["estrellas"]?.toIntOrNull()?.let { wantedManager.setWantedLevel(it.coerceIn(0, 5), System.currentTimeMillis()) }
    val aqui = _uiState.value.currentLocation
    val px = aqui?.let { mundo.proy.x(it.longitude) }; val pz = aqui?.let { mundo.proy.z(it.latitude) }
    val policias = policeManager.activeUnits()
    if (policias.isNotEmpty() && aqui != null) Log.d(TAG, "policía: " + policias.joinToString { "${it.type} a ${it.location.distanceMetersTo(aqui).toInt()} m${if (it.isMoving) "" else " parada"}" })
    return "vista ${motor.camara.vista} en x=$px z=$pz fps=${motor.fps} calidad=${motor.calidad}"
}
