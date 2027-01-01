package ovh.gabrielhuav.pow.features.map_exterior.viewmodel

import ovh.gabrielhuav.pow.domain.models.geo.GeoPoint
import ovh.gabrielhuav.pow.domain.models.ai.PrankedyAnimState
import ovh.gabrielhuav.pow.domain.models.ai.PrankedyPhase
import ovh.gabrielhuav.pow.domain.models.map.ActiveCollectible
import ovh.gabrielhuav.pow.domain.models.map.CarModel
import ovh.gabrielhuav.pow.domain.models.map.InteriorBuilding
import ovh.gabrielhuav.pow.domain.models.map.Landmark
import ovh.gabrielhuav.pow.domain.models.map.Npc
import ovh.gabrielhuav.pow.features.map_exterior.ui.components.PlayerAction
import ovh.gabrielhuav.pow.features.map_exterior.ui.components.PlayerSkin
import ovh.gabrielhuav.pow.features.settings.models.ControlType

const val ZOOM_LOADING = 18.0
const val ZOOM_GAMEPLAY_OSM = 22.0  // Nivel de zoom para OSMDroid Nativo (máximo por defecto)
const val ZOOM_GAMEPLAY_WEB = 19.0  // Nivel máx. de TILES reales que se pre-descargan en web (NO es el zoom de juego)

// ─── Zoom de juego por estado (todos los proveedores) ────────────────────────
const val ZOOM_ON_FOOT      = 22.0  // a pie (default)
const val ZOOM_DRIVING      = 21.0  // conduciendo

/** Zoom objetivo automático: depende SOLO de si conduces (la velocidad no mueve la cámara). */
fun autoZoomTarget(isDriving: Boolean): Double = if (isDriving) ZOOM_DRIVING else ZOOM_ON_FOOT

// ─── Zona de interacción de estaciones de transporte (metro/metrobús) ─────────
// 60 m (4× los 15 m base de coleccionables/puertas). Las estaciones de metro.json
// salen de Overpass y A VECES caen sobre un edificio que no es accesible por calle:
// con snap-to-road el jugador nunca puede pisar el logo. Una zona amplia permite
// entrar desde cualquier calle CERCANA aunque el logo sea inaccesible. Esta zona
// se DIBUJA en el mapa (círculo) en web (Leaflet) y OSM nativo para que sea visible.
// Si cambias el valor, sincroniza el círculo del web (WorldMapLeafletHtml.updateMetro).
const val METRO_INTERACT_RADIUS_METERS = 30.0
// Metrobús: 18 m quedó DEMASIADO chico (no se alcanzaban estaciones sobre edificios → "no puedo entrar").
// 30 m: enterable como el metro, pero más chico que el 45 original que se sentía enorme. Se sincroniza con
// su círculo web (WorldMapLeafletHtml.updateMetrobus). Si vuelve a sentirse grande, bajar con cuidado.
const val METROBUS_INTERACT_RADIUS_METERS = 30.0

// Un disparo de policía (origen → jugador) con su marca de tiempo, para dibujar la
// "bala"/trazo unos milisegundos y que se vea de dónde viene el balazo.
data class PoliceShot(
    val from: GeoPoint,
    val to: GeoPoint,
    val at: Long
)

enum class RoadSource { LOADING, LOCAL_DB, NETWORK, OFFLINE_FALLBACK }
enum class TileSource  { LOCAL_OSM, LOCAL_CACHE, NETWORK }

// Herramienta activa del EDITOR del Debug Interiores. Define qué geometría se dibuja
// al capturar puntos caminando con el jugador:
//   WALL    = barda (línea ROJA, bloquea el paso)
//   BLOCK   = zona NO caminable (polígono ROJO translúcido, p. ej. un edificio)
//   NAV_PED = camino peatonal (línea VERDE, por donde caminan los NPCs)
//   NAV_CAR = camino de autos / estacionamiento (línea NARANJA)
enum class DebugEditTool { NONE, WALL, BLOCK, NAV_PED, NAV_CAR }

data class WorldMapState(
    /** t21: con poca memoria se omiten los adornos (manchas de suelo y lluvia animada). Lo escribe `updateMemoryPressureTick`. */
    val lowDetailMode: Boolean = false,
    // ⚠️ LO POSEE SurvivalManager: solo se escribe a través de sus métodos.
    val survivalMode: Boolean = false,
    val survivalNeeds: ovh.gabrielhuav.pow.domain.models.survival.SurvivalNeeds =
        ovh.gabrielhuav.pow.domain.models.survival.SurvivalNeeds(),
    val survivalInfection: ovh.gabrielhuav.pow.domain.models.survival.InfectionState =
        ovh.gabrielhuav.pow.domain.models.survival.InfectionState(),
    // ⚠️ LO POSEE SurvivalManager (tablones y puertas cambiadas); `doorMenuId` es de la vista (id `<huella>_e<arista>`).
    val survivalBoards: Int = 0,
    val doorStates: Map<String, ovh.gabrielhuav.pow.domain.models.map.DoorRuntime> = emptyMap(),
    val doorMenuId: String? = null,
    val survivalPack: ovh.gabrielhuav.pow.domain.models.survival.SurvivalPack = ovh.gabrielhuav.pow.domain.models.survival.SurvivalPack(),
    val survivalFuel: Double = 70.0,
    val survivalBleeding: Boolean = false,
    /** Suciedad de la herida (0-100, t87). */
    val survivalWoundDirt: Double = 0.0,
    val survivalTorch: Boolean = false,
    val survivalFractured: Boolean = false,
    /** t20: hay un coche al alcance de Y (subir); lo calcula `updateContextActionTick` a ~4 Hz. */
    val nearCar: Boolean = false,
    val survivalCoat: Boolean = false,
    val survivalGear: ovh.gabrielhuav.pow.domain.models.survival.Gear = ovh.gabrielhuav.pow.domain.models.survival.Gear(),
    val survivalCoatWear: Double = 0.0,
    val survivalGrime: Double = 0.0,
    // Agachado (sigilo): solo memoria.
    val survivalSneaking: Boolean = false,
    // Cuerpos de zombis que dejó el jugador (solo memoria; la vista iso los dibuja tumbados). La lista se reemplaza solo al cambiar.
    val corpses: List<ovh.gabrielhuav.pow.domain.models.survival.CorpseView> = emptyList(),
    val survivalVehicleBattery: Double = 100.0,
    val survivalRadio: Boolean = false,
    val survivalFlashlight: Boolean = false,
    val survivalFlashlightCharge: Double = 60.0,
    /** t14: está al calor de una fogata (cuenta como estar a cubierto del frío). */
    val survivalWarm: Boolean = false,
    /** t05: supervivientes rescatados que viajan contigo (0..3). */
    val survivalGroup: Int = 0,
    /** t11: humedad de la ropa (0-100), de `SurvivalManager`. */
    val survivalWetness: Double = 0.0,
    val survivalStamina: Double = 100.0,
    val survivalVehicleHealth: Double = 100.0,
    /** Clima y día de supervivencia (t13); los publica `SurvivalManager`. */
    val survivalWeather: ovh.gabrielhuav.pow.domain.models.survival.Weather = ovh.gabrielhuav.pow.domain.models.survival.Weather.CLEAR,
    val survivalDay: Int = 1,
    val survivalCraft: ovh.gabrielhuav.pow.domain.models.survival.CraftProgress? = null,
    val survivalSkills: ovh.gabrielhuav.pow.domain.models.survival.SurvivalSkills = ovh.gabrielhuav.pow.domain.models.survival.SurvivalSkills(),
    val survivalOccupation: ovh.gabrielhuav.pow.domain.models.survival.Occupation = ovh.gabrielhuav.pow.domain.models.survival.Occupation.NINGUNO,
    val survivalArsenal: ovh.gabrielhuav.pow.domain.models.survival.SurvivalArsenal = ovh.gabrielhuav.pow.domain.models.survival.SurvivalArsenal(),
    /** Botín suelto cercano (modo supervivencia, t09): solo para dibujarlo; lo calcula `refreshSurvivalLoot`. */
    val survivalLoot: List<ovh.gabrielhuav.pow.domain.models.survival.LootPoint> = emptyList(),
    val currentLocation: GeoPoint? = null,
    val isLoadingLocation: Boolean = true,
    val zoomLevel: Double = ZOOM_LOADING,
    // Vista inicial: la del estilo de juego por defecto (local, sin credenciales ni marcas de agua)
    val mapProvider: MapProvider = ovh.gabrielhuav.pow.domain.models.settings.GameStyleRules.mapProvider(ovh.gabrielhuav.pow.domain.models.settings.GameStyleRules.DEFAULT),
    // Cambio de proveedor con precarga: el nuevo se precarga en segundo plano mientras
    // sigues usando el actual. Cuando 'pendingProviderReady' es true, se avisa para cambiar.
    val pendingProvider: MapProvider? = null,
    val pendingProviderReady: Boolean = false,
    // Carga inicial del mapa: se descargan los tiles del proveedor alrededor del
    // spawn antes de dejar entrar. 'mapLoadProgress' va de 0f a 1f (solo tiles).
    val isMapReady: Boolean = false,
    val mapLoadProgress: Float = 0f,
    // Última fase del gate de carga: los NPCs (campus/estacionamientos/calles) ya
    // corrieron sus primeros ciclos de IA. worldReady = ubicación && calles && mapa && NPCs.
    val npcsWarmedUp: Boolean = false,
    val showSettingsDialog: Boolean = false,
    val npcs: List<Npc> = emptyList(),
    val isRoadNetworkReady: Boolean = false,
    val roadSource: RoadSource = RoadSource.LOADING,
    val tileSource: TileSource = TileSource.NETWORK,
    val showCacheWidget: Boolean = true,
    val showFpsWidget: Boolean = false,
    // Widget de nivel de zoom (Ajustes → Interfaz): muestra el zoom actual en vivo,
    // útil para encontrar el nivel óptimo antes de fijarlo por defecto.
    val showZoomWidget: Boolean = false,
    // Widget velocímetro (Ajustes → Interfaz): velocidad en km/h, visible solo al conducir.
    val showSpeedometer: Boolean = true,
    // Widget de coordenadas (Ajustes → Interfaz): X=longitud, Y=latitud, Z=GLOBAL.
    val showCoordsWidget: Boolean = false,
    val controlType: ControlType = ControlType.JOYSTICK, // Default: JOYSTICK (las flechitas se cambian en Ajustes)
    val controlsScale: Float = 1.0f,
    // 🆕 (2026-07-26) Gatillos L1/L2/R1/R2 (estilo del modo pelea) sobre los controles. Default
    // FALSE: en el mundo abierto todavía no tienen acción, así que solo aparecen si los pides.
    val showShoulderButtons: Boolean = false,
    val swapControls: Boolean = false,
    // Editor de controles: posición/escala/opacidad de los bloques de movimiento y acción.
    val controlsLayout: ovh.gabrielhuav.pow.features.settings.models.ControlsLayout = ovh.gabrielhuav.pow.features.settings.models.ControlsLayout(),

    // ─── Skin del jugador ────────────────────────────────────────────────
    val selectedSkin: PlayerSkin = PlayerSkin.LAZARO,
    val showSkinSelector: Boolean = false,

    // Estados del personaje
    val playerAction: PlayerAction = PlayerAction.IDLE,
    val isPlayerFacingRight: Boolean = true,
    /** Último ángulo de mundo del movimiento (solo vista isométrica); null = aún no se movió. */
    val playerMoveAngle: Float? = null,
    val isRunning: Boolean = false,
    val isDriving: Boolean = false,
    val currentVehicleModel: CarModel? = null,
    val currentVehicleColor: Int? = null,
    /** Id del coche que conduces: de él sale la variante (camión, tractocamión, autobús) y se conserva al bajarte. */
    val currentVehicleId: String? = null,
    val vehicleSpeed: Double = 0.0,
    val vehicleRotation: Float = 0f,
    val vehicleIsFirstTimeBoarded: Boolean = true,
    // ¿El jugador conduce una PATRULLA robada? → se dibuja con el asset de policía (skin)
    // en vez de un auto normal. Se pone al abordar una POLICE_CAR y se limpia al bajarse.
    val isDrivingPoliceCar: Boolean = false,
    val landmarks: List<Landmark> = emptyList(),
    // ⚠️ LO POSEE TransitTeleportManager (manager 5/6) — escribir vía setTeleportMenu/
    // clearTransitOnTeleport (ver el bloque de metro/metrobús más abajo).
    val showTeleportMenu: Boolean = false,

    val isUserPanningMap: Boolean = false,

    // Multijugador
    val isMultiplayer: Boolean = false,
    val playerName: String = "",

    // ─── APOCALIPSIS ZOMBI GLOBAL ────────────────────────────────────────
    val globalZombieMode: Boolean = false,

    // ─── MODO DISEÑADOR ──────────────────────────────────────────────────
    val isDesignerMode: Boolean = false,
    val selectedLandmarkId: Long? = null,
    val showAssetPicker: Boolean = false,

    // Coleccionables
    // ⚠️ LOS POSEE CollectiblesManager (Etapa 3, manager 2/6) — NO escribirlos con
    // _uiState.update: la fachada combine los SOBREESCRIBE desde collectiblesManager.state
    // (un write directo aquí sería ignorado = bug sordo). Escríbelos vía el manager.
    val activeCollectibles: List<ActiveCollectible> = emptyList(),
    val nearbyCollectible: ActiveCollectible? = null,
    val showClaimedPopupFor: ActiveCollectible? = null,
    val interactionPrompt: String? = null,
    val showWastedScreen: Boolean = false,
    // MISIÓN 1: si te atrapa la POLICÍA en la escolta/ingreso, la pantalla dice "BUSTED"
    // (te ARRESTAN, estilo GTA) en vez de "WASTED". Solo cambia el rótulo; el flujo de
    // misión fallida es el mismo.
    val wastedIsBusted: Boolean = false,
    val showVendorMenu: Boolean = false,
    // Modelo del puesto de la calle 3D cuyo menú de comida está abierto (ver WorldMapStreetFood.kt).
    val streetFoodStall: String? = null,
    // MODO HISTORIA: pantalla "MISIÓN FALLIDA" (cuando la policía mata a Prankedy en la escolta).
    val showMissionFailed: Boolean = false,
    // MODO HISTORIA: el aviso de primera visita «Tutorial de controles» del exterior está pendiente o
    // abierto. Mientras sea true la escolta de la M1 NO arranca: antes corría detrás del aviso (D-18).
    // Lo fija el VM al crearse (ajuste TUTORIAL_EXTERIOR_SEEN) y lo apaga la View al cerrar el aviso.
    val exteriorTutorialPending: Boolean = false,
    // 🆕 INVENTARIO EN EL MAPA (2026-07-13): panel de solo lectura con los objetos de misión
    // (llaves/lata; mismos datos que interiores vía currentInteriorInventory). Abre MANTENIENDO
    // Y a pie; el toque corto de Y sigue siendo subir/bajar del auto.
    val showWorldInventory: Boolean = false,

    // ─── NIVEL DE BÚSQUEDA (estilo GTA) ──────────────────────────────────────
    // ⚠️ LOS POSEE WantedManager (Etapa 3, manager 4/6) — NO escribirlos con _uiState.update:
    // la fachada combine los SOBREESCRIBE desde wantedManager.state (un write directo aquí sería
    // ignorado = bug sordo). Escríbelos vía el manager (raiseWantedLevel/setWantedLevel/setMaxWanted/
    // clearWanted/armCarjack/clearCarjack/addPoliceShots/mergeAndPrunePoliceShots).
    // Sube al golpear NPCs; mientras sea > 0 aparecen patrullas que te persiguen.
    val wantedLevel: Int = 0,
    // Aviso cuando un perseguidor (policía o NPC) está por bajarte del vehículo.
    val carjackWarning: String? = null,
    // Disparos de policía activos (se dibujan como trazos breves y luego se purgan).
    val policeShots: List<PoliceShot> = emptyList(),

    // ─── NAVEGACIÓN / MARCADOR DE DESTINO ────────────────────────────────
    val destinationMarker: GeoPoint? = null,
    val isTargetingWaypoint: Boolean = false,
    val routeWaypoints: List<GeoPoint> = emptyList(),
    val showDestinationRoute: Boolean = true,
    // MODO HISTORIA: línea GPS ROJA de la misión "Lleva a Prankedy a un lugar seguro"
    // (ruta A* ENCB→ESCOM sobre la red vial). Vacía = sin línea (free roam o ya llegó).
    val campaignRouteWaypoints: List<GeoPoint> = emptyList(),
    val destinationArrivalThreshold: Double = 20.0,
    val showZombiVideo: Boolean = false,
    val isZombieHandSpawned: Boolean = false,

    // ─── INTERIORES ZOMBIE ───────────────────────────────────────────────
    // Cuando el jugador activa una ZombiHand, aquí queda guardado a qué
    // edificio debe ser llevado tras terminar el video.
    val pendingInteriorDestination: InteriorBuilding? = null,

    // ─── MODO DEBUG DE INTERIORES ────────────────────────────────────────
    // Cuando está activado, se pintan los 6 marcadores fijos de los edificios
    // y el bounding box de ESCOM sobre el mapa, para ajustar coordenadas.
    // ⚠️ ETAPA 3: este campo LO POSEE `DesignerManager` — su valor en uiState viene de la
    // fachada combine del VM. NO escribirlo con _uiState.update (sería sobreescrito/ignorado).
    val showInteriorDebugOverlay: Boolean = false,
    // Colisiones del exterior (polígonos = zonas NO caminables, p. ej. el edificio ESCOM;
    // walls = bardas). Se exponen para dibujarlas en el overlay de Debug Interiores.
    val exteriorCollisions: ovh.gabrielhuav.pow.domain.models.map.ExteriorCollisionsConfig? = null,
    // Prototipo de mapa cenital estilizado (solo build debug por ahora): huellas de OSM del campus.
    val showCampusFootprints: Boolean = false,
    val campusFootprints: List<ovh.gabrielhuav.pow.domain.models.map.CampusFootprint> = emptyList(),
    // Puertas de edificio con interior (`entry` del esquema); se cargan con las colisiones, no con la capa cenital.
    val campusEntryDoors: List<ovh.gabrielhuav.pow.domain.models.map.EntryDoor> = emptyList(),

    // CREADOR DE RUTAS: solo las "migas de pan" VISUALES (las dibuja NativeOsmMap). El estado de la
    // sesión de diseño (modo parking, id de carril, nodos capturados) vive en DesignerViewModel; el
    // viejo isParkingSlotMode/currentWayId del Logcat se eliminó (de-acoplamiento 2026-06-22).
    val routeDebugWaypoints: List<GeoPoint> = emptyList(),

    // ─── EDITOR DEL DEBUG INTERIORES ─────────────────────────────────────────
    // Permite EDITAR las líneas del overlay DIBUJANDO con el dedo en el mapa (estilo Paint):
    // arrastras para una línea (WALL/NAV_*) o un rectángulo (BLOCK) y se "commitea" a la lista
    // del color/tipo. Se dibujan en vivo (NativeOsmMap) y se exportan/importan a JSON
    // (formato exterior_collisions + navPaths).
    // ⚠️ ETAPA 3: estos 5 campos LOS POSEE `DesignerManager` (fachada combine del VM).
    // NO escribirlos con _uiState.update — usa las extensiones de WorldMapDebugEditor.kt.
    val debugEditTool: DebugEditTool = DebugEditTool.NONE,
    val debugEditWalls: List<ovh.gabrielhuav.pow.domain.models.map.CollisionWall> = emptyList(),     // bardas ROJAS editadas
    val debugEditBlocks: List<ovh.gabrielhuav.pow.domain.models.map.CollisionPolygon> = emptyList(), // zonas ROJAS editadas
    val debugEditNavPed: List<List<GeoPoint>> = emptyList(),                               // caminos VERDES (peatonal)
    val debugEditNavCar: List<List<GeoPoint>> = emptyList(),                               // caminos NARANJAS (autos)

    // ─── MODO HISTORIA: objetivo de campaña + widget de Objetivos ────────────
    // Objetivo activo (Misión 1 = ir a la ENCB). El widget de Objetivos lo muestra
    // (título + distancia) siempre que haya uno. `objectiveDone` se marca al llegar.
    val currentObjective: ovh.gabrielhuav.pow.domain.models.campaign.CampaignObjective? = null,
    val objectiveDone: Boolean = false,
    // MODO HISTORIA · Misión 1 (persecución final "chase"): al cumplir la escolta (llegar a la
    // ESCOM) se pone a true para que AppNavGraph reproduzca el cómic IntroPOW12..15 y luego
    // arranque la persecución. Se consume (vuelve a false) al navegar al cómic.
    // (Antes se llamaba pendingMission2Intro; se renombró al crear la Misión 2 real.)
    val pendingMission1ChaseIntro: Boolean = false,
    // 🆕 PUENTES NARRATIVOS M2→M3 (mismo patrón que pendingMission1ChaseIntro): AppNavGraph observa
    // estas banderas y reproduce el cómic correspondiente, luego las consume.
    //  - backpack: al pasar la M2 a la fase MOCHILA (tras hablar con Prankedy) → cómic "La mochila".
    //  - m3intro:  al completar la M2 (mochila recuperada) → cómic "Regreso a la ENCB" (arranca M3).
    val pendingMission2BackpackComic: Boolean = false,
    val pendingMission3IntroComic: Boolean = false,
    // 🆕 Cierre de la M3 (2026-07-12): al recuperar la evidencia → cómic "mission3_outro"
    // (IntroPOW23..24). Mismo patrón; espera a estar en el MAPA (la evidencia se recoge dentro).
    val pendingMission3OutroComic: Boolean = false,
    // 🆕 MODO DEV · "TP al objetivo" por CHECKPOINTS (2026-07-12): navegación pendiente que
    // ejecuta AppNavGraph (efecto junto a MissionLogHost, activo desde CUALQUIER pantalla).
    // Valores: ruta "interiores_zombies?startRoom=<sala>" o DEV_TP_TO_MAP ("world_map" = solo
    // volver al mapa). Se consume con consumeDevTpRoute(). Ver WorldMapMissionLog.kt.
    val devTpRoute: String? = null,
    // MISIÓN 2 · "El rumor" — SUBTÍTULOS de conversación (rumor de estudiantes, radio policial,
    // plática con Prankedy). Los fija WorldMapMission2.kt línea por línea; la View solo los
    // dibuja (overlay estilo subtítulo en WorldMapScreenOverlays). null = sin conversación.
    val storyConvoSpeaker: String? = null,
    val storyConvoText: String? = null,
    // ─── SELECTOR DE MISIONES (estilo Witcher; sustituye al viejo diálogo R7 "¿Continuar la
    // historia o mundo libre?"). SIEMPRE puedes hacer mundo libre: una misión solo corre si la
    // SIGUES desde el registro (Opciones → "Misiones"). `completedMissions` = ids del selector
    // (MissionCatalog.MISSION_*_ID) ya terminadas; se PERSISTE en el guardado JSON. ───
    // ⚠️ LOS POSEE CampaignManager (Etapa 3, manager 6/6 · Parte A) — NO escribirlos con
    // _uiState.update: la fachada combine los SOBREESCRIBE desde campaignManager.state. Escríbelos
    // vía el manager (setShowMissionLog/markCompleted/setCompletedMissions). NOTA: el resto del
    // estado de campaña (currentObjective/objectiveDone/storyConvo*/showMissionFailed/…) sigue en
    // el VM (Parte B — entrelazado con los ticks de misión; ver CHECKPOINT_SENIOR_refactor.md).
    val showMissionLog: Boolean = false,
    val completedMissions: List<String> = emptyList(),
    // MISIÓN 3: al alcanzar la entrada de la ENCB durante la infiltración, pide navegar al
    // interior (cadena ENCB en modo ASALTO). La View lo consume y navega (WorldMapScreenOverlays).
    val mission3EnterEncb: Boolean = false,

    // ─── ECONOMÍA: dinero del jugador ────────────────────────────────────────
    // Se gana con coleccionables y al completar misiones (WorldMapEconomy.kt). Se PERSISTE
    // en GameSaveData.playerMoney (Modo Historia). Chip 💵 en el HUD (WorldMapScreen).
    val playerMoney: Int = 0,

    // ─── CICLO DÍA/NOCHE (WorldMapDayNight.kt) ───────────────────────────────
    // Hora de juego (0-23; 1 min real = 1 h de juego) y alpha del velo nocturno (0 = día).
    // El velo se dibuja como capa Compose renderer-agnóstica en WorldMapScreen.
    val gameHour: Int = 12,
    val nightAlpha: Float = 0f,

    // Easter Eggs y Opciones extra
    val showRoadNetwork: Boolean = true,

    // ─── Jugabilidad: optimización de NPCs (gama baja) ───────────────────────
    // Si está activo, los NPCs lejanos se dibujan como emoji (más barato) y solo los
    // MUY cercanos usan el asset completo. Se configura en Ajustes → Jugabilidad.
    val npcEmojiLod: Boolean = false,

    // ─── Jugabilidad: optimizar para gama baja (emoji TOTAL) ─────────────────
    // Si está activo, TODOS los NPCs se dibujan como emoji (🧍🚗🧟👮) sin importar la
    // distancia: cero generación de sprites/bitmaps. Para equipos muy débiles.
    val npcFullEmoji: Boolean = false,

    // ─── ShineCTO Easter Egg ────────────────────────────────────────────────
    val showShineCTODiscovery: Boolean = false,
    val navigateToShineCTO: Boolean = false,

    // ⚠️ LOS POSEE TransitTeleportManager (Etapa 3, manager 5/6) — NO escribirlos con
    // _uiState.update: la fachada combine los SOBREESCRIBE desde transitTeleportManager.state
    // (un write directo aquí sería ignorado = bug sordo). Escríbelos vía el manager
    // (setTeleportMenu/setMetro(bus)Stations/setNearbyMetro(bus)/beginMetro(bus)Fade/
    // on/consumeMetro(bus)FadeComplete/beginEscomDoorFade/onEscomDoorFadeComplete/
    // consumeEscomDoorNavigation/clearTransitOnTeleport). Aplica a los 11 campos de este bloque
    // (puerta ESCOM + metro + metrobús) + showTeleportMenu (más arriba en el data class).
    // ─── ESCOM Door transition ───────────────────────────────────────────────
    val showEscomDoorFade: Boolean = false,
    val escomDoorFadeComplete: Boolean = false,
    val pendingDoorDestination: String? = null,

    // ─── Metro Stations ───────────────────────────────────────────────────────
    val metroStations: List<ovh.gabrielhuav.pow.domain.models.map.MetroStation> = emptyList(),
    val nearbyMetroStation: ovh.gabrielhuav.pow.domain.models.map.MetroStation? = null,
    val showMetroFade: Boolean = false,
    val metroFadeCompleteStation: ovh.gabrielhuav.pow.domain.models.map.MetroStation? = null,


    // ─── Metrobús Stations ────────────────────────────────────────────────────
    val metrobusStations: List<ovh.gabrielhuav.pow.domain.models.map.MetrobusStation> = emptyList(),
    val nearbyMetrobusStation: ovh.gabrielhuav.pow.domain.models.map.MetrobusStation? = null,
    val showMetrobusFade: Boolean = false,
    val metrobusFadeCompleteStation: ovh.gabrielhuav.pow.domain.models.map.MetrobusStation? = null,

    // ─── Pre-descarga de tiles de la zona actual (offline) ───────────────────
    // Solo aplica al proveedor nativo OSM (caché Room unificada). Permite seguir
    // jugando mientras descarga (no bloqueante) y avisa si quedó incompleta por
    // falta de red, para garantizar juego sin conexión tras visitar la zona.
    val zonePrefetchActive: Boolean = false,
    val zonePrefetchProgress: Float = 0f,   // 0f..1f
    val zoneOfflineReady: Boolean = false,
    val zoneOfflineWarning: Boolean = false,

    // ─── PRANKEDY (compañero / mercenario) ───────────────────────────────────
    // Campos de RENDER: leídos por NativeOsmMap para dibujar al NPC en el mapa.
    val prankedyEnabled: Boolean = false,            // toggle del menú Opciones (Activar Prankedy)
    val prankedyLocation: GeoPoint? = null,
    val prankedyAnimState: PrankedyAnimState = PrankedyAnimState.IDLE,
    val prankedyFacingRight: Boolean = true,
    val prankedyVisible: Boolean = false,          // false = en vehículo o phase DEAD
    val prankedyHealth: Float = 80f,
    val prankedyProjectileActive: Boolean = false,
    val prankedyProjectileStart: GeoPoint? = null,
    val prankedyProjectileTarget: GeoPoint? = null,
    val prankedyProjectileProgress: Float = 0f,   // 0f..1f, fracción de vuelo
    val prankedyPhase: PrankedyPhase = PrankedyPhase.NOT_HIRED,
    // Campos de UI: modales, diálogo flotante, hint de interacción.
    val prankedyNearby: Boolean = false,            // jugador en radio de interacción
    val showPrankedyHireDialog: Boolean = false,    // muestra el modal de contratar
    val prankedyIsHireable: Boolean = true,         // false = en penalización
    val prankedyHireableInSeconds: Int = 0,         // countdown de penalización
    val prankedyDialogue: String? = null,           // texto de la burbuja flotante
    // MODO HISTORIA: Prankedy está SUBIENDO al coche (corre hasta ti). Mientras es true, el coche
    // no avanza (no puedes irte sin él) y Prankedy sigue visible corriendo hacia tu posición.
    val prankedyBoarding: Boolean = false
)
