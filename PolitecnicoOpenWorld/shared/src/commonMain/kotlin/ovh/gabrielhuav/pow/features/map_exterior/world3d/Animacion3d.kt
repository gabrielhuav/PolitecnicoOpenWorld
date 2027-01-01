package ovh.gabrielhuav.pow.features.map_exterior.world3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Posturas de personaje, animadas por código (sin archivos de animación). */
enum class Pose3d { QUIETO, CAMINAR, CORRER, GOLPEAR, SENTADO, MANOS_ARRIBA, CAIDO, SALTAR, APUNTAR, ZOMBI, TELEFONO, HUIR, ATENDER, BAILAR }

/** Huesos de un modelo en arreglos planos. */
class Esqueleto3d(huesos: List<HuesoP3d>) {
    val n = min(huesos.size, Animacion3d.MAX_HUESOS)
    val p = FloatArray(n * 3) { huesos[it / 3].p.getOrElse(it % 3) { 0f } }
    val padre = IntArray(n) { huesos[it].padre }
}

/**
 * Calcula las matrices de los huesos (3×4 por hueso) en [m]. Orden de huesos de persona: 0 cadera, 1 cabeza, 2 brazo izq,
 * 3 antebrazo izq, 4 brazo der, 5 antebrazo der, 6 muslo izq, 7 espinilla izq, 8 muslo der, 9 espinilla der.
 * El frente es +z y la izquierda del personaje +x: girar en x NEGATIVO lleva un brazo o pierna hacia delante.
 */
object Animacion3d {
    const val MAX_HUESOS = 12
    private val rx = FloatArray(MAX_HUESOS); private val ry = FloatArray(MAX_HUESOS); private val rz = FloatArray(MAX_HUESOS)
    private const val DOS_PI = (2 * PI).toFloat()
    /** Altura de cadera para la que están medidas las bancas y sillas (ver los oficios de [Bultos3d]). */
    private const val CADERA_SENTADO = 0.88f

    /** [fase] = avance del paso en radianes, [t] = segundos, [f] = avance 0..1 de golpes, saltos y caídas. */
    fun persona(m: FloatArray, e: Esqueleto3d, pose: Pose3d, fase: Float, t: Float, f: Float) {
        rx.fill(0f); ry.fill(0f); rz.fill(0f)
        var dy = 0f; var dz = 0f
        val s = sin(fase); val c = sin(fase + 1.5708f)
        when (pose) {
            Pose3d.QUIETO -> respirar(t)
            Pose3d.CAMINAR -> { paso(s, c, 0.55f, 0.75f, 0.45f, 0.25f, 0.04f); dy = abs(c) * 0.025f }
            Pose3d.CORRER -> { paso(s, c, 0.95f, 1.45f, 1.0f, 1.35f, 0.17f); dy = abs(c) * 0.07f }
            Pose3d.HUIR -> {
                paso(s, c, 1.0f, 1.5f, 0f, 0f, 0.12f); dy = abs(c) * 0.07f
                rx[2] = -2.7f + s * 0.25f; rx[4] = -2.7f - s * 0.25f; rz[2] = 0.35f; rz[4] = -0.35f; rx[3] = -0.35f; rx[5] = -0.35f
            }
            Pose3d.GOLPEAR -> golpe(f)
            Pose3d.SENTADO -> {
                // Cada asiento baja a todos lo mismo: primero se pone la cadera a la altura esperada, sea alto o bajito.
                dy = CADERA_SENTADO - e.p[1]
                rx[6] = -1.45f; rx[8] = -1.45f; rx[7] = 1.25f; rx[9] = 1.25f; rz[6] = 0.12f; rz[8] = -0.12f
                rx[2] = -1.0f; rx[4] = -1.0f; rx[3] = -0.45f; rx[5] = -0.45f
            }
            Pose3d.MANOS_ARRIBA -> { respirar(t); rx[2] = -2.8f; rx[4] = -2.8f; rz[2] = 0.3f; rz[4] = -0.3f; rx[3] = -0.2f; rx[5] = -0.2f }
            Pose3d.CAIDO -> {
                val g = min(1f, f * 1.15f); val k = g * g
                rx[0] = -1.5f * k; dy = -(e.p[1] - 0.16f) * k; dz = -0.35f * k
                rz[2] = 0.9f * k; rz[4] = -0.7f * k; rx[2] = -0.4f * k; rx[3] = -0.5f * k; rx[6] = -0.25f * k; rx[7] = 0.5f * k; rx[1] = 0.25f * k
            }
            Pose3d.SALTAR -> {
                val k = sin(min(1f, f) * PI.toFloat())
                rx[6] = -0.9f * k; rx[7] = 1.3f * k; rx[8] = 0.35f * k; rx[9] = 0.9f * k; rx[2] = -1.5f * k; rx[4] = 0.7f * k; rx[3] = -0.7f; rx[5] = -0.7f
            }
            Pose3d.APUNTAR -> { respirar(t); rx[2] = -1.45f; rx[4] = -1.5f; ry[2] = -0.42f; rx[3] = -0.12f; rx[5] = 0f; ry[0] = -0.15f; rx[1] = 0.05f }
            Pose3d.ZOMBI -> {
                paso(s, c, 0.38f, 0.45f, 0f, 0f, 0.13f); dy = abs(c) * 0.02f
                rx[2] = -1.35f + s * 0.12f; rx[4] = -1.15f - s * 0.12f; rx[3] = -0.25f; rx[5] = -0.5f; rz[1] = 0.22f; rz[0] = s * 0.07f
            }
            Pose3d.TELEFONO -> { respirar(t); rx[4] = -0.75f; rz[4] = -0.25f; rx[5] = -2.05f; ry[5] = 0.3f; rz[1] = -0.12f }
            // Manos ocupadas al frente: pica, sirve y de vez en cuando levanta la vista.
            Pose3d.ATENDER -> {
                val k = t + fase; val q = sin(k * 4.6f)
                rx[2] = -0.55f + sin(k * 2.1f) * 0.12f; rx[3] = -1.15f; rz[2] = -0.12f
                rx[4] = -0.60f; rx[5] = -1.05f + q * 0.32f; rz[4] = 0.14f
                rx[1] = 0.24f - max(0f, sin(k * 0.6f) - 0.55f) * 0.7f; ry[1] = sin(k * 0.45f) * 0.3f; ry[0] = sin(k * 0.8f) * 0.09f
            }
            Pose3d.BAILAR -> {
                // Cumbia: pasito corto, cadera y brazos a media altura.
                val k = t * 5.4f + fase; val q = sin(k)
                rz[0] = q * 0.08f; ry[0] = sin(k * 0.5f) * 0.32f; dy = abs(q) * 0.03f
                rx[6] = -max(0f, q) * 0.55f; rx[7] = max(0f, q) * 0.95f; rx[8] = -max(0f, -q) * 0.55f; rx[9] = max(0f, -q) * 0.95f
                rx[2] = -0.85f + q * 0.3f; rx[4] = -0.85f - q * 0.3f; rx[3] = -1.2f; rx[5] = -1.2f; rz[2] = 0.28f; rz[4] = -0.28f; rz[1] = -q * 0.08f
            }
        }
        armar(m, e, dy, dz)
    }

    private fun respirar(t: Float) {
        val r = sin(t * 1.9f)
        rx[2] = 0.04f + r * 0.025f; rx[4] = 0.04f + r * 0.025f; rx[3] = -0.16f; rx[5] = -0.16f
        rz[2] = 0.05f; rz[4] = -0.05f; rx[1] = r * 0.02f; ry[1] = sin(t * 0.43f) * 0.16f
    }

    private fun paso(s: Float, c: Float, pierna: Float, rodilla: Float, brazo: Float, codo: Float, inclina: Float) {
        rx[0] = inclina; ry[0] = s * 0.08f
        rx[6] = -s * pierna - inclina; rx[8] = s * pierna - inclina
        // La rodilla se dobla mientras la pierna avanza por delante.
        rx[7] = max(0f, c) * rodilla + 0.06f; rx[9] = max(0f, -c) * rodilla + 0.06f
        rx[2] = s * brazo; rx[4] = -s * brazo; rx[3] = -codo; rx[5] = -codo
        rz[2] = 0.07f; rz[4] = -0.07f; rx[1] = -inclina * 0.8f; ry[1] = -s * 0.05f
    }

    /** Tres golpes encadenados: derecho, izquierdo y patada. [f] = 0..1 del ciclo completo. */
    private fun golpe(f: Float) {
        val g = (f * 3f) % 3f; val i = g.toInt(); val k = sin((g - i) * PI.toFloat())
        rx[2] = -1.0f; rx[3] = -1.9f; rx[4] = -1.0f; rx[5] = -1.9f; rz[2] = 0.1f; rz[4] = -0.1f
        rx[6] = -0.25f; rx[7] = 0.35f; rx[8] = 0.25f; rx[9] = 0.35f
        when (i) {
            0 -> { rx[4] = -1.0f - 0.55f * k; rx[5] = -1.9f + 1.85f * k; ry[0] = 0.45f * k }
            1 -> { rx[2] = -1.0f - 0.55f * k; rx[3] = -1.9f + 1.85f * k; ry[0] = -0.45f * k }
            else -> { rx[8] = 0.25f - 1.75f * k; rx[9] = 0.9f - 0.85f * k; rx[0] = -0.28f * k; ry[0] = 0.25f * k; rx[6] = -0.25f + 0.28f * k }
        }
    }

    private fun armar(m: FloatArray, e: Esqueleto3d, dy: Float, dz: Float) {
        for (i in 0 until e.n) {
            val raiz = e.padre[i] < 0
            Afin.hueso(
                m, i * 12, if (raiz) -1 else e.padre[i] * 12, e.p[i * 3], e.p[i * 3 + 1], e.p[i * 3 + 2], rx[i], ry[i], rz[i],
                0f, if (raiz) dy else 0f, if (raiz) dz else 0f,
            )
        }
    }

    /** Gato: 0 cuerpo, 1 cabeza, 2 patas delanteras, 3 patas traseras, 4 cola. */
    fun gato(m: FloatArray, e: Esqueleto3d, fase: Float, t: Float, andando: Boolean) {
        rx.fill(0f); ry.fill(0f); rz.fill(0f)
        if (andando) { rx[2] = sin(fase * 1.6f) * 0.6f; rx[3] = -sin(fase * 1.6f) * 0.6f } else ry[1] = sin(t * 0.7f) * 0.5f
        if (e.n > 4) { rz[4] = sin(t * 2.3f) * 0.35f; ry[4] = sin(t * 1.7f) * 0.3f }
        armar(m, e, 0f, 0f)
    }

    /** Coche: 0 fijo, 1 pintura, 2 y 3 ejes, 4 faros, 5 calaveras, 6 y 7 torretas. Las ruedas giran y la carrocería se inclina. */
    fun coche(m: FloatArray, e: Esqueleto3d, rueda: Float, cabeceo: Float, balanceo: Float) {
        for (i in 0 until e.n) {
            if (i == 2 || i == 3) Afin.hueso(m, i * 12, -1, e.p[i * 3], e.p[i * 3 + 1], e.p[i * 3 + 2], rueda % DOS_PI, 0f, 0f)
            else Afin.hueso(m, i * 12, -1, 0f, 0.35f, 0f, cabeceo, 0f, balanceo)
        }
    }
}
