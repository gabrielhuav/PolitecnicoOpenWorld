package ovh.gabrielhuav.pow

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.window.ComposeUIViewController
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import ovh.gabrielhuav.pow.data.repository.CollectibleRepository
import ovh.gabrielhuav.pow.data.repository.iosSettingsRepository
import ovh.gabrielhuav.pow.data.cache.RoadNetworkCache
import ovh.gabrielhuav.pow.data.local.room.crearPowDatabase
import ovh.gabrielhuav.pow.domain.platform.POLITICA_PRIVACIDAD_IOS_URL
import ovh.gabrielhuav.pow.features.main_menu.ui.CollectiblesScreen
import ovh.gabrielhuav.pow.features.main_menu.ui.IosMainMenuController
import ovh.gabrielhuav.pow.features.main_menu.ui.MainMenuScreen
import ovh.gabrielhuav.pow.features.main_menu.viewmodel.CollectiblesViewModel
import ovh.gabrielhuav.pow.features.map_exterior.ui.MapaMundoIos
import ovh.gabrielhuav.pow.features.settings.aplicarIdiomaIos
import ovh.gabrielhuav.pow.features.settings.ui.SettingsScreen
import ovh.gabrielhuav.pow.features.settings.viewmodel.SettingsViewModel
import ovh.gabrielhuav.pow.features.streetfighter.ui.StreetFighterGameController
import ovh.gabrielhuav.pow.features.streetfighter.ui.StreetFighterScreenCommon
import ovh.gabrielhuav.pow.features.streetfighter.viewmodel.IosStreetFighterEnvironment
import ovh.gabrielhuav.pow.features.streetfighter.viewmodel.StreetFighterViewModel
import ovh.gabrielhuav.pow.platform.log.instalarRegistroDeFallosIos
import ovh.gabrielhuav.pow.platform.memoria.instalarAvisoDeMemoriaIos
import ovh.gabrielhuav.pow.platform.orientacion.ForzarHorizontal
import platform.UIKit.UIViewController

/**
 * 🍏 LA APP DE iOS. Punto de entrada único que Swift consume:
 *
 * ```swift
 * PowAppIosKt.crearAppIos()   // devuelve un UIViewController
 * ```
 *
 * ## Por qué UN SOLO `ComposeUIViewController`
 *
 * La navegación es estado de Compose, no de SwiftUI. Si cada pantalla fuese su propio
 * `UIViewController`, tendríamos DOS árboles de navegación (el de SwiftUI y el de Compose) que hay
 * que mantener en sincronía a mano — y al volver de una pantalla se queda un host encima del otro.
 * Con un host único no puede pasar: cambiar de pantalla es cambiar una variable.
 *
 * ## Qué modos aparecen
 *
 * Los decide **`PowModos.kt`**, no este archivo. En iOS eso deja AJUSTES, COLECCIONABLES y
 * TITULACIÓN POR COMBATE; Mundo Libre, Modo Historia y Multijugador ni se pintan. Si algún día uno de esos
 * modos llega a iOS, se cambia el catálogo (y su test), no esta navegación.
 */
fun crearAppIos(): UIViewController {
    // Antes que nada: si una excepción de Kotlin cierra la app, que el registro del sistema diga
    // cuál fue (marca POW-CRASH) y el informe de fallo traiga su pila. Ver FallosIos.kt.
    instalarRegistroDeFallosIos()
    instalarAvisoDeMemoriaIos()
    return ComposeUIViewController { PowAppIos() }
}

/** Las pantallas que iOS puede mostrar hoy. */
private enum class Pantalla { MENU, AJUSTES, COLECCIONABLES, PELEA, MAPA }

@Composable
private fun PowAppIos() {
    // Al cambiar de idioma se incrementa y `key(...)` reconstruye TODO el árbol, que es lo más
    // parecido al `activity.recreate()` de Android que se puede hacer aquí.
    var generacion by remember { mutableStateOf(0) }

    key(generacion) { ContenidoApp { generacion++ } }
}

@Composable
private fun ContenidoApp(alCambiarIdioma: () -> Unit) {
    var pantalla by remember { mutableStateOf(Pantalla.MENU) }

    // 🧪 Solo en Debug y si se pide al lanzar la app: ver AutojuegoDePrueba.kt.
    val autojuego = remember { AutojuegoDePrueba.siSePidio() }
    if (autojuego != null && pantalla == Pantalla.MENU) {
        LaunchedEffect(Unit) {
            delay(3.seconds)
            pantalla = Pantalla.PELEA
        }
    }

    // ── Dependencias, creadas UNA vez y compartidas por toda la sesión ──────────────────────────
    // Mismo `NSUserDefaults` que `IosStreetFighterEnvironment`: por eso el Modo Desarrollador que se
    // activa en Ajustes desbloquea los peleadores sin una línea de código de sincronización.
    val ajustes = remember { SettingsViewModel(iosSettingsRepository()) }

    // La BD vive lo que vive la app. Se cierra al destruir el host para no dejar el fichero abierto.
    val baseDatos = remember { crearPowDatabase() }
    DisposableEffect(Unit) { onDispose { baseDatos.close() } }
    val coleccionables = remember {
        CollectiblesViewModel(CollectibleRepository(baseDatos.collectibleDao()))
    }
    // 🗺️ La caché de la red de calles (celdas de ~2 km, TTL 7 días). La MISMA clase que Android:
    // sin ella iOS le pedía la red entera a Overpass en cada arranque y se comía un 429.
    val cacheCalles = remember { RoadNetworkCache(baseDatos.roadNetworkDao()) }

    when (pantalla) {
        Pantalla.MENU -> MainMenuScreen(
            // 🌎 En la build de la App Store (`MODOS_EN_OBRAS_VISIBLES = false`) el menú NO pinta
            // MUNDO LIBRE, así que esta ruta no se alcanza. Se conserva para builds locales de
            // comparación: con el interruptor encendido, el botón EN OBRAS abre la vista previa del
            // mapa (ver `IosMainMenuController.mundoTieneVistaPrevia`).
            onNavigateToMap = { _, _ -> pantalla = Pantalla.MAPA },
            onNavigateToStory = {},
            onNavigateToSettings = { pantalla = Pantalla.AJUSTES },
            onNavigateToCollectibles = { pantalla = Pantalla.COLECCIONABLES },
            onNavigateToStreetFighter = { pantalla = Pantalla.PELEA },
            controller = remember { IosMainMenuController(iosSettingsRepository()) },
        )

        Pantalla.AJUSTES -> SettingsScreen(
            controller = ajustes,
            onNavigateBack = { pantalla = Pantalla.MENU },
            onExitToMainMenu = { pantalla = Pantalla.MENU },
            // El equivalente iOS de `activity.recreate()` de Android. Ver `aplicarIdiomaIos`:
            // guarda `AppleLanguages`, que es lo que el sistema mira para elegir `values-en`.
            // Sin esto el desplegable dice "English" y los textos se quedan en español.
            onLanguageApplied = { tag ->
                aplicarIdiomaIos(tag)
                // Rehace el árbol de Compose para que los `stringResource` se vuelvan a resolver.
                alCambiarIdioma()
            },
            // `accountContent = null` esconde la sección de Cuenta: en iOS no hay Google Sign-In.
            accountContent = null,
            // 🍏 Sin Cuenta, el enlace a la política va en su propia pestaña (Guideline 5.1.1(i): en la
            // ficha Y dentro de la app). Es la página de iOS en gh-pages, no la de Google Play.
            privacyPolicyUrl = POLITICA_PRIVACIDAD_IOS_URL,
        )

        // 🌎 Vista previa del mapa. NO es el mundo jugable: sin jugador, NPCs ni landmarks,
        // porque el puente JS ↔ nativo todavía no existe en iOS.
        // 🗺️ La caché de calles se le PASA, no la crea el mapa: así vive lo que vive la sesión y
        // no se vuelve a consultar Room en cada entrada al mundo.
        Pantalla.MAPA -> MapaMundoIos(
            cacheCalles = cacheCalles,
            alVolver = { pantalla = Pantalla.MENU },
        )

        Pantalla.COLECCIONABLES -> CollectiblesScreen(
            controller = coleccionables,
            onBack = { pantalla = Pantalla.MENU },
        )

        Pantalla.PELEA -> {
            // La ruta completa debe girar al entrar, también con el iPhone bloqueado al duplicar.
            // Al volver al menú se libera la orientación mediante el efecto de esta costura.
            ForzarHorizontal()
            val motor = recordarMotorDePeleaIos()
            if (autojuego != null) {
                LaunchedEffect(motor) {
                    autojuego.visitar(motor)
                    pantalla = Pantalla.MENU
                }
            }
            StreetFighterScreenCommon(
                onExitToMap = { pantalla = Pantalla.MENU },
                controller = remember(motor) { StreetFighterGameController(motor) },
            )
        }
    }
}

/** El bucle del motor sigue activo hasta cancelar su scope al salir de la pantalla. */
@Composable
internal fun recordarMotorDePeleaIos(): StreetFighterViewModel {
    val motor = remember { StreetFighterViewModel(IosStreetFighterEnvironment()) }
    DisposableEffect(motor) { onDispose { motor.clear() } }
    return motor
}
