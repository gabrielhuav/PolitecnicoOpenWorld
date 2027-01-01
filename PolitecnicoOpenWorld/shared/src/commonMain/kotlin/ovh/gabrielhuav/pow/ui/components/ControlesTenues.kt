package ovh.gabrielhuav.pow.ui.components

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlin.math.max

// CONTROLES SOBRE EL MUNDO 3D: sin disco, casi transparentes, y a los 3 segundos sin tocar la pantalla se apagan otro poco.
// Solo los usa quien ponga [LocalEstiloTenue]. Los mapas planos, los interiores y el modo pelea no lo ponen y se ven como siempre.

/** Cuándo se apagan los controles, cuánto miden y cuánto mide lo que se toca. Sin nada de pantalla, para probarlo solo. */
object ReglasTenue {
    const val ESPERA_MS = 3_000L
    const val APAGAR_MS = 400L
    const val PRENDER_MS = 100L
    /** Diámetro de la palanca y del diamante con la escala de fábrica (los de siempre miden 180). */
    const val BASE_DP = 148f
    /** Lo mínimo que debe medir lo que se toca, aunque se dibuje más chico. */
    const val TOQUE_DP = 48f
    /** Botón y separación entre botones como fracción del diamante: los mismos 48 y 56 de 180 de siempre. */
    const val BOTON = 48f / 180f
    const val PASO = 56f / 180f

    /** Qué tan prendidos están (0 = en reposo, 1 = del todo) a los [ms] del último cambio, si entonces estaban en [desde]. */
    fun prendido(desde: Float, ms: Long, tocando: Boolean): Float = when {
        ms < PRENDER_MS -> desde + (1f - desde) * max(0L, ms) / PRENDER_MS
        tocando || ms <= ESPERA_MS -> 1f
        else -> (1f - (ms - ESPERA_MS) / APAGAR_MS.toFloat()).coerceAtLeast(0f)
    }

    /** Quien eligió su propia opacidad en el editor de controles la conserva: los suyos no se apagan solos. */
    fun seAtenua(opacidadElegida: Float): Boolean = opacidadElegida >= 1f

    /** Diámetro con la escala que eligió el jugador (la de Ajustes por la del editor). */
    fun tamanoDp(escala: Float): Float = BASE_DP * escala

    /** Lado de lo que se toca alrededor de un botón que se dibuja de [dibujadoDp]. */
    fun toqueDp(dibujadoDp: Float): Float = max(TOQUE_DP, dibujadoDp)
}

/** Lleva la cuenta de los dedos en la pantalla y de qué tan prendidos están los controles. Uno por pantalla: [recordarTenues]. */
@Stable
class ControlesTenues {
    /** 0 = en reposo, 1 = del todo. Se lee al dibujar: cambiar no recompone nada. */
    var prendido by mutableFloatStateOf(1f)
        private set
    private var dedos by mutableIntStateOf(0)
    private var cambios by mutableIntStateOf(0)

    fun apretar() { dedos++; cambios++ }
    fun soltar() { dedos = max(0, dedos - 1); cambios++ }
    /** Algo pide atención (un aviso, subir al coche): se prenden sin que nadie los toque. */
    fun despertar() { cambios++ }

    /** Solo pide cuadros mientras suben o bajan; los tres segundos de en medio los duerme. */
    internal suspend fun llevar() = snapshotFlow { Pair(cambios, dedos > 0) }.collectLatest { (_, tocando) ->
        val desde = prendido
        val inicio = withFrameMillis { it }
        animar(desde, inicio, tocando, ReglasTenue.PRENDER_MS)
        if (tocando) return@collectLatest
        delay(ReglasTenue.ESPERA_MS - ReglasTenue.PRENDER_MS)
        animar(desde, inicio, tocando, ReglasTenue.ESPERA_MS + ReglasTenue.APAGAR_MS)
    }

    private suspend fun animar(desde: Float, inicio: Long, tocando: Boolean, hasta: Long) {
        do {
            val ms = withFrameMillis { it } - inicio
            prendido = ReglasTenue.prendido(desde, ms, tocando)
        } while (ms < hasta)
    }
}

/** [avisos]: al cambiar cualquiera, los controles se prenden. */
@Composable
fun recordarTenues(vararg avisos: Any?): ControlesTenues {
    val c = remember { ControlesTenues() }
    LaunchedEffect(*avisos) { c.despertar() }
    LaunchedEffect(c) { c.llevar() }
    return c
}

/** Cómo se dibuja un bloque: [fuerza] < 1 lo hace todavía más tenue; [fijo] = no se apaga solo (ver [ReglasTenue.seAtenua]). */
@Stable
class EstiloTenue(val controles: ControlesTenues, val fuerza: Float = 1f, val fijo: Boolean = false) {
    /** Opacidad de ahora entre la de reposo y la de recién tocado. Léela al dibujar, no al componer. */
    fun alfa(lleno: Float, reposo: Float): Float = fuerza * (reposo + (lleno - reposo) * if (fijo) 1f else controles.prendido)
}

/** `null` = los controles de siempre, con su disco negro. */
val LocalEstiloTenue = staticCompositionLocalOf<EstiloTenue?> { null }

/** Prende los controles mientras haya un dedo aquí. No se queda con el toque: quien esté debajo lo recibe igual. */
fun Modifier.avisaToque(c: ControlesTenues): Modifier = pointerInput(c) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        c.apretar()
        try {
            do { val e = awaitPointerEvent(PointerEventPass.Initial) } while (e.changes.any { it.pressed })
        } finally {
            c.soltar()
        }
    }
}

/** Sombra de las letras: con ella se leen igual sobre concreto claro que de noche. */
val SombraTenue = TextStyle(shadow = Shadow(Color.Black.copy(alpha = 0.85f), Offset(0f, 1.5f), 5f))

private val TINTA = Color(0xFF120E1C)

/** Disco con contorno oscuro; el contorno es lo que lo separa de un piso claro. */
private fun DrawScope.disco(color: Color, radio: Float, fondo: Float, borde: Float) {
    drawCircle(color.copy(alpha = fondo.coerceIn(0f, 1f)), radio)
    drawCircle(TINTA.copy(alpha = borde.coerceIn(0f, 1f)), radio, style = Stroke(1.5.dp.toPx()))
}

/** La orilla de la palanca: un aro claro con otro oscuro por fuera, y nada adentro cuando nadie la toca. */
fun Modifier.aroTenue(e: EstiloTenue): Modifier = drawBehind {
    val r = size.minDimension / 2f - 1.5.dp.toPx()
    drawCircle(TINTA.copy(alpha = e.alfa(0.16f, 0f)), r)
    drawCircle(TINTA.copy(alpha = e.alfa(0.45f, 0.26f)), r, style = Stroke(3.dp.toPx()))
    drawCircle(Color.White.copy(alpha = e.alfa(0.60f, 0.34f)), r - 1.dp.toPx(), style = Stroke(1.5.dp.toPx()))
}

/** El pulgar de la palanca. */
fun Modifier.perillaTenue(e: EstiloTenue, apretada: Boolean): Modifier = drawBehind {
    disco(Color.White, size.minDimension / 2f - 1.dp.toPx(), if (apretada) 0.70f * e.fuerza else e.alfa(0.38f, 0.22f), e.alfa(0.55f, 0.32f))
}

/** Un botón de color de [diametro] al centro de su celda, que es más grande porque es lo que se toca. */
fun Modifier.botonTenue(e: EstiloTenue, color: Color, diametro: Dp, apretado: Boolean): Modifier = drawBehind {
    val r = diametro.toPx() / 2f * if (apretado) 0.90f else 1f
    disco(color, r, if (apretado) 0.95f else e.alfa(0.74f, 0.40f), e.alfa(0.55f, 0.36f))
}

/** Los botones del menú y de la cámara: fondo oscuro tenue con el dibujo en blanco encima. */
fun Modifier.botonOscuro(e: EstiloTenue, diametro: Dp): Modifier = drawBehind {
    val r = diametro.toPx() / 2f
    drawCircle(TINTA.copy(alpha = e.alfa(0.58f, 0.36f)), r)
    drawCircle(Color.White.copy(alpha = e.alfa(0.30f, 0.16f)), r, style = Stroke(1.dp.toPx()))
}

/** Letra o dibujo encima de un botón: se apaga menos que su fondo para que siempre se lea. */
fun Modifier.letraTenue(e: EstiloTenue): Modifier = graphicsLayer {
    alpha = e.alfa(1f, 0.80f).coerceIn(0f, 1f)
    compositingStrategy = CompositingStrategy.ModulateAlpha
}

/**
 * Cuatro botones en cruz y, si hay, uno al centro. Cada uno ocupa una celda de al menos [ReglasTenue.TOQUE_DP]; si el
 * jugador los hizo muy chicos las celdas se enciman un poco, pero ninguna se queda sin dónde tocar.
 */
@Composable
fun CruzTenue(
    tamano: Dp,
    modifier: Modifier = Modifier,
    arriba: @Composable () -> Unit,
    izquierda: @Composable () -> Unit,
    derecha: @Composable () -> Unit,
    abajo: @Composable () -> Unit,
    centro: @Composable () -> Unit = {},
) {
    val paso = tamano * ReglasTenue.PASO
    Box(modifier.requiredSize(tamano), contentAlignment = Alignment.Center) {
        centro()
        Box(Modifier.offset(y = -paso)) { arriba() }
        Box(Modifier.offset(x = -paso)) { izquierda() }
        Box(Modifier.offset(x = paso)) { derecha() }
        Box(Modifier.offset(y = paso)) { abajo() }
    }
}
