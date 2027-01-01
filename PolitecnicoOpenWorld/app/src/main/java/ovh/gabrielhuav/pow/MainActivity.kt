package ovh.gabrielhuav.pow

// REFACTOR: toggles de widgets extraídos a WorldMapCameraUi.kt (extensiones) → import explícito.
// REFACTOR: ajustes/skin extraídos a WorldMapSettings.kt (extensiones) → import explícito.
// REFACTOR: extensiones del VM (WorldMapProviders.kt) → requieren import explícito.
// MODO HISTORIA: guardado/carga de la partida (JSON). Las extensiones del VM viven
// en WorldMapSaveGame.kt y requieren import explícito desde fuera del paquete viewmodel.
// REFACTOR: extensiones del VM extraídas (campaña/teleport/shinecto) → import explícito.
import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.preference.PreferenceManager
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import org.osmdroid.config.Configuration
import ovh.gabrielhuav.pow.data.repository.CampaignRepository
import ovh.gabrielhuav.pow.features.main_menu.viewmodel.AndroidCollectiblesViewModel
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.Inicio3d
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.WorldMapViewModel
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.saveGame
import ovh.gabrielhuav.pow.features.settings.viewmodel.AndroidSettingsViewModel
import ovh.gabrielhuav.pow.ui.theme.PolitecnicoOpenWorldTheme
import java.io.File

// Spawn fijo: coordenadas del punto de teletransporte "ESCOM" (ver TeleportCatalog).
// El juego SIEMPRE arranca en ESCOM, sin depender del GPS real del dispositivo.
private const val SPAWN_ESCOM_LAT = 19.504603
private const val SPAWN_ESCOM_LON = -99.145985
private const val BYTES_PER_MB = 1024L * 1024L

@dagger.hilt.android.AndroidEntryPoint
class MainActivity : ComponentActivity() {

    // i18n: aplica el idioma elegido (Ajustes) envolviendo el Context base antes de
    // que se inflen los recursos. "" = idioma del sistema. Ver i18n/LocaleHelper.kt.
    override fun attachBaseContext(newBase: Context) {
        val lang = ovh.gabrielhuav.pow.data.repository.SettingsRepository(newBase).getLanguage()
        // Android 13+: el locale por aplicacion tambien alimenta Compose Multiplatform Resources.
        // API 24-32 conserva el Context envuelto de la linea siguiente.
        ovh.gabrielhuav.pow.i18n.LocaleHelper.applyApplicationLocale(newBase, lang)
        super.attachBaseContext(ovh.gabrielhuav.pow.i18n.LocaleHelper.wrap(newBase, lang))
    }

    // t30: la actividad declara configChanges (no se recrea al girar), así que attachBaseContext no vuelve a correr y
    // Android restablece el Locale por defecto; se reaplica el idioma elegido para que R.string y Res.string coincidan.
    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        ovh.gabrielhuav.pow.i18n.LocaleHelper.reapplyDefaultLocale(
            ovh.gabrielhuav.pow.data.repository.SettingsRepository(this).getLanguage())
    }

    // ETAPA 4 (Hilt): `by viewModels()` SIN Factory → Hilt provee el VM (@HiltViewModel) y lo
    // scopea a la ACTIVITY (clave para WorldMapViewModel: SOBREVIVE a la navegación, el game loop /
    // gate isMapReady NO se reinician — ver 09 §12). El VM se pasa hacia abajo al AppNavGraph.
    private val worldMapViewModel: WorldMapViewModel by viewModels()

    private val settingsViewModel: AndroidSettingsViewModel by viewModels()

    private val collectiblesViewModel: AndroidCollectiblesViewModel by viewModels()

    // Autenticación Google + Firebase. Gestiona login, token (para el handshake WS) y borrado de cuenta.
    private val authManager by lazy { ovh.gabrielhuav.pow.data.auth.AuthManager(this) }

    // Solo build debug: escenarios por adb (ver DebugScenarioReceiver). Null en release.
    private var unregisterDebugScenarios: (() -> Unit)? = null

    private lateinit var fusedLocationClient: FusedLocationProviderClient

    // Persistencia de la partida del MODO HISTORIA (campaña). Es el punto de DI:
    // MainActivity escribe el guardado al INICIAR/CARGAR (las pantallas solo emiten intención).
    private val campaignRepository: CampaignRepository by lazy { CampaignRepository(this) }

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true) {
            fetchCurrentLocation()
        } else {
            aparecer()
        }
    }

    // OPT memoria gama baja (≤2 GB): cuando el sistema avisa de presión de memoria,
    // soltamos las cachés de sprites (NPCs/vehículos/patrullas/zombis). Se regeneran bajo
    // demanda; evita que una sesión larga acumule bitmaps hasta el OOM en equipos con poca
    // RAM. No altera el juego: solo recicla memoria reconstruible.
    private var lastLowMemoryWarnMs: Long? = null

    /** Avisa con un Toast si queda poca RAM (umbral y enfriamiento en `shouldWarnLowMemory`). */
    private fun warnIfLowMemory() {
        val info = android.app.ActivityManager.MemoryInfo()
        (getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager).getMemoryInfo(info)
        val now = android.os.SystemClock.elapsedRealtime()
        if (ovh.gabrielhuav.pow.domain.platform.shouldWarnLowMemory(info.availMem / BYTES_PER_MB, now, lastLowMemoryWarnMs)) {
            lastLowMemoryWarnMs = now
            android.widget.Toast.makeText(this, R.string.low_memory_warning, android.widget.Toast.LENGTH_LONG).show()
        }
    }

    @Suppress("OVERRIDE_DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) {
            warnIfLowMemory()
            ovh.gabrielhuav.pow.features.map_exterior.ui.components.CharacterSpriteManager.clearCaches()
            ovh.gabrielhuav.pow.features.map_exterior.ui.components.VehicleSpriteManager.clearCaches()
            ovh.gabrielhuav.pow.features.map_exterior.ui.components.PoliceSpriteManager.clearCaches()
            ovh.gabrielhuav.pow.features.map_exterior.ui.components.PoliceNpcSpriteManager.clearCaches()
            ovh.gabrielhuav.pow.features.map_exterior.ui.components.MapZombieSpriteManager.clearCaches()
            ovh.gabrielhuav.pow.features.interiores.zombies.ui.ZombieSpriteManager.clearCaches()
            // 🧹 Arte reconstruible cacheado en `:shared` (imágenes de menú, vistas previas del
            // selector). UNA sola llamada a propósito: si mañana aparece otra caché, se añade
            // dentro de `PowCaches` y aquí no hay que tocar nada. Ver su KDoc.
            ovh.gabrielhuav.pow.platform.PowCaches.liberarTodo()
        }
    }

    // Al pasar la app a segundo plano (botón home, multitarea, pantalla apagada, etc.):
    //  1. AUTO-GUARDADO del Modo Historia: si estamos en campaña, persistimos el estado
    //     completo en el slot activo para no perder el progreso (antes solo se guardaba
    //     al salir explícitamente al menú → si cerrabas la app empezabas de 0).
    //  2. Detenemos TODO el audio (incl. la música del Modo Historia, que seguía sonando
    //     en segundo plano). Se reanuda en onResume.
    override fun onPause() {
        worldMapViewModel.survivalAppResumed = false
        super.onPause()
        if (worldMapViewModel.inCampaign) {
            worldMapViewModel.saveGame(this, worldMapViewModel.campaignSlot, auto = true)
        }
        ovh.gabrielhuav.pow.features.audio.SoundManager.getInstance(this).pauseAllForBackground()
    }

    // Al volver al primer plano: reanuda las pistas que estaban sonando antes de salir.
    override fun onResume() {
        super.onResume()
        worldMapViewModel.survivalAppResumed = true
        ovh.gabrielhuav.pow.features.audio.SoundManager.getInstance(this).resumeAllFromBackground()
        hideNavigationBar()
    }

    // 🆕 (2026-12-03) PANTALLA COMPLETA: se oculta la barra de navegación (inicio / atrás / recientes)
    // para no salir del juego por accidente al pelear o elegir personajes. Deslizar desde el borde
    // solo la muestra un momento (no ejecuta inicio); se vuelve a ocultar sola.
    private fun hideNavigationBar() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.navigationBars())
    }

    // Diálogos, teclado o volver de otra app pueden mostrarla de nuevo: se oculta al recuperar el foco.
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideNavigationBar()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // EDGE-TO-EDGE (Play Console / Android 15+): con targetSdk 35+ el sistema fuerza el dibujo
        // de borde a borde. Llamarlo aquí lo activa de forma CONSISTENTE en TODAS las versiones de
        // Android (no solo 15+) y resuelve el aviso "la pantalla de borde a borde puede no mostrarse
        // para todos los usuarios". Las pantallas Compose ya respetan las barras con systemBarsPadding().
        // ⚠️ Los estilos van EXPLICITOS. `enableEdgeToEdge()` sin argumentos usa `SystemBarStyle.auto`,
        // que elige el color de los iconos del sistema segun el tema del DISPOSITIVO — y el juego pinta
        // su propia paleta oscura SIEMPRE, tambien con el telefono en modo claro. Medido en un
        // emulador Android 15 en modo claro: reloj, bateria y los tres botones de navegacion salian
        // NEGROS sobre el fondo vino de la app, practicamente ilegibles. `dark(...)` significa "fondo
        // oscuro" -> iconos CLAROS, que es lo correcto en todas las pantallas de este juego.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        // En navegacion de tres botones, evita el bloque opaco que Android agrega por contraste.
        // Los controles interactivos ya aplican systemBarsPadding; el fondo puede ocupar el borde.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        hideNavigationBar()
        configureOsmdroid()
        unregisterDebugScenarios = DebugScenarioReceiver.register(this, worldMapViewModel)
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        checkPermissionsAndFetchLocation()
        // Si ya había sesión de Google/Firebase (app reabierta), repuebla AuthSession + refresca token.
        authManager.restoreSession()

        setContent {
            PolitecnicoOpenWorldTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppNavGraph(
                        activity = this@MainActivity,
                        worldMapViewModel = worldMapViewModel,
                        settingsViewModel = settingsViewModel,
                        collectiblesViewModel = collectiblesViewModel,
                        authManager = authManager,
                        campaignRepository = campaignRepository
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        unregisterDebugScenarios?.invoke()
        super.onDestroy()
    }

    private fun configureOsmdroid() {
        val osmDir = File(filesDir, "osmdroid")
        val osmDirReady = osmDir.mkdirs() || osmDir.exists()
        Configuration.getInstance().apply {
            // Las rutas se fijan ANTES de load(): sin ellas osmdroid sondea el almacenamiento externo
            // (crea y borra un archivo por volumen) en el hilo principal, ~6 s por arranque en un Motorola.
            if (osmDirReady) {
                osmdroidBasePath  = osmDir
                osmdroidTileCache = File(osmDir, "tiles")
            }
            load(this@MainActivity, PreferenceManager.getDefaultSharedPreferences(this@MainActivity))
            userAgentValue = packageName
            // load() puede reescribir las rutas desde las preferencias: se reafirman.
            if (osmDirReady) {
                osmdroidBasePath  = osmDir
                osmdroidTileCache = File(osmDir, "tiles")
            }
            expirationOverrideDuration  = 1000L * 60 * 60 * 24 * 30
            tileFileSystemCacheMaxBytes = 500L * 1024 * 1024
            tileDownloadThreads         = 4
            tileDownloadMaxQueueSize    = 50
        }
    }

    private fun checkPermissionsAndFetchLocation() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
            == PackageManager.PERMISSION_GRANTED) {
            fetchCurrentLocation()
        } else {
            requestPermissionLauncher.launch(arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            ))
        }
    }

    private fun fetchCurrentLocation() {
        // SPAWN FIJO EN ESCOM: el juego siempre arranca en el punto del teletransporte
        // "ESCOM" (ver TeleportCatalog), sin depender del GPS real del dispositivo. Antes
        // se spawneaba en la ubicación GPS; ahora ESCOM es el punto de inicio canónico.
        aparecer()
    }

    /** El mundo 3D empieza en la UAM Azcapotzalco (primer campus en 3D); los demás estilos, en la ESCOM. */
    private fun aparecer() {
        val estilo = ovh.gabrielhuav.pow.data.repository.SettingsRepository(this).getGameStyle()
        if (estilo == ovh.gabrielhuav.pow.domain.models.settings.GameStyle.MUNDO_3D) worldMapViewModel.updateInitialLocation(Inicio3d.LAT, Inicio3d.LON)
        else worldMapViewModel.updateInitialLocation(SPAWN_ESCOM_LAT, SPAWN_ESCOM_LON)
    }
}
