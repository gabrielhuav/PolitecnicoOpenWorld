package ovh.gabrielhuav.pow.features.map_exterior.world3d

import android.content.Context
import android.opengl.GLSurfaceView
import android.view.Choreographer
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import ovh.gabrielhuav.pow.domain.models.geo.GeoPoint
import ovh.gabrielhuav.pow.domain.models.campaign.side.SideMissions
import ovh.gabrielhuav.pow.domain.models.map.ActiveCollectible
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.WorldMapState
import ovh.gabrielhuav.pow.ui.components.ControlesTenues
import ovh.gabrielhuav.pow.ui.components.avisaToque
import kotlin.math.min

/**
 * Superficie OpenGL que pide un cuadro nuevo al ritmo de la calidad elegida, no al de la pantalla. También lleva el paso del
 * sonido: mientras está a la vista se oye el mundo y en cuanto deja de estarlo se calla.
 */
internal class Superficie3d(contexto: Context, private val motor: Motor3d, render: Render3d, estado: () -> WorldMapState) :
    GLSurfaceView(contexto), Choreographer.FrameCallback {
    private var activa = false
    private var ultimo = 0L
    private var ultimoSonido = 0L
    /** Se crea una vez: encolar en el hilo de dibujo no debe dejar basura en cada vuelta. */
    private val sonar = Runnable { motor.sonar(estado()) }

    init {
        setEGLContextClientVersion(2)
        setEGLConfigChooser(8, 8, 8, 0, 0, 0)
        preserveEGLContextOnPause = true
        setRenderer(render)
        renderMode = RENDERMODE_WHEN_DIRTY
    }

    fun animar(si: Boolean) {
        if (si == activa) return
        activa = si
        if (si) { motor.sonido.encender(this); onResume(); Choreographer.getInstance().postFrameCallback(this) } else { motor.sonido.apagar(this); onPause() }
    }

    override fun doFrame(frameTimeNanos: Long) {
        if (!activa) return
        Choreographer.getInstance().postFrameCallback(this)
        if (frameTimeNanos - ultimo < NANOS / motor.calidad.fps - HOLGURA) return
        ultimo = frameTimeNanos
        requestRender()
        if (frameTimeNanos - ultimoSonido < NANOS_SONIDO - HOLGURA) return
        ultimoSonido = frameTimeNanos
        queueEvent(sonar)
    }

    private companion object {
        const val NANOS = 1_000_000_000L
        /** El sonido se pone al día diez veces por segundo: más no se nota. */
        const val NANOS_SONIDO = NANOS / 10
        /** Margen para no saltarse un cuadro por unas décimas de milisegundo. */
        const val HOLGURA = 4_000_000L
    }
}

/**
 * El mundo 3D a pantalla completa. Lee el estado del juego directamente del flujo en el hilo de dibujo: aquí no se
 * recompone nada por cuadro. Arrastrar en cualquier parte libre gira la cámara.
 */
@Composable
internal fun MundoVista3d(motor: Motor3d, estado: () -> WorldMapState, uiState: WorldMapState, marcadores: List<Marcador3d>, tenues: ControlesTenues? = null) {
    val render = remember(motor) { Render3d(motor, estado) }
    val duenio = LocalLifecycleOwner.current
    val superficie = remember { arrayOfNulls<Superficie3d>(1) }
    val ruta = remember(uiState.routeWaypoints, uiState.showDestinationRoute, uiState.campaignRouteWaypoints) {
        plana(if (uiState.showDestinationRoute && uiState.routeWaypoints.size > 1) uiState.routeWaypoints else uiState.campaignRouteWaypoints)
    }
    LaunchedEffect(marcadores) { render.marcadores = marcadores }
    LaunchedEffect(ruta) { render.ruta = ruta }
    DisposableEffect(duenio) {
        val o = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_RESUME) superficie[0]?.animar(true)
            if (e == Lifecycle.Event.ON_PAUSE) superficie[0]?.animar(false)
        }
        duenio.lifecycle.addObserver(o)
        onDispose { duenio.lifecycle.removeObserver(o); superficie[0]?.animar(false) }
    }
    AndroidView(
        factory = { c ->
            Superficie3d(c, motor, render, estado).also {
                superficie[0] = it
                if (duenio.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) it.animar(true)
            }
        },
        modifier = Modifier.fillMaxSize(),
        onRelease = { it.animar(false) },
    )
    // Tocar el mundo también prende los controles: así quien los perdió de vista los encuentra.
    Box(Modifier.fillMaxSize().then(if (tenues != null) Modifier.avisaToque(tenues) else Modifier).girarCamara(motor.camara))
}

/** Un dedo sobre el mundo gira la cámara; los botones y la palanca van encima y no pasan por aquí. */
private fun Modifier.girarCamara(camara: Camara3d): Modifier = pointerInput(camara) {
    awaitEachGesture {
        val dedo = awaitFirstDown(requireUnconsumed = true).id
        val escala = GIRO_POR_LADO / min(size.width, size.height).coerceAtLeast(1)
        while (true) {
            val c = awaitPointerEvent().changes.firstOrNull { it.id == dedo } ?: break
            if (!c.pressed) break
            val d = c.positionChange()
            if (d.x != 0f || d.y != 0f) { camara.girar(d.x * escala, -d.y * escala * 0.7f); c.consume() }
        }
    }
}

/** Radianes que gira la cámara al arrastrar el dedo lo que mide el lado corto de la pantalla. */
private const val GIRO_POR_LADO = 2.9f

private fun plana(l: List<GeoPoint>): DoubleArray = DoubleArray(l.size * 2) { if (it % 2 == 0) l[it / 2].latitude else l[it / 2].longitude }

/** Desde aquí se señalan las estaciones de Metro (naranja) y Metrobús (rojo). */
private const val METROS_ESTACION = 400.0

/** Desde aquí se señalan las puertas de los edificios. */
private const val METROS_PUERTA = 180.0

private fun metrosEntre(a: GeoPoint, b: GeoPoint): Double {
    val dz = (a.latitude - b.latitude) * 111_320.0
    val dx = (a.longitude - b.longitude) * 111_320.0 * kotlin.math.cos(Math.toRadians(a.latitude))
    return kotlin.math.sqrt(dx * dx + dz * dz)
}

/** Objetivos, destino, coleccionables y botín que se señalan en el mundo y en el minimapa. */
@Composable
internal fun recordarMarcadores3d(uiState: WorldMapState, coleccionables: List<ActiveCollectible>, botiquin: GeoPoint, puertas: List<PuertaEdificio3d>): List<Marcador3d> {
    val objetivo = uiState.currentObjective; val destino = uiState.destinationMarker
    val conBotiquin = SideMissions.medkitOnMap(objetivo?.id, uiState.objectiveDone)
    // Cada ~100 m se vuelve a ver qué estaciones quedan cerca.
    val aqui = uiState.currentLocation
    val celda = aqui?.let { Pair((it.latitude * 1000).toInt(), (it.longitude * 1000).toInt()) }
    val estaciones = remember(celda, uiState.metroStations, uiState.metrobusStations, puertas) {
        if (aqui == null) emptyList() else buildList {
            fun cerca(p: GeoPoint) = metrosEntre(aqui, p) < METROS_ESTACION
            for (m in uiState.metroStations) if (cerca(m.location)) add(Marcador3d("flecha_objetivo", m.location.latitude, m.location.longitude, 1f, 0.45f, 0.05f, columna = true))
            for (m in uiState.metrobusStations) if (cerca(m.location)) add(Marcador3d("flecha_objetivo", m.location.latitude, m.location.longitude, 0.9f, 0.12f, 0.12f, columna = true))
            for (p in puertas) if (metrosEntre(aqui, p.lugar) < METROS_PUERTA) add(Marcador3d("flecha_objetivo", p.lugar.latitude, p.lugar.longitude, 0.3f, 0.95f, 0.5f, columna = false))
        }
    }
    return remember(objetivo, destino, coleccionables, conBotiquin, estaciones) {
        buildList {
            addAll(estaciones)
            objetivo?.let { add(Marcador3d("flecha_objetivo", it.targetLat, it.targetLon, 1f, 0.78f, 0.15f, columna = true)) }
            destino?.let { add(Marcador3d("flecha_objetivo", it.latitude, it.longitude, 0.75f, 0.35f, 1f, columna = true)) }
            if (conBotiquin) add(Marcador3d("botiquin", botiquin.latitude, botiquin.longitude, 0.95f, 0.25f, 0.25f, columna = false))
            for (c in coleccionables) add(Marcador3d("coleccionable", c.latitude, c.longitude, 0.35f, 0.85f, 1f, columna = false))
        }
    }
}
