package ovh.gabrielhuav.pow.features.map_exterior.viewmodel

// ───────────────────────────────────────────────────────────────────────────────────
// PARCIAL del WorldMapViewModel: CAMPAÑA / MODO HISTORIA (punto de entrada del spawn).
// Extraído de WorldMapViewModel.kt para SEPARAR campaña de mundo abierto. La CAMPAÑA
// depende del mundo abierto (reusa el game loop, snap-to-road, NPCs, etc.); aquí vive su
// punto de entrada (setStorySpawn). El resto de la lógica de campaña ya está en
// WorldMapCampaignPolice.kt / WorldMapCampaignRouteNpcs.kt / WorldMapPrankedy.kt /
// WorldMapSaveGame.kt / WorldMapMission2.kt. El ESTADO (inCampaign, campaign*/
// mission1Chase*/mission2*, campaignSchoolId,
// campaignSlot…) sigue en el ViewModel. NO duplicar como miembro (gana el miembro).
// ───────────────────────────────────────────────────────────────────────────────────

import kotlinx.coroutines.flow.update
import ovh.gabrielhuav.pow.domain.models.campaign.MissionCatalog
import ovh.gabrielhuav.pow.domain.models.geo.GeoPoint

// Salida del cómic de la ENCB (terminado o saltado): entra al mapa en el punto de control de la M1 con un
// objetivo que arma la escolta, aunque el jugador hubiera dejado de seguir la misión dentro de la ENCB.
fun WorldMapViewModel.startMission1EscortCheckpoint() {
    setStorySpawn(MissionCatalog.MISSION1_SPAWN_LAT, MissionCatalog.MISSION1_SPAWN_LON)
    setCampaignObjective(MissionCatalog.first)
}

// MODO HISTORIA: fija la escuela de inicio elegida en el menú de campaña.
// A diferencia de [updateInitialLocation] (gateada por isLoadingLocation, ya
// consumida en MainActivity.onCreate), esto FUERZA el punto de aparición y
// re-arma las compuertas de carga para que el mapa y las calles se descarguen
// alrededor de la escuela elegida. Se llama ANTES de navegar al mapa, cuando el
// mundo aún no está cargado.
fun WorldMapViewModel.setStorySpawn(lat: Double, lon: Double) {
    val loc = GeoPoint(lat, lon)
    // FIX "se queda cargando": prepareMapForEntry() es idempotente (gateada por
    // mapPrepStarted, que es de la Activity y persiste entre navegaciones). Si el
    // jugador ya entró al mundo una vez (p. ej. MUNDO LIBRE), re-armar isMapReady=false
    // aquí NO volvía a descargar los tiles → la compuerta de carga no se soltaba nunca.
    // Solución: hacer que el spawn de campaña se comporte como un TELETRANSPORTE, que sí
    // re-descarga (gateMapDownloadAfterTeleport NO está gateado por mapPrepStarted).
    inCampaign = true            // sesión de campaña → habilita el auto-guardado al salir
    prankedyCompanionActivated = false  // re-arma el encendido del acompañante en la ENCB
    campaignPoliceActivated = false     // re-arma la policía de escolta de la Misión 1
    mission1ChaseActivated = false      // re-arma la persecución final de la Misión 1
    campaignEscortPolice.clear()
    mission1ChaseCrowd.clear()
    // MISIONES 2/3: pizarra limpia. Si se está CARGANDO una partida, restoreSaveData (que corre
    // DESPUÉS de este spawn) re-aplica las fases guardadas (mission2Phase/mission3Phase).
    clearMission2Story()
    mission2Phase = 0
    clearMission3Story()
    mission3Phase = 0
    // MISIONES SECUNDARIAS + EVENTOS DINÁMICOS: pizarra limpia (nada de esto se persiste
    // aparte del objetivo activo, que restoreSaveData re-aplica si se está CARGANDO).
    clearSideMissions()
    clearDynamicEvent()
    // REPLAY: pizarra limpia también del modo rejugar (COMENZAR/CARGAR cancelan un replay).
    // ⚠️ replayCampaignMission (M1) y retryCampaignMission lo restauran a propósito después.
    replayingMissionId = null
    npcWarmupCycles = 0          // re-arma el warm-up de NPCs del gate de carga
    lastNetworkFetchLocation = null  // fuerza el re-fetch de calles alrededor de la escuela
    lastFetchAttemptMs = 0L
    _uiState.update {
        it.copy(
            currentLocation = loc,
            isLoadingLocation = false,
            isMapReady = false,        // ← re-activa la compuerta de carga del mapa
            isRoadNetworkReady = false, // ← y la de la red de calles
            npcsWarmedUp = false,       // ← y el warm-up de NPCs (orden: tiles → calles → NPCs)
            isUserPanningMap = false,   // ← recentra el mapa y reactiva la neblina
            showMissionFailed = false   // ← limpia un posible "MISIÓN FALLIDA" anterior
        )
    }
    // Descarga el mapa de la escuela ANTES de soltar al jugador (en paralelo a la
    // recarga de calles). Esto SÍ pone isMapReady=true al terminar, sin depender de
    // prepareMapForEntry (idempotente). Así "COMENZAR" carga y spawnea en la escuela.
    gateMapDownloadAfterTeleport()
    checkPrankedySpawn(loc)
}
