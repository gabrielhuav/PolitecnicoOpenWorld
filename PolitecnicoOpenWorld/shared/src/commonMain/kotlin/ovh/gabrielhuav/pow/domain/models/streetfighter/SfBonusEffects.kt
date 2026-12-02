package ovh.gabrielhuav.pow.domain.models.streetfighter

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

// Efectos PUROS del bonus stage: dependen solo del tiempo transcurrido (sin azar real ni estado),
// así el renderer puede repintarlos cualquier cantidad de veces y los tests los fijan exactos.
// Posiciones en px de JUEGO relativas al punto de origen que decida el renderer.

/** Una pieza de la ráfaga (dulce): desplazamiento, giro, qué sprite usar y su opacidad. */
data class SfBonusParticle(
    val dx: Float,
    val dy: Float,
    val rotationDeg: Float,
    val spriteIndex: Int,
    val alpha: Float,
)

/** Una mitad de la piñata rota: desplazamiento, giro y opacidad. */
data class SfBonusHalf(val dx: Float, val dy: Float, val rotationDeg: Float, val alpha: Float)

object SfBonusEffects {
    /** Vida de la ráfaga de dulces tras romper la piñata. */
    const val BURST_LIFE_MS = 1_800L

    /** Vida de las mitades de la piñata (caen y se desvanecen). */
    const val HALVES_LIFE_MS = 1_800L

    private const val GRAVITY = 360f              // px/s²
    private const val HALF_SPEED_X = 34f          // px/s: cuánto se separan las mitades
    private const val HALF_SPIN = 50f             // grados/s
    private const val HALF_FADE_START_MS = 1_200L // las mitades empiezan a desvanecerse aquí

    /** Número pseudoaleatorio estable en [0, 1) a partir de un índice y una "sal". */
    private fun unit(i: Int, salt: Int): Float {
        val v = sin(i * 12.9898 + salt * 78.233) * 43758.547
        return (v - floor(v)).toFloat()
    }

    /**
     * Ráfaga de [count] piezas lanzadas hacia arriba en abanico que luego caen por la gravedad.
     * Vacía antes de empezar ([sinceMs] < 0), cuando [BURST_LIFE_MS] se agotó, o sin piezas/sprites.
     * Se desvanecen solo en el último 40 % de su vida.
     */
    fun burst(count: Int, spriteCount: Int, sinceMs: Long): List<SfBonusParticle> {
        if (count <= 0 || spriteCount <= 0 || sinceMs < 0L || sinceMs >= BURST_LIFE_MS) return emptyList()
        val t = sinceMs / 1000f
        val alpha = ((BURST_LIFE_MS - sinceMs) / (BURST_LIFE_MS * 0.4f)).coerceIn(0f, 1f)
        return List(count) { i ->
            val angle = (-90.0 + (unit(i, 1) - 0.5) * 140.0) * PI / 180.0
            val speed = 70f + unit(i, 2) * 110f
            SfBonusParticle(
                // `+ 0f` evita un -0.0 cuando t = 0 (para que en el origen todo sea exactamente 0).
                dx = (cos(angle) * speed * t).toFloat() + 0f,
                dy = (sin(angle) * speed * t).toFloat() + 0.5f * GRAVITY * t * t,
                rotationDeg = (unit(i, 3) - 0.5f) * 720f * t + 0f,
                spriteIndex = (unit(i, 4) * spriteCount).toInt().coerceAtMost(spriteCount - 1),
                alpha = alpha,
            )
        }
    }

    /**
     * Las dos mitades de la piñata rota (izquierda, derecha): se separan en espejo, giran en sentidos
     * contrarios, caen con la gravedad y se desvanecen entre 1200 y 1800 ms.
     */
    fun halves(sinceMs: Long): Pair<SfBonusHalf, SfBonusHalf> {
        val t = sinceMs.coerceIn(0L, HALVES_LIFE_MS) / 1000f
        val dy = 0.5f * GRAVITY * t * t
        val alpha = when {
            sinceMs <= HALF_FADE_START_MS -> 1f
            sinceMs >= HALVES_LIFE_MS -> 0f
            else -> (HALVES_LIFE_MS - sinceMs) / (HALVES_LIFE_MS - HALF_FADE_START_MS).toFloat()
        }
        // `0f - x` (y no `-x`) evita un -0.0 en t = 0.
        return SfBonusHalf(0f - HALF_SPEED_X * t, dy, 0f - HALF_SPIN * t, alpha) to
            SfBonusHalf(HALF_SPEED_X * t, dy, HALF_SPIN * t, alpha)
    }
}
