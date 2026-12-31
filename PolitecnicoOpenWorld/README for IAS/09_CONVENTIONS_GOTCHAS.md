# 09 · Convenciones, Gotchas y Protocolo de docs / Conventions, Gotchas & Doc protocol

**ES:** Lee esto **antes de editar**. Romper una de estas reglas suele introducir regresiones (sobre
todo de rendimiento en gama baja) o desincronizar la documentación.
**EN:** Read this **before editing**. Breaking one of these usually causes regressions (especially
low-end performance) or doc drift.

---

## 0. Archivos GRANDES (>1000 líneas) — plan de separación

> ## ✅ ESTADO REAL (2026-09-23, re-medido) — esto MANDA
>
> Los dos monstruos del modo pelea se partieron por DOMINIO. `StreetFighterViewModel` pasó de
> **6220 a 2299** líneas y `StreetFighterScreen` de **4029 a 1902** (cifras de la Fase 5; los
> tamaños VIGENTES son los de la tabla).
>
> ⚠️ **Las cifras de abajo se re-midieron con `wc -l` el 2026-10-17 (rama `features`, tras restaurar lo revertido en #177).** Las anteriores eran de
> 2026-07-27 y **siete de las nueve filas habían quedado desfasadas** (hasta 136 líneas de
> diferencia), lo que hacía tomar decisiones de "¿hay que partir esto?" con datos falsos. Si
> tocas uno de estos archivos, vuelve a medir y actualiza aquí: es la regla de "MEDIR, no
> suponer".
>
> | Archivo | Líneas | Antes decía |
> |---|---:|---:|
> | `features/streetfighter/viewmodel/StreetFighterViewModel.kt` | 2435 (re-medido 2026-11-16, avance de proyectiles extraído) | 2466 |
> | `features/streetfighter/ui/StreetFighterScreen.kt` | 2011 (re-medido 2026-11-16, zona segura de controles) | 1999 |
> | `features/map_exterior/viewmodel/WorldMapViewModel.kt` | 1612 | 1603 |
> | `features/map_exterior/ui/WorldMapScreen.kt` | 1463 | 1463 |
> | `features/map_exterior/ui/NativeOsmMap.kt` | 1472 | 1458 |
> | `features/interiores/zombies/ui/ZombieGameScreen.kt` | 1350 | 1343 |
> | `AppNavGraph.kt` | 1174 (re-medido 2026-11-05, integración de Multimedia en Coleccionables) | 1182 |
> | `features/interiores/zombies/viewmodel/ZombieInteriorViewModel.kt` | 1165 | 1165 |
> | `features/streetfighter/ui/SfSceneRenderer.kt` | 1236 (re-medido 2026-11-16, cobertura del Canvas) | 1230 |
> | `domain/models/ai/NpcAiManager.kt` | 1048 | (no estaba en la tabla) |
>
> **🆕 (2026-09-23) `StreetFighterCpuAi.kt` se partió en cuatro.** Había llegado a **1094 líneas**
> sin estar en esta tabla — o sea, cruzó el umbral sin que nadie lo evaluara. Se cortó por dominio,
> moviendo líneas sin tocar ni una función, y ninguno de los cuatro llega ya a 1000:
>
> | Archivo | Líneas | Qué vive ahí |
> |---|---:|---|
> | `features/streetfighter/viewmodel/StreetFighterCpuAi.kt` | 200 | el orquestador `buildCpuInput` |
> | `features/streetfighter/viewmodel/StreetFighterCpuAiDecision.kt` | 593 | decisión por tick, espaciado, perfil por personaje |
> | `features/streetfighter/viewmodel/StreetFighterCpuAiCombos.kt` | 229 | acción→input del catálogo, validación, cola de rutas |
> | `features/streetfighter/viewmodel/StreetFighterCpuAiPolitica.kt` | 148 | reglas puras de dificultad y defensa contra la súper |
>
> Los cuatro están en el MISMO paquete, así que `buildCpuInput` sigue viendo a sus ayudantes sin
> un solo import nuevo y `StreetFighterViewModel.kt` no se tocó.
>
> **➡️ El mapa de qué hay en cada archivo está en `10_ARQUITECTURA_SEPARACION.md`**, con la receta
> de extracción y las 3 trampas que costaron tiempo (finales de línea LF/CRLF, KDoc partido por
> la mitad, y el `inline fun` que pierde el receptor).
>
> *(Lo de abajo es el historial de 2026-06: los tamaños de ARRIBA son los vigentes.)*
>
> **5 archivos pasan de 1000 líneas; NINGUNO pasa de 1500 (2026-06-22 — ver corrección arriba):**
>
> | Archivo | Líneas | ¿Separar? |
> |---|---:|---|
> | `WorldMapViewModel.kt` | **1426** | **Ya NO >1500** (era ~2114). 2026-06-22: de-dup de los 4 gemelos restantes + 4 parciales nuevos (`WorldMapInteractions/Health/EscomItems/Movement.kt`). Lo grande que queda (`startGameLoop` ~490) llama a la cadena de routing (NO TOCAR) → no se extrae. |
> | `NativeOsmMap.kt` | 1460 | No (renderer Canvas cohesivo). |
> | `WorldMapScreen.kt` | 1326 | No (raíz Compose ya partida en Overlays/Controls/Google/Web). |
> | `MainActivity.kt` | **252** | NavHost+orquestación → `AppNavGraph.kt` (944) el 2026-06-23 (D). Ya <1000. |
> | `ZombieGameScreen.kt` | 1035 | No. Subió por la i18n. |
>
> **✅ DE-DUP DE GEMELOS miembro-vs-extensión: COMPLETA (2026-06-21).** Los 8 pares quedaron resueltos
> (detalle en `§12 (registro de de-dup, consolidado aquí)`): **de-dup limpio** = `startHealthBarTimer`, `applyRoadNetwork`,
> `spawnOustedDriver`, `triggerWastedSequence`, `addRemoteEntity`, `maybeRefetchRoadNetwork`,
> `updateVisibleRoads`. **Fusionados** (se activó lógica buena que estaba muerta) = `handleMultiplayerMessage`
> (3 bugfixes: isRemote sync, daño en hilo Main, miedo al combate) y `startGameLoop` (audio del game loop:
> caminar/correr/coche/zombi). ~~**NO TOCAR** = `updateDestinationRoute`+`calculateRouteOnNetwork`~~
> **✅ RESUELTO (2026-07-04, Etapa 2 de CHECKPOINT_SENIOR_refactor.md):** la cadena de routing se
> de-duplicó CON red de tests: el algoritmo vive en **`domain/usecases/RoadRouter.kt`** (puro, fijado
> por `RoadRouterTest`); `updateDestinationRoute` es SOLO miembro y delega en `roadRouter.route`;
> `calculateRouteOnNetwork`/`nearbyRoadNodes`/`rebuildRoadNodeGrid` ya NO tienen gemelos (tombstones
> en VM y WorldMapRouting.kt). `WorldMapGameLoop.kt` quedó como **tombstone**
> (startGameLoop volvió a ser solo miembro, con el audio fusionado). Ya NO hay gemelos vivos.
>
> **✅ DE-DUP 2ª TANDA + EXTRACCIÓN DE PARCIALES (2026-06-22):** se de-duplicaron los **4 gemelos restantes**
> (miembro privado vivo + extensión muerta): `checkCollectibleProximity` (la extensión muerta NO tenía Metrobús ni la
> mano zombi → se sincronizó al MIEMBRO canónico antes de borrarlo), `trySpawningCollectible`, `isInsideEscom`,
> `startMovementAction` (estos 3 ya byte-idénticos). Gana la única extensión; sin gemelos vivos. Y se extrajeron
> **4 parciales NUEVOS sin gemelo** (solo tocan internal/public): `WorldMapInteractions.kt` (interacción: vehículo,
> puerta/metro, reclamar, teleport directo, toggle apocalipsis), `WorldMapHealth.kt` (takeDamage/heal/barra de vida),
> `WorldMapEscomItems.kt` (items ESCOM + coche dinámico), `WorldMapMovement.kt` (moveCharacter/moveCharacterByAngle/
> rescueIfStuckOffNetwork/isCollisionDetected; se pasaron a `internal` `exteriorCollisions` y `RESCUE_MAX_DIST_DEG`).
> Call-sites externos con import explícito (WorldMapScreen/Controls/Overlays). **VM 2114 → 1426.**
>
> **✅ i18n player-facing COMPLETA** (main_menu, settings, map_exterior, campaign, interiores incl. transit
> y diseñadores, MainActivity). `CampaignObjective.title/description` → `@StringRes` **HECHO 2026-06-23 (F)**. Ver §i18n.
>
> *(El historial cronológico de las pasadas de separación queda abajo como registro; los tamaños y el estado
> de de-dup de ARRIBA son los vigentes.)*

**🆕 Progreso (2026-06-20):** `WorldMapViewModel.kt` bajó de ~3050 a **~2600** líneas extrayendo 4
parciales nuevos cohesivos (sin gemelo miembro, solo tocan `internal`/`public`): `WorldMapCombat.kt`
(combate: `performPlayerAttack`/`runOverNpcs`/`provokeApocalypsePolice`/`applyNpcContactDamage`/
`startRelentlessAttacker`), `WorldMapCampaign.kt` (`setStorySpawn`), `WorldMapTeleport.kt`
(`teleportTo`/`teleportToMetroStation`/`loadMetroStations`/`teleportToMetrobusStation`/
`loadMetrobusStations`/`toggleTeleportMenu`) y `WorldMapShineCTO.kt` (`spawnShineCTOMarker`/ShineCTO/
fade de puerta ESCOM). Imports explícitos añadidos en `MainActivity.kt` (6) y `WorldMapScreen.kt` (3).
El combate no tenía call-sites externos (solo el game loop miembro lo llama → resuelve a la extensión).

**🆕 Progreso (2026-06-20, 2ª pasada Compose):** `WorldMapScreen.kt` bajó de ~2470 a **~2354** líneas
extrayendo los overlays/diálogos superpuestos (pantalla WASTED, vídeo zombi, prompts, diálogo Prankedy,
popup de coleccionable, fades de puerta ESCOM/metro/metrobús) al composable `WorldMapOverlays` en
`ui/WorldMapScreenOverlays.kt` (mismo paquete `ui`, ~174 líneas). `WorldMapScreen` solo lo invoca:
`WorldMapOverlays(uiState, viewModel, onNavigateToInterior)`. Sin gotcha miembro/extensión (son
composables top-level); las extensiones del VM usadas se importan en el archivo nuevo
(`onHirePrankedy`/`dismissPrankedyDialog`/`onEscomDoorFadeComplete`). MVVM intacto.

**🆕 Progreso (2026-06-20, 3ª pasada):** dos extracciones más:
- `WorldMapScreen.kt` bajó de ~2354 a **~2255** líneas extrayendo el bloque de controles (vals de
  layout escala/padding según orientación + botón "Salir del apocalipsis" + fila inferior de D-pad/
  joystick/acciones, incl. la pulsación larga de Y → `yButtonHoldJob`) al composable
  `BoxScope.WorldMapControls` en `ui/WorldMapScreenControls.kt`. Se invoca dentro del `Box` principal:
  `WorldMapControls(uiState, viewModel, optionsExpanded)`. `yButtonHoldJob` se movió al nuevo archivo.
  Sin gotcha miembro/extensión (composable top-level); importa la extensión `toggleTeleportMenu`.
- `ZombieGameViewModel.kt` bajó de ~1370 a **~1120** líneas extrayendo TODO el Modo Diseñador (matriz
  de colisión + waypoints: ~16 funciones) a `viewmodel/ZombieGameDesigner.kt` como **extensiones** del
  VM (solo tocan `internal`/`public`: `_state`, `currentRoom()`, `applicationContext`, `viewModelScope`;
  las consts de rejilla del companion se referencian cualificadas `ZombieGameViewModel.MIN_GRID`…).
  Se ELIMINARON los miembros (no queda gemelo). `ui/ZombieGameScreen.kt` importa las 15 extensiones
  usadas — incl. referencias acotadas `viewModel::paintCellAtWorld` (Kotlin permite `::` a extensiones).

**🆕 Progreso (2026-06-20, 4ª pasada):**
- `NativeOsmMap.kt` ~1615→**1457**: `renderPrankedyOnMap`→`ui/NativeOsmMapPrankedy.kt` y la clase
  `FogOverlay`→`ui/NativeOsmMapFog.kt` (ambas `internal`, mismo paquete `ui`).
- `NpcAiManager.kt` ~1619→**1419**: cluster de movimiento/geometría (`moveZombieNpc`, `movePoliceHunter`,
  `moveAggroNpc`, `carFollowScale`, `pointToLineDist`, `calculateDistance`) →
  `domain/models/ai/NpcAiManagerMovement.kt` como **extensiones** `internal fun NpcAiManager.X`. Para que
  las extensiones vieran el estado, se pasaron a `internal` 5 miembros (`serverNpcs`, `personSpeed`,
  `aggroPlayerLat/Lon`, `moveNpc`); los miembros del companion se cualifican
  (`NpcAiManager.speedMulForRole`/`CAR_FOLLOW_DISTANCE`/`AGGRO_STOP_DIST`/`AGGRO_SPEED_MULT`). Eran
  todos `private` → sin call-sites externos; los internos resuelven a la extensión del mismo paquete.
- 🆕 `domain/models/InteriorEntryCatalog.kt` (registro puerta→ruta) + `handleInteraction` ahora
  data-driven (añadir edificio enterable = 1 entrada). 🆕 Reorg de **campaña** a `features/campaign/`
  (StoryMode) + `domain/models/campaign/` (CampaignObjective, MissionCatalog **fachada**, SchoolCatalog,
  StoryComicCatalog) + `domain/models/campaign/mission1/Mission1.kt`. 🆕 Reorg de **assets** (ver
  `PROPUESTA_reorg_assets.md`): AUDIO/SPRITES/TRANSIT/CONFIG/INTERIORS/VIDEO + iconos a `SPRITES/ICONS`.

**🆕 Progreso (2026-06-20, 5ª pasada):** `WorldMapViewModel.kt` ~2584→**~2503** extrayendo dos parciales
nuevos (extensiones, sin gemelo): `WorldMapCameraUi.kt` (zoom automático/manual, pinch `onMapZoomChanged`,
`centerOnPlayer`/`zoomToPlayer`, pan, y toggles de widgets; campos `lastAutoZoomTarget`/`targetZoomLevel`
pasados a `internal`; `autoZoomMode` ya no existe) y `WorldMapSettings.kt` (densidad/LOD de NPCs + skin). Call-sites externos importan
las extensiones (MainActivity, WorldMapScreen, NativeOsmMap, MapJsBridge). **Tope práctico de extracción
fácil alcanzado:** lo que queda grande en el VM (startGameLoop ~440, handleMultiplayerMessage,
addRemoteEntity, updateVisibleRoads, updateDestinationRoute, triggerWastedSequence) son **pares con
gemelo en parciales** (miembro canónico) y/o llaman a muchos `private` → su separación = de-duplicar los
gemelos, que requiere COMPILADOR (ver lista de pares pendientes en §12). No tocar sin Android Studio.

**🆕 Progreso (2026-06-20, 6ª pasada):** `NpcAiManager.kt` ~1419→**~882** extrayendo los dos movers
de calles GRANDES (`moveNpc` ~382 + `moveLocalNpc` ~159) a `domain/models/ai/NpcAiManagerTraffic.kt`
como **extensiones** `internal fun NpcAiManager.X`. Para que las extensiones vieran el estado se
pasaron a `internal` ~15 miembros antes `private` (`cachedNavLandmarks`, `nodeToWays`,
`exteriorCollisions`, `parkedTimers`/`parkingCooldowns`/`carExitCooldowns`/`landmarkEntranceCooldowns`,
`carSpeed`, `PARKING_WAKE_MIN_MS`/`PARKING_WAKE_MAX_MS`, los 5 `TRAFFIC_AVOID_*`,
`isNativeWayOverlappingCustom`); los consts del companion se cualifican (`NpcAiManager.LANE_OFFSET`,
`NpcAiManager.FEAR_SPEED_MULT`). Se ELIMINARON los miembros (no queda gemelo: gana el miembro). Los
call-sites son del mismo paquete `ai` (`updateNpcs` miembro + `moveZombieNpc`/`movePoliceHunter`
extensiones en `NpcAiManagerMovement.kt`) → resuelven a la extensión sin imports nuevos. El archivo
nuevo quedó en LF (normalizar fin de línea en Android Studio o dejar LF, compila igual).

**🆕 Progreso (2026-06-21, 7ª pasada Compose):** `WorldMapScreen.kt` ~2255→**~1817** extrayendo la
rama **Google Maps nativo** del `when (mapProvider)` (CAPA 1: MAPA) al composable top-level
`GoogleMapLayer` en `ui/WorldMapScreenGoogle.kt` (~458 líneas movidas). Captura solo 7 símbolos →
parámetros: `uiState`, `viewModel`, `context`, `roadNetwork`, `allCollectibles`, `landmarkBitmapCache`,
`googleMapsIconCache` (las cachés LRU se pasan, no se recrean). Sin gotcha miembro/extensión (composable
top-level); las extensiones del VM usadas se importan (`onMapZoomChanged`/`selectLandmark`/
`moveSelectedLandmark`); helpers/consts del mismo paquete (`npcVisionRadiusMeters`/`npcWithinRadius`/
`emojiToDrawable`/`drawHealthBarOnDrawable`/`ExactSizeDrawable`/`NPC_FOG_VISION_METERS`) se ven sin import.
Archivo nuevo en LF.

**🆕 Progreso (2026-06-21, 8ª pasada Compose):** `WorldMapScreen.kt` ~1817→**~1325** extrayendo la
rama **WEB** (`else ->`, Leaflet en `AndroidView`/`WebView`, ~520 líneas) al composable top-level
`WebMapLayer` en `ui/WorldMapScreenWeb.kt`. Captura 23 símbolos → parámetros (más que Google): además
de `uiState`/`viewModel`/`context`/`roadNetwork`/`allCollectibles`, pasa `cachingClient`
(`CachingWebViewClient`), `webViewRef`, `gson`, `coroutineScope`, las cachés base64/tamaños
(`base64Cache`/`widthCache`/`heightCache`/`registeredWebImages`) y los **holders de guarda por-frame**
(`lastWebNpcHolder`/`lastWebLandmarkHolder`/`webLmTick`/`lastWebMetroHolder`/`webMetroTick`/`lastWebIpOn`/
`lastWebIpLm`/`lastWebIpColl`/`lastWebPoliceHolder`/`lastWebZombieHolder`) — son `Array`/`IntArray`/
`BooleanArray` mutables, así que el estado de guarda SIGUE vivo entre frames (no se rompe el anti-reenvío).
`buildHtml`/`MapJsBridge`/`CachingWebViewClient`/`NpcWebPayload`/`LandmarkWebPayload` son del mismo paquete
(sin import); OJO: el archivo nuevo SÍ necesita `import kotlinx.coroutines.launch` (las coroutines de
generación de base64). Archivo nuevo en LF. **WorldMapScreen ya <1500 ✅.** Las 3 ramas del `when` ahora
delegan: `NativeOsmMap` / `GoogleMapLayer` / `WebMapLayer`.

**🆕 Progreso (2026-06-21, reorg domain/models — package-move con Android Studio):** los **15 archivos
planos** que colgaban directo de `domain/models/` se movieron al subpaquete **`domain.models.map`**
(carpeta `domain/models/map/`): `ActiveCollectible`, `CharacterVisualConfig`, `EscomBuildings`
(incl. `InteriorBuilding`/`EscomBoundingBox`), `ExteriorCollisionsConfig` (incl. `CollisionWall`/
`CollisionPolygon`), `InteriorEntryCatalog`, `Landmark`, `Landmarkassetcatalog`, `MapNode`, `MapWay`,
`MetroStation`, `MetrobusStation`, `Npc` (incl. `CarModel`/`NpcType`/`NpcTrait`/`ZombieRole`/`NpcNavState`),
`ShineCTOLocation`, `TeleportCatalog`. Los subpaquetes `ai/ campaign/ zombie/` se quedan igual. Se hizo
con **Refactor → Move** de Android Studio (actualiza las ~308 referencias atómicamente; NO es viable a
mano sin compilador, ver §0 abajo). **⚠️ GOTCHA NUEVO:** el Move de AS **SE SALTA los archivos que están
ABIERTOS/sin guardar** en el editor → `WorldMapState.kt` quedó con sus imports/FQN viejos
(`domain.models.MetroStation`…) y rompió `MainActivity` (`station.name` sin resolver). Fix: actualizar a
mano sus refs a `.map` **respetando** las de `ai.`/`campaign.` (que NO se movieron). Al hacer un
package-move en AS: **cierra/guarda todos los archivos antes**, y tras compilar arregla cualquier
`Unresolved reference` restante (mismo patrón: añadir `.map`).

**⚠️⚠️ GOTCHA CRÍTICO — NO arregles los stragglers de un package-move con un Find&Replace "a secas":**
intentar `domain.models.` → `domain.models.map.` en todo el proyecto es un DESASTRE: (1) **dobla** los que
ya estaban bien (`domain.models.map.X` → `domain.models.map.map.X`), (2) **prefija los subpaquetes**
(`domain.models.ai/campaign/zombie` → `…map.ai`…) y hasta los `package`. Y si encima el Replace corre en
**case-INSENSITIVE** (default peligroso), un correctivo como `domain\.models\.map\.map` → `domain.models.map`
**se come el `.Map`/`.Zombie` de los tipos** y los muta: `MapWay`→`mapWay`, `MapNode`→`mapNode`,
`ZombieRole`→`zombieRole` (pasó de verdad; horas perdidas). **Reglas para package-moves:** (a) hazlos con
**Refactor → Move** de AS (no a mano); (b) si AS deja stragglers, arréglalos **uno por uno a mano** o con un
Find&Replace de **TEXTO PLANO** sobre el string EXACTO roto (p. ej. `domain.models.mapWay` →
`domain.models.map.MapWay`), nunca con un prefijo genérico; (c) si usas regex, **CASE-SENSITIVE + grupo de
captura**: `domain\.models\.([A-Z]\w*)` → `domain.models.map.$1` (ese solo toca tipos en Mayúscula y nunca
los subpaquetes en minúscula). Verifica al final con búsquedas que den 0: `domain.models.map.map`,
`domain.models.mapWay`, `domain.models.mapNode`, `domain.models.zombieRole`.

**ES:** Archivos AÚN candidatos a dividir (al 2026-06-21): `WorldMapViewModel.kt` (~2503, único >1500;
muy separado, resto = de-dup de gemelos CON COMPILADOR), `WorldMapScreen.kt` (~1325, **<1500 ✅**; opcional:
builder del menú Opciones),
`NativeOsmMap.kt` (~1457, parcialmente separado), `NpcAiManager.kt` (~882, **<1000 ✅**; si se quiere
seguir, queda el cluster de spawn `spawnNpcOnRoad`/`spawnParkedCar`/`spawnCampusPedestrian`/
`getAvailableParkingSlots` y `updateNpcs` ~370), `ZombieGameViewModel.kt`
(~1120, ya parcialmente separado). Plan SEGURO: extraer SOLO bloques cohesivos cuyas funciones toquen
exclusivamente miembros `internal`/`public` (o pasar a `internal` los `private` que necesiten, como en
NpcAiManager), a nuevos `WorldMap*.kt`/`ZombieGame*.kt`/`NpcAiManager*.kt`, verificando que NO existan
gemelos miembro (gana el miembro) y conservando CRLF. Para `WorldMapScreen`/`NativeOsmMap` (Compose),
extraer composables/clases por sección. Pasos pequeños y verificables, uno por archivo.

## 1. Convenciones MVVM / MVVM conventions

- Estado **siempre** como copia inmutable: `_state.update { it.copy(...) }`. Nunca mutar estado Compose
  directamente. / Always immutable copies; never mutate Compose state directly.
- Views: solo `collectAsState()` + emitir intenciones. **Nunca** tocan repos/DAOs. / Views never touch repos/DAOs.
- **DI = Hilt (desde la Etapa 4 de calidad senior, 2026-07-04):** las 9 VMs son `@HiltViewModel`
  (Interior/Transit/Zombie con `@AssistedInject`); deps en `di/AppModule.kt`. Ya NO existen los
  `Factory` manuales (tombstones). Scoping intacto: VMs top-level = Activity-scoped (`by viewModels()`;
  el WorldMapVM se PASA a AppNavGraph — obtenerlo con `hiltViewModel()` en una ruta lo re-crearía y
  volvería la regresión de recarga del mapa); interior/zombi/metro/shinecto = NavBackStackEntry-scoped
  vía `hiltViewModel()`. Ver 01 y _ARCHIVO/PLAN_DI_hilt.md (histórico). / DI is Hilt now; scoping per file 01.
- **Comentarios y strings en español** (incluidos los dos `server.js`). Mantener ese estilo salvo que se
  pida lo contrario. / Comments/strings in Spanish; keep that style.
- **🆕 POLÍTICA DE COMENTARIOS (2026-07-04) — hay 3 clases; trata cada una distinto:**
  1. **CARGA ESTRUCTURAL — NUNCA borrar sin OK del dueño:** los `⚠️ LO POSEE XManager` de
     WorldMapState, los tombstones de código eliminado ("NO recrear el miembro/extensión"), los
     gotchas que codifican regresiones REALES ("no quitar el umbral", "gana el miembro") y los
     contratos de funciones. Son la memoria del proyecto: sin ellos, una IA re-introduce los bugs.
  2. **CONTEXTO ÚTIL — conservar pero PODAR:** cabeceras de archivo y notas de diseño. Regla:
     máx ~4 líneas; el DETALLE vive en los docs 00-09 (deja un puntero "ver 04/09/CHECKPOINT_X"),
     no en el código. Si un tombstone/nota pasa de 4 líneas, redúcelo a 1-2 + puntero.
  3. **RUIDO — borrar al verlo:** narración de lo obvio (`// suma 1 al contador`), código comentado
     sin tombstone explicativo, e historia de refactors ya consolidada en CHECKPOINT_*/docs.
  Al PODAR: nunca elimines el "por qué" ni el "no hagas X"; solo el "qué" redundante. Un archivo por
  pasada, verificado con Read, y compila igual (los comentarios no cambian bytecode, pero un edit
  descuidado sí puede comerse una llave).
- **🆕 CAMPOS POSEÍDOS POR MANAGERS (fachada `combine`, Etapa 3 de calidad senior):** varios campos de
  `WorldMapState` ya NO se escriben en `_uiState`: los POSEE un manager (`DesignerManager`, `CollectiblesManager`,
  `WantedManager`, `TransitTeleportManager`, `CampaignManager`) con su propio `MutableStateFlow<XSubState>`, y
  el VM compone `uiState = combine(_uiState, …managers…) { … base.copy(campos del manager) }` (el combine está
  ANIDADO porque ya pasa de 5 flows: el 5º arg combina `(transit, campaign)` en un `Pair` y el lambda lo
  desestructura). **Regla:** un campo anotado con `⚠️ LO POSEE XManager` NO se escribe con
  `_uiState.update { it.copy(campo…) }` (la fachada lo SOBREESCRIBE desde el manager → el write sería IGNORADO
  = bug sordo); escríbelo por el método del manager (p. ej. `wantedManager.setWantedLevel(…)`,
  `transitTeleportManager.beginMetroFade()`, `campaignManager.markCompleted(…)`). Y **NO lo leas de
  `_uiState.value.campo`** (ahí queda el default, nunca actualizado): léelo de `xManager.state.value.campo` o de
  `uiState.value.campo` (el combinado). Gotcha real: `buildSaveData` leía `_uiState.value.wantedLevel`/
  `.completedMissions` → con la fachada habría guardado 0/vacío; se redirigió al manager. La LÓGICA muy enredada
  (game loop/red/policía/IO) se queda como extensión del VM y solo DELEGA los writes (Combat usa `mutableStateOf`
  delegado en vez de `combine`). El **estado de FASE de campaña** (objetivo/subtítulos/ruta/misión fallida) es un
  CORTE LIMPIO documentado: se queda en el VM (~26 writers en los ticks de misión; moverlo no bajaría el
  acoplamiento real). Detalle y receta en `CHECKPOINT_SENIOR_refactor.md`.

## 2. Controles "staged" / Staged controls

Cambios de control (tipo/escala/swap) viven en campos `temp*` y **solo** se aplican en
`saveControlsSettings()`; `discardControlsChanges()` al salir. **No** cablear ediciones directo al estado
comprometido. / Control edits stay in `temp*`, commit only on SAVE.

## 3. Snap-to-road y cachés / Snap-to-road & caches

- El jugador **no puede salir de las calles**: todo movimiento se valida contra el grid espacial (`Seg`
  + `HashMap<celda, segmentos>`), O(cercanos). / Player can't leave roads.
- **Caché de calles:** celdas ~2 km, TTL 7 días, LRU 20, inserción **atómica** (`@Transaction`), cooldown
  re-fetch 5 min.
- **Caché de tiles:** por proveedor, ~8k máx, key = URL normalizada SHA-256, **escritura atómica**
  (count→evict→insert en un `@Transaction`). El **OSM nativo comparte esta misma caché** vía
  `RoomTileModuleProvider` (UA de navegador). / Tile writes atomic; native OSM shares the same cache.
- **Over-zoom nativo z20–22:** `MapTileApproximater` + `setMaxZoomLevel(22)` escala z19 (OSM solo da
  tiles reales hasta z19). Las pantallas de carga prefetch z19 + z17 a Room.

## 4. Fog de guerra anclado al jugador / Player-anchored fog (por renderer)

- **OSM nativo:** `FogOverlay` proyectado al jugador cada frame; rect = pantalla siempre (la cámara es
  norte-arriba y el mapa ya no rota, así que no hace falta sobredimensionar). No rellenar ~10× el área cada frame.
- **Web:** div `#fog` dentro de `#map-wrapper` (que ya no rota); `drawFog` **cachea el gradiente** y no
  re-rasteriza si no cambia.
- **Compose `Canvas` fog:** **solo** para Google nativo.

## 5. Tamaño en metros reales unificado / Unified real-meter sizing

Peatones ≈ 1.3 m, vehículos ≈ 4.0 m (un poco más grandes que real, por visibilidad). Tres fuentes a
mantener en sync al re-tunear: `NativeOsmMap` (nativo), `WorldMapLeafletHtml.updateNpcs` (web,
px-por-metro), `PlayerCharacter` (jugador a pie/conduciendo). El sprite nativo usa `uiState.zoomLevel`
(NO `view.zoomLevelDouble`) para coincidir con el jugador. / Three sizing sources to keep in sync.

> **🆕 Jugador en INTERIORES también normaliza por skin (2026-06-22):** `PlayerView`
> (`interiores/core/ui/InteriorPlayerViews.kt`) dibujaba con `fillMaxSize()`, así que cada skin se veía de
> distinto tamaño según cuánto llenara su lienzo (`escomgirl` 0.94 salía MUCHO más grande que
> `lazaro`/`robot` ~0.61). Ahora reescala con `(INTERIOR_PLAYER_BODY_REF_FRACTION=0.62 / skin.walkBodyFraction)`
> sobre `requiredSize` → el CUERPO mide igual para todas (referencia = hombre/robot). Si cambias
> `PlayerSkin.walkBodyFraction`, esto se ajusta solo. La usan los 3 sitios de jugador local en interiores
> (salas zombi, ESCOM simple, ShineCTO); `RemotePlayerView` ya fija `LAZARO`.

> **🆕 EXTERIOR — estándar ÚNICO de tamaño del jugador (2026-06-24):** `PlayerCharacter.kt` (mapa
> exterior, a pie) antes medía la fracción opaca de CADA frame **en runtime** (async) con fallback `0.6`
> y un **desfase de un frame** → Lázaro/Robot (que varían MUCHO entre idle/caminar/correr: idle≈0.58/0.71,
> walk≈0.62, run≈0.47/0.68) se **encogían al correr/caminar**; escomgirl/escomboy (varían poco, ≈0.94 y
> ≈0.41) casi no se notaban. AHORA es **determinista**: `PlayerSkin` lleva fracciones opacas PRECALCULADAS
> por acción (`idle/walk/run/specialBodyFraction`) y `PlayerCharacter` calcula
> `boxHeight = PlayerSkin.PLAYER_BODY_STANDARD_DP / bodyFraction(action)` → el **CUERPO mide lo mismo en
> pantalla para TODAS las skins y TODAS las animaciones** (referencia hombre/robot = `23.5dp`, coincide con
> el interior). Se eliminó la medición runtime (`opaqueVerticalFraction`/`fracCache`) y `renderScale` ya no
> interviene en el cuerpo exterior. Sube/baja **un solo valor** (`PLAYER_BODY_STANDARD_DP`) para reescalar a
> todas por igual.
>
> ⚠️ **ASSETS DEL JUGADOR INCONSISTENTES — PENDIENTE de corregir:** los sprites NO comparten lienzo ni
> resolución (Lázaro idle 338×422, walk 329×412, **run 256×256**; Robot 256² todo; escomgirl 362×640 /
> 392×664 / **run 542×681**; escomboy 256²). Por eso hay que medir la fracción por animación a mano (las
> constantes `*BodyFraction` de `PlayerSkin`). **Lo correcto a futuro:** re-exportar TODOS los frames de
> TODAS las skins con un **lienzo común** y el personaje ocupando la **misma fracción**; entonces las
> `*BodyFraction` se vuelven todas iguales y el sistema se simplifica. (Si tocas el arte, vuelve a medir.)

- **🆕 Cámara fija norte-arriba (2026-11-10):** el mapa no gira ni se adelanta; no reintroducir `mapOrientation`/`bearing`/`setMapRotation` ni desplazamientos de cámara por velocidad (mareaban). El coche rota con `vehicleSpriteHeading`. ⚠️ `PlayerCharacter` reaplica su `modifier` a la caja exterior Y a la imagen del coche: un `offset` pasado por `modifier` se aplica DOS veces.

## 6. Rendimiento gama baja (≤2 GB / Android 7–9) — NO regresar / low-end perf — do NOT regress

- **`nativeDrawableCache`** (en `WorldMapScreen`, usado por `NativeOsmMap`) es **LRU por orden de acceso**
  (`LinkedHashMap` + `removeEldestEntry`, cap ~384). Nunca volver a `mutableMapOf`: sus claves embeben
  health/zoom/frame → crece hasta **OOM**.
- Sprite managers (`Character`, `Vehicle`, `Police`, `Zombie`) exponen `clearCaches()`, liberados por
  **`MainActivity.onTrimMemory`** bajo presión de memoria. Ahí mismo se avisa al jugador con un Toast si quedan
  menos de 300 MB y han pasado ≥30 s desde el último aviso (`shouldWarnLowMemory`, `domain/platform/LowMemoryWarning.kt`;
  cadena `low_memory_warning`). No hace nada con RAM suficiente.
- `buildDoorEffectBitmap` reusa **un** `Bitmap`/`Canvas`/`Paint` por fuente (no asigna por frame). Iconos
  de bala/🔫/📞 de policía **cacheados por tamaño** en `nativeDrawableCache`.
- `NpcAiManager.setLandmarks` precomputa `cachedNavLandmarks` (no `.filter { navGraph!=null }` por NPC/tick).
  El spawner usa **bbox pre-filter** O(1) (`cachedWayBoxes`) antes del check por nodo.
- **Lambda `update` de osmdroid corre ~30 Hz → mantenerla barata:** landmarks estáticos solo
  re-`setPosition`/`setImage` cuando cambia su firma (`landmarkSigCache`); puertas `DOORS/` sí cada frame;
  ~160 marcadores de metro culleados por viewport (`Marker.isEnabled`).
- **🆕 Micro-opts GC (2026-06-20, 7ª pasada, SIN cambio de comportamiento):**
  - `FogOverlay.draw` (~30 Hz): el `IntArray`/`FloatArray` del `RadialGradient` se **reutilizan** como
    campos (`fogColors`/`fogStops`); `RadialGradient` COPIA su contenido al construirse, así que mutar
    `fogStops[1]` cada frame es seguro. Antes asignaba 2 arrays nuevos por frame. **El propio
    `RadialGradient` sí se recrea cada frame** (el centro = píxel del jugador cambia); no se puede cachear
    sin reintroducir overdraw. No volver a `intArrayOf(...)`/`floatArrayOf(...)` inline en `draw`.
  - `NativeOsmMap.update`: la densidad se lee UNA vez por frame en `screenDensity` (línea ~259). Cuatro
    sitios re-llamaban `context.resources.displayMetrics.density` (waypoints policía/zombi/objetivo +
    marcador metrobús, este último con un `val screenDensity` que **sombreaba** el de arriba) → ahora todos
    usan el `screenDensity` cacheado. Usar SIEMPRE `screenDensity`, no re-leer `displayMetrics` dentro del loop.
  - **🆕 (8ª pasada, 2026-06-21) `NpcAiManager` tick:** `cachedWayBoxes.get().map { it.way }` se
    materializaba la lista COMPLETA de vías en cada chequeo de spawn (zombi/horda/policía) por tick. Ahora
    se precomputa UNA vez al fijar la red (`cachedWaysFiltered` en `updateRoadNetwork`, derivado de los
    mismos `boxes`) y los 3 sitios solo leen `cachedWaysFiltered.get()`. Mismo contenido (vías con nodos
    no vacíos), cero comportamiento.
  - **Ya bien optimizado (NO tocar a ciegas):** el render OSM nativo NO asigna `Paint`/`Path`/`Rect` por
    frame (usa Markers/Overlays cacheados + `nativeDrawableCache` LRU); `PlayerCharacter` usa `remember` +
    cachés de bitmaps y `Color(0x…)` es value-class (sin allocation). El grueso del perf de gama baja ya
    estaba afinado (caps de NPC por `popFactor`, LOD de emojis, fog por renderer, guards de reenvío web).
  - **Descartado (NO seguro sin compilador / cambiaría comportamiento):** convertir el JS de
    `WorldMapLeafletHtml` a *template literals* (`` `${x}` ``) — ese JS vive dentro de Kotlin `"""..."""` y
    `${...}` lo captura la interpolación de Kotlin → rompe. Cachear por referencia los
    `npcs.filter{...}.map{it.id}.toSet()` por-frame de NPCs que hablan/gritan/llaman: su predicado depende
    del tiempo (`nowB`), cambia cada frame, así que cachear por referencia de `uiState.npcs` DEJARÍA
    marcadores obsoletos (regresión). Guardar `updateTalkBubbles([])`/`updateRoads('[]')` cuando van vacíos:
    el array vacío es justo lo que LIMPIA los marcadores; saltarlo deja burbujas/calles fantasma. Mover
    `configureOsmdroid` (I/O de `mkdirs`/SharedPrefs en main thread) a background: cambia el orden de
    arranque (osmdroid debe configurarse antes del 1er render) → requiere app para verificar.
  - **🆕 AUDITORÍA PERF de la ETAPA 3/4 (managers + fachada combine + Hilt), 2026-07-04 — SIN regresión:**
    la descomposición del VM en 6 managers detrás de `uiState = combine(_uiState, …5 sub-estados…)` añade
    **exactamente UNA allocation por emisión**: el `base.copy(...)` de la fachada crea un `WorldMapState`
    nuevo cada vez que emite `_uiState` (~30 Hz por el game loop). Es una copia **SUPERFICIAL** (data class:
    copia referencias, no contenido) → coste bajo, **aceptado** por diseño (es el precio de migrar sin tocar
    las Views). Lo demás NO añade coste por-frame: los managers escriben su `StateFlow` **solo cuando el
    sub-estado cambia** (StateFlow deduplica por `equals`), no cada tick; el `combine` interno `(transit,
    campaign)→Pair` solo crea el Pair cuando transit/campaign cambian (raro, no por-frame); `mergeAndPrunePoliceShots`
    retorna temprano si no hay disparos (sin alloc en reposo, con `emptyList()` singleton). Las cachés LRU
    (`nativeDrawableCache`), los sprite managers y los guards de reenvío web NO se tocaron. **Regla:** al
    añadir campos a un manager, mantenerlos en el `base.copy` (no crear estructuras nuevas por-frame); si
    algún día el copy de `WorldMapState` pesa, dividir `uiState` en varios StateFlow por grupo (la UI ya
    observa por campo) en vez de un solo objeto — pero HOY no hace falta.

- **Vista isométrica (2026-11-22):** el renderer `IsoWorldView` no puede crear `GraphicsLayer` sueltas: se registran en `IsoLayerPool` o la memoria de GPU crece al cambiar de tamaño/huellas. La entrada del joystick se convierte **una vez** con `isoInputToWorldAngle`; no volver a rotar en snap-to-road ni en colisiones. Detalle y medidas en `MUNDO/04_MAP_EXTERIOR.md`.

## 7. Mapa web `#map-wrapper` / web map wrapper

**Fijo:** `100vw×100vh` SIEMPRE (≈45 tiles). La cámara es **norte-arriba** (estilo GTA Chinatown Wars):
el mapa no gira, solo gira el sprite del coche (`vehicleSpriteHeading`). Por eso ya no existen
`setMapOversize`, `setMapRotation` ni `applyVehicleViewport`; sobredimensionar el wrapper solo hacía falta al
rotar el mapa (con la diagonal en PÍXELES para evitar **esquinas negras** en WebViews viejas). **No** volver a
agrandarlo: a `300vw×300vh` renderizaba ~9× los tiles (el costo dominante de FPS al moverse).
Follow-camera con `map.panBy` (no `setView`).

## 8. Render web NPC types / web renderer NPC types

`updateNpcs` (en `WorldMapLeafletHtml`) solo dibuja imágenes para `type` `"CAR"`/`"MODULAR"`; el resto cae
a SVG. Por eso **`POLICE_CAR` debe ir como base64 car-image (`type="CAR"`)** vía `PoliceSpriteManager`, y
`POLICE_COP` como **👮 base64 (`type="MODULAR"`)**. Patrullas fuera de la fog se dibujan con
`updatePolice(playerLat, playerLng, data)` (🚓 + línea), empujado solo si `wantedLevel>0` (y una vez más
para limpiar). El submenú "Ir a…" se **eliminó**: ESCOM es la 1ª `TeleportCatalog.zones` y el teleport
GPS es el 1er item del diálogo *Puntos de Teletransporte*. El submenú **"Zoom (acercar/alejar)" del menú
Mapa también se eliminó**: el zoom es solo por pinch (los `zoomIn/zoomOut` del VM siguen existiendo pero
sin UI). El **Modo Diseñador en web** tiene paridad con los nativos: lápices ✏️ por landmark
(`refreshDesignerControls` en el HTML; `notifyLandmarkSelected/Moved` en `MapJsBridge` →
`selectLandmark`/`moveLandmarkTo`); el seleccionado se tinta vía `setSelectedLandmark`.

> **Actualización (2026-11-28, t91):** el default de la rama ya no es `CARTO_VOYAGER`: lo deriva el **estilo de juego** guardado (`GameStyleRules.mapProvider`: ZOMBOID = `ISOMETRIC`, CLASICO = `OSM_WEB`, el de `main`). El proveedor sigue sin persistirse; lo que se persiste es el estilo (`SettingsRepository.getGameStyle`). `SettingsViewModel` lo aplica en `init` y en `changeGameStyle`. Ver `MUNDO/04_MAP_EXTERIOR.md`.
> **Conducción (2026-11-28, t92):** el volante ya no gira a ritmo fijo: `VehicleDriving.steerDegrees` lo escala con la velocidad (casi parado gira 35 %, se endurece hasta 60 % a tope), y el avance en longitud se divide entre `cos(lat)` (un grado de longitud mide menos que uno de latitud): antes el coche iba ~6 % más lento al este/oeste y su rumbo real no coincidía con el de su huella en metros.
> **Conducción, seguir la calle (2026-11-28, t92):** `VehicleRoadClamp.alignedHeading` gira el rumbo hacia el que de verdad siguió el coche cuando el ajuste a la calzada lo desvía (roza el borde) y no hay volante; antes iba en diagonal contra el borde perdiendo velocidad (`SLIDE_BASE_KEEP` 0,85 a cada tick, ahora 0,95). Medido en el Motorola con un gancho local (`STEER`): a tope por una calle en diagonal la velocidad máxima pasó de ~4e-6 a ~8e-6 y el rumbo se alineó con la calle.
> **Conducción, volante analógico (2026-11-28, t92):** `VehicleJoystickController` calcula la posición ABSOLUTA del dedo respecto al centro (antes acumulaba el arrastre y perdía el primer tramo del toque, y la zona muerta era de 18 dp, así que el volante respondía tarde) y manda además la fuerza 0..1 (`WorldMapViewModel.steerAmount` → `DriveInput.steerAmount`, mínimo 0,35 al salir de la zona muerta de 10 dp). Los botones y el D-pad siguen mandando 1. Al salir de la calle a velocidad el frenado es `OFF_ROAD_DRAG` 0,85 por tick (antes 0,6).
> **Atropello con la carrocería (2026-11-28, t92):** `runOverNpcs` ya no mide la distancia al CENTRO del coche (radio ~3 m, que mataba zombis a los lados y no tocaba a uno bajo el parachoques de un coche largo): usa `VehicleFootprint.intersectsCircle` con el cuerpo del peatón (`PERSON_BODY_RADIUS_M` 0,4) o del zombi (`ZOMBIE_BODY_RADIUS_M` 0,45), con un prefiltro barato de `RUN_OVER_RADIUS * 2,5` para no crear la carrocería por tick. Un peatón que queda bajo el coche sin haber esquivado recibe daño según la velocidad (antes solo moría a >= 92 % de la máxima y a 1,2 m del centro; si muere sube 1 estrella).
> **Choque con tráfico, deslizar (2026-11-28, t92):** `resolveTrafficImpact` ya no deja SIEMPRE el coche del jugador en su punto previo: si roza en ángulo, `slideAlongTraffic` conserva la componente paralela al otro coche (se quita solo la que entra en él) y la velocidad sube a `SLIDE_SPEED_KEEP` 0,75; de frente (sin componente paralela) se detiene como antes (x0,35). Medido en el Motorola con el gancho local `STEER`: contra un coche estacionado el coche se frena y con gas a fondo queda clavado a ~4,5e-6, pero con freno (`b=1`) sale en reversa hasta -8,5e-6, así que no hay atasco sin salida.
> **Conducción por dirección (2026-11-28, t92):** con el control JOYSTICK el joystick de conducción ya no solo gira izquierda/derecha: manda HACIA DÓNDE ir en la pantalla (`VehicleStickDrive` en `:shared`; `WorldMapViewModel.driveStick`, `VehicleJoystickController.onDirection`). En la vista isométrica la pantalla está girada 45° y comprimida 2:1, así que arriba = noreste real (rumbo 45°) y derecha = sureste; en OpenStreetMap arriba = norte. El coche gira solo hacia ese rumbo (volante analógico según la diferencia) y acelera; si el objetivo queda a más de 100° atrás y va rápido, frena, y parado da la vuelta. Suelto el joystick mandan A/B como siempre; el D-pad de conducción no cambia. Medido en el Motorola con deslizamientos reales: arriba llevó el rumbo de 0 a ~42° con aceleración automática, derecha lo llevó hacia ~116°.
> **Joystick de conducción, respuesta (2026-11-28, t92):** el usuario veía que solo respondía en horizontal. Dos causas: (1) `detectDragGestures` esperaba a que el dedo se moviera ~8 dp, así que apoyar el pulgar en una dirección no hacía nada: ahora `VehicleJoystickController` usa `awaitEachGesture` y responde desde el primer toque; (2) con el objetivo atravesado o detrás y el coche casi parado, giraba despacio MIENTRAS avanzaba y se iba al lado contrario de lo empujado (abajo parecía subir): ahora `VehicleStickDrive` PIVOTA sin gas (`PIVOT_DEGREES` 60, `steerBoost` x6 vía `DriveInput.steerBoost`) hasta encarar el rumbo y luego acelera. Medido en el Motorola: abajo termina con rumbo ~234 (objetivo 225) y baja en pantalla; derecha ~138 (135); arriba ~45.

## 9. Default provider = `CARTO_VOYAGER` (no persistido)

El nativo osmdroid (default z22 + reescalado z19) es el render más pesado en equipos débiles, así que el
default arranca en **CARTO Voyager (web)**, que sirve tiles reales hasta **z20** (más nitidez de calles
que OSM Web, que topa en z19). `changeTileUrl(url, maxNative)` recrea la capa Leaflet si cambia el
`maxNativeZoom` por proveedor (CARTO=20, OSM/ESRI=19, OPEN_TOPO=17, Google=20) y **no-opea** si la URL no
cambió (antes redibujaba cada frame). **No se persiste**: el default es solo el estado inicial en
`SettingsState`, `WorldMapState` y `MainMenuState` (todos `CARTO_VOYAGER`). **Google nativo** sigue al
jugador con `cameraPositionState.move()` (NO `animate()`). **Web** re-envía landmarks solo cuando cambia
la lista (guard por referencia + heartbeat ~45 frames).

## 10. Policía / NPCs (autoridad)

- **NPCs civiles:** IA en el cliente (Zone Host). El servidor open world **no** simula; relaya. El
  servidor v3 conserva el roster (huérfanos adoptables) — ver 08.
- **Policía:** la simula y posee **el jugador buscado** (no el Host), porque debe perseguirlo a él. Vive
  en `PoliceManager`, **no** en `remoteEntities`; se fusiona aparte en `uiState.npcs`. Se relaya
  (`POLICE_BATCH_UPDATE`/`POLICE_DESTROY`) sin entrar al roster.
- **Sin melee a través del coche:** si `isDriving`, se omite daño de contacto/contraataque de NPC; en su
  lugar puede dispararse un carjack.
- **NPCs provoke-only:** nunca atacan sin provocación. AGGRESSIVE contraatacan (`aggroUntil` + contra-golpe
  determinista ~450 ms); COWARD huyen (`fearUntil`); AGGRESSIVE son inmunes al miedo. 3+ golpes seguidos
  (`npcHitStreak` ≥ `RELENTLESS_HIT_STREAK`=6) → NPC implacable.

## 11. Colisiones zombi cliente⇄servidor / collision matrices client⇄server

El cliente (`ZombieRoomCatalog`) y el servidor zombi **deben coincidir** en filas/cols. El Modo Diseñador
exporta `collision_matrices.json` en el formato exacto que lee el servidor (`loadMatrixOverrides`). Las
matrices por defecto son **border-only** hasta reemplazarse.

## 12. Otros / Misc

- **🆕 Puertas de interiores: el JSON SUSTITUYE al catálogo (2026-12-19, D-01):** al arrancar los
  interiores, la lista de puertas de cada sala presente en el JSON **reemplaza entera** la de
  `ZombieRoomCatalog` (`ZombieInteriorViewModel`, «Aplicar waypoints»). El JSON es UNO: si existe el
  `waypoints.json` del usuario (basta haber guardado cualquier sala en el Diseñador), sustituye entero
  a `assets/waypoints.json` y el de fábrica ni se lee. Una puerta nueva del catálogo en una sala que ya
  está en el JSON **no existe al ejecutar** si no se añade también al JSON. Así se perdió la puerta
  «Salón 2009» de la M2. `ZombieWaypointsFabricaTest` (`:app`) vigila el grafo de puertas del JSON de
  fábrica (que ninguna sala se quede sin entrada); no mira colisión ni puntos de aparición.
- **🆕 Escolta de la M1: un solo reloj (2026-12-19, D-02):** `CampaignEscortPolice` (`:shared`) no toma
  la hora: `spawn`, `spawnChase`, `tick` y `startResolution` la reciben en `now`, del mismo reloj de
  quien llama (`WorldMapCampaignPolice`, hora del sistema). Mezclar un `TimeSource.Monotonic` propio con
  `System.currentTimeMillis()` de quien llama compila y hace la resta enorme (la rampa de 70 s
  desaparecía). Al portar a `:shared` algo que mide tiempo, o se pasa `now` en todas las llamadas o se
  cambia el reloj en todas a la vez; nunca a medias. Test: `CampaignEscortPoliceRelojTest`.
  Pendiente: `PrankedyManager` sigue teniendo su reloj monótono como valor por defecto de `now`
  (`spawn`, `spawnCompanion`, `takeDamage`, `onVehicleInteraction`); la escolta ya le pasa `now` a
  `takeDamage`, pero el golpe del jugador (`WorldMapCombat`) no.

- **🆕🍏 GOTCHA KMP — el SMART CAST muere al cruzar de módulo (2026-07-27, Fase 1):** al mover el
  dominio puro de SF a `:shared`, `:app` dejó de compilar con 7 errores del tipo *"Smart cast to
  'SfAttackStrength' is impossible, because 'special' is a public API property declared in different
  module"*. **Kotlin no hace smart cast de propiedades públicas de OTRO módulo** (el otro módulo
  podría recompilarse por separado). El idiom `if (x.campo != null && usa(x.campo))` compila mientras
  todo vive en `:app` y **se rompe al mover el tipo a `:shared`**. Arreglo aplicado en
  `StreetFighterViewModel.kt`: `x.campo?.let { usa(it) } == true` (semántica idéntica: si es `null`,
  `?.let` da `null` y `== true` es `false`). **Contar con que reaparezca en cada fase** que mueva
  modelos con campos nullable públicos. No "arreglarlo" con `!!`: eso cambia un no-op en un crash.
- **🆕🍏 Los tests de `:shared` NO son JUnit4:** en `commonTest` se usa `kotlin.test` (en iOS no hay
  JVM). ⚠️ **El mensaje va al FINAL, no al principio:** JUnit4 es `assertTrue(msg, cond)` y
  kotlin.test es `assertTrue(cond, msg)`. Al mover un test hay que **invertir ese orden** o el
  compilador se queja (o peor: en `assertEquals` de 2 args de String colaría silenciosamente).
  Reparto actual de los tests (**MEDIDO en Windows el 2026-12-31**, leído de los XML de
  `test-results`): **810 = 198 en `:app` + 612 en `:shared`** (`testAndroidHostTest`), que corre
  `pr-quality-gate.yml`, y **626 esperados en iOS** (`:shared:iosSimulatorArm64Test`: los mismos 612 y 14 de `iosTest`), que
  corre `ios-quality-gate.yml` en una Mac de GitHub; si mueves
  más dominio, lo que importa es que la SUMA no baje.


- **🆕 GOTCHA SF — `SfFighterState` viaja por red como `enum.name` (2026-07-22):** los
  estados nuevos se añaden **AL FINAL del enum** y el parse remoto es defensivo
  (`valueOf` en runCatching → un cliente viejo conserva el estado anterior). Regla hermana:
  `runStateHandler` tiene un `when` EXHAUSTIVO sin else → todo estado nuevo necesita rama
  ahí, en `validFrom` (y en los sets de SfModels que apliquen) o no compila/no se juega.
- **🆕 GOTCHA SF — assets PESADOS de pelea SOLO vía `SfFightAssets` (2026-07-22):** los
  atlas de peleador/ALPHA y el escaneo de alturas se decodifican en `Dispatchers.IO` bajo
  el overlay CARGANDO, con clave **`fightIds` (Set con AMBAS identidades de la
  metamorfosis)**. NO volver a decodificar hojas en `remember{}` del hilo de UI (era el
  "se traba al cargar") ni cambiar la clave a `playerId/cpuId` sueltos (la metamorfosis
  re-decodificaría todo a media pelea). Todo decode de atlas va en `runCatching`
  (crash P0 de La Llorona: OOM/`error()` sin atrapar con el 3er atlas ALPHA).
  **En iOS cada atlas se recorta en una imagen por cuadro y se suelta** (`SfHojasDePelea.kt`): ver §14.
- **🆕 GOTCHA BLUETOOTH — `cancelDiscovery()` EXIGE BLUETOOTH_SCAN (2026-07-16):** en Android
  12+ hasta CANCELAR el discovery pide el permiso SCAN; el flujo de ANFITRIÓN solo pide
  CONNECT+ADVERTISE → crasheaba con SecurityException al abrir. **Regla:** en `SfBtClient`
  toda llamada a `cancelDiscovery()` va en `runCatching` (best-effort) y NUNCA asumas SCAN
  fuera del flujo de BUSCAR RIVAL. Regla hermana: una falla BT pre-pelea pasa por
  `onLocalLinkFailed` (overlay REINTENTAR bloqueante, también para Wi-Fi), no por `cancelOnline` — el jugador que eligió
  BT no debe acabar en el selector offline sin notarlo.
- **ASSETS POR VARIANTE — RYU/KEN ya NO existen (eliminados el 2026-07-17; sus assets debug, el 2026-07-26):**
  ningún build los lleva y un cliente viejo que mande "RYU"/"KEN" cae a PRANKEDY (`StreetFighterNet.kt`;
  `sanitizeNetFighter` ya no existe). Lo que sigue queda solo como patrón para otro asset con riesgo de copyright; la
  regla (c) ya no aplica. **Reglas:** (a) NADA en
  `src/main` puede cargar `Ryu.png/Ken.png/ryu.json/ken.json` incondicionalmente — todo acceso
  va gateado por `BuildConfig.DEBUG` (selector) o saneado si viene de red (`sanitizeNetFighter`
  → PRANKEDY); el template de los compartidos es `sf_template.json` (main), NO `ryu.json`.
  (b) El default de peleador en `StreetFighterState` se DECODIFICA al abrir el modo → debe ser
  SIEMPRE un peleador POW. (c) Al probar: **Rebuild en debug prueba Ryu/Ken; probar TAMBIÉN un
  build release** (o bundle) para verificar que el modo abre sin ellos. (d) Si se añade otro
  asset con riesgo de copyright, va al source set debug con el mismo patrón.
- **🆕 ASSETS COMPARTIDOS SF⇄MUNDO (2026-07-15/17) — reglas:** 3 de los 31 ids de `SfFighterId`
  (ninguno sale en el selector, que enseña 24 en Android y 23 en iOS) se arman EN RUNTIME (`SfSharedSheets`) desde los sets del mundo
  (`SPRITES/PLAYER|NPC/`, convención de `PlayerSkin`). (a) **NO regenerar/committear sheets
  empaquetados** para personajes que tengan set en el mundo, salvo cuando ya exista un set croma
  completo con poses reales. Compartidos actuales: **Lázaro, Granadero y Paramédico**;
  los 28 restantes traen hoja propia (4 son transformaciones que no se eligen); Ryu/Ken ya no existen. (b) El
  `spriteAsset` de un compartido es VIRTUAL (`RUNTIME/<X>.png`): es solo la KEY del mapa de
  imágenes de la Screen — **abrirlo con `assets.open()` CRASHEA**; toda hoja pasa por
  `SfSharedSheets.sheetFor()`. (c) Su `jsonAsset` es el TEMPLATE `sf_template.json` (desde el
  2026-07-15e; ryu.json vive en el source set debug) — **no borrar sf_template.json ni
  reordenar sus claves**: el ORDEN define el layout de la rejilla runtime
  (`templateFrameOrder`). (d) Los LIENZOS fuente son heterogéneos a propósito: la
  normalización (bbox + escala **POR ANIMACIÓN**, mediana de alturas → TARGET_H; 🆕
  2026-07-16 — antes era única por personaje y la figura cambiaba de tamaño entre acciones)
  vive en el CÓDIGO — si cambias
  el arte de un set del mundo, el peleador SF se actualiza SOLO; si un personaje mira a la
  IZQUIERDA en su set, márcalo con `SfSharedSet(flip = true)` (actualmente Lázaro). (e) Memoria:
  la hoja runtime pesa lo mismo que decodificar el PNG que había (2560×2048); cache LRU 3 —
  no subir el cap sin medir en gama baja (09 §6). (f) El arte DEDICADO de Prankedy se regenera
  con `slice_sf_chroma_sheets.py` en orden estricto **01→19**: 01 fija la referencia y cada
  secuencia corrige el zoom desigual de su hoja; 14/15 deben correr
  después de 07–09 porque sus poses `REFINED` sobrescriben esos nombres. Al terminar,
  `STREETFIGHTER/GEN/` sale de assets hacia `newSFAssets/`; nunca debe viajar en el APK.
  Todos los dedicados calibran cada secuencia erguida a **100 px** en celda 256²; mundo =
  lienzo 512² con cada secuencia a mediana **360 px**, pies Y=456. Para los sets croma,
  `PlayerSkin.uniform512Canvas` fuerza la misma caja en exterior e interiores: no usar una caja
  distinta por `bodyFraction` para Idle/Walk/Run/Special. El slicer detecta inversión brusca en KO y guarda `flipX`
  por frame; `StreetFighterScreen` lo aplica sin excepciones por personaje. Excepción documentada:
  14/15 son refinamientos opcionales y puede faltar una conservando su hueco (ESCOMBOY tiene 18
  hojas); ninguna otra hoja puede omitirse. La Llorona ejemplifica el caso bloqueante: sus 18
  entregas omiten la hoja obligatoria 12 (`SPECIAL HEAVY + PROJECTILE`), por lo que debe quedar
  sin registrar hasta recibirla y alcanzar 123 cuadros. Antes de entregar ejecutar
  `tools/validate_sf_chroma_character.py`; protagonistas PLAYER planos usan
  `--world-base SPRITES/PLAYER --flat-world-folders`.

- **GOTCHA DEL SANDBOX (2) - bash sirve copias TRUNCADAS de archivos EXISTENTES editados con las
  herramientas (Edit/Write) (2026-06-24):** tras editar con Edit/Write un `.kt`/`.md` que YA existia, el
  `bash` (otro path de montaje) sirve una copia RECORTADA a ~su tamano PREVIO (la cola nueva se pierde en
  la VISTA de bash; el archivo REAL esta bien). La herramienta **Read ve el archivo real**. REGLAS: (a)
  verifica los edits SIEMPRE con Read, nunca con `wc`/`tail`/balance por bash; (b) NUNCA hagas bash-read +
  bash-write de un archivo recien editado por herramienta (persistirias la copia truncada - asi se trunco
  el `CHANGELOG_NOCHE.md` a mitad y se recupero reescribiendolo entero por `cat <<'EOF'`); (c) para CREAR/
  SOBREESCRIBIR docs grandes usa `cat <<'EOF'` por bash (bash si sirve completos los que el mismo escribe).
  Complementa al gotcha de truncacion por TAMANO (>~120 KB) ya listado abajo.
- **⚠️ Z-ORDER de overlays sobre un MODAL a pantalla completa (2026-06-23, FIX):** en `ZombieGameScreen`, el panel
  de **inventario** (`ZombieHud`, `if (state.showInventory)`) es un `Box(Modifier.fillMaxSize())` con scrim → modal por
  ENCIMA de todo. Pero los avisos de proximidad (`nearbyDoorLabel` "Continuar →", prompt de llave) se componían DESPUÉS
  del HUD en el `Box` raíz → se dibujaban POR ENCIMA del inventario (se traslapaban). En Compose el orden de
  composición manda y `zIndex` solo reordena HERMANOS del MISMO padre (no cruza padres). Fix: suprimir los avisos de
  PROXIMIDAD cuando `state.showInventory` (se mantienen `keyMessage`/toasts, que SÍ deben verse sobre el modal).
- **⚠️ Extraer un bloque de una Activity a una función TOP-LEVEL (no extensión) — 2026-06-23 (D):** al mover el
  NavHost de `MainActivity` a `AppNavGraph.kt` (un `@Composable` top-level), las llamadas **BARE** a métodos heredados
  de la Activity (`getString(...)`, `getColor`, `getSystemService`…) DEJAN de resolver: una función top-level NO tiene el
  `this` implícito de la Activity. NO basta con cambiar los `this@MainActivity.x`; hay que prefijar TAMBIÉN las llamadas
  SIN punto con `activity.` (`activity.getString(...)`). (Una EXTENSIÓN `fun X.metodo()` sí conserva el `this` del receptor
  → ahí las bare siguen OK; el problema es solo con funciones top-level.) Verifica con grep de get sin punto. (Pasó:
  `AppNavGraph.kt:560` Unresolved `getString`.)
- **⚠️ Recarga del mapa al volver de Ajustes/menú — gate LOCAL vs estado del VM (2026-06-22, FIX):** el
  `WorldMapViewModel` es Activity-scoped y conserva `isMapReady`/`npcsWarmedUp` (el game loop NO se detiene al
  navegar a Ajustes), pero el gate "mundo listo" `sceneReady` en `WorldMapScreen.kt` era estado **LOCAL**
  (`remember { mutableStateOf(false) }`) → al volver de Ajustes el `NavHost` recreaba el composable, `sceneReady`
  volvía a `false` y se re-mostraba la pantalla de carga (parecía "re-descargar el mapa"). **Fix:** sembrarlo
  desde el VM → `remember { mutableStateOf(uiState.isMapReady && uiState.npcsWarmedUp) }`. El `LaunchedEffect(isMapReady)`
  ya lo reinicia a false en teleport/salir de estación (isMapReady=false), así que esos casos siguen mostrando carga.
  **Regla:** todo gate de UI que deba SOBREVIVIR a la navegación se SIEMBRA desde el estado persistido del VM, nunca en false.
  (2026-12-23) El gate exigía además un landmark a menos de ~2 km: donde no hay (centro de la CDMX, Toluca) siempre
  agotaba los 30 s en el 92 %. Ahora espera solo a los cercanos que existan (`WorldEntryGate`, con test).

- **⚠️ GOTCHA DEL SANDBOX — truncación de archivos grandes (2026-06-22):** el shell/sandbox puede servir una COPIA
  TRUNCADA de un .kt grande (umbral ~120 KB). `WorldMapViewModel.kt` (~125 KB) se leía a **2110** líneas cuando el real
  tenía **~2140** → al refactorizar con Python EN el sandbox y reescribir, se PERDIÓ la cola (las 4 funciones
  `on/consume Metro/Metrobus FadeComplete` + la `}` de cierre de la clase). **Reglas:** (a) NO refactorices un .kt grande
  leyéndolo por el sandbox sin verificar `wc -c`/cola primero; (b) tras CADA escritura, verifica con la herramienta
  **Read** (otra ruta de acceso, ve el archivo REAL) que la COLA y el cierre de clase siguen ahí; (c) valida el balance con
  un chequeo **Kotlin-aware** (ignora strings/comentarios/plantillas): el conteo naíf de `{}`/`()` da falsos ± por llaves
  en strings/`${}`/comentarios. El daño de esta sesión se recuperó empalmando la cola desde `git show HEAD:` (prefijo
  idéntico verificado). Mantén el VM < ~120 KB para no recaer.
- **🆕 Atasco tras TP — snap en `maybeRefetchRoadNetwork` (2026-06-22):** el reload de calles tras un
  teletransporte (`maybeRefetchRoadNetwork`, en `WorldMapRoadNetwork.kt`) **NO snapeaba al jugador** a la calle
  (a diferencia de `applyRoadNetwork` del arranque) → al TP a una estación SOBRE un edificio quedabas en coords
  crudas fuera de la red = atorado. Fix: ambas ramas (caché y fetch) ahora hacen `getNearestPointOnNetwork(cur)`
  y fijan `currentLocation` (respetando zona libre ESCOM/ENCB). Además, si el fetch vuelve **vacío** estando en
  compuerta de carga (tras TP), NO se marca `isRoadNetworkReady=true` (mantiene la pantalla de carga + reintenta
  ~3 s) para no soltar al jugador sobre una red inservible ("volar"/atorarse). El rescate de movimiento
  (`rescueIfStuckOffNetwork`) tiene tope `RESCUE_MAX_DIST_DEG` (~130 m) por la misma razón.
- **🆕 Sprite del jugador en METROBÚS (2026-06-22):** `MetrobusStationInteriorScreen.MetrobusPlayerSprite`
  cargaba de `PRINCIPAL/` que está **VACÍO** → jugador invisible (parecía que el bus lo tapaba). Corregido a
  `SPRITES/PLAYER/lazaro*` (igual que el metro). `TransitSystems.METROBUS.spriteBaseDir` también corregido.
- **🆕 TRANSPORTE UNIFICADO (2026-06-22):** el interior de Metro y Metrobús ya NO son VMs/States gemelos.
  Un solo **`TransitInteriorViewModel`** + **`TransitInteriorState`** (nombres neutros + getters de compat para
  los viejos: `isMetro1Animating`→`isVehicle1Animating`, `showMetroMap`→`showTransitMap`, `allMetroStations`→
  `allStations`…) dirigidos por **`TransitSystemConfig`** (catálogo `TransitSystems.METRO`/`.METROBUS`). Los
  modelos implementan **`domain/models/map/TransitStation`**. Las pantallas crean el VM con
  `TransitInteriorViewModel.Factory(context, config, stationName, spawnX, spawnY)` y siguen separadas (render
  distinto). Los 4 archivos `Metro/MetrobusInterior{ViewModel,State}.kt` son **tombstones**. Para añadir
  Suburbano/Mexibús: nueva entrada en `TransitSystems` + assets + ruta. Ver 06 y ANALISIS §2.2/§8.
  **ACTUALIZACIÓN 2026-06-23 (B):** los alias de compat (`isMetro1Animating`/`showMetroMap`/`allMetroStations`/
  `closeMetroMap`/`onMetro1AnimationFinished`…) se RETIRARON y los 4 tombstones se BORRARON; las 4 pantallas/overlays
  usan los nombres neutros. Los 10 `msg*` (toasts) de `TransitSystemConfig` pasaron a `@StringRes` (F), resueltos con
  un `getLocalizedString` locale-aware nuevo en `TransitInteriorViewModel` (el context del VM es applicationContext).
- **🆕 Salir de estación: `teleportTo` LIMPIA el estado de fade/cercanía de transporte (2026-06-22):** al salir
  de una estación se llama a `teleportTo`; un `metro/metrobusFadeCompleteStation` pendiente (sin consumir) podía
  disparar la navegación al volver al mapa → "salir del metro me mandaba al metrobús". Ahora `teleportTo` resetea
  `show*Fade`/`*FadeCompleteStation`/`nearby*Station` (pizarra limpia en cada TP).
- **🆕 Zona de interacción (`METRO_INTERACT_RADIUS_METERS=30.0` metro / `METROBUS_INTERACT_RADIUS_METERS=30.0` metrobús; 18 era demasiado chico para entrar):** constantes de nivel de
  archivo en `WorldMapState.kt`. La detección de proximidad vive en `checkCollectibleProximity`, que es un
  **gemelo miembro (WorldMapViewModel.kt, GANA) + extensión muerta (WorldMapCollectiblesLogic.kt)** → al
  cambiar el radio se editaron **AMBOS** por convención. El valor se DIBUJA como círculo: web hardcodea
  `METRO_INTERACT_RADIUS_M=60` en `WorldMapLeafletHtml.updateMetro` (mantener en sync con la constante Kotlin),
  OSM nativo lee la constante (`Polygon.pointsAsCircle`, tag `route_overlay_tag+600`). Antes todo usaba
  `INTERACT_RADIUS_METERS=15` (sigue para coleccionables/puertas).
- Room **v8** con `MIGRATION_7_8` + destructive fallback. Cambio de esquema → nueva migración + bump.
- Prefs vía `SettingsRepository` (SharedPreferences), no Room.
- Menú de opciones anidado (`OptionsMenu`): grupos *o* items a cualquier profundidad; height-capped
  (~68%) + scrollable (landscape-safe); el control de la derecha se desliza al abrirlo.
- Con el mapa descentrado (`isUserPanningMap`), los controles de movimiento **recentran** en el jugador en
  el 1er toque (sin cambiar zoom).
- **Errores en cascada "Unresolved reference"** tras un merge → sospecha de **un** archivo con llaves/
  paréntesis desbalanceados, no de muchos símbolos faltantes (ver 01).
- **Refactor de tamaño (parciales NUEVOS):** `WorldMapViewModel.kt` bajó de ~3400 a ~2600 líneas
  extrayendo bloques SIN gemelo de extensión a `WorldMapProviders.kt` (proveedores/tiles/compuertas),
  `WorldMapDesigner.kt` (landmarks/diseñador), `WorldMapWanted.kt` (wanted/policía/carjack) y —2ª
  tanda, 2026-06-20— `WorldMapCombat.kt` (combate), `WorldMapCampaign.kt` (`setStorySpawn`),
  `WorldMapTeleport.kt` (teleport+metro) y `WorldMapShineCTO.kt` (easter egg+fade puerta) (ver §0). El
  ESTADO sigue en el VM (`providerPreloadJob`, `mapPrepStarted`, `escomNavGraph`, `carjackStartTime`…);
  los parciales solo tienen lógica. Los call-sites FUERA del paquete `viewmodel` (UI, MainActivity)
  necesitan **import explícito** de cada extensión. Además se ELIMINARON los duplicados miembro de
  `updateNpcsState` (gemelo idéntico en `WorldMapMultiplayer.kt`) y de `ensureIndex`/`candidates`/
  `getNearestPointOnNetwork`/`project` (el gemelo de `WorldMapRouting.kt` se sincronizó ANTES con el
  check de landmarks que solo tenía el miembro) — esas extensiones son ahora la única implementación.
  **✅ De-dup de gemelos COMPLETA (2026-06-21).** Los 8 pares quedaron resueltos (registro completo en
  `§12 (registro de de-dup, consolidado aquí)`). Resumen: **de-dup limpio** (sincronizar extensión al miembro y borrar el
  miembro) = `startHealthBarTimer`, `applyRoadNetwork`, `spawnOustedDriver`, `triggerWastedSequence`,
  `addRemoteEntity`, `maybeRefetchRoadNetwork`, `updateVisibleRoads`. **Fusionados** (se activó lógica
  buena que estaba muerta, con OK del dueño) = `handleMultiplayerMessage` (isRemote sync + daño en hilo
  Main + miedo al combate) y `startGameLoop` (audio del game loop). **NO TOCAR / revertido** =
  `updateDestinationRoute`+`calculateRouteOnNetwork` (cadena de routing interdependiente: de-duplicar la
  cabeza re-enlazaba toda la cadena y rompía la navegación → se dejó con miembro canónico + extensión
  muerta inofensiva). `WorldMapGameLoop.kt` es ahora un tombstone (startGameLoop = solo miembro con audio).
  **Proceso usado (por si hay que de-dup futuros gemelos):** (1) leer miembro + extensión, (2) DIFERENCIAR,
  (3) revisar TODA la cascada (qué llama y si esos callees son gemelos divergentes — fue lo que rompió
  el par de routing), (4) sincronizar/fusionar la extensión y borrar el miembro, (5) COMPILAR + PROBAR.
  Un par por ciclo; no agrupar sin compilar (no se bisecaría una regresión).
- **Gotcha de parciales (¡importante!):** funciones duplicadas como **miembro privado** en
  `WorldMapViewModel.kt` + **extensión** del mismo nombre en `WorldMap*.kt`. Cuando se llaman desde
  DENTRO de la clase (caso de `startGameLoop()`, invocado en `WorldMapViewModel.kt:399`), **gana el
  miembro**; la extensión queda **muerta**. Caso real: el game loop miembro NO llamaba a
  `applyNpcContactDamage`/`runOverNpcs` (solo la extensión muerta) → ni NPCs agresivos ni zombis hacían
  daño. **Edita el miembro, no la extensión.** Verifica ambos.
- **Render de zombis — orden de ramas:** los 3 renderers (OSM nativo, Google nativo, web) revisan
  `npc.visualConfig != null` ANTES que `NpcType.ZOMBIE`. Un zombi con `visualConfig` se dibuja como
  humano. Solución doble: el **seed pone `visualConfig=null`** (`NpcAiManager`) **y** la rama de peatón
  lleva la guarda `&& npc.type != ZOMBIE`. No quitar ninguna.
- **Sprites web async — `cacheKey` acotado:** el render web genera el base64 en una coroutine. Si el
  `cacheKey` incluye un frame sin acotar (p. ej. `(timeMs/220).toInt()`), cada frame crea un key nuevo y
  la imagen nunca se registra a tiempo → no se ve. Acota el frame (`% 9` para `z_walk`). El nativo no
  sufre esto porque genera el drawable síncrono.
- **Modo zombi global = `Multiplayer/server.js`, NO `MultiplayerInteriores/`:** el apocalipsis ocurre sobre
  el mapa del mundo abierto (conexión `MULTIPLAYER_SERVER_URL`). `MultiplayerInteriores/` es el minijuego de
  interiores (otra conexión, `INTERIORS_SERVER_URL`). Son dos sistemas separados.
- **Instancing del mundo abierto (Normal vs Apocalipsis):** el apocalipsis ya **NO** es un flag global; es
  una **instancia** (`ws.instance` en el servidor). Todo el relay/roster va **acotado por instancia**
  (`broadcastToOthers`/`broadcastToNearby` filtran por `instOf`; cada NPC lleva `instance`; AOI/GC/cap/
  sync/Host por instancia). El cliente cambia de mundo con **`JOIN_INSTANCE`** (no `ZOMBIE_MODE_SET`, que
  fue eliminado) y limpia `remoteEntities` al cambiar. **No re-introducir un broadcast global** del
  apocalipsis: rompería la separación (los de "normal" no deben ver zombis).
- **Rename:** el servidor de interiores es `MultiplayerInteriores/` (antes `MultiplayerZombie/`) y su URL
  es `BuildConfig.INTERIORS_SERVER_URL` (antes `ZOMBIE_SERVER_URL`).
- **Población de NPCs dinámica (gama + ciudad + usuario):** `NpcAiManager` escala `maxActiveNpcs`/
  `maxTotalNpcs`/`carPopulationRatio` por `popFactor = deviceTierFactor × urbanFactor × userPopulationFactor`.
  `deviceTierFactor` lo fija el `Factory` desde RAM (no persiste); `urbanFactor` sale de la **densidad de la
  red OSM** en `updateRoadNetwork` (proxy GRATIS de ciudad, se recalcula al viajar); `userPopulationFactor`
  es el slider de **Ajustes→Jugabilidad** (`getNpcDensity`). **No** hardcodees los topes otra vez: ajústalos
  vía estos factores.
- **LOD de emojis (`npcEmojiLod`, "Optimizar dibujado de NPCs") = SOLO OSM nativo (por ahora):**
  `uiState.npcEmojiLod` solo lo respeta `NativeOsmMap` (NPCs >40 m → emoji). Web (Leaflet) y Google
  nativo **aún no** lo aplican. En cambio, **`npcFullEmoji` ("Optimizar para gama baja") SÍ aplica en
  los TRES renderers**: TODOS los NPCs como emoji (OSM nativo fuerza `useEmojiLod`; web envía un base64
  por emoji cacheado como `full_emoji_*`; Google usa la rama `GM_FULL_EMOJI_*`).
- **Anti-duplicación de autos (botón Y):** subir/bajar tiene **debounce de 450 ms**
  (`lastVehicleToggleMs`) y al abordar se registra el id en **`boardedCarTombstones`** (~10 s):
  el volcado de `processedNpcs` del game loop y `addRemoteEntity` (NPC_BATCH_UPDATE) IGNORAN esos
  ids — sin esto, el snapshot viejo de la IA re-insertaba el coche recién abordado (carrera
  main-thread vs loop) y spamear Y lo duplicaba. Además el abordaje manda el id a
  `pendingDespawns` (NPC_DESTROY para los demás clientes).
- **IA de tráfico — compromiso de intersección y realismo:** en `NpcAiManager.moveNpc`, los autos
  ahora tienen `committedWayId` y `commitmentTicks`. Al llegar a una esquina/bifurcación,
  eligen un camino y lo **bloquean por ~15 ticks**. NO re-calculan el target cada tick, lo que
  elimina el "temblor" indeciso. Además, implementan **evitación de alcance** (frenado de emergencia
  si el auto de adelante está a <8m, y seguimiento realista a ~27m) y **variación de velocidad**
  (`speedVariation` 0.8–1.2) para un tráfico más realista. El Host simula esto y lo replica vía
  `NPC_BATCH_UPDATE` (posición/rotación).
- **Combate melee online (jugador vs jugador):** `performPlayerAttack` ahora también checkea
  distancia contra `remoteEntities` (otros jugadores). Si golpea a uno, envía el mensaje existente
  `PLAYER_DAMAGE { targetId, damage }` al servidor. El servidor reenvía el mensaje globalmente,
  y la víctima (quien tenga ese `targetId`) aplica `takeDamage`. Es **autoritativo del atacante**
  para el melee (igual que el daño a NPCs). Se asegura que `displayName` nunca sea blank para
  identificar correctamente a los jugadores remotos. No re-introducir validación server-side para
  melee para no añadir latencia.
- **Orden de carga del mundo / gate de teleport:** la simulación/spawn de NPCs del game loop está
  gateada por `isRoadNetworkReady && isMapReady` → tras un teleport (ambos flags en false) el orden
  es SIEMPRE tiles → calles → NPCs. `teleportTo` además **rechaza TPs encadenados** mientras el
  mundo no esté completo (muestra "⏳ Espera…" vía `interactionPrompt`) y **limpia los NPCs** de la
  zona vieja (`remoteEntities` sin displayName + `setServerNpcs(emptyList())`).
- **Velocímetro CALIBRADO, no físico:** el avatar se desplaza a ~204 km/h geográficos reales a
  MAX_SPEED (movimiento acelerado del juego); el widget mapea linealmente MAX_SPEED → **120 km/h**
  para que se sienta creíble. Si retocas MAX_SPEED, revisa el mapeo en `WorldMapScreen`.
- **Heading de coches NPC = sprite (no el ángulo crudo):** en los dos movers de `NpcAiManager`
  (calles OSM y navGraph de campus) el sprite usa `smoothedAngle` pero el coche se MOVÍA con el
  ángulo crudo al objetivo → en curvas/esquives se veía "manejando de lado". Los `CAR` se mueven
  en la dirección de su sprite SOLO con desvío pequeño (`|diff| < 50°`); con desvío grande avanzan
  DIRECTO al objetivo. ¡OJO!: mover SIEMPRE por el heading suavizado causa el bug clásico de
  pure-pursuit (con desvío grande y radio de giro insuficiente el coche ORBITA su objetivo en
  círculos — pasó junto al jugador cuando el esquive de tráfico movía el objetivo). No quitar el
  umbral.
- **Rebase de NPCs = esquive en el MARCO del NPC (NO empujones de posición):** el viejo "shove"
  desde el loop del jugador (desplazar la POSICIÓN del NPC perpendicular al jugador) causaba
  órbitas/oscilaciones alrededor del jugador detenido (empuje → su road-following lo regresaba →
  empuje otra vez). Se ELIMINÓ. Ahora `NpcAiManager.moveNpc` desplaza **el OBJETIVO** del coche
  un carril (`TRAFFIC_AVOID_*`: radio ~13 m, ancho de trayectoria ±5.5 m, apertura máx ~3.3 m,
  histéresis de ~5.5 m tras rebasar) mientras el jugador esté en su trayectoria; al pasarlo el
  offset se apaga y el smoothing lo reincorpora. La geometría es auto-reforzante (el lado elegido
  se estabiliza solo). **No re-introducir empujones de posición** — cualquier esquive nuevo debe
  mover objetivos/rumbos, no posiciones.
- **Rebase de NPCs — AVANCE de nodo al esquivar (anti-órbita):** mientras un coche esquiva al jugador,
  `moveNpc` persigue un carrot LOCAL (~9 m), por lo que `dist` nunca baja de `actualSpeed` y el
  `targetNodeIndex` NO avanzaba: al apagarse el esquive el nodo base quedaba DETRÁS y el coche se daba
  la vuelta hacia el jugador → bucle/órbita ("rara vez me rebasan"). Fix: una bandera `avoidingPlayer`
  y, en el return final, si el coche ya REBASÓ el nodo base (producto punto `(baseTarget - newPos)·paso < 0`),
  se avanza `targetNodeIndex` aunque no haya "alcanzado" el carrot. Así sigue su ruta y te rebasa de
  verdad. No quitar la condición (sin ella vuelve el bucle).
- **Población de NPCs — topes base bajados:** `NpcAiManager.maxActiveNpcs`/`maxTotalNpcs` base no-zombi
  pasaron de 26/55 → 18/38 → **10/22** (siguen escalando por `popFactor`) para una densidad más realista
  ("se generan muchos NPCs"). Además la **aparición es gradual**: `SPAWN_SCAN_MS`=900 ms (antes 500) y
  **máx 2 spawns por escaneo** (antes 4). Ajusta densidad por estos topes/factores, no hardcodeando otra cosa.
- **Culling de NPCs = borde del fog (`NPC_CULL_MARGIN_M=0`):** antes era +15 m sobre `NPC_FOG_VISION_METERS`
  (70 m), así que los civiles se dibujaban hasta 85 m, FUERA de la zona despejada ("veo NPCs fuera del fog").
  A 0 m el culling de sprites (los 3 renderers usan `npcVisionRadiusMeters`) coincide EXACTO con el borde
  del fog. La policía fuera del fog sigue como waypoint 🚓 (handoff limpio en 70 m mientras `wantedLevel>0`)
  y Prankedy tiene render propio sin culling → **Prankedy y policía siempre visibles**. No volver a subir
  el margen (re-aparecen NPCs fuera del fog).
- **Subirse a PATRULLAS (POLICE_CAR) = 5★:** las patrullas las posee `PoliceManager` (no `remoteEntities`).
  `PoliceManager.boardPatrol(id)` saca la unidad y la devuelve; `onInteractButtonPressed` (MIEMBRO del VM),
  si no hay coche civil cerca, busca una patrulla en `policeManager.activeUnits()` dentro de `INTERACT_RADIUS`,
  la aborda, difunde `POLICE_DESTROY` y fija `wantedLevel = MAX_WANTED_LEVEL`. **Skin de patrulla
  conducible:** `WorldMapState.isDrivingPoliceCar` (se pone al abordar, se limpia al bajarse/carjack/morir);
  `PlayerCharacter` dibuja el asset de `PoliceSpriteManager.getPoliceCar` en vez del coche tintado. El
  avatar conductor es un overlay Compose común a los 3 renderers → un solo cambio cubre OSM/Google/web.
  El flag DEBE limpiarse en TODAS las salidas (`onInteractButtonPressed` else, `forceExitVehicle`,
  `triggerWastedSequence`) o conducirías un auto civil con skin de patrulla.
- **Patrulla ABANDONADA conserva el skin (`Npc.isPoliceSkin`):** al bajarte de una patrulla robada el
  coche que queda NO puede ser `type=POLICE_CAR`: los coches abandonados se re-simulan por la IA y un
  POLICE_CAR no casa con ninguna vía en `moveNpc` → `return null` → **se despawnea**. Solución: el coche
  abandonado es `type=CAR` con `isPoliceSkin=true` (lo ponen `onInteractButtonPressed` else y
  `forceExitVehicle`). La IA lo conduce como tráfico normal y los **3 renderers** lo dibujan como patrulla
  cuando `type==POLICE_CAR || isPoliceSkin`. Es re-abordable por el filtro civil (sigue siendo CAR); al
  re-subirte, `isDrivingPoliceCar = carNpc.isPoliceSkin`. No genera waypoint falso (el de policía filtra
  por `type==POLICE_CAR`). `isPoliceSkin` NO viaja en `MultiplayerNpc` (cosmético/local).
- **Prankedy SIEMPRE cerca de ti (leash + no caza cops):** `findAggressorNearPlayer` ya **no** incluye
  `POLICE_COP` (los perseguía y se alejaba al llegar la policía) y hay una **correa** (`LEASH_MAX`≈33 m):
  si Prankedy quedó más lejos que eso del jugador, ignora al agresor y su objetivo pasa a ser el jugador
  (regresa a tu lado). No re-añadir cops al detector ni quitar la correa.
- **Prankedy ANTI-TRABA (igual que la policía):** el `snap` a la calle podía dejarlo "pegado" a un nodo
  sin avanzar ("se traba y ya no te hace nada"). Dos defensas en `PrankedyManager`: (1) al correr, si el
  punto snapeado NO acerca al objetivo, usa el paso DIRECTO ese tick; (2) si lleva > `STUCK_TIME_MS`
  (1.5 s) sin moverse > `STUCK_EPS` mientras está lejos, `relocateNear` lo reubica sobre calle cerca del
  jugador **SIN curarlo** (conserva vida/estado). No usar `spawn()` para reubicar (resetea la vida).
- **NPC "invisible" que te golpea (peatón sin sprite):** si `CharacterSpriteManager.getModularNpcDrawable`
  devuelve `null` (frames del asset aún no cargados, p. ej. tras un TP o tras `onTrimMemory`), el peatón
  se simulaba (y te pegaba) pero no se veía. Causas por renderer: **OSM nativo** cacheaba un drawable
  **transparente** bajo el `cacheKey` (invisible permanente); **web** hacía `if(!cachedImg) return` (no
  creaba el marcador). Fix: **nunca dejar un NPC invisible**. Nativo: si el sprite es null NO se cachea el
  fallo (se reintenta) y se muestra emoji 🧍 (`PED_FALLBACK_*`). Web: fallback 🧍/🚗 mientras se genera el
  base64, y al llegar el sprite el marcador se recrea. Google nativo ya caía a `defaultMarker()` (visible).
  Regla: cualquier rama de render de NPC debe terminar en algo VISIBLE, nunca en transparente/return.
- **Mano del Apocalipsis ELIMINADA de ESCOM:** `spawnEscomItems` ya NO crea el collectible
  `global_zombie_hand`. El modo zombi global se activa SOLO por Opciones → "Activar/Desactivar
  Apocalipsis" (y el botón flotante de salida). El game loop sigue llamando a `spawnEscomItems` al entrar
  a ESCOM, pero ahora solo marca `isZombieHandSpawned=true` (sin mano). No re-spawnear la mano.
- **"Debug Interiores" dibuja el navGraph + zonas NO caminables:** el overlay (`showInteriorDebugOverlay`)
  además de los puntos de edificios + bbox de ESCOM, dibuja: (a) **caminos del `navGraph`** de cada landmark
  (VERDE = `isForPeople`, NARANJA = `isForCars`), y (b) las **colisiones** de `exterior_collisions.json`:
  **polígonos ROJOS translúcidos** = `exteriorCollisions.polygons` (zonas donde NO se puede caminar, p. ej. el
  edificio ESCOM) + **líneas ROJAS** = `walls` (bardas). `exteriorCollisions` antes era privado del VM; ahora
  se expone en `WorldMapState` (`loadExteriorCollisions` hace `_uiState.update`) para poder dibujarlo.
  Implementado en **OSM nativo** (`NativeOsmMap`: `Polygon`/`Polyline` cacheados, rebuild solo si cambian
  landmarks o colisiones) y **web** (`updateInteriorPaths` recibe `{paths, blocks, walls}`; el VM convierte
  `localX/localY → global` con `toGlobalGeoPoint`). Google nativo = pendiente (como el resto del overlay).
- **Zoom automático por estado + SUAVIZADO:** `updateAutoZoom()` (extensión del VM, llamada cada tick del game
  loop) cambia `targetZoomLevel` SOLO cuando cambia `autoZoomTarget(isDriving)` (`WorldMapState.kt`): a pie
  `ZOOM_ON_FOOT=22`, conduciendo `ZOOM_DRIVING=21`. Ya NO depende de la velocidad (no hay zoom 20 a alta
  velocidad: la cámara es fija). El pinch del usuario se respeta entre transiciones (el VM guarda
  `lastAutoZoomTarget`). **NO cambies `zoomLevel` directamente en transiciones;**
  el game loop interpola `zoomLevel` hacia `targetZoomLevel` (10 % de la distancia restante por tick) para evitar el
  "shock" visual brusco al robar/salir de un auto. **GOTCHA:** cualquier acción que fije `zoomLevel`
  a mano (`zoomIn/zoomOut/onMapZoomChanged/zoomToPlayer`) DEBE fijar TAMBIÉN `targetZoomLevel`, o el
  `updateAutoZoom()` del siguiente tick arrastra el zoom de vuelta y "rebota" (era el bug de "Hacer
  zoom en el jugador" tras un zoom out). No volver a clavar el zoom web a 19 (`setMapProvider`
  ahora capea a 22; `ZOOM_GAMEPLAY_WEB=19` es solo el nivel de pre-descarga de tiles).
- **Fixes de estabilidad (TP/skin/ESCOM):** (a) el snap-to-road de `moveCharacter`/`moveCharacterByAngle`
  **ignora el movimiento** si la calle más cercana está a > `MAX_SNAP_DISTANCE_DEG` (0.0003 ≈ 33 m) — antes
  TELETRANSPORTABA al jugador a una calle al azar cuando la red recién recargada no cubría su zona; (b) el
  GPS usa `getCurrentLocation(PRIORITY_HIGH_ACCURACY)` con fallback a `lastLocation` (que es caché y mandaba
  a ubicaciones viejas); (c) el JS web tiene watchdog anti-congelamiento (`isZooming` >1.5 s se auto-resetea;
  `isExplorationMode` sin dedo en pantalla se limpia en `updateMapView`) — causa del "me muevo pero el skin
  no"; (d) `NpcAiManager` **re-puebla** campus (ESCOM) si está marcado como poblado pero sin NPCs vivos
  (cooldown 30 s) — antes los NPCs se despawneaban a ~310 m pero el campus solo se "des-poblaba" a ~2.2 km;
  (e) el re-fetch de red (miembro) ahora también reconstruye `rebuildRoadNodeGrid` + `buildRoadGraph`.
- **Prankedy (NPC especial) — loop miembro + paridad de render + toggle:** su tick/spawn deben correr en
  el **game loop MIEMBRO** de `WorldMapViewModel.kt` (la extensión `WorldMapGameLoop.kt` está sombreada →
  no corría: "no aparecía en el mapa"). Se dibuja en **OSM nativo Y web** (solo nativo no basta: el default
  es web/CARTO). El estado vive en `WorldMapState.prankedyEnabled` (item de Opciones "Activar/Desactivar
  Prankedy", **default OFF**); `checkPrankedySpawn`/`runPrankedyTick` no-opean si está apagado. El tanque
  (`p_objeto`) **solo pega si sigues dentro de `IMPACT_RADIUS`** al caer (esquivable). El sprite va a ~1.3 m
  (tamaño peatón), sin emoji flotante. IA → 03; render → 04; PR → `PR_CHANGES_EN.md`.

- **Umbrella `interiores` (reestructura grande):** `features/zombie_minigame/`, `features/interior/` y
  `features/shinecto/` se fusionaron bajo **`features/interiores/`** con 4 subpaquetes: **`core`**
  (compartido: `DesignerTarget`+`CameraTransform` en `core/viewmodel/InteriorDesignerModels.kt`;
  `PlayerView`/`PlayerHealthBarFixed`/`RemotePlayerView`+`playerViewPath` en `core/ui/InteriorPlayerViews.kt`;
  designer layers en `core/ui`), **`escom`** (interiores simples + metro, antes `interior/`), **`zombies`**
  (antes `zombie_minigame/`) y **`shinecto`**. Objetivo: separar zombis de interiores y poder añadir más
  universidades. El metro y shinecto ya **NO** importan del paquete de zombis (toman lo compartido de `core`).
  El `CollisionMatrixRepository` (su package ya era `data.repository`) se movió físicamente a `data/repository/`.
  Ruta de nav `"zombie_minigame"` → **`"interiores_zombies"`**. Al añadir una universidad nueva, crea
  `interiores/<uni>/` reutilizando `core`. **No** re-acoplar `escom`/`shinecto` a `zombies`.
- **Spawn FIJO en ESCOM:** `MainActivity` ahora arranca SIEMPRE en el punto del teletransporte "ESCOM"
  (`SPAWN_ESCOM_LAT=19.504603`, `SPAWN_ESCOM_LON=-99.145985`, = `TeleportCatalog.zones[0]`), ignorando el
  GPS real (`fetchCurrentLocation`/fallback ya solo llaman a `updateInitialLocation(ESCOM)`). Para volver al
  spawn por GPS, restablece la lectura de `getCurrentLocation` en `fetchCurrentLocation`.
- **Detección de modo en servidores:** el cliente de interiores (`ZombieGameViewModel`) envía un campo
  **`mode`** ("interiores" = lobby tranquilo | "zombies" = edificio/horda o lobby con apocalipsis;
  `currentNetMode()`) en `JOIN_ROOM` y `PLAYER_UPDATE`. El mundo abierto ya distingue **mapa global**
  (instancia `"normal"`) de **zombies global** (instancia `"apocalipsis"`) vía `JOIN_INSTANCE`. Los
  `server.js` (no incluidos en este checkout) deben leer estas señales para enrutar/contabilizar por modo
  (ver 08). No re-introducir un flag global de apocalipsis (rompe el instancing).
- **Convención de nombres de assets (inglés/snake_case):** se renombraron carpetas/archivos con español o
  typos: `PRINCIPAL→MAIN`, `INTERIORES→INTERIORS`, `LUGARES→PLACES`, `ZOMBIS_MOD→ZOMBIES_MOD`,
  `coleccionables→collectibles`, `metroCDMX→metro_cdmx`, `assetsNPC/cabello→assetsNPC/hair`,
  `assetsNPC/otherPlayer→assetsNPC/other_player` (¡también el literal `bodyFolder="other_player"`!),
  `Prankedy/p_atack→p_attack` (typo; prefix `p_attack_`), `shineCTO→shine_cto`,
  `deportivomiguelaleman→deportivo_miguel_aleman`, `plazalindavista→plaza_lindavista`,
  `ZOMBIES_MOD/interiores→interiors`, `zombi_hand→zombie_hand`, `Carga_Mod_Zombi→load_zombie_mod`,
  `metro_cdmx/mapa.png→map.png`. **PENDIENTE (alto riesgo, requiere la app para verificar el arte):** las
  SUBcarpetas de skin camelCase (`MAIN/escomgirlIdle`, `MAIN/lazaroWalk`…, construidas en `PlayerSkin` con
  `"${skinFolder}Idle"`) y los ~500 frames de vehículos (`White_*_CLEAN_All_###`, ya en inglés). Toda ruta de
  asset es un STRING (literal o `"$folder/..."`); un rename mal hecho falla en RUNTIME, no al compilar —
  verifica que cada literal resuelva a un archivo existente.

- **Menú: "MUNDO LIBRE" vs "MODO HISTORIA" + spawn de campaña:** el 1er botón del menú
  (`menu_start_game` = **MUNDO LIBRE**) es el open world sin campaña (spawn por defecto, ESCOM).
  El 2º (`menu_load_game` = **MODO HISTORIA**) navega a `story_mode` (`StoryModeScreen`): prólogo +
  selector de escuela (`SchoolCatalog`, solo ESCOM `available=true`) + "CARGAR PARTIDA". "COMENZAR"
  pasa por la **intro** `story_intro/{schoolId}` (`StoryIntroScreen`, "Listo para Iniciar", placeholder);
  al **INICIAR**, `MainActivity` **guarda** la partida (`CampaignRepository.saveCampaign`) y arranca el
  mundo. "CARGAR PARTIDA" se habilita solo si `CampaignRepository.hasSave()` y reanuda en la escuela
  guardada (sin re-guardar). El **guardado lo escribe `MainActivity`** (punto de DI), no las Views.
  Para el spawn usa `WorldMapViewModel.setStorySpawn(lat, lon)` — **NO `updateInitialLocation`**: está
  gateada por `isLoadingLocation` (ya consumida en `onCreate`), así que no movería el spawn.
  `setStorySpawn` es miembro sin gemelo de extensión y re-arma `isMapReady`/`isRoadNetworkReady`/
  `npcsWarmedUp`. Para habilitar FES Aragón/UAM: pon `available=true` en `SchoolCatalog` (sus coords ya
  alimentan el spawn). `StoryModeViewModel` usa `Factory(context)` para leer la partida (NavBackStackEntry
  → re-lee al entrar). Las pantallas de campaña usan `windowInsetsPadding(WindowInsets.systemBars)`.
- **FIX "se queda cargando" al COMENZAR/CARGAR (Modo Historia):** `prepareMapForEntry()` es **idempotente**
  (gateada por `mapPrepStarted`, de la Activity, persiste entre navegaciones). Si ya entraste al mundo una vez
  (p. ej. MUNDO LIBRE), re-armar `isMapReady=false` en `setStorySpawn` NO volvía a descargar los tiles → la
  compuerta **nunca se soltaba**. Fix: `setStorySpawn` ahora se comporta como **teletransporte** (resetea
  `lastNetworkFetchLocation`/`lastFetchAttemptMs`/`npcWarmupCycles`, pone `inCampaign=true` y llama
  `gateMapDownloadAfterTeleport()`, que SÍ re-descarga y pone `isMapReady=true` sin depender de
  `mapPrepStarted`). No volver a confiar solo en `prepareMapForEntry` para el spawn de campaña.
- **Guardado de partida (JSON) = `SaveGameRepository`, NO `CampaignRepository`:** `CampaignRepository`
  (prefs) solo guarda ESCUELA + fecha (habilita "CARGAR PARTIDA"). El **estado completo** (posición, vida,
  nivel de búsqueda, vehículo, skin, NPCs cercanos) va a un **JSON** (`filesDir/pow_campaign_save_<n>.json`) vía
  `SaveGameRepository` + las extensiones `WorldMapSaveGame.kt` (`saveGame`/`loadGame`/`buildSaveData`/
  `restoreSaveData`, **sin gemelo miembro**). Guardado **MANUAL** (ítem "Guardar partida" del menú Opciones) y
  **AUTO al salir/cerrar** (solo si `WorldMapViewModel.inCampaign`; MUNDO LIBRE lo pone en false y NO guarda).
  `MainActivity` es el punto de DI (fija `campaignSchoolId`/`inCampaign` y dispara el auto-guardado).
  ⚠️ **El personaje lo POSEE `SettingsRepository`, no el estado del mapa (2026-12-22):** `refreshSkin` (cada
  `ON_RESUME` del mapa), los interiores y el cómic leen `getPlayerSkin()`. Por eso la carga lo escribe ahí
  (`restorePlayerSkin(data.skin)`; si falta o ya no existe, conserva el actual) y `buildSaveData` lo lee de
  ahí, no de `_uiState.value.selectedSkin`: el selector de los interiores solo escribe el ajuste. Antes la
  carga tocaba solo el estado y salía el último personaje elegido. Test: `PersonajeDeLaPartidaTest`.
- **Editor del Debug Interiores (líneas rojas/verdes/naranjas):** con `showInteriorDebugOverlay` activo,
  `InteriorDebugEditorPanel` (barra horizontal abajo; los controles de movimiento se **ocultan** al editar) +
  `WorldMapDebugEditor.kt` (extensiones, sin gemelo miembro) EDITAN la geometría **DIBUJANDO con el dedo**
  (estilo Paint): `DebugEditTool` WALL/BLOCK/NAV_PED/NAV_CAR; **arrastre = línea o rectángulo**; deshacer/
  limpiar/exportar/importar JSON. **El dibujo es una CAPA COMPOSE por encima del mapa (`InteriorDebugDrawSurface`
  en `WorldMapScreen`), NO código de un renderer concreto** — antes estaba en `NativeOsmMap` (osmdroid) y por eso
  **no funcionaba con el proveedor por defecto, que es WEB (CARTO/Leaflet)**: el mapa se movía en vez de dibujar.
  La capa Compose va sobre el renderer (web/OSM/Google) y bajo los botones/panel; con `tool != NONE` consume el
  gesto **desde el ACTION_DOWN** (`awaitEachGesture` + `consume()`) para que el mapa NO panee; con NONE deja pasar.
  Convierte pantalla↔coordenadas con **Web Mercator** (`256·densidad·2^zoom`) **asumiendo centro = jugador**, así
  que en modo debug el mapa **se mantiene centrado en el jugador** (`!isUserPanningMap || showInteriorDebugOverlay`).
  Commitea con `commitDebugStroke`. La geometría vive en `WorldMapState.debugEdit*`. (OSM nativo conserva además su
  overlay propio de geometría editada en tags +700/+710, redundante con la capa Compose pero inofensivo.)
- **Interiores expandible por campus (NO hardcodear el lobby de ESCOM):** el motor de Interiores
  (`interiores.zombies`) sirve para cualquier campus. Salas nuevas vía `ZombieRoomCatalog.campusRooms(...)`
  (`addAll` por campus; ESCOM = anillo bespoke, no lo toques). La sala inicial la elige la ruta
  **`interiores_zombies?startRoom={id}`** → `ZombieGameViewModel.startRoomId`. El VM debe ser
  **campus-agnóstico**: usa `lobbyForBuilding(buildingId)` (no `roomById(LOBBY_ID)`) para spawn de retorno,
  respawn de WASTED y el diálogo "volver al lobby" (`pendingLobbyTarget`). **Cliente y servidor de
  Interiores deben coincidir** en ids/tipos/matrices (`ROOMS` en `MultiplayerInteriores/server.js`:
  LOBBY = relay sin zombis, BUILDING = `ensureRoomState` siembra). La **mano/activación de zombis** del
  lobby sigue gateada por `LOBBY_ID` (sólo ESCOM): offline los edificios sólo siembran zombis con el modo
  activado; FES tiene horda **online** (el server siembra en BUILDING). La transición open-world↔interior
  **no** toca `Multiplayer/server.js`: el `WorldMapViewModel` (Activity-scoped) + el back stack preservan
  conexión y coordenadas.
- **Botón Atrás en un cómic o interior nuevo:** usa `ConfirmLeaveOnBack` (`app/.../ui/components/ConfirmLeave.kt`) con la salida normal de la pantalla, nunca un `BackHandler` que salga directo ni la pila de navegación sola: esa vía se salta `currentInteriorRoomId = null` y deja las misiones en pausa. Lo vigila `BotonAtrasTest`.
- **i18n / internacionalización (strings.xml + cambio de idioma):** los textos de UI se externalizan a
  recursos. **Base = español** en `values/strings.xml`; **inglés** en `values-en/strings.xml` (paridad 1:1 de claves).
  Hay dos juegos: lo que vive en `:shared` (menú, Titulación, Ajustes, Coleccionables, misiones) está en
  `shared/src/commonMain/composeResources/` y se lee con `Res.string.clave`; lo propio de `:app`, en `app/src/main/res/`
  con `R.string.clave` (sus `sf_*` ya no salen en pantalla: solo los lee `SfLanJoinValidationTest`). Un idioma nuevo
  necesita su `values-ru` en los dos sitios y su etiqueta en `SupportedLanguages` (`SettingsSectionLanguage.kt`). Reglas:
  - En Composables usa `stringResource(R.string.clave[, args])`; en no-Composables (Activity) `getString(...)`.
    Para textos en lambdas `onClick` (no son Composables) **hoistea** el `stringResource` a un `val` antes.
  - **Formato:** args posicionales `%1$s`/`%1$d`; un `%` literal en una cadena CON args va como `%%` en
    `app/src/main/res`, pero como un solo `%` en `composeResources`.
  - **Modelos/enums** que llevaban texto (p. ej. `SettingsCategory.title`) pasan a `@StringRes titleRes`
    y la View resuelve con `stringResource`. Los `displayName` técnicos/propios (MapProvider, ControlType)
    se dejan como están (nombres propios).
  - **Cambio de idioma sin AppCompat:** `i18n/LocaleHelper.wrap(ctx, tag)` envuelve el Context en
    `MainActivity.attachBaseContext`; la elección se persiste en `SettingsRepository.get/saveLanguage`
    ("" = sistema) y el selector (`SettingsScreen` → Interfaz) **recrea la Activity** al cambiar.
  - **Migración por feature (fases) — actualizado 2026-06-21:**
    - **YA migrados:** `main_menu`, `settings`; **`map_exterior` (player-facing):** misión fallida
      (`wm_mission_failed/_retry_mission/_exit_to_menu`), tip carjack, guardar partida (`wm_opt_save_game`),
      widget de objetivo (`wm_objective_label/_done`, `wm_dist_km/_m`), descripción completa de Prankedy
      (`wm_prankedy_desc_full`); **paneles Modo Desarrollador** Debug Interiores (`dbg_*`) y diseñador de
      landmarks (ANCHO/ALTO → `wm_designer_width/_height`); **`campaign`** (`StoryModeScreen` slot
      `story_choose_slot`; `StoryIntroScreen`: `story_intro_back/_skip/_start`, hints `story_tap_*`, editor
      de cómic `story_ed_*`); **`interiores` (player-facing):** ZombieHud (`zhud_inv_empty/_has_key`,
      `cd_key`), ZombieGameScreen (`zgame_key_prompt`, `zgame_objective_investigate`, guardar reusa
      `wm_opt_save_game`), InteriorScreenBase (`cd_exit`), InteriorPlayerViews (`cd_player`,
      `cd_player_remote`); **`MainActivity`** diálogos guardar/cargar (`save_dialog_load/_new_slot`,
      `save_toast_saved`). Paridad ES+EN verificada (Read, no `grep` de bash que TRUNCA `strings.xml`).
    - **✅ TAMBIÉN YA migrados (2026-06-21):** transit player-facing (`MetrobusMapOverlay` selección de
      destino — reusa claves del Metro ya migrado + nuevas `cd_metrobus_map`/`int_metrobus_select_dest`/
      `int_save_waypoints`/`int_metrobus_select_station`; `MetrobusStationInteriorScreen` header
      `int_metrobus_header`, `int_press_x_door`, `cd_exit`) y los **diseñadores de matrices**
      (metro/metrobús/zombi): MATRIZ/WAYPOINTS/PARED/BORRAR/GUARDAR + ANCHO/ALTO/COL/FIL + hints →
      claves compartidas `int_matrix`/`int_waypoints`/`int_wall`/`int_erase`/`int_save`/`int_w_minus`/
      `int_w_plus`/`int_h_minus`/`int_h_plus`/`int_col_minus`/`int_col_plus`/`int_row_minus`/`int_row_plus`/
      `int_grid_paint`/`int_designer`/`int_move_handle` (+ reuso de `int_drag_door`/`int_touch_door`/
      `int_size_grid`/`int_waypoint_size`/`int_save_unsaved`/`ig_reset`/`ig_export`/`ig_import`/`ig_exit`).
      ZombieHud (`zhud_inventory`, `cd_zombie`). **i18n player-facing = COMPLETA.**
    - **✅ HECHO (2026-06-23, F):** `CampaignObjective.title/description` → **`@StringRes`** (`titleRes`/`descriptionRes`),
      resueltos en ObjectivesWidget (stringResource) y en el VM (getLocalizedString). Además los 10 `msg*` de `TransitSystemConfig` → `@StringRes`.
    - **NO migrar:** rutas de assets, tipos de mensaje de red (`"PLAYER_UPDATE"`…), tags de log, URLs,
      claves de caché de sprites, unidades (`km/h`, `HP`), comparaciones por dato (`"Objeto Misterioso ESCOM"`),
      ni `displayName` propios (skins `Lázaro`/`Robot Estudiantx`, `Shine CTO`, `PRANKEDY`). (`CampaignObjective.title/description` YA están en `@StringRes` desde 2026-06-23, F.)
  - **Claves:** `snake_case`, prefijadas por feature (`menu_*`, `settings_*`). Toda clave nueva va en
    `values/` **y** `values-en/` (una contradicción/ausencia = bug; mantén la paridad).
- **🆕 Control por defecto = `JOYSTICK`:** lo fija `SettingsRepository.getControlType()` (default JOYSTICK,
  antes DPAD). Como TODOS los VMs leen el tipo de ahí al iniciar (`WorldMapViewModel`, `ZombieGameViewModel`,
  `InteriorViewModel`, `TransitInteriorViewModel`, `ShineCTOViewModel`), basta ese cambio; los defaults de los
  `*State` (`WorldMapState`, `SettingsState.controlType`/`tempControlType`) se pusieron en JOYSTICK por
  coherencia del primer frame. DPAD sigue eligible en Ajustes → Controles (no se persiste hasta GUARDAR).
- **🆕 Controles a la MISMA ALTURA (global = interiores):** la fila de controles del mapa global
  (`WorldMapScreen`) se igualó a la de interiores (`ZombieHud`): `sidePadding 8/32`, `bottomPadding 32/20`,
  `maxScale 0.95/1.3` (portrait/landscape) **+ `.systemBarsPadding()`** en el `Row`. Si retocas una, ajusta
  la otra para que no se desincronicen.
- **🆕 Orientación = SOLO por RUTA (las pantallas NO la fijan):** la orientación la decide ÚNICAMENTE
  `MainActivity` por destino de navegación (in-game = `SENSOR_LANDSCAPE`; menús de ruta `main_menu`/
  `story_mode`/`settings`/`collectibles` = `UNSPECIFIED`). **El menú de Opciones in-game NO cambia la
  orientación.** (Se probó un `LaunchedEffect(optionsExpanded)` que rotaba al abrir Opciones, pero al usuario
  le resultó molesto y se REVIRTIÓ: rotar = solo en una RUTA de menú, p. ej. Ajustes.) No re-añadir overrides
  de orientación a nivel de pantalla. Ver 05.
  - **🆕 Excepción `fromGame` en Ajustes:** Ajustes se abre desde el menú (vertical OK) y desde el JUEGO
    (debe seguir horizontal). Se resuelve SIN tocar las pantallas: la ruta es `settings?fromGame={fromGame}`
    (BoolType, default false). El menú principal navega a `settings` (fromGame=false → `UNSPECIFIED`); el juego
    navega a `settings?fromGame=true` (→ `SENSOR_LANDSCAPE`). El `OnDestinationChangedListener` lee
    `arguments?.getBoolean("fromGame")` del Bundle del destino y, si es true, NO trata Ajustes como menú
    vertical. Sigue siendo "orientación por RUTA" (el arg es parte de la ruta). ⚠️ Por el `?fromGame=...`, los
    chequeos de ruta exacta deben usar `route?.startsWith("settings")` (ya ajustado en `onNavigateBack`).
- **🆕 NPCs de IA = `remoteEntities` es la FUENTE DE VERDAD (no `serverNpcs`):** en el game loop, cada
  ~3 ticks `setServerNpcs(remoteEntities.filter{displayName vacío})` **CLEAR+refill** la lista del motor
  desde `remoteEntities`; tras simular, el host vuelca `getServerNpcs()` de vuelta a `remoteEntities` y
  `updateNpcsState()` los pinta. Por eso, para INYECTAR NPCs persistentes hay que meterlos en
  `remoteEntities` (con `displayName` vacío); meterlos solo en `serverNpcs` se borra al siguiente re-sync.
  `NpcAiManager.addServerNpcs(list)` existe para sembrarlos sin esperar un tick, pero la persistencia vive
  en `remoteEntities`. Single-player: `isServerDelegatedHost=true` (default) → la simulación corre.
- **🆕 60 NPCs que CAMINAN por la ruta roja de campaña (`WorldMapCampaignRouteNpcs.kt`):** desde
  `campaignRouteWaypoints` se arma un `MapWay` virtual (ids negativos para no chocar con OSM,
  `isForPeople=true`) y 60 `Npc` con `currentWay`=esa ruta. `moveNpc` los lleva nodo a nodo; al no haber
  vías conectadas en los extremos (ids negativos no están en `nodeToWays`), **invierten la dirección** →
  van y vienen. Llevan id con prefijo `NpcAiManager.ROUTE_NPC_PREFIX` (`"CAMPAIGN_ROUTE_"`) que los deja
  **EXENTOS del despawn por distancia y del cull por `maxTotalNpcs`** (si no, se borraban lejos del
  jugador); fuera del `simRadius` se ponen `isMoving=false` (no “caminan en el sitio”) y si `moveNpc`
  devuelve null NO se despawnean (se quedan quietos). Disparo: automático en `maybeSpawnPrankedyCompanion`
  (escolta) y manual con el botón del panel Debug Interiores (`toggleCampaignRouteNpcsDebug`). Se limpian
  en `maybeHideCampaignRouteNearEscom` y en `clearCampaignPolice`.
- **🆕 REMATE de la persecución (Misión 1 · chase): la policía se reúne donde Prankedy SE METIÓ:** al
  entrar Prankedy a la ESCOM se guarda su posición exacta en `mission1ChasePrankedyExitPoint`;
  `runMission1ChaseTick` pasa ESE punto a `startResolution` (antes pasaba la puerta del objetivo, unos
  metros más allá). Se resetea en `startMission1Chase`/`clearCampaignPolice`.
- **⚠️ RENOMBRE GLOBAL `mission2*` → `mission1Chase*` (2026-07-03):** la persecución final de la Misión 1
  se llamaba "Misión 2" en el código; al implementar la **Misión 2 REAL** ("El rumor") se renombró TODO:
  `startMission1Chase`, `runMission1ChaseTick`, `isMission1ChaseActive`, `runMission1ChasePrankedyEscape`,
  `consumePendingMission1ChaseIntro`, campos `mission1ChaseActivated/PrankedyEntered/PrankedyExitPoint/
  Crowd/CrowdLastSpawn`, estado `pendingMission1ChaseIntro`, consts `MISSION1_CHASE_*`, cómic
  `StoryComicCatalog.MISSION1_CHASE_INTRO_ID` y ruta nav `story_mission1_chase`. NO reintroducir los
  nombres viejos (grep de `mission2Chase|pendingMission2Intro|MISSION2_` debe dar 0 en código).
- **🆕 MISIÓN 2 · "El rumor" (2026-07-03) — reglas/gotchas:** lógica en `WorldMapMission2.kt`
  (extensiones SIN gemelo miembro; guion/constantes en `domain/models/campaign/mission2/Mission2.kt`;
  detalle en `CAMPAIGN/02_MISSION_2.md`). Claves:
  - La fase vive en `WorldMapViewModel.mission2Phase` y se PERSISTE en **`GameSaveData.mission2Phase`**
    (Int primitivo → guardados viejos cargan 0 = no iniciada). Los ACTORES (`mission2Npcs`, fusionados en
    `uiState.npcs` por `updateNpcsState`) NO se guardan: cada tick de fase es **idempotente** y
    re-spawnea los suyos si el mapa está vacío (cubre CARGAR partida y reintentos).
  - `buildSaveData` **EXCLUYE** los NPCs de misión (`M2_*`/`CAMPAIGN_COP_*`/`ESCOM_FLOOD_*`) del snapshot
    `nearbyNpcs` — si no, al CARGAR se re-inyectaban como civiles adoptados por la IA (duplicados/zombie
    huérfano vagando).
  - El zombie del brote se crea con **`visualConfig = null`** al convertirse (gotcha de render: un ZOMBIE
    con visualConfig se dibuja como humano en los 3 renderers).
  - En la fase PLÁTICA (`PHASE_TALK`) el game loop **NO corre `runPrankedyTick`** (branch dedicado en el
    `when` de Prankedy del loop MIEMBRO): Prankedy debe quedarse ESTÁTICO; sin el gate te seguiría.
  - Los SUBTÍTULOS de conversación van en `WorldMapState.storyConvoSpeaker/Text` (overlay nuevo en
    `WorldMapScreenOverlays`); el rumor se PAUSA si el jugador sale del radio (cursores
    `mission2ConvoIndex/NextMs` en el VM). Los DIÁLOGOS están hardcodeados en español (convención de
    textos de historia); los TÍTULOS de objetivos sí son `@StringRes` (`obj_m2_*`, ES+EN).
  - `retryCampaignMission` (ids con prefijo `m2_`) reinicia la misión COMPLETA desde la fase 1: respawn
    en `Mission2.RETRY_SPAWN_*` + objetivo INGRESAR_ESCOM marcado done → `maybeStartMission2Story`
    re-arma. ⚠️ `respawnPrankedyCompanionHere()` NO debe llamarse en el retry de m2 (re-fijaría el
    objetivo ESCOLTAR_PRANKEDY y rompería el reinicio).
  - La puerta de la ESCOM REDIRIGE al salón `escom_salon_m2` SOLO con `mission2Phase==PHASE_BACKPACK` y
    SOLO para la ruta default de ESCOM (`WorldMapInteractions`); las puertas de FES/Neza no se tocan. El
    salón (lata apestosa, evacuación, mochila 🎒): ver 05. La lata tirada se dibuja como **🥫** (+💨
    mientras evacúan) en `ZombieGameState.mission2StinkX/Y` — SIN asset dedicado todavía.
- **🆕 REGISTRO/SELECTOR DE MISIONES (2026-07-04, estilo Witcher) — reglas:** el diálogo R7
  ("¿Continuar o mundo libre?") se ELIMINÓ (`continueStoryNow`/`deferStoryToFreeRoam`/
  `resumeStoryMission`/`pendingResumeMissionId`/`showMissionContinueDialog` YA NO EXISTEN — la
  escolta encadena DIRECTO con el cómic del chase). Las misiones 2/3 ya NO arrancan solas: se
  SIGUEN desde Opciones → "Misiones" (`MissionLogDialog` + extensiones en `WorldMapMissionLog.kt`:
  `selectCampaignMission`/`unfollowActiveMission`/`missionLogStatus`/`markMissionCompleted`).
  "ACTIVA" = fase en curso Y objetivo con el prefijo de la misión (isMission2/3StoryActive lo
  exige): DEJAR DE SEGUIR limpia el objetivo → los ticks se pausan y el game loop limpia sus NPCs;
  RE-SEGUIR re-fija el objetivo de la fase (`resumeMission2/3Objective`). Completadas en
  `WorldMapState.completedMissions` (persistidas; ⚠️ lista de Gson → coalesce NULL al restaurar).
  M1 se marca completada al cumplir INGRESAR_ESCOM (WorldMapInteractions).
  - **🆕 (2026-07-04b) El diálogo vive a nivel AppNavGraph, NO en WorldMapScreen:** `MissionLogHost`
    (en `MissionLogDialog.kt`) se compone DESPUÉS del NavHost (mismo patrón que `SaveSlotsDialog`)
    con el `worldMapViewModel` Activity-scoped → un solo diálogo sirve al mapa global Y a los
    interiores (`ZombieGameScreen` ganó el ítem "Misiones" vía callback `onRequestMissionLog`,
    non-null solo en campaña; MVVM: el VM de interiores NO toca al del mundo). PERF: cerrado, el
    host solo colecta `showMissionLog` con `map+distinctUntilChanged` (no recompone a 30 Hz). Si
    sigues una misión de exterior desde un interior, el 🎯 aparece al salir (el objetivo vive en el
    VM del mundo). NO volver a hospedar el diálogo dentro de una pantalla.
  - **🆕 (2026-07-04b) "Elegir personaje" del MAPA GLOBAL = solo Modo Desarrollador:**
    `wm_opt_change_skin` en el menú Opciones de `WorldMapScreen` va gateado por `developerMode`.
    El "Elegir personaje" de INTERIORES (ZombieGameScreen) sigue visible para el jugador.
- **🆕 (2026-07-08) MISIÓN 2 · FASE 1 "ESCONDERSE" REDISEÑADA — ahora se juega DENTRO del lobby:**
  la vieja fase exterior (policías `M2_SEARCH_COP_*` en la entrada) se ELIMINÓ de
  `WorldMapMission2.kt` (su `when` de `PHASE_HIDE` queda vacío; el 🎯 exterior apunta a la puerta
  para guiarte a ENTRAR). La búsqueda vive en el motor de INTERIORES: policías **`m2cop_*`**
  (skin `POLICIA_CDMX`) DENTRO de `ambientNpcs` (`spawnMission2HideCops`/`stepMission2HideCops`
  en `ZombieAmbientNpcs.kt`; detección + countdown en `ZombieGameTick`; constantes en PÍXELES
  `HIDE_DETECT_PX`/`HIDE_DURATION_MS`/… en `Mission2.kt`). Reglas:
  - El armado es en **RUNTIME** (`ZombieInteriorViewModel.setMission2Hide`, llamado por
    `LaunchedEffect(mission2Hide)` de `ZombieGameScreen`): NO es parámetro assisted del VM —
    así funciona aunque sigas la M2 desde el registro estando YA dentro del lobby. AppNavGraph
    calcula `mission2Hide` (inCampaign + fase HIDE + objetivo `m2_esconderse_policia` seguido).
  - Desenlaces por callback (AppNavGraph): `onMission2HideCompleted → completeMission2Hide()`
    (avanza a RUMOR y fija su 🎯; el jugador sale del lobby cuando quiera) y
    `onMission2HideFailed → failMission2Hide()` + `popBackStack` al mapa (ahí vive MISIÓN
    FALLIDA/REINTENTAR, rama `m2_`, que re-arma desde la fase 1).
  - El emparejador de la vida universitaria **IGNORA** los ids `m2cop_*` (un policía no platica).
  - Timers (`mission2HideStartMs/DetectSinceMs`) = vars TRANSITORIAS del VM de interiores; salir
    del lobby y volver RE-ARMA la búsqueda desde cero (idempotente). Flags de desenlace en
    `ZombieGameState.mission2Hide*`.
- **🆕 (2026-07-08) VIDA ESCOM (interior + campus):** interiores: `ambientCountFor(room)` (lobby
  13 / salón M2 8), GUIONES de plática coherentes (`AMBIENT_CONVOS` + `AmbientNpc.talkStartMs`;
  strings `amb_convo{1..6}_{1..4}` ES+EN con paridad; ya NO frases sueltas sin hilo) y 2 parejas
  nacen platicando en el lobby (`spawnAmbientNpcs`). Exterior: **`WorldMapCampusLife.kt`**
  (NUEVO) mantiene ~10 estudiantes `CAMPUS_*` en el bbox de la ESCOM (deambulan + corrillos de 3
  con 💬; TODO determinista por cubetas de tiempo, sin estado por NPC); lista `campusNpcs`
  fusionada en `updateNpcsState` (`WorldMapMultiplayer.kt`), EXCLUIDA de `buildSaveData`
  (prefijo `CAMPUS_`), pausada durante escolta/chase de M1 y en zombi global. ⚠️ Gotcha nuevo:
  NO nombrar extensiones como las de stdlib (p. ej. `Set.indexOf` taparía la estándar de
  `Iterable`) — por eso `campusSlotOf`.
- **🆕 REJUGAR MISIONES + MODO DEV en el registro (2026-07-04b) — reglas:** las ✔ COMPLETADAS
  ganan botón **REJUGAR** (`replayCampaignMission`); con `developerMode` además: las 🔒 son
  seleccionables (`selectCampaignMission(id, force=true)` salta `requiresMissionId`) y cada misión
  tiene **"TP al objetivo"** (`devTeleportToMissionObjective`). 🆕 2026-07-12 (+refinado
  2026-07-13): el TP es **TP al CHECKPOINT de la fase ACTUAL con el requisito BLOQUEANTE
  concedido**: sigue la misión primero (force / replay si ✔) y te lleva al **LUGAR REAL donde se
  juega la fase** — una SALA de interiores (M1 `ir_encb`→`encb_lab2` CON la llave correcta **en el
  inventario** (`KeyDrop.LAB1_CORRECT_KEY`) y `currentInteriorLab1KeyFound=true` — así el waypoint
  dispara el cómic ENCB_OUTRO y lab1 ya no siembra llaves; M1 pistas / M2 rumor→lobby ESCOM; M2
  mochila→`escom_salon_m2`; M3 asalto→cadena ENCB) o un punto del MAPA (+~40 m N del 🎯; escolta
  M1 = además warpea a Prankedy contigo, `devEnsurePrankedyEscort`). 🆕 2026-07-13b: en la M2
  **cada TP CUMPLE la fase actual** (esconderse/rumor/brote/plática → `devCompleteMission2Phase`,
  que reusa `advanceM2Phase` y consume el cómic de la mochila para no chocar con la navegación
  del TP) **y te deja en el punto de la SIGUIENTE** — antes el TP te regresaba a la persecución
  sin salida. La ÚLTIMA fase (mochila) NO se completa: el TP te deja en el salón y la juegas.
  **NUNCA completa la MISIÓN entera** (⚠️ el comportamiento viejo llamaba
  `completeMission2Backpack`/`completeMission3Evidence` desde interiores — NO recuperarlo).
  Funciona desde mapa E interiores: la navegación viaja en
  `WorldMapState.devTpRoute` (sala o sentinela `DEV_TP_TO_MAP`) y la ejecuta un efecto junto a
  `MissionLogHost` en AppNavGraph (pop a world_map + navigate; colecta solo ese campo).
  **REGLA DURA — el replay NO toca el progreso guardado.** Diseño:
  - `WorldMapViewModel.replayingMissionId` es **TRANSITORIO** (no viaja en `GameSaveData`).
    `setStorySpawn` lo limpia (COMENZAR/CARGAR cancelan replays); `replayCampaignMission` (M1) y
    `retryCampaignMission` lo restauran a propósito tras su `setStorySpawn` interno.
  - Rejugar M2/M3 = `startMission2/3Story` (fase transitoria a la mitad); rejugar M1 = respawn en
    la escuela de campaña + `setCampaignObjective(first)` **conservando** mission2/3Phase (se
    capturan alrededor de `setStorySpawn`, que las resetea).
  - **`buildSaveData` CLAMPA las fases a DONE si la misión está en `completedMissions`** (cubre el
    replay Y el reset transitorio de `setStorySpawn` en reintentos — antes un retry de la M3
    podía persistir mission2Phase=0 y "perder" la mochila) y NO guarda el objetivo de un replay
    (la partida queda como mundo libre). AppNavGraph gatea los slots de inventario también por
    `completedMissions` (no solo `mission2Phase>=DONE`).
  - Fin del replay: volver a completar la misión (`markMissionCompleted` apaga el flag; fases ya
    en DONE; recompensas idempotentes — `completedMissions` no se des-marca, `hasFirearm` no se
    pierde) o DEJAR DE SEGUIR (`unfollowActiveMission` → `endMissionReplay` restaura la fase a
    DONE y limpia actores). `missionLogStatus` muestra ACTIVA la misión rejugada mientras su
    objetivo esté activo. El snapshot de NPCs excluye ahora también `M3_*` (antes solo
    M2_/CAMPAIGN_COP_/ESCOM_FLOOD_).
- **🆕 MISIÓN 3 "Regreso a la ENCB" (2026-07-04):** `mission3/Mission3.kt` + `WorldMapMission3.kt`
  (viaje → cordón de granaderos con SIGILO → asalto interior). Claves: los "granaderos" usan
  `POLICE_COP` (render exterior premade pendiente); entrada/RE-entrada al interior vía
  `mission3EnterEncb` (navega WorldMapScreenOverlays a `interiores_zombies?startRoom=encb_lobby`)
  con HISTÉRESIS `mission3ReentryArmed` (aléjate >2× y vuelve — evita bucle de navegación en la
  puerta); el interior siembra zombis en la cadena ENCB con `mission3Assault` (Factory param;
  ignora `zombieModeActivated`) + EVIDENCIA 🧪 en `encb_lab1` con auto-salida al recogerla.
  Persistencia: `GameSaveData.mission3Phase` + `hasFirearm`. Ver `CAMPAIGN/03_MISSION_3.md`.
- **🆕 INVENTARIO desbloqueable + ARMA DE FUEGO (2026-07-04):** los slots usables son DINÁMICOS
  (`ZombieGameState.inventoryUnlockedSlots`, default 1): la MOCHILA de Prankedy los sube a
  `INVENTORY_TOTAL_SLOTS` (y AppNavGraph pasa 4 en sesiones futuras si `mission2Phase>=DONE`).
  El modo RANGED se BLOQUEA en campaña sin `hasFirearm` (recompensa de la M3): candado 🔒 en
  ZombieHud + rechazo con aviso en `selectCombatMode`; fuera de campaña/multijugador AppNavGraph
  pasa `firearmUnlocked=true` (comportamiento intacto). NO volver a leer `INVENTORY_UNLOCKED_SLOTS`
  como tope de recogida (usa el estado).
- **🆕 MISIONES SECUNDARIAS + ECONOMÍA + EVENTOS DINÁMICOS + DÍA/NOCHE (2026-07-08) — reglas:**
  - **Secundarias (side1/side2, `WorldMapSideMissions.kt` + `side/SideMissions.kt`):** SIN fase
    persistida (el id del objetivo activo ES el estado; `MissionCatalog.byId` resuelve `s1_/s2_`
    porque `all` incluye `SideMissions.objectives` — NO quitarlas de ahí o CARGAR una partida a
    media secundaria pierde el objetivo). Sin "MISIÓN FALLIDA" al morir. Limpieza en el `else`
    del `when` de misiones del game loop y en `setStorySpawn` (`clearSideMissions`).
  - **Zombis de side2 = `NpcAiManager.SIDE_ZOMBIE_PREFIX` (`SMZ_`) en `remoteEntities`:** el gate
    del mover zombi en `updateNpcs` es `(globalZombieMode || id.startsWith(SIDE_ZOMBIE_PREFIX))`.
    NO quitar el prefijo del gate: un ZOMBIE fuera del apocalipsis cae a `moveNpc` → null →
    **despawn inmediato** (por eso los zombis scriptados de misión/eventos que NO deben ser
    atacables van en listas propias, no en remoteEntities).
  - **ECONOMÍA (`WorldMapEconomy.kt`):** `WorldMapState.playerMoney` es campo PLANO de `_uiState`
    (ningún manager lo posee) y se persiste en `GameSaveData.playerMoney` (Int primitivo → 0 en
    guardados viejos). La recompensa de misión la paga `markMissionCompleted` SOLO si la misión
    NO estaba en `completedMissions` (los REPLAYS no duplican — no mover ese hook después de
    `campaignManager.markCompleted` o pagaría 0 veces… ni quitarle el guard o pagaría siempre).
  - **EVENTOS DINÁMICOS (`WorldMapDynamicEvents.kt`):** actores `DYN_*` en `dynamicEventNpcs`
    (lista propia fusionada por `updateNpcsState`, NO atacables, movimiento scriptado). El tick
    NO corre con apocalipsis ni durante escenas de misión (escolta/chase/M2/M3) y se cancela si
    el jugador se aleja >~330 m (teleport). El mini-brote pondera por `nightAlpha` y M3 completada.
  - **Exclusiones de guardado:** `buildSaveData` excluye TAMBIÉN los prefijos `SM_`/`SMZ_`/`DYN_`
    del snapshot de NPCs (además de M2_/M3_/CAMPAIGN_COP_/ESCOM_FLOOD_).
  - **DÍA/NOCHE (`WorldMapDayNight.kt`):** reloj DETERMINISTA del epoch (1 min real = 1 h de
    juego, ciclo 24 min; nada persistido). `updateDayNightTick` corre cada tick con throttle
    interno ~1 Hz y solo escribe si cambió. El VELO nocturno es una **capa Compose
    renderer-agnóstica en WorldMapScreen** (Box alpha=`nightAlpha`, tras el flash de daño, BAJO
    el HUD) — NO moverlo a un renderer concreto (mismo error que el editor de debug, ver arriba).
    Chips nuevos del HUD: 🕐 hora (siempre) y 💵 dinero (si `playerMoney > 0`).
  - **FANTASMITA al morir un NPC (3 renderers):** OSM nativo = fade POR FRAME
    (`marker.alpha - 0.035f` por tick, sin timestamps ni allocs — el alpha vive en el Marker,
    NUNCA meterlo al `cacheKey` de `nativeDrawableCache` o explota el LRU); web = fade CSS
    (`wrapper._ghost` + `transition: opacity 0.85s` en `updateNpcs`); Google nativo ya tenía
    `alpha = 0.5f` plano con `isDying`. El VM retira el NPC ~1 s tras `isDying=true` (Combat).
- **🆕 FIX autos del estacionamiento del LOBBY (2026-07-04):** los sprites de coche son FRAMES
  DIRECCIONALES (48/modelo): el exterior pide el frame del ángulo; el interior pedía el frame 0 y
  lo giraba con `Modifier.rotate` → autos desalineados de los cajones. `ParkedCarsLayer` ahora
  resuelve el MISMO frame direccional (facing = base del carril + calibración) y NO rota en
  Compose. El prefetch de bitmaps se re-hace si cambia la calibración (keys del produceState).
  NO reintroducir `.rotate(facing)` sobre frames direccionales.
- **🆕 NPCs AMBIENTALES: vida universitaria + ANTI-ATASCO (2026-07-03, `ZombieAmbientNpcs.kt`):**
  máquina de modos `AmbientMode` (WANDER/MEETING/TALK/WALK_TOGETHER): parejas que quedan de verse,
  platican con **burbujas alternadas** (frases `@StringRes` `amb_phrase_1..10` + despedida
  `amb_phrase_bye` "Ahí nos vemos", ES+EN — NO hardcodear frases nuevas), caminan juntas y se separan.
  **⚠️ REGLA DE PAREJAS:** toda decisión compartida (duración de plática, ¿caminar juntos?, destino
  común) se deriva DETERMINISTA de `pairSeed` (mismo valor en ambos): cada NPC se configura A SÍ MISMO
  — NUNCA escribir al partner desde el tick del otro (carrera por orden de procesamiento; deadlock real
  detectado en diseño). Pass de CONSISTENCIA al inicio del tick: pareja rota → `unpair`. **ANTI-ATASCO:**
  checkpoint `stuckX/Y/SinceMs`; sin avance >6 px por 1.6 s → nuevo objetivo (y cancela pareja si la
  había); el checkpoint se re-arma al moverse (re-detecta atascos futuros). Burbujas: `npc.speechRes`
  dibujado por `ZombieGameScreen` (Text + stringResource sobre la cabeza).
- **🆕 Panel Debug Interiores movible + Salir (`InteriorDebugEditorPanel`):** el editor de líneas de
  colisión del mapa global ahora es movible/redimensionable/scroll (mismo patrón que el panel del
  diseñador de matrices: asa con `detectDragGestures`, `graphicsLayer` scale −/+, `heightIn(max=90%)` +
  `verticalScroll`) y tiene botón **"Salir"** (`onExit` → `setDebugEditTool(NONE)` +
  `toggleInteriorDebugOverlay(false)`). Aloja además el botón de debug de los NPCs de ruta.
- **🆕 AUTENTICACIÓN (Firebase Auth + Google Sign-In):** el **multijugador** (y, a futuro, los logros)
  exige iniciar sesión; el **juego local y el Modo Historia NO**. Piezas:
  `data/auth/AuthManager.kt` (login Google→Firebase, token, signOut, **deleteAccount**) y
  `data/auth/AuthSession.kt` (singleton con `uid`/`idToken`; lo lee `WebSocketManager` para mandar la
  cabecera `Authorization: Bearer <token>` en el handshake → ambos servidores la verifican). El **gate**
  vive en `MainMenuScreen` (botón MULTIJUGADOR: si no hay sesión, abre el selector de Google y al volver
  continúa el flujo) y en **Ajustes → Cuenta** (`SettingsCategory.Account` + `AccountSettings`):
  iniciar/cerrar sesión y **"Eliminar mi cuenta y datos"** (borra la cuenta en Firebase + datos locales
  vía `onAccountDeleted` en `MainActivity`: limpia slots de `SaveGameRepository` + `CampaignRepository`).
  `AuthManager` es **DEFENSIVO**: sin `google-services.json` no crashea (devuelve null/false), pero el
  build de Gradle SÍ requiere el json (plugin `com.google.gms.google-services` aplicado). El UID de
  Firebase reemplaza al UUID de dispositivo como id de jugador (`myPlayerUUID`). **Gotcha:** el web client
  id se lee DINÁMICO (`getIdentifier("default_web_client_id")`) para que el código compile aunque el
  recurso aún no exista. Ver 08 (verificación en servidores).
  - **Extras de UX/robustez:** `MainActivity` llama `authManager.refreshToken{}` ANTES de
    `connectToMultiplayer` (el ID token caduca ~1 h). El menú muestra un **chip de sesión**
    ("Conectado: …" / "Modo local"). El **nombre de jugador** se recuerda en
    `SettingsRepository.get/savePlayerName` (se prellena; si hay sesión y está vacío, usa el nombre de
    Google). **`PowApplication`** (registrada en el Manifest) inicializa Firebase temprano y a prueba de
    fallos. Cancelar el selector de Google (códigos 12501/16) NO muestra error. El enlace a la política de
    privacidad (`R.string.settings_privacy_url`) vive en Ajustes → Cuenta. Plantillas de entorno de los
    servidores en `Multiplayer/.env.example` y `MultiplayerInteriores/.env.example`.
  - **⚠️ Secretos / no commitear:** `app/google-services.json`, `*.jks` (llave de firma), el JSON del
    service account de firebase-admin y `secrets.properties` están en `.gitignore` (verificado). El service
    account NO va al repo: vive como variable `FIREBASE_SERVICE_ACCOUNT` en Render. Ningún secreto debe
    entrar en código fuente ni en estos docs.
- **🆕 Modo Desarrollador (`developerMode`, Ajustes → Interfaz, default oculto):** switch persistente con el
  mismo patrón que los widgets (`SettingsRepository.get/saveDeveloperMode`, `SettingsState.developerMode`,
  `SettingsViewModel.toggleDeveloperMode`, wired en `MainActivity.onDeveloperModeToggled`). Revela botones de
  prueba que con el modo APAGADO quedan ocultos para el jugador. **Cableado (cada pantalla lee
  `SettingsRepository(context).getDeveloperMode()` UNA vez al entrar):**
  - `StoryIntroScreen`: oculta el botón **"Editar"** (editor del cuadro de texto del cómic).
  - `ZombieGameScreen` (interiores, menú Opciones): oculta **"Diseñador"**; y **"Salir al mapa"** solo cuando
    la sala está en la cadena `ZombieRoomCatalog.ENCB_STORY_ROOM_IDS` (Misión 1) → `developerMode || !inMission1`.
  - `WorldMapScreen` (mundo, menú Opciones): oculta **"Elegir personaje"** (🆕 2026-07-04b; el de
    INTERIORES sigue visible), **"Teletransportarse"**, el grupo **"Diseñador / Debug"**
    (Modo Diseñador + Debug Interiores + Agregar asset), **"Activar/Desactivar Apocalipsis"** y el toggle de
    **Prankedy**.
  - `MissionLogDialog` (registro de misiones): con el modo ENCENDIDO, las misiones 🔒 son
    seleccionables (`force=true` salta `requiresMissionId`) y cada misión gana **"TP al objetivo"**
    (🆕 2026-07-04b; se lee al ABRIR el diálogo, no al entrar a la pantalla).
  Como se lee con `remember` al entrar, el cambio aplica al re-entrar a la pantalla (no en vivo). Strings
  `settings_developer_mode`/`_desc` (es+en).
- **🆕 Widget de coordenadas X/Y/Z (`showCoordsWidget`, Ajustes → Interfaz, default oculto):** composable
  reusable `CoordsWidget(x,y,z)` en `GameControllers.kt`. Z = "dónde": **GLOBAL** en el mundo abierto
  (`WorldMapScreen`, X=lon, Y=lat), o el **nombre de la sala/interior** en interiores (`ZombieHud` con
  `roomName`, `InteriorScreenBase` con `title`; X/Y = posición del jugador). Toggle con el mismo patrón que
  zoom/velocímetro: `SettingsRepository.get/saveShowCoordsWidget`, campo en `SettingsState`/`WorldMapState`/
  `ZombieGameState`/`InteriorState`, push en vivo al mapa desde `MainActivity`. Métro/Métrobus/ShineCTO aún
  no lo muestran (mismo patrón si se desea: añadir `showCoordsWidget` a su `*State` + `CoordsWidget` al HUD).
  **`CoordsWidget` es un CHIP DE UNA SOLA LÍNEA** con el MISMO estilo/tamaño que `CacheChip` (fondo
  `Black α0.72`, `RoundedCornerShape(20.dp)`, `padding(h10,v5)`, punto 8.dp, texto 11sp Medium): así TODOS
  los widgets de Interfaz quedan uniformes en altura (antes era un bloque de 3 líneas y se veía más alto).
- **🆕 Volumen separado música/efectos (Ajustes → Audio):** persistido en `SettingsRepository`
  (`get/saveMusicVolume`/`SfxVolume`, default 1.0), `SettingsState.musicVolume`/`sfxVolume`,
  `SettingsViewModel.changeMusicVolume`/`changeSfxVolume`. **`SoundManager` es la autoridad de audio:**
  `setMusicVolume` (→ `MediaPlayer.setVolume` en las 4 pistas) y `setSfxVolume` (multiplica cada `play()`
  del `SoundPool` por `sfxVolume` y reajusta los streams en loop con `setVolume`). `SoundManager.init` LEE
  el volumen del repo y lo aplica al arrancar; `MainActivity` lo empuja en vivo al cambiar el slider. Si
  añades un nuevo `play()`, multiplica su volumen por `sfxVolume` (si no, ese efecto ignora el slider).
- **🆕 GOTCHA SoundPool — loops huérfanos ("siempre se escuchan pasos"):** `SoundPool.load()` es ASÍNCRONO.
  Llamar `play()` con loop (`-1`) ANTES de que el sample cargue devuelve 0 y en algunos equipos deja un stream
  en loop HUÉRFANO sin `streamId` capturado → `stopWalk()` no lo para nunca. Regla: lanza un loop SOLO cuando su
  sample ya cargó (`setOnLoadCompleteListener` → `loadedSounds`; `playWalk/Run/Car` chequean `id in loadedSounds`).
  Además `SoundManager` es SINGLETON compartido por el mapa exterior (game loop, `Dispatchers.Default`) y los
  interiores (coroutines): `play`/`stop` de loops van **`@Synchronized`** para no entrelazarse. NO reintroduzcas
  el "reintenta `play()` mientras devuelva 0" (eso causaba los huérfanos). Ver 07.
- **🆕 TP entre salas = puerta↔puerta (`ZombieGameViewModel.goToRoom`):** al cambiar de sala se spawnea
  JUNTO a la puerta del cuarto DESTINO cuyo `targetRoomId == fromRoom.id` (no en el centro). Cubre la cadena
  ENCB (Continuar↔Regresar) y los vecinos de edificios. **⚠️ El spawn se DESPLAZA ~30% hacia el centro
  (`k=0.30f`), NO sobre el hitbox de la puerta:** `onInteract` dispara la puerta cuyo hitbox CONTIENE al
  jugador, así que spawnear encima hacía que la siguiente X re-disparara esa puerta y te REGRESARA (rebote
  lobby↔salón → "Continuar" no avanzaba). No quitar el desplazamiento. EXCEPCIÓN: "lobby → edificio" mantiene
  spawn central + siembra de zombis; "edificio → lobby" sigue con `spawnAtLobbyDoorFor`. Ver 06.
- **🆕 Menús de pantalla completa vs barra del sistema:** las pantallas de menú (p. ej. `CollectiblesScreen`)
  deben usar `systemBarsPadding()` para que sus botones (p. ej. "VOLVER AL MENÚ") no queden tapados por la
  barra de gestos/navegación del teléfono. (Las de campaña ya usaban `windowInsetsPadding`.)
  En Titulación, que va en horizontal, lo que llegue a los lados usa
  `windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))` (incluye la Dynamic Island); el
  menú de pausa, `safeDrawing` completo y scroll siempre.
- **🆕 Nombres de escuela de campaña = institución:** `SchoolCatalog` muestra `IPN` (`id="escom"`) y `UNAM`
  (`id="fes_aragon"`); los `id` NO cambian (alimentan spawn/guardado). Botón `story_start = "NUEVA PARTIDA"`.
- **🆕 Morir en una MISIÓN de campaña = MISIÓN FALLIDA (edita el MIEMBRO, no la extensión):**
  `triggerWastedSequence` existe como **miembro privado** en `WorldMapViewModel.kt` (ACTIVO) **y** como
  extensión en `WorldMapMisc.kt` (sombreada/muerta). La lógica "si `inCampaign` && objetivo
  `ESCOLTAR_PRANKEDY`/`INGRESAR_ESCOM` → WASTED breve y `showMissionFailed=true` (REINTENTAR recarga el
  checkpoint)" vivía SOLO en la extensión → no corría: morir respawneaba normal frente a ESCOM y el jugador
  podía dejarse matar para saltarse la escolta. Fix: la rama de misión fallida está ahora en el **miembro**.
  Clásico gotcap miembro vs extensión (ver arriba): **edita el miembro**.
- **🆕 Ruta GPS de campaña = VERDE VIVO (no roja):** la línea ENCB→ESCOM (`campaignRouteWaypoints`) se pintaba
  ROJA y se confundía con la ruta de destino (azul) y las líneas del debug (rojo/naranja). Ahora es **verde
  vivo `#00E676`, gruesa** (`NativeOsmMap` `strokeWidth=16f`; Leaflet `weight 9`). Es "la ruta a seguir".
- **🆕 Resize de la MATRIZ del diseñador (interiores) = ANCLADO:** en `DesignerToolbar` (`ZombieGameScreen`)
  el bloque de tamaño (texto + `COL ±`/`FIL ±`) se sacó del scroll del medio y va **anclado abajo** (solo en
  modo MATRIZ): en pantallas bajas quedaba al final del scroll y se recortaba → "desapareció el resize".
- **🆕 Coords FIJAS de la campaña (constantes en `MissionCatalog`):** el Modo Historia usa puntos fijos en vez
  de relativos al jugador (X=lon, Y=lat). `MISSION1_SPAWN` (19.50102, -99.14421) = entrada al mapa global tras
  el outro = CHECKPOINT de la escolta (MainActivity lo usa en `setStorySpawn`). `ESCOM_FORCEWALK` (19.50500,
  -99.14596, radio 50 m). Los policías de la Misión 2 salen de `MISSION2_POLICE_SPAWN` (19.50488, -99.14569,
  en `WorldMapCampaignPolice`) y la multitud civil de `CROWD_SPAWN` (19.50512, -99.14625). Para reubicar algo,
  cambia la constante (no hardcodees en otra parte).
- **🆕 Reintento de misión = CHECKPOINT, no la posición guardada:** `retryCampaignMission` para la escolta
  (`ESCOLTAR_PRANKEDY`) hace `setStorySpawn(MISSION1_SPAWN)` (no `loadGame`, que restauraba el START en ESCOM y
  por eso "te teleportaba a ESCOM"). Captura el objetivo ANTES de cualquier `loadGame`.
- **🆕 Coche obligado a pie cerca de ESCOM (Misión):** en la física del coche (game loop MIEMBRO), a <=50 m de
  `ESCOM_FORCEWALK` y con objetivo escolta/ingreso, `forceWalkNearEscom` BLOQUEA el avance (gas) y anula la
  velocidad positiva → SOLO reversa, para forzar bajarse y entrar a pie. No quitar el gate del objetivo (si no,
  bloquearía el coche en mundo libre).
- **🆕 Prankedy se SUBE al coche contigo (`prankedyBoarding`):** al abordar un coche con Prankedy ACOMPAÑANTE
  (HIRED), `onInteractButtonPressed` pone `prankedyBoarding=true`; la física del coche NO avanza (speed=0) y
  `runPrankedyTick` pasa `isDriving=false` al `tick` (Prankedy corre a pie hasta ti). Al llegar a <=5 m
  (`PRANKEDY_BOARD_DIST_M`) o si murió, se limpia el flag (se "sube" → se oculta) y el coche ya avanza. El flag
  se limpia también al bajarte. `runPrankedyTick` corre cada tick AUNQUE conduzcas (no gateado por isDriving),
  por eso el abordaje se completa.
- **🆕 Joystick en MODO MANEJO:** `VehicleJoystickController` (dirige izq/der por el eje X, press/release). En
  `WorldMapScreen` la rama de conducción usa joystick si `controlType==JOYSTICK`, si no las flechitas
  (`VehicleDPadController`). Gas/freno siguen en el diamante de acciones.
- **🆕 CONTROL UNIFICADO Xbox a pie Y conduciendo (2026-07-03):** el diamante de conducción ya NO es
  estilo PS4 (`Ps4ActionButtonsController`/`Ps4Button` ELIMINADOS): ahora es
  **`VehicleActionButtonsController`**, que reutiliza el MISMO `ActionButton` Xbox del modo a pie
  (mismas letras/colores/posiciones: Y arriba amarillo · X izquierda azul · B derecha rojo · A abajo
  verde). Mapeo al conducir: **Y = SALIR**, **A = GAS**, **B = FRENO**, **X = freno de mano**.
  No reintroducir símbolos PS (△○✕□): un solo lenguaje de control en todo el juego.
  **🆕 (2026-07-12) El "mantener Y 3 s → menú de teletransporte" se RETIRÓ** (a pie Y conduciendo;
  petición del dueño: el TP tiene su botón propio en el menú Mapa). `yButtonHoldJob` ya no existe —
  NO recrear la pulsación larga de Y. Además, al abrir el menú de Opciones/Mapa la botonera derecha
  se desplaza a la izquierda TAMBIÉN en vertical (antes solo horizontal) para no traslaparse.
- **🆕 Multitud civil de ESCOM (Misión 2) = 50+ desde punto fijo:** `updateEscomCrowd` ahora spawnea desde
  `CROWD_SPAWN` (no la puerta), `CROWD_MAX=55`, intervalo 150 ms; se alejan, se despawnean al salir del fog y se
  reemplazan por nuevos. (Ojo gama baja: son NPCs PERSON; si pesa, baja `CROWD_MAX`.) **🆕 La multitud camina
  HACIA `MISSION2_POLICE_SPAWN`** (~80%, por `id.hashCode()%5`) → multitud y policías van en direcciones OPUESTAS.
- **🆕 Misión 2 (INGRESAR_ESCOM) se cumple con el PROMPT de la puerta:** `checkObjectiveProgress` marca el
  objetivo cumplido EN CUANTO `nearbyCollectible` es un `escom_door_*` (prompt "Presiona X para entrar a la
  ESCOM", ~20 m), sin tener que pegarse ni pulsar X. El X sigue ENTRANDO al interior.
- **🆕 Prankedy entra a la ESCOM LENTO y visible (Misión 2):** `runMission2PrankedyEscape` ahora camina
  (`playerRunning=false`), SIN snap a calles (beeline a la puerta, que está fuera de la vía → ya no "nunca
  llega"), umbral de entrada `MISSION2_PRANKEDY_ENTER_DEG=0.00006` (~6.6 m, casi pegado) y pausa 2.4 s.
- **🆕 Movimiento LIBRE del jugador sobre assets/landmarks (`isOnLandmark`):** `moveCharacter`/
  `moveCharacterByAngle` suspenden el snap a calles si el jugador está SOBRE el footprint de un landmark
  (caja `baseW/H × escala`). **Es SOLO para el jugador**: `isOnLandmark` NO se mete en `isFreeMovementZone`, así
  las calles SIGUEN dibujándose y los NPCs SIGUEN atados a la malla vial. (En zonas ESCOM/ENCB ya era libre.)
- **🆕 NavGraph sin `isForCars`/`isForPeople` → `normalizeNavGraph`:** Gson NO aplica los defaults de Kotlin a
  campos AUSENTES del JSON. `escom_navgraph.json` no trae `isForCars`/`isForPeople` en las `ways` → llegaban
  `false` y los autos del estacionamiento NO casaban con ningún carril (`matchType` en `NpcAiManager`) →
  "no surten efecto". `normalizeNavGraph` (se aplica al cargar en `loadLandmarks` y `spawnDynamicCarInEscom`)
  re-clasifica por convención de id (id<200=autos, id>=200=peatonal) las ways sin clasificar. Mismo gotcha que
  el coalesce de `scaleX/scaleY` en `loadLandmarks`. (Los nodos de slot usan `isParkingSlot`.)

---

## 🆕 `SF_HURT_STATES` NO significa "está siendo golpeado"

Significa **"PUEDE ser golpeado"** — es el conjunto de estados con la hurtbox activa, y por eso
incluye `IDLE`, caminar, agacharse y los seis normales: casi todo lo que se hace de pie. El nombre
viene del `FighterHurtStates` del JS original y engaña a cualquiera que lo lea hoy.

Para "no puedo actuar porque me están pegando" existe **`SF_HITSTUN_STATES`** (los `HURT_*` +
`STUN`), y para la IA el predicado **`cpuIsInterrupted`**, que ya suma aire/derribo/metamorfosis.

**Lo que costó la confusión (1.0.0.16):** la IA preguntaba `me.state in SF_HURT_STATES` como si
fuera "estoy interrumpido" en tres sitios de `StreetFighterCpuAi.kt`. De pie eso es `true` casi
siempre, y los tres devuelven un `SfInput()` **vacío** cuando da `true`. Al llenarse el medidor de
la CPU, `buildCpuInput` corta por `maybeCpuSuperArtInput` **antes que toda la demás lógica**, así
que la CPU dejaba de emitir súper, golpes y movimiento — **para siempre**, porque el medidor solo
se vacía al lanzar la súper. Todo el resto de esa función era código muerto. En el árcade la pelea
se ganaba sola en cuanto la barra rival se llenaba.

**Regla:** antes de escribir `in SF_HURT_STATES`, decide cuál de las dos preguntas estás haciendo.
Si es "¿le entra el golpe?" → `SF_HURT_STATES`. Si es "¿puede actuar?" → `SF_HITSTUN_STATES` /
`cpuIsInterrupted`. Los tests `estar de pie o atacando no cuenta como interrumpido` y
`la CPU se considera interrumpida en hitstun mareo aire y derribo` fijan la diferencia.

---

## 🆕 R8 activado (release minificado) — lo que el optimizador NO puede ver

Desde **1.0.0.16** el release usa `isMinifyEnabled = true` + `isShrinkResources = true` (recomendación de
Play Console "Mejora la memoria y el rendimiento de tu app con la optimización de R8"). Las reglas viven en
`app/proguard-rules.pro` (código) y `app/src/main/res/raw/keep.xml` (recursos).

⚠️ **Un release minificado NO queda validado por navegar la app un rato.** R8 borra lo que no ve, y lo que
no ve son exactamente las referencias que no están en el bytecode. Las dos que ya mordieron en el primer
intento — encontradas leyendo `app/build/outputs/mapping/release/usage.txt` y `resources.txt`, no en
pantalla, porque en pantalla la app arrancaba y navegaba perfecto:

- **Motor HTTP de Ktor → multijugador COMPLETO caído.** `WebSocketManager` y `SfMatchClient` construyen
  `HttpClient { }` sin motor explícito (es `commonMain` de `:shared`, compartido con iOS). En Android eso
  resuelve el motor por `ServiceLoader`, leyendo `META-INF/services/io.ktor.client.HttpClientEngineContainer`
  — una referencia que el bytecode no contiene. R8 se llevó `OkHttpEngineContainer.factory`/`getFactory()` y
  el `getFactory()` de la interfaz: mundo abierto, interiores y peleas 1v1 mueren al conectar. Lo tapa el
  `-keep` de Ktor.
- **Iconos de NPC del mapa.** `NpcType.drawableName` se resuelve con `Resources.getIdentifier(...)`, así que
  para el reductor de recursos `ic_npc_person` e `ic_npc_car` son basura (`is not reachable` en
  `resources.txt`). Personas, coches, policía y zombis desaparecen del mapa SOLO en release. Lo tapa
  `keep.xml`.

**Regla práctica:** si escribes código que resuelve algo por NOMBRE (`getIdentifier`, `ServiceLoader`,
reflexión), agrega la regla EN EL MISMO CAMBIO y explica QUÉ se rompe sin ella — un `-keep` sin justificar
devuelve al AAB el peso que R8 acaba de quitar. Y antes de publicar, lee `usage.txt` / `resources.txt` del
build de release: ahí está lo que R8 borró, que es justo lo que ninguna prueba manual te va a enseñar hasta
que lo reporte un usuario.

Lo que R8 borra y **está bien** que borre (ya revisado): los recursos propios de osmdroid que la app no usa
(`marker_default_focused_base`, `osm_ic_*`, `person`, `navto_small`, la brújula). `marker_default` sí se
conserva, y todos los marcadores llaman `setInfoWindow(null)`, así que no hay ventana de info que dibujar.

---

## 13. PROTOCOLO DE ACTUALIZACIÓN DE DOCS / DOC UPDATE PROTOCOL (obligatorio / mandatory)

**ES:** Esta carpeta (`00`–`09` + docs de trabajo) es la **única fuente de verdad** que se le pasa a un
asistente en vez de todo el código (el README **público** de la raíz es la visión general para humanos).
Solo sirve si se actualiza **en el mismo cambio** que toca el código. Trátala como parte del entregable.

**EN:** This folder (`00`–`09` + working docs) is the **single source of truth** handed to an assistant
instead of the whole codebase (the **public** root README is the human-facing overview). It only works if
updated **in the same change** that touches the code. Treat it as part of the deliverable.

### Checklist (en CADA cambio que altere comportamiento / on EVERY behavior change)

| Si cambiaste… / If you changed… | Actualiza aquí / Update here |
|---|---|
| Archivo/feature nuevo o renombrado | `01` árbol/rutas, `04`/`05` tabla Key files, README árbol, plan §2/§4 |
| Comportamiento de NPCs/routing/cachés/combate/zombis | doc del feature (`03`–`06`), README público en inglés, plan §5 |
| Una convención/regla/gotcha | `09`, plan §6 |
| Algo que antes no funcionaba ya funciona | README "Current Status"→Works, plan §7 (quita de §8) |
| Protocolo de red / tipos de mensaje | `08` tablas, README Multiplayer en inglés, plan §5 |
| Esquema Room (entidad/migración) | `02`, README Tech Stack, plan §6 (DB version) |
| Nuevo build step / env var / puerto | `01`/`08`, README Deploying, plan §9 |
| Versión, ficha, privacidad o envío de iOS | `_SESION_ACTUAL.md`, `APPSTORE_FICHA.md`, `14` §11 y `TRASPASO_CHATGPT_APPSTORE.md` |

### Reglas / rules
- **README.md público en inglés:** por petición expresa del dueño (2026-11-16), la raíz se mantiene íntegramente en inglés; todo cambio user-facing se refleja allí. No recrear una sección española duplicada. Esta regla no cambia la paridad español/inglés de las strings de la app ni el idioma de los docs para IAs.
- "Recent Changes / Cambios Recientes" = log corto: añade arriba, poda lo de >2–3 releases.
- Si un dato vive en varios archivos, cámbialo en todos. **Una contradicción es un bug.**
- Edita líneas existentes antes que añadir; estos docs deben quedar **mínimos-pero-completos**.
- **PRs y tiendas:** todo PR que toque `PolitecnicoOpenWorld/**` lleva `manual-play-upload` (sin ella, al unir se sube un
  AAB a la prueba cerrada de Play); los de iOS llevan además `iOS` e `iOS-Release`, que solo clasifican. Una versión de
  iOS **se envía a Apple desde su rama y el PR se une cuando ya está en revisión** (decisión del dueño, 2026-12-30).

### Definición de "hecho" / Definition of done
El cambio está completo solo cuando: **el código compila/valida** (Android Studio Rebuild; servidores
`node --check server.js`) **y** los tres conjuntos de docs describen la nueva realidad y concuerdan. Si no
puedes actualizar los docs, **la tarea no está terminada — dilo explícitamente.**

---

## 14. 🍏 Por qué se cerraba la app en iPhone y cómo no volver a romperlo (2026-12-30)

Los cierres "a media pelea" que reportaron los jugadores **solo pasaban en iOS**. En Android el mismo código
se dibuja sin quejarse, así que un test verde de Android no dice nada de esto.

### Las causas

| # | Causa | Cómo se ve | Estado | Qué lo vigila |
|---|---|---|---|---|
| 1 | **Bloqueo entre el recolector de Kotlin y Metal** al pasar a segundo plano ([CMP-10231](https://youtrack.jetbrains.com/issue/CMP-10231)). iOS mata la app a los 10 s | Informe `.ips` con `0x8BADF00D`, `scene-update` | ✅ Corregido en la 1.0.1 con `kotlin.native.binary.forceNativeThreadStateForFunctions` en `gradle.properties` | Paso "Guarda contra el bloqueo de Metal" en `pr-quality-gate.yml`; segundo plano en `tools/ios_humo.sh` |
| 2 | **Remates.** El tinte de la víctima entra poco a poco y, unos milisegundos, su alfa se redondea a 0. Skia devuelve entonces un filtro nulo y Skiko lanza `RuntimeException: Can't wrap nullptr` a medio dibujo (CMP-9226 / CMP-10677). Por los tiempos del guion, entre un 12 y un 25 % de probabilidad por remate | `SIGABRT` y `POW-CRASH` en el registro | ✅ Corregido en la 1.0.2: `filtroDeSprite()` en `SfSceneRenderer.kt` | `EscenaDePeleaIosTest` (sin la protección, falla) |
| 3 | **Memoria.** Cada peleador cargaba su atlas entero (hasta 73 MB) y Skia volvía a subirlo a la GPU en cada cuadro. Un 3 contra 3 llegaba a 2 GB; iOS cierra una app hacia 1.4 GB en un iPhone 8 o X | No deja informe de POW: en Ajustes → Privacidad → Análisis sale un `JetsamEvent` | ✅ Corregido en la 1.0.2 (ver abajo). Es la explicación más probable de los cierres sin informe; no hay un `JetsamEvent` que lo confirme | `RecortesRealesIosTest`; tope de memoria en `tools/ios_humo.sh` |
| 4 | `SIGABRT` en `SurfaceMetalRedrawer.draw` tras Práctica → Pausa → Salir → Cambiar personaje | Visto UNA vez (simulador, Debug, 2026-11-21) | 🟡 Sin causa. No se ha repetido | `AutojuegoDePrueba.kt` recorre esa ruta en cada vuelta; si vuelve, `FallosIos.kt` deja la excepción con la marca `POW-CRASH` |

### Un dibujo por cuadro, no un atlas

En iOS (`recortarAtlas = true`) cada peleador se carga así: se decodifica su atlas, se copia **cada cuadro a su
propia imagen, sin el aire transparente**, y el atlas se suelta en el acto (`SfRecortes.kt`, `SfHojasDePelea.kt`).
Skia sube a la GPU solo el cuadro que se ve. En Android todo sigue igual: allí el atlas vive en la GPU.

Probado antes y descartado: empaquetar los cuadros en un atlas más compacto. Gastaba menos RAM, pero la hoja
seguía sin caber en los 256 MB de caché de Skia y se volvía a subir cada cuadro.

| Misma pelea 3 contra 3, simulador iPhone SE, Debug | Antes (`e7bc4006`) | 1.0.2 |
|---|---|---|
| Memoria de la app + GPU, valor habitual | 1382 MB | **436 MB** |
| Memoria de la app + GPU, máximo | 2068 MB | **507 MB** |
| Procesador | 109 % | **31 %** |
| Perfil de poca memoria (iPhone de 2-3 GB), máximo de la app en 15 min y 7 combates | — | **232 MB** |

**iPhones de 2-3 GB** (8, X, XR, SE 2): `lowMemoryDevice` carga a media resolución los ocho peleadores de doble
tamaño (`muestraDelAtlas`). NO activa `lowEndDevice`, que además baja a 30 fps. En un Debug se fuerza con
`-SF_MEMORIA_JUSTA YES`; el simulador siempre dice tener la RAM de la Mac.

### Reglas al tocar el dibujo o las imágenes en iOS

- **Una excepción dentro de un `Canvas` cierra la app.** Nada de `getValue` sobre un mapa de imágenes al dibujar:
  si falta una imagen, se dibuja sin ella.
- **Un color que se desvanece puede llegar a alfa 0.** No lo pases a `ColorFilter.tint` sin comprobarlo.
- **Una imagen que se dibuja se marca con `fijarImagen()`.** Si no, Skia la copia entera en cada cuadro.
- **`liberarImagen()` solo cuando nadie la va a dibujar más.** Es lo único que devuelve la memoria al momento;
  el recolector tarda segundos y no sabe cuánto pesa un mapa de bits.
- **Lo que venga de Foundation (`NSData`…) en un bucle o en segundo plano va dentro de `autoreleasepool`.** Sin él,
  los archivos leídos se quedaban en memoria: 30 MB más por pelea.
- **No subas Compose a 1.12.x por el arreglo de la causa 2:** trae otros fallos en iOS. La 1.13 parece corregir
  también la causa 1; al subir, quitar la línea de `gradle.properties` solo si `ios_humo.sh` sigue pasando.

### Cómo se comprueba

```bash
./gradlew :shared:iosSimulatorArm64Test      # incluye los tests con las hojas y el Skia de verdad
bash tools/ios_humo.sh <UDID de un simulador encendido> <POW.app Debug> <carpeta de evidencia>
```

`ios_humo.sh` abre la app con `-SF_AUTOJUEGO YES`: pelea sola (3 contra 3, IA contra IA con remates, pausa, salir y
volver a entrar) mientras el script la manda a segundo plano. Falla si el proceso muere o cambia, si hay
`POW-CRASH` o `.ips`, si pasa de 700 MB o si no terminan los combates. `MINUTOS=30` para una prueba larga;
`MEMORIA_JUSTA=NO` para el perfil de los iPhone de 4 GB o más.
⚠️ El **AUTOJUEGO del Modo Desarrollador no sirve para esto**: corre acelerado y se salta los remates.

**En GitHub Actions** (`.github/workflows/ios-quality-gate.yml`, en cada PR que toca iOS): esos tests en iOS 18.5, la
app armada con Xcode, y `ios_humo.sh` en un iPhone 8 con iOS 16.4 (el mínimo que promete la tienda) y en un iPhone
XR con iOS 18.5.

**Lo que nada de esto garantiza:** el simulador no cierra apps por memoria ni va a la velocidad de un iPhone
viejo, y el CI compila Debug, no Release. Antes de una versión importante, una pelea 3 contra 3 en un iPhone de
2-4 GB por TestFlight.

### Si llega un cierre nuevo

1. Pide el informe: Ajustes → Privacidad y seguridad → Análisis y mejoras → Datos de análisis → `POW-…` o
   `JetsamEvent-…`. También Xcode → Organizer → Crashes.
2. `0x8BADF00D` → causa 1. `JetsamEvent` con POW como proceso más grande → memoria. `SIGABRT` → busca `POW-CRASH`
   en Consola (o `xcrun simctl spawn <sim> log show --predicate 'process == "POW" AND eventMessage CONTAINS "POW-CRASH"'`).
3. Escribe primero el test que lo reproduce en `shared/src/iosTest`, y después el arreglo.

---

## 🆕 Capa de oclusión (profundidad) + Retroalimentación de botones

### Oclusión / depth y-sort (interiores)
- **Motor de salas (05):** la matriz admite la celda **`'^'` = OBJETO QUE TAPA** (`CollisionMatrix.OCCLUDER`).
  BLOQUEA igual que `'#'` **y** el render dibuja al jugador **detrás** cuando está al norte de la celda y
  **delante** cuando está al sur (y-sort). Se pinta en el Diseñador (pincel **OBJETO**, azul) y se persiste en
  `collision_matrices.json` (formato sin cambios; `'^'` es un carácter más). Render en `ZombieGameScreen`:
  `computeOccluders` agrupa `'^'` contiguas (4-conexo) → Y-base por objeto; una `Canvas` redibuja el trozo del
  fondo sobre el jugador. Solo ocluye al **jugador local**.
- **Interiores simples (06):** `CollisionGrid` usa **valor `2`** (`CollisionGrid.OCCLUDER`) con la misma
  semántica; `InteriorScreenBase` tiene la misma capa (`computeGridOccluders`). `InteriorViewModel.collisionGrid`
  es **público** (solo lectura) para que la vista lea los `2`. Sin diseñador aquí → se autora la grid a mano.
- **✅ RESUELTO (2026-07-10) — paridad de oclusión online:** `server.js` (interiores) ahora bloquea
  `'#'` **y** `'^'` vía el helper `isSolidCell` (lo usan `isBlocked` e `isCellBlocked` → aplica a
  zombis autoritativos, civiles, spawns, flow-field y la validación `PLAYER_CORRECT`). Igual que el
  cliente (`'^'`/`2`). Validado con `node --check`. Requiere REDEPLOY del server de interiores. Ver 08.
- **⚠️ GOTCHA render:** la capa de oclusión va **DESPUÉS del jugador y DENTRO de `!designerMode`**, antes del
  HUD (que se dibuja luego y nunca se tapa). En Modo Diseñador NO se ocluye (ves la matriz cruda).

### Retroalimentación de botones (feedback) — `map_exterior/ui/components/InputFeedback.kt`
- **Compartida por interiores y exterior** (los controles viven en `GameControllers.kt`). Tres canales:
  **VISUAL** (el botón se hunde `scale 0.88` + se aclara al pulsar; el pulgar del joystick se aclara al
  arrastrar), **HÁPTICO** (`View.performHapticFeedback(VIRTUAL_KEY)`, respeta ajustes del sistema, **sin
  permiso VIBRATE**) y **SONIDO** (`AudioManager.playSoundEffect(FX_KEY_CLICK)` a volumen = **SFX de
  Ajustes→Audio**; 0 = mudo; respeta además "sonidos táctiles" del SO, sin assets).
- `rememberInputFeedback()` se crea 1 vez por pantalla; lee el volumen SFX al entrar (como otros ajustes).
  `feedback.tap()` se llama en el **flanco de bajada** de cada botón (`ActionButton`, `DPadButton`,
  `VehicleDpadButton`, joystick). `repeatingClickable` ganó `onPress:(Boolean)` para el resalte/feedback 1×/toque.
- **No** añade un toggle de Ajustes propio: el sonido se controla con el slider **Efectos** (Audio) y la
  vibración con los ajustes hápticos del sistema. (Si se quisiera un toggle dedicado, iría en Ajustes→Interfaz.)

## 🍏 KMP / iOS — lo que compila en Android y NO compila en Kotlin/Native

**Medido en la 1ª compilación real de `:shared` para iOS (Mac, 2026-07-27).** Las Fases 1-4 se
escribieron en Windows, donde los targets iOS ni se configuran: nada de esto se podía ver. Si tocas
`shared/`, estas 4 reglas te ahorran la tarde.

1. **Los DAO de Room en `commonMain` tienen que ser `suspend`.** Room solo admite DAOs bloqueantes
   si el source set es de Android; fuera de ahí KSP corta con *"Only suspend functions are allowed
   in DAOs declared in source sets targeting non-Android platforms"*. Si el llamador es un callback
   síncrono de framework que no puedes volver `suspend`, el `runBlocking` va **en la clase puente
   del lado `:app`**, no en el DAO (ver `TileCache` ↔ `MapTileDao`).
2. **`@Volatile` necesita `import kotlin.concurrent.Volatile` explícito.** En JVM entraba solo por
   el import por defecto `kotlin.jvm.*`, que en Native no existe. En JVM el multiplataforma es un
   typealias del de siempre, así que Android no cambia.
3. **Toda interoperabilidad con Objective-C exige `@OptIn(ExperimentalForeignApi::class)`**, aunque
   la firma que uses sea correcta. El error *"This declaration needs opt-in"* NO significa que la
   API esté mal escrita.
4. **Los nombres de test con backticks NO admiten `(`, `)` ni `,`** en Kotlin/Native (*"Name
   contains illegal characters"*), y en JVM sí. Al escribir tests en `commonTest`, usa ` - ` en vez
   de paréntesis y quita las comas.
5. **🆕 Lo que viene de una CATEGORÍA de ObjC se puede LLAMAR, pero no SOBREESCRIBIR (2026-08-17).**
   Kotlin/Native expone las categorías como **extensiones**, y las extensiones no son
   sobreescribibles. Medido al forzar la orientación en iOS: un `UIViewController` en Kotlin con
   `override val supportedInterfaceOrientations` (y también con `fun`) muere con
   **`'supportedInterfaceOrientations' overrides nothing`**, porque ese miembro vive en la categoría
   `UIViewController (UIViewControllerRotation)`. En cambio
   `setNeedsUpdateOfSupportedInterfaceOrientations()`, de la MISMA categoría, sí se llama — solo
   hay que **importarla explícitamente** (`import platform.UIKit.setNeedsUpdateOf…`), y sin el
   import el error es un simple *"Unresolved reference"* que despista.
   **Regla:** si hay que RESPONDER a UIKit (no solo pedirle algo), esa mitad va en Swift. Ver
   `platform/orientacion/OrientacionIos.kt` + `iosApp/POW/POWApp.swift`.
6. **🆕 Dos métodos de un PROTOCOLO ObjC pueden colapsar en la MISMA firma de Kotlin
   (2026-08-20).** `WKURLSchemeHandler` declara `webView:startURLSchemeTask:` y
   `webView:stopURLSchemeTask:`; en Objective-C son selectores distintos, pero Kotlin/Native los
   ve como dos `webView(WKWebView, WKURLSchemeTaskProtocol)` y corta con **"Conflicting
   overloads"**. La salida NO es renombrar (romperías el selector y el protocolo dejaría de
   cumplirse): es **`@ObjCSignatureOverride`** —de `kotlinx.cinterop`, **no** de `kotlin.native`,
   que es donde se busca primero— en **las dos** implementaciones. Medido en `AssetsWebIos.kt`.
7. **🆕 Los delegados de UIKit son referencias DÉBILES, y en Kotlin eso se traga al recolector
   (2026-08-20).** `webView.navigationDelegate = CargaMapaIos { … }` compila, corre y **el callback
   no llega nunca**: nadie sostiene el objeto y se libera enseguida. En Swift el compilador y el
   ciclo de vida de la vista lo disimulan; aquí no. El delegado tiene que vivir en un `remember`
   (o en un campo). ⚠️ Ojo con la asimetría: `addScriptMessageHandler` **sí** retiene fuerte, así
   que `PuenteJsIos` no necesita nada y `CargaMapaIos` sí — y no hay forma de saberlo mirando el
   código de Kotlin. Ver `MapaMundoIos.kt`.

⚠️ **En `WKWebView`, una llamada JS que se hace UNA SOLA VEZ no puede salir antes de que cargue
el HTML — y la guarda que lo protege es justo la que lo esconde.** `PuenteMapaIos` envuelve todo en
`if (typeof f === 'function')` porque un `ReferenceError` en `WKWebView` **no se ve en ninguna
parte**. Correcto, pero convierte "todavía no" en "nunca" para lo que no se reintenta. Medido el
2026-08-20: el estado inicial se empujaba justo tras `loadHTMLString`, así que se perdían
`updatePlayerMarker` (se recuperaba al primer paso, porque cada paso lo reintenta) y
`updateDestinationPlacingMode(true)` (**no se recuperaba nunca**: el JS solo avisa del toque si el
modo está encendido, lo apaga tras cada toque, y quien lo volvía a encender era el manejador del
toque, que no llegaba a correr). Resultado: el toque en el mapa muerto y la sospecha equivocada de
que el `WKScriptMessageHandler` estaba roto, cuando **nunca llegó a armarse**. La costura es
`CargaMapaIos` (`WKNavigationDelegate.didFinishNavigation`). **Regla: lo que se manda en bucle
puede salir cuando sea; lo que se manda una vez, espera al `didFinish`.**

⚠️ **Un reloj MONÓTONO no puede sustituir a `System.currentTimeMillis()` si la marca CRUZA de
módulo.** Al bajar `NpcAiManager` a `commonMain` (2026-08-15) lo natural era `TimeSource.Monotonic`
—es lo que ya usa `PoliceManager`—, pero ese manager escribe `Npc.fearUntil`/`aggroUntil` y quien
las compara es el `WorldMapViewModel`, que sigue en `:app` con `System.currentTimeMillis()`. Dos
orígenes distintos = un `aggroUntil` de cinco mil contra un `now` de un billón y medio: **todos los
NPCs pierden miedo y agresión al instante**, sin error de compilación y sin test rojo. La costura es
**`ahoraMs()`** (`platform/tiempo/PowReloj.kt`), que usa `kotlin.time.Clock` y da el MISMO valor de
época en las dos plataformas. Regla: mientras quede una sola línea comparando esas marcas con
`System.currentTimeMillis()`, el reloj compartido tiene que ser de época.

⚠️ **`synchronized(x)` desde otro módulo NO excluye al cerrojo interno de las colecciones `Pow*`.**
`pendingDespawns` se drenaba con `synchronized(lista) { toList(); clear() }` desde `:app`. Al pasar
la lista a `PowListaConcurrente`, ese candado sigue COMPILANDO y ya no protege: entre el `toList()`
y el `clear()` cabe un `add` de la IA, y **ese despawn se pierde** — lo cual no se ve en este
cliente, se ve en los OTROS, con un NPC fantasma. Por eso las colecciones concurrentes llevan
operaciones compuestas (`PowListaConcurrente.drenar()`, `PowMapaConcurrente.calcular`): **si
necesitas leer-y-modificar, la operación va DENTRO de la clase**, no en el call-site.

⚠️ **Buscar un símbolo en una klib NO prueba que exista API de Kotlin.** Una klib de Skiko/Compose
lleva dentro la librería nativa entera, así que `strings` encuentra también los símbolos C++ de
Skia. Pasó al escribir `PowImagenReducida.ios.kt` desde Windows: `getScaledDimensions` aparece en
`skiko-iosSimulatorArm64Main-0.144.6.klib`, pero es `SkCodecImageGenerator::getScaledDimensions` en
C++ — el `Codec` de Kotlin solo expone `readPixels`, sin sample size. **Los símbolos de Kotlin son
los que van con firma de Kotlin** (`readPixels(org.jetbrains.skia.Bitmap){}`); los que empiezan por
`__ZN`/`__ZNK` son C++ y no se pueden llamar. Verificado en el Mac el 2026-08-14.

⚠️ **Y la trampa que no es de código: la ABI de las klibs.** Las librerías multiplataforma publican
klibs de Kotlin/Native con una `abi_version` fija, y **no son compatibles hacia adelante**: un
compilador 2.2.10 no puede leer una klib de ABI 2.3.0. Cuando pasa, el mensaje MIENTE — dice
`KLIB resolver: Could not find "...klib"`, como si faltara el fichero, y el fichero está ahí. Para
diagnosticarlo, lee el manifiesto de la klib:

```bash
unzip -p <ruta>.klib default/manifest | grep -E "abi_version|compiler_version"
```

Esto NO se ve en Android (los artefactos JVM son bytecode y no tienen esa puerta), así que una
dependencia puede llevar semanas "funcionando" y romper iOS el día que se compile. Fue el caso de
Ktor 3.5.1 → hubo que bajar a **3.3.3**; el tope de cada librería está anotado en
`gradle/libs.versions.toml`.

⚠️ **El runtime del simulador lo instala XCODE, nunca un DMG a mano.** Si se registra con
`xcrun simctl runtime add` desde un `.dmg` descargado con el navegador, queda en `/private/tmp` con
`com.apple.quarantine` y macOS **no ejecuta código desde ahí**: los tests mueren con
`dyld_sim mmap() of segment failed` + `Abort trap` (exit 134), que no parece un problema de permisos
por ningún lado. La vía buena es `xcodebuild -downloadPlatform iOS` (o Xcode → Settings →
Components); un runtime bien instalado tiene su `Image Path` bajo `/System/Library/AssetsV2/…`, no
bajo `/private/tmp`. Para quitar uno viejo, `xcrun simctl runtime delete <id>` — nunca a mano, que
deja registros huérfanos en CoreSimulator.

### ⚠️ Esta lista es solo de COMPILACIÓN. La otra mitad no compila mal: se ve mal.

Hay una segunda familia de fallos de iOS que **pasa todos los tests y compila sin un warning**, y solo
aparece al abrir el simulador: el idioma que no cambia, la imagen que sale gris porque el asset no
viajó al bundle, el botón bajo la barra de estado. Están en
**[`11_SEPARACION_IOS_ANDROID.md`](11_SEPARACION_IOS_ANDROID.md) §8bis**, con la causa medida de
cada una.

**La regla, corta:** si tocaste cómo se pinta, se carga o suena algo, **ábrelo en el emulador Y en
el simulador**. Compilar no es verificar.

### 🍏 Qué puede enseñar iOS (App Store) — regla del dueño, 2026-11-21

- **iOS ofrece Titulación por Combate** (+ Coleccionables y Ajustes). La tienda distribuye la 1.0.1
  (3) desde el 2026-12-05, con 1v1 por internet (relay de Render) y por Wi-Fi escribiendo la IP del anfitrión; sin
  Bluetooth, sin descubrimiento automático de salas Wi-Fi y sin WebRTC. El mundo abierto, su multijugador, el Modo
  Historia y los zombis siguen en Android.
- **`MODOS_EN_OBRAS_VISIBLES` se queda en `false` en el repo** (`PowModosTest` lo exige). Ningún botón
  "en obras", "próximamente" o que no haga nada puede llegar al menú de iOS (Guideline 2.1).
- **Todo botón compartido que dependa de algo que solo existe en `:app` se gatea con el catálogo de
  `PowModos.kt`**, como `sfDescubrimientoLanDisponible()` para la búsqueda por balizas UDP. Nada de
  `if (esAndroid)` sueltos en la UI.
- Antes de pintar algo nuevo en iOS, compruébalo en el simulador o en un iPhone: compilar no basta.
- **El bundle de la App Store necesita cuatro cosas que Android no** (2026-11-21, PR #189; la cuarta, desde la 1.0.1,
  es `NSLocalNetworkUsageDescription` en `Info.plist` y en `es.lproj`/`en.lproj`, por el 1v1 en Wi-Fi): ícono de
  1024×1024 **sin transparencia** (`iosApp/POW/Assets.xcassets/AppIcon.appiconset/AppIcon-1024.png`),
  manifiesto de privacidad (`iosApp/POW/PrivacyInfo.xcprivacy`) e `ITSAppUsesNonExemptEncryption` en el
  `Info.plist`. Todo uso nuevo en iOS de una API de "razón requerida" (UserDefaults, fechas de archivos,
  tiempo desde el arranque, espacio en disco) se declara en el manifiesto con su razón, o App Store Connect
  rechaza la subida (ITMS-91053). La carpeta `POW/` está sincronizada con el proyecto: lo que se pone ahí
  entra solo al target y al bundle, sin tocar el `.pbxproj` (por eso el `Info.plist` vive fuera).
- **🆕 (2026-11-21, prueba final en la Mac) El manifiesto se mide, no se adivina.** El framework de Kotlin
  es estático y trae dentro SQLite (Room), Skia e ICU: el binario usa `stat/fstat/lstat` (FileTimestamp,
  `C617.1`) y `statfs/fstatfs` (DiskSpace, `E174.1`) aunque nadie los escribió. Antes de subir:
  `bash tools/check_ios_required_reason_apis.sh <POW.app de Release>` (sale 1 si falta una categoría).
- **🆕 Nada de "en desarrollo" ni de herramientas de QA en la build de la tienda.** El Modo Desarrollador
  solo existe en binarios Debug de iOS (`modoDesarrolladorDisponible()`; Release = Archive/TestFlight/App
  Store) y la leyenda ALPHA y el "recompensas próximamente" se ocultan en iOS
  (`avisosDeDesarrolloVisibles()`). Ambas reglas viven en `PowModos.kt`, con test en `PowModosTest`.
- **🆕 iPad:** `UIRequiresFullScreen = true` en el `Info.plist`. Sin eso iPadOS ignora el bloqueo de
  orientación y Titulación por Combate se queda en vertical (escenario recortado).
- **🆕 (2026-11-22) Una política de privacidad por tienda, todas en `gh-pages`.** Google Play:
  `policy_en_es.html` y `account-deletion.html` (**no se tocan**; Android enlaza la suya desde Ajustes →
  Cuenta). App Store: `policy_ios_en_es.html`, que iOS abre desde Ajustes → **Privacidad**
  (`POLITICA_PRIVACIDAD_IOS_URL`; la Guideline 5.1.1(i) pide el enlace en la ficha y dentro de la app).
  `gh-pages` está protegida por un ruleset (sin borrar ni forzar; cambios solo por PR con 2 aprobaciones
  + code owner): una página nueva es un **archivo nuevo** en una rama hecha desde `origin/gh-pages` y un
  PR a `gh-pages`, nunca una edición de las de Play. Pages publica una sola rama: otra rama no saldría.
  En la Mac (sin credenciales de git) se hace desde la web de GitHub: *Add file* en `gh-pages` → rama
  nueva + PR; para unirlo hace falta el bypass del dueño, y solo con su permiso (PR #190, 2026-11-28).
- **🆕 (2026-11-28) Peleadores que iOS no enseña: `peleadoresOcultosEn()` en `PowModos.kt`** (hoy, los dos
  paramédicos: su arte lleva el emblema y el nombre de la Cruz Roja). Toda lista de peleadores que llegue
  a la UI pasa por `SfArcadeLadder.participantes()` o `seEnsenaEn()`, nunca por `SfFighterId.entries` ni
  `ALL_PARTICIPANTS` a secas. La escalera del Arcade se arma con `plataforma`: en iOS tiene 20 peleas (21 en Android).

### 🍏 Trampas medidas en la prueba final de iOS (2026-11-21/22)

1. **`linkReleaseFramework*` con el heap por defecto de Gradle (2 GB) muere con `OutOfMemoryError`.**
   Pásale `'-Dorg.gradle.jvmargs=-Xmx6g -Dfile.encoding=UTF-8'` en esa invocación (como el CI de Android
   con `-Xmx4g`); no hace falta subir `gradle.properties` para todos.
2. **Compose Resources no desescapa `%%`.** Solo sustituye `%1$d`/`%1$s`; un `%%` sale tal cual en
   pantalla ("Zoom: 400%%"). Para un `%` literal escribe un solo `%`.
3. **`NSLog("%@", textoKotlin)` revienta en Kotlin/Native** (SIGSEGV): los argumentos variádicos no
   convierten un `String` de Kotlin en `NSString` y NSLog lee el texto como puntero. Pasa el texto como
   formato con los `%` escapados (ver `platform/log/FallosIos.kt`).
4. **(2026-11-22) Texto que no sale de Compose Resources = texto que no se traduce solo.** El modo
   pelea saca combos, tutorial, remates y subtítulos de sus **datos** con
   `StreetFighterEnvironment.languageTag`, cuyo valor por defecto es "es": el entorno de iOS no lo
   sobrescribía y la app en inglés mezclaba idiomas. Ahora usa `idiomaDelJuego()` (misma regla que los
   recursos). Lo mismo pasaba con etiquetas escritas a mano en Kotlin ("CARGANDO", los pasos de combo):
   si un texto visible no es un `stringResource`, necesita su rama en inglés y su test.
5. **(2026-11-22) Xcode no reconstruye el framework de Kotlin, ni en Debug ni al archivar (Release).** Antes de
   archivar, corre `:shared:linkReleaseFrameworkIosArm64` y `:shared:assembleIosSimulatorArm64MainResources` (los textos
   se copian siempre del destino de simulador). El Debug enlaza lo que haya en
   `shared/build/bin/iosSimulatorArm64/debugFramework`: sin `./gradlew :shared:linkDebugFrameworkIosSimulatorArm64`
   antes, la app sale con el código viejo y los assets nuevos (que sí copia la fase de Xcode). Antes de
   probar un cambio en el simulador, comprobar con `nm …/POW.debug.dylib | grep <función nueva>`.

### Mundo 3D: siete trampas (2026-12-31)

Detalle en `MUNDO/09_MUNDO_3D.md`.

1. **Las velocidades del mapa 2D no son reales** (el coche equivale a unos 200 km/h). En 3D todo lo que se mueve por grados se
   multiplica por su escala (`pasoNpc`, `ESCALA_A_PIE`, `ESCALA_PATRULLA`). Un personaje nuevo sin escala cruza la calle como cohete.
2. **El sur es +z** y el rumbo crece hacia el este. `playerMoveAngle` sigue siendo ángulo matemático (0 = este, antihorario).
3. **Nada del 3D se carga fuera del mundo.** El juego corre desde el menú; la compuerta es `Estado3d.abierto`.
4. **Los choques del 3D llevan prefijo** (`Mundo3d.PREFIJO`) dentro de `exteriorCollisions` y se retiran al cambiar de mapa.
5. **El hilo de OpenGL solo lee.** Nunca escribe en `WorldMapState` ni usa colecciones que otro hilo esté cambiando.
6. **Un vértice de 16 bytes no admite más datos.** `w` ya lleva la clase (ventana, luz, hojas) o el hueso; no reutilizarlo.
7. **El Kotlin de los sombreadores y el del visor de PC deben coincidir:** tras tocarlos, `node tools/mundo3d/visor/generar.mjs`.

### Excluir de un cupo exige un tope propio (2026-11-16)
Si un tipo de NPC se excluye de `maxActiveNpcs`/`maxTotalNpcs` (como los `CAMPUS_PED_*` o los estacionados), debe tener SU PROPIO tope y su recorte: sin él, la condición de spawn `... < maxTotalNpcs` pasa siempre y se acumulan sin límite (llegaron a ~200 y hundieron el WebView, 1 GB de RAM). Ver `domain/models/ai/CampusPedestrianCap.kt` y `MUNDO/04_MAP_EXTERIOR.md`.

### Todo actor que se mueve en línea recta debe pasar por la colisión estática (2026-11-16)
Un NPC que "va directo" al objetivo (perseguir, huir, esquivar, escoltar, guion de misión o evento) atraviesa los edificios de OSM si su posición no pasa por `resolveNpcPath`/`resolveCirclePath` (ver `NpcStaticCollision.kt`, `collided`). Los datos de rutas dibujadas a mano (navGraph) también pueden cruzar edificios: filtrar vías y puntos de aparición con `walkableLocalWays`/`localNodeFree`. Y nunca poner `speed = 0.0` como respuesta a un bloqueo: el NPC queda congelado para siempre.

### Las coordenadas de la imagen del campus NO se convierten con `toGlobalGeoPoint` tal cual (2026-11-16)
La imagen se dibuja con la rotación contraria a `Landmark.toGlobalGeoPoint`; las vías del navGraph están en el sistema de `toGlobalGeoPoint`. Para pasar píxeles de la imagen a lat/lon usa `-rotationAngle` (ver `tools/escom_art_footprints/art_to_footprints.py` y `MUNDO/04_MAP_EXTERIOR.md`). Valida siempre superponiendo el resultado sobre el mapa y comparando con el navGraph (debe quedar fuera de los techos).
