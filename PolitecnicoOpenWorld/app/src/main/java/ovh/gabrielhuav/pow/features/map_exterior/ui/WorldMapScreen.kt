package ovh.gabrielhuav.pow.features.map_exterior.ui

// REFACTOR: funciones del VM extraídas a parciales (WorldMapProviders/Designer) →
// ahora son extensiones y requieren import explícito desde el paquete ui.
// Editor del Debug Interiores: seleccionar herramienta / deshacer / limpiar / exportar (extensiones del VM).
// REFACTOR: zoom/cámara extraídos a WorldMapCameraUi.kt (extensiones) → import explícito.
// REFACTOR: skin extraído a WorldMapSettings.kt (extensiones) → import explícito.
// REFACTOR: extensiones del VM extraídas (teleport/puerta ESCOM) → import explícito.
import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.webkit.WebView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Architecture
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import org.osmdroid.views.MapView
import ovh.gabrielhuav.pow.domain.models.campaign.side.SideMissions
import ovh.gabrielhuav.pow.domain.models.map.TeleportCatalog
import ovh.gabrielhuav.pow.features.map_exterior.ui.components.AssetPickerDialog
import ovh.gabrielhuav.pow.features.map_exterior.ui.components.CoordsWidget
import ovh.gabrielhuav.pow.features.map_exterior.ui.components.DesignerPanel
import ovh.gabrielhuav.pow.features.map_exterior.ui.components.ObjectivesWidget
import ovh.gabrielhuav.pow.features.map_exterior.ui.components.OptionMenuGroup
import ovh.gabrielhuav.pow.features.map_exterior.ui.components.OptionMenuItem
import ovh.gabrielhuav.pow.features.map_exterior.ui.components.OptionsMenu
import ovh.gabrielhuav.pow.features.map_exterior.ui.components.PlayerCharacter
import ovh.gabrielhuav.pow.features.map_exterior.util.stationMatchesQuery
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.DebugEditTool
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.MapProvider
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.WorldMapViewModel
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.addLandmarkAtPlayer
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.buyStreetFood
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.closeDoorMenu
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.closeStreetFoodMenu
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.onExteriorTutorialClosed
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.performDoorAction
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.cancelPendingProvider
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.centerOnPlayer
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.clearDebugEdits
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.clearPendingInteriorDestination
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.clearPendingZombieMinigame
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.commitDebugStroke
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.commitMapProvider
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.deleteSelectedLandmark
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.exportDebugEditsToUri
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.exportLandmarksToUri
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.importDebugEditsFromUri
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.importLandmarksFromUri
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.loadLandmarks
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.moveSelectedLandmark
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.prepareMapForEntry
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.refreshSkin
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.rotateSelectedLandmark
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.saveSelectedLandmark
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.scaleXSelectedLandmark
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.scaleYSelectedLandmark
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.selectLandmark
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.selectSkin
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.setDebugEditTool
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.showAssetPicker
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.lugar3d
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.showInitialHealthBar
import ovh.gabrielhuav.pow.features.map_exterior.world3d.BOTON_HUD
import ovh.gabrielhuav.pow.features.map_exterior.world3d.ORILLA_TOQUE
import ovh.gabrielhuav.pow.features.map_exterior.world3d.ALTO_BLOQUE_MAPA
import ovh.gabrielhuav.pow.features.map_exterior.world3d.altoObjetivo3d
import ovh.gabrielhuav.pow.features.map_exterior.world3d.Hud3d
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.spawnDynamicCarInEscom
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.teleportTo
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.teleportToMetroStation
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.teleportToMetrobusStation
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.toggleCampaignRouteNpcsDebug
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.toggleDesignerMode
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.toggleGlobalZombieMode
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.setCampusFootprints
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.toggleInteriorDebugOverlay
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.toggleMissionLog
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.togglePrankedy
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.toggleSkinSelector
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.toggleTeleportMenu
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.undoLastDebugShape
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.zoomToPlayer
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import ovh.gabrielhuav.pow.ui.components.IconoPow
import ovh.gabrielhuav.pow.ui.components.TextoConIcono
import ovh.gabrielhuav.pow.ui.components.avisaToque
import ovh.gabrielhuav.pow.ui.components.botonOscuro
import ovh.gabrielhuav.pow.ui.components.letraTenue

// ─── CULLING DE NPCs POR DISTANCIA ──────────────────────────────────────────
// Los NPC siguen viviendo en memoria/simulación; solo dibujamos los que caen
// dentro del viewport visible. El radio escala con el zoom (metros por pixel),
// así nunca se ocultan NPCs que de verdad están en pantalla.
// FIX "veo NPCs fuera del fog of war": el margen era +15 m sobre el radio de
// neblina (70 m), así que los civiles se dibujaban hasta 85 m, fuera de la zona
// despejada. A 0 m el culling de sprites coincide EXACTO con el borde del fog
// (los 3 renderers usan npcVisionRadiusMeters). La policía fuera del fog sigue
// mostrándose como waypoint 🚓 (handoff limpio en 70 m) y Prankedy aparte.
internal const val NPC_CULL_MARGIN_M = 0.0

// ══════════════════════════════════════════════════════════════════════════
//  RADIO DE VISIÓN (neblina). ⬅️  CAMBIA ESTE VALOR PARA VER MÁS O MENOS.
//  Está en METROS REALES, por eso NO cambia al hacer zoom: siempre ves la misma
//  distancia alrededor del jugador. Súbelo para ver más lejos, bájalo para menos.
internal const val NPC_FOG_VISION_METERS = 70.0
private const val FOG_DRIVING_FACTOR = 1.5
private const val FOG_DRIVING_MAX_FRACTION = 0.58f
private const val DAY_FOG_STRENGTH = 0.4f
private val MEDKIT_POINT = ovh.gabrielhuav.pow.domain.models.geo.GeoPoint(SideMissions.S1_PICKUP_LAT, SideMissions.S1_PICKUP_LON)
// ══════════════════════════════════════════════════════════════════════════

/** Radio de culling de NPCs: fijo en metros, independiente del zoom. */
internal fun npcVisionRadiusMeters(): Double = NPC_FOG_VISION_METERS + NPC_CULL_MARGIN_M

/** Metros por pixel del mapa a un zoom/latitud dados (proyección Web Mercator). */
internal fun metersPerPixel(zoom: Double, latDeg: Double): Double =
    156543.03392 * cos(Math.toRadians(latDeg)) / 2.0.pow(zoom)

/** ¿El NPC está dentro del radio del jugador? (aprox. plana, suficiente a esta escala). */
internal fun npcWithinRadius(
    npcLat: Double, npcLon: Double, centerLat: Double, centerLon: Double, radiusM: Double
): Boolean {
    val dLat = (npcLat - centerLat) * 111_320.0
    val dLon = (npcLon - centerLon) * 111_320.0 * cos(Math.toRadians(centerLat))
    return dLat * dLat + dLon * dLon <= radiusM * radiusM
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WorldMapScreen(
    context: Context,
    // ETAPA 4 (Hilt): en runtime el VM se pasa Activity-scoped desde AppNavGraph (SOBREVIVE a la
    // navegación). Este default (hiltViewModel) es solo un fallback para previews/usos sin el arg.
    viewModel: WorldMapViewModel = androidx.hilt.navigation.compose.hiltViewModel(),
    onNavigateToMainMenu: () -> Unit = {},
    onNavigateToSettings: () -> Unit,
    onNavigateToInterior: (String) -> Unit = {},
    onRequestSaveGame: () -> Unit = {},
    // MODO HISTORIA: reintentar la misión fallida sin volver al menú (recarga el slot activo).
    onRetryMission: () -> Unit = {}
) {
    val uiState by viewModel.estadoDePantalla()
    // Modo Desarrollador: si está APAGADO se ocultan los botones de prueba del menú de Opciones
    // (Teletransportarse, Diseñador/Debug, Activar Apocalipsis, Desactivar Prankedy). Se lee al entrar.
    val devModeContext = androidx.compose.ui.platform.LocalContext.current
    val developerMode = remember { ovh.gabrielhuav.pow.data.repository.SettingsRepository(devModeContext).getDeveloperMode() }
    val roadNetwork by viewModel.roadNetworkFlow.collectAsState()
    val escomItems by viewModel.escomItems.collectAsState()
    val allCollectibles = uiState.activeCollectibles + escomItems
    val base64Cache = remember { mutableStateMapOf<String, String>() }
    val widthCache = remember { mutableStateMapOf<String, Float>() }
    val heightCache = remember { mutableStateMapOf<String, Float>() }
    // OPT memoria gama baja (≤2 GB): esta caché de drawables (NPCs, patrullas, balas,
    // collectibles…) se indexa por FIRMA VISUAL (incluye salud/zoom/frame), así que en
    // sesiones largas crecía SIN LÍMITE y podía agotar la RAM (OOM). La acotamos con un
    // LRU por orden de acceso (mismo patrón que googleMapsIconCache): al pasar el tope se
    // descarta la entrada más vieja; si vuelve a hacer falta se regenera (idéntico en
    // pantalla). Sigue siendo un MutableMap, así que getOrPut/iterator no cambian.
    val nativeDrawableCache = remember {
        object : java.util.LinkedHashMap<String, android.graphics.drawable.Drawable>(128, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, android.graphics.drawable.Drawable>?): Boolean {
                return size > 384
            }
        }
    }
    val registeredWebImages = remember { mutableSetOf<String>() }
    val googleMapsIconCache = remember {
        object : java.util.LinkedHashMap<String, com.google.android.gms.maps.model.BitmapDescriptor>(150, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, com.google.android.gms.maps.model.BitmapDescriptor>?): Boolean {
                return size > 2000
            }
        }
    }
    val coroutineScope = rememberCoroutineScope()
    // REFACTOR: `yButtonHoldJob` se movió a WorldMapControls.kt (la pulsación larga de Y
    // vive ahora junto a los controles).

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let { viewModel.exportLandmarksToUri(context, it) }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { viewModel.importLandmarksFromUri(context, it) }
    }
    // Editor del Debug Interiores: exportar/importar la geometría editada (colisiones + caminos).
    val collisionsExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let { viewModel.exportDebugEditsToUri(context, it) }
    }
    val collisionsImportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { viewModel.importDebugEditsFromUri(context, it) }
    }

    // ── Diseñador de RUTAS/ESTACIONAMIENTOS: estado reactivo + export a archivo .json (SAF) ──
    // Reemplaza el viejo flujo por Logcat (`WorldMapViewModel.debugPlayerLocalCoordinates`). El cálculo
    // GPS→local lo hace el caso de uso PURO `CalculateLocalCoordinatesUseCase`. Mismo patrón de launcher
    // que el export de landmarks (arriba). `remember` lo mantiene a través de recomposiciones.
    val designerViewModel = remember { ovh.gabrielhuav.pow.features.map_exterior.viewmodel.DesignerViewModel() }
    val designerState by designerViewModel.state.collectAsState()
    val routeExportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let { u ->
            try {
                context.contentResolver.openOutputStream(u)?.use { os ->
                    os.write(designerViewModel.serializeNodesToJson().toByteArray())
                }
                android.widget.Toast.makeText(context, "Ruta exportada", android.widget.Toast.LENGTH_SHORT).show()
                designerViewModel.startNewLane()   // listo para el siguiente carril
                viewModel.clearRouteBreadcrumbs()  // limpia las migas visuales del mapa
            } catch (e: Exception) {
                android.widget.Toast.makeText(context, "Error al exportar la ruta", android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }

    val landmarkBitmapCache = remember { mutableMapOf<String, android.graphics.Bitmap?>() }
    // (hasTriggeredNativePan vivía aquí sin uso: el estado real está en NativeOsmMap. Eliminado.)

    // Nuevos estados para las interacciones del Diseñador
    var showDesignerHint by remember { mutableStateOf(false) }
    var showExitDesignerConfirm by remember { mutableStateOf(false) }
    var originalLandmarkState by remember { mutableStateOf<ovh.gabrielhuav.pow.domain.models.map.Landmark?>(null) }

    // Efecto para controlar la leyenda efímera de 3 segundos
    LaunchedEffect(uiState.isDesignerMode) {
        if (uiState.isDesignerMode) {
            showDesignerHint = true
            delay(3000)
            showDesignerHint = false
        }
    }

    // Captura del snapshot del landmark seleccionado para revertir de forma precisa
    LaunchedEffect(uiState.selectedLandmarkId) {
        val currentId = uiState.selectedLandmarkId
        if (currentId != null) {
            originalLandmarkState = uiState.landmarks.find { it.id == currentId }
        } else {
            originalLandmarkState = null
        }
    }

    LaunchedEffect(Unit) {
        viewModel.loadLandmarks(context)
        viewModel.showInitialHealthBar()
    }

    //Configuración de ciclo de vida de la skin
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                viewModel.refreshSkin()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // El game loop del mapa global es Activity-scoped y NO se detiene al entrar a un interior; por eso
    // su bloque de audio (stopWalk cada tick con el jugador exterior quieto) PISABA el sonido de pasos de
    // los interiores. Marcamos cuándo el mapa global está en primer plano (gatea ese audio en el VM) y
    // PARAMOS sus sonidos al salir del mapa, para que el interior gestione el suyo sin interferencia.
    DisposableEffect(Unit) {
        viewModel.worldMapForeground = true
        onDispose {
            viewModel.worldMapForeground = false
            viewModel.promptQueue.clear()   // t35: los avisos en espera no reaparecen al volver de un interior
            viewModel.soundManager.stopWalk()
            viewModel.soundManager.stopRun()
            viewModel.soundManager.stopCar()
        }
    }

    // Cuando el video de carga termina y hay un destino pendiente, navegar.
    // Si la interacción fue con la mano (pendingZombieMinigame), vamos al minijuego
    // de zombis (que arranca en el lobby/croquis). Si no, al interior normal.
    LaunchedEffect(uiState.showZombiVideo, uiState.pendingInteriorDestination) {
        val target = uiState.pendingInteriorDestination
        if (target != null && !uiState.showZombiVideo) {
            viewModel.clearPendingInteriorDestination()
            if (viewModel.pendingZombieMinigame) {
                viewModel.clearPendingZombieMinigame()
                onNavigateToInterior("interiores_zombies")
            } else {
                onNavigateToInterior(target.routeName)
            }
        }
    }

    var currentFps by remember { mutableIntStateOf(0) }
    if (uiState.showFpsWidget) {
        LaunchedEffect(Unit) {
            var frameCount = 0
            var lastTime = System.currentTimeMillis()
            while (true) {
                withFrameNanos {
                    frameCount++
                    val currentTime = System.currentTimeMillis()
                    if (currentTime - lastTime >= 1000) {
                        // En 3D lo que importa es el ritmo del hilo de dibujo, no el de la interfaz.
                        currentFps = if (uiState.mapProvider == MapProvider.WORLD_3D) viewModel.motor3d.fps else frameCount
                        frameCount = 0
                        lastTime = currentTime
                    }
                }
            }
        }
    }

    val tileCache = viewModel.tileCache
    val cachingClient = remember(tileCache) {
        CachingWebViewClient(
            tileCache          = tileCache,
            getCurrentProvider = { viewModel.uiState.value.mapProvider },
            onTileServed       = { fromCache -> viewModel.notifyTileSource(fromCache) }
        )
    }
    val webViewRef = remember { mutableStateOf<WebView?>(null) }
    // OPT gama baja: última lista de NPCs enviada al WebView. Solo reenviamos al JS
    // cuando la lista cambia (~10 Hz), no en cada recomposición por moverse el jugador.
    val lastWebNpcHolder = remember { arrayOfNulls<List<ovh.gabrielhuav.pow.domain.models.map.Npc>>(1) }
    // OPT FPS web (ahora proveedor por defecto): la lista de landmarks solo cambia al
    // editarlos/cargarlos, pero su JSON se serializaba y enviaba al WebView en CADA frame.
    // Guardamos la última referencia para reenviar updateLandmarks solo cuando cambie.
    val lastWebLandmarkHolder = remember { arrayOfNulls<List<ovh.gabrielhuav.pow.domain.models.map.Landmark>>(1) }
    // Heartbeat: re-enviar landmarks al WebView cada ~45 frames por si el primer envío
    // (al cambiar la lista) llegó antes de que el HTML definiera updateLandmarks.
    val webLmTick = remember { intArrayOf(0) }
    // Si en el frame anterior se enviaron waypoints de patrulla al WebView, para poder
    // limpiarlos al dejar de estar buscado sin spamear updatePolice cuando no hay policías.
    val lastWebPoliceHolder = remember { booleanArrayOf(false) }
    val lastWebZombieHolder = remember { booleanArrayOf(false) }
    // 🚇 Estaciones de metro (estáticas): se reenvían al WebView solo al cambiar la lista
    // (+ heartbeat), como los landmarks. El icono se carga del asset TRANSIT/METRO/icon.webp.
    val lastWebMetroHolder = remember { arrayOfNulls<List<ovh.gabrielhuav.pow.domain.models.map.MetroStation>>(1) }
    val webMetroTick = remember { intArrayOf(0) }
    val lastWebMetrobusHolder = remember { arrayOfNulls<List<ovh.gabrielhuav.pow.domain.models.map.MetrobusStation>>(1) }
    val webMetrobusTick = remember { intArrayOf(0) }
    // Debug Interiores (web): solo reenviamos el navGraph al WebView cuando cambia el
    // estado del overlay o la lista de landmarks (no por frame).
    val lastWebIpOn = remember { booleanArrayOf(false) }
    val lastWebIpLm = remember { arrayOfNulls<List<ovh.gabrielhuav.pow.domain.models.map.Landmark>>(1) }
    val lastWebIpColl = remember { arrayOfNulls<ovh.gabrielhuav.pow.domain.models.map.ExteriorCollisionsConfig>(1) }
    val lastPlayerVisualDebug = remember { arrayOfNulls<String>(1) }
    val nativeMapRef = remember { mutableStateOf<MapView?>(null) }

    // ─── ESTADO DEL MENÚ DE OPCIONES (con submenús anidados) ──────────────────
    var optionsExpanded by remember { mutableStateOf(false) }
    var optionsOpenGroup by remember { mutableStateOf<String?>(null) }
    var showExitConfirmDialog by remember { mutableStateOf(false) }
    // NOTA: el menú de Opciones in-game NO cambia la orientación (el juego va SIEMPRE en
    // horizontal). Solo los menús de RUTA (Ajustes, etc.) permiten rotar — lo gestiona
    // MainActivity por destino de navegación. Ver 09.

    LaunchedEffect(uiState.isUserPanningMap) {
        if (!uiState.isUserPanningMap) {
            webViewRef.value?.evaluateJavascript("if(typeof exitExplorationMode==='function')exitExplorationMode();", null)
        } else {
            // Al arrastrar el mapa, abrir el menú directamente en el submenú "Mapa"
            // (zoom, centrar, waypoint…). El acordeón cierra cualquier otro submenú.
            optionsExpanded = true
            optionsOpenGroup = "mapa"
        }
    }

    Box(modifier = Modifier
        .fillMaxSize()
        .background(Color(0xFF0D0D11))
        .systemBarsPadding()) {

        // ─── GATE DE CARGA: no se entra hasta tener ubicación, calles Y mapa ─────
        // Cuando hay ubicación y calles, se descarga el mapa del proveedor actual.
        LaunchedEffect(uiState.currentLocation != null, uiState.isRoadNetworkReady) {
            if (uiState.currentLocation != null && uiState.isRoadNetworkReady) {
                viewModel.prepareMapForEntry()
            }
        }
        // El mundo NO se revela hasta que la ESCENA esté REALMENTE lista: tiles + calles + el/los
        // landmark(s) cercano(s) DECODIFICADO(S) (p. ej. la ENTRADA de la ESCOM) + NPCs/coches ya
        // sembrados. Así la pantalla de carga dura lo necesario (más en gama baja) y no se entra
        // "en blanco" ni sin coches/NPCs.
        // Si el mundo YA estaba cargado (volver de Ajustes/menú SIN teleport), el gate arranca en
        // true: el WorldMapViewModel es Activity-scoped y conserva isMapReady/npcsWarmedUp (el game
        // loop nunca se detuvo), así que NO hay que re-mostrar la pantalla de carga → regreso INSTANTÁNEO.
        // Arranca en false solo en la PRIMERA carga o tras un teleport (que pone isMapReady=false, abajo).
        var sceneReady by remember { mutableStateOf(uiState.isMapReady && uiState.npcsWarmedUp) }
        // Reinicia el gate en cada (re)carga REAL del mundo (teleport, salir de una estación): cuando
        // isMapReady vuelve a false. Volver de Ajustes NO toca isMapReady → no reinicia el gate.
        LaunchedEffect(uiState.isMapReady) { if (!uiState.isMapReady) sceneReady = false }
        // SONDEO: con tiles+calles listos, decodifica los assets de landmarks cercanos y espera a
        // que (1) los landmarks cercanos, si hay, estén decodificados (WorldEntryGate), y (2) ya haya
        // NPCs/coches sembrados. Timeout de seguridad de 30 s para no atascar JAMÁS la carga.
        LaunchedEffect(uiState.isMapReady, uiState.isRoadNetworkReady) {
            if (!uiState.isMapReady || !uiState.isRoadNetworkReady) return@LaunchedEffect
            val start = System.currentTimeMillis()
            var lastLog = 0L
            while (isActive) {
                val loc = uiState.currentLocation
                if (loc != null) {
                    // El mundo 3D no pinta esas imágenes: no hay nada que esperar.
                    val nearby = if (uiState.mapProvider == MapProvider.WORLD_3D) emptyList()
                        else ovh.gabrielhuav.pow.domain.models.map.WorldEntryGate.nearby(uiState.landmarks, loc.latitude, loc.longitude)
                    // Decodifica (una vez) los assets de landmarks que falten en la caché.
                    for (lm in nearby) {
                        if (landmarkBitmapCache.containsKey(lm.assetPath)) continue
                        val bmp = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                            try {
                                context.assets.open(lm.assetPath).use { st ->
                                    val o = android.graphics.BitmapFactory.Options().apply { inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888 }
                                    android.graphics.BitmapFactory.decodeStream(st, null, o)
                                }
                            } catch (e: Exception) { null }
                        }
                        landmarkBitmapCache[lm.assetPath] = bmp
                    }
                    // (1) Lista de landmarks cargada y los cercanos decodificados (puede no haber ninguno). (2) Ya hay NPCs/coches.
                    val landmarksOk = ovh.gabrielhuav.pow.domain.models.map.WorldEntryGate
                        .landmarksReady(uiState.landmarks, nearby) { landmarkBitmapCache.containsKey(it) }
                    val npcsOk = uiState.npcs.isNotEmpty()
                    // DIAGNÓSTICO (POW_DBG, cada ~1 s): qué está pendiente para soltar la carga.
                    val nowLog = System.currentTimeMillis()
                    if (nowLog - lastLog > 1000L) {
                        lastLog = nowLog
                        android.util.Log.d("POW_DBG",
                            "gate: nearbyLm=${nearby.size} lmDecoded=${nearby.count { landmarkBitmapCache.containsKey(it.assetPath) }} " +
                            "npcs=${uiState.npcs.size} mapReady=${uiState.isMapReady} roadsReady=${uiState.isRoadNetworkReady} " +
                            "t=${(nowLog - start) / 1000}s")
                    }
                    if (landmarksOk && npcsOk) {
                        android.util.Log.d("POW_DBG", "gate: LISTO (landmarks+NPCs) en ${(System.currentTimeMillis() - start) / 1000}s")
                        sceneReady = true; break
                    }
                }
                // Timeout de seguridad: nunca dejar al jugador atrapado en la carga. Generoso (30 s)
                // para gama baja: que dé tiempo a sembrar NPCs/coches y decodificar landmarks.
                if (System.currentTimeMillis() - start > 30000L) {
                    android.util.Log.w("POW_DBG", "gate: TIMEOUT 30s — se entra aunque falten assets (npcs=${uiState.npcs.size})")
                    sceneReady = true; break
                }
                kotlinx.coroutines.delay(200)
            }
        }
        val worldReady = !uiState.isLoadingLocation && uiState.isRoadNetworkReady &&
            uiState.isMapReady && uiState.npcsWarmedUp && sceneReady
        if (!worldReady) {
            val tipTeleport = androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_tip_teleport)
            val tipDesigner = androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_tip_designer)
            val tipWanted = androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_tip_wanted)
            val tipShine = androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_tip_shine)
            val tipCarjack = androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_tip_carjack)

            val tips = listOf(
                tipTeleport,
                tipCarjack,
                tipDesigner,
                tipWanted,
                tipShine
            )
            var currentTipIndex by remember { mutableIntStateOf(0) }

            LaunchedEffect(Unit) {
                while(isActive) {
                    kotlinx.coroutines.delay(3500)
                    currentTipIndex = (currentTipIndex + 1) % tips.size
                }
            }

            // Progreso compuesto: ubicación → calles → tiles del mapa → NPCs/edificios.
            val progress = when {
                uiState.isLoadingLocation -> 0.05f
                !uiState.isRoadNetworkReady -> 0.25f
                !uiState.isMapReady -> 0.35f + 0.55f * uiState.mapLoadProgress
                else -> 0.92f // mapa listo: sembrando NPCs y edificios
            }.coerceIn(0f, 1f)
            val statusText = when {
                uiState.isLoadingLocation -> androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_getting_location)
                !uiState.isRoadNetworkReady -> androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_loading_streets)
                !uiState.isMapReady -> androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_downloading_map)
                else -> androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_placing_npcs_buildings)
            }
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CircularProgressIndicator(color = Color(0xFFD4AF37))
                Spacer(Modifier.height(16.dp))
                Text(
                    "${(progress * 100).toInt()}%",
                    color = Color(0xFFD4AF37),
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    statusText,
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_preparing_world),
                    color = Color(0xFFAAAAAA),
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(24.dp))
                Text(
                    text = androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_tip_format, tips[currentTipIndex]),
                    color = Color(0xFFD4AF37),
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(horizontal = 32.dp)
                )
            }
            return@Box
        }

        // En el mundo 3D los controles son casi transparentes y se apagan si nadie toca la pantalla; un aviso los prende.
        val tenues = if (uiState.mapProvider == MapProvider.WORLD_3D) ovh.gabrielhuav.pow.ui.components.recordarTenues(uiState.isDriving, uiState.nearCar, uiState.interactionPrompt) else null
        val marcadores3d = ovh.gabrielhuav.pow.features.map_exterior.world3d.recordarMarcadores3d(uiState, allCollectibles, MEDKIT_POINT, viewModel.motor3d.mundo?.puertas.orEmpty())
        // ───── CAPA 1: MAPA ────────────────────────────────────────────────────
        when (uiState.mapProvider) {
            MapProvider.ISOMETRIC -> {
                val objective = remember(uiState.currentObjective) {
                    uiState.currentObjective?.let {
                        ovh.gabrielhuav.pow.domain.models.geo.GeoPoint(it.targetLat, it.targetLon)
                    }
                }
                ovh.gabrielhuav.pow.features.map_exterior.ui.iso.IsoWorldView(
                    center = uiState.currentLocation,
                    zoom = uiState.zoomLevel,
                    roads = roadNetwork,
                    footprints = uiState.campusFootprints,
                    npcs = uiState.npcs,
                    collectibles = allCollectibles,
                    objective = objective,
                    destination = uiState.destinationMarker,
                    route = if (uiState.showDestinationRoute) uiState.routeWaypoints else emptyList(),
                    missionRoute = uiState.campaignRouteWaypoints,
                    isDriving = uiState.isDriving,
                    vehicleHeading = uiState.vehicleRotation,
                    // t58: en coche se va más rápido, así que se ve más lejos (la cámara también se aleja).
                    fogVisionMeters = (if (uiState.isDriving) NPC_FOG_VISION_METERS * FOG_DRIVING_FACTOR else NPC_FOG_VISION_METERS) * ovh.gabrielhuav.pow.domain.models.survival.FlashlightRules.visionFactor(uiState.survivalMode && uiState.survivalFlashlight),
                    fogMaxFraction = if (uiState.isDriving) FOG_DRIVING_MAX_FRACTION else if (uiState.survivalMode && uiState.survivalFlashlight) ovh.gabrielhuav.pow.domain.models.survival.FlashlightRules.MAX_FRACTION_LIT else 0.40f,
                    // h44: de día la niebla de visión es ligera; de noche vuelve a ser casi opaca.
                    fogStrength = DAY_FOG_STRENGTH + (1f - DAY_FOG_STRENGTH) * (uiState.nightAlpha / ovh.gabrielhuav.pow.features.map_exterior.viewmodel.MAX_NIGHT_ALPHA).coerceIn(0f, 1f),
                    lowDetail = uiState.lowDetailMode,
                    playerMoveAngle = uiState.playerMoveAngle,
                    playerAction = uiState.playerAction,
                    playerSkin = uiState.selectedSkin,
                    vehicleColor = uiState.currentVehicleColor,
                    vehicleHealth = uiState.survivalVehicleHealth,
                    vehicleModel = uiState.currentVehicleModel,
                    vehicleId = uiState.currentVehicleId,
                    vehiclePolice = uiState.isDrivingPoliceCar,
                    lootPoints = uiState.survivalLoot,
                    corpses = uiState.corpses,
                    prankedy = uiState.prankedyLocation.takeIf { uiState.prankedyVisible },
                    prankedyHealth = uiState.prankedyHealth,
                    medkit = if (SideMissions.medkitOnMap(uiState.currentObjective?.id, uiState.objectiveDone)) MEDKIT_POINT else null,
                )
            }
            MapProvider.WORLD_3D -> ovh.gabrielhuav.pow.features.map_exterior.world3d.MundoVista3d(
                motor = viewModel.motor3d, estado = { viewModel.uiState.value }, uiState = uiState, marcadores = marcadores3d, tenues = tenues,
            )
            MapProvider.OSM -> {
                NativeOsmMap(
                    uiState = uiState,
                    viewModel = viewModel,
                    context = context,
                    roadNetwork = roadNetwork,
                    allCollectibles = allCollectibles,
                    nativeDrawableCache = nativeDrawableCache,
                    landmarkBitmapCache = landmarkBitmapCache,
                    nativeMapRef = nativeMapRef,
                )
            }
            MapProvider.GOOGLE_MAPS_NATIVE -> {
                // REFACTOR: rama Google extraída a WorldMapScreenGoogle.kt (mismo paquete) para
                // reducir el tamaño de este composable. Las cachés locales se pasan por parámetro.
                GoogleMapLayer(
                    uiState = uiState,
                    viewModel = viewModel,
                    context = context,
                    roadNetwork = roadNetwork,
                    allCollectibles = allCollectibles,
                    landmarkBitmapCache = landmarkBitmapCache,
                    googleMapsIconCache = googleMapsIconCache,
                )
            }
            else -> {
                // REFACTOR: rama WEB (Leaflet/WebView) extraída a WorldMapScreenWeb.kt (mismo paquete)
                // para reducir el tamaño de este composable. Cachés/holders locales se pasan por parámetro.
                WebMapLayer(
                    uiState = uiState,
                    viewModel = viewModel,
                    context = context,
                    roadNetwork = roadNetwork,
                    allCollectibles = allCollectibles,
                    cachingClient = cachingClient,
                    webViewRef = webViewRef,
                    coroutineScope = coroutineScope,
                    base64Cache = base64Cache,
                    widthCache = widthCache,
                    heightCache = heightCache,
                    registeredWebImages = registeredWebImages,
                    lastWebNpcHolder = lastWebNpcHolder,
                    lastWebLandmarkHolder = lastWebLandmarkHolder,
                    webLmTick = webLmTick,
                    lastWebMetroHolder = lastWebMetroHolder,
                    webMetroTick = webMetroTick,
                    lastWebMetrobusHolder = lastWebMetrobusHolder,
                    webMetrobusTick = webMetrobusTick,
                    lastWebIpOn = lastWebIpOn,
                    lastWebIpLm = lastWebIpLm,
                    lastWebIpColl = lastWebIpColl,
                    lastWebPoliceHolder = lastWebPoliceHolder,
                    lastWebZombieHolder = lastWebZombieHolder,
                )
            }
        }

        // Prototipo de mapa cenital estilizado (huellas de OSM). Ver CampusFootprintLayer.
        if (uiState.showCampusFootprints && !uiState.mapProvider.isLocalWorld) {
            ovh.gabrielhuav.pow.features.map_exterior.ui.components.CampusFootprintLayer(
                footprints = uiState.campusFootprints,
                center = uiState.currentLocation,
                zoom = uiState.zoomLevel
            )
        }

        // ───── CAPA DE DIBUJO DEL EDITOR (Debug Interiores) ─────────────────────
        // Va SOBRE el mapa (cualquier renderer: web/OSM/Google) y DEBAJO de los botones y
        // el panel (que se dibujan después). Con herramienta activa intercepta el toque:
        // el mapa NO se mueve y dibujas líneas/rectángulos. Con NONE deja pasar el gesto.
        if (uiState.showInteriorDebugOverlay && uiState.mapProvider != MapProvider.WORLD_3D) {
            val isIsometric = uiState.mapProvider == MapProvider.ISOMETRIC
            val debugWalls = remember(isIsometric, uiState.exteriorCollisions, uiState.debugEditWalls) {
                if (isIsometric) uiState.exteriorCollisions?.walls.orEmpty() + uiState.debugEditWalls
                else uiState.debugEditWalls
            }
            val debugBlocks = remember(isIsometric, uiState.exteriorCollisions, uiState.debugEditBlocks) {
                if (isIsometric) uiState.exteriorCollisions?.polygons.orEmpty() + uiState.debugEditBlocks
                else uiState.debugEditBlocks
            }
            ovh.gabrielhuav.pow.features.map_exterior.ui.components.InteriorDebugDrawSurface(
                tool = uiState.debugEditTool,
                walls = debugWalls,
                blocks = debugBlocks,
                navPed = uiState.debugEditNavPed,
                navCar = uiState.debugEditNavCar,
                center = uiState.currentLocation,
                zoom = uiState.zoomLevel,
                isIsometric = isIsometric,
                onCommit = { t, pts -> viewModel.commitDebugStroke(t, pts) }
            )
        }

        // ─── CAPA DE NEBLINA (fog of war estilo Age of Empires) — SIEMPRE ACTIVA ──
        // El radio visible se fija en METROS reales (no cambia con el zoom): se
        // convierte a píxeles según el zoom actual. Fuera del radio se aplica un
        // gris translúcido (no negro total), suficiente para ocultar NPCs.
        // Antes solo se dibujaba con !isUserPanningMap, por eso "desaparecía" al
        // mover el mapa. Ahora es INCONDICIONAL y el radio se acota al tamaño de
        // pantalla para que el anillo de neblina nunca quede fuera de cuadro (a
        // zoom bajo el radio en píxeles podía superar la pantalla y no verse).
        // Para OSM Nativo y proveedores Web la neblina se dibuja DENTRO del mapa
        // (anclada a la posición real del jugador), así que aquí solo se pinta para
        // el SDK nativo de Google, donde no hay overlay propio.
        if (uiState.mapProvider == MapProvider.GOOGLE_MAPS_NATIVE) run {
            val fogLat = uiState.currentLocation?.latitude ?: 19.5
            val fogMpp = metersPerPixel(uiState.zoomLevel, fogLat)
            // Defensa: nunca dejar que mpp degenerado convierta el radio en Infinity/NaN
            // (eso pintaría la pantalla entera del color de la neblina).
            val rawRevealPx = if (fogMpp.isFinite() && fogMpp > 0.0)
                (NPC_FOG_VISION_METERS / fogMpp).toFloat()
            else 400f
            Canvas(modifier = Modifier.fillMaxSize()) {
                // El radio despejado nunca supera ~40% de la pantalla ni baja de 40px:
                // garantiza que la neblina SIEMPRE sea visible en los bordes.
                val fogRevealPx = rawRevealPx.coerceIn(40f, size.minDimension * 0.40f)
                val outer = fogRevealPx * 1.8f
                drawRect(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Transparent,
                            (fogRevealPx / outer).coerceIn(0f, 0.99f) to Color.Transparent,
                            1.0f to Color(0x80222A33) // gris azulado translúcido (~50%)
                        ),
                        center = center,
                        radius = outer
                    )
                )
            }
        }

        if (ovh.gabrielhuav.pow.BuildConfig.DEBUG) {
            val playerLayer = "composePlayer=${!uiState.isUserPanningMap} driving=${uiState.isDriving} " +
                "panning=${uiState.isUserPanningMap}"
            if (lastPlayerVisualDebug[0] != playerLayer) {
                android.util.Log.d("VehicleViewport", playerLayer)
                lastPlayerVisualDebug[0] = playerLayer
            }
        }
        if (!uiState.isUserPanningMap && !uiState.mapProvider.isLocalWorld) {
            // MUERTE: al morir, el jugador queda como "fantasmita" (semitransparente),
            // igual que en el modo zombis.
            val ghostModifier = if (uiState.showWastedScreen)
                Modifier.align(Alignment.Center).alpha(0.3f)
            else Modifier.align(Alignment.Center)
            PlayerCharacter(uiState = uiState, modifier = ghostModifier, health = viewModel.playerHealth, showHealthBar = viewModel.showHealthBar, damagePulseTrigger = viewModel.damagePulseTrigger)
        }

        LowHealthAura(health = viewModel.playerHealth)
        ovh.gabrielhuav.pow.features.audio.SonidoDePocaVida(viewModel.playerHealth)
        ovh.gabrielhuav.pow.features.audio.SonidoDeMisionFallida(uiState.showMissionFailed)

        // ─── 💥 FX DE IMPACTO/COLISIÓN ───────────────────────────────────────────
        // Destello de "💥" en el centro cuando un NPC te golpea o cuando atropellas a alguien.
        // Solo equivale a la posición del jugador mientras la cámara lo sigue; al panear se
        // oculta para no fingir una colisión en una coordenada distinta.
        val impactScale = remember { androidx.compose.animation.core.Animatable(0f) }
        LaunchedEffect(viewModel.impactEffectTrigger) {
            if (viewModel.impactEffectTrigger > 0) {
                // En 3D el golpe se siente con la cámara: nada de dibujos planos encima.
                if (uiState.mapProvider == MapProvider.WORLD_3D) { viewModel.motor3d.camara.sacudir(1f); return@LaunchedEffect }
                impactScale.snapTo(0.5f)
                impactScale.animateTo(1.5f, animationSpec = androidx.compose.animation.core.tween(150))
                impactScale.animateTo(0f, animationSpec = androidx.compose.animation.core.tween(280))
            }
        }
        if (impactScale.value > 0.01f && shouldRenderPlayerAnchoredImpact(uiState.isUserPanningMap)) {
            Text(
                text = "💥",
                fontSize = 56.sp,
                modifier = Modifier.align(Alignment.Center).scale(impactScale.value)
            )
        }

        // ─── DESTELLO ROJO DE DAÑO ───────────────────────────────────────────────
        // En CADA golpe recibido (damagePulseTrigger) parpadea un viñeteado rojo, como
        // en el modo zombis, para que se note claramente que te hicieron daño.
        val dmgFlash = remember { androidx.compose.animation.core.Animatable(0f) }
        LaunchedEffect(viewModel.damagePulseTrigger) {
            if (viewModel.damagePulseTrigger > 0) {
                dmgFlash.snapTo(0.55f)
                dmgFlash.animateTo(0f, animationSpec = androidx.compose.animation.core.tween(420))
            }
        }
        if (dmgFlash.value > 0.01f) {
            Box(
                modifier = Modifier.fillMaxSize().background(
                    Brush.radialGradient(
                        0.0f to Color.Transparent,
                        0.55f to Color.Transparent,
                        1.0f to Color.Red.copy(alpha = dmgFlash.value)
                    )
                )
            )
        }

        // ─── CICLO DÍA/NOCHE: velo nocturno (renderer-agnóstico) ─────────────────
        // Capa Compose azul-noche sobre el mapa y el jugador, BAJO el HUD. La intensidad
        // (nightAlpha) la calcula el game loop (~1 Hz, WorldMapDayNight.kt). No toca los
        // renderers ni el fog → funciona igual en OSM nativo, Google nativo y web.
        // El mundo 3D hace su propia noche (cielo, faroles y ventanas): ahí el velo solo ensuciaría.
        if (uiState.nightAlpha > 0.01f && uiState.mapProvider != MapProvider.WORLD_3D) {
            ovh.gabrielhuav.pow.features.map_exterior.ui.components.EdgeVeil(
                color = Color(0xFF091126),
                alpha = if (uiState.survivalMode) ovh.gabrielhuav.pow.domain.models.survival.TorchRules.veil(ovh.gabrielhuav.pow.domain.models.survival.BlackoutRules.veilAlpha(uiState.nightAlpha, uiState.survivalDay), uiState.survivalTorch) else uiState.nightAlpha,
            )
        }

        // Clima (t13): velo gris azulado con lluvia y gris claro con niebla; solo con supervivencia.
        if (uiState.survivalMode && uiState.survivalWeather != ovh.gabrielhuav.pow.domain.models.survival.Weather.CLEAR) {
            val raining = uiState.survivalWeather == ovh.gabrielhuav.pow.domain.models.survival.Weather.RAIN
            ovh.gabrielhuav.pow.features.map_exterior.ui.components.EdgeVeil(
                color = if (raining) Color(0xFF1B2A3A) else Color(0xFFC5CBD1),
                alpha = if (raining) 0.30f else 0.40f,
            )
            if (raining && !uiState.lowDetailMode) ovh.gabrielhuav.pow.features.map_exterior.ui.components.RainStreaks()
        }

        // Barra de acción del crafteo (t16): avanza sola con el reloj, sin depender del tick de 1 Hz.
        uiState.survivalCraft?.let { craft ->
            var craftProgress by remember(craft.startedMs) { mutableStateOf(0f) }
            LaunchedEffect(craft.startedMs) {
                while (craftProgress < 1f) {
                    craftProgress = ((System.currentTimeMillis() - craft.startedMs).toFloat() / craft.durationMs).coerceIn(0f, 1f)
                    kotlinx.coroutines.delay(50L)
                }
            }
            Box(modifier = Modifier.align(Alignment.Center).padding(top = 120.dp).width(220.dp)) {
                androidx.compose.material3.LinearProgressIndicator(
                    progress = { craftProgress },
                    modifier = Modifier.fillMaxWidth().height(10.dp),
                    color = Color(0xFFD4AF37),
                    trackColor = Color(0x88000000),
                )
            }
        }

        // ─── BARRA DE VIDA FIJA (HUD) ────────────────────────────────────────────
        // Siempre visible (como en el modo zombis) para que se vea cuánta vida tienes
        // y cuándo te hacen daño. Arriba a la izquierda, bajo el botón de Ajustes.
        // En el mundo 3D la vida es el anillo del minimapa.
        val es3d = uiState.mapProvider == MapProvider.WORLD_3D
        if (!uiState.isDesignerMode && !es3d) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 12.dp, start = 12.dp)
                    .width(170.dp)
                    .height(18.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(Color.Black.copy(alpha = 0.6f))
                    .border(1.dp, Color(0xFFD4AF37), RoundedCornerShape(9.dp))
            ) {
                LinearProgressIndicator(
                    progress = (viewModel.playerHealth / 100f).coerceIn(0f, 1f),
                    modifier = Modifier.fillMaxSize(),
                    color = when {
                        viewModel.playerHealth > 60f -> Color(0xFF4CAF50)
                        viewModel.playerHealth > 30f -> Color(0xFFFFEB3B)
                        else -> Color(0xFFF44336)
                    },
                    trackColor = Color.Transparent
                )
                Text(
                    "${viewModel.playerHealth.toInt()} HP",
                    color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        }

        // ─── NIVEL DE BÚSQUEDA (estrellas estilo GTA) ────────────────────────────
        if (uiState.wantedLevel > 0 && !es3d) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 36.dp, start = 12.dp)
                    .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                repeat(5) { i ->
                    val estrella = if (i < uiState.wantedLevel) "⭐" else "☆"
                    TextoConIcono(
                        texto = estrella,
                        icono = IconoPow.ESTRELLA,
                        emoji = estrella,
                        fontSize = 16.sp,
                        color = if (i < uiState.wantedLevel) Color(0xFFFFD54F) else Color.White.copy(alpha = 0.4f)
                    )
                }
            }
        }

        // ─── WIDGET DE OBJETIVO (Modo Historia) ──────────────────────────────────
        // Centrado arriba y difuminado para no chocar con los widgets de las esquinas.
        uiState.currentObjective?.let { obj ->
            ObjectivesWidget(
                objective = obj,
                done = uiState.objectiveDone,
                playerLocation = uiState.currentLocation,
                modifier = Modifier.align(Alignment.TopCenter).padding(
                    top = if (es3d) altoObjetivo3d() else 8.dp,
                )
            )
        }

        // ─── MENÚ DE LA TIENDA (Fase 2) ──────────────────────────────────────────
        if (uiState.showVendorMenu) {
            VendorMenuDialog(
                survivalMode = uiState.survivalMode,
                onBuyItem = { itemName -> viewModel.buyItemFromVendor(itemName) },
                onDismiss = { viewModel.closeVendorMenu() }
            )
        }

        // ─── PUESTOS DE COMIDA DE LA CALLE (mundo 3D) ────────────────────────────
        uiState.streetFoodStall?.takeUnless { uiState.showWastedScreen || uiState.showMissionFailed }?.let { stall ->
            StreetFoodDialog(
                stall = stall,
                money = uiState.playerMoney,
                survivalMode = uiState.survivalMode,
                onBuy = { viewModel.buyStreetFood(it) },
                onDismiss = { viewModel.closeStreetFoodMenu() },
            )
        }

        // ─── MENÚ DE PUERTA (t30, modo supervivencia) ────────────────────────────
        uiState.doorMenuId?.let { doorId ->
            DoorMenuDialog(
                doorState = uiState.doorStates[doorId] ?: ovh.gabrielhuav.pow.domain.models.map.DoorRuntime(ovh.gabrielhuav.pow.domain.models.map.DoorState.OPEN),
                boards = uiState.survivalBoards,
                canEnter = uiState.campusEntryDoors.firstOrNull { it.id == doorId }?.entry?.isNotEmpty() == true,
                padlocks = uiState.survivalPack.candados,
                crowbar = uiState.survivalArsenal.equipped == ovh.gabrielhuav.pow.domain.models.survival.WeaponKind.PALANCA,
                onAction = { viewModel.performDoorAction(it) },
                onDismiss = { viewModel.closeDoorMenu() },
            )
        }

        // ─── MISIÓN FALLIDA (Modo Historia: la policía mató a Prankedy) ──────────
        // Pantalla a pantalla completa, estilo "WASTED", con el texto EN 2 LÍNEAS.
        if (uiState.showMissionFailed) {
            Box(
                modifier = Modifier.fillMaxSize().background(Color(0xDD000000)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_mission_failed),
                        color = Color(0xFFD32F2F),
                        fontSize = 54.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 5.sp,
                        lineHeight = 60.sp,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    Spacer(Modifier.height(28.dp))
                    // REINTENTAR: reinicia la misión en sitio (sin volver a la pantalla de inicio).
                    Button(
                        onClick = { onRetryMission() },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(0.6f).height(50.dp)
                    ) {
                        Text(androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_retry_mission), color = Color.White, fontWeight = FontWeight.Bold,
                            fontSize = 15.sp, letterSpacing = 1.sp)
                    }
                    Spacer(Modifier.height(12.dp))
                    TextButton(onClick = { onNavigateToMainMenu() }) {
                        Text(androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_exit_to_menu), color = Color.White.copy(alpha = 0.85f),
                            fontSize = 14.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // ─── REGISTRO / SELECTOR DE MISIONES: el diálogo YA NO se hospeda aquí; vive a nivel
        // AppNavGraph (MissionLogHost, mismo patrón que SaveSlotsDialog) para que un solo
        // MissionLogDialog sirva en el mapa global Y en interiores. ───

        // ─── AVISO DE CARJACK (te van a bajar del auto) ──────────────────────────
        uiState.carjackWarning?.takeIf { it.isNotBlank() }?.let { warn ->
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(y = (-90).dp)
                    .background(Color(0xCCB71C1C), RoundedCornerShape(10.dp))
                    .border(1.dp, Color(0xFFFFCDD2), RoundedCornerShape(10.dp))
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Text(warn, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
        }

        if (!uiState.isRoadNetworkReady) {
            Row(modifier = Modifier.align(Alignment.TopCenter).padding(top = 72.dp).background(Color.Black.copy(alpha = 0.65f), CircleShape).padding(horizontal = 14.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CircularProgressIndicator(Modifier.size(14.dp), Color(0xFFD4AF37), strokeWidth = 2.dp)
                Text(androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_loading_streets), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        // ─── ESTADO DE PRE-DESCARGA DE LA ZONA (offline) ─────────────────────
        // No bloqueante: el jugador puede moverse mientras descarga. Avisa si la
        // zona quedó incompleta por falta de red (juego offline garantizado solo
        // cuando termina al 100%).
        if (uiState.zonePrefetchActive || uiState.zoneOfflineWarning || uiState.zoneOfflineReady) {
            val (chipText, chipColor) = when {
                uiState.zonePrefetchActive ->
                    androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_downloading_zone, (uiState.zonePrefetchProgress * 100).roundToInt()) to Color(0xCC1E2A38)
                uiState.zoneOfflineWarning ->
                    androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_offline_incomplete) to Color(0xCC8A1F1F)
                else ->
                    androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_zone_ready_offline) to Color(0xCC1F5A2E)
            }
            Row(
                modifier = Modifier.align(Alignment.TopCenter).padding(top = if (!uiState.isRoadNetworkReady) 104.dp else 72.dp)
                    .background(chipColor, CircleShape).padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (uiState.zonePrefetchActive) {
                    CircularProgressIndicator(Modifier.size(14.dp), Color(0xFF7FB2FF), strokeWidth = 2.dp)
                }
                Text(chipText, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        // Estado de supervivencia en una sola barra delgada abajo al centro, entre el joystick y los botones (t31).
        // Solo muestra lo que importa; el resto de chips ya no se apila encima del juego.
        if (uiState.survivalMode) {
            val survivalPaused by viewModel.survivalPausedFlow.collectAsState()
            // Con un objetivo de misión visible ese centro lo usa su widget: los moodles se esconden.
            if (uiState.currentObjective == null) ovh.gabrielhuav.pow.features.map_exterior.ui.components.MoodleColumn(
                state = uiState,
                health = viewModel.playerHealth.toInt(),
                modifier = Modifier.align(Alignment.TopCenter).padding(top = 6.dp),
            )
            ovh.gabrielhuav.pow.features.map_exterior.ui.components.SurvivalStatusBar(
                state = uiState,
                paused = survivalPaused,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp),
            )
        }

        val estiloHud = tenues?.let { remember(it) { ovh.gabrielhuav.pow.ui.components.EstiloTenue(it) } }
        val vista3d = if (estiloHud != null) ovh.gabrielhuav.pow.features.map_exterior.world3d.recordarVista3d(viewModel.motor3d) else null
        if (estiloHud != null && vista3d != null) {
            val lugar by viewModel.lugar3d.collectAsState()
            Hud3d(viewModel.motor3d, uiState, viewModel.playerHealth, lugar, marcadores3d, estiloHud, vista3d)
        }
        // En 3D los widgets van debajo del minimapa, que ya trae hora y velocidad.
        Column(modifier = Modifier.align(Alignment.TopStart).padding(top = if (es3d) ALTO_BLOQUE_MAPA else 64.dp, start = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            AnimatedVisibility(visible = uiState.showCacheWidget && !es3d, enter = fadeIn(), exit = fadeOut()) { CacheStatusWidget(roadSource = uiState.roadSource, tileSource = uiState.tileSource, mapProvider = uiState.mapProvider) }
            AnimatedVisibility(visible = uiState.showFpsWidget, enter = fadeIn(), exit = fadeOut()) { CacheChip(label = androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_chip_performance), text = "$currentFps FPS", color = if (currentFps >= 24) Color(0xFF4CAF50) else Color(0xFFD32F2F), isLoading = false) }
            // Widget de nivel de zoom (Ajustes → Interfaz): muestra el zoom actual en vivo
            // para identificar el nivel óptimo (pinch para cambiarlo).
            AnimatedVisibility(visible = uiState.showZoomWidget, enter = fadeIn(), exit = fadeOut()) {
                CacheChip(label = androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_chip_zoom), text = "z = ${"%.1f".format(uiState.zoomLevel)}", color = Color(0xFF7FB2FF), isLoading = false)
            }
            // Velocímetro (Ajustes → Interfaz): velocidad en km/h, SOLO al conducir.
            // CALIBRADO a sensación de manejo, no al desplazamiento geográfico real: el
            // avatar recorre el mapa a ~204 km/h reales a tope (movimiento acelerado del
            // juego), lo que se veía irrealista. Se mapea linealmente MAX_SPEED → 120 km/h.
            AnimatedVisibility(visible = uiState.showSpeedometer && uiState.isDriving && !es3d, enter = fadeIn(), exit = fadeOut()) {
                val speedAbs = kotlin.math.abs(uiState.vehicleSpeed)
                val frac = (speedAbs / 0.000017).toFloat().coerceIn(0f, 1f) // MAX_SPEED del coche
                val kmh = (frac * 120f).roundToInt()
                CacheChip(
                    label = androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_chip_speed),
                    text = "🚗 $kmh km/h",
                    color = when {
                        frac < 0.5f -> Color(0xFF4CAF50)
                        frac < 0.85f -> Color(0xFFFFB300)
                        else -> Color(0xFFE53935)
                    },
                    isLoading = false
                )
            }
            // Widget de coordenadas (Ajustes → Interfaz): X=longitud, Y=latitud, Z=GLOBAL.
            AnimatedVisibility(visible = uiState.showCoordsWidget, enter = fadeIn(), exit = fadeOut()) {
                val loc = uiState.currentLocation
                CoordsWidget(
                    x = loc?.let { "%.5f".format(it.longitude) } ?: "--",
                    y = loc?.let { "%.5f".format(it.latitude) } ?: "--",
                    z = "GLOBAL"
                )
            }
            // RELOJ del ciclo día/noche (2 min reales = 1 h de juego, t34). Dorado de día, azul de noche; icono de amanecer/atardecer.
            if (!es3d) CacheChip(
                label = androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_chip_clock),
                text = String.format(java.util.Locale.US, "%s %02d:00", ovh.gabrielhuav.pow.features.map_exterior.viewmodel.clockIconForHour(uiState.gameHour), uiState.gameHour),
                color = if (uiState.nightAlpha > 0.05f) Color(0xFF7FB2FF) else Color(0xFFD4AF37),
                isLoading = false
            )
            // DINERO del jugador (coleccionables + recompensas de misión). Aparece al ganar el primero.
            AnimatedVisibility(visible = uiState.playerMoney > 0, enter = fadeIn(), exit = fadeOut()) {
                CacheChip(
                    label = androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_chip_money),
                    text = "💵 $" + uiState.playerMoney,
                    color = Color(0xFF4CAF50),
                    isLoading = false,
                    icono = IconoPow.BOLSA_DINERO,
                    emoji = "💵"
                )
            }
            AnimatedVisibility(visible = uiState.isDesignerMode, enter = fadeIn(), exit = fadeOut()) {
                Row(
                    modifier = Modifier
                        .background(Color(0xFFD4AF37).copy(alpha = 0.85f), CircleShape)
                        .clickable { showExitDesignerConfirm = true } // Se vuelve interactivo
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(Icons.Default.Architecture, null, tint = Color.Black, modifier = Modifier.size(14.dp))
                    Text(androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_designer), color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Dialogo para la confirmación de salida del modo
        if (showExitDesignerConfirm) {
            androidx.compose.ui.window.Dialog(onDismissRequest = { showExitDesignerConfirm = false }) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF3B0D1B), RoundedCornerShape(12.dp))
                        .border(2.dp, Color(0xFFD4AF37), RoundedCornerShape(12.dp))
                        .padding(24.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text(androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_designer_exit), color = Color(0xFFD4AF37), fontWeight = FontWeight.Black, fontSize = 18.sp, textAlign = TextAlign.Center)
                        Text(
                            androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_designer_exit_confirm),
                            color = Color.White,
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            androidx.compose.material3.OutlinedButton(
                                onClick = { showExitDesignerConfirm = false },
                                border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFFFFFF)),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_designer_continue), color = Color(0xFFFFFFFF), fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = {
                                    showExitDesignerConfirm = false
                                    viewModel.toggleDesignerMode(false)
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD4AF37)),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_designer_accept), color = Color.Black, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        // Pintado del Banner flotante temporal de la leyenda requerida (CENTRAL)
        AnimatedVisibility(
            visible = showDesignerHint,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Box(
                modifier = Modifier
                    .background(Color.Black.copy(alpha = 0.85f), RoundedCornerShape(8.dp))
                    .border(1.dp, Color(0xFFD4AF37), RoundedCornerShape(8.dp))
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(
                    text = androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_designer_edit_hint),
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        // Arriba a la derecha: Ajustes SIEMPRE visible + UN único menú desplegable
        // que contiene submenús anidados ("menú de menús"). Así no hay botones
        // sueltos que se sobrepongan con el mapa. Acordeón: abrir un submenú cierra
        // el otro. Al arrastrar el mapa, se abre solo en el submenú "Mapa".
        // En 3D van oscuros y tenues, a la misma orilla que el minimapa (cada botón trae 4 dp de aire para que mida 48 lo que se toca).
        val fondoBoton = if (estiloHud != null) Modifier.botonOscuro(estiloHud, BOTON_HUD) else Modifier.background(Color.White.copy(alpha = 0.8f), CircleShape)
        val dibujoBoton = if (estiloHud != null) Modifier.letraTenue(estiloHud) else Modifier
        val tintaBoton = if (estiloHud != null) Color.White else Color.Black
        Column(
            modifier = Modifier.align(Alignment.TopEnd).padding(if (es3d) ORILLA_TOQUE else 16.dp).then(if (tenues != null) Modifier.avisaToque(tenues) else Modifier),
            verticalArrangement = Arrangement.spacedBy(if (es3d) 0.dp else 8.dp), horizontalAlignment = Alignment.End,
        ) {
            // Botón para salir de Mundo Libre y volver al Menú Principal
            IconButton(
                onClick = { showExitConfirmDialog = true },
                modifier = fondoBoton
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_exit_to_menu),
                    modifier = dibujoBoton,
                    tint = tintaBoton
                )
            }
            IconButton(onClick = onNavigateToSettings, modifier = fondoBoton) { Icon(Icons.Default.Settings, "Ajustes", dibujoBoton, tintaBoton) }
            OptionsMenu(
                estilo = estiloHud,
                expanded = optionsExpanded,
                onExpandedChange = { optionsExpanded = it },
                openGroupId = optionsOpenGroup,
                onOpenGroupChange = { optionsOpenGroup = it },
                entries = buildList {
                    add(
                        OptionMenuGroup(
                            id = "opciones", label = androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_fab_options), icon = Icons.Default.Tune,
                            items = buildList {
                                // "Elegir personaje" del MAPA GLOBAL: solo en Modo Desarrollador (el
                                // de INTERIORES, en ZombieGameScreen, sigue visible para el jugador).
                                if (developerMode) add(OptionMenuItem(androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_opt_change_skin), Icons.Default.Person, Color(0xFFD91B5B)) { viewModel.toggleSkinSelector(true) })
                                // REGISTRO DE MISIONES (estilo Witcher): elegir qué misión seguir,
                                // ver completadas y bloqueadas. Solo en campaña (Modo Historia).
                                if (viewModel.inCampaign) add(OptionMenuItem(androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_opt_missions), Icons.Default.LocationOn, Color(0xFFFFC107)) { viewModel.toggleMissionLog(true) })
                                // MODO HISTORIA: guardado manual → abre el selector de slots.
                                add(OptionMenuItem(androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_opt_save_game), Icons.Default.School, Color(0xFF4CAF50)) {
                                    onRequestSaveGame()
                                })
                                // Prototipo del mapa cenital estilizado (huellas de OSM del campus): solo en Modo Desarrollador (capa costosa de GPU).
                                if (developerMode) add(OptionMenuItem(androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_opt_stylized_map), Icons.Default.Architecture, if (uiState.showCampusFootprints) Color(0xFFD4AF37) else Color.White) {
                                    viewModel.setCampusFootprints(!uiState.showCampusFootprints)
                                })
                                // Teletransportarse: solo en Modo Desarrollador.
                                if (developerMode) add(OptionMenuItem(androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_opt_teleport), Icons.Default.LocationOn, Color(0xFFFF9800)) { viewModel.toggleTeleportMenu(true) })
                                // (Submenú "Ir a…" eliminado: "Ir a ESCOM" ya es el primer punto de
                                // "Teletransportarse…" y "Ir a tu Ubicación (GPS)" se movió al inicio
                                // de esa misma lista.)
                                // Submenú anidado "Diseñador / Debug": solo en Modo Desarrollador.
                                if (developerMode) add(
                                    OptionMenuGroup(
                                        id = "disenador_debug",
                                        label = androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_fab_designer),
                                        icon = Icons.Default.Architecture,
                                        tint = if (uiState.isDesignerMode || uiState.showInteriorDebugOverlay) Color(0xFFD4AF37) else Color.White,
                                        items = buildList {
                                            add(OptionMenuItem(androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_mode_designer), Icons.Default.Architecture, if (uiState.isDesignerMode) Color(0xFFD4AF37) else Color.White) { viewModel.toggleDesignerMode(!uiState.isDesignerMode) })
                                            add(OptionMenuItem(androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_opt_debug_interiors), Icons.Default.LocationOn, if (uiState.showInteriorDebugOverlay) Color(0xFFFFC107) else Color.White) { viewModel.toggleInteriorDebugOverlay(!uiState.showInteriorDebugOverlay) })
                                            if (uiState.isDesignerMode) {
                                                add(OptionMenuItem(androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_opt_add_asset), Icons.Default.Add, Color(0xFF4CAF50)) { viewModel.showAssetPicker(true) })
                                            }
                                        }
                                    )
                                )
                                // Apocalipsis Zombi Global: solo en Modo Desarrollador.
                                if (developerMode) add(OptionMenuItem(
                                    if (uiState.globalZombieMode) androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_opt_apocalypse_off) else androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_opt_apocalypse_on),
                                    Icons.Default.Warning,
                                    if (uiState.globalZombieMode) Color(0xFFE53935) else Color.White
                                ) { viewModel.toggleGlobalZombieMode() })
                                // Prankedy (toggle manual hostil): solo en Modo Desarrollador.
                                if (developerMode) add(OptionMenuItem(
                                    if (uiState.prankedyEnabled) androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_opt_prankedy_off) else androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_opt_prankedy_on),
                                    Icons.Default.Face,
                                    if (uiState.prankedyEnabled) Color(0xFFD4AF37) else Color.White
                                ) { viewModel.togglePrankedy() })
                            }
                        )
                    )
                    add(
                        OptionMenuGroup(
                            id = "mapa", label = androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_chip_map), icon = Icons.Default.LocationOn,
                            items = buildList {
                                // (Submenú "Zoom (acercar / alejar)" eliminado: el zoom se hace
                                // con pinch de dos dedos en los tres renderers.)
                                // Centrar en jugador: SIEMPRE disponible (antes solo al panear),
                                // para volver al jugador en cualquier momento. Si el usuario ha
                                // cambiado el zoom respecto al de juego, esta opción EVOLUCIONA a
                                // un submenú con androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_opt_center_player) y androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_opt_zoom_player).
                                // En 3D la cámara ya va siempre con el jugador: no hay nada que centrar ni acercar.
                                if (!es3d) run {
                                    // Default actual por estado: 22 a pie, 21 conduciendo (20 rápido).
                                    val defaultZoom = if (uiState.isDriving)
                                        ovh.gabrielhuav.pow.features.map_exterior.viewmodel.ZOOM_DRIVING
                                    else
                                        ovh.gabrielhuav.pow.features.map_exterior.viewmodel.ZOOM_ON_FOOT
                                    val isZoomed = kotlin.math.abs(uiState.zoomLevel - defaultZoom) >= 0.5
                                    if (isZoomed) {
                                        add(
                                            OptionMenuGroup(
                                                id = "centrar_jugador", label = androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_fab_center),
                                                icon = Icons.Default.Person,
                                                items = buildList {
                                                    add(OptionMenuItem(androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_opt_center_player), Icons.Default.Person, Color(0xFF2196F3)) { viewModel.centerOnPlayer() })
                                                    add(OptionMenuItem(androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_opt_zoom_player), Icons.Default.Add, Color(0xFFD4AF37)) { viewModel.zoomToPlayer() })
                                                }
                                            )
                                        )
                                    } else {
                                        add(OptionMenuItem(androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_opt_center_player), Icons.Default.Person, Color(0xFF2196F3)) { viewModel.centerOnPlayer() })
                                    }
                                }
                                if (uiState.isTargetingWaypoint) {
                                    // Apuntando: confirmar o cancelar TAMBIÉN desde el menú (no
                                    // botones flotantes que tapen los controles).
                                    add(OptionMenuItem(androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_set_destination), Icons.Default.LocationOn, Color(0xFF4CAF50)) {
                                        if (uiState.mapProvider == MapProvider.OSM) {
                                            nativeMapRef.value?.let { mv ->
                                                val center = mv.mapCenter
                                                viewModel.placeDestinationMarker(center.latitude, center.longitude)
                                            }
                                        } else {
                                            webViewRef.value?.evaluateJavascript("if(window.Android && window.Android.notifyCenterForWaypoint) { var c = map.getCenter(); window.Android.notifyCenterForWaypoint(c.lat, c.lng); }", null)
                                        }
                                    })
                                    add(OptionMenuItem(androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_opt_cancel_aim), Icons.Default.Close, Color(0xFFE53935)) { viewModel.toggleWaypointTargeting(false) })
                                } else if (uiState.isUserPanningMap && !uiState.isDesignerMode && !uiState.isDriving) {
                                    add(OptionMenuItem(androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_opt_aim_waypoint), Icons.Default.LocationOn, Color(0xFF4CAF50)) { viewModel.toggleWaypointTargeting(true) })
                                    if (uiState.destinationMarker != null) {
                                        add(OptionMenuItem(androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_opt_remove_destination), Icons.Default.Close, Color(0xFFE53935)) { viewModel.clearDestinationMarker() })
                                    }
                                } else if (es3d && uiState.destinationMarker != null) {
                                    add(OptionMenuItem(androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_opt_remove_destination), Icons.Default.Close, Color(0xFFE53935)) { viewModel.clearDestinationMarker() })
                                }
                            }
                        )
                    )
                }
            )
        }
        if (showExitConfirmDialog) {
            AlertDialog(
                onDismissRequest = { showExitConfirmDialog = false },
                title = {
                    Text(
                        text = androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_exit_to_menu),
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        color = Color.White
                    )
                },
                text = {
                    Text(
                        text = androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_exit_confirm_message),
                        fontSize = 15.sp,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showExitConfirmDialog = false
                            onNavigateToMainMenu()
                        }
                    ) {
                        Text(
                            text = androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_exit_to_menu),
                            color = Color(0xFFFFD54F),
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { showExitConfirmDialog = false }
                    ) {
                        Text(
                            text = androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_keep_exploring),
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                },
                containerColor = Color(0xFF221A22),
                shape = RoundedCornerShape(16.dp)
            )
        }

        // Cuando se está apuntando un waypoint, solo se muestra la cruz central; el
        // confirmar/cancelar vive en el menú anidado (Mapa) para no tapar los controles.
        if (uiState.isTargetingWaypoint) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.LocationOn, contentDescription = null, tint = Color(0xFFF44336), modifier = Modifier.size(48.dp).graphicsLayer { translationY = -24.dp.toPx() })
                    Box(modifier = Modifier.size(4.dp).background(Color.White, CircleShape))
                }
            }
        }

        // ─── AVISO DE CAMBIO DE PROVEEDOR (precarga en segundo plano) ─────────
        val pending = uiState.pendingProvider
        if (pending != null) {
            val pendingName = when (pending) {
                MapProvider.ISOMETRIC -> androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_provider_isometric)
                MapProvider.WORLD_3D -> androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_provider_3d)
                else -> pending.displayName
            }
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 12.dp)
                    .background(Color(0xE61A1A22), RoundedCornerShape(14.dp))
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                if (!uiState.pendingProviderReady) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(Modifier.size(16.dp), Color(0xFFD4AF37), strokeWidth = 2.dp)
                        Text(androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_preparing_model, pendingName), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                } else {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_model_ready, pendingName), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { viewModel.commitMapProvider() },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4CAF50)),
                                shape = RoundedCornerShape(20.dp)
                            ) { Text(androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_change), fontWeight = FontWeight.Bold, fontSize = 13.sp) }
                            TextButton(onClick = { viewModel.cancelPendingProvider() }) {
                                Text(androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_discard), color = Color(0xFFCCCCCC), fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
        }

        if (uiState.showTeleportMenu) {
            AlertDialog(
                onDismissRequest = { viewModel.toggleTeleportMenu(false) },
                title = { Text(androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_tp_title), fontWeight = FontWeight.Bold) },
                text = {
                    // Listas de estaciones (metro ~160 / metrobús ~80) COLAPSADAS por defecto: solo se
                    // despliegan (con su buscador) al pulsar el botón Metro/Metrobús, para que la lista de
                    // TP no crezca de más. El TP a transporte existe porque llegar a pie es complicado.
                    var metroExpanded by remember { mutableStateOf(false) }
                    var metrobusExpanded by remember { mutableStateOf(false) }
                    var metroQuery by remember { mutableStateOf("") }
                    var metrobusQuery by remember { mutableStateOf("") }
                    // Bug corregido (examen QA): antes se usaba `.contains(q, ignoreCase = true)`,
                    // que solo ignora mayúsculas/minúsculas, no acentos — "pantitlan" no
                    // encontraba "Pantitlán". stationMatchesQuery normaliza ambos lados antes de
                    // comparar, preservando la ñ como letra distinta de la n.
                    val filteredMetro = remember(metroQuery, uiState.metroStations) {
                        uiState.metroStations.sortedBy { it.name }
                            .filter { stationMatchesQuery(it.name, metroQuery) }
                    }
                    val filteredMetrobus = remember(metrobusQuery, uiState.metrobusStations) {
                        uiState.metrobusStations.sortedBy { it.name }
                            .filter { stationMatchesQuery(it.name, metrobusQuery) }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_tp_subtitle), fontSize = 14.sp)
                        // h46: en horizontal el diálogo es bajo; la lista toma el alto que sobra en vez de un 50 % fijo.
                        LazyColumn(modifier = Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            // Primera opción: tu ubicación REAL (GPS del dispositivo, p. ej. volver a
                            // casa). Movida aquí desde el antiguo submenú "Ir a…".
                            item {
                                Button(onClick = {
                                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                                        try {
                                            // Lectura FRESCA de alta precisión (lastLocation es caché y
                                            // podía mandarte a una ubicación vieja/imprecisa).
                                            val fused = LocationServices.getFusedLocationProviderClient(context)
                                            fused.getCurrentLocation(
                                                com.google.android.gms.location.Priority.PRIORITY_HIGH_ACCURACY, null
                                            ).addOnSuccessListener { loc ->
                                                if (loc != null) viewModel.teleportTo(loc.latitude, loc.longitude)
                                                else fused.lastLocation.addOnSuccessListener { l ->
                                                    if (l != null) viewModel.teleportTo(l.latitude, l.longitude)
                                                }
                                            }.addOnFailureListener {
                                                try {
                                                    fused.lastLocation.addOnSuccessListener { l ->
                                                        if (l != null) viewModel.teleportTo(l.latitude, l.longitude)
                                                    }
                                                } catch (_: SecurityException) {}
                                            }
                                        } catch (_: SecurityException) {}
                                    }
                                    viewModel.toggleTeleportMenu(false)
                                }, modifier = Modifier.fillMaxWidth()) { Text(androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_tp_gps)) }
                            }
                            items(TeleportCatalog.zones) { zone ->
                                Button(onClick = { viewModel.teleportTo(zone.latitude, zone.longitude) }, modifier = Modifier.fillMaxWidth()) { Text(zone.name) }
                            }
                            // 🚇 Sección METRO (colapsable): el botón despliega/oculta buscador + estaciones.
                            item {
                                Button(onClick = { metroExpanded = !metroExpanded }, modifier = Modifier.fillMaxWidth()) {
                                    TextoConIcono((if (metroExpanded) "▼ " else "▶ ") + androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_tp_metro_header), IconoPow.BOLETO_METRO, "🚇")
                                }
                            }
                            if (metroExpanded) {
                                item {
                                    OutlinedTextField(
                                        value = metroQuery,
                                        onValueChange = { metroQuery = it },
                                        singleLine = true,
                                        label = { Text(androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_tp_metro_search)) },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                if (uiState.metroStations.isEmpty()) {
                                    item { Text(androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_tp_metro_empty), fontSize = 13.sp) }
                                }
                                items(filteredMetro) { station ->
                                    Button(
                                        onClick = {
                                            viewModel.teleportToMetroStation(station.name)
                                            viewModel.toggleTeleportMenu(false)
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) { TextoConIcono("🚇 ${station.name}", IconoPow.BOLETO_METRO, "🚇") }
                                }
                            }
                            // 🚌 Sección METROBÚS (colapsable).
                            item {
                                Button(onClick = { metrobusExpanded = !metrobusExpanded }, modifier = Modifier.fillMaxWidth()) {
                                    Text((if (metrobusExpanded) "▼ " else "▶ ") + androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_tp_metrobus_header))
                                }
                            }
                            if (metrobusExpanded) {
                                item {
                                    OutlinedTextField(
                                        value = metrobusQuery,
                                        onValueChange = { metrobusQuery = it },
                                        singleLine = true,
                                        label = { Text(androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_tp_metrobus_search)) },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                if (uiState.metrobusStations.isEmpty()) {
                                    item { Text(androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.wm_tp_metro_empty), fontSize = 13.sp) }
                                }
                                items(filteredMetrobus) { station ->
                                    Button(
                                        onClick = {
                                            viewModel.teleportToMetrobusStation(station.name)
                                            viewModel.toggleTeleportMenu(false)
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    ) { Text("🚌 ${station.name}") }
                                }
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { viewModel.toggleTeleportMenu(false) }) { Text(androidx.compose.ui.res.stringResource(ovh.gabrielhuav.pow.R.string.common_close)) } }
            )
        }

        if (uiState.showAssetPicker) {
            AssetPickerDialog(context = context, onAssetSelected = { viewModel.addLandmarkAtPlayer(context, it) }, onDismiss = { viewModel.showAssetPicker(false) })
        }

        if (uiState.showSkinSelector) {
            SkinSelectorDialog(
                currentSkin    = uiState.selectedSkin,
                context        = context,
                onSkinSelected = { viewModel.selectSkin(it) },
                onDismiss      = { viewModel.toggleSkinSelector(false) },
                developerMode  = developerMode
            )
        }

        val selectedLandmark = uiState.landmarks.find { it.id == uiState.selectedLandmarkId }
        if (uiState.isDesignerMode && selectedLandmark != null) {
            val isPortrait = LocalConfiguration.current.orientation == Configuration.ORIENTATION_PORTRAIT

            DesignerPanel(
                landmark = selectedLandmark,
                onMove = { dLat, dLon -> viewModel.moveSelectedLandmark(dLat, dLon) },
                onRotate = { angle -> viewModel.rotateSelectedLandmark(angle) },
                onScaleX = { sx -> viewModel.scaleXSelectedLandmark(sx) },
                onScaleY = { sy -> viewModel.scaleYSelectedLandmark(sy) },
                onDelete = { viewModel.deleteSelectedLandmark(context) },
                onSave = { viewModel.saveSelectedLandmark(context) },
                onExport = { exportLauncher.launch("landmarks_config.json") },
                onImport = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                onDeselect = { viewModel.selectLandmark(null) },
                isParkingMode = designerState.isParkingMode,
                onToggleParkingMode = { isChecked -> designerViewModel.toggleParkingMode(isChecked) },
                onNewWay = {
                    designerViewModel.startNewLane()
                    viewModel.clearRouteBreadcrumbs() // limpia las migas visuales del carril anterior
                },
                onDebugPoint = {
                    // CAPTURAR: usa el caso de uso PURO vía DesignerViewModel; conserva la miga visual y
                    // los Toasts del flujo anterior. selectedLandmark es no-nulo aquí (ver if de arriba).
                    val loc = uiState.currentLocation
                    if (loc != null) {
                        if (designerViewModel.onCaptureClicked(selectedLandmark, loc)) {
                            viewModel.addRouteBreadcrumb(loc)
                            android.widget.Toast.makeText(context, context.getString(ovh.gabrielhuav.pow.R.string.toast_node_captured, designerViewModel.state.value.capturedNodes.size), android.widget.Toast.LENGTH_SHORT).show()
                        } else {
                            android.widget.Toast.makeText(context, context.getString(ovh.gabrielhuav.pow.R.string.toast_outside_building), android.widget.Toast.LENGTH_SHORT).show()
                        }
                    }
                },
                onExportRoute = {
                    if (designerViewModel.hasNodes()) routeExportLauncher.launch("carril_${designerState.currentLaneId}.json")
                    else android.widget.Toast.makeText(context, "No hay nodos capturados para exportar", android.widget.Toast.LENGTH_SHORT).show()
                },
                onSpawnTestCar = { viewModel.spawnDynamicCarInEscom() },
                onRevert = {
                    val currentLandmark = uiState.landmarks.find { it.id == uiState.selectedLandmarkId }
                    if (currentLandmark != null && originalLandmarkState != null) {
                        val deltaLat = originalLandmarkState!!.location.latitude - currentLandmark.location.latitude
                        val deltaLon = originalLandmarkState!!.location.longitude - currentLandmark.location.longitude
                        viewModel.moveSelectedLandmark(deltaLat, deltaLon)
                        viewModel.rotateSelectedLandmark(originalLandmarkState!!.rotationAngle)
                        viewModel.scaleXSelectedLandmark(originalLandmarkState!!.scaleX)
                        viewModel.scaleYSelectedLandmark(originalLandmarkState!!.scaleY)
                    }
                },
                modifier = if (isPortrait) {
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .fillMaxHeight(0.32f) // Altura controlada en vertical
                } else {
                    Modifier
                        .align(Alignment.CenterEnd)
                        .padding(16.dp)
                        .fillMaxWidth(0.35f) // 45% del ancho en horizontal
                        .fillMaxHeight()     // Ocupa casi todo el alto lateral
                }
            )
        }

        // ─── PANEL DEL EDITOR DE LÍNEAS (Debug Interiores) ───────────────────────
        // Visible cuando el overlay de Debug Interiores está activo. Barra horizontal
        // abajo (los controles de movimiento se ocultan al editar). Se DIBUJA con el dedo
        // sobre el mapa: arrastre = línea (bardas/caminos) o rectángulo (zonas rojas).
        if (uiState.showInteriorDebugOverlay) {
            ovh.gabrielhuav.pow.features.map_exterior.ui.components.InteriorDebugEditorPanel(
                tool = uiState.debugEditTool,
                wallsCount = uiState.debugEditWalls.size,
                blocksCount = uiState.debugEditBlocks.size,
                navPedCount = uiState.debugEditNavPed.size,
                navCarCount = uiState.debugEditNavCar.size,
                routeNpcsActive = uiState.npcs.any { it.id.startsWith("CAMPAIGN_ROUTE_") },
                onSelectTool = { viewModel.setDebugEditTool(it) },
                onUndo = { viewModel.undoLastDebugShape() },
                onClear = { viewModel.clearDebugEdits() },
                onExport = { collisionsExportLauncher.launch("exterior_collisions_editado.json") },
                onImport = { collisionsImportLauncher.launch(arrayOf("application/json", "*/*")) },
                onToggleRouteNpcs = { viewModel.toggleCampaignRouteNpcsDebug() },
                onExit = {
                    viewModel.setDebugEditTool(DebugEditTool.NONE)
                    viewModel.toggleInteriorDebugOverlay(false)
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth(0.6f)
                    .padding(8.dp)
            )
        }

        // (El widget de OBJETIVO se dibuja UNA sola vez, arriba-centro — ver más arriba.
        // Antes había aquí un segundo widget arriba-izquierda que duplicaba el objetivo.)

        // REFACTOR: controles (vals de layout + botón salir apocalipsis + fila D-pad/
        // joystick/acciones) extraídos a WorldMapScreenControls.kt (mismo paquete).
        // Es una extensión de BoxScope → se invoca dentro de este Box.
        WorldMapControls(uiState = uiState, viewModel = viewModel, optionsExpanded = optionsExpanded, tenues = tenues, adentroDelCoche = uiState.isDriving && vista3d == ovh.gabrielhuav.pow.features.map_exterior.world3d.Vista3d.PRIMERA)
        //}
    }

    // REFACTOR: overlays/diálogos extraídos a WorldMapScreenOverlays.kt (mismo paquete)
    // para reducir el tamaño de este archivo. MVVM intacto (solo observa uiState + intenciones).
    WorldMapOverlays(
        uiState = uiState,
        viewModel = viewModel,
        onNavigateToInterior = onNavigateToInterior
    )

    // 🆕 TUTORIAL de controles (optativo, 2026-07-11): se OFRECE una sola vez, con el mapa listo y los
    // NPC calentados. ⚠️ Esta condición NO incluye sceneReady (la de worldReady), así que el aviso, que
    // es un diálogo en su propia ventana, puede salir ENCIMA de la pantalla de carga. Se puede re-ver
    // en Ajustes → Controles.
    // Al cerrarlo se avisa al VM: la escolta de la M1 espera a eso (exteriorTutorialPending, D-18).
    if (uiState.isMapReady && uiState.npcsWarmedUp && !uiState.isLoadingLocation) {
        ovh.gabrielhuav.pow.features.settings.ui.ControlsTutorialFirstRun(
            interior = false,
            onClosed = { viewModel.onExteriorTutorialClosed() }
        )
    }
}
