package ovh.gabrielhuav.pow.features.map_exterior.viewmodel

import ovh.gabrielhuav.pow.domain.models.map.CarVariantRules
import android.util.Log
import kotlinx.coroutines.flow.update
import ovh.gabrielhuav.pow.BuildConfig
import ovh.gabrielhuav.pow.domain.models.geo.GeoPoint
import ovh.gabrielhuav.pow.domain.models.map.CarModel
import ovh.gabrielhuav.pow.domain.models.map.Npc
import ovh.gabrielhuav.pow.domain.models.map.NpcType
import ovh.gabrielhuav.pow.domain.models.map.VehicleFootprint
import ovh.gabrielhuav.pow.domain.models.map.isInsideBarrier
import ovh.gabrielhuav.pow.domain.models.map.vehicleSpriteHeading
import ovh.gabrielhuav.pow.domain.models.survival.CarState
import ovh.gabrielhuav.pow.domain.models.survival.CarStateRules
import ovh.gabrielhuav.pow.shared.recursos.Res
import ovh.gabrielhuav.pow.shared.recursos.wm_vehicle_exit_blocked
import java.util.UUID

/** Cuántos coches tuyos siguen donde los dejaste aunque te alejes. */
private const val MAX_COCHES_DEJADOS = 4

/** Ids de los coches que la IA no debe tocar: el que manejas y los que dejaste y siguen existiendo (ver `cochesProtegidos`). */
internal fun WorldMapViewModel.cochesDelJugador(): Set<String> {
    // El que manejas se lee primero: al bajarte aparece en el mapa antes de dejar de ser el tuyo.
    val enUso = _uiState.value.currentVehicleId
    val ids = (cochesDejados + carStates.keys).filterTo(HashSet()) { remoteEntities.containsKey(it) }
    enUso?.let { ids.add(it) }
    return ids
}

/** Mantiene coche y avatar en posiciones separadas al abandonar un vehículo. */
internal fun WorldMapViewModel.exitVehicle(forced: Boolean): Boolean {
    val state = _uiState.value
    if (!state.isDriving) return false
    val vehicleCenter = state.currentLocation ?: return false
    val vehicleModel = state.currentVehicleModel ?: CarModel.SEDAN
    val vehicleDims = CarVariantRules.dimensionsFor(vehicleModel, state.currentVehicleId.orEmpty())
    val vehicle = VehicleFootprint(vehicleCenter, state.vehicleRotation, vehicleDims)
    val candidates = if (forced) {
        forcedVehicleExitCandidates(vehicleCenter, state.vehicleRotation, vehicleDims)
    } else {
        vehicleExitCandidates(vehicleCenter, state.vehicleRotation, vehicleDims)
    }
    val exitPoint = if (forced) {
        // El carjack no puede fallar: si todo está bloqueado, baja en el mejor punto disponible.
        selectForcedVehicleExit(
            candidates,
            isWalkable = { isVehicleExitWalkable(it, vehicleCenter, vehicle) },
            isClearOfVehicle = { !vehicle.contains(it) },
            isInsideBarrier = { exteriorCollisions?.isInsideBarrier(it) == true },
        )
    } else {
        selectVehicleExit(candidates) { candidate ->
            isVehicleExitWalkable(candidate, vehicleCenter, vehicle)
        }
    }
    if (exitPoint == null) {
        logVehicleCollision("exit-blocked")
        if (!forced) {
            avisarConTitulo("", Res.string.wm_vehicle_exit_blocked)
        }
        return false
    }

    val abandonedCar = Npc(
        id = state.currentVehicleId ?: UUID.randomUUID().toString(),
        type = NpcType.CAR,
        location = vehicleCenter,
        rotationAngle = vehicleSpriteHeading(state.vehicleRotation),
        speed = 0.0,
        isMoving = false,
        carModel = vehicleModel,
        carColor = state.currentVehicleColor ?: 0xFFFFFFFF.toInt(),
        isFirstTimeBoarded = state.vehicleIsFirstTimeBoarded,
        isPoliceSkin = state.isDrivingPoliceCar,
        navState = if (isInsideEscom(vehicleCenter.latitude, vehicleCenter.longitude)) {
            ovh.gabrielhuav.pow.domain.models.map.NpcNavState.PARKED
        } else {
            ovh.gabrielhuav.pow.domain.models.map.NpcNavState.MACRO_OSM
        },
    )
    cochesDejados = (cochesDejados - abandonedCar.id + abandonedCar.id).takeLast(MAX_COCHES_DEJADOS)
    remoteEntities[abandonedCar.id] = abandonedCar
    if (survivalManager.state.value.enabled) carStates = CarStateRules.remember(carStates, abandonedCar.id, CarState(fuelTank, vehicleHealth))
    _uiState.update {
        it.copy(
            currentLocation = exitPoint,
            isDriving = false,
            currentVehicleModel = null,
            currentVehicleColor = null,
            currentVehicleId = null,
            vehicleSpeed = 0.0,
            vehicleIsFirstTimeBoarded = true,
            isDrivingPoliceCar = false,
            prankedyBoarding = false,
        )
    }
    applyBailoutInjury(state.vehicleSpeed)
    logVehicleVisualTransition(if (forced) "forced-exit" else "exit-vehicle")
    prankedyManager.onVehicleInteraction()
    updateNpcsState()
    return true
}

private fun WorldMapViewModel.isVehicleExitWalkable(
    candidate: GeoPoint,
    vehicleCenter: GeoPoint,
    vehicle: VehicleFootprint,
): Boolean {
    if (vehicle.contains(candidate)) return false
    if (isCollisionDetected(vehicleCenter.latitude, vehicleCenter.longitude, candidate.latitude, candidate.longitude)) return false
    return worldVehicleColliders().none { collider ->
        collider.footprint.intersectsCircle(candidate, PLAYER_FOOT_RADIUS_METERS)
    }
}

// Solo debug: una línea cada 500 ms por motivo; con el coche pegado a un edificio el ciclo del juego llamaba 16-20 veces por segundo.
private val lastVehicleCollisionLogMs = java.util.concurrent.ConcurrentHashMap<String, Long>()

internal fun WorldMapViewModel.logVehicleCollision(reason: String) {
    if (!BuildConfig.DEBUG) return
    val kind = reason.substringBefore(' ')
    val now = System.currentTimeMillis()
    if (now - (lastVehicleCollisionLogMs[kind] ?: 0L) < 500L) return
    lastVehicleCollisionLogMs[kind] = now
    val state = _uiState.value
    Log.d("VehicleCollision", "reason=$reason loc=${state.currentLocation} rotation=${state.vehicleRotation}")
}
