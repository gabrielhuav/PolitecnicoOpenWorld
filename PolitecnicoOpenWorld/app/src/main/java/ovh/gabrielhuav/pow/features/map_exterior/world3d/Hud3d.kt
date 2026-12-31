package ovh.gabrielhuav.pow.features.map_exterior.world3d

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import ovh.gabrielhuav.pow.R
import ovh.gabrielhuav.pow.domain.models.map.NpcType
import ovh.gabrielhuav.pow.features.map_exterior.viewmodel.WorldMapState
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

// Lo que se ve encima del mundo 3D y no existe en los otros mapas: minimapa con vida, nombre del lugar, hora,
// velocímetro y los botones Vista / Saltar / girar cámara. Los controles de caminar, manejar y pelear son los de siempre.

private val DORADO = Color(0xFFFFC83D)
private val FONDO = Color(0xB3120E1C)
private val SOMBRA_TEXTO = TextStyle(shadow = androidx.compose.ui.graphics.Shadow(Color.Black, Offset(2f, 2f), 3f))
private val MINIMAPA = 96.dp
private val ORILLA = 10.dp

/** Alto que ocupa el minimapa arriba a la izquierda: los demás widgets se ponen debajo. */
internal val ALTO_BLOQUE_MAPA = MINIMAPA + ORILLA + 8.dp
/** En vertical, el objetivo de la campaña baja para no taparse con el minimapa ni con los botones de cámara. */
private val ALTO_OBJETIVO_VERTICAL = ALTO_BLOQUE_MAPA + 6.dp

/** Entre el letrero y los botones de cámara solo cabe el objetivo en pantallas anchas: en las demás también baja. */
@Composable
internal fun altoObjetivo3d() = if (LocalConfiguration.current.screenWidthDp < ANCHO_HOLGADO) ALTO_OBJETIVO_VERTICAL else 8.dp
private const val ANCHO_HOLGADO = 800

@Composable
internal fun BoxScope.Hud3d(motor: Motor3d, uiState: WorldMapState, vida: Float, lugar: String, marcadores: List<Marcador3d>) {
    PantallaCompleta()
    if (uiState.showMissionFailed) return // el aviso ocupa la pantalla
    val vertical = LocalConfiguration.current.orientation == Configuration.ORIENTATION_PORTRAIT
    Row(Modifier.align(Alignment.TopStart).padding(top = ORILLA, start = ORILLA), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Minimapa3d(motor, uiState, vida, marcadores)
        // En vertical arriba están los botones de cámara: el letrero empieza más abajo.
        Column(Modifier.padding(top = if (vertical) 48.dp else 2.dp).widthIn(max = if (vertical) 200.dp else 185.dp)) {
            if (lugar.isNotBlank()) Text(lugar, color = Color.White, fontSize = 14.sp, lineHeight = 16.sp, fontWeight = FontWeight.Black, style = SOMBRA_TEXTO, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(String.format(Locale.US, "%02d:00", uiState.gameHour), color = DORADO, fontSize = 13.sp, fontWeight = FontWeight.Bold, style = SOMBRA_TEXTO)
            if (uiState.wantedLevel > 0) Estrellas3d(uiState.wantedLevel)
            // Las calles y las huellas de los edificios son suyas (ODbL): el crédito va junto al minimapa.
            Text("© OpenStreetMap", color = Color.White.copy(alpha = 0.55f), fontSize = 8.sp, lineHeight = 10.sp, style = SOMBRA_TEXTO)
        }
    }
    BotonesCamara3d(motor)
    if (uiState.isDriving) Velocimetro3d(uiState)
    else if (!uiState.showWastedScreen) BotonSaltar(motor, uiState, vertical)
}

/** Sin barra de estado mientras se juega en 3D: el mundo ocupa toda la pantalla. Al salir vuelve a verse. */
@Composable
private fun PantallaCompleta() {
    val raiz = LocalView.current
    DisposableEffect(raiz) {
        var c: Context? = raiz.context
        while (c is ContextWrapper && c !is Activity) c = c.baseContext
        val barras = (c as? Activity)?.window?.let { WindowCompat.getInsetsController(it, raiz) }
        barras?.hide(WindowInsetsCompat.Type.statusBars())
        onDispose { barras?.show(WindowInsetsCompat.Type.statusBars()) }
    }
}

/** Nivel de búsqueda junto al minimapa; la última estrella ganada parpadea. */
@Composable
private fun Estrellas3d(nivel: Int) {
    var prendida by remember { mutableStateOf(true) }
    LaunchedEffect(nivel) { while (isActive) { prendida = !prendida; delay(350) } }
    Row(Modifier.padding(top = 1.dp), horizontalArrangement = Arrangement.spacedBy(1.dp)) {
        repeat(5) { i ->
            val color = if (i < nivel - 1 || (i == nivel - 1 && prendida)) DORADO else Color.White.copy(alpha = 0.35f)
            Text("★", color = color, fontSize = 19.sp, lineHeight = 21.sp, fontWeight = FontWeight.Black, style = SOMBRA_TEXTO)
        }
    }
}

@Composable
private fun BoxScope.Velocimetro3d(uiState: WorldMapState) {
    Row(Modifier.align(Alignment.BottomCenter).padding(bottom = 14.dp), verticalAlignment = Alignment.Bottom) {
        Text(Movimiento3d.kmh(uiState.vehicleSpeed).toString(), color = Color.White, fontSize = 38.sp, fontWeight = FontWeight.Black, style = SOMBRA_TEXTO)
        Text(" km/h", color = DORADO, fontSize = 13.sp, fontWeight = FontWeight.Bold, style = SOMBRA_TEXTO, modifier = Modifier.padding(bottom = 7.dp))
    }
}

@Composable
private fun BoxScope.BotonesCamara3d(motor: Motor3d) {
    var vista by remember { mutableStateOf(motor.camara.vista) }
    LaunchedEffect(motor) { while (isActive) { vista = motor.camara.vista; delay(300) } }
    Row(
        Modifier.align(Alignment.TopEnd).padding(top = 16.dp, end = 74.dp), horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BotonGiro(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.m3d_turn_left)) { motor.camara.girar(-it, 0f) }
        Column(
            Modifier.widthIn(min = 84.dp).clip(RoundedCornerShape(12.dp)).background(FONDO).border(1.5.dp, DORADO.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                .clickable { vista = vista.siguiente(); motor.cambiarVista(vista) }.padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(stringResource(R.string.m3d_view), color = DORADO, fontSize = 13.sp, fontWeight = FontWeight.Black)
            Text(
                stringResource(
                    when (vista) {
                        Vista3d.TERCERA -> R.string.m3d_view_third
                        Vista3d.PRIMERA -> R.string.m3d_view_first
                        Vista3d.CHINATOWN -> R.string.m3d_view_top
                    },
                ),
                color = Color.White, fontSize = 10.sp,
            )
        }
        BotonGiro(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.m3d_turn_right)) { motor.camara.girar(it, 0f) }
    }
}

/** A un lado de A/B/X/Y con el teléfono acostado; arriba de ellos en vertical. */
@Composable
private fun BoxScope.BotonSaltar(motor: Motor3d, uiState: WorldMapState, vertical: Boolean) {
    val orilla = if (vertical) 22.dp else ANCHO_BOTONES
    Box(
        Modifier.align(if (uiState.swapControls) Alignment.BottomStart else Alignment.BottomEnd)
            .padding(start = orilla, end = orilla, bottom = if (vertical) 232.dp else 26.dp)
            .clip(CircleShape).background(FONDO).border(1.5.dp, DORADO.copy(alpha = 0.7f), CircleShape)
            .clickable { motor.escena.saltar() }.padding(horizontal = 15.dp, vertical = 14.dp),
    ) { Text(stringResource(R.string.m3d_jump), color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Black) }
}

/** Lo que ocupan los botones A/B/X/Y desde la orilla con el teléfono acostado. */
private val ANCHO_BOTONES = 222.dp

/** Botón que gira la cámara mientras se mantiene apretado. */
@Composable
private fun BotonGiro(icono: ImageVector, texto: String, girar: (Float) -> Unit) {
    var apretado by remember { mutableStateOf(false) }
    val accion by rememberUpdatedState(girar)
    LaunchedEffect(apretado) {
        var antes = 0L
        while (apretado && isActive) withFrameNanos { t ->
            if (antes != 0L) accion((t - antes) / 1e9f * 2.1f)
            antes = t
        }
    }
    Box(
        Modifier.size(40.dp).clip(CircleShape).background(FONDO).pointerInput(Unit) {
            awaitEachGesture { awaitFirstDown().consume(); apretado = true; waitForUpOrCancellation(); apretado = false }
        },
        contentAlignment = Alignment.Center,
    ) { Icon(icono, texto, tint = Color.White) }
}

/** Mapa pequeño dibujado una vez por zona; al moverse solo se recorta y se gira. */
private class PlanoMini(val imagen: ImageBitmap, val x: Float, val z: Float, val mundo: Mundo3d)

@Composable
private fun Minimapa3d(motor: Motor3d, uiState: WorldMapState, vida: Float, marcadores: List<Marcador3d>) {
    var plano by remember { mutableStateOf<PlanoMini?>(null) }
    LaunchedEffect(motor) {
        while (isActive) {
            val m = motor.mundo; val s = motor.escena.seguido; val p = plano
            if (m != null && (p == null || p.mundo !== m || abs(p.x - s.x) > REPINTAR || abs(p.z - s.z) > REPINTAR)) {
                val x = s.x; val z = s.z
                plano = withContext(Dispatchers.Default) { PlanoMini(pintarPlano(m, x, z), x, z, m) }
            }
            delay(700)
        }
    }
    // Un número que cambia ~15 veces por segundo y solo se lee al dibujar: gira el mapa sin recomponer nada.
    var cuadro by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (isActive) { cuadro++; delay(66) } }
    val estado by rememberUpdatedState(uiState)
    val marcas by rememberUpdatedState(marcadores)
    val salud by rememberUpdatedState(vida)
    Canvas(Modifier.size(MINIMAPA)) {
        cuadro.hashCode()
        val s = motor.escena.seguido; val yaw = motor.camara.yaw
        val radio = size.minDimension / 2f; val c = center; val interior = radio - 7.dp.toPx()
        val escala = interior / METROS_VISIBLES
        drawCircle(Color(0xFF23202E), interior, c)
        val circulo = Path().apply { addOval(androidx.compose.ui.geometry.Rect(c, interior)) }
        drawContext.canvas.save(); drawContext.canvas.clipPath(circulo)
        rotate(-yaw * 180f / PI.toFloat(), c) {
            plano?.let { p ->
                val lado = LADO_PLANO * escala
                translate(c.x + (p.x - s.x) * escala - lado / 2f, c.y + (p.z - s.z) * escala - lado / 2f) {
                    drawImage(p.imagen, dstSize = androidx.compose.ui.unit.IntSize(lado.toInt(), lado.toInt()), filterQuality = androidx.compose.ui.graphics.FilterQuality.Low)
                }
            }
        }
        drawContext.canvas.restore()
        puntos(motor, estado, marcas, c, interior, escala, s, yaw)
        flechaJugador(c, normalizarAngulo(s.rumbo - yaw))
        val n = Offset(c.x - sin(yaw) * interior, c.y - cos(yaw) * interior)
        drawCircle(Color.White, 3.dp.toPx(), n); drawCircle(Color(0xFFD32F2F), 2.dp.toPx(), n)
        anilloVida(c, radio - 3.dp.toPx(), salud)
    }
}

private fun DrawScope.anilloVida(c: Offset, r: Float, vida: Float) {
    val f = (vida / 100f).coerceIn(0f, 1f)
    val caja = Size(r * 2, r * 2); val esquina = Offset(c.x - r, c.y - r); val ancho = Stroke(5.dp.toPx(), cap = StrokeCap.Butt)
    drawArc(Color(0xCC000000), 0f, 360f, false, esquina, caja, style = Stroke(7.dp.toPx()))
    val color = if (f > 0.5f) Color(0xFF6FCF5B) else if (f > 0.25f) DORADO else Color(0xFFE5443A)
    drawArc(color, -90f, 360f * f, false, esquina, caja, style = ancho)
}

private fun DrawScope.flechaJugador(c: Offset, giro: Float) = rotate(giro * 180f / PI.toFloat(), c) {
    val r = 6.dp.toPx()
    val p = Path().apply { moveTo(c.x, c.y - r); lineTo(c.x + r * 0.72f, c.y + r * 0.8f); lineTo(c.x, c.y + r * 0.35f); lineTo(c.x - r * 0.72f, c.y + r * 0.8f); close() }
    drawPath(p, Color.Black, style = Stroke(2.5.dp.toPx())); drawPath(p, Color.White)
}

private fun DrawScope.puntos(motor: Motor3d, e: WorldMapState, marcas: List<Marcador3d>, c: Offset, r: Float, k: Float, s: Seguido3d, yaw: Float) {
    val m = motor.mundo ?: return
    val sy = sin(yaw); val cy = cos(yaw)
    fun punto(lat: Double, lon: Double, color: Color, dp: Float, pegado: Boolean) {
        val dx = m.proy.x(lon) - s.x; val dz = m.proy.z(lat) - s.z
        // Adelante de la cámara = arriba del mapa.
        var px = (dx * cy + dz * sy) * k; var py = (-dx * sy + dz * cy) * k
        val d = sqrt(px * px + py * py)
        if (d > r - 4f) {
            if (!pegado) return
            px *= (r - 4f) / d; py *= (r - 4f) / d
        }
        drawCircle(Color.Black, dp.dp.toPx() + 1.5f, Offset(c.x + px, c.y + py)); drawCircle(color, dp.dp.toPx(), Offset(c.x + px, c.y + py))
    }
    val rojo = (System.currentTimeMillis() / 250) % 2 == 0L
    for (n in e.npcs) when (n.type) {
        NpcType.POLICE_CAR, NpcType.POLICE_COP -> punto(n.location.latitude, n.location.longitude, if (rojo) Color(0xFFE53935) else Color(0xFF3D7BFF), 2.6f, true)
        NpcType.ZOMBIE -> punto(n.location.latitude, n.location.longitude, Color(0xFF7CB342), 2f, false)
        else -> Unit
    }
    for (x in marcas) punto(x.lat, x.lon, Color(x.r, x.g, x.b), if (x.columna) 3.6f else 2.4f, x.columna)
}

private const val METROS_VISIBLES = 95f
private const val LADO_PLANO = 460f
private const val PIXELES_PLANO = 512
private const val REPINTAR = 85f

private fun pintarPlano(m: Mundo3d, cx: Float, cz: Float): ImageBitmap {
    val b = android.graphics.Bitmap.createBitmap(PIXELES_PLANO, PIXELES_PLANO, android.graphics.Bitmap.Config.RGB_565)
    val k = PIXELES_PLANO / LADO_PLANO
    val lienzo = android.graphics.Canvas(b).apply { drawColor(0xFF4A4454.toInt()); scale(k, k); translate(LADO_PLANO / 2f - cx, LADO_PLANO / 2f - cz) }
    val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    fun cerca(l: FloatArray) = l[0] < cx + LADO_PLANO / 2 && l[2] > cx - LADO_PLANO / 2 && l[1] < cz + LADO_PLANO / 2 && l[3] > cz - LADO_PLANO / 2
    fun area(a: FloatArray, dx: Float, dz: Float, color: Int) {
        if (a.size < 6) return
        val camino = android.graphics.Path().apply { moveTo(a[0] + dx, a[1] + dz); for (i in 1 until a.size / 2) lineTo(a[i * 2] + dx, a[i * 2 + 1] + dz); close() }
        p.style = android.graphics.Paint.Style.FILL; p.color = color; lienzo.drawPath(camino, p)
    }
    for (h in m.plan.huellas) if (cerca(CiudadPlan.limites(h.p))) area(
        h.p, 0f, 0f,
        when (h.clase) {
            ClaseHuella.PARQUE, ClaseHuella.CANCHA -> 0xFF4C7A45.toInt()
            ClaseHuella.AGUA -> 0xFF3F7FA6.toInt()
            ClaseHuella.ESTACIONAMIENTO -> 0xFF5C5866.toInt()
            else -> 0xFF7A6F80.toInt()
        },
    )
    for (c in m.campus) area(c.perimetro, 0f, 0f, 0xFF4F7A48.toInt())
    p.style = android.graphics.Paint.Style.STROKE; p.strokeCap = android.graphics.Paint.Cap.ROUND; p.strokeJoin = android.graphics.Paint.Join.ROUND
    for (vuelta in 0..1) for (c in m.plan.calles) {
        val ave = c.tipo == TipoCalle.AVENIDA
        if ((vuelta == 1) != ave || !cerca(CiudadPlan.limites(c.p))) continue
        p.style = android.graphics.Paint.Style.STROKE
        p.color = if (ave) 0xFFE8B04A.toInt() else if (c.tipo == TipoCalle.PEATONAL) 0xFFB9AE93.toInt() else 0xFFDAD6E0.toInt()
        p.strokeWidth = if (ave) 9f else if (c.tipo == TipoCalle.PEATONAL) 2f else 6f
        val camino = android.graphics.Path().apply { moveTo(c.p[0], c.p[1]); for (i in 1 until c.nPuntos) lineTo(c.p[i * 2], c.p[i * 2 + 1]) }
        lienzo.drawPath(camino, p)
    }
    for (c in m.campus) for (e in c.paquete.cabecera.colisiones) if (e.h > 2f) area(e.p.toFloatArray(), c.dx, c.dz, 0xFFB79C86.toInt())
    return b.asImageBitmap()
}
