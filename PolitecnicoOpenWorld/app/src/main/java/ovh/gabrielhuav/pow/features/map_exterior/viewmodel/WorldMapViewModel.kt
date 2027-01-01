package ovh.gabrielhuav.pow.features.map_exterior.viewmodel

import kotlinx.serialization.encodeToString
import ovh.gabrielhuav.pow.data.json.PowJson
import ovh.gabrielhuav.pow.domain.models.map.cargarColisionesConHuellas
import ovh.gabrielhuav.pow.data.json.jsonOf

import android.content.Context
import android.util.Log
import androidx.compose.ui.graphics.toArgb
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ovh.gabrielhuav.pow.domain.models.geo.GeoPoint
import ovh.gabrielhuav.pow.data.cache.RoadNetworkCache
import ovh.gabrielhuav.pow.data.cache.TileCache
import ovh.gabrielhuav.pow.data.network.WebSocketManager
import ovh.gabrielhuav.pow.data.repository.CollectibleRepository
import ovh.gabrielhuav.pow.data.repository.OverpassRepository
import ovh.gabrielhuav.pow.data.repository.SettingsRepository
import ovh.gabrielhuav.pow.domain.models.ai.LandmarkNavGraph
import ovh.gabrielhuav.pow.domain.models.ai.NpcAiManager
import ovh.gabrielhuav.pow.domain.models.map.ActiveCollectible
import ovh.gabrielhuav.pow.domain.models.map.CarModel
import ovh.gabrielhuav.pow.domain.models.map.ExteriorCollisionsConfig
import ovh.gabrielhuav.pow.domain.models.map.slideAlongCorridor
import ovh.gabrielhuav.pow.domain.models.map.MapWay
import ovh.gabrielhuav.pow.domain.models.map.Npc
import ovh.gabrielhuav.pow.domain.models.map.NpcType
import ovh.gabrielhuav.pow.features.map_exterior.ui.components.PlayerAction
import ovh.gabrielhuav.pow.features.settings.models.ControlType
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sqrt
import org.jetbrains.compose.resources.getString
import ovh.gabrielhuav.pow.shared.recursos.Res
import ovh.gabrielhuav.pow.shared.recursos.wm_horde_approaching
import ovh.gabrielhuav.pow.shared.recursos.wm_carjack_warning
import ovh.gabrielhuav.pow.platform.assets.PowAssets

// ETAPA 4 (Hilt): @HiltViewModel + @Inject. Es AndroidViewModel (necesita Application) y se
// scopea a la ACTIVITY desde MainActivity (by viewModels()) para SOBREVIVIR a la navegación
// (el game loop / gate isMapReady NO se reinician — ver 09 §12). Sus 5 deps las provee AppModule.
@dagger.hilt.android.lifecycle.HiltViewModel
class WorldMapViewModel @javax.inject.Inject constructor(
    application: android.app.Application,
    internal val roadNetworkCache: RoadNetworkCache,
    val tileCache: TileCache,
    internal val settingsRepository: SettingsRepository,
    internal val collectibleRepository: CollectibleRepository,
    /**
     * Lo que el mundo necesita de la plataforma. Ver [WorldMapEnvironment]: es el patrón que
     * sustituye a pasear un `Context` por los 43 archivos del mundo abierto.
     */
    internal val entorno: WorldMapEnvironment
) : androidx.lifecycle.AndroidViewModel(application) {

    internal val soundManager = ovh.gabrielhuav.pow.features.audio.SoundManager.getInstance(application)

    // ─── VIDA / FX DE IMPACTO → los POSEE CombatManager (Etapa 3, manager 3/6) ──────────
    // ⚠️ Estos NO son campos de WorldMapState (no van por la fachada combine): son Compose
    // mutableStateOf que las Views leen DIRECTO (viewModel.playerHealth…). El backing store se
    // mudó a CombatManager; el VM conserva estos miembros DELEGANTES para NO tocar las Views ni
    // las extensiones de combate/vida (siguen escribiendo estos nombres → delegan). Ver
    // CombatManager.kt y CHECKPOINT_SENIOR_refactor.md.
    var playerHealth: Float
        get() = combatManager.playerHealth
        internal set(value) { combatManager.playerHealth = value }
    val maxPlayerHealth get() = combatManager.maxPlayerHealth

    var impactEffectTrigger: Int
        get() = combatManager.impactEffectTrigger
        internal set(value) { combatManager.impactEffectTrigger = value }
    var showHealthBar: Boolean
        get() = combatManager.showHealthBar
        internal set(value) { combatManager.showHealthBar = value }
    var damagePulseTrigger: Int
        get() = combatManager.damagePulseTrigger
        internal set(value) { combatManager.damagePulseTrigger = value }

    // 💥 con throttle: delega en el manager (que mantiene su lastImpactEffectMs).
    internal fun fireImpactEffect() = combatManager.fireImpactEffect()

    // Última horda migratoria avisada al jugador (para no repetir el aviso del HUD). NO es
    // estado de combate/vida → se queda en el VM.
    private var lastHordeSeenMs = 0L

    // Timestamp hasta el cual el jugador es inmune al daño (post-respawn / teletransporte).
    // Mientras System.currentTimeMillis() < respawnImmunityUntilMs, takeDamage es un no-op.
    // Esto evita que golpes "fantasma" de policías/NPCs que aún existen en la zona anterior
    // disparen la animación de daño justo al llegar a la nueva ubicación.
    @Volatile internal var respawnImmunityUntilMs: Long = 0L

    internal var healthBarJob: Job? = null
    internal var promptJob: Job? = null

    // ─── FLAG: tras el video, navegar al minijuego de zombis ──────────────────
    // En lugar de entrar a un interior concreto, la mano lleva al minijuego.
    var pendingZombieMinigame: Boolean = false
        internal set

    // RAM total (y isLowRamDevice) → factor de población. No persiste; se calcula al crear el VM.
    // (ANTES vivía en el Factory manual; con Hilt el VM lo aplica en su init, ver abajo.)
    // 🪦 `computeDeviceTierFactor` se mudó a `AndroidWorldMapEnvironment`: medir la RAM es de
    // Android, y el mundo solo necesita el número. Ver `WorldMapEnvironment.factorDeGama()`.

    internal val _uiState = MutableStateFlow(
        WorldMapState(
            controlType   = settingsRepository.getControlType(),
            controlsScale = settingsRepository.getControlsScale(),
            // 🆕 (2026-07-26) Gatillos L1/L2/R1/R2 del modo pelea, opcionales en el mundo (OFF).
            showShoulderButtons = settingsRepository.getShowWorldShoulderButtons(),
            swapControls  = settingsRepository.getSwapControls(),
            controlsLayout = settingsRepository.getControlsLayout(),
            selectedSkin  = settingsRepository.getPlayerSkin(),   // ← NUEVO
            npcEmojiLod   = settingsRepository.getNpcEmojiLod(),  // optimizar dibujado de NPCs (LOD)
            npcFullEmoji  = settingsRepository.getNpcFullEmoji(), // optimizar para gama baja (emoji total)
            showZoomWidget = settingsRepository.getShowZoomWidget(),
            showSpeedometer = settingsRepository.getShowSpeedometer(),
            showCoordsWidget = settingsRepository.getShowCoordsWidget(),
            // La escolta de la M1 espera a que se cierre el aviso del tutorial (si aún no se vio).
            exteriorTutorialPending = !settingsRepository.getTutorialExteriorSeen()
        )
    )
    // Guardaremos el grafo de ESCOM en memoria para no leer el archivo cada vez
    internal var escomNavGraph: LandmarkNavGraph? = null // usado por WorldMapDesigner.kt

    // ─── ETAPA 3 · MANAGERS CON SUB-ESTADO PROPIO (descomposición del god-object) ────
    // Cada manager posee su MutableStateFlow<XSubState>; el VM los COMPONE en `uiState`
    // (fachada combine, abajo). Ver PLAN_descomponer_WorldMapViewModel.md y CHECKPOINT_SENIOR.
    internal val designerManager = DesignerManager()
    // Manager 2/6: posee el sub-estado UI de COLECCIONABLES (activos/cercano/popup). Los ítems
    // de ESCOM, isZombieHandSpawned e isSpawningCollectible se quedan en el VM (no-UI/game loop).
    internal val collectiblesManager = CollectiblesManager()
    // Manager 3/6: posee el estado UI de VIDA + FX DE IMPACTO (Compose mutableStateOf, NO campos
    // de WorldMapState). El VM expone miembros delegantes (arriba); la lógica de combate/vida
    // sigue como extensiones del VM y delega los writes aquí.
    internal val combatManager = CombatManager()
    // Manager 4/6: posee el sub-estado UI del NIVEL DE BÚSQUEDA (estrellas), el aviso de CARJACK
    // y los DISPAROS de policía visibles + los timers/constantes del subsistema (lógica pura y
    // testeable). La ORQUESTACIÓN (runPoliceTick/handleCarjack/anyAggressorAdjacent/forceExitVehicle)
    // se queda en WorldMapWanted.kt y solo delega los writes. Envuelve conceptualmente a PoliceManager.
    internal val wantedManager = WantedManager()
    // Manager 5/6: posee el sub-estado UI de las TRANSICIONES DE PANTALLA (menú de teletransporte,
    // estaciones de metro/metrobús + fades, fade de la puerta ESCOM). La ORQUESTACIÓN (teleportTo,
    // proximidad, handleInteraction, repos IO) se queda en los parciales y delega los writes.
    internal val transitTeleportManager = TransitTeleportManager()
    // Manager 6/6 (PARTE A): posee el sub-estado UI del REGISTRO DE MISIONES (showMissionLog +
    // completedMissions). El estado de FASE de misión (objetivo/subtítulos/ruta/…) sigue en el VM
    // (entrelazado con el game loop — PARTE B, ver CHECKPOINT_SENIOR_refactor.md).
    internal val campaignManager = CampaignManager()
    internal val survivalManager = SurvivalManager(settingsRepository.getEffectiveSurvivalMode())
    internal var lastSurvivalUpdateMs = 0L
    internal var lastSurvivalSettingCheckMs = 0L
    internal var doorEnterBypass = false
    @Volatile internal var lootCellKey = Long.MIN_VALUE
    internal val lootTaken: MutableMap<String, Long> = java.util.Collections.synchronizedMap(HashMap())
    /** Edificios registrables (t06), calculados una vez de las huellas del campus. */
    internal var searchBuildings: List<ovh.gabrielhuav.pow.domain.models.survival.SearchableBuilding>? = null
    internal var buildingFootprintsAsked = false
    internal var lootCollectibles: List<ovh.gabrielhuav.pow.domain.models.map.ActiveCollectible> = emptyList()
    private val vehicleDodge = ovh.gabrielhuav.pow.domain.models.map.VehicleDodge()
    internal var wasSurvivalNoiseActive = false

    // FACHADA COMBINADA: la UI sigue viendo UN WorldMapState con la MISMA forma; los campos
    // poseídos por managers se SOBREESCRIBEN desde su sub-estado (sus copias en _uiState ya
    // no se escriben — los writers viven en el manager). Eagerly: siempre caliente, igual que
    // el asStateFlow anterior.
    // combine tiene overloads tipados SOLO hasta 5 flows; ya son 6 managers → se ANIDA: el 5º
    // argumento combina (transit, campaign) en un Pair, y el lambda lo desestructura (sigue 100%
    // tipado, sin casts). Al extraer el siguiente manager: mete su flow en ese combine anidado.
    val uiState: StateFlow<WorldMapState> =
        combine(
            _uiState,
            designerManager.state,
            collectiblesManager.state,
            wantedManager.state,
            combine(transitTeleportManager.state, campaignManager.state, survivalManager.state) { transit, campaign, survival ->
                Triple(transit, campaign, survival)
            }
        ) { base, designer, coll, wanted, transitAndCampaign ->
            val (transit, campaign, survival) = transitAndCampaign
            base.copy(
                survivalMode = survival.enabled,
                survivalNeeds = survival.needs,
                survivalInfection = survival.infection,
                survivalBoards = survival.boards,
                doorStates = survival.doors,
                survivalPack = survival.pack,
                survivalArsenal = survival.arsenal,
                survivalFuel = survival.fuel,
                survivalBleeding = survival.bleeding,
                survivalWoundDirt = survival.woundDirt,
                survivalTorch = survival.torch,
                survivalCoat = survival.coat,
                survivalGear = survival.gear,
                survivalCoatWear = survival.coatWear,
                survivalGrime = survival.grime,
                survivalVehicleBattery = survival.vehicleBattery,
                survivalRadio = survival.radioOn,
                survivalFlashlight = survival.flashlightOn,
                survivalFlashlightCharge = survival.flashlightCharge,
                survivalWetness = survival.wetness,
                survivalFractured = ovh.gabrielhuav.pow.domain.models.survival.FractureRules.isFractured(survival.activeMs, survival.fractureHealsAtMs),
                survivalStamina = survival.stamina,
                survivalVehicleHealth = survival.vehicleHealth,
                survivalWeather = survival.weather,
                survivalCraft = survival.craft,
                survivalSkills = survival.skills,
                survivalOccupation = survival.occupation,
                survivalDay = ovh.gabrielhuav.pow.domain.models.survival.DayRules.daysSurvived(survival.activeMs),
                showInteriorDebugOverlay = designer.showInteriorDebugOverlay,
                debugEditTool = designer.debugEditTool,
                debugEditWalls = designer.debugEditWalls,
                debugEditBlocks = designer.debugEditBlocks,
                debugEditNavPed = designer.debugEditNavPed,
                debugEditNavCar = designer.debugEditNavCar,
                activeCollectibles = coll.activeCollectibles,
                nearbyCollectible = coll.nearbyCollectible,
                showClaimedPopupFor = coll.showClaimedPopupFor,
                wantedLevel = wanted.wantedLevel,
                carjackWarning = wanted.carjackWarning,
                policeShots = wanted.policeShots,
                showTeleportMenu = transit.showTeleportMenu,
                metroStations = transit.metroStations,
                nearbyMetroStation = transit.nearbyMetroStation,
                showMetroFade = transit.showMetroFade,
                metroFadeCompleteStation = transit.metroFadeCompleteStation,
                metrobusStations = transit.metrobusStations,
                nearbyMetrobusStation = transit.nearbyMetrobusStation,
                showMetrobusFade = transit.showMetrobusFade,
                metrobusFadeCompleteStation = transit.metrobusFadeCompleteStation,
                showEscomDoorFade = transit.showEscomDoorFade,
                escomDoorFadeComplete = transit.escomDoorFadeComplete,
                pendingDoorDestination = transit.pendingDoorDestination,
                showMissionLog = campaign.showMissionLog,
                completedMissions = campaign.completedMissions
            )
        }.stateIn(viewModelScope, SharingStarted.Eagerly, _uiState.value)

    internal val npcAiManager      = NpcAiManager()
    internal val overpassRepository = OverpassRepository()
    internal var roadNetwork: List<MapWay> = emptyList()

    // ETAPA 4 (Hilt): lo que ANTES hacía el Factory manual tras construir el VM. Va en un init
    // DESPUÉS de declarar npcAiManager (orden de inicialización de Kotlin). GAMA DEL TELÉFONO:
    // escala la población de NPCs; se combina con urbanFactor (densidad urbana) y el ajuste del usuario.
    /**
     * Aviso de "te van a bajar del coche", ya resuelto por el `init` de abajo.
     *
     * ⚠️ Debe declararse ANTES de ese `init`: Kotlin ejecuta inicializadores e `init` en orden de
     * declaración, y si la carga termina sin suspender, un `= ""` posterior borraba el texto (el aviso
     * salía como un rectángulo rojo vacío, DEV-05). `WorldMapScreen` tampoco pinta el aviso en blanco.
     */
    internal var textoCarjack: String = ""

    init {
        npcAiManager.deviceTierFactor = entorno.factorDeGama()
        npcAiManager.userPopulationFactor = settingsRepository.getNpcDensity()
        // ⚠️ **Este texto se PRECARGA y los demás no.** `composeResources` solo resuelve en
        // `suspend`, y el aviso de carjack lo pide `armCarjack` en CADA tick del game loop: un
        // `launch` por tick para resolver la misma cadena sería absurdo. Los avisos que se
        // publican una vez (horda, Prankedy, teletransporte) sí se resuelven en el momento.
        viewModelScope.launch { textoCarjack = getString(Res.string.wm_carjack_warning) }
    }

    // ─── Red de calles expuesta a la UI ──────────────────────────────────────
    // La WorldMapScreen consume este Flow para pintar las Polylines de los
    // caminos transitables ENCIMA de cualquier landmark del Modo Diseñador.
    internal val _roadNetworkFlow = MutableStateFlow<List<MapWay>>(emptyList())
    val roadNetworkFlow: StateFlow<List<MapWay>> = _roadNetworkFlow.asStateFlow()

    internal var roadNetworkNodeGrid: Map<Pair<Int, Int>, List<GeoPoint>> = emptyMap()
    // ETAPA 2 (de-dup routing): algoritmo de routing PURO y TESTEADO (RoadRouterTest). Los
    // gemelos miembro/extensión van delegando aquí uno por uno; ver CHECKPOINT_SENIOR_refactor.md.
    internal val roadRouter = ovh.gabrielhuav.pow.domain.usecases.RoadRouter()

    // ─── Grafo de calles para A* (pathfinding de la policía) ─────────────────
    internal var grafoCalles = GrafoCalles(emptyMap(), emptyMap(), emptyMap())
    internal var routeCalculationJob: Job? = null
    internal var routeRetryJob: Job? = null
    internal var lastNetworkFetchLocation: GeoPoint? = null
    internal var gameLoopJob: Job? = null
    internal var tickCount = 0
    internal val isFetchingNetwork  = AtomicBoolean(false)
    internal var lastFetchAttemptMs = 0L

    // ─── Pre-descarga de tiles de la zona (offline) ──────────────────────────
    internal val tilePrefetch = ovh.gabrielhuav.pow.data.cache.TilePrefetchManager(tileCache)
    internal var lastPrefetchCellKey: String? = null

    internal val REFETCH_DISTANCE_DEG = 0.015
    internal val REFETCH_COOLDOWN_MS  = 5 * 60 * 1000L


    internal var lastVisibleRoadUpdateLocation: GeoPoint? = null
    // 🆕 ¿El tick anterior el jugador estaba en zona libre (ESCOM/ENCB)? Sirve para FORZAR un
    // repintado inmediato de las calles en el tick en que SALE de la zona (el flow quedó vacío
    // y el throttle por distancia lo suprimiría porque el campus es pequeño).
    internal var wasInFreeMovementZone = false
    internal val VISIBLE_ROAD_UPDATE_THRESHOLD = 0.002
    internal val VISIBLE_ROAD_RADIUS = 0.006

    var isSteeringLeftPressed = false
    var isSteeringRightPressed = false
    var isGasPressed = false
    /** Fuerza del volante 0..1 (joystick analógico). */
    var steerAmount = 1f
    /** Dirección del joystick de conducción en pantalla (x derecha, y abajo, -1..1); (0,0) = suelto. */
    var stickX = 0f
    var stickY = 0f
    var isBrakePressed = false

    internal val MAX_SPEED = 0.000017
    internal val ACCELERATION = 0.0000003
    internal val BRAKING_FRICTION = 0.000001
    internal val INTERACT_RADIUS = 0.00008   // ~9 m (🆕 2026-07-13, antes ~18 m: te subía a autos "medio lejos")

    internal val PLAYER_PUNCH_DAMAGE = 15f
    internal var lastAttackTime = 0L
    internal var lastShoveMs = 0L
    internal val ATTACK_COOLDOWN_MS = 1200L
    internal val ATTACK_RADIUS = 0.00008      // ~9 m: golpe CUERPO A CUERPO (antes 0.00022 ≈ ~24 m, pegaba de lejos)

    // ─── ATROPELLO + REACCIONES DE NPC (host) ────────────────────────────────
    internal val RUN_OVER_RADIUS = 0.00003        // ~3 m alrededor del vehículo
    internal val PERSON_BODY_RADIUS_M = 0.4       // cuerpo de un peatón para el atropello (m)
    internal val ZOMBIE_BODY_RADIUS_M = 0.45      // cuerpo de un zombi para el atropello (m)
    internal val RUN_OVER_MIN_SPEED = MAX_SPEED * 0.18  // por debajo no hace daño (estás casi parado)
    // MIDNIGHT CLUB: los PEATONES tienen reflejos sobrehumanos — esquivan SIEMPRE salvo que vayas
    // EXTREMADAMENTE rápido (>= este umbral, casi a fondo). Los zombis no esquivan (shamblean).
    internal val RUN_OVER_EXTREME_SPEED = MAX_SPEED * 0.92
    // El peatón EMPIEZA a esquivar a esta distancia (algo mayor que RUN_OVER_RADIUS) y solo si está
    // DELANTE del coche → da tiempo a animar el sidestep antes del contacto (no teletransporte).
    internal val DODGE_TRIGGER_RADIUS = 0.00007   // ~7-8 m por delante
    internal val DODGE_MS = 480L                  // duración del sidestep animado
    internal val NPC_CONTACT_RADIUS = 0.00006     // ~6.6 m: golpe del NPC agresivo (holgado)
    internal val NPC_CONTACT_DAMAGE = 10f
    internal val NPC_CONTACT_COOLDOWN_MS = 900L
    // Cooldown por NPC para que no drene la vida del jugador en cada tick.
    internal val npcContactCooldowns = ConcurrentHashMap<String, Long>()
    // Cooldown GLOBAL de mordida de zombi: con una horda encima, recibes como mucho UNA mordida
    // cada ZOMBIE_BITE_TO_PLAYER_MS → daño moderado (no muerte instantánea por estar rodeado).
    @Volatile internal var lastZombieBiteMs = 0L
    internal val ZOMBIE_BITE_TO_PLAYER_MS = ovh.gabrielhuav.pow.domain.models.survival.ZombieBiteRules.INTERVAL_MS
    internal val ZOMBIE_BITE_TO_PLAYER_DMG = ovh.gabrielhuav.pow.domain.models.survival.ZombieBiteRules.DAMAGE
    /** Aviso previo de la mordida (t32): último contacto con un zombi y cuándo puede morder por primera vez. */
    internal var lastZombieContactMs = 0L
    @Volatile internal var zombieBiteReadyAtMs = 0L
    // Racha de golpes que le has dado a CADA NPC. A partir de RELENTLESS_HIT_STREAK
    // golpes seguidos, el NPC agresivo se vuelve IMPLACABLE: te persigue y golpea sin
    // parar hasta matarte (o hasta que muera). Cuanto más agresivo seas, peor para ti.
    internal val npcHitStreak = ConcurrentHashMap<String, Int>()
    internal val relentlessNpcs = java.util.Collections.newSetFromMap(java.util.concurrent.ConcurrentHashMap<String, Boolean>())
    internal val RELENTLESS_HIT_STREAK = 6

    // ─── NIVEL DE BÚSQUEDA / POLICÍA ─────────────────────────────────────────
    internal val policeManager = ovh.gabrielhuav.pow.domain.models.ai.PoliceManager()
    // MAX_WANTED_LEVEL se MOVIÓ a WantedManager.MAX_WANTED_LEVEL (manager 4/6). Úsalo vía el manager.

    // ─── POLICÍA DE LA CAMPAÑA (Modo Historia · Misión 1) ────────────────────
    // SEPARADA del sistema de búsqueda del mundo libre para que no choquen los comportamientos.
    // Son 2 policías a pie que siguen al jugador a distancia (ver WorldMapCampaignPolice.kt).
    internal val campaignEscortPolice = ovh.gabrielhuav.pow.domain.models.ai.CampaignEscortPolice()
    // Spawn diferido (una vez por activación); setStorySpawn la re-arma en cada entrada de campaña.
    internal var campaignPoliceActivated = false
    // MISIÓN 1 · CHASE (persecución final): 6 policías + multitud saliendo de la ESCOM
    // (ver WorldMapCampaignPolice.kt). Antes se llamaba "mission2*" en el código; se renombró
    // a mission1Chase* al crear la Misión 2 REAL (el rumor y la mochila, WorldMapMission2.kt).
    internal var mission1ChaseActivated = false
    // CHASE: true una vez que Prankedy ENTRA a la ESCOM (huyendo); deja de animarse a partir de ahí.
    internal var mission1ChasePrankedyEntered = false
    // CHASE: posición EXACTA donde Prankedy desespawneó al meterse a la ESCOM. La policía del REMATE
    // se reúne AQUÍ a "platicar" (no en la puerta del objetivo, que queda unos metros más allá).
    internal var mission1ChasePrankedyExitPoint: GeoPoint? = null
    // Multitud de NPCs que SALEN de la puerta de la ESCOM (hora de salida) y se despawnean al
    // salir de tu fog of war. Lista propia (no la toca NpcAiManager); se fusiona en uiState.npcs.
    internal val mission1ChaseCrowd = ConcurrentHashMap<String, Npc>()
    internal var mission1ChaseCrowdLastSpawn = 0L

    // ─── VIDA DE CAMPUS (ESCOM, mapa global) — lógica en WorldMapCampusLife.kt ────
    // Estudiantes ambientales del campus (ids CAMPUS_*): deambulan y forman corrillos de 3
    // platicando. Lista propia (no la toca NpcAiManager); se fusiona en uiState.npcs vía
    // updateNpcsState. EFÍMEROS: buildSaveData los excluye y no se persisten.
    internal val campusNpcs = ConcurrentHashMap<String, Npc>()

    // ─── MISIÓN 2 · "El rumor" (Modo Historia) — lógica en WorldMapMission2.kt ────
    // Fase de la máquina de estados (Mission2.PHASE_*): 0 = no iniciada, 1 = esconderse de la
    // policía, 2 = rumor, 3 = brote, 4 = plática con Prankedy, 5 = mochila, 6 = completada.
    // Se PERSISTE en la partida (GameSaveData.mission2Phase); los timers NO (el tick re-arma).
    internal var mission2Phase = 0
    // NPCs propios de la Misión 2 (policías de búsqueda, estudiantes del rumor, actores del
    // brote). Lista propia (no la toca NpcAiManager); se fusiona en uiState.npcs.
    internal val mission2Npcs = ConcurrentHashMap<String, Npc>()
    // Timers/cursores internos del tick de la Misión 2 (ver WorldMapMission2.kt).
    internal var mission2DetectSinceMs = 0L
    internal var mission2SafeSinceMs = 0L
    internal var mission2ConvoIndex = 0
    internal var mission2ConvoNextMs = 0L
    internal var mission2EventStage = 0
    internal var mission2EventStageMs = 0L
    internal var mission2PhaseTransitionMs = 0L

    // ─── MISIÓN 3 · "Regreso a la ENCB" — lógica en WorldMapMission3.kt ────
    // Fase (Mission3.PHASE_*): 0 no iniciada, 1 viaje, 2 infiltración, 3 asalto interior,
    // 4 completada. PERSISTIDA en GameSaveData.mission3Phase.
    internal var mission3Phase = 0
    // NPCs del cordón (granaderos) + paparazzi. Se fusionan en uiState.npcs (updateNpcsState).
    internal val mission3Npcs = ConcurrentHashMap<String, Npc>()
    internal var mission3DetectSinceMs = 0L
    // ── BROTE en el cordón (fase 2): zombis rondando la ENCB que pueden CONVERTIR a Prankedy ──
    // (WorldMapMission3.kt). Prankedy te escolta; si un zombi lo alcanza y lo mantiene el tiempo
    // de conversión, se vuelve el "PRANKEDY zombi" INMORTAL que te persigue hasta matarte (=misión
    // fallida). Timers/banderas transitorios (no se serializan; se re-arman al reintentar).
    internal var mission3PrankedyDetectSinceMs = 0L   // contacto sostenido zombi↔Prankedy
    internal var mission3PrankedyConverted = false     // Prankedy ya se convirtió (one-shot por intento)
    internal var mission3ZombieHitCooldownMs = 0L      // cooldown del daño por contacto al jugador
    // El brote (zombis + contención policial) solo se ARMA cuando el jugador llega MUY cerca de la
    // ENCB (no al armarse el cordón lejano). One-shot por intento; se re-arma en stopM3PrankedyEscort.
    internal var mission3BroteArmed = false
    // Histéresis de RE-ENTRADA al asalto (fase 3): tras salir del interior hay que ALEJARSE del
    // centro de la ENCB y volver para re-entrar (evita el bucle de navegación en la puerta).
    internal var mission3ReentryArmed = false
    // RECOMPENSA de la Misión 3: primera arma de fuego (desbloquea RANGED en interiores de
    // campaña). PERSISTIDA en GameSaveData.hasFirearm.
    internal var hasFirearm = false
    /** Gasolina del coche en modo supervivencia (t03); se publica al manager cada segundo. */
    internal var fuelTank = ovh.gabrielhuav.pow.domain.models.survival.FuelRules.START
    internal var fuelEmptyAnnounced = false
    /** t03: gasolina y salud de cada coche que se dejó estacionado (id del coche → estado). */
    internal var carStates: Map<String, ovh.gabrielhuav.pow.domain.models.survival.CarState> = emptyMap()
    /** Los últimos coches que dejaste, en cualquier modo: no se olvidan aunque te alejes. Acotado para que no se acumulen. */
    @Volatile internal var cochesDejados: List<String> = emptyList()
    internal var pumpedHere = false
    internal val pumpLatch =ovh.gabrielhuav.pow.domain.models.survival.NoticeLatch()
    internal val pumpFullLatch = ovh.gabrielhuav.pow.domain.models.survival.NoticeLatch()
    /** Hasta cuándo te sujeta un zombi (t02); frena los pasos a pie. */
    @Volatile internal var grabbedUntilMs = 0L
    /** Hasta cuándo el jugador duerme (t12); mientras tanto no se mueve. */
    @Volatile internal var sleepUntilMs = 0L
    /** Acción con barra de espera en curso (descansar, entrenar, leer; t87) y hasta cuándo dura. */
    @Volatile internal var trainUntilMs = 0L
    /** Instante (elapsedRealtime) en que se apaga la antorcha encendida (t87); 0 = apagada. */
    @Volatile internal var torchUntilMs = 0L
    @Volatile internal var trainKind = ovh.gabrielhuav.pow.domain.models.survival.TrainKind.REST
    /** Crafteo con tiempo (t16): hasta cuándo dura y la corrutina que lo termina. */
    @Volatile internal var craftUntilMs = 0L
    internal var craftJob: kotlinx.coroutines.Job? = null
    /** Ya se avisó del apagón en esta partida (t14). */
    internal var blackoutAnnounced = false
    internal var waterCutAnnounced = false
    /** t14: fogatas encendidas (id → posición y hasta cuándo arden, reloj real). */
    internal val campfires: MutableMap<String, Triple<Double, Double, Long>> = java.util.Collections.synchronizedMap(LinkedHashMap())
    internal var campfireCounter = 0
    /** t05: supervivientes rescatados (0..3), cuándo avisaron y dispararon por última vez (reloj real). */
    @Volatile internal var groupSize = 0
    internal var groupLastWarnMs = 0L
    internal var groupLastShotMs = 0L
    /** t09: trampas de latas puestas (id → posición). */
    internal val traps: MutableMap<String, Pair<Double, Double>> = java.util.Collections.synchronizedMap(LinkedHashMap())
    /** Huertos plantados (t87): id -> (lat, lon, instante de siembra en elapsedRealtime). Solo memoria. */
    internal val plots: MutableMap<String, Triple<Double, Double, Long>> = java.util.Collections.synchronizedMap(LinkedHashMap())
    internal var plotCounter = 0
    /** Barriles de lluvia (t87): id -> (lat, lon, nivel en tragos). Solo memoria. */
    internal val barrels: MutableMap<String, Triple<Double, Double, Double>> = java.util.Collections.synchronizedMap(LinkedHashMap())
    internal var barrelCounter = 0
    /** Cadáveres de zombis (t25): id -> (lat, lon, instante de la baja en elapsedRealtime). Solo memoria. */
    internal val corpses: MutableMap<String, Triple<Double, Double, Long>> = java.util.Collections.synchronizedMap(LinkedHashMap())
    internal var corpseCounter = 0
    /** Objetos caídos (t95): id -> objeto en el suelo (botín de cadáveres y armas soltadas). Solo memoria. */
    internal val drops: MutableMap<String, DroppedLoot> = java.util.Collections.synchronizedMap(LinkedHashMap())
    internal var dropCounter = 0
    /** Datos para dibujar cada cadáver: id de corpses -> (id del NPC, rumbo). Se mantiene junto a [corpses]. */
    internal val corpseInfo: MutableMap<String, Pair<String, Float>> = java.util.Collections.synchronizedMap(HashMap())
    /** Vallas que arma el jugador (t25): id -> (lat, lon). Solo memoria; solo bloquean al jugador a pie. */
    internal val fences: MutableMap<String, Pair<Double, Double>> = java.util.Collections.synchronizedMap(LinkedHashMap())
    internal var fenceCounter = 0
    internal var lastStinkMs = 0L
    internal var radioLastMs = 0L
    /** Tiempo que lleva la comida cruda en la mochila (t25): al cumplir se pudre una pieza. No se guarda. */
    internal var rawAgeMs = 0L
    internal var poisonLeftMs = 0L
    internal var sneaking = false
    /** Bateria del coche del jugador (0-100, t25): se gasta parado con el motor en marcha y se recarga rodando. */
    internal var vehicleBattery = ovh.gabrielhuav.pow.domain.models.survival.BatteryRules.MAX
    internal var batteryDeadAnnounced = false
    internal var radioIndex = 0
    internal var trapCounter = 0
    /** t18: día de la última migración, zona destino de la horda y si ya se avisó (en memoria). */
    internal var hordeDay = 0
    internal var hordeTarget: Long? = null
    internal var hordeWarned = false
    internal val policeLastShotMs = HashMap<String, Long>()
    internal var lastMemoryCheckMs = 0L
    /** Cola de avisos de supervivencia (t31). */
    internal val promptQueue = ovh.gabrielhuav.pow.domain.models.survival.PromptQueue()
    /** ¿La supervivencia está en pausa (interior, misión, carga)? La pantalla lo muestra como «en pausa» (t31). */
    internal val _survivalPaused = MutableStateFlow(false)
    val survivalPausedFlow: StateFlow<Boolean> = _survivalPaused.asStateFlow()
    internal var campusBaseFootprints: List<ovh.gabrielhuav.pow.domain.models.map.CampusFootprint> = emptyList()
    // Se escriben desde IO y se leen en el bucle de juego: @Volatile.
    @Volatile internal var outerFetching = false
    @Volatile internal var outerFetchLat: Double? = null
    @Volatile internal var outerFetchLon: Double? = null
    @Volatile internal var outerRetryAtMs = 0L
    /** Bajas de zombis por zona (t18); se copia a `npcAiManager.zoneKills` y se guarda. */
    internal var zoneKills: Map<Long, Int> = emptyMap()
    /** Último día de supervivencia en el que se repuso población (t18); evita reponer de golpe al cargar una partida. */
    internal var lastRegrowDay = 1
    /** Salud del coche en modo supervivencia (t04); un solo valor que sigue al jugador, como el tanque. */
    internal var vehicleHealth = ovh.gabrielhuav.pow.domain.models.survival.VehicleHealthRules.MAX
    internal var vehicleWreckAnnounced = false
    /** t15: el aviso de elegir oficio se da una sola vez por sesión. */
    internal var occupationHintShown = false
    /** Cerrojos de los avisos de estado (poca gasolina, frío) y si la fractura seguía activa en el tick anterior. */
    internal val lowFuelLatch = ovh.gabrielhuav.pow.domain.models.survival.NoticeLatch()
    internal val coldLatch = ovh.gabrielhuav.pow.domain.models.survival.NoticeLatch()
    internal val wetLatch = ovh.gabrielhuav.pow.domain.models.survival.NoticeLatch()
    internal val hungerLatch = ovh.gabrielhuav.pow.domain.models.survival.NoticeLatch()
    internal val thirstLatch = ovh.gabrielhuav.pow.domain.models.survival.NoticeLatch()
    internal val tiredLatch = ovh.gabrielhuav.pow.domain.models.survival.NoticeLatch()
    internal val woundDirtyLatch = ovh.gabrielhuav.pow.domain.models.survival.NoticeLatch()
    internal val dryByFireLatch = ovh.gabrielhuav.pow.domain.models.survival.NoticeLatch()
    internal val woundInfectedLatch = ovh.gabrielhuav.pow.domain.models.survival.NoticeLatch()
    internal var wasFractured = false
    /** Hasta cuándo el coche no arranca tras subir (puerta, t05). */
    @Volatile internal var carDoorLockedUntilMs = 0L
    internal var lastVehicleCrashMs = 0L
    /** Aliento a pie en modo supervivencia (t11); no se guarda. */
    @Volatile internal var staminaState = ovh.gabrielhuav.pow.domain.models.survival.StaminaState()
    @Volatile internal var staminaMovedThisSecond = false

    // ─── REJUGAR MISIONES (registro de misiones) — lógica en WorldMapMissionLog.kt ────
    // Id de la misión ✔ COMPLETADA que se está REJUGANDO, o null. TRANSITORIO: NO se persiste
    // (no viaja en GameSaveData); buildSaveData clampa las fases a DONE mientras se rejuega y
    // setStorySpawn lo limpia (pizarra limpia al COMENZAR/CARGAR). Ver endMissionReplay.
    internal var replayingMissionId: String? = null

    // ─── MISIONES SECUNDARIAS (side1/side2) — lógica en WorldMapSideMissions.kt ────
    // SIN fase persistida: el id del objetivo activo ES el estado. Actores propios en
    // sideMissionNpcs (fusionados en uiState.npcs); los zombis de side2 van en remoteEntities
    // (prefijo NpcAiManager.SIDE_ZOMBIE_PREFIX → atacables + mover zombi sin apocalipsis).
    internal val sideMissionNpcs = ConcurrentHashMap<String, Npc>()
    internal var sideMissionTransitionMs = 0L
    internal var side2Spawned = false
    internal var side2LastPromptMs = 0L

    // ─── EVENTOS DINÁMICOS del mundo (vida urbana) — lógica en WorldMapDynamicEvents.kt ────
    // Escenas ambientales efímeras (conversación / persecución / mini-brote) cerca del
    // jugador. Actores en dynamicEventNpcs (prefijo DYN_, fusionados en uiState.npcs);
    // NADA se persiste. Tipo/etapa/timers del tick:
    internal val dynamicEventNpcs = ConcurrentHashMap<String, Npc>()
    internal var dynamicEventType = 0
    internal var dynamicEventStage = 0
    internal var dynamicEventStageMs = 0L
    internal var dynamicEventLat = 0.0
    internal var dynamicEventLon = 0.0
    internal var nextDynamicEventMs = 0L
    internal var dynEvtAngle = 0.0

    // ─── CICLO DÍA/NOCHE — lógica en WorldMapDayNight.kt ────
    // Throttle del tick (~1 Hz). El reloj es derivado del epoch (nada que persistir).
    internal var lastDayNightUpdateMs = 0L
    internal var lastContextActionMs = 0L

    // ─── PRANKEDY (NPC compañero) ─────────────────────────────────────────────
    internal val prankedyManager = ovh.gabrielhuav.pow.domain.models.ai.PrankedyManager()
    // Policía REMOTA (de otros jugadores): solo se renderiza, no se simula. id -> (npc, lastSeenMs).
    internal val remotePolice = ConcurrentHashMap<String, Npc>()
    internal val remotePoliceSeen = ConcurrentHashMap<String, Long>()
    internal val REMOTE_POLICE_STALE_MS = 5000L
    // Decaimiento del nivel (lastCrimeTime/lastWantedDecayTime) y sus constantes (WANTED_DECAY_*)
    // se MOVIERON a WantedManager (manager 4/6): la lógica de subida/decaimiento es pura y testeable.
    @Volatile internal var lastPoliceBroadcast = 0L
    @Volatile internal var lastDodgeTime = 0L
    internal val POLICE_BROADCAST_MS = 120L   // ~8 Hz por la red (la simulación sigue a 30 Hz)

    // ─── NIVEL DE BÚSQUEDA / POLICÍA / CARJACK (REFACTOR) ─────────────────────
    // El SUB-ESTADO (wantedLevel/carjackWarning/policeShots) + los timers (lastCrimeTime/
    // lastWantedDecayTime/carjackStartTime) + constantes (MAX_WANTED_LEVEL/WANTED_DECAY_*/CARJACK_MS)
    // viven ahora en WantedManager (manager 4/6). La ORQUESTACIÓN (raiseWantedLevel/tickWantedDecay/
    // anyAggressorAdjacent/handleCarjack/forceExitVehicle/runPoliceTick) sigue en WorldMapWanted.kt y
    // delega los writes al manager. Aquí queda solo lo que esa orquestación necesita del lado del VM:
    internal val CARJACK_ADJ_RADIUS = 0.00009       // ~10 m: NPC agresivo pegado al coche (recorre remoteEntities)
    // ¿El mapa global está en primer plano? El game loop es Activity-scoped y SIGUE corriendo cuando
    // entras a un interior (solo se detiene en onCleared). Sin esto, el audio del loop (stopWalk cada
    // tick con el jugador exterior quieto) PISABA el sonido de pasos de los interiores. WorldMapScreen
    // pone este flag a true/false con un DisposableEffect; el bloque de audio del loop se gatea con él.
    @Volatile internal var worldMapForeground = false
    @Volatile internal var survivalAppResumed = false

    internal val hospitalRespawnPoints = listOf(
        GeoPoint(19.5034, -99.1469),
        GeoPoint(19.4990, -99.1350),
        GeoPoint(19.5070, -99.1400)
    )

    internal val ESCOM_BASE_LAT = 19.50456
    internal val ESCOM_BASE_LON = -99.14674
    internal val ESCOM_OFFSET = 0.001

    // ─── ZONA LIBRE DE LA ENCB (Modo Historia) ───────────────────────────────
    // Bounding box centrado en el spawn de la ENCB. Dentro de él se SUSPENDE la
    // restricción de malla vial (igual que en ESCOM): el jugador y Prankedy se
    // mueven 100% libres por explanadas/áreas verdes. Offset ligeramente mayor que
    // el de ESCOM para cubrir todo el campus (~0.0012° ≈ 130 m de radio).
    internal val ENCB_BASE_LAT = 19.5001588
    internal val ENCB_BASE_LON = -99.1450298
    internal val ENCB_OFFSET = 0.0012

    internal val ESCOM_DOOR_ASSET = "DOORS/ESCOM_DOOR.webp"
    internal val ESCOM_DOOR_INTERACT_RADIUS = 0.00020   // ~20 m

    internal val _escomItems = MutableStateFlow<List<ActiveCollectible>>(emptyList())
    val escomItems: StateFlow<List<ActiveCollectible>> = _escomItems.asStateFlow()

    init {
        viewModelScope.launch(Dispatchers.IO) {
            collectibleRepository.initializeDefaultCollectiblesIfNeeded()
        }
        spawnShineCTOMarker() // AUTO-SPAWN: Coloca la entrada interactuable de Shine CTO al iniciar
        startGameLoop()
        
        // Si ya tenemos una ubicación (p. ej. tras una restauración de estado), intentar spawn
        _uiState.value.currentLocation?.let { checkPrankedySpawn(it) }
    }

// ─── WEBSOCKET MULTIJUGADOR ───────────────────────────────────────────────────

    internal var webSocketManager: WebSocketManager? = null
    internal var messagesCollectorJob: Job? = null
    internal var myPlayerUUID = "Player_${UUID.randomUUID()}"
    internal var myPlayerDisplayName = ""
    internal val remoteEntities = ConcurrentHashMap<String, Npc>()
    /** Contactos jugador-vehículo vigentes: el impacto (💥/miedo/log) se emite una vez por contacto. */
    internal val vehicleContactLatch = ovh.gabrielhuav.pow.domain.models.map.VehicleContactLatch()

    fun connectToMultiplayer(serverUrl: String, playerName: String) {
        myPlayerDisplayName = playerName
        // Identidad del jugador = UID de Firebase si hay sesión (reemplaza al UUID de dispositivo).
        // El servidor, al verificar el token, también usa ese UID como sessionId.
        ovh.gabrielhuav.pow.data.auth.AuthSession.uid?.let { myPlayerUUID = it }
        _uiState.update { it.copy(isMultiplayer = true, playerName = playerName) }
        if (webSocketManager == null) {
            Log.d("WorldMapVM", "Iniciando conexión multijugador a $serverUrl")
            webSocketManager = WebSocketManager(serverUrl)
            messagesCollectorJob?.cancel()
            messagesCollectorJob = viewModelScope.launch(Dispatchers.IO) {
                webSocketManager?.messagesFlow?.collect { messageJson ->
                    handleMultiplayerMessage(messageJson)
                }
            }
        }
        if (webSocketManager?.isConnected() == false) {
            webSocketManager?.connect()
        }
    }

    fun disconnectFromMultiplayer() {
        _uiState.update { it.copy(isMultiplayer = false, playerName = "") }
        webSocketManager?.disconnect()
        webSocketManager = null
        messagesCollectorJob?.cancel()
        messagesCollectorJob = null
        remoteEntities.clear()
        // Sin servidor mandas tú: el rol solo cambia con ROLE_UPDATE, y quien salía como invitado se quedaba con la ciudad vacía.
        isServerDelegatedHost = true
        npcAiManager.pendingDespawns.clear()
        updateNpcsState()
    }

    internal var isServerDelegatedHost = true

    // ─── ANTI-DUPLICACIÓN DE AUTOS (botón Y) ─────────────────────────────────
    // Debounce de subir/bajar + "tombstones" de coches recién abordados: ids que el
    // volcado de la IA y el NPC_BATCH_UPDATE deben IGNORAR unos segundos (si no, el
    // snapshot viejo re-insertaba el coche que acabas de abordar y se duplicaba).
    internal var lastVehicleToggleMs = 0L
    // H: instante en que Prankedy empezó a "subir" al coche (escolta). Sirve de timeout de
    // seguridad: si no llega en PRANKEDY_BOARD_TIMEOUT_MS, se le teletransporta contigo y se sube
    // (evita que el coche quede bloqueado para siempre si no puede pathear hasta ti).
    internal var prankedyBoardingStartMs = 0L
    internal var lastObjDbgMs = 0L   // throttle del log de diagnóstico de objetivos/misión (POW_DBG)

    // Contador de ciclos de IA tras (re)cargar el mundo, para el warm-up de NPCs del
    // gate de carga (npcsWarmedUp). Se reinicia en cada teleport.
    internal var npcWarmupCycles = 0
    internal val boardedCarTombstones = java.util.concurrent.ConcurrentHashMap<String, Long>()
    internal fun isCarTombstoned(id: String): Boolean {
        val until = boardedCarTombstones[id] ?: return false
        if (System.currentTimeMillis() > until) { boardedCarTombstones.remove(id); return false }
        return true
    }


    // ─── MUNDO 3D (WorldMap3d.kt) ───
    // El motor vive aquí y no en la pantalla: sobrevive a giros, a Ajustes y a entrar y salir de interiores.
    private val motor3dPerezoso = lazy { ovh.gabrielhuav.pow.features.map_exterior.world3d.Motor3d(getApplication()) }
    internal val motor3d by motor3dPerezoso
    internal val estado3d = Estado3d()

    // ─── GAME LOOP ───────────────────────────────────────────────────────────────

    private fun startGameLoop() {
        if (gameLoopJob?.isActive == true) return

        gameLoopJob = viewModelScope.launch(kotlinx.coroutines.Dispatchers.Default) {

            while (_uiState.value.currentLocation == null) { kotlinx.coroutines.delay(100) }
            val initialLoc = _uiState.value.currentLocation!!

            if (_uiState.value.mapProvider == MapProvider.OSM) {
                _uiState.update { it.copy(tileSource = TileSource.LOCAL_OSM) }
            }

            val cached = callesIncluidas3d(initialLoc) ?: roadNetworkCache.get(initialLoc.latitude, initialLoc.longitude)
            if (cached != null) {
                _uiState.update { it.copy(roadSource = RoadSource.LOCAL_DB) }
                applyRoadNetwork(cached, initialLoc)
                lastNetworkFetchLocation = initialLoc
            } else {
                _uiState.update { it.copy(roadSource = RoadSource.LOADING) }
                val network = kotlinx.coroutines.withTimeoutOrNull(12_000L) {
                    overpassRepository.fetchRoadNetwork(initialLoc.latitude, initialLoc.longitude)
                }.orEmpty()
                if (network.isNotEmpty()) {
                    _uiState.update { it.copy(roadSource = RoadSource.NETWORK) }
                    applyRoadNetwork(network, initialLoc)
                    lastNetworkFetchLocation = initialLoc

                    launch(kotlinx.coroutines.Dispatchers.IO) {
                        roadNetworkCache.put(initialLoc.latitude, initialLoc.longitude, network)
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                            _uiState.update { it.copy(roadSource = RoadSource.LOCAL_DB) }
                        }
                    }
                } else {
                    // Una instalación nueva no puede quedar atrapada en la pantalla de carga por
                    // un servicio público caído. Dejamos lastNetworkFetchLocation en null para
                    // que maybeRefetchRoadNetwork reintente las calles reales en segundo plano.
                    _uiState.update { it.copy(roadSource = RoadSource.OFFLINE_FALLBACK) }
                    applyRoadNetwork(offlineRoadNetwork(initialLoc), initialLoc)
                }
            }

            var tickCount = 0L
            while (isActive) {
                try {
                    _uiState.value.currentLocation?.let { location ->
                        updateStreetFoodTick(location) // antes del corte de «misión fallida», que también cierra el menú
                        // MISIÓN FALLIDA: congela TODA la simulación de campaña/combate/IA mientras está
                        // arriba el overlay de "Misión fallida" (el movimiento ya está bloqueado). Antes el
                        // loop seguía: re-spawneaba a los policías de escolta, dejaba caminar a los 60 NPCs de
                        // ruta detrás del overlay y Prankedy revivía HOSTIL a los ~60 s → de ahí "la misión
                        // sigue y los policías aparecen sin apariencia" (R3/R10). Se reanuda al REINTENTAR.
                        if (_uiState.value.showMissionFailed) {
                            if (worldMapForeground) { soundManager.stopWalk(); soundManager.stopRun(); soundManager.stopCar() }
                            // Si se falló con la pantalla de carga puesta, la carga termina igual: si no, taparía el aviso para siempre.
                            val e = _uiState.value
                            if (!mundoListo) {
                                mundo3dTick(location)
                                maybeRefetchRoadNetwork(location)
                                if (e.isRoadNetworkReady && e.isMapReady) _uiState.update { it.copy(npcsWarmedUp = true) }
                            }
                            return@let
                        }
                        val inside = isInsideEscom(location.latitude, location.longitude)

                        // Sincroniza la mano con la zona ESCOM:
                        //  - Si salgo de ESCOM: borro la mano (lista + flag).
                        //  - Si entro a ESCOM y aún no hay mano: la genero.
                        if (!inside) {
                            if (_uiState.value.isZombieHandSpawned || _escomItems.value.isNotEmpty()) {
                                _escomItems.value = emptyList()
                                _uiState.update { it.copy(isZombieHandSpawned = false) }
                            }
                        } else {
                            if (!_uiState.value.isZombieHandSpawned && _uiState.value.isRoadNetworkReady) {
                                spawnEscomItems(roadNetwork)
                            }
                        }

                        // ─── AUDIO (de-dup par 8 + GATE 2026-06-21): bloque FUSIONADO desde la extensión muerta
                        // WorldMapGameLoop.kt. soundManager es internal. **GATEADO por worldMapForeground**: el
                        // game loop sigue corriendo en interiores (es Activity-scoped, solo para en onCleared), y
                        // sin este gate su `stopWalk()` por tick PISABA el sonido de pasos de los interiores. En
                        // un interior NO tocamos audio aquí; cada interior gestiona el suyo. ────────────────────
                        if (worldMapForeground) {
                        if (!_uiState.value.isDriving) {
                            when (_uiState.value.playerAction) {
                                PlayerAction.WALK -> {
                                    soundManager.playWalk()
                                    soundManager.stopRun()
                                }
                                PlayerAction.RUN -> {
                                    soundManager.playRun()
                                    soundManager.stopWalk()
                                }
                                else -> {
                                    soundManager.stopWalk()
                                    soundManager.stopRun()
                                }
                            }
                        } else {
                            soundManager.stopWalk()
                            soundManager.stopRun()
                        }

                        // FIX (par 8, 2026-06-21): el sonido de coche suena SOLO cuando TÚ conduces y te
                        // mueves. La lógica original (de la extensión muerta, nunca probada) también lo
                        // activaba con CUALQUIER coche-NPC en movimiento a <0.001° (~111 m); como siempre
                        // hay tráfico, sonaba a coche aunque fueras a pie. Se quitó el tráfico ambiental.
                        val playerDrivingMoving = _uiState.value.isDriving &&
                            kotlin.math.abs(_uiState.value.vehicleSpeed) > 0.0
                        if (playerDrivingMoving) soundManager.playCar() else soundManager.stopCar()

                        if (tickCount % 150 == 0L) {
                            var zombieNear = false
                            for (npc in remoteEntities.values) {
                                if (npc.type == ovh.gabrielhuav.pow.domain.models.map.NpcType.ZOMBIE) {
                                    if (distance(location, npc.location) < 0.0005) {
                                        zombieNear = true
                                        break
                                    }
                                }
                            }
                            if (zombieNear) sonarZombiCerca()
                        }
                        } // ── fin GATE worldMapForeground (audio del mapa global) ──

                        if (tickCount % 30 == 0L) {
                            trySpawningCollectible(location.latitude, location.longitude)
                        }
                        checkCollectibleProximity(location.latitude, location.longitude)

                        // MODO HISTORIA: ¿llegó al objetivo de campaña (p. ej. la ENCB)?
                        // y, en el vecindario de la ENCB, enciende a Prankedy acompañante.
                        if (inCampaign) {
                            checkObjectiveProgress(location)
                            maybeSpawnPrankedyCompanion(location)
                            maybeHideCampaignRouteNearEscom(location)
                            // (Las Misiones 2 y 3 ya NO arrancan solas: se SIGUEN desde el
                            // registro de misiones — Opciones → "Misiones". Ver WorldMapMissionLog.kt.)
                        }

                        checkDestinationArrival()

                        if (tickCount % 30 == 0L && _uiState.value.destinationMarker != null) {
                            updateDestinationRoute()
                        }

                        if (_uiState.value.playerAction == PlayerAction.SPECIAL) {
                            performPlayerAttack()
                        }

                        // Zoom automático: 22 a pie, 21 conduciendo, 20 a muy alta velocidad.
                        updateAutoZoom()

                        if (_uiState.value.isDriving && en3d) {
                            conducir3dTick(location) // velocidades de ciudad y sin carril forzado (WorldMap3d.kt)
                        } else if (_uiState.value.isDriving) {
                            var currentSpeed = _uiState.value.vehicleSpeed
                            var currentRotation = _uiState.value.vehicleRotation

                            // H: si Prankedy está SUBIENDO al coche, el coche NO avanza hasta que se suba.
                            // Timeout de seguridad: si Prankedy no logra abordar en 10 s, se cancela
                            // el bloqueo para que el jugador no quede atrapado.
                            val prankedyBoarding = _uiState.value.prankedyBoarding
                            if (prankedyBoarding) {
                                if (System.currentTimeMillis() - prankedyBoardingStartMs > 10_000L) {
                                    _uiState.update { it.copy(prankedyBoarding = false) }
                                } else {
                                    currentSpeed = 0.0
                                }
                            }
                            // I: a <= 50 m de la ESCOM (durante la escolta/ingreso) el coche SOLO da reversa
                            //    → te obliga a BAJARTE y entrar a pie por la puerta.
                            val driveObjId = _uiState.value.currentObjective?.id
                            val forceWalkNearEscom = inCampaign &&
                                (driveObjId == ovh.gabrielhuav.pow.domain.models.campaign.MissionCatalog.ESCOLTAR_PRANKEDY.id ||
                                 driveObjId == ovh.gabrielhuav.pow.domain.models.campaign.MissionCatalog.INGRESAR_ESCOM.id) &&
                                location.distanceToAsDouble(GeoPoint(
                                    ovh.gabrielhuav.pow.domain.models.campaign.MissionCatalog.ESCOM_FORCEWALK_LAT,
                                    ovh.gabrielhuav.pow.domain.models.campaign.MissionCatalog.ESCOM_FORCEWALK_LON)
                                ) <= ovh.gabrielhuav.pow.domain.models.campaign.MissionCatalog.ESCOM_FORCEWALK_RADIUS_M

                            // Sin gasolina (supervivencia) el motor no responde al acelerador.
                            val fuelOn = survivalManager.state.value.enabled
                            val engineDead = fuelOn && (ovh.gabrielhuav.pow.domain.models.survival.FuelRules.isEmpty(fuelTank) ||
                                ovh.gabrielhuav.pow.domain.models.survival.CarDoorRules.isLocked(System.currentTimeMillis(), carDoorLockedUntilMs) ||
                                ovh.gabrielhuav.pow.domain.models.survival.BatteryRules.isDead(vehicleBattery) ||
                                ovh.gabrielhuav.pow.domain.models.survival.VehicleHealthRules.isWrecked(vehicleHealth))
                            val speedCap = if (fuelOn) MAX_SPEED * ovh.gabrielhuav.pow.domain.models.survival.VehicleHealthRules.speedFactor(vehicleHealth) else MAX_SPEED
                            // Velocidad y rumbo: paso puro en :shared (VehicleDriving, t37).
                            // Joystick por dirección (arriba = sube en pantalla): manda mientras se empuja; si está suelto, los botones.
                            val stick = ovh.gabrielhuav.pow.domain.models.map.VehicleStickDrive.input(
                                stickX, stickY, _uiState.value.mapProvider == MapProvider.ISOMETRIC, currentRotation, currentSpeed,
                            )
                            val steerLeftNow = stick?.steerLeft ?: isSteeringLeftPressed
                            val steerRightNow = stick?.steerRight ?: isSteeringRightPressed
                            val driven = ovh.gabrielhuav.pow.domain.models.map.VehicleDriving.step(
                                ovh.gabrielhuav.pow.domain.models.map.DriveState(currentSpeed, currentRotation),
                                ovh.gabrielhuav.pow.domain.models.map.DriveInput(
                                    gas = (isGasPressed || stick?.gas == true) && !engineDead,
                                    brake = stick?.brake ?: isBrakePressed,
                                    steerLeft = steerLeftNow, steerRight = steerRightNow,
                                    holdForBoarding = prankedyBoarding, reverseOnly = forceWalkNearEscom,
                                    steerAmount = stick?.steerAmount ?: steerAmount,
                                    steerBoost = stick?.steerBoost ?: 1f,
                                ),
                                speedCap, ACCELERATION, BRAKING_FRICTION,
                            )
                            currentSpeed = driven.speed
                            currentRotation = driven.rotationDegrees
                            if (fuelOn) { burnFuel(currentSpeed); stepBattery(currentSpeed) }

                            val angleRad = Math.toRadians(currentRotation.toDouble())
                            // Un grado de longitud mide menos que uno de latitud: sin dividir entre cos(lat) el coche iba ~6 % más lento
                            // hacia el este/oeste y su rumbo real no coincidía con el de su huella (en metros).
                            val dx = kotlin.math.sin(angleRad) * currentSpeed * ovh.gabrielhuav.pow.domain.models.map.VehicleDriving.longitudeScale(location.latitude)
                            val dy = kotlin.math.cos(angleRad) * currentSpeed

                            var tempLoc = GeoPoint(location.latitude + dy, location.longitude + dx)

                            // REBASE AUTOMÁTICO Y COLISIONES:
                            // Comportamiento variado según velocidad y movimientos:
                            val absSpeed = kotlin.math.abs(currentSpeed)
                            val isSteeringSharply = steerLeftNow || steerRightNow

                            // Esquive de tráfico: acumulador puro en :shared (VehicleDodge, t37).
                            // TOMBSTONE: NO empujar la posición de los NPC cuando estás detenido (causaba
                            // órbitas); el rebase lo hace el propio NPC en NpcAiManager.moveNpc (ver "ESQUIVE DE TRÁFICO").
                            vehicleDodge.begin(tempLoc.latitude, tempLoc.longitude, angleRad, absSpeed, MAX_SPEED, isSteeringSharply)
                            for (npc in remoteEntities.values) { // sin copia: este bucle solo lee (sin allocations por tick)
                                if (npc.type == NpcType.CAR || npc.type == ovh.gabrielhuav.pow.domain.models.map.NpcType.POLICE_CAR) {
                                    vehicleDodge.consider(npc.location.latitude, npc.location.longitude)
                                }
                            }
                            vehicleDodge.finish()
                            val dodgeOffsetX = vehicleDodge.offsetLon
                            val dodgeOffsetY = vehicleDodge.offsetLat
                            tempLoc = GeoPoint(tempLoc.latitude + dodgeOffsetY, tempLoc.longitude + dodgeOffsetX)

                            var nearestRoadPoint = getNearestCarRoadPoint(tempLoc)

                            // Auto-centrado suave al carril: si acabamos de rebasar o vamos recto sin girar,
                            // regresamos al centro del camino de forma elegante para no mantenernos fuera de carril.
                            var isAutoCentering = false
                            val timeSinceDodge = System.currentTimeMillis() - lastDodgeTime
                            val isRecoveringFromDodge = dodgeOffsetX == 0.0 && dodgeOffsetY == 0.0 && timeSinceDodge in 1L..1500L

                            if (!isSteeringSharply && isRecoveringFromDodge && absSpeed > 0.0) {
                                val pullLat = nearestRoadPoint.latitude - tempLoc.latitude
                                val pullLon = nearestRoadPoint.longitude - tempLoc.longitude
                                tempLoc = GeoPoint(tempLoc.latitude + pullLat * 0.15, tempLoc.longitude + pullLon * 0.15)
                                nearestRoadPoint = getNearestCarRoadPoint(tempLoc) // recalcular porque nos movimos
                                isAutoCentering = true
                            }

                            val vehicleModel = _uiState.value.currentVehicleModel ?: CarModel.SEDAN
                            val vehicleDims = ovh.gabrielhuav.pow.domain.models.map.CarVariantRules.dimensionsFor(vehicleModel, _uiState.value.currentVehicleId.orEmpty())
                            // Ajuste a la calzada (deslizar / jalar / frenar): paso puro en :shared (VehicleRoadClamp, t37).
                            // Radio expandido al rebasar REDUCIDO (0.00006 → 0.000045 ≈ 5 m): se veía fuera de la carretera.
                            val roadClamp = ovh.gabrielhuav.pow.domain.models.map.VehicleRoadClamp.apply(
                                from = location, target = tempLoc, nearestRoadPoint = nearestRoadPoint,
                                speed = currentSpeed, maxSpeed = MAX_SPEED,
                                radius = ovh.gabrielhuav.pow.domain.models.map.VehicleRoadClamp.corridorRadius(
                                    dodging = dodgeOffsetX != 0.0 || dodgeOffsetY != 0.0, autoCentering = isAutoCentering,
                                ),
                            )
                            currentSpeed = roadClamp.speed
                            val finalLoc = roadClamp.location
                            // Roza el borde sin volante: el coche se alinea con la calle en vez de ir en diagonal contra ella.
                            if (!isSteeringSharply && finalLoc != tempLoc) {
                                currentRotation = ovh.gabrielhuav.pow.domain.models.map.VehicleRoadClamp.alignedHeading(currentRotation, location, finalLoc, currentSpeed)
                            }

                            // La aduana se aplica DESPUÉS del ajuste de carretera: ese ajuste no
                            // puede empujar la carrocería a través de una barda o edificio. Si el coche
                            // ya estaba encimado y la calle queda detrás del edificio, reintenta con el
                            // paso del rumbo para poder salir (ver resolveVehicleDrivingStep).
                            val staticResolution = exteriorCollisions.resolveVehicleDrivingStep(
                                from = location,
                                headingTarget = tempLoc,
                                roadAdjustedTarget = finalLoc,
                                headingDegrees = currentRotation,
                                dimensions = vehicleDims,
                            )
                            if (!staticResolution.reachedTarget) {
                                if (fuelOn) damageVehicle(currentSpeed, againstWall = true)
                                logVehicleCollision(
                                    when (staticResolution.blockedBy) {
                                        ovh.gabrielhuav.pow.domain.models.map.CollisionReason.BUILDING -> "building"
                                        ovh.gabrielhuav.pow.domain.models.map.CollisionReason.WALL -> "wall"
                                        null -> "unknown"
                                    },
                                )
                                _uiState.update {
                                    it.copy(
                                        currentLocation = staticResolution.position,
                                        vehicleSpeed = 0.0,
                                        vehicleRotation = (currentRotation + 360) % 360f,
                                    )
                                }
                            } else {
                                // ATROPELLO: Lógica de esquive de 'main'
                                val isAutoDodging = dodgeOffsetX != 0.0 || dodgeOffsetY != 0.0
                                if (isAutoDodging) lastDodgeTime = System.currentTimeMillis()
                                // Cancelar inmunidad si el jugador gira voluntariamente (para permitir chocar intencionalmente)
                                if (isSteeringSharply) lastDodgeTime = 0L
                                // Destino real del paso: el de la calle o, al salir de un solape, el del rumbo.
                                val moveTarget = staticResolution.position
                                val trafficImpact = runOverNpcs(location, moveTarget, currentSpeed)
                                // La salida por vector mínimo puede empujar contra una barda: si es así, no avanzar.
                                val pushedLocation = trafficImpact?.playerCenter ?: moveTarget
                                val resolvedLocation = if (
                                    trafficImpact != null && pushedLocation != location &&
                                    !resolveVehicleStaticMovement(
                                        exteriorCollisions, location, pushedLocation, currentRotation, vehicleDims,
                                    ).reachedTarget
                                ) location else pushedLocation
                                if (trafficImpact != null) {
                                    if (fuelOn) damageVehicle(currentSpeed, againstWall = false)
                                    currentSpeed *= trafficImpact.playerSpeedMultiplier
                                }
                                _uiState.update {
                                    it.copy(
                                        currentLocation = resolvedLocation,
                                        vehicleSpeed = currentSpeed,
                                        vehicleRotation = (currentRotation + 360) % 360f
                                    )
                                }
                            }
                        }

                        // GOLPES/MORDIDAS por CONTACTO: NPCs agresivos en embestida y ZOMBIS cercanos
                        // dañan al jugador. Cada cliente lo aplica a SU propio jugador (no host-gated).
                        // (Faltaba esta llamada en el loop miembro → ni los NPCs agresivos ni los
                        // zombis hacían daño; solo estaba en la extensión muerta.)
                        applyNpcContactDamage(location)

                        // COMPAÑERO PRANKEDY: spawn diferido + tick de IA (seguir/correr/combatir/
                        // animar/proyectil/diálogo). Cada cliente lo simula para SU propio jugador
                        // (local, como la policía). Antes vivía SOLO en la extensión muerta
                        // WorldMapGameLoop.kt → el loop MIEMBRO gana y nunca lo ejecutaba, por eso el
                        // NPC "no aparecía en el mapa" ni seguía al jugador. checkPrankedySpawn es
                        // idempotente (solo spawnea si location==null && phase!=DEAD) y garantiza el
                        // spawn aunque updateInitialLocation no se haya disparado.
                        checkPrankedySpawn(location)
                        // MISIÓN 2: Prankedy ya NO te sigue; CORRE hacia la puerta de la ESCOM y se
                        // mete (huyendo de la policía, que lo persigue por detrás). Tras entrar, no
                        // se le anima más. Fuera de eso, corre su seguimiento normal.
                        val nowMs = System.currentTimeMillis()
                        val m1c = isMission1ChaseActive()
                        when {
                            m1c && mission1ChasePrankedyEntered -> { /* ya entró: no animar a Prankedy */ }
                            m1c && prankedyManager.phase == ovh.gabrielhuav.pow.domain.models.ai.PrankedyPhase.HIRED ->
                                runMission1ChasePrankedyEscape(location, nowMs)
                            // MISIÓN 2 · fase PLÁTICA: Prankedy está ESTÁTICO esperando que te
                            // acerques a hablar (WorldMapMission2.kt lo spawneó y lo despide).
                            // Sin este gate, runPrankedyTick lo haría SEGUIRTE por el campus.
                            mission2Phase == ovh.gabrielhuav.pow.domain.models.campaign.mission2.Mission2.PHASE_TALK -> { }
                            else -> runPrankedyTick(location, nowMs)
                        }

                        // BALAS de la POLICÍA DEL APOCALIPSIS (caza-zombis): el Host las acumula en
                        // movePoliceHunter; aquí las volcamos a policeShots para DIBUJARLAS (runPoliceTick
                        // de abajo las expira a 450 ms, igual que las de la policía normal).
                        if (npcAiManager.pendingPoliceShots.isNotEmpty()) {
                            val nowS = System.currentTimeMillis()
                            // ⚠️ `drenar()` y no `toList()+clear()`: el `synchronized` de antes ya
                            // no excluye al cerrojo interno de PowListaConcurrente (09 §KMP).
                            val shots = npcAiManager.pendingPoliceShots.drenar()
                            if (shots.isNotEmpty()) {
                                sonarDisparoLejano(shots[0].first)
                                wantedManager.addPoliceShots(shots.map { PoliceShot(it.first, it.second, nowS) })
                            }
                        }

                        // t18: los zombis que mata la policía caza-zombis también cuentan como bajas de su zona.
                        if (npcAiManager.pendingPoliceKills.isNotEmpty()) {
                            npcAiManager.pendingPoliceKills.drenar().forEach { onZombieKilled(it) }
                        }

                        // POLICÍA. Durante la MISIÓN 1 (escolta) corre la policía de la CAMPAÑA
                        // (clase aparte: 2 a pie, siguen a distancia, 1★) y NO el sistema de
                        // búsqueda del mundo libre, para que no choquen. Fuera de la escolta corre
                        // la policía normal del mundo libre. Al terminar la escolta (o salir de la
                        // campaña) se limpia la policía de campaña.
                        // El objetivo de la ESCOM apunta a la PUERTA real (landmark) más cercana.
                        if (isCampaignEscortActive() || isMission1ChaseActive()) syncObjectiveToEscomDoor(location)
                        // Las misiones y la policía esperan a que se quite la pantalla de carga: antes un granadero de la
                        // M3 te descubría mientras cargaba. Si la partida se guardó junto a él, hay unos segundos para esconderse.
                        if (!mundoListo) mission3DetectSinceMs = System.currentTimeMillis() + GRACIA_SIGILO_MS
                        when {
                            // MISIÓN 1: escolta (2 a pie, te siguen a distancia).
                            isCampaignEscortActive() -> {
                                // No arranca (ni avanza) con el aviso del tutorial en pantalla (D-18).
                                if (mundoListo && !_uiState.value.showWastedScreen &&
                                    !_uiState.value.exteriorTutorialPending) {
                                    runCampaignEscortTick(location)
                                }
                            }
                            // MISIÓN 1 · CHASE: persecución (6 policías) + multitud saliendo de la ESCOM.
                            isMission1ChaseActive() -> {
                                if (mundoListo && !_uiState.value.showWastedScreen) {
                                    runMission1ChaseTick(location)
                                }
                            }
                            // MISIÓN 2 · "El rumor": máquina de fases (esconderse/rumor/brote/
                            // plática/mochila) sobre el campus de la ESCOM. Ver WorldMapMission2.kt.
                            isMission2StoryActive() -> {
                                if (mundoListo && !_uiState.value.showWastedScreen) {
                                    runMission2StoryTick(location)
                                }
                            }
                            // MISIÓN 3 · "Regreso a la ENCB": viaje + cordón de granaderos
                            // (sigilo) + entrada al asalto interior. Ver WorldMapMission3.kt.
                            isMission3StoryActive() -> {
                                if (mundoListo && !_uiState.value.showWastedScreen) {
                                    runMission3StoryTick(location)
                                }
                            }
                            // MISIONES SECUNDARIAS (side1 entrega / side2 contención): tick propio;
                            // la policía normal SIGUE corriendo (son misiones de mundo abierto).
                            // Ver WorldMapSideMissions.kt.
                            isSideMissionStoryActive() -> {
                                if (mundoListo && !_uiState.value.showWastedScreen) {
                                    runSideMissionTick(location)
                                    runPoliceTick(location)
                                }
                            }
                            // Fuera de la campaña / misión cumplida / misión SIN SEGUIR: limpia la
                            // policía de campaña y corre la policía normal del mundo libre. Los NPCs
                            // de misión se limpian si su misión ya no se está siguiendo.
                            else -> {
                                if (campaignPoliceActivated || mission1ChaseActivated) clearCampaignPolice()
                                if (mission2Npcs.isNotEmpty() && !isMission2StoryActive()) clearMission2Story()
                                if (mission3Npcs.isNotEmpty() && !isMission3StoryActive()) clearMission3Story()
                                if ((sideMissionNpcs.isNotEmpty() || side2Spawned) && !isSideMissionStoryActive()) {
                                    clearSideMissions()
                                }
                                if (mundoListo && !_uiState.value.showWastedScreen) {
                                    runPoliceTick(location)
                                }
                            }
                        }

                        // EVENTOS DINÁMICOS del mundo (vida urbana: conversaciones, persecuciones,
                        // mini-brotes) + CICLO DÍA/NOCHE. Ambos ticks son baratos (early-outs y
                        // throttle interno ~1 Hz el reloj). Ver WorldMapDynamicEvents/DayNight.kt.
                        if (_uiState.value.isRoadNetworkReady && _uiState.value.isMapReady &&
                            !_uiState.value.showWastedScreen) {
                            runDynamicEventsTick(location)
                            // VIDA DE CAMPUS (ESCOM): estudiantes ambientales del campus.
                            // Ver WorldMapCampusLife.kt (early-outs baratos fuera del campus).
                            runCampusLifeTick(location)
                        }
                        updateDayNightTick()
                        updateContextActionTick(location)
                        updateSurvivalTick()
                        updateMemoryPressureTick()
                        updateOuterBuildingsTick(location)
                        mundo3dTick(location)

                        maybeRefetchRoadNetwork(location)
                        if (_uiState.value.showRoadNetwork || _uiState.value.mapProvider == MapProvider.ISOMETRIC) {
                            updateVisibleRoads(location)
                        }

                        // ORDEN DE CARGA: los NPCs solo se simulan/spawnean cuando el mundo está
                        // COMPLETO (mapa descargado Y red de calles lista). Tras un teleport ambos
                        // flags se apagan → primero tiles, luego calles, y AL FINAL los NPCs.
                        if (_uiState.value.isRoadNetworkReady && _uiState.value.isMapReady) {
                            tickCount++
                            if (tickCount % 3 == 0L) {
                                // Los gatos (CAT_) tienen displayName="Gato" pero NO son jugadores remotos.
                                // Los excluimos del feed de la IA junto con los displayName vacíos.
                                // Los vendedores solo van cuando su campus quedó atrás, para que la IA los quite con él.
                                val npcOnlyList = remoteEntities.values.filter {
                                    it.displayName.isNullOrEmpty() || it.id.startsWith("CAT_") ||
                                        (it.id.startsWith("VENDOR_") && distance(location, it.location) >= 0.02)
                                }
                                npcAiManager.cochesProtegidos = cochesDelJugador()
                                // Se lee una vez por paso: si cambia a la mitad (sales de multijugador), se volcaría la lista del servidor.
                                val soyAnfitrion = isServerDelegatedHost
                                npcAiManager.setServerNpcs(npcOnlyList)

                                // Pasamos los landmarks (edificios) con sus navGraphs al motor
                                npcAiManager.setLandmarks(_uiState.value.landmarks.filter { it.navGraph != null })

                                npcAiManager.updateNpcs(location, soyAnfitrion)
                                val processedNpcs = npcAiManager.getServerNpcs()

                                // HORDA MIGRATORIA: si el Host disparó una oleada, avisar al jugador.
                                if (npcAiManager.hordeIncomingAt != 0L && npcAiManager.hordeIncomingAt != lastHordeSeenMs) {
                                    lastHordeSeenMs = npcAiManager.hordeIncomingAt
                                    launch(kotlinx.coroutines.Dispatchers.Main) {
                                        // ⚠️ El texto se guarda para compararlo luego. Antes se
                                        // comparaba contra el literal EN ESPAÑOL, así que en
                                        // inglés el aviso no se auto-limpiaba nunca.
                                        val aviso = getString(Res.string.wm_horde_approaching)
                                        _uiState.update { it.copy(interactionPrompt = aviso) }
                                        kotlinx.coroutines.delay(3500)
                                        _uiState.update { if (it.interactionPrompt == aviso) it.copy(interactionPrompt = null) else it }
                                    }
                                }

                                // Siempre publicamos los gatos en remoteEntities para que lleguen al renderer,
                                // independientemente de si somos host o no.
                                processedNpcs.filter { it.id.startsWith("CAT_") }.forEach {
                                    remoteEntities[it.id] = it
                                }

                                // Se VACÍA la cola aunque no haya multijugador: si se queda, un id que vuelve a existir (el
                                // coche que acabas de dejar) se borra en el siguiente ciclo.
                                val quitados = if (soyAnfitrion) npcAiManager.pendingDespawns.drenar() else emptyList()
                                quitados.forEach { remoteEntities.remove(it) }
                                // Lo que quedó lejos solo se olvida aquí, sin avisar a nadie.
                                remoteEntities.olvidarLejanos(npcAiManager.lejanos, enLinea = webSocketManager?.isConnected() == true)
                                if (soyAnfitrion) {
                                    // No re-insertar coches recién abordados (snapshot viejo de la IA).
                                    processedNpcs.forEach { if (!isCarTombstoned(it.id)) remoteEntities[it.id] = it }
                                }
                                updateNpcsState()

                                // WARM-UP de NPCs (última fase del gate de carga): tras (re)cargar el
                                // mundo, esperamos unos ciclos de IA (siembra de campus/estacionamientos/
                                // calles) antes de soltar al jugador. ~5 ciclos ≈ 0.5 s, o antes si ya
                                // hay NPCs en pantalla. En zonas vacías igual libera (no bloquea).
                                if (!_uiState.value.npcsWarmedUp) {
                                    npcWarmupCycles++
                                    if (npcWarmupCycles >= 5 || _uiState.value.npcs.isNotEmpty()) {
                                        _uiState.update { it.copy(npcsWarmedUp = true) }
                                    }
                                }

                                webSocketManager?.let { ws ->
                                    launch(kotlinx.coroutines.Dispatchers.IO) {
                                        try {
                                            val myData = MultiplayerPlayer(
                                                id = myPlayerUUID,
                                                displayName = myPlayerDisplayName,
                                                x = location.longitude,
                                                y = location.latitude,
                                                action = _uiState.value.playerAction.name,
                                                facingRight = _uiState.value.isPlayerFacingRight,
                                                isDriving = _uiState.value.isDriving,
                                                carModel = _uiState.value.currentVehicleModel?.name,
                                                carColor = _uiState.value.currentVehicleColor,
                                                vehicleRotation = _uiState.value.vehicleRotation,
                                                health = playerHealth
                                            )
                                            ws.sendMessage(PowJson.encodeToString(myData))

                                            if (soyAnfitrion) {
                                                quitados.forEach { idToRemove ->
                                                    ws.sendMessage(jsonOf(mapOf("type" to "NPC_DESTROY", "npcId" to idToRemove)))
                                                }

                                                if (processedNpcs.isNotEmpty()) {
                                                    val npcBatch = processedNpcs.map { npc ->
                                                        MultiplayerNpc(
                                                            id = npc.id,
                                                            x = npc.location.longitude,
                                                            y = npc.location.latitude,
                                                            rotation = npc.rotationAngle,
                                                            npcType = npc.type.name,
                                                            ownerId = myPlayerUUID,
                                                            carModel = npc.carModel?.name,
                                                            carColor = npc.carColor,
                                                            hairId = npc.visualConfig?.hairId,
                                                            hairColor = npc.visualConfig?.hairColor?.toArgb(),
                                                            shirtColor = npc.visualConfig?.shirtColor?.toArgb(),
                                                            pantsColor = npc.visualConfig?.pantsColor?.toArgb(),
                                                            health = npc.health,
                                                            isDying = npc.isDying,
                                                            aggroUntil = npc.aggroUntil,
                                                            zombieRole = npc.zombieRole.name,
                                                            screamUntil = npc.screamUntil
                                                        )
                                                    }
                                                    ws.sendMessage(jsonOf(mapOf("type" to "NPC_BATCH_UPDATE", "npcs" to npcBatch)))
                                                }
                                            } else {
                                                npcAiManager.pendingDespawns.clear()
                                            }
                                        } catch (e: Exception) {
                                            Log.e("Network", "Error al enviar datos: ${e.message}")
                                        }
                                    }
                                }
                            }
                        }
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e("GameLoop", "Crasheo evitado en el ciclo principal: ${e.message}")
                }
                kotlinx.coroutines.delay(33)
            }
        }
    }

    fun stopGameLoop() { gameLoopJob?.cancel(); gameLoopJob = null }

    // 🪦 TOMBSTONE (2026-08-20): aquí vivía `getLocalizedString(resId: Int, ...)`, que resolvía
    // los textos del mundo con `R.string` + `Context`. **No lo recrees.** Era el último eslabón
    // que ataba el ViewModel del mundo abierto a Android: `R.string` no existe en `commonMain`.
    //
    // Los 14 textos del mundo están ahora en `composeResources` y se resuelven con `getString`,
    // que es **suspend** — de ahí el patrón de `WorldMapAvisos.kt`: en el `launch` viaja SOLO el
    // texto, nunca una bandera de juego. El único que se precarga es el aviso de carjack
    // (`textoCarjack`), porque lo pide el game loop en cada tick.


    internal var exteriorCollisions: ExteriorCollisionsConfig? = null
    /** t42: colisión de los edificios exteriores descargados; se suma a la del campus cada vez que esta se reconstruye. */
    /** t44: el aviso de "sin datos de edificios" sale una vez por racha de fallos. */
    @Volatile internal var outerNoDataShown = false
    /** t51: paquete de edificios incluido en la app; se lee una vez (vacío si no hay archivo). */
    internal val outerPack: List<ovh.gabrielhuav.pow.domain.models.map.FootprintWay> by lazy { ovh.gabrielhuav.pow.domain.models.map.cargarPaqueteEdificios() }
    /** Caja del paquete incluido: solo se usa si cubre todo el radio (ver OuterBuildingRules.packCovers). */
    internal val outerPackBounds: DoubleArray? by lazy { ovh.gabrielhuav.pow.domain.models.map.OuterBuildingRules.packBounds(outerPack) }
    @Volatile internal var outerCollisionPolygons: List<ovh.gabrielhuav.pow.domain.models.map.CollisionPolygon> = emptyList()

    // Llama esta función en el init{} de tu ViewModel
    internal fun loadExteriorCollisions() { // llamado desde WorldMapDesigner.kt
        viewModelScope.launch(Dispatchers.IO) {
            try {
                exteriorCollisions = withOuterCollisions(cargarColisionesConHuellas(survivalManager.state.value.doors))

                npcAiManager.setExteriorCollisions(exteriorCollisions)
                // Exponer al estado para el overlay de Debug Interiores (zonas no caminables).
                val cfg = exteriorCollisions
                val entryDoors = ovh.gabrielhuav.pow.domain.models.map.cargarPuertasDeEntrada()
                withContext(Dispatchers.Main) { _uiState.update { it.copy(exteriorCollisions = cfg, campusEntryDoors = entryDoors) } }

            } catch (e: Exception) {
                Log.e("Collisions", "Error: ${e.message}")
            }
        }
    }

    // DE-DUP: `applyRoadNetwork` ahora vive SOLO como extensión en WorldMapRoadNetwork.kt
    // (sincronizada al cuerpo de este miembro antes de borrarlo). Ver 09 §12.

    // maybeRefetchRoadNetwork(currentLoc) vive en WorldMapRoadNetwork.kt (de-dup 2026-06-21, par 5:
    // miembro canónico movido a la extensión homónima, sincronizado: reconstruye grid+grafo A*).
    // Cascada verificada: rebuildRoadNodeGrid gemelo IDÉNTICO; buildRoadGraph/isInsideEscom/spawnEscomItems
    // def única. NO toca la cadena de routing. (≠ par 2: aquí ningún gemelo de la cascada diverge.)

    // updateVisibleRoads(location, force) vive en WorldMapRoadNetwork.kt (de-dup 2026-06-21, par 6:
    // miembro canónico movido a la extensión homónima, sincronizado: filtro circular + anti-carrera).
    // Cascada verificada: distance/isFreeMovementZone son miembros internal únicos (sin gemelo); todos
    // los call-sites son posicionales (el param se llama `location` en la extensión). (≠ par 2.)

    // handleMultiplayerMessage(messageJson) vive en WorldMapMultiplayer.kt (de-dup 2026-06-21, par 7).
    // Era un gemelo DIVERGENTE en ambos sentidos; se FUSIONÓ en la extensión (safeDisplayName del miembro
    // + los 3 arreglos que la extensión ya tenía pero estaban muertos: MASTER_SYNC_CHECK isRemote,
    // PLAYER_DAMAGE en hilo Main, miedo al combate). Miembro borrado. Ver DEDUP_VM_pendiente.md par 7.

    // addRemoteEntity(remote) vive en WorldMapMultiplayer.kt (de-dup 2026-06-21, par 4: miembro
    // canónico movido a la extensión homónima, sincronizada con la replicación de zombi/vida).
    // Cascada verificada: su único call externo, isCarTombstoned(), es un miembro internal único.

    // REFACTOR: updateNpcsState vive SOLO en WorldMapMultiplayer.kt (la extensión era
    // idéntica a la copia miembro que había aquí).

    fun notifyTileSource(fromCache: Boolean) {
        if (_uiState.value.mapProvider == MapProvider.OSM) return
        val source = if (fromCache) TileSource.LOCAL_CACHE else TileSource.NETWORK
        if (_uiState.value.tileSource != source) {
            _uiState.update { it.copy(tileSource = source) }
        }
    }

    // Tope de rescate (~130 m): por encima, asumimos red incompleta (recién TP) y NO movemos para no volar.
    internal val RESCUE_MAX_DIST_DEG = 0.0012

    fun updateControlSettings(type: ControlType, scale: Float, swap: Boolean) {
        // 🆕 (2026-07-26) Los gatillos L/R se releen AQUÍ (no solo al crear el VM) para que el
        // interruptor de Ajustes → Interfaz se note al volver al mapa, sin reiniciar el juego.
        _uiState.update {
            it.copy(
                controlType = type,
                controlsScale = scale,
                swapControls = swap,
                controlsLayout = settingsRepository.getControlsLayout(),
                showShoulderButtons = settingsRepository.getShowWorldShoulderButtons(),
            )
        }
    }

    internal data class Seg(val s: GeoPoint, val e: GeoPoint,
                            val minLat: Double, val maxLat: Double, val minLon: Double, val maxLon: Double)

    internal val CELL = 0.0025
    // FIX TP aleatorio: distancia máxima (~33 m) a la que el snap-to-road puede
    // "jalar" al jugador hacia una calle. Más lejos = la red no cubre esta zona
    // todavía; el movimiento se ignora en vez de teletransportar.
    internal val MAX_SNAP_DISTANCE_DEG = 0.0003
    internal var indexedRef: List<MapWay>?    = null
    internal var segs: List<Seg>              = emptyList()
    internal var grid: Map<Long, List<Seg>>   = emptyMap()

    // Índice espacial para vías aptas para automóviles (isForCars == true).
    // Se usa en getNearestCarRoadPoint() para que el coche solo pueda circular
    // sobre calles reales, ignorando banquetas, ciclovías y caminos peatonales.
    internal var indexedRefForCars: List<MapWay>? = null
    internal var segsForCars: List<Seg>           = emptyList()
    internal var gridForCars: Map<Long, List<Seg>> = emptyMap()

    // ── DISEÑADOR DE RUTAS / ESTACIONAMIENTOS ───────────────────────────────────────────────────
    // La captura, validación, serialización y export a archivo viven ahora en `DesignerViewModel`
    // (+ el caso de uso PURO `CalculateLocalCoordinatesUseCase` + el launcher SAF de `WorldMapScreen`).
    // Aquí SOLO quedan las "migas de pan" VISUALES del mapa (las dibuja `NativeOsmMap` desde
    // `routeDebugWaypoints`). El flujo viejo por Logcat (`debugPlayerLocalCoordinates` /
    // `toggleParkingMode` / `startNewWay` + `currentWayId`/`debugNodeIdCounter`/`isParkingSlotMode`)
    // se eliminó (de-acoplamiento, 2026-06-22). ──────────────────────────────────────────────────
    /** Añade una miga visual (la ubicación recién capturada) al mapa del diseñador. */
    fun addRouteBreadcrumb(loc: GeoPoint) {
        _uiState.update { it.copy(routeDebugWaypoints = it.routeDebugWaypoints + loc) }
    }

    /** Limpia las migas visuales (al empezar un carril nuevo o tras exportar la ruta). */
    fun clearRouteBreadcrumbs() {
        _uiState.update { it.copy(routeDebugWaypoints = emptyList()) }
    }
    // REFACTOR: ensureIndex/candidates/getNearestPointOnNetwork/project viven SOLO en
    // WorldMapRouting.kt (la extensión, ya sincronizada con el check de landmarks que
    // tenía la copia miembro). pack/cell/distance se quedan aquí porque los usan
    // tanto miembros como extensiones.
    internal fun pack(r: Int, c: Int): Long = r.toLong() * 1_000_003L + c.toLong()
    internal fun cell(v: Double): Int = floor(v / CELL).toInt()

    internal fun distance(a: GeoPoint, b: GeoPoint): Double =
        sqrt((a.latitude - b.latitude).pow(2) + (a.longitude - b.longitude).pow(2))

    fun updateInitialLocation(lat: Double, lon: Double) {
        val loc = GeoPoint(lat, lon)
        if (_uiState.value.isLoadingLocation) {
            _uiState.update { it.copy(currentLocation = loc, isLoadingLocation = false) }
            checkPrankedySpawn(loc) // Iniciar spawn del compañero en cuanto sabemos dónde está el jugador
        }
    }

    // ─── CAMPAÑA / MODO HISTORIA → WorldMapCampaign.kt ──────────────────────
    // setStorySpawn(lat,lon) (punto de entrada del spawn de campaña) vive en
    // WorldMapCampaign.kt. El ESTADO de campaña (inCampaign, campaign*/mission1Chase*/mission2*)
    // sigue aquí abajo. Lógica de misiones: WorldMapCampaignPolice/Prankedy/SaveGame.

    fun updateActionState(action: GameAction, isPressed: Boolean) {
        when (action) {
            GameAction.A -> {
                _uiState.update { it.copy(isRunning = isPressed) }
                val currentAction = _uiState.value.playerAction
                if (isPressed && currentAction == PlayerAction.WALK) {
                    _uiState.update { it.copy(playerAction = PlayerAction.RUN) }
                } else if (!isPressed && currentAction == PlayerAction.RUN) {
                    _uiState.update { it.copy(playerAction = PlayerAction.WALK) }
                }
            }
            GameAction.B -> {
                if (isPressed) {
                    _uiState.update { it.copy(playerAction = PlayerAction.SPECIAL) }
                    idleJob?.cancel()
                } else {
                    _uiState.update { it.copy(playerAction = PlayerAction.IDLE) }
                }
            }
            else -> {}
        }
    }

    // ─── PROVEEDORES DE MAPA / TILES (REFACTOR) ───────────────────────────────
    // setMapProvider / requestMapProvider / commitMapProvider / cancelPendingProvider /
    // preloadProvider / tileUrlFor / fetchTile / prepareMapForEntry / downloadMapAround /
    // gateMapDownloadAfterTeleport / downloadGateTiles / downloadOsmNativeForEntry /
    // cacheOsmTileToRoom / downloadTileBytes / sha256Hex viven en WorldMapProviders.kt.
    // Aquí solo queda el ESTADO que esas extensiones usan:
    internal var providerPreloadJob: Job? = null

    // ─── CARGA INICIAL DEL MAPA (gate de entrada con % de progreso) ───────────
    // (estado usado por WorldMapProviders.kt; las funciones viven allá)
    internal var mapPrepStarted = false

    // ─── MODO HISTORIA: contexto de la partida actual (para el guardado JSON) ──
    // Escuela de la campaña en curso (la fija MainActivity al COMENZAR/CARGAR) e
    // indicador de si estamos en una sesión de campaña (para el auto-guardado al
    // salir). MUNDO LIBRE pone inCampaign=false y no auto-guarda. Ver WorldMapSaveGame.kt.
    internal var campaignSchoolId: String = "escom"
    internal var inCampaign: Boolean = false
    // MODO HISTORIA: el acompañante Prankedy (fase HIRED) se enciende una sola vez por entrada
    // de campaña, solo junto a la ENCB y con un objetivo de la M1 (CampaignRules). setStorySpawn re-arma esta bandera.
    internal var prankedyCompanionActivated: Boolean = false
    // Slot de guardado activo (1..SaveGameRepository.SLOT_COUNT). Lo fija MainActivity al
    // COMENZAR/CARGAR; el auto-guardado al salir escribe en este slot.
    internal var campaignSlot: Int = 1
    // Sala de interiores actual (id de ZombieRoomCatalog) o null si el jugador está en el
    // MAPA GLOBAL. Lo mantiene MainActivity (onRoomChanged al entrar/cambiar de sala, null al
    // salir al mapa). El guardado lo persiste para que CARGAR reabra el interior correcto.
    internal var currentInteriorRoomId: String? = null

    // INVENTARIO de interiores (llaves recogidas) y progreso del puzzle de ENCB_lab1. Los mantiene
    // MainActivity (puente con ZombieInteriorViewModel) para que el GUARDADO los persista y CARGAR los
    // restaure al reabrir el interior.
    internal var currentInteriorInventory: List<String> = emptyList()
    internal var currentInteriorLab1KeyFound: Boolean = false

    // REFACTOR: toggles de widgets + zoom/cámara movidos a WorldMapCameraUi.kt (extensiones del VM,
    // mismo paquete). Los campos de interpolación (lastAutoZoomTarget/targetZoomLevel) siguen aquí (internal).

    // ─── ZOOM AUTOMÁTICO (autoZoomTarget) ───
    // A pie 22; manejando 21, sin depender de la velocidad. Solo se reasigna targetZoomLevel
    // cuando CAMBIA el objetivo automático, así el pinch manual se respeta hasta el siguiente cambio.
    internal var lastAutoZoomTarget = ZOOM_ON_FOOT // último objetivo AUTOMÁTICO de la cámara (autoZoomTarget)
    internal var targetZoomLevel = ZOOM_ON_FOOT // Zoom objetivo para interpolación suave (usado por WorldMapCameraUi.kt)

    // updateAutoZoom / zoomIn / zoomOut / onMapZoomChanged / centerOnPlayer / zoomToPlayer /
    // onMapPanStart / onMapPanEnd → movidos a WorldMapCameraUi.kt (extensiones del VM).

    override fun onCleared() {
        super.onCleared()
        if (motor3dPerezoso.isInitialized()) motor3d.cerrar()
        ovh.gabrielhuav.pow.features.interiores.zombies.viewmodel.InteriorLootBridge.detach()
        stopGameLoop()
        // El gestor de sonido vive más que esta pantalla: sin esto la lluvia seguiría en el menú.
        soundManager.setWeatherSounds(null, raining = false, nearFire = false)
        routeCalculationJob?.cancel()
        routeRetryJob?.cancel()
        messagesCollectorJob?.cancel()
        healthBarJob?.cancel()
        promptJob?.cancel()
        idleJob?.cancel()
        tileCache.closeAll()
        webSocketManager?.disconnect()
    }

    internal var idleJob: Job? = null


    // ─── MODO DISEÑADOR / LANDMARKS (REFACTOR) ────────────────────────────────
    // loadLandmarks / toggleDesignerMode / showAssetPicker / selectLandmark /
    // addLandmarkAtPlayer / moveSelectedLandmark / moveLandmarkTo / rotateSelectedLandmark /
    // scaleXSelectedLandmark / scaleYSelectedLandmark / deleteSelectedLandmark /
    // exportLandmarksToUri / importLandmarksFromUri / saveSelectedLandmark viven en
    // WorldMapDesigner.kt (el estado escomNavGraph sigue aquí).

    // spawnOustedDriver(carLocation) vive en WorldMapEscom.kt (de-dup 2026-06-21: el miembro
    // canónico se movió a la extensión homónima, que estaba muerta/divergida y ya fue sincronizada).


    // ─── TELETRANSPORTE (gate TP + Metro/Metrobús) → WorldMapTeleport.kt ─────
    // teleportTo / teleportToMetroStation / loadMetroStations /
    // teleportToMetrobusStation / loadMetrobusStations / toggleTeleportMenu
    // viven en WorldMapTeleport.kt. El ESTADO usado sigue en el ViewModel.

    // Cualquier control de conducción (girar/acelerar/frenar = A, B, X) recentra en el
    // jugador si el mapa estaba descentrado. El botón Y (SALIR) NO recentra: bajarse del
    // coche es otra acción (onInteractButtonPressed).
    fun driveStick(x: Float, y: Float) { stickX = x; stickY = y; if (x != 0f || y != 0f) recenterIfPanning() }
    fun steerAmount(amount: Float) { steerAmount = amount.coerceIn(0f, 1f) }
    fun steerLeft(pressed: Boolean) { isSteeringLeftPressed = pressed; if (pressed) recenterIfPanning() }
    fun steerRight(pressed: Boolean) { isSteeringRightPressed = pressed; if (pressed) recenterIfPanning() }
    fun accelerate(pressed: Boolean) { isGasPressed = pressed; if (pressed) recenterIfPanning() }
    fun brake(pressed: Boolean) { isBrakePressed = pressed; if (pressed) recenterIfPanning() }
    fun honkHorn() {
        if (_uiState.value.isDrivingPoliceCar) {
            if (conSonidosNuevos) soundManager.playEffect(Son.COMBATE_SIRENA) else soundManager.playPolice1()
        } else {
            soundManager.playHorn()
        }
        val loc = _uiState.value.currentLocation ?: return
        npcAiManager.triggerHorn(loc.latitude, loc.longitude)
        emitSurvivalNoise(ovh.gabrielhuav.pow.domain.models.survival.NoiseSource.HORN)
    }
    private fun recenterIfPanning() { if (_uiState.value.isUserPanningMap) centerOnPlayer() }

    internal val isSpawningCollectible = AtomicBoolean(false)


    // DE-DUP: `startHealthBarTimer` ahora vive SOLO como extensión en WorldMapMisc.kt
    // (cuerpos idénticos; el miembro privado sombreaba a la extensión). Ver 09 §12.

    // triggerWastedSequence() vive en WorldMapMisc.kt (de-dup 2026-06-21, par 3: el miembro canónico
    // se movió a la extensión homónima, que estaba muerta/divergida y ya fue sincronizada al miembro).
    // Cascada verificada: su único call externo, clearCampaignPolice(), tiene una sola definición.

    // ─── COMBATE → WorldMapCombat.kt ────────────────────────────────────────
    // performPlayerAttack / runOverNpcs / provokeApocalypsePolice /
    // applyNpcContactDamage / startRelentlessAttacker viven en WorldMapCombat.kt.
    // Aquí solo queda el ESTADO que usan (lastAttackTime, npcHitStreak, constantes, etc.).

    fun toggleWaypointTargeting(active: Boolean) { _uiState.update { it.copy(isTargetingWaypoint = active) } }

    fun placeDestinationMarker(latitude: Double, longitude: Double) {
        Log.d("Navigation", "Colocando waypoint en: $latitude, $longitude")
        routeRetryJob?.cancel()
        routeCalculationJob?.cancel()
        val newDestination = GeoPoint(latitude, longitude)
        _uiState.update { it.copy(destinationMarker = newDestination, isTargetingWaypoint = false, routeWaypoints = emptyList()) }
        updateDestinationRoute()
    }

    fun clearDestinationMarker() {
        routeRetryJob?.cancel()
        routeCalculationJob?.cancel()
        _uiState.update { it.copy(destinationMarker = null, isTargetingWaypoint = false, routeWaypoints = emptyList()) }
    }

    fun toggleDestinationRoute(show: Boolean) { _uiState.update { it.copy(showDestinationRoute = show) } }

    private fun updateDestinationRoute() {
        val destination = _uiState.value.destinationMarker ?: return
        val currentLoc = _uiState.value.currentLocation ?: return
        if (!_uiState.value.isRoadNetworkReady || roadNetwork.isEmpty()) {
            if (routeRetryJob?.isActive == true) return
            routeRetryJob = viewModelScope.launch {
                delay(1000)
                routeRetryJob = null
                if (_uiState.value.destinationMarker != null) updateDestinationRoute()
            }
            return
        }
        if (routeCalculationJob?.isActive == true) return
        routeRetryJob?.cancel()
        routeRetryJob = null
        routeCalculationJob = viewModelScope.launch(Dispatchers.Default) {
            try {
                Log.d("Navigation", "Calculando ruta...")
                // ETAPA 2 (de-dup routing): la ruta la calcula el RoadRouter PURO (fijado por
                // RoadRouterTest). Matiz documentado: los extremos se snapean SIN el pase-libre
                // por landmarks (cosmético: el 1er/último tramo une jugador/destino con la calle).
                val route = roadRouter.route(
                    roadNetwork,
                    ovh.gabrielhuav.pow.domain.usecases.LatLng(currentLoc.latitude, currentLoc.longitude),
                    ovh.gabrielhuav.pow.domain.usecases.LatLng(destination.latitude, destination.longitude)
                ).map { GeoPoint(it.lat, it.lon) }
                Log.d("Navigation", "Ruta calculada con ${route.size} puntos")
                withContext(Dispatchers.Main) {
                    _uiState.update { it.copy(routeWaypoints = if (route.isNotEmpty()) route else listOf(currentLoc, destination)) }
                    val distToDestinationMeters = currentLoc.distanceToAsDouble(destination)
                    if (distToDestinationMeters <= _uiState.value.destinationArrivalThreshold) clearDestinationMarker()
                }
            } catch (e: Exception) { Log.e("Navigation", "Error calculando ruta: ${e.message}") }
            finally { routeCalculationJob = null }
        }
    }

    // TOMBSTONE: `calculateRouteOnNetwork` eliminado; canónico = `RoadRouter.route` (puro + tests).
    // NO recrear el miembro (ver 09 §12).

    // TOMBSTONE: los miembros `rebuildRoadNodeGrid` y `nearbyRoadNodes` se ELIMINARON; la única
    // implementación vive en `RoadRouter` (delegada vía WorldMapRouting.kt). NO recrearlos (09 §12).

    // ─── APOCALIPSIS ZOMBI GLOBAL → WorldMapInteractions.kt ───────────────

    // ─── Jugabilidad (live, desde Ajustes) ──────────────────────────────────
    /** Multiplicador de densidad de NPCs elegido por el usuario (se combina con gama/ciudad). */
    // setNpcDensity / setNpcEmojiLod / setNpcFullEmoji → WorldMapSettings.kt (extensiones).
    fun setShowRoadNetwork(show: Boolean) {
        _uiState.update { it.copy(showRoadNetwork = show) }
        if (!show) {
            _roadNetworkFlow.value = emptyList()
        } else {
            _uiState.value.currentLocation?.let { loc ->
                updateVisibleRoads(loc, force = true)
            }
        }
    }

    // ¿El punto está dentro del bounding box del campus de la ENCB? (zona libre de campaña)
    internal fun isInsideEncb(lat: Double, lon: Double): Boolean {
        return abs(lat - ENCB_BASE_LAT) < ENCB_OFFSET &&
                abs(lon - ENCB_BASE_LON) < ENCB_OFFSET
    }

    // ZONA DE MOVIMIENTO LIBRE: ESCOM o ENCB. Dentro de cualquiera de los dos campus se
    // suspende la restricción de malla vial (jugador y Prankedy se mueven libres en (x,y)).
    // internal → accesible también desde las extensiones (p. ej. WorldMapPrankedy.kt).
    internal fun isFreeMovementZone(lat: Double, lon: Double): Boolean {
        return isInsideEscom(lat, lon) || isInsideEncb(lat, lon)
    }

    // ¿El punto cae SOBRE el footprint de algún landmark/asset del mapa? Se usa SOLO para el
    // movimiento del JUGADOR: estando sobre un asset (p. ej. el estacionamiento) se suspende el
    // snap a la red de calles y te mueves libre en (x,y). OJO: NO se mete en isFreeMovementZone
    // a propósito → así las calles SIGUEN dibujándose y los NPCs SIGUEN atados a la malla vial.
    // Footprint = caja del asset en metros (baseW/H × escala), alineada a ejes (ignora rotación).
    internal fun isOnLandmark(lat: Double, lon: Double): Boolean {
        val lms = _uiState.value.landmarks
        if (lms.isEmpty()) return false
        val cosLat = kotlin.math.cos(Math.toRadians(lat))
        var bestEdgeM = Double.MAX_VALUE   // diagnóstico: qué tan "dentro/fuera" del landmark más cercano
        var on = false
        for (lm in lms) {
            val halfW = (lm.baseWidthMeters * lm.scaleX) / 2.0
            val halfH = (lm.baseHeightMeters * lm.scaleY) / 2.0
            val dLatM = (lat - lm.location.latitude) * 111_320.0
            val dLonM = (lon - lm.location.longitude) * 111_320.0 * cosLat
            val edge = kotlin.math.max(kotlin.math.abs(dLatM) - halfH, kotlin.math.abs(dLonM) - halfW)
            if (edge < bestEdgeM) bestEdgeM = edge
            if (kotlin.math.abs(dLatM) <= halfH && kotlin.math.abs(dLonM) <= halfW) { on = true }
        }
        // DIAGNÓSTICO (POW_DBG, throttle ~1.5 s): nº de landmarks y "borde" del más cercano (m). Si
        // bestEdge>0 NUNCA estás sobre un asset (footprints chicos o estás siempre en la calle).
        val nowDbg = System.currentTimeMillis()
        if (nowDbg - lastLandmarkDbgMs > 1500L) {
            lastLandmarkDbgMs = nowDbg
            android.util.Log.d("POW_DBG", "isOnLandmark: lms=${lms.size} on=$on bordeMasCercano=${"%.1f".format(bestEdgeM)}m")
        }
        return on
    }
    private var lastLandmarkDbgMs = 0L

    // Normaliza un navgraph recién deserializado. Gson NO aplica los defaults de Kotlin a los campos
    // AUSENTES del JSON: si los `ways` de escom_navgraph.json no traen isForCars/isForPeople, llegan
    // como `false` → los autos NO casan con NINGÚN carril (matchType en NpcAiManager) y los carros del
    // estacionamiento "no surten efecto". Restauramos la intención por la convención de id que ya usa la
    // IA (id < 200 = autos, id >= 200 = peatonal). Solo toca ways que vienen sin clasificar (ambos false).
    internal fun normalizeNavGraph(ng: LandmarkNavGraph?): LandmarkNavGraph? {
        if (ng == null) return null
        val fixedWays = ng.ways.map { w ->
            if (!w.isForCars && !w.isForPeople) w.copy(isForCars = w.id < 200, isForPeople = w.id >= 200) else w
        }
        return ng.copy(ways = fixedWays)
    }


    fun checkDestinationArrival() {
        val destination = _uiState.value.destinationMarker ?: return
        val currentLoc = _uiState.value.currentLocation ?: return
        val distToDestinationMeters = currentLoc.distanceToAsDouble(destination)
        if (distToDestinationMeters <= _uiState.value.destinationArrivalThreshold) clearDestinationMarker()
    }

    // ─── Selector de skin ────────────────────────────────────────────────

    // toggleSkinSelector / selectSkin / refreshSkin → WorldMapSettings.kt (extensiones).

    // ─── ShineCTO Easter Egg ────────────────────────────────────────────────

    // ─── EASTER EGG ShineCTO + PUERTA ESCOM → WorldMapShineCTO.kt ────────────
    // spawnShineCTOMarker / onShineCTODiscoveryConfirmed / consumeNavigateToShineCTO /
    // dismissShineCTODiscovery / onEscomDoorFadeComplete / consumeEscomDoorNavigation
    // viven en WorldMapShineCTO.kt.

    // ─── Metro Stations Fade ───────────────────────────────────────────────────
    // El sub-estado de fade/estación lo POSEE transitTeleportManager (manager 5/6); estos
    // miembros delegan y limpian el interactionPrompt (de OTRO grupo) cuando el fade dispara.
    fun onMetroFadeComplete() {
        if (transitTeleportManager.onMetroFadeComplete()) {
            _uiState.update { it.copy(interactionPrompt = null) }
        }
    }

    fun consumeMetroFadeComplete() {
        transitTeleportManager.consumeMetroFadeComplete()
    }
    fun onMetrobusFadeComplete() {
        if (transitTeleportManager.onMetrobusFadeComplete()) {
            _uiState.update { it.copy(interactionPrompt = null) }
        }
    }

    fun consumeMetrobusFadeComplete() {
        transitTeleportManager.consumeMetrobusFadeComplete()
    }

    // ─── TIENDA (VENDEDORES) ─────────────────────────────────────────────────
    fun closeVendorMenu() {
        _uiState.update { it.copy(showVendorMenu = false) }
    }

    fun buyItemFromVendor(itemName: String) {
        if (survivalManager.state.value.enabled) {
            buySurvivalItem(itemName)
            return
        }
        // Reproducir sonido de compra/consumir
        soundManager.playEffect(Son.CAJA_REGISTRADORA)
        if (conSonidosNuevos) soundManager.playEffect(Son.BILLETE, delayMs = 300L)
        
        // Curar al jugador y mostrar mensaje
        playerHealth = 100f
        showHealthBar = true
        damagePulseTrigger++ // Forzar recomposición visual si es necesario
        
        _uiState.update {
            it.copy(
                showVendorMenu = false, // Cerrar menú
                interactionPrompt = "¡Compraste y consumiste $itemName! Salud al máximo."
            )
        }
        
        // Ocultar mensaje después de unos segundos
        viewModelScope.launch {
            kotlinx.coroutines.delay(3000)
            _uiState.update { if (it.interactionPrompt?.startsWith("¡Compraste") == true) it.copy(interactionPrompt = null) else it }
        }
    }
}

