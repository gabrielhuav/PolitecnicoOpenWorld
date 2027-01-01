package ovh.gabrielhuav.pow.domain.models.map

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.sqrt
import ovh.gabrielhuav.pow.domain.models.geo.GeoPoint

/** Tamaño físico de la zona sólida de un vehículo; es ligeramente menor que su sprite. */
data class VehicleDimensions(
    val lengthMeters: Double,
    val widthMeters: Double,
)

enum class VehicleObstacle { BUILDING, WALL }

data class VehicleOffset(val northMeters: Double, val eastMeters: Double)

/** Resultado determinista de un choque coche-coche arcade: un solo impulso y vuelta al último punto seguro. */
data class TrafficImpactResolution(
    val playerCenter: GeoPoint,
    val playerSpeedMultiplier: Double,
    val trafficOffset: VehicleOffset,
)

/**
 * Resuelve un contacto dinámico sin dejar que el jugador atraviese al tráfico durante el siguiente
 * tick. El tráfico se separa una vez del cuerpo que alcanzó a tocarse y el jugador conserva su
 * última posición válida.
 */
fun resolveTrafficImpact(
    previousPlayerCenter: GeoPoint,
    playerAtImpact: VehicleFootprint,
    traffic: VehicleFootprint,
): TrafficImpactResolution? {
    if (!playerAtImpact.intersects(traffic)) return null
    val playerExit = playerAtImpact.separatingOffsetFrom(traffic)
    // Penetraciones de centímetros (giro junto a un coche) no cuentan como choque: evita colisiones "fantasma".
    val depth = sqrt(playerExit.northMeters * playerExit.northMeters + playerExit.eastMeters * playerExit.eastMeters) -
        VEHICLE_SEPARATION_PADDING_METERS
    if (depth <= CONTACT_SLOP_METERS) return null
    // Si el punto previo YA solapa (p. ej. el giro lo metió en el coche), volver a él no libera al
    // jugador y se congelaría; en ese caso sale por el vector mínimo de separación.
    val previousOverlaps = playerAtImpact.copy(center = previousPlayerCenter).intersects(traffic)
    // Rozando en ángulo, el coche DESLIZA a lo largo del otro (solo se anula el avance contra él) en vez de clavarse
    // en seco: antes se quedaba pegado al coche estacionado con el acelerador a fondo.
    val slid = if (previousOverlaps) null else slideAlongTraffic(previousPlayerCenter, playerAtImpact, traffic, playerExit)
    return TrafficImpactResolution(
        playerCenter = if (previousOverlaps) playerAtImpact.movedBy(playerExit).center else slid ?: previousPlayerCenter,
        playerSpeedMultiplier = if (slid != null) SLIDE_SPEED_KEEP else 0.35,
        // Si el jugador ya sale por el vector mínimo completo, el tráfico no se aleja otro tanto
        // (la separación sería ≈ 2× el solape).
        trafficOffset = if (previousOverlaps) VehicleOffset(0.0, 0.0) else traffic.separatingOffsetFrom(playerAtImpact),
    )
}

/** Parte del avance paralela al otro coche: quita la componente que entra en él. `null` si no queda hueco libre. */
private fun slideAlongTraffic(
    previous: GeoPoint,
    playerAtImpact: VehicleFootprint,
    traffic: VehicleFootprint,
    exit: VehicleOffset,
): GeoPoint? {
    val refLat = previous.latitude
    val from = previous.toMeters(refLat)
    val to = playerAtImpact.center.toMeters(refLat)
    val exitLen = sqrt(exit.northMeters * exit.northMeters + exit.eastMeters * exit.eastMeters)
    if (exitLen < 1e-6) return null
    val nNorth = exit.northMeters / exitLen
    val nEast = exit.eastMeters / exitLen
    val moveNorth = to.north - from.north
    val moveEast = to.east - from.east
    val into = moveNorth * nNorth + moveEast * nEast
    if (into >= 0.0) return null
    val tangNorth = moveNorth - into * nNorth
    val tangEast = moveEast - into * nEast
    // De frente (sin componente paralela) no hay nada que deslizar: se detiene, como siempre.
    if (sqrt(tangNorth * tangNorth + tangEast * tangEast) < MIN_SLIDE_METERS) return null
    val candidate = previous.offsetMeters(tangNorth, tangEast)
    return if (playerAtImpact.copy(center = candidate).intersects(traffic)) null else candidate
}

/** Velocidad que conserva el coche al deslizar contra otro. */
private const val SLIDE_SPEED_KEEP = 0.75
private const val MIN_SLIDE_METERS = 0.002

/** ¿El punto cae dentro de un polígono con rol BARRIER (edificio)? Las guías de navegación no cuentan. */
fun ExteriorCollisionsConfig.isInsideBarrier(point: GeoPoint): Boolean {
    for (entry in barrierIndex.polygons) {
        if (entry.overlaps(point.latitude, point.latitude, point.longitude, point.longitude) &&
            entry.polygon.contains(point.latitude, point.longitude)
        ) return true
    }
    return false
}

/** Collider circular para avatares a pie, civiles, enemigos y zombis. */
data class CircleCollider(val radiusMeters: Double) {
    init { require(radiusMeters > 0.0) }
}

/** Vehículo dinámico identificado: su orden por [id] hace reproducible el primer contacto. */
data class DynamicVehicleCollider(
    val id: String,
    val footprint: VehicleFootprint,
    val movable: Boolean,
)

/**
 * Devuelve el primer vehículo que cruza el disco del actor durante todo su trayecto. Los extremos
 * pueden estar libres y aun así atravesar un auto, por eso no basta comprobar el destino.
 */
fun firstVehicleCircleContact(
    from: GeoPoint,
    to: GeoPoint,
    radiusMeters: Double,
    vehicles: Collection<DynamicVehicleCollider>,
): DynamicVehicleCollider? {
    val samples = max(1, ceil(from.distanceMetersTo(to) / CIRCLE_SWEEP_STEP_METERS).toInt())
    return vehicles.sortedBy { it.id }.firstOrNull { vehicle ->
        (0..samples).any { step ->
            val fraction = step.toDouble() / samples
            val point = GeoPoint(
                latitude = from.latitude + (to.latitude - from.latitude) * fraction,
                longitude = from.longitude + (to.longitude - from.longitude) * fraction,
            )
            vehicle.footprint.intersectsCircle(point, radiusMeters)
        }
    }
}

/** ¿[other] cae en la caja de [meters] a cada lado de este punto? Descarte barato antes de armar figuras. */
fun GeoPoint.isWithinBox(other: GeoPoint, meters: Double): Boolean =
    abs(other.latitude - latitude) * METERS_PER_DEGREE_LATITUDE <= meters &&
        abs(other.longitude - longitude) * METERS_PER_DEGREE_LATITUDE * cos(latitude * PI / 180.0) <= meters

enum class CollisionReason { BUILDING, WALL }

/** Último punto seguro de un barrido; [blockedBy] nulo significa que se alcanzó el destino. */
data class CollisionResolution(val position: GeoPoint, val blockedBy: CollisionReason?) {
    val reachedTarget: Boolean get() = blockedBy == null
}

/** Rectángulo orientado en coordenadas geográficas, con el rumbo usado por el movimiento del mapa. */
data class VehicleFootprint(
    val center: GeoPoint,
    val headingDegrees: Float,
    val dimensions: VehicleDimensions,
) {
    init {
        require(dimensions.lengthMeters > 0.0)
        require(dimensions.widthMeters > 0.0)
    }

    fun intersects(other: VehicleFootprint): Boolean {
        val referenceLatitude = (center.latitude + other.center.latitude) / 2.0
        return polygonsIntersect(cornersInMeters(referenceLatitude), other.cornersInMeters(referenceLatitude))
    }

    fun contains(point: GeoPoint): Boolean {
        val referenceLatitude = center.latitude
        val localPoint = point.toMeters(referenceLatitude)
        return pointInPolygon(localPoint, cornersInMeters(referenceLatitude))
    }

    fun intersectsCircle(center: GeoPoint, radiusMeters: Double): Boolean {
        if (contains(center)) return true
        val referenceLatitude = (this.center.latitude + center.latitude) / 2.0
        val circleCenter = center.toMeters(referenceLatitude)
        return edges(cornersInMeters(referenceLatitude)).any { (from, to) ->
            pointToSegmentDistance(circleCenter, from, to) <= radiusMeters
        }
    }

    /** Vector mínimo que aleja esta carrocería de [other], con una holgura visual de 10 cm. */
    fun separatingOffsetFrom(other: VehicleFootprint): VehicleOffset {
        val referenceLatitude = (center.latitude + other.center.latitude) / 2.0
        val self = cornersInMeters(referenceLatitude)
        val target = other.cornersInMeters(referenceLatitude)
        var smallestOverlap = Double.POSITIVE_INFINITY
        var separationAxis = MeterPoint(0.0, 0.0)
        val selfCenter = center.toMeters(referenceLatitude)
        val targetCenter = other.center.toMeters(referenceLatitude)

        for (rawAxis in axes(self) + axes(target)) {
            val length = sqrt(rawAxis.east * rawAxis.east + rawAxis.north * rawAxis.north)
            if (length <= 1e-9) continue
            val axis = MeterPoint(rawAxis.east / length, rawAxis.north / length)
            val overlap = overlapAmount(self, target, axis)
            if (overlap < smallestOverlap) {
                val pointsAway = (selfCenter.east - targetCenter.east) * axis.east +
                    (selfCenter.north - targetCenter.north) * axis.north >= 0.0
                separationAxis = if (pointsAway) axis else MeterPoint(-axis.east, -axis.north)
                smallestOverlap = overlap
            }
        }
        if (!smallestOverlap.isFinite()) return VehicleOffset(0.0, 0.0)
        return VehicleOffset(
            northMeters = separationAxis.north * (smallestOverlap + VEHICLE_SEPARATION_PADDING_METERS),
            eastMeters = separationAxis.east * (smallestOverlap + VEHICLE_SEPARATION_PADDING_METERS),
        )
    }

    fun movedBy(offset: VehicleOffset): VehicleFootprint = copy(
        center = center.offsetMeters(offset.northMeters, offset.eastMeters),
    )

    internal fun corners(): List<GeoPoint> {
        val halfLength = dimensions.lengthMeters / 2.0
        val halfWidth = dimensions.widthMeters / 2.0
        val radians = headingDegrees.toDouble() * PI / 180.0
        val forwardNorth = cos(radians)
        val forwardEast = sin(radians)
        val rightNorth = -forwardEast
        val rightEast = forwardNorth

        return listOf(
            center.offsetMeters(forwardNorth * halfLength + rightNorth * halfWidth, forwardEast * halfLength + rightEast * halfWidth),
            center.offsetMeters(forwardNorth * halfLength - rightNorth * halfWidth, forwardEast * halfLength - rightEast * halfWidth),
            center.offsetMeters(-forwardNorth * halfLength - rightNorth * halfWidth, -forwardEast * halfLength - rightEast * halfWidth),
            center.offsetMeters(-forwardNorth * halfLength + rightNorth * halfWidth, -forwardEast * halfLength + rightEast * halfWidth),
        )
    }

    private fun cornersInMeters(referenceLatitude: Double): List<MeterPoint> =
        corners().map { it.toMeters(referenceLatitude) }
}

/** Evita crear un vehículo estacionado que cubra la posición actual del jugador. */
fun canPlaceVehicleWithoutCoveringPoint(
    center: GeoPoint,
    headingDegrees: Float,
    dimensions: VehicleDimensions,
    occupiedPoint: GeoPoint,
): Boolean = !VehicleFootprint(center, headingDegrees, dimensions).contains(occupiedPoint)

/**
 * Evalúa el obstáculo que toca la carrocería completa, no solo su punto central. Usa el [BarrierIndex]
 * solo para descartar lo que está lejos; la geometría exacta es la de [polygonBlocks]/[wallBlocks].
 */
fun ExteriorCollisionsConfig.obstacleAt(footprint: VehicleFootprint): VehicleObstacle? {
    val index = barrierIndex
    if (index.isEmpty) return null
    val latitude = footprint.center.latitude
    val longitude = footprint.center.longitude
    val radius = footprint.dimensions.circumradiusMeters() * INDEX_RADIUS_FACTOR + INDEX_RADIUS_MARGIN_METERS
    val dLat = radius / METERS_PER_DEGREE_LATITUDE
    val dLon = radius / (METERS_PER_DEGREE_LATITUDE * cos(latitude * PI / 180.0))
    val minLat = latitude - dLat
    val maxLat = latitude + dLat
    val minLon = longitude - dLon
    val maxLon = longitude + dLon
    if (!index.mayTouch(minLat, maxLat, minLon, maxLon)) return null

    val corners = footprint.corners()
    val car = corners.map { it.toMeters(latitude) }
    for (entry in index.polygons) {
        if (entry.overlaps(minLat, maxLat, minLon, maxLon) && polygonBlocks(entry.polygon, footprint, corners, car, latitude)) {
            return VehicleObstacle.BUILDING
        }
    }
    for (entry in index.walls) {
        if (entry.overlaps(minLat, maxLat, minLon, maxLon) && wallBlocks(entry.wall, footprint, car, latitude)) {
            return VehicleObstacle.WALL
        }
    }
    return null
}

/** Referencia SIN índice (evalúa todos los elementos): solo para comprobar que el índice no cambia el resultado. */
internal fun ExteriorCollisionsConfig.obstacleAtUnindexed(footprint: VehicleFootprint): VehicleObstacle? {
    val corners = footprint.corners()
    val referenceLatitude = footprint.center.latitude
    val car = corners.map { it.toMeters(referenceLatitude) }
    for (polygon in polygons) {
        if (polygon.role != CollisionRole.BARRIER || polygon.nodes.size < 3) continue
        if (polygonBlocks(polygon, footprint, corners, car, referenceLatitude)) return VehicleObstacle.BUILDING
    }
    for (wall in walls) {
        if (wall.effectiveRole != CollisionRole.BARRIER) continue
        if (wallBlocks(wall, footprint, car, referenceLatitude)) return VehicleObstacle.WALL
    }
    return null
}

private fun polygonBlocks(
    polygon: CollisionPolygon,
    footprint: VehicleFootprint,
    corners: List<GeoPoint>,
    car: List<MeterPoint>,
    referenceLatitude: Double,
): Boolean {
    if (corners.any { polygon.contains(it.latitude, it.longitude) }) return true
    if (polygon.nodes.any { footprint.contains(GeoPoint(it.lat, it.lon)) }) return true
    val building = polygon.nodes.map { GeoPoint(it.lat, it.lon).toMeters(referenceLatitude) }
    return polygonsIntersect(car, building)
}

private fun wallBlocks(
    wall: CollisionWall,
    footprint: VehicleFootprint,
    car: List<MeterPoint>,
    referenceLatitude: Double,
): Boolean {
    val start = GeoPoint(wall.lat1, wall.lon1)
    val end = GeoPoint(wall.lat2, wall.lon2)
    if (footprint.contains(start) || footprint.contains(end)) return true
    val wallStart = start.toMeters(referenceLatitude)
    val wallEnd = end.toMeters(referenceLatitude)
    return edges(car).any { segmentsIntersect(it.first, it.second, wallStart, wallEnd) }
}

/**
 * Resolvedor único de barrido para todos los actores circulares. Si el actor YA está dentro o pegado a una
 * barrera, puede salir: si está DENTRO de un edificio (salió de un interior sobre él, spawn) camina libre hasta
 * quedar fuera, y si solo está pegado a un borde, cada paso debe alejarse del obstáculo más cercano. Una vez fuera,
 * no puede volver a entrar.
 */
fun ExteriorCollisionsConfig.resolveCirclePath(
    from: GeoPoint,
    to: GeoPoint,
    collider: CircleCollider,
): CollisionResolution {
    val index = barrierIndex
    if (index.isEmpty) return CollisionResolution(to, null)
    val radius = collider.radiusMeters + INDEX_RADIUS_MARGIN_METERS
    val dLat = radius / METERS_PER_DEGREE_LATITUDE
    val dLon = radius / (METERS_PER_DEGREE_LATITUDE * cos(from.latitude * PI / 180.0))
    if (!index.mayTouch(
            min(from.latitude, to.latitude) - dLat, max(from.latitude, to.latitude) + dLat,
            min(from.longitude, to.longitude) - dLon, max(from.longitude, to.longitude) + dLon,
        )
    ) return CollisionResolution(to, null)
    val samples = max(1, ceil(from.distanceMetersTo(to) / CIRCLE_SWEEP_STEP_METERS).toInt())
    // Solo se mide cuando ya se toca algo, y lo que se toca está a menos del radio: buscar más lejos no cambia el mínimo.
    val clearanceRadius = radius + NEAREST_EXTRA_RADIUS_METERS
    var lastSafe = from
    var escaping = circleObstacleAt(from, collider) != null
    // Solo se camina libre si el actor YA está dentro; si solo roza un borde (≤ radio) no puede entrar al edificio.
    val startedInside = isInsideBarrier(from)
    var lastClearance = if (escaping) nearestBarrierDistanceMeters(from, clearanceRadius) else 0.0
    for (step in 1..samples) {
        val fraction = step.toDouble() / samples
        val point = GeoPoint(
            latitude = from.latitude + (to.latitude - from.latitude) * fraction,
            longitude = from.longitude + (to.longitude - from.longitude) * fraction,
        )
        val obstacle = circleObstacleAt(point, collider)
        if (obstacle != null) {
            if (!escaping) return CollisionResolution(lastSafe, obstacle)
            val clearance = nearestBarrierDistanceMeters(point, clearanceRadius)
            // Dentro de un edificio (spawn, salida de un interior) camina libre hasta salir: en un bloque de
            // edificios pegados la salida real puede exigir cruzar zonas donde el borde cercano no se aleja.
            if (clearance < lastClearance && !(startedInside && isInsideBarrier(point))) return CollisionResolution(lastSafe, obstacle)
            lastClearance = clearance
        } else {
            escaping = false
        }
        lastSafe = point
    }
    return CollisionResolution(to, null)
}

/**
 * Fachada del mismo resolvedor para vehículos, conservando el motivo de bloqueo. Si el trayecto (con el
 * radio de la carrocería) queda fuera de la caja de TODAS las barreras, se llega al destino sin muestrear.
 */
fun ExteriorCollisionsConfig.resolveVehiclePath(
    from: GeoPoint,
    to: GeoPoint,
    headingDegrees: Float,
    dimensions: VehicleDimensions,
): CollisionResolution {
    val index = barrierIndex
    if (index.isEmpty) return CollisionResolution(to, null)
    val radius = dimensions.circumradiusMeters() * INDEX_RADIUS_FACTOR + INDEX_RADIUS_MARGIN_METERS
    val dLat = radius / METERS_PER_DEGREE_LATITUDE
    val dLon = radius / (METERS_PER_DEGREE_LATITUDE * cos(from.latitude * PI / 180.0))
    if (!index.mayTouch(
            min(from.latitude, to.latitude) - dLat, max(from.latitude, to.latitude) + dLat,
            min(from.longitude, to.longitude) - dLon, max(from.longitude, to.longitude) + dLon,
        )
    ) return CollisionResolution(to, null)
    return sweepVehiclePath(
        from, to, headingDegrees, dimensions,
        obstacleAt = { obstacleAt(it) },
        clearanceAt = { nearestBarrierDistanceMeters(it, radius + NEAREST_EXTRA_RADIUS_METERS) },
    )
}

/** Referencia SIN índice del barrido (ver [obstacleAtUnindexed]). */
internal fun ExteriorCollisionsConfig.resolveVehiclePathUnindexed(
    from: GeoPoint,
    to: GeoPoint,
    headingDegrees: Float,
    dimensions: VehicleDimensions,
): CollisionResolution = sweepVehiclePath(
    from, to, headingDegrees, dimensions,
    obstacleAt = { obstacleAtUnindexed(it) },
    clearanceAt = { nearestBarrierDistanceMetersUnindexed(it) },
)

private inline fun sweepVehiclePath(
    from: GeoPoint,
    to: GeoPoint,
    headingDegrees: Float,
    dimensions: VehicleDimensions,
    obstacleAt: (VehicleFootprint) -> VehicleObstacle?,
    clearanceAt: (GeoPoint) -> Double,
): CollisionResolution {
    val samples = max(1, ceil(from.distanceMetersTo(to) / VEHICLE_SWEEP_STEP_METERS).toInt())
    var lastSafe = from
    // Si la carrocería YA solapa un obstáculo al iniciar (giro, spawn), se permite salir: cada paso
    // debe alejarse del obstáculo más cercano; nunca se permite entrar más.
    val startsOverlapping = obstacleAt(VehicleFootprint(from, headingDegrees, dimensions)) != null
    var lastClearance = if (startsOverlapping) clearanceAt(from) else 0.0
    for (step in 1..samples) {
        val fraction = step.toDouble() / samples
        val point = GeoPoint(
            latitude = from.latitude + (to.latitude - from.latitude) * fraction,
            longitude = from.longitude + (to.longitude - from.longitude) * fraction,
        )
        val obstacle = obstacleAt(VehicleFootprint(point, headingDegrees, dimensions))
        if (obstacle != null) {
            val clearance = if (startsOverlapping) clearanceAt(point) else 0.0
            if (!startsOverlapping || clearance < lastClearance) {
                return CollisionResolution(lastSafe, obstacle.toCollisionReason())
            }
            lastClearance = clearance
        }
        lastSafe = point
    }
    return CollisionResolution(to, null)
}

/**
 * Distancia CON SIGNO del punto a cualquier barda/edificio con rol BARRIER (para la salida de solapes):
 * positiva fuera del edificio y NEGATIVA si el punto está dentro de un polígono. Sin el signo, un coche
 * cuyo centro quedó dentro de un edificio "se alejaba" del borde más cercano al internarse hacia el
 * interior, y en cambio se bloqueaba al ir hacia la salida.
 *
 * Solo considera elementos a menos de [radiusMeters] (circunradio de la carrocería + margen): cuando se
 * usa hay un solape, y el elemento solapado siempre está dentro de ese radio, así que el mínimo no cambia.
 */
private fun ExteriorCollisionsConfig.nearestBarrierDistanceMeters(center: GeoPoint, radiusMeters: Double): Double {
    val index = barrierIndex
    val dLat = radiusMeters / METERS_PER_DEGREE_LATITUDE
    val dLon = radiusMeters / (METERS_PER_DEGREE_LATITUDE * cos(center.latitude * PI / 180.0))
    val minLat = center.latitude - dLat
    val maxLat = center.latitude + dLat
    val minLon = center.longitude - dLon
    val maxLon = center.longitude + dLon
    val point = center.toMeters(center.latitude)
    var nearest = Double.POSITIVE_INFINITY
    for (entry in index.polygons) {
        if (!entry.overlaps(minLat, maxLat, minLon, maxLon)) continue
        nearest = min(nearest, signedPolygonDistance(entry.polygon, center, point))
    }
    for (entry in index.walls) {
        if (!entry.overlaps(minLat, maxLat, minLon, maxLon)) continue
        nearest = min(nearest, wallDistance(entry.wall, center, point))
    }
    return nearest
}

private fun ExteriorCollisionsConfig.nearestBarrierDistanceMetersUnindexed(center: GeoPoint): Double {
    val point = center.toMeters(center.latitude)
    var nearest = Double.POSITIVE_INFINITY
    for (polygon in polygons) {
        if (polygon.role != CollisionRole.BARRIER || polygon.nodes.size < 3) continue
        nearest = min(nearest, signedPolygonDistance(polygon, center, point))
    }
    for (wall in walls) {
        if (wall.effectiveRole != CollisionRole.BARRIER) continue
        nearest = min(nearest, wallDistance(wall, center, point))
    }
    return nearest
}

private fun signedPolygonDistance(polygon: CollisionPolygon, center: GeoPoint, point: MeterPoint): Double {
    val vertices = polygon.nodes.map { GeoPoint(it.lat, it.lon).toMeters(center.latitude) }
    var edgeDistance = Double.POSITIVE_INFINITY
    for ((from, to) in edges(vertices)) edgeDistance = min(edgeDistance, pointToSegmentDistance(point, from, to))
    return if (polygon.contains(center.latitude, center.longitude)) -edgeDistance else edgeDistance
}

private fun wallDistance(wall: CollisionWall, center: GeoPoint, point: MeterPoint): Double {
    val from = GeoPoint(wall.lat1, wall.lon1).toMeters(center.latitude)
    val to = GeoPoint(wall.lat2, wall.lon2).toMeters(center.latitude)
    return pointToSegmentDistance(point, from, to)
}

/** Misma física estática para tráfico y patrullas: el tipo decide círculo o carrocería. */
fun ExteriorCollisionsConfig.resolveNpcPath(
    type: NpcType,
    carModel: CarModel,
    from: GeoPoint,
    to: GeoPoint,
    headingDegrees: Float,
): CollisionResolution = if (type.usesVehicleFootprint()) {
    resolveVehiclePath(from, to, headingDegrees, carModel.collisionDimensions)
} else {
    resolveCirclePath(from, to, CircleCollider(NPC_FOOT_COLLIDER_METERS))
}

/**
 * Barrido de la carrocería a intervalos máximos de medio metro. Evita atravesar una pared entre
 * dos ticks rápidos sin convertir el game loop en una simulación pesada.
 */
fun ExteriorCollisionsConfig.vehiclePathObstacle(
    from: GeoPoint,
    to: GeoPoint,
    headingDegrees: Float,
    dimensions: VehicleDimensions,
): VehicleObstacle? {
    return resolveVehiclePath(from, to, headingDegrees, dimensions).blockedBy?.toVehicleObstacle()
}

private const val METERS_PER_DEGREE_LATITUDE = 111_320.0
private const val VEHICLE_SWEEP_STEP_METERS = 0.5
private const val CIRCLE_SWEEP_STEP_METERS = 0.25
private const val VEHICLE_SEPARATION_PADDING_METERS = 0.1
/** Penetración máxima ignorada entre carrocerías: absorbe imprecisión de giro y de sprites. */
private const val CONTACT_SLOP_METERS = 0.05
private const val NPC_FOOT_COLLIDER_METERS = 0.4 // cuerpo dibujado ×1.3 (CHARACTER_VISUAL_SCALE)
/** Margen del descarte por caja: círculo que envuelve la carrocería, con holgura (nunca descarta un choque real). */
private const val INDEX_RADIUS_FACTOR = 1.05
private const val INDEX_RADIUS_MARGIN_METERS = 0.5
private const val NEAREST_EXTRA_RADIUS_METERS = 1.0

private fun VehicleDimensions.circumradiusMeters(): Double =
    sqrt((lengthMeters / 2.0) * (lengthMeters / 2.0) + (widthMeters / 2.0) * (widthMeters / 2.0))

private data class MeterPoint(val east: Double, val north: Double)

private fun GeoPoint.toMeters(referenceLatitude: Double): MeterPoint = MeterPoint(
    east = longitude * METERS_PER_DEGREE_LATITUDE * cos(referenceLatitude * PI / 180.0),
    north = latitude * METERS_PER_DEGREE_LATITUDE,
)

fun GeoPoint.offsetMeters(north: Double, east: Double): GeoPoint {
    val longitudeScale = METERS_PER_DEGREE_LATITUDE * cos(latitude * PI / 180.0)
    return GeoPoint(
        latitude = latitude + north / METERS_PER_DEGREE_LATITUDE,
        longitude = longitude + east / longitudeScale,
    )
}

fun GeoPoint.distanceMetersTo(other: GeoPoint): Double {
    val referenceLatitude = (latitude + other.latitude) / 2.0
    val a = toMeters(referenceLatitude)
    val b = other.toMeters(referenceLatitude)
    return sqrt((a.east - b.east) * (a.east - b.east) + (a.north - b.north) * (a.north - b.north))
}

private fun polygonsIntersect(a: List<MeterPoint>, b: List<MeterPoint>): Boolean {
    if (a.size < 3 || b.size < 3) return false
    return axes(a).plus(axes(b)).all { axis -> overlaps(a, b, axis) }
}

private fun pointInPolygon(point: MeterPoint, polygon: List<MeterPoint>): Boolean {
    var inside = false
    var previous = polygon.lastIndex
    for (index in polygon.indices) {
        val current = polygon[index]
        val last = polygon[previous]
        if ((current.north > point.north) != (last.north > point.north) &&
            point.east < (last.east - current.east) * (point.north - current.north) /
                (last.north - current.north) + current.east) {
            inside = !inside
        }
        previous = index
    }
    return inside
}

private fun axes(polygon: List<MeterPoint>): List<MeterPoint> = edges(polygon).map { (from, to) ->
    MeterPoint(east = -(to.north - from.north), north = to.east - from.east)
}

private fun edges(points: List<MeterPoint>): List<Pair<MeterPoint, MeterPoint>> =
    points.indices.map { index -> points[index] to points[(index + 1) % points.size] }

private fun overlaps(a: List<MeterPoint>, b: List<MeterPoint>, axis: MeterPoint): Boolean {
    fun projection(points: List<MeterPoint>): Pair<Double, Double> {
        var low = Double.POSITIVE_INFINITY
        var high = Double.NEGATIVE_INFINITY
        points.forEach { point ->
            val value = point.east * axis.east + point.north * axis.north
            low = min(low, value)
            high = max(high, value)
        }
        return low to high
    }
    val (aLow, aHigh) = projection(a)
    val (bLow, bHigh) = projection(b)
    return aLow <= bHigh && bLow <= aHigh
}

private fun overlapAmount(a: List<MeterPoint>, b: List<MeterPoint>, axis: MeterPoint): Double {
    fun projection(points: List<MeterPoint>): Pair<Double, Double> {
        var low = Double.POSITIVE_INFINITY
        var high = Double.NEGATIVE_INFINITY
        points.forEach { point ->
            val value = point.east * axis.east + point.north * axis.north
            low = min(low, value)
            high = max(high, value)
        }
        return low to high
    }
    val (aLow, aHigh) = projection(a)
    val (bLow, bHigh) = projection(b)
    return min(aHigh, bHigh) - max(aLow, bLow)
}

private fun segmentsIntersect(a: MeterPoint, b: MeterPoint, c: MeterPoint, d: MeterPoint): Boolean {
    fun cross(first: MeterPoint, second: MeterPoint, third: MeterPoint): Double =
        (second.east - first.east) * (third.north - first.north) -
            (second.north - first.north) * (third.east - first.east)

    val abC = cross(a, b, c)
    val abD = cross(a, b, d)
    val cdA = cross(c, d, a)
    val cdB = cross(c, d, b)
    return (abC == 0.0 || abD == 0.0 || abC > 0.0 != abD > 0.0) &&
        (cdA == 0.0 || cdB == 0.0 || cdA > 0.0 != cdB > 0.0)
}

private fun ExteriorCollisionsConfig.circleObstacleAt(
    center: GeoPoint,
    collider: CircleCollider,
): CollisionReason? {
    val index = barrierIndex
    val referenceLatitude = center.latitude
    val dLat = collider.radiusMeters / METERS_PER_DEGREE_LATITUDE
    val dLon = collider.radiusMeters / (METERS_PER_DEGREE_LATITUDE * cos(referenceLatitude * PI / 180.0))
    val minLat = center.latitude - dLat
    val maxLat = center.latitude + dLat
    val minLon = center.longitude - dLon
    val maxLon = center.longitude + dLon
    val point = center.toMeters(referenceLatitude)
    for (entry in index.polygons) {
        if (!entry.overlaps(minLat, maxLat, minLon, maxLon)) continue
        val polygon = entry.polygon
        if (polygon.contains(center.latitude, center.longitude)) return CollisionReason.BUILDING
        val vertices = polygon.nodes.map { GeoPoint(it.lat, it.lon).toMeters(referenceLatitude) }
        if (edges(vertices).any { (from, to) -> pointToSegmentDistance(point, from, to) <= collider.radiusMeters }) {
            return CollisionReason.BUILDING
        }
    }
    for (entry in index.walls) {
        if (!entry.overlaps(minLat, maxLat, minLon, maxLon)) continue
        val wall = entry.wall
        val from = GeoPoint(wall.lat1, wall.lon1).toMeters(referenceLatitude)
        val to = GeoPoint(wall.lat2, wall.lon2).toMeters(referenceLatitude)
        if (pointToSegmentDistance(point, from, to) <= collider.radiusMeters) return CollisionReason.WALL
    }
    return null
}

private fun pointToSegmentDistance(point: MeterPoint, from: MeterPoint, to: MeterPoint): Double {
    val east = to.east - from.east
    val north = to.north - from.north
    val lengthSquared = east * east + north * north
    if (lengthSquared <= 1e-12) return sqrt((point.east - from.east) * (point.east - from.east) + (point.north - from.north) * (point.north - from.north))
    val projection = (((point.east - from.east) * east + (point.north - from.north) * north) / lengthSquared).coerceIn(0.0, 1.0)
    val closestEast = from.east + east * projection
    val closestNorth = from.north + north * projection
    return sqrt((point.east - closestEast) * (point.east - closestEast) + (point.north - closestNorth) * (point.north - closestNorth))
}

private fun VehicleObstacle.toCollisionReason(): CollisionReason = when (this) {
    VehicleObstacle.BUILDING -> CollisionReason.BUILDING
    VehicleObstacle.WALL -> CollisionReason.WALL
}

private fun CollisionReason.toVehicleObstacle(): VehicleObstacle = when (this) {
    CollisionReason.BUILDING -> VehicleObstacle.BUILDING
    CollisionReason.WALL -> VehicleObstacle.WALL
}
