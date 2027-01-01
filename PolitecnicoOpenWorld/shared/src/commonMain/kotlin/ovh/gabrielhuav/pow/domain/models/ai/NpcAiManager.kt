package ovh.gabrielhuav.pow.domain.models.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import ovh.gabrielhuav.pow.domain.models.geo.GeoPoint
import ovh.gabrielhuav.pow.domain.models.map.CarModel
import ovh.gabrielhuav.pow.domain.models.map.Landmark
import ovh.gabrielhuav.pow.domain.models.map.MapWay
import ovh.gabrielhuav.pow.domain.models.map.Npc
import ovh.gabrielhuav.pow.domain.models.map.NpcType
import ovh.gabrielhuav.pow.domain.models.map.canPlaceVehicleWithoutCoveringPoint
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.random.Random
import ovh.gabrielhuav.pow.platform.concurrencia.PowListaConcurrente
import ovh.gabrielhuav.pow.platform.concurrencia.PowMapaConcurrente
import ovh.gabrielhuav.pow.platform.concurrencia.PowRef
import ovh.gabrielhuav.pow.platform.log.powLog
import ovh.gabrielhuav.pow.platform.tiempo.ahoraMs
import kotlin.math.PI
import kotlin.math.abs
import kotlin.concurrent.Volatile
import ovh.gabrielhuav.pow.platform.concurrencia.PowConjuntoConcurrente

/**
 * Cerebro de IA de los NPCs del mundo abierto: peatones, autos/tráfico, zombis y la caza de policía
 * (vía [PoliceManager]). Vive en la capa de dominio; lo orquesta `WorldMapViewModel`. Lo SIMULA el
 * cliente que es Host de la instancia y replica el resultado por red ([setServerNpcs]/[addServerNpcs]).
 *
 * Expone el estado como flujo inmutable [npcs] (`StateFlow`); las Views/VM solo observan (MVVM).
 *
 * API pública principal:
 *  - [setLandmarks] / [setExteriorCollisions] / [updateRoadNetwork]: alimentan el mundo (edificios,
 *    colisiones, calles). [updateRoadNetwork] recalcula además el `urbanFactor` (densidad de ciudad).
 *  - [setRemoteNpcs] / [setServerNpcs] / [addServerNpcs] / [getServerNpcs]: sincronización multijugador.
 *  - [triggerFear]: dispara el "miedo" (huida) de los NPCs alrededor de un punto.
 *  - [updateNpcs]: un tick de simulación (mover/spawnear/despawnear). Es `suspend` (corre fuera del main).
 *
 * Población dinámica: los topes (`maxActiveNpcs`/`maxTotalNpcs`/`carPopulationRatio`) escalan por
 * `popFactor = deviceTierFactor × urbanFactor × userPopulationFactor` (gama del dispositivo, densidad
 * OSM y slider de Ajustes). NO re-hardcodear los topes: ajústalos por esos factores (ver 09 §12).
 */
class NpcAiManager {

    /** Lado (+1/-1) por el que cada zombi/cazador rodea la pared que lo bloquea; se olvida al avanzar libre. Ver NpcStaticCollision.kt. */
    internal val slideSides = HashMap<String, Int>()
    /** Camino local (A*) de los zombis/cazadores atorados, la cuenta de pasos atorados y cuándo pueden pedir otro. Ver LocalPathfinder.kt. */
    internal val localPaths = HashMap<String, FollowPath>()
    internal val stuckSteps = HashMap<String, Int>()
    internal val nextPathAtMs = HashMap<String, Long>()

    companion object {
        const val CAR_SPEED = 0.000008
        const val PERSON_SPEED = 0.0000015

        // NPCs de PRUEBA sembrados a lo largo de la ruta roja de campaña (debug + misión).
        // Llevan este prefijo de id para quedar EXENTOS del despawn por distancia y del cull
        // por maxTotalNpcs: deben sobrevivir repartidos por TODA la ruta (no solo cerca del jugador).
        const val ROUTE_NPC_PREFIX = "CAMPAIGN_ROUTE_"

        // Zombis de MISIÓN SECUNDARIA (side2 "Contención"; ver WorldMapSideMissions.kt): con
        // este prefijo el mover zombi corre AUNQUE globalZombieMode esté apagado (gate ampliado
        // en updateNpcs). Sin él, un ZOMBIE fuera del apocalipsis caía a moveNpc → null →
        // despawn inmediato. Son atacables (viven en remoteEntities, como todo NPC de la IA).
        const val SIDE_ZOMBIE_PREFIX = "SMZ_"

        // ─── Parámetros de comportamiento (compartidos SP/MP: el host los corre) ───
        const val FEAR_RADIUS = 0.0018
        const val FEAR_DURATION_MS = 4500L
        const val FEAR_SPEED_MULT = 3.8f

        const val HORN_RADIUS = 0.00025 // ~27m: rango auditivo del claxon de auto
        const val HORN_FEAR_DURATION_MS = 3500L
        const val HORN_ANNOY_DURATION_MS = 2500L

        const val CHAT_DISTANCE = 0.00035
        const val CHAT_DURATION_MS = 10000L
        const val CHAT_CHANCE = 0.01f

        const val CAR_FOLLOW_DISTANCE = 0.00025 // ~27m: distancia de seguimiento realista
        const val LANE_OFFSET = 0.000024

        @Volatile var aggressiveRatio: Float = 0.3f
        const val AGGRO_DURATION_MS = 6000L
        const val AGGRO_SPEED_MULT = 5f
        const val AGGRO_STOP_DIST = 0.000018
        const val AGGRO_VISION_RADIUS = 0.0005

        fun rollTrait(): ovh.gabrielhuav.pow.domain.models.map.NpcTrait =
            if (Random.nextFloat() < aggressiveRatio)
                ovh.gabrielhuav.pow.domain.models.map.NpcTrait.AGGRESSIVE
            else
                ovh.gabrielhuav.pow.domain.models.map.NpcTrait.COWARD

        fun rollZombieRole(): ovh.gabrielhuav.pow.domain.models.map.ZombieRole {
            val r = Random.nextFloat()
            return when {
                r < 0.22f -> ovh.gabrielhuav.pow.domain.models.map.ZombieRole.RUNNER
                r < 0.34f -> ovh.gabrielhuav.pow.domain.models.map.ZombieRole.TANK
                r < 0.42f -> ovh.gabrielhuav.pow.domain.models.map.ZombieRole.SCOUT
                else      -> ovh.gabrielhuav.pow.domain.models.map.ZombieRole.NORMAL
            }
        }
        fun maxHealthForRole(role: ovh.gabrielhuav.pow.domain.models.map.ZombieRole): Float = when (role) {
            ovh.gabrielhuav.pow.domain.models.map.ZombieRole.RUNNER -> 15f
            ovh.gabrielhuav.pow.domain.models.map.ZombieRole.TANK   -> 60f
            ovh.gabrielhuav.pow.domain.models.map.ZombieRole.SCOUT  -> 15f
            else -> 30f
        }
        fun speedMulForRole(role: ovh.gabrielhuav.pow.domain.models.map.ZombieRole): Float = when (role) {
            ovh.gabrielhuav.pow.domain.models.map.ZombieRole.RUNNER -> 1.6f
            ovh.gabrielhuav.pow.domain.models.map.ZombieRole.TANK   -> 0.55f
            ovh.gabrielhuav.pow.domain.models.map.ZombieRole.SCOUT  -> 1.5f
            else -> 1f
        }

        val NPC_OUTFITS: List<ovh.gabrielhuav.pow.domain.models.map.CharacterVisualConfig> by lazy {
            fun outfit(hairId: Int, shirt: Long, hair: Long, pants: Long) =
                ovh.gabrielhuav.pow.domain.models.map.CharacterVisualConfig(
                    bodyFolder = "npc_walk_1", bodyPrefix = "npc_walk_1_",
                    hairId = hairId,
                    shirtColor = androidx.compose.ui.graphics.Color(shirt),
                    hairColor = androidx.compose.ui.graphics.Color(hair),
                    pantsColor = androidx.compose.ui.graphics.Color(pants)
                )
            listOf(
                outfit(1, 0xFFD32F2F, 0xFF3B2A1A, 0xFF424242),
                outfit(2, 0xFF1976D2, 0xFF1A1A1A, 0xFF2E3B4E),
                outfit(3, 0xFF388E3C, 0xFF5A3A1A, 0xFF424242),
                outfit(1, 0xFFFBC02D, 0xFF2B1A0A, 0xFF3A3A3A),
                outfit(4, 0xFF00ACC1, 0xFF1A1A1A, 0xFF24303A),
                outfit(2, 0xFF8E24AA, 0xFF4A2A1A, 0xFF424242),
                outfit(3, 0xFFECEFF1, 0xFF2B1A0A, 0xFF2E2E2E),
                outfit(4, 0xFFFF8800, 0xFF1A1A1A, 0xFF333333)
            )
        }

    }

    private val _npcs = MutableStateFlow<List<Npc>>(emptyList())
    val npcs: StateFlow<List<Npc>> = _npcs.asStateFlow()

    private val cachedRoadNetwork = PowRef<List<MapWay>>(emptyList())
    private val cachedLandmarks = PowRef<List<Landmark>>(emptyList())
    internal val cachedNavLandmarks = PowRef<List<Landmark>>(emptyList())
    @Volatile private var lastParkingDbgMs = 0L   // throttle del log de diagnóstico del estacionamiento

    fun setLandmarks(landmarks: List<Landmark>) {
        cachedLandmarks.set(landmarks)
        cachedNavLandmarks.set(landmarks.filter { it.navGraph != null })
    }

    private class WayBox(
        val way: MapWay,
        val minLat: Double, val maxLat: Double,
        val minLon: Double, val maxLon: Double
    )
    private val cachedWayBoxes = PowRef<List<WayBox>>(emptyList())
    // OPT: lista de vías ya filtradas (sin nodos vacíos) precomputada UNA vez al fijar la red, para
    // no re-materializar cachedWaysFiltered.get() en cada chequeo de spawn por tick.
    private val cachedWaysFiltered = PowRef<List<MapWay>>(emptyList())
    internal val nodeToWays = PowRef<Map<Long, List<MapWay>>>(emptyMap())

    val pendingDespawns = PowListaConcurrente<String>()

    /**
     * Los que este ciclo quedaron lejos del jugador. NO es lo mismo que [pendingDespawns]: aquellos dejaron de existir y se
     * avisa a los demás jugadores; estos solo los olvida este teléfono. Avisarlos vaciaba la calle de quien sí estaba ahí.
     */
    @Volatile var lejanos: List<String> = emptyList()
        private set

    /**
     * Coches del jugador (los que dejó y el que maneja): el mapa los pone antes de cada [updateNpcs]. Nada automático los quita,
     * los mueve ni reusa su id; lo que se pide a propósito (subirse, desarmarlos, [clearParkedCarsNear]) sí.
     */
    @Volatile var cochesProtegidos: Set<String> = emptySet()
    val pendingPoliceShots = PowListaConcurrente<Pair<GeoPoint, GeoPoint>>()
    /** Zombis que la policía caza-zombis acaba de matar (t18): el ViewModel los vacía y los cuenta como bajas de su zona. */
    val pendingPoliceKills = PowListaConcurrente<GeoPoint>()

    @Volatile var globalZombieMode: Boolean = false
    /** Bajas de zombis por zona (t18): una zona despejada no genera zombis nuevos con supervivencia encendida. */
    @Volatile var zoneKills: Map<Long, Int> = emptyMap()
    @Volatile var deviceTierFactor: Float = 1.0f
    @Volatile var urbanFactor: Float = 1.0f
    @Volatile var userPopulationFactor: Float = 1.0f
    /** Recorte por poca memoria (t21); 1 = sin recorte. */
    @Volatile var memoryFactor: Float = 1.0f
    private val popFactor get() = deviceTierFactor * urbanFactor * userPopulationFactor * memoryFactor

    // @Volatile: se asigna desde el hilo de carga y se lee desde el de la IA (antes un NPC podía no verlo).
    @Volatile internal var exteriorCollisions: ovh.gabrielhuav.pow.domain.models.map.ExteriorCollisionsConfig? = null

    fun setExteriorCollisions(config: ovh.gabrielhuav.pow.domain.models.map.ExteriorCollisionsConfig?) {
        this.exteriorCollisions = config
    }

    // FIX "se generan muchos NPCs": topes base BAJOS (10 activos / 22 totales, antes 18/38)
    // para una densidad más realista al caminar; siguen escalando por popFactor (gama +
    // ciudad + ajuste del usuario), así que NO se hardcodea la densidad final.
    private val maxActiveNpcs get() = ((if (globalZombieMode) 45f else if (en3d) 28f * densidad3d else 10f) * popFactor).toInt().coerceIn(4, 120)
    internal val maxTotalNpcs  get() = ((if (globalZombieMode) 90f else if (en3d) 46f * densidad3d else 22f) * popFactor).toInt().coerceIn(8, 240)

    // MUNDO 3D: se ve hasta 300 m, así que la gente aparece más lejos, más seguido y nunca enfrente de la cámara. Lo fija
    // el ViewModel en cada tick; con densidad3d = 0 (los demás mapas) todo queda como siempre.
    @Volatile var densidad3d = 0f
    /** ¿El jugador vería aparecer a alguien en este punto (lat, lon)? */
    @Volatile var aLaVista: ((Double, Double) -> Boolean)? = null
    /** Grados desde el centro de la calle hasta la mitad de su banqueta, por id de vía; `null` = los peatones van por el centro. */
    @Volatile var banquetaDe: ((Long) -> Double)? = null
    /** Calles por donde no pasan coches aunque el mapa diga que sí: las que quedaron dentro de un campus 3D cruzarían bardas y pasto. */
    @Volatile var sinCoches: Set<Long> = emptySet()
    internal fun leToca(tipo: NpcType, w: MapWay): Boolean = (tipo == NpcType.CAR && w.isForCars && w.id !in sinCoches) || (tipo == NpcType.PERSON && w.isForPeople)
    private val en3d get() = densidad3d > 0f
    /** En 3D casi todos son coches de diario; los mapas planos siguen con su sorteo parejo. */
    private fun otroCoche(): CarModel = if (en3d) Trafico3d.modelo(kotlin.random.Random.nextInt()) else CarModel.entries.random()
    /** Estacionamientos del campus 3D cargado; `null` en los demás mapas. Al cambiarlo se quitan los coches del anterior. */
    @Volatile var cajones3d: Cajones3d? = null
    private var cajonesPuestos: Cajones3d? = null
    // Peatones del campus: tope PROPIO (están excluidos de los cupos de arriba; sin él se acumulaban sin límite).
    internal val maxCampusPeds get() = campusPedestrianCap(popFactor)

    // Cadencia de aparición más lenta (antes 500 ms): los NPCs entran de a pocos, no en masa.
    private val SPAWN_SCAN_MS get() = if (en3d) 280L else 900L
    @Volatile private var lastSpawnScanMs = 0L
    private val simRadius get() = if (en3d) 0.0018 else 0.0010

    /** Un zombi fuera del radio de simulación sigue activo si oye un ruido (modo supervivencia): así el ruido llega más allá de su vista. */
    private fun zombieHearsNoise(npc: Npc): Boolean =
        survivalNoiseEnabled && npc.type == NpcType.ZOMBIE &&
            strongestSurvivalNoise(npc.location.latitude, npc.location.longitude, survivalNoiseNowMs) != null
    private val despawnDistance get() = if (en3d) 0.0024 else 0.0028
    private val spawnDistance get() = if (en3d) 0.0018 else 0.0012
    private val spawnRingMin get() = if (en3d) 0.00018 else 0.0004
    private val spawnRingMax get() = if (en3d) 0.0015 else 0.00068

    private val carPopulationRatio: Float
        get() = if (globalZombieMode) 0f else (0.35f * urbanFactor).coerceIn(0.2f, 0.6f)

    val ZOMBIE_SPEED_MULT = 3.5f
    val ZOMBIE_VISION = 0.0009
    /** t13: multiplicador de vista por clima/noche (1 = sin efecto); lo fija el tick de supervivencia. */
    @Volatile var zombieVisionFactor = 1.0
    val zombieVision get() = ZOMBIE_VISION * zombieVisionFactor
    val ZOMBIE_CONTACT_DIST = 0.00003
    val ZOMBIE_BITE_DAMAGE = 8f
    val ZOMBIE_BITE_COOLDOWN_MS = 1000L
    val HUMAN_CONVERT_DELAY_MS = 1500L
    val MAX_ZOMBIES = 35
    val INITIAL_ZOMBIE_SEED = 25

    val HORDE_INTERVAL_MS = 20000L
    val HORDE_SIZE = 10
    val HORDE_MIN_HUMANS = 4
    @Volatile var lastHordeMs = 0L
    @Volatile var hordeIncomingAt = 0L
    /** t18: la horda migrada llegó a la zona del jugador: la próxima pasada la genera sin esperar a los humanos cercanos. */
    @Volatile var forceHorde = false

    val POLICE_HUNTER_MAX = 4
    val POLICE_SPAWN_INTERVAL_MS = 9000L
    val POLICE_SPAWN_CHANCE = 0.6f
    val POLICE_SPEED_MULT = 3.2f
    val POLICE_SHOOT_DIST = 0.00025
    val POLICE_SHOOT_DAMAGE = 40f
    val POLICE_SHOOT_COOLDOWN_MS = 1200L
    @Volatile var lastPoliceSpawnMs = 0L

    internal val parkedTimers = PowMapaConcurrente<String, Long>()
    internal val parkingCooldowns = PowMapaConcurrente<String, Long>()
    internal val carExitCooldowns = PowMapaConcurrente<String, Long>()
    private val populatedLandmarks = PowConjuntoConcurrente<String>()
    // FIX ESCOM vacía: cooldown de re-población por landmark. Los NPCs del campus se
    // despawnean a despawnDistance (~310 m) pero el campus solo se "des-poblaba" a
    // >0.02° (~2.2 km), así que al volver quedaba SIN IA. Ahora, si el campus está
    // marcado como poblado pero ya no tiene NPCs vivos, se repuebla (con cooldown).
    private val landmarkRepopulateAt = PowMapaConcurrente<String, Long>()
    private val LANDMARK_REPOPULATE_COOLDOWN_MS = 8_000L
    // ── ESTACIONAMIENTO como ESCENOGRAFÍA ──────────────────────────────────
    // Los carros estacionados son escenario fijo del campus, NO NPCs efímeros. Antes:
    //  (1) despertaban y se iban en 15-60 s (PARKED→MICRO_LANDMARK), y
    //  (2) `needsRepopulate` comprobaba CUALQUIER NPC del landmark (los peatones SIEMPRE existen),
    //      así que tras irse los carros el lote quedaba VACÍO para siempre.
    // Ahora: se mantiene un OBJETIVO de carros PARKED, se rellena cuando bajan del mínimo y
    // tardan MUCHO más en despertar (escenografía estable, con bajas ocasionales que se reponen).
    // El lote se mantiene LLENO: objetivo = 100% de su capacidad (slots reales del navGraph); si
    // baja del 90% se rellena. Así el estacionamiento SIEMPRE se ve >85% ocupado (hasta 100%).
    private val PARKING_FILL_RATIO = 1.00f    // llenar al 100% de los slots
    private val PARKING_REFILL_RATIO = 0.90f  // si baja del 90%, rellenar (nunca baja del 85%)
    private val PARKING_MIN_CARS = 4          // piso absoluto (lotes con pocos slots)
    internal val PARKING_WAKE_MIN_MS = 90_000L
    internal val PARKING_WAKE_MAX_MS = 240_000L
    internal val landmarkEntranceCooldowns = PowMapaConcurrente<String, Long>()

    internal val carSpeed    = CAR_SPEED
    internal val personSpeed = PERSON_SPEED

    // ─── ESQUIVE DE TRÁFICO alrededor del jugador (en el MARCO del NPC) ───────
    // Sustituye al viejo "empujón" posicional desde el loop del jugador (causaba
    // órbitas/oscilaciones). El coche NPC desplaza su OBJETIVO perpendicularmente
    // mientras el jugador esté en su trayectoria; al rebasarlo el offset se apaga
    // y el smoothing normal lo reincorpora a su carril. Sin tocar su posición.
    internal val TRAFFIC_AVOID_RADIUS = 0.00008     // ~9 m: distancia al jugador para empezar a abrirse
    internal val TRAFFIC_AVOID_PATH_HALF = 0.00004  // ~4.4 m: medio ancho de "su trayectoria"
    internal val TRAFFIC_AVOID_BEHIND = 0.00004     // ~4.4 m: mantener el offset hasta rebasar por completo
    internal val TRAFFIC_AVOID_OFFSET = 0.000015    // ~1.6 m: apertura máxima (medio carril, no se sale de la red)
    internal val TRAFFIC_AVOID_LOOKAHEAD = 0.00008  // ~9 m: el objetivo de esquive es LOCAL (ver moveNpc)

    @Volatile private var networkIsReady = false
    @Volatile internal var aggroPlayerLat = 0.0
    @Volatile internal var aggroPlayerLon = 0.0

    fun updateRoadNetwork(network: List<MapWay>) {
        cachedRoadNetwork.set(network)
        val boxes = network.mapNotNull { way ->
            if (way.nodes.isEmpty()) return@mapNotNull null
            var minLat = Double.MAX_VALUE; var maxLat = -Double.MAX_VALUE
            var minLon = Double.MAX_VALUE; var maxLon = -Double.MAX_VALUE
            for (n in way.nodes) {
                if (n.lat < minLat) minLat = n.lat
                if (n.lat > maxLat) maxLat = n.lat
                if (n.lon < minLon) minLon = n.lon
                if (n.lon > maxLon) maxLon = n.lon
            }
            WayBox(way, minLat, maxLat, minLon, maxLon)
        }
        cachedWayBoxes.set(boxes)
        cachedWaysFiltered.set(boxes.map { it.way })
        val index = HashMap<Long, MutableList<MapWay>>()
        for (way in network) {
            for (n in way.nodes) {
                index.getOrPut(n.id) { mutableListOf() }.add(way)
            }
        }
        nodeToWays.set(index)
        networkIsReady = network.isNotEmpty()
        urbanFactor = if (network.isEmpty()) 1.0f else (network.size / 140f).coerceIn(0.6f, 1.8f)
    }

    fun setRemoteNpcs(remoteList: List<Npc>) {
        val currentLocals = _npcs.value.filter { !it.isRemote }
        _npcs.value = currentLocals + remoteList
    }

    internal val survivalNoiseQueue = ovh.gabrielhuav.pow.domain.models.survival.NoiseBus(32)
    internal val survivalNoiseMemory = ovh.gabrielhuav.pow.domain.models.survival.NoiseMemory(32, 20_000L)
    internal val survivalNoiseLock = ovh.gabrielhuav.pow.platform.concurrencia.PowCerrojo()
    internal val survivalNoiseClock = kotlin.time.TimeSource.Monotonic.markNow()
    internal var survivalNoiseNowMs = 0L
    @Volatile internal var survivalNoiseEnabled = false
    @Volatile internal var survivalNoiseResetPending = false
    internal var hordeNoiseTarget: ovh.gabrielhuav.pow.domain.models.survival.NoiseEvent? = null
    internal var hordeNoiseUntilMs = 0L
    internal val hordeNoiseMembers = mutableSetOf<String>()

    internal var serverNpcs = PowListaConcurrente<Npc>()

    /** Quita los coches estacionados a menos de [ovh.gabrielhuav.pow.domain.models.map.ParkingClearance.CLEAR_METERS] de [center] (al reaparecer, t32/t28). */
    fun clearParkedCarsNear(center: GeoPoint) {
        val near = serverNpcs.filter {
            it.navState == ovh.gabrielhuav.pow.domain.models.map.NpcNavState.PARKED &&
                ovh.gabrielhuav.pow.domain.models.map.ParkingClearance.blocks(it.location, center)
        }
        if (near.isEmpty()) return
        serverNpcs.removeAll(near)
        near.forEach { pendingDespawns.add(it.id) }
    }

    fun setServerNpcs(npcs: List<Npc>) {
        serverNpcs.clear()
        serverNpcs.addAll(npcs)
    }

    /**
     * Inyecta NPCs adicionales en la lista del servidor de IA SIN borrar los existentes
     * (a diferencia de [setServerNpcs]). El ciclo [updateNpcs]/[moveNpc] los avanzará por su
     * `currentWay`. Dedup por id (no duplica si ya están). Usado para sembrar los NPCs de la
     * ruta roja de campaña sin esperar al siguiente re-sync desde remoteEntities.
     */
    fun addServerNpcs(npcs: List<Npc>) {
        if (npcs.isEmpty()) return
        val existing = serverNpcs.mapTo(HashSet()) { it.id }
        serverNpcs.addAll(npcs.filter { it.id !in existing })
    }

    fun getServerNpcs(): List<Npc> = serverNpcs

    internal fun isNativeWayOverlappingCustom(way: MapWay, activeLandmarks: List<Landmark>): Boolean {
        if (activeLandmarks.isEmpty()) return false
        for (landmark in activeLandmarks) {
            var nodesInside = 0
            for (node in way.nodes) {
                val gp = GeoPoint(node.lat, node.lon)
                if (landmark.contains(gp)) {
                    nodesInside++
                }
            }
            if (nodesInside > 0 && (nodesInside.toFloat() / way.nodes.size) > 0.45f) {
                return true
            }
        }
        return false
    }

    private class FearEvent(val lat: Double, val lon: Double, val until: Long)
    private val pendingFear = PowListaConcurrente<FearEvent>()

    fun triggerFear(lat: Double, lon: Double) {
        pendingFear.add(FearEvent(lat, lon, ahoraMs() + FEAR_DURATION_MS))
    }

    private fun applyPendingFear() {
        if (pendingFear.isEmpty()) return
        val events = ArrayList(pendingFear)
        pendingFear.clear()
        for (i in serverNpcs.indices) {
            val npc = serverNpcs[i]
            if (!npc.displayName.isNullOrEmpty()) continue
            if (npc.trait == ovh.gabrielhuav.pow.domain.models.map.NpcTrait.AGGRESSIVE) continue
            var best: FearEvent? = null
            for (ev in events) {
                if (calculateDistance(npc.location.latitude, npc.location.longitude, ev.lat, ev.lon) <= FEAR_RADIUS) {
                    if (best == null || ev.until > best.until) best = ev
                }
            }
            best?.let { ev ->
                serverNpcs[i] = npc.copy(
                    fearUntil = ev.until,
                    fearFromLat = ev.lat,
                    fearFromLon = ev.lon,
                    chatUntil = 0L,
                    chatPartnerId = null,
                    isMoving = true
                )
            }
        }
    }

    private class HornEvent(val lat: Double, val lon: Double, val fearUntil: Long, val annoyUntil: Long)
    private val pendingHorn = PowListaConcurrente<HornEvent>()

    /**
     * Dispara la reacción al claxon de auto en las coordenadas [lat], [lon].
     * Peatones cobardes (COWARD) huyen en pánico; agresivos (AGGRESSIVE) muestran burbuja de queja.
     */
    fun triggerHorn(lat: Double, lon: Double) {
        val now = ahoraMs()
        pendingHorn.add(HornEvent(lat, lon, now + HORN_FEAR_DURATION_MS, now + HORN_ANNOY_DURATION_MS))
    }

    private fun applyPendingHorn() {
        if (pendingHorn.isEmpty()) return
        val events = ArrayList(pendingHorn)
        pendingHorn.clear()
        for (i in serverNpcs.indices) {
            val npc = serverNpcs[i]
            if (npc.type != NpcType.PERSON) continue
            var matchedEvent: HornEvent? = null
            for (ev in events) {
                if (calculateDistance(npc.location.latitude, npc.location.longitude, ev.lat, ev.lon) <= HORN_RADIUS) {
                    matchedEvent = ev
                    break
                }
            }
            matchedEvent?.let { ev ->
                if (npc.trait == ovh.gabrielhuav.pow.domain.models.map.NpcTrait.COWARD) {
                    serverNpcs[i] = npc.copy(
                        fearUntil = ev.fearUntil,
                        fearFromLat = ev.lat,
                        fearFromLon = ev.lon,
                        chatUntil = 0L,
                        chatPartnerId = null,
                        isMoving = true
                    )
                } else if (npc.trait == ovh.gabrielhuav.pow.domain.models.map.NpcTrait.AGGRESSIVE) {
                    serverNpcs[i] = npc.copy(
                        talkingUntil = ev.annoyUntil,
                        chatUntil = 0L,
                        chatPartnerId = null
                    )
                }
            }
        }
    }

    suspend fun updateNpcs(playerLocation: GeoPoint, amIHost: Boolean) {
        lejanos = emptyList()
        if (!networkIsReady || !amIHost) return

        aggroPlayerLat = playerLocation.latitude
        aggroPlayerLon = playerLocation.longitude

        val currentNetwork = cachedRoadNetwork.get()
        if (currentNetwork.isEmpty()) return
        val protegidos = cochesProtegidos

        withContext(Dispatchers.Default) {
            val toRemove = serverNpcs.filter {
                it.displayName.isNullOrEmpty() &&
                        // Los carros ESTACIONADOS son escenario fijo del campus: NO se despawnean por
                        // distancia (si no, al poblarlos de LEJOS se borraban al instante → "no aparecen").
                        // Se limpian cuando el jugador SALE del campus (dist>=0.02, más abajo).
                        it.navState != ovh.gabrielhuav.pow.domain.models.map.NpcNavState.PARKED &&
                        // Los NPCs de la RUTA roja de campaña están repartidos por TODA la ruta:
                        // exentos del despawn por distancia (se limpian aparte al acabar la misión).
                        !it.id.startsWith(ROUTE_NPC_PREFIX) &&
                        calculateDistance(it.location.latitude, it.location.longitude, playerLocation.latitude, playerLocation.longitude) > despawnDistance
            }
            serverNpcs.removeAll(toRemove)
            // El mapa vuelve a mandar a la IA todo lo que no olvide, y los lejanos se acumulaban sin fin (619 tras 2.5 km).
            // No se olvidan: los de otro jugador (los limpia el servidor), los zombis de la misión secundaria 2 (se daría por
            // cumplida al alejarse) ni los alumnos mientras el campus siga poblado (se siembran una sola vez, desde 1.1 km).
            val (alumnos, otros) = toRemove.filter { !it.isRemote && it.id !in protegidos && !it.id.startsWith(SIDE_ZOMBIE_PREFIX) }.partition { it.id.startsWith(CAMPUS_PED_PREFIX) }
            val esperan = alumnos
                .map { it to calculateDistance(it.location.latitude, it.location.longitude, playerLocation.latitude, playerLocation.longitude) }
                .filter { it.second < 0.02 }.sortedBy { it.second }.take(maxCampusPeds).mapTo(HashSet()) { it.first.id }
            lejanos = otros.map { it.id } + alumnos.map { it.id }.filterNot { it in esperan }

            val pLat0 = playerLocation.latitude
            val pLon0 = playerLocation.longitude
            // Los NPCs de la ruta de campaña NO cuentan para el cupo (son escenografía exenta).
            // Los AUTOS ESTACIONADOS (PARKED) tampoco: son escenografía del campus. Si contaran,
            // 81 cajones (> maxTotalNpcs) saturaban el cupo y BLOQUEABAN peatones y tráfico
            // ("no aparecen NPCs"). Por eso se excluyen del cupo aquí y en los gates de spawn.
            // Ni los coches del jugador: el que dejó en la calle solía ser el más lejano y el recorte lo borraba.
            fun ocupaCupo(n: Npc) = n.displayName.isNullOrEmpty() && !n.id.startsWith(ROUTE_NPC_PREFIX) &&
                !n.id.startsWith("CAMPUS_PED_") && n.id !in protegidos &&
                n.navState != ovh.gabrielhuav.pow.domain.models.map.NpcNavState.PARKED
            var activeCount = 0
            var totalCount = 0
            for (n in serverNpcs) {
                if (ocupaCupo(n)) {
                    totalCount++
                    if (calculateDistance(n.location.latitude, n.location.longitude, pLat0, pLon0) <= simRadius) activeCount++
                }
            }
            // Cupo de NPCs vivos NO estacionados (los PARKED son escenografía exenta, como la ruta).
            fun nonParkedAlive() = serverNpcs.count { ocupaCupo(it) }

            if (totalCount > maxTotalNpcs) {
                val excess = totalCount - maxTotalNpcs
                val farthest = serverNpcs.filter { ocupaCupo(it) }
                    .sortedByDescending { calculateDistance(it.location.latitude, it.location.longitude, pLat0, pLon0) }
                    .take(excess)
                serverNpcs.removeAll(farthest)
                farthest.forEach { pendingDespawns.add(it.id) }
            }

            // Recorta los peatones del campus que pasen su tope (más lejanos primero).
            val campusExcess = campusPedestriansToCull(serverNpcs, maxCampusPeds, playerLocation)
            if (campusExcess.isNotEmpty()) {
                serverNpcs.removeAll(campusExcess)
                campusExcess.forEach { pendingDespawns.add(it.id) }
            }
            fun campusPedAlive() = serverNpcs.count { it.id.startsWith(CAMPUS_PED_PREFIX) }

            val activeLandmarks = cachedNavLandmarks.get()

            // DIAGNÓSTICO (POW_DBG, cada ~2 s): cuántos landmarks con navGraph ve la IA y a qué distancia
            // está el más cercano. Si activeLandmarks=0 → el navGraph NO llega a la IA (problema de carga).
            val nowDbg = ahoraMs()
            if (nowDbg - lastParkingDbgMs > 2000L) {
                lastParkingDbgMs = nowDbg
                val nearest = activeLandmarks.minByOrNull { calculateDistance(pLat0, pLon0, it.location.latitude, it.location.longitude) }
                val nd = nearest?.let { calculateDistance(pLat0, pLon0, it.location.latitude, it.location.longitude) }
                val poblado = nearest?.let { populatedLandmarks.contains(it.id.toString()) }
                powLog("POW_DBG", "parking: navLandmarks=${activeLandmarks.size} nearestId=${nearest?.id} nearestDist=$nd yaPoblado=$poblado (umbral<0.01) maxTotalNpcs=$maxTotalNpcs npcsVivos=${serverNpcs.size} globalZombie=$globalZombieMode")
            }

            for (landmark in activeLandmarks) {
                val dist = calculateDistance(pLat0, pLon0, landmark.location.latitude, landmark.location.longitude)
                val lmKey = landmark.id.toString()
                // Cuántos CARROS ESTACIONADOS siguen vivos aquí. Solo cuenta PARKED: si contáramos
                // cualquier NPC, los peatones del campus (siempre presentes) bloquearían el relleno
                // y el lote quedaría vacío para siempre tras irse los carros.
                val parkedAlive = serverNpcs.count {
                    it.navState == ovh.gabrielhuav.pow.domain.models.map.NpcNavState.PARKED && it.currentLandmark?.id == landmark.id
                }
                // Capacidad real del lote = nº de slots de estacionamiento del navGraph. Objetivo 90%,
                // se rellena si baja del 80% (siempre lleno).
                val totalSlots = landmark.navGraph?.ways?.sumOf { w -> w.nodes.count { it.isParkingSlot } } ?: 0
                val targetCars = (totalSlots * PARKING_FILL_RATIO).toInt().coerceAtLeast(PARKING_MIN_CARS)
                val minCars = (totalSlots * PARKING_REFILL_RATIO).toInt().coerceAtLeast(PARKING_MIN_CARS)
                // Repuebla si el campus ya estaba poblado pero los carros bajaron del 80% (con cooldown).
                // Si el lote ya estaba POBLADO pero quedo VACIO (0 carros) — caso tipico al
                // VOLVER del interior de la ESCOM, donde se limpian las entidades sin pasar por
                // dist>=0.02 — repoblamos YA, sin esperar el cooldown (los carros deben seguir ahi).
                val lotEmptyButPopulated = parkedAlive == 0 && populatedLandmarks.contains(lmKey)
                val needsRepopulate = dist < 0.01 && populatedLandmarks.contains(lmKey) &&
                    parkedAlive < minCars &&
                    (lotEmptyButPopulated || ahoraMs() >= (landmarkRepopulateAt[lmKey] ?: 0L))
                if (dist < 0.01 && (!populatedLandmarks.contains(lmKey) || needsRepopulate)) {
                  try {
                    val firstPopulate = !populatedLandmarks.contains(lmKey)   // true solo la 1ª vez (no en rellenos)
                    powLog("POW_DBG", "parking ENTRA al bloque lm=$lmKey dist=$dist parkedAlive=$parkedAlive primera=$firstPopulate (slots a buscar...)")
                    populatedLandmarks.add(lmKey)
                    landmarkRepopulateAt[lmKey] = ahoraMs() + LANDMARK_REPOPULATE_COOLDOWN_MS

                    val availableSlots = getAvailableParkingSlots(landmark, serverNpcs)
                    // Rellena SOLO hasta el objetivo (no por porcentaje). Los carros estacionados NO se
                    // topan por maxTotalNpcs: son escenografía exenta de culls y acotada por el objetivo.
                    val numToSpawn = (targetCars - parkedAlive).coerceIn(0, availableSlots.size)
                    var dbgSpawned = 0
                    if (numToSpawn > 0) {
                        var timerOffset = Random.nextLong(PARKING_WAKE_MIN_MS, PARKING_WAKE_MAX_MS)
                        availableSlots.shuffled().take(numToSpawn).forEach { slot ->
                            spawnParkedCar(landmark, slot.first, slot.second, timerOffset, playerLocation, serverNpcs)?.let {
                                serverNpcs.add(it)
                                dbgSpawned++
                            }
                            timerOffset += Random.nextLong(20000L, 40000L)
                        }
                    }
                    powLog("POW_DBG", "parking POBLANDO lm=${landmark.id} dist=$dist totalSlots=$totalSlots objetivo=$targetCars slotsLibres=${availableSlots.size} spawneados=$dbgSpawned (npcs=${serverNpcs.size}/$maxTotalNpcs)")

                    val navGraph = landmark.navGraph
                    if (firstPopulate && navGraph != null && !globalZombieMode) {
                        // Genera 3 Vendedores fijos en algunas palapas (isStopPoint) distribuidos aleatoriamente
                        val vendorNodes = navGraph.ways.flatMap { it.nodes.filter { node -> node.isStopPoint && localNodeFree(landmark, node) } }.shuffled().take(3)
                        vendorNodes.forEach { vNode ->
                            serverNpcs.add(spawnCampusVendor(landmark, vNode))
                        }

                        // Genera Gatos del Campus en nodos aleatorios del paso peatonal
                        val pedestrianNodes = walkableLocalWays(landmark, navGraph.ways.filter { it.id >= 200 }).flatMap { it.nodes }
                        if (pedestrianNodes.isNotEmpty()) {
                            val catNodes = pedestrianNodes.shuffled().take(4) // 4 gatitos
                            catNodes.forEach { cNode ->
                                val catWay = navGraph.ways.first { w -> w.nodes.contains(cNode) }
                                serverNpcs.add(spawnCampusCat(landmark, catWay, cNode))
                            }
                        }

                        val pedestrianWays = walkableLocalWays(landmark, navGraph.ways.filter { it.id >= 200 })
                        if (pedestrianWays.isNotEmpty()) {
                            val numStudents = Random.nextInt(30, 50)
                            for (i in 0 until numStudents) {
                                if (campusPedAlive() < maxCampusPeds) {
                                    val pWay = pedestrianWays.random()
                                    val pNode = pWay.nodes.random()
                                    serverNpcs.add(spawnCampusPedestrian(landmark, pWay, pNode))
                                }
                            }
                        }
                    }
                  } catch (e: Exception) {
                    powLog("POW_DBG", "parking EXCEPCIÓN al poblar lm=$lmKey: ${e.message}")
                  }
                } else if (dist >= 0.02) {
                    populatedLandmarks.remove(landmark.id.toString())
                    // Al SALIR del campus sí limpia los carros estacionados, peatones, gatos y vendedores (PARKED) de este
                    // landmark (evita acumularlos). Se vuelven a poblar al regresar.
                    val parkedHere = serverNpcs.filter {
                        (it.navState == ovh.gabrielhuav.pow.domain.models.map.NpcNavState.PARKED || it.id.startsWith("CAMPUS_PED_") || it.type == NpcType.CAT) && it.currentLandmark?.id == landmark.id
                    }
                    if (parkedHere.isNotEmpty()) {
                        serverNpcs.removeAll(parkedHere)
                        parkedHere.forEach { pendingDespawns.add(it.id) }
                    }
                }
            }

            val cajones = cajones3d
            if (cajones !== cajonesPuestos) {
                cajonesPuestos = cajones
                val viejos = serverNpcs.filter { it.id.startsWith(PREFIJO_CAJON) && it.id !in protegidos }
                serverNpcs.removeAll(viejos); viejos.forEach { pendingDespawns.add(it.id) }
            }
            if (cajones != null) {
                cajones.protegidos = protegidos
                val (nuevos, fuera) = cajones.actualizar(playerLocation, serverNpcs.toList(), densidad3d, aLaVista)
                if (fuera.isNotEmpty()) {
                    // Con lista y no con condición: `removeAll { }` borra con el iterador y esta lista no lo permite.
                    // Solo los que siguen en su cajón: el que te llevaste conserva su id (y dentro de ESCOM también queda PARKED).
                    val quitar = serverNpcs.filter { it.id in fuera && it.id !in protegidos && it.navState == ovh.gabrielhuav.pow.domain.models.map.NpcNavState.PARKED }
                    serverNpcs.removeAll(quitar); quitar.forEach { pendingDespawns.add(it.id) }
                }
                serverNpcs.addAll(nuevos)
            }

            val nowSpawn = ahoraMs()
            if (activeCount < maxActiveNpcs && nowSpawn - lastSpawnScanMs >= SPAWN_SCAN_MS) {
                lastSpawnScanMs = nowSpawn
                val pLat = pLat0
                val pLon = pLon0
                val closeWays = cachedWayBoxes.get()
                    .filter { box ->
                        pLat >= box.minLat - spawnDistance && pLat <= box.maxLat + spawnDistance &&
                                pLon >= box.minLon - spawnDistance && pLon <= box.maxLon + spawnDistance
                    }
                    .filter { box ->
                        box.way.nodes.any { calculateDistance(it.lat, it.lon, pLat, pLon) < spawnDistance }
                    }
                    .map { it.way }

                if (closeWays.isNotEmpty() || activeLandmarks.isNotEmpty()) {
                    // FIX "ya no hay humanos": sin cuota por tipo, los coches (que viven más
                    // cerca del jugador: estacionados de campus + tráfico) saturaban
                    // maxActiveNpcs y el spawner nunca volvía a meter PEATONES. Si los coches
                    // ya llenaron su cuota (carPopulationRatio del cupo activo), los spawns
                    // de calle se FUERZAN a persona.
                    var activeCarCount = 0
                    for (n in serverNpcs) {
                        // Excluye estacionados: son escenografía, no "tráfico" para la cuota de coches.
                        if (n.displayName.isNullOrEmpty() && n.type == NpcType.CAR &&
                            n.navState != ovh.gabrielhuav.pow.domain.models.map.NpcNavState.PARKED &&
                            calculateDistance(n.location.latitude, n.location.longitude, pLat, pLon) <= simRadius
                        ) activeCarCount++
                    }
                    val carQuotaFull = activeCarCount >=
                        (maxActiveNpcs * carPopulationRatio).toInt().coerceAtLeast(2)
                    // Máx 2 por escaneo (antes 4): aparición gradual, no en bloque.
                    val numToSpawn = minOf(if (en3d) 3 else 2, maxActiveNpcs - activeCount)
                    // Solo planteles donde estás (mismo umbral con el que se pueblan): el de ESCOM siempre está en la
                    // lista, y desde la UAM la mitad de las apariciones se gastaba en alumnos a 4 km.
                    val cercanos = activeLandmarks.filter { calculateDistance(pLat, pLon, it.location.latitude, it.location.longitude) < 0.01 }
                    for (i in 0 until numToSpawn) {
                        var spawnedStudent = false

                        if (cercanos.isNotEmpty() && !globalZombieMode && Random.nextFloat() < 0.50f) {
                            val targetLandmark = cercanos.random()
                            val pWay = randomFreeLocalWay(targetLandmark, targetLandmark.navGraph?.ways?.filter { it.id >= 200 } ?: emptyList())
                            val pNode = pWay?.nodes?.randomOrNull()
                            // Un alumno más lejos que eso se quitaría en el siguiente ciclo: mejor gastar el intento en la calle.
                            val alcanza = pNode != null && targetLandmark.toGlobalGeoPoint(pNode.localX, pNode.localY)
                                .let { calculateDistance(it.latitude, it.longitude, pLat, pLon) < despawnDistance }
                            if (pWay != null && pNode != null && alcanza) {
                                val groupSize = Random.nextInt(1, 4)
                                for (g in 0 until groupSize) {
                                    if (campusPedAlive() < maxCampusPeds) {
                                        serverNpcs.add(spawnCampusPedestrian(targetLandmark, pWay, pNode))
                                    }
                                }
                                spawnedStudent = true
                            }
                        }

                        if (!spawnedStudent && closeWays.isNotEmpty()) {
                            var targetWays = closeWays
                            if (cercanos.isNotEmpty() && Random.nextFloat() < 0.25f) {
                                val targetLandmark = cercanos.random()
                                val waysNearLandmark = closeWays.filter { way ->
                                    way.nodes.any { node ->
                                        calculateDistance(node.lat, node.lon, targetLandmark.location.latitude, targetLandmark.location.longitude) < 0.002
                                    }
                                }
                                if (waysNearLandmark.isNotEmpty()) {
                                    targetWays = waysNearLandmark
                                }
                            }
                            spawnNpcOnRoad(playerLocation, targetWays, activeLandmarks, forcePerson = carQuotaFull)?.let { serverNpcs.add(it) }
                        }
                    }
                }
            }

            val now = ahoraMs()
            processSurvivalNoise(survivalNoiseClock.elapsedNow().inWholeMilliseconds)

            applyPendingFear()
            applyPendingHorn()

            maybeStartChats(now, pLat0, pLon0)

            val presentIds = serverNpcs.mapTo(HashSet()) { it.id }
            for (i in serverNpcs.indices) {
                val npc = serverNpcs[i]
                if (npc.chatUntil > now) {
                    val partner = npc.chatPartnerId
                    if (partner == null || !presentIds.contains(partner)) {
                        serverNpcs[i] = npc.copy(chatUntil = 0L, chatPartnerId = null)
                    }
                }
            }

            val cars = serverNpcs.filter {
                it.displayName.isNullOrEmpty() && it.type == NpcType.CAR &&
                        calculateDistance(it.location.latitude, it.location.longitude, pLat0, pLon0) <= simRadius
            }

            if (globalZombieMode) {
                val zombies = serverNpcs.filter { it.type == NpcType.ZOMBIE && it.health > 0 }

                if (zombies.size < INITIAL_ZOMBIE_SEED && nonParkedAlive() < maxTotalNpcs) {
                    val closeWays = cachedWaysFiltered.get()
                    if (closeWays.isNotEmpty()) {
                        spawnNpcOnRoad(playerLocation, closeWays, activeLandmarks)?.takeUnless { isClearedZone(it) }?.let {
                            val role = rollZombieRole()
                            val hp = maxHealthForRole(role)
                            serverNpcs.add(it.copy(type = NpcType.ZOMBIE, speed = personSpeed * ZOMBIE_SPEED_MULT * speedMulForRole(role), trait = ovh.gabrielhuav.pow.domain.models.map.NpcTrait.AGGRESSIVE, visualConfig = null, zombieRole = role, health = hp, maxHealth = hp))
                        }
                    }
                }

                if (now - lastHordeMs >= HORDE_INTERVAL_MS || forceHorde) {
                    val nearbyHumans = serverNpcs.count {
                        it.type == NpcType.PERSON && it.health > 0f && it.displayName.isNullOrEmpty() &&
                                calculateDistance(it.location.latitude, it.location.longitude,
                                    playerLocation.latitude, playerLocation.longitude) <= simRadius
                    }
                    if (nearbyHumans >= HORDE_MIN_HUMANS || forceHorde) {
                        forceHorde = false
                        lastHordeMs = now
                        hordeIncomingAt = now
                        startHordeNoise(survivalNoiseMemory.lastStrong(100.0, survivalNoiseNowMs), survivalNoiseNowMs)
                        val hordeWays = cachedWaysFiltered.get()
                        if (hordeWays.isNotEmpty()) {
                            var k = 0
                            while (k < HORDE_SIZE && nonParkedAlive() < maxTotalNpcs) {
                                spawnNpcOnRoad(playerLocation, hordeWays, activeLandmarks)?.takeUnless { isClearedZone(it) }?.let {
                                    rememberHordeMember(it.id)
                                    val role = rollZombieRole()
                                    val hp = maxHealthForRole(role)
                                    serverNpcs.add(it.copy(type = NpcType.ZOMBIE, speed = personSpeed * ZOMBIE_SPEED_MULT * speedMulForRole(role), trait = ovh.gabrielhuav.pow.domain.models.map.NpcTrait.AGGRESSIVE, visualConfig = null, zombieRole = role, health = hp, maxHealth = hp))
                                }
                                k++
                            }
                        }
                    }
                }

                if (now - lastPoliceSpawnMs >= POLICE_SPAWN_INTERVAL_MS) {
                    lastPoliceSpawnMs = now
                    val cops = serverNpcs.count { it.type == NpcType.POLICE_COP && it.health > 0f }
                    if (cops < POLICE_HUNTER_MAX && Random.nextFloat() < POLICE_SPAWN_CHANCE && nonParkedAlive() < maxTotalNpcs) {
                        val pWays = cachedWaysFiltered.get()
                        if (pWays.isNotEmpty()) {
                            spawnNpcOnRoad(playerLocation, pWays, activeLandmarks)?.let {
                                serverNpcs.add(it.copy(
                                    type = NpcType.POLICE_COP,
                                    speed = personSpeed * POLICE_SPEED_MULT,
                                    visualConfig = null,
                                    health = 100f, maxHealth = 100f, aggroUntil = 0L
                                ))
                            }
                        }
                    }
                }

                for (i in serverNpcs.indices) {
                    val h = serverNpcs[i]
                    if (h.type == NpcType.PERSON && h.health > 0 && h.displayName.isNullOrEmpty()) {
                        val nearestZ = zombies.minByOrNull { calculateDistance(it.location.latitude, it.location.longitude, h.location.latitude, h.location.longitude) }
                        if (nearestZ != null) {
                            val distZ = calculateDistance(nearestZ.location.latitude, nearestZ.location.longitude, h.location.latitude, h.location.longitude)
                            if (distZ <= FEAR_RADIUS) {
                                serverNpcs[i] = h.copy(
                                    fearUntil = now + FEAR_DURATION_MS,
                                    fearFromLat = nearestZ.location.latitude,
                                    fearFromLon = nearestZ.location.longitude,
                                    chatUntil = 0L,
                                    chatPartnerId = null,
                                    isMoving = true
                                )
                            }
                        }
                    }
                }

                for (i in serverNpcs.indices) {
                    val h = serverNpcs[i]
                    if (h.type == NpcType.PERSON && h.health <= 0f && h.isDying) {
                        if (now > h.fearUntil) {
                            if (zombies.size < MAX_ZOMBIES) {
                                val role = rollZombieRole()
                                val hp = maxHealthForRole(role)
                                serverNpcs[i] = h.copy(type = NpcType.ZOMBIE, health = hp, maxHealth = hp, isDying = false, chatUntil = 0L, fearUntil = 0L, trait = ovh.gabrielhuav.pow.domain.models.map.NpcTrait.AGGRESSIVE, visualConfig = null, zombieRole = role)
                            } else {
                                pendingDespawns.add(h.id)
                            }
                        }
                    }
                }
            }

            val updated = serverNpcs.mapNotNull { npc ->
                // El gato siempre navega dentro del campus (moveLocalNpc).
                // DEBE ir ANTES del check de displayName porque tiene displayName="Gato".
                if (npc.type == NpcType.CAT) {
                    val moved = moveLocalNpc(npc)
                    if (moved == null) {
                        pendingDespawns.add(npc.id)
                    }
                    moved
                } else if (!npc.displayName.isNullOrEmpty() || npc.id in protegidos) {
                    // El coche que dejaste tampoco se conduce: sin calle cerca se borraba, y si no, giraba hacia ella.
                    npc
                } else if (calculateDistance(npc.location.latitude, npc.location.longitude, pLat0, pLon0) > simRadius &&
                    !zombieHearsNoise(npc)) {
                    // Fuera del radio de simulación no se mueven (LOD). Los NPCs de ruta deben quedar
                    // QUIETOS (no reproducir la animación de caminado en el sitio) hasta acercarse.
                    if (npc.id.startsWith(ROUTE_NPC_PREFIX) && npc.isMoving) npc.copy(isMoving = false) else npc
                } else {
                    if (npc.type == NpcType.ZOMBIE && (npc.staggerUntil > now || npc.downedUntil > now)) {
                        npc.copy(isMoving = false)
                    } else if (npc.dodgeUntil > now) {
                        val ds = personSpeed * 10.0
                        collided(npc, npc.copy(
                            location = GeoPoint(npc.location.latitude + npc.dodgeDirLat * ds, npc.location.longitude + npc.dodgeDirLon * ds),
                            isMoving = true,
                            facingRight = npc.dodgeDirLon >= 0
                        ))
                    } else if ((globalZombieMode || npc.id.startsWith(SIDE_ZOMBIE_PREFIX)) && npc.type == NpcType.ZOMBIE) {
                        val moved = moveZombieNpc(npc, currentNetwork, now, pLat0, pLon0)?.let { collided(npc, it) }
                        if (moved == null) {
                            pendingDespawns.add(npc.id)
                        }
                        moved
                    } else if (globalZombieMode && npc.type == NpcType.POLICE_COP) {
                        movePoliceHunter(npc, currentNetwork, now, pLat0, pLon0)?.let { collided(npc, it) }
                    } else if (npc.type == NpcType.CAT) {
                        // Esta rama ya no debería alcanzarse (el CAT se maneja arriba),
                        // pero la dejamos como seguro por si acaso.
                        moveLocalNpc(npc)
                    } else {
                        val speedScale = if (npc.type == NpcType.CAR) carFollowScale(npc, cars) else 1f
                        val moved = moveNpc(npc, currentNetwork, now, speedScale)
                        if (moved == null && !npc.id.startsWith(ROUTE_NPC_PREFIX)) {
                            pendingDespawns.add(npc.id)
                            null
                        } else {
                            // Los NPCs de ruta NUNCA se despawnean por la IA (p. ej. nodo dentro de un
                            // landmark): si moveNpc no pudo moverlos, se quedan quietos en su sitio.
                            moved ?: npc.copy(isMoving = false)
                        }
                    }
                }
            }
            // Los cuerpos a pie no se encimen con el jugador ni entre sí (NpcSeparation.kt).
            val separated = updated.toMutableList()
            separateBodies(separated, pLat0, pLon0)
            separateCars(separated)
            serverNpcs.clear()
            serverNpcs.addAll(separated)
        }
    }


    // REFACTOR: moveZombieNpc/movePoliceHunter/moveAggroNpc/carFollowScale/pointToLineDist/
    // calculateDistance se movieron a NpcAiManagerMovement.kt (extensiones, mismo paquete).
    // Tocan solo miembros internal/public (serverNpcs/personSpeed/aggroPlayerLat-Lon/moveNpc).

    private fun getAvailableParkingSlots(landmark: Landmark, currentNpcs: List<Npc>): List<Pair<ovh.gabrielhuav.pow.domain.models.ai.LocalWay, ovh.gabrielhuav.pow.domain.models.ai.LocalNode>> {
        val navGraph = landmark.navGraph ?: return emptyList()
        val allSlots = mutableListOf<Pair<ovh.gabrielhuav.pow.domain.models.ai.LocalWay, ovh.gabrielhuav.pow.domain.models.ai.LocalNode>>()

        for (way in navGraph.ways) {
            for (node in way.nodes) {
                if (node.isParkingSlot) allSlots.add(Pair(way, node))
            }
        }

        return allSlots.filter { slot ->
            val wayId = slot.first.id
            val isOccupied = currentNpcs.any { npc ->
                (npc.navState == ovh.gabrielhuav.pow.domain.models.map.NpcNavState.PARKED ||
                        npc.navState == ovh.gabrielhuav.pow.domain.models.map.NpcNavState.MICRO_LANDMARK) &&
                        npc.currentLocalWay?.id == wayId
            }
            !isOccupied
        }
    }

    private fun spawnParkedCar(
        landmark: Landmark,
        way: ovh.gabrielhuav.pow.domain.models.ai.LocalWay,
        node: ovh.gabrielhuav.pow.domain.models.ai.LocalNode,
        delayMs: Long,
        playerLocation: GeoPoint,
        others: List<Npc>,
    ): Npc? {
        val globalPos = landmark.toGlobalGeoPoint(node.localX, node.localY)
        // t28: sin coches nuevos a menos de ~12 m del jugador (nacer dentro de un lote lleno tapaba los controles).
        if (ovh.gabrielhuav.pow.domain.models.map.ParkingClearance.skipSlot(globalPos, playerLocation, ovh.gabrielhuav.pow.domain.models.map.ParkingClearance.slotRoll(globalPos))) return null
        val newCarId = "PARKED_CAR_${ahoraMs()}_${Random.nextInt(1000)}"

        val nodeIndex = way.nodes.indexOf(node)
        val prevNode = if (nodeIndex > 0) way.nodes[nodeIndex - 1] else node

        val globalPrev = landmark.toGlobalGeoPoint(prevNode.localX, prevNode.localY)
        val dLon = globalPos.longitude - globalPrev.longitude
        val dLat = globalPos.latitude - globalPrev.latitude
        val angle = -((atan2(dLat, dLon)) * 180.0 / PI).toFloat()
        val carModel = otroCoche()
        if (!canPlaceVehicleWithoutCoveringPoint(
                center = globalPos,
                headingDegrees = (angle + 90f) % 360f,
                dimensions = carModel.collisionDimensions,
                occupiedPoint = playerLocation,
            )
        ) return null
        // h45: no aparcar encima de otro coche ya colocado (las plazas del navGraph pueden quedar más juntas que un coche).
        val candidate = ovh.gabrielhuav.pow.domain.models.map.VehicleFootprint(globalPos, (angle + 90f) % 360f, carModel.collisionDimensions)
        if (others.any { o ->
                o.type == NpcType.CAR && o.carModel != null &&
                    candidate.intersects(ovh.gabrielhuav.pow.domain.models.map.VehicleFootprint(o.location, (o.rotationAngle + 90f) % 360f, o.carModel.collisionDimensions))
            }
        ) return null

        parkedTimers[newCarId] = ahoraMs() + delayMs

        return Npc(
            id = newCarId,
            type = NpcType.CAR,
            location = globalPos,
            rotationAngle = angle,
            speed = 0.0,
            carModel = carModel,
            carColor = ovh.gabrielhuav.pow.domain.models.map.CarPaints.pick(Random.nextInt()),
            navState = ovh.gabrielhuav.pow.domain.models.map.NpcNavState.PARKED,
            currentLandmark = landmark,
            currentLocalWay = way,
            targetNodeIndex = nodeIndex,
            moveDirection = 1,
            isRemote = false
        )
    }

    private fun spawnCampusPedestrian(landmark: Landmark, way: ovh.gabrielhuav.pow.domain.models.ai.LocalWay, node: ovh.gabrielhuav.pow.domain.models.ai.LocalNode): Npc {
        val globalPos = landmark.toGlobalGeoPoint(node.localX, node.localY)
        val newId = "CAMPUS_PED_${ahoraMs()}_${Random.nextInt(1000)}"

        val nodeIndex = way.nodes.indexOf(node)
        val visualConfig = NPC_OUTFITS.random()

        val randomSpeed = PERSON_SPEED * (0.7f + Random.nextFloat() * 0.5f)

        return Npc(
            id = newId,
            type = NpcType.PERSON,
            location = globalPos,
            rotationAngle = Random.nextFloat() * 360f,
            speed = randomSpeed,
            visualConfig = visualConfig,
            navState = ovh.gabrielhuav.pow.domain.models.map.NpcNavState.MICRO_LANDMARK,
            currentLandmark = landmark,
            currentLocalWay = way,
            targetNodeIndex = nodeIndex,
            moveDirection = if (Random.nextBoolean()) 1 else -1,
            isMoving = true,
            isRemote = false,
            trait = rollTrait()
        )
    }

    private fun spawnCampusVendor(landmark: Landmark, node: ovh.gabrielhuav.pow.domain.models.ai.LocalNode): Npc {
        val globalPos = landmark.toGlobalGeoPoint(node.localX, node.localY)
        val newId = "VENDOR_${ahoraMs()}_${Random.nextInt(1000)}"
        
        // Usamos una skin específica del catálogo (ej. la de playera amarilla para que resalte)
        val visualConfig = NPC_OUTFITS.getOrNull(3) ?: NPC_OUTFITS.first()

        return Npc(
            id = newId,
            type = NpcType.PERSON,
            location = globalPos,
            rotationAngle = 180f,
            speed = 0.0,
            visualConfig = visualConfig,
            navState = ovh.gabrielhuav.pow.domain.models.map.NpcNavState.PARKED, // Se queda quieto
            currentLandmark = landmark,
            displayName = "Vendedor",
            isMoving = false,
            isRemote = false,
            chatUntil = Long.MAX_VALUE // Nunca camina
        )
    }

    private fun spawnCampusCat(landmark: Landmark, way: ovh.gabrielhuav.pow.domain.models.ai.LocalWay, node: ovh.gabrielhuav.pow.domain.models.ai.LocalNode): Npc {
        val globalPos = landmark.toGlobalGeoPoint(node.localX, node.localY)
        val newId = "CAT_${ahoraMs()}_${Random.nextInt(1000)}"
        val nodeIndex = way.nodes.indexOf(node)
        
        // Velocidad baja para el gatito
        val catSpeed = PERSON_SPEED * (0.35f + Random.nextFloat() * 0.2f)

        return Npc(
            id = newId,
            type = NpcType.CAT,
            location = globalPos,
            rotationAngle = Random.nextFloat() * 360f,
            speed = catSpeed,
            visualConfig = null, // NULL para que el renderizador use el bloque NpcType.CAT
            navState = ovh.gabrielhuav.pow.domain.models.map.NpcNavState.MICRO_LANDMARK,
            currentLandmark = landmark,
            currentLocalWay = way,
            targetNodeIndex = nodeIndex,
            moveDirection = if (Random.nextBoolean()) 1 else -1,
            displayName = "Gato",
            isMoving = true,
            isRemote = false
        )
    }

    private fun maybeStartChats(now: Long, pLat: Double, pLon: Double) {
        val free = serverNpcs.withIndex().filter { (_, n) ->
            n.displayName.isNullOrEmpty() && n.type == NpcType.PERSON &&
                    calculateDistance(n.location.latitude, n.location.longitude, pLat, pLon) <= simRadius &&
                    n.fearUntil <= now && n.chatUntil <= now && n.chatCooldownUntil <= now
        }
        if (free.size < 2) return
        val used = HashSet<Int>()
        for (a in free.indices) {
            val (ia, na) = free[a]
            if (used.contains(ia)) continue
            for (b in a + 1 until free.size) {
                val (ib, nb) = free[b]
                if (used.contains(ib)) continue
                val d = calculateDistance(na.location.latitude, na.location.longitude,
                    nb.location.latitude, nb.location.longitude)
                if (d in 0.00002..CHAT_DISTANCE.toDouble() && Random.nextFloat() < CHAT_CHANCE) {
                    val angA = atan2(nb.location.latitude - na.location.latitude,
                        nb.location.longitude - na.location.longitude)
                    val angB = angA + PI
                    val until = now + CHAT_DURATION_MS
                    val cooldown = until + 30_000L // 30 segundos de inmunidad después de terminar
                    serverNpcs[serverNpcs.indexOfFirst { it.id == na.id }.takeIf { it >= 0 } ?: continue] =
                        na.copy(chatUntil = until, chatCooldownUntil = cooldown, chatPartnerId = nb.id, isMoving = false,
                            rotationAngle = (-((angA) * 180.0 / PI).toFloat() + 360) % 360,
                            facingRight = cos(angA) >= 0)
                    serverNpcs[serverNpcs.indexOfFirst { it.id == nb.id }.takeIf { it >= 0 } ?: continue] =
                        nb.copy(chatUntil = until, chatCooldownUntil = cooldown, chatPartnerId = na.id, isMoving = false,
                            rotationAngle = (-((angB) * 180.0 / PI).toFloat() + 360) % 360,
                            facingRight = cos(angB) >= 0)
                    used.add(ia); used.add(ib)
                    break
                }
            }
        }
    }

    private fun spawnNpcOnRoad(playerLocation: GeoPoint, closeWays: List<MapWay>, activeLandmarks: List<Landmark>, forcePerson: Boolean = false): Npc? {
        val npcType = if (!forcePerson && Random.nextFloat() < carPopulationRatio) NpcType.CAR else NpcType.PERSON
        val speed   = if (npcType == NpcType.CAR) carSpeed else personSpeed

        val validWays = closeWays.filter { way ->
            val matchType = leToca(npcType, way)
            matchType && !isNativeWayOverlappingCustom(way, activeLandmarks)
        }

        if (validWays.isEmpty()) return null

        val pLat = playerLocation.latitude
        val pLon = playerLocation.longitude
        val candidates = ArrayList<Pair<MapWay, Int>>()
        for (w in validWays) {
            for (idx in w.nodes.indices) {
                val n = w.nodes[idx]
                val d = calculateDistance(n.lat, n.lon, pLat, pLon)
                if (d in spawnRingMin..spawnRingMax && aLaVista?.invoke(n.lat, n.lon) != true) candidates.add(w to idx)
            }
        }
        if (candidates.isEmpty()) return null

        val (selectedWay, startIndex) = candidates.random()
        val startNode = selectedWay.nodes[startIndex]

        val startGeo = GeoPoint(startNode.lat, startNode.lon)
        if (activeLandmarks.any { it.contains(startGeo) }) {
            return null
        }

        val dir = when (startIndex) {
            0 -> 1
            selectedWay.nodes.size - 1 -> -1
            else -> if (Random.nextBoolean()) 1 else -1
        }

        val visualConfig = if (npcType == NpcType.PERSON) NPC_OUTFITS.random() else null

        return Npc(
            type = npcType,
            location = startGeo,
            speed = speed,
            currentWay = selectedWay,
            targetNodeIndex = startIndex + dir,
            moveDirection = dir,
            carColor = ovh.gabrielhuav.pow.domain.models.map.CarPaints.pick(Random.nextInt()),
            carModel = otroCoche(),
            isRemote = false,
            visualConfig = visualConfig,
            trait = rollTrait(),
            speedVariation = if (npcType == NpcType.CAR) 0.8f + Random.nextFloat() * 0.4f else 1.0f
        ).let { if (porBanqueta(it, selectedWay)) it.copy(location = orillaDe(selectedWay, startIndex, it.id)) else it }
    }

    // (moveLocalNpc movido a NpcAiManagerTraffic.kt — extensión.)

    // (moveNpc movido a NpcAiManagerTraffic.kt — extensión.)
    // (moveAggroNpc / calculateDistance movidos a NpcAiManagerMovement.kt — extensiones.)
}
