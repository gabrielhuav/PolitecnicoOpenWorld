package ovh.gabrielhuav.pow.features.map_exterior.viewmodel


import android.util.Log
import kotlinx.coroutines.flow.update
import ovh.gabrielhuav.pow.BuildConfig
import ovh.gabrielhuav.pow.domain.models.geo.GeoPoint
import ovh.gabrielhuav.pow.domain.models.map.bodyDimensions
import ovh.gabrielhuav.pow.domain.models.map.CircleCollider
import ovh.gabrielhuav.pow.domain.models.map.PLAYER_FOOT_COLLIDER_METERS
import ovh.gabrielhuav.pow.domain.models.map.CollisionResolution
import ovh.gabrielhuav.pow.domain.models.map.DynamicVehicleCollider
import ovh.gabrielhuav.pow.domain.models.map.ExteriorCollisionsConfig
import ovh.gabrielhuav.pow.domain.models.map.NpcType
import ovh.gabrielhuav.pow.domain.models.map.VehicleDimensions
import ovh.gabrielhuav.pow.domain.models.map.VehicleFootprint
import ovh.gabrielhuav.pow.domain.models.map.firstVehicleCircleContact
import ovh.gabrielhuav.pow.domain.models.map.isWithinBox
import ovh.gabrielhuav.pow.domain.models.map.obstacleAt
import ovh.gabrielhuav.pow.domain.models.map.resolveCirclePath
import ovh.gabrielhuav.pow.domain.models.map.resolveVehiclePath
import ovh.gabrielhuav.pow.domain.models.map.usesVehicleFootprint
import ovh.gabrielhuav.pow.domain.models.survival.FenceRules
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

// ─────────────────────────────────────────────────────────────────────────────
// Movimiento del JUGADOR a pie/joystick + aduana de colisión, extraído del VM.
// snap-to-road, zona libre (ESCOM/ENCB), rescate anti-atasco tras TP. El ESTADO
// (exteriorCollisions, RESCUE_MAX_DIST_DEG, MAX_SNAP_DISTANCE_DEG, roadNetwork…) sigue
// en el ViewModel. startMovementAction/getNearestPointOnNetwork/centerOnPlayer son extensiones.
// ─────────────────────────────────────────────────────────────────────────────

internal const val PLAYER_FOOT_RADIUS_METERS = PLAYER_FOOT_COLLIDER_METERS // compartido con iOS (WorldScale.kt)
private val PLAYER_FOOT_COLLIDER = CircleCollider(radiusMeters = PLAYER_FOOT_RADIUS_METERS)

internal fun WorldMapViewModel.isCollisionDetected(oldLat: Double, oldLon: Double, newLat: Double, newLon: Double): Boolean {
    val config = exteriorCollisions ?: return false
    return !config.resolveCirclePath(
        from = GeoPoint(oldLat, oldLon),
        to = GeoPoint(newLat, newLon),
        collider = PLAYER_FOOT_COLLIDER,
    ).reachedTarget
}

/** Lo más lejos (m) que puede estar el centro de un coche y aún tocar un paso a pie: medio autobús, el cuerpo y el paso. */
private const val VEHICLE_REACH_METERS = 10.0

/**
 * Los coches son sólidos para el jugador a pie; civiles siguen siendo atravesables. Con [cerca] solo se arman los que
 * alcanzan ese punto: se pide varias veces por paso y armar los de toda la zona era casi toda la basura de memoria.
 */
internal fun WorldMapViewModel.worldVehicleColliders(cerca: GeoPoint? = null): List<DynamicVehicleCollider> =
    (remoteEntities.values + policeManager.activeUnits())
        .filter { it.type.usesVehicleFootprint() && (cerca == null || cerca.isWithinBox(it.location, VEHICLE_REACH_METERS)) }
        .map { npc ->
            DynamicVehicleCollider(
                id = npc.id,
                footprint = VehicleFootprint(
                center = npc.location,
                headingDegrees = (npc.rotationAngle + 90f) % 360f,
                dimensions = npc.bodyDimensions,
                ),
                movable = npc.isMoving && npc.navState != ovh.gabrielhuav.pow.domain.models.map.NpcNavState.PARKED,
            )
        }

/**
 * Conserva el mismo orden de resolución para botones y joystick: estático y después tráfico. [coches] evita volver a
 * armar la lista cuando un mismo paso prueba varias direcciones.
 */
internal fun WorldMapViewModel.isFootMoveBlocked(from: GeoPoint, target: GeoPoint, coches: List<DynamicVehicleCollider>? = null): Boolean {
    val staticResolution = exteriorCollisions?.resolveCirclePath(
        from = from,
        to = target,
        collider = PLAYER_FOOT_COLLIDER,
    )
    if (staticResolution?.reachedTarget == false) {
        if (BuildConfig.DEBUG) {
            Log.d(
                "WorldCollision",
                "actor=player-foot collider=circle reason=${staticResolution.blockedBy?.name?.lowercase()} " +
                    "blocked=$target",
            )
        }
        return true
    }
    if (synchronized(fences) { fences.values.any { FenceRules.blocks(from.latitude, from.longitude, target.latitude, target.longitude, it.first, it.second) } }) return true
    val contact = firstVehicleCircleContact(from, target, PLAYER_FOOT_COLLIDER.radiusMeters, coches ?: worldVehicleColliders(from))
    if (contact != null) {
        if (BuildConfig.DEBUG) Log.d("WorldCollision", "actor=player-foot collider=circle reason=traffic id=${contact.id} blocked=$target")
        return true
    }
    return false
}

/** Colisión del cuerpo entero del coche, conservando el último punto seguro del barrido. */
internal fun resolveVehicleStaticMovement(
    config: ExteriorCollisionsConfig?,
    from: GeoPoint,
    roadAdjustedTarget: GeoPoint,
    headingDegrees: Float,
    dimensions: VehicleDimensions,
): CollisionResolution = config?.resolveVehiclePath(
    from = from,
    to = roadAdjustedTarget,
    headingDegrees = headingDegrees,
    dimensions = dimensions,
) ?: CollisionResolution(roadAdjustedTarget, null)

/**
 * Resolución estática de UN paso de manejo. Primero prueba el destino ajustado a la calle; si choca y la
 * carrocería YA estaba encimada en un edificio o barda (centro dentro, aparición o teletransporte),
 * reintenta con el paso puro del rumbo ([headingTarget]). Sin esto el coche quedaba clavado: el ajuste a
 * la calle apunta a la calle más cercana y, si esa calle queda detrás del edificio, cada tick metía al
 * coche hacia dentro, el barrido lo bloqueaba y la velocidad volvía a 0 (ni avanzaba ni daba reversa).
 * El barrido solo acepta pasos que se ALEJAN del obstáculo cuando se arranca encimado, así que el
 * reintento nunca deja entrar más: solo salir hacia donde apunta el coche (o hacia atrás en reversa).
 */
internal fun ExteriorCollisionsConfig?.resolveVehicleDrivingStep(
    from: GeoPoint,
    headingTarget: GeoPoint,
    roadAdjustedTarget: GeoPoint,
    headingDegrees: Float,
    dimensions: VehicleDimensions,
): CollisionResolution {
    val roadResolution = resolveVehicleStaticMovement(this, from, roadAdjustedTarget, headingDegrees, dimensions)
    val retryAlongHeading = !roadResolution.reachedTarget && headingTarget != roadAdjustedTarget &&
        this?.obstacleAt(VehicleFootprint(from, headingDegrees, dimensions)) != null
    if (!retryAlongHeading) return roadResolution
    val headingResolution = resolveVehicleStaticMovement(this, from, headingTarget, headingDegrees, dimensions)
    return if (headingResolution.reachedTarget) headingResolution else roadResolution
}

internal fun WorldMapViewModel.moveCharacter(direction: Direction) {
        if (_uiState.value.isDriving) return
        if (_uiState.value.showWastedScreen || _uiState.value.showMissionFailed) return // muerto/misión fallida: sin movimiento
        // Si el mapa está descentrado (exploración), el primer toque de los controles
        // de movimiento (izquierda) recentra en el jugador (SIN cambiar el zoom) en vez
        // de moverlo a ciegas fuera de cuadro.
        if (_uiState.value.isUserPanningMap) { centerOnPlayer(); return }
        val loc = _uiState.value.currentLocation ?: return
        if (!_uiState.value.isRoadNetworkReady || roadNetwork.isEmpty()) return
        val isMovingRight = when (direction) {
            Direction.RIGHT -> true
            Direction.LEFT -> false
            else -> null
        }
        startMovementAction(isMovingRight)

        val step = playerStepSize()

        val temp = when (direction) {
            Direction.UP    -> GeoPoint(loc.latitude + step, loc.longitude)
            Direction.DOWN  -> GeoPoint(loc.latitude - step, loc.longitude)
            Direction.LEFT  -> GeoPoint(loc.latitude, loc.longitude - step)
            Direction.RIGHT -> GeoPoint(loc.latitude, loc.longitude + step)
        }

        // ADUANA DE CHOQUE A PIE
        if (isFootMoveBlocked(loc, temp)) {
            return // CHOCÓ: Rompemos la función y el jugador no avanza
        }

        // ZONA LIBRE (ESCOM / ENCB) o SOBRE UN ASSET/LANDMARK: se suspende la malla vial → el
        // JUGADOR se mueve libre en (x,y). (isOnLandmark es solo para ti; las calles siguen
        // visibles y los NPCs siguen atados a la malla.)
        if (isFreeMovementZone(temp.latitude, temp.longitude) || isOnLandmark(temp.latitude, temp.longitude)) {
            _uiState.update { it.copy(currentLocation = temp) }
            return
        }

        val nearest = getNearestPointOnNetwork(temp)
        val dist    = distance(temp, nearest)
        val radius  = 0.000012
        if (dist <= radius) {
            _uiState.update { it.copy(currentLocation = temp) }
        } else if (dist > MAX_SNAP_DISTANCE_DEG) {
            // FIX TP aleatorio: si la calle "más cercana" está LEJOS (la red recién
            // recargada aún no cubre esta zona, o candidates() cayó al fallback de
            // TODOS los segmentos), NO teletransportamos al jugador hacia ella.
            // Mejor no moverse este tick que aparecer en una calle al azar.
            // EXCEPCIÓN — RESCATE ANTI-ATASCO: si la posición ACTUAL del jugador TAMBIÉN está lejos de
            // toda calle, no es un glitch de recarga: está ATRAPADO fuera de la red (p. ej. TP a una
            // estación de metro que cae sobre un edificio). En vez de dejarlo inmóvil tras una "pared
            // invisible", al moverse lo ARRASTRAMOS hacia la calle más cercana hasta engancharlo.
            rescueIfStuckOffNetwork(loc, step)
            return
        } else {
            val angle = atan2(temp.latitude - nearest.latitude, temp.longitude - nearest.longitude)
            _uiState.update { it.copy(currentLocation = GeoPoint(
                nearest.latitude  + sin(angle) * radius,
                nearest.longitude + cos(angle) * radius
            ))}
        }
    }

    // RESCATE ANTI-ATASCO: si la posición ACTUAL está claramente fuera de la red vial (> MAX_SNAP),
    // mueve al jugador un paso (ampliado) HACIA la calle más cercana, o lo engancha si ya está a un
    // paso. Si NO está atorado (estaba sobre la calle, el guard saltó por un glitch), no hace nada.
    // Llamado desde moveCharacter*/sólo en la rama del guard anti-TP. Miembro único (sin gemelo).
    //
    // FIX "VOLAR" tras TP: justo tras teletransportarse, la red de la nueva zona aún se está descargando
    // y puede estar INCOMPLETA aunque `isRoadNetworkReady` ya sea true; entonces la "calle más cercana"
    // puede quedar a cientos de metros y el jugador PLANEABA hacia ella (volar). Por eso el rescate solo
    // actúa si esa calle está dentro de un radio RAZONABLE (`RESCUE_MAX_DIST_DEG` ~130 m): una estación
    // sobre un edificio SIEMPRE tiene calle cerca. Si está más lejos, NO movemos (esperamos a que cargue
    // la red); así nunca se vuela sobre una red a medio cargar.
internal fun WorldMapViewModel.rescueIfStuckOffNetwork(loc: GeoPoint, step: Double) {
        val curNearest = getNearestPointOnNetwork(loc)
        val d = distance(loc, curNearest)
        if (d <= MAX_SNAP_DISTANCE_DEG) return          // no está atorado: glitch → no mover
        if (d > RESCUE_MAX_DIST_DEG) return              // calle "cercana" demasiado lejos = red a medio cargar → esperar (no volar)
        val rescueStep = step * 4
        val landed = if (d <= rescueStep) curNearest else {
            val ang = atan2(curNearest.latitude - loc.latitude, curNearest.longitude - loc.longitude)
            GeoPoint(loc.latitude + sin(ang) * rescueStep, loc.longitude + cos(ang) * rescueStep)
        }
        _uiState.update { it.copy(currentLocation = landed) }
    }

internal fun WorldMapViewModel.moveCharacterByAngle(angleRad: Double) {
        if (_uiState.value.isDriving) return // el mando de a pie puede dar un último aviso al subirse a un coche
        if (_uiState.value.showWastedScreen || _uiState.value.showMissionFailed) return // muerto/misión fallida
        // Igual que moveCharacter: con el mapa descentrado, recentrar en el jugador (sin zoom).
        if (_uiState.value.isUserPanningMap) { centerOnPlayer(); return }
        val loc = _uiState.value.currentLocation ?: return
        if (!_uiState.value.isRoadNetworkReady || roadNetwork.isEmpty()) return

        if (en3d) { caminar3d(loc, angleRad); return } // a la altura de los ojos: paso real y dirección libre (WorldMap3d.kt)

        // En la vista isométrica el lado visible sale del eje X de pantalla (este - norte), no del mundo.
        val dx = if (_uiState.value.mapProvider == MapProvider.ISOMETRIC) cos(angleRad) - sin(angleRad) else cos(angleRad)
        val isMovingRight = if (abs(dx) > 0.01) dx > 0 else null
        startMovementAction(isMovingRight)
        if (_uiState.value.mapProvider == MapProvider.ISOMETRIC) {
            val last = _uiState.value.playerMoveAngle
            if (last == null || abs(last - angleRad.toFloat()) > 0.02f) {
                _uiState.update { it.copy(playerMoveAngle = angleRad.toFloat()) }
            }
        }

        val step = playerStepSize()

        val temp = GeoPoint(
            loc.latitude + sin(angleRad) * step,
            loc.longitude + cos(angleRad) * step
        )

        // ADUANA DE CHOQUE JOYSTICK
        if (isFootMoveBlocked(loc, temp)) {
            return // CHOCÓ: Rompemos la función
        }

        // ZONA LIBRE (ESCOM / ENCB) o SOBRE UN ASSET/LANDMARK: se suspende la malla vial → el
        // JUGADOR se mueve libre en (x,y) (solo tú; las calles siguen visibles y los NPCs atados).
        if (isFreeMovementZone(temp.latitude, temp.longitude) || isOnLandmark(temp.latitude, temp.longitude)) {
            _uiState.update { it.copy(currentLocation = temp) }
            return
        }

        val nearest = getNearestPointOnNetwork(temp)
        val dist = distance(temp, nearest)
        val radius = 0.000012

        if (dist <= radius) {
            _uiState.update { it.copy(currentLocation = temp) }
        } else if (dist > MAX_SNAP_DISTANCE_DEG) {
            // FIX TP aleatorio (ver moveCharacter): no saltar a una calle lejana.
            // RESCATE ANTI-ATASCO (ver moveCharacter): si está ATRAPADO fuera de la red (TP de metro
            // sobre un edificio), al moverse lo arrastramos hacia la calle más cercana.
            rescueIfStuckOffNetwork(loc, step)
            return
        } else {
            val angle = atan2(temp.latitude - nearest.latitude, temp.longitude - nearest.longitude)
            _uiState.update { it.copy(currentLocation = GeoPoint(
                nearest.latitude + sin(angle) * radius,
                nearest.longitude + cos(angle) * radius
            ))}
        }
    }

