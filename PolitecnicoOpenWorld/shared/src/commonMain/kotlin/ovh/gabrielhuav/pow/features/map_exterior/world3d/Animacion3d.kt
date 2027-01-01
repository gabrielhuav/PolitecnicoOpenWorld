package ovh.gabrielhuav.pow.features.map_exterior.world3d

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Posturas de personaje, animadas por código (sin archivos de animación). Las nuevas van AL FINAL: [Animacion3d.avance] guarda su número. */
enum class Pose3d {
    QUIETO, CAMINAR, CORRER, GOLPEAR, SENTADO, MANOS_ARRIBA, CAIDO, SALTAR, APUNTAR, ZOMBI, TELEFONO, HUIR, ATENDER, BAILAR,
    /** Gestos de quien lleva rato esperando: ver el teléfono y acomodarse la ropa. Duran [Animacion3d.SEGUNDOS_GESTO]. */
    REVISAR, ACOMODARSE,
}

/** Huesos de un modelo en arreglos planos. */
class Esqueleto3d(huesos: List<HuesoP3d>) {
    val n = min(huesos.size, Animacion3d.MAX_HUESOS)
    val p = FloatArray(n * 3) { huesos[it / 3].p.getOrElse(it % 3) { 0f } }
    val padre = IntArray(n) { huesos[it].padre }
    /** El robot va sobre una rueda: no tiene pies que apoyar. */
    internal val conPies = n >= 10 && p[1] > 0.51f
}

/**
 * Calcula las matrices de los huesos (3×4 por hueso) en [m]. Orden de huesos de persona: 0 cadera, 1 cabeza, 2 brazo izq,
 * 3 antebrazo izq, 4 brazo der, 5 antebrazo der, 6 muslo izq, 7 espinilla izq, 8 muslo der, 9 espinilla der.
 * El frente es +z y la izquierda del personaje +x: girar en x NEGATIVO lleva un brazo o pierna hacia delante.
 *
 * La altura del cuerpo no se inventa: se mide dónde quedó el zapato más bajo y se pone en el piso ([apoyar]). Sirve para todos los
 * modelos, aunque uno sea más alto que otro.
 */
object Animacion3d {
    const val MAX_HUESOS = 12
    private val rx = FloatArray(MAX_HUESOS); private val ry = FloatArray(MAX_HUESOS); private val rz = FloatArray(MAX_HUESOS)
    private var dx = 0f; private var dy = 0f; private var dz = 0f
    /** Cuánto se pega al piso el zapato más bajo: 1 = siempre, 0 = nunca (sentado, tirado o en el aire). */
    private var piso = 1f
    /** La postura de la que viene, para pasar de una a otra sin brinco. */
    private val ax = FloatArray(MAX_HUESOS); private val ay = FloatArray(MAX_HUESOS); private val az = FloatArray(MAX_HUESOS)
    private const val DOS_PI = (2 * PI).toFloat()
    /** Altura de cadera para la que están medidas las bancas y sillas (ver los oficios de [Bultos3d]). */
    private const val CADERA_SENTADO = 0.88f
    /** Segundos que tarda en pasar de una postura a otra, y lo que dura un gesto de espera. */
    const val MEZCLA = 0.15f
    /** Cuánto lleva doblada la rodilla quien corre al despegar y antes de caer. */
    private const val EN_EL_AIRE = 0.38f
    const val SEGUNDOS_GESTO = 2.5f
    const val SEGUNDOS_GOLPE = 1.05f
    const val SEGUNDOS_CAIDA = 0.55f
    /** Talón y punta del zapato, en partes del largo de la espinilla. */
    private const val TALON = -0.21f
    private const val PUNTA = 0.39f

    // ── Lo que viaja en `Actor3d.avance` ────────────────────────────────────
    /**
     * Junta en un número de qué postura viene ([antes]), con cuánta [fuerza] corre (0 = trote, 1 = a todo lo que da) y [k]: en los golpes, el
     * salto y los gestos, su avance 0..1; en las demás, lo que FALTA para terminar de cambiar de postura. 0 = nada pendiente.
     * [Pose3d.CAIDO] no lo usa: su avance es 0..1 tal cual, porque también lo lee el sonido.
     */
    fun avance(antes: Pose3d, fuerza: Float, k: Float): Float =
        antes.ordinal * 8 + (fuerza.coerceIn(0f, 1f) * 7f + 0.5f).toInt() + k.coerceIn(0f, 0.998f)

    /** [v] m/s en fuerza de carrera: a 2.6 trota y a 6.2 va a todo. */
    fun fuerza(v: Float): Float = ((v - 2.6f) / 3.6f).coerceIn(0f, 1f)

    /** ¿Camina o corre? Con un margen para que quien va justo en medio no cambie a cada rato. */
    fun andar(v: Float, antes: Pose3d): Pose3d = when {
        v <= (if (antes == Pose3d.QUIETO) 0.25f else 0.18f) -> Pose3d.QUIETO
        v > (if (antes == Pose3d.CORRER) 2.0f else 2.4f) -> Pose3d.CORRER
        else -> Pose3d.CAMINAR
    }

    /** Metros que avanza con cada paso. Va parejo con lo que abren las piernas: si no, los pies patinarían. */
    fun largoDePaso(v: Float): Float = 0.565f + 0.16f * v

    /** Radianes de zancada que se recorren en [dt] segundos a [v] m/s (medio ciclo = un paso). */
    fun zancada(v: Float, dt: Float): Float = PI.toFloat() * v * dt / largoDePaso(v)

    /** Qué hace quien lleva [quieto] segundos esperando: nada, y cada tanto un gesto. [quien] = un número suyo, para que no todos a la vez. */
    fun reposo(quieto: Float, quien: Int): Pose3d {
        val desde = quieto - ESPERA_GESTO - (quien and 3)
        if (desde < 0f) return Pose3d.QUIETO
        val ciclo = 12f + (quien shr 2 and 3) * 1.5f; val n = (desde / ciclo).toInt()
        return if (desde - n * ciclo >= SEGUNDOS_GESTO) Pose3d.QUIETO else if ((n + (quien shr 4)) and 1 == 0) Pose3d.REVISAR else Pose3d.ACOMODARSE
    }
    private const val ESPERA_GESTO = 8f

    /** [fase] = avance del paso en radianes, [t] = segundos, [f] = ver [avance]. */
    fun persona(m: FloatArray, e: Esqueleto3d, pose: Pose3d, fase: Float, t: Float, f: Float) {
        // De dónde viene y cuánto le queda de eso.
        val i = if (pose == Pose3d.CAIDO) 0 else f.toInt(); val k = if (pose == Pose3d.CAIDO) min(1f, f) else f - i
        val fuerza = (i and 7) / 7f; val antes = Pose3d.entries.getOrElse(i shr 3) { Pose3d.QUIETO }
        val resto = when (pose) {
            Pose3d.GOLPEAR -> 1f - k * SEGUNDOS_GOLPE / MEZCLA
            Pose3d.SALTAR -> 1f - k * Escena3d.DURACION_SALTO / MEZCLA
            Pose3d.CAIDO -> 1f - k * SEGUNDOS_CAIDA / MEZCLA
            Pose3d.REVISAR, Pose3d.ACOMODARSE -> 0f
            else -> k
        }
        if (resto > 0f && antes != pose) {
            // A medio gesto las manos siguen arriba, y quien estaba tirado se levanta desde el piso.
            postura(e, antes, fase, t, fuerza, when (antes) { Pose3d.REVISAR, Pose3d.ACOMODARSE -> 0.5f; Pose3d.CAIDO -> 1f; else -> 0f })
            rx.copyInto(ax); ry.copyInto(ay); rz.copyInto(az)
            val dxa = dx; val dya = dy; val dza = dz; val pisoA = piso
            postura(e, pose, fase, t, fuerza, k)
            val q = resto * resto * (3f - 2f * resto)
            for (h in 0 until MAX_HUESOS) { rx[h] += (ax[h] - rx[h]) * q; ry[h] += (ay[h] - ry[h]) * q; rz[h] += (az[h] - rz[h]) * q }
            dx += (dxa - dx) * q; dy += (dya - dy) * q; dz += (dza - dz) * q; piso += (pisoA - piso) * q
        } else postura(e, pose, fase, t, fuerza, k)
        armar(m, e, dx, dy, dz)
        if (piso > 0f && e.conPies) apoyar(m, e)
    }

    private fun postura(e: Esqueleto3d, pose: Pose3d, fase: Float, t: Float, fuerza: Float, f: Float) {
        rx.fill(0f); ry.fill(0f); rz.fill(0f)
        dx = 0f; dy = 0f; dz = 0f; piso = 1f
        val s = sin(fase); val c = sin(fase + 1.5708f)
        when (pose) {
            Pose3d.QUIETO -> esperar(t + fase * 1.3f)
            Pose3d.CAMINAR -> { paso(s, c, 0.46f, 0.85f, 0.40f, 0.22f, 0.035f); rz[0] = c * 0.028f; dx = -c * 0.022f; rz[1] = -c * 0.022f }
            Pose3d.CORRER -> {
                val q = fuerza
                paso(s, c, 0.56f + 0.32f * q, 1.00f + 0.40f * q, 0.52f + 0.48f * q, 1.15f + 0.25f * q, 0.07f + 0.10f * q, EN_EL_AIRE)
                // Entre un paso y otro va en el aire: solo baja parte de lo que se abren las piernas.
                piso = 0.74f - 0.12f * q
            }
            Pose3d.HUIR -> {
                paso(s, c, 0.9f, 1.4f, 0f, 0f, 0.12f, EN_EL_AIRE); piso = 0.65f
                rx[2] = -2.7f + s * 0.25f; rx[4] = -2.7f - s * 0.25f; rz[2] = 0.35f; rz[4] = -0.35f; rx[3] = -0.35f; rx[5] = -0.35f
            }
            Pose3d.GOLPEAR -> golpe(f)
            Pose3d.SENTADO -> {
                // Cada asiento baja a todos lo mismo: primero se pone la cadera a la altura esperada, sea alto o bajito.
                dy = CADERA_SENTADO - e.p[1]; piso = 0f
                rx[6] = -1.45f; rx[8] = -1.45f; rx[7] = 1.25f; rx[9] = 1.25f; rz[6] = 0.12f; rz[8] = -0.12f
                rx[2] = -1.0f; rx[4] = -1.0f; rx[3] = -0.45f; rx[5] = -0.45f
            }
            Pose3d.MANOS_ARRIBA -> { respirar(t); rx[2] = -2.8f; rx[4] = -2.8f; rz[2] = 0.3f; rz[4] = -0.3f; rx[3] = -0.2f; rx[5] = -0.2f }
            Pose3d.CAIDO -> {
                val g = min(1f, f * 1.15f); val k = g * g
                rx[0] = -1.5f * k; dy = -(e.p[1] - 0.16f) * k; dz = -0.35f * k; piso = 0f
                rz[2] = 0.9f * k; rz[4] = -0.7f * k; rx[2] = -0.4f * k; rx[3] = -0.5f * k; rx[6] = -0.25f * k; rx[7] = 0.5f * k; rx[1] = 0.25f * k
            }
            Pose3d.SALTAR -> {
                val k = sin(min(1f, f) * PI.toFloat()); piso = 0f
                rx[6] = -0.9f * k; rx[7] = 1.3f * k; rx[8] = 0.35f * k; rx[9] = 0.9f * k; rx[2] = -1.5f * k; rx[4] = 0.7f * k; rx[3] = -0.7f; rx[5] = -0.7f
            }
            Pose3d.APUNTAR -> { respirar(t); rx[2] = -1.45f; rx[4] = -1.5f; ry[2] = -0.42f; rx[3] = -0.12f; rx[5] = 0f; ry[0] = -0.15f; rx[1] = 0.05f }
            Pose3d.ZOMBI -> {
                paso(s, c, 0.38f, 0.45f, 0f, 0f, 0.13f)
                rx[2] = -1.35f + s * 0.12f; rx[4] = -1.15f - s * 0.12f; rx[3] = -0.25f; rx[5] = -0.5f; rz[1] = 0.22f; rz[0] = s * 0.07f
            }
            Pose3d.TELEFONO -> { esperar(t + fase * 1.3f); rx[4] = -0.75f; rz[4] = -0.25f; rx[5] = -2.05f; ry[5] = 0.3f; rz[1] = -0.12f; ry[1] *= 0.5f }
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
                rz[0] = q * 0.08f; ry[0] = sin(k * 0.5f) * 0.32f
                rx[6] = -max(0f, q) * 0.55f; rx[7] = max(0f, q) * 0.95f; rx[8] = -max(0f, -q) * 0.55f; rx[9] = max(0f, -q) * 0.95f
                rx[2] = -0.85f + q * 0.3f; rx[4] = -0.85f - q * 0.3f; rx[3] = -1.2f; rx[5] = -1.2f; rz[2] = 0.28f; rz[4] = -0.28f; rz[1] = -q * 0.08f
            }
            Pose3d.REVISAR -> {
                esperar(t + fase * 1.3f); val k = gesto(f)
                rx[4] += (-0.72f - rx[4]) * k; rx[5] += (-1.55f - rx[5]) * k; rz[4] += (0.16f - rz[4]) * k; rx[1] += (0.40f - rx[1]) * k; ry[1] += (-0.12f - ry[1]) * k
            }
            Pose3d.ACOMODARSE -> {
                // Las dos manos a la chamarra, un par de jalones y los hombros atrás.
                esperar(t + fase * 1.3f); val k = gesto(f); val q = sin(f * DOS_PI * 3f) * 0.12f
                for (b in 2..4 step 2) { rx[b] += (-0.12f + q - rx[b]) * k; rx[b + 1] += (-1.62f - q - rx[b + 1]) * k }
                rz[2] += (0.24f - rz[2]) * k; rz[4] += (-0.24f - rz[4]) * k; ry[2] = -0.85f * k; ry[4] = 0.85f * k; rx[1] += (0.16f - rx[1]) * k; ry[1] *= 1f - k
            }
        }
    }

    /** Un gesto entra y sale en lo que dura la tercera parte. */
    private fun gesto(f: Float): Float { val k = min(1f, min(f, 1f - f) * 5f).coerceAtLeast(0f); return k * k * (3f - 2f * k) }

    /** De pie con las dos piernas iguales: para quien apunta o levanta las manos. */
    private fun respirar(t: Float) {
        val r = sin(t * 1.9f)
        rx[2] = 0.04f + r * 0.025f; rx[4] = 0.04f + r * 0.025f; rx[3] = -0.16f; rx[5] = -0.16f
        rz[2] = 0.05f; rz[4] = -0.05f; rx[1] = r * 0.02f; ry[1] = sin(t * 0.43f) * 0.16f
    }

    /** Esperar como persona: el peso en una pierna (cambia cada 5 s), los brazos sueltos, respira y voltea de vez en cuando. */
    private fun esperar(t: Float) {
        val r = sin(t * 1.9f)
        // 1 = carga en la izquierda, -1 = en la derecha; el cambio dura poco más de medio segundo.
        val lado = (sin(t * 0.628f) * 5.3f).coerceIn(-1f, 1f); val izq = (1f + lado) / 2f; val der = 1f - izq
        rz[0] = -0.045f * lado; dx = 0.036f * lado; rz[1] = 0.05f * lado; ry[0] = 0.05f * lado
        rx[0] = 0.015f + 0.010f * r; rx[6] = -rx[0]; rx[8] = -rx[0]
        rx[8] -= 0.16f * izq; rx[9] = 0.05f + 0.25f * izq; rz[8] = -0.06f * izq
        rx[6] -= 0.16f * der; rx[7] = 0.05f + 0.25f * der; rz[6] = 0.06f * der
        rx[2] = 0.05f + r * 0.02f; rx[4] = 0.02f + r * 0.02f; rx[3] = -0.30f; rx[5] = -0.26f
        rz[2] = 0.13f; rz[4] = -0.13f
        ry[1] = mirada(t); rx[1] = 0.03f - r * 0.01f + abs(ry[1]) * 0.08f
    }

    /** Hacia dónde voltea: cada pocos segundos escoge otro lado, o el frente. */
    private fun mirada(t: Float): Float {
        val u = t / 3.3f; val i = floor(u).toInt(); val k = min(1f, (u - i) * 3.3f / 0.45f)
        val a = haciaDonde(i - 1); return a + (haciaDonde(i) - a) * k * k * (3f - 2f * k)
    }
    private fun haciaDonde(i: Int): Float { val h = ReglasGente.mezclar(i) and 255; return if (h < 120) 0f else (h - 188) / 68f * 0.45f }

    private fun paso(s: Float, c: Float, pierna: Float, rodilla: Float, brazo: Float, codo: Float, inclina: Float, aire: Float = 0f) {
        rx[0] = inclina; ry[0] = s * 0.08f
        // La pierna apoyada se va hacia atrás a velocidad pareja, como el piso: con un seno el pie patinaría a media zancada.
        val q = asin(s * 0.97f) / 1.3252f * pierna
        rx[6] = -q - inclina; rx[8] = q - inclina
        // La rodilla se dobla desde que despega la punta hasta que la pierna pasa por delante; al apoyar va casi derecha.
        // Al correr ([aire]) sigue doblada adelante y se estira para caer: con la pierna tiesa al frente parecía un salto.
        val g = if (aire > 0f) 0.05f else 0.35f
        rx[7] = max(0f, c * 0.9f - s * g + aire) * rodilla + 0.06f; rx[9] = max(0f, s * g - c * 0.9f + aire) * rodilla + 0.06f
        rx[2] = s * brazo - brazo * 0.12f; rx[4] = -s * brazo - brazo * 0.12f
        rx[3] = -codo - max(0f, -s) * brazo * 0.4f; rx[5] = -codo - max(0f, s) * brazo * 0.4f
        rz[2] = 0.09f; rz[4] = -0.09f; rx[1] = -inclina * 0.8f; ry[1] = -s * 0.05f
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

    /** Sube o baja todo el cuerpo hasta que el zapato más bajo toca el piso. */
    private fun apoyar(m: FloatArray, e: Esqueleto3d) {
        val d = masBajo(m, e) * piso
        for (i in 0 until e.n) m[i * 12 + 7] -= d
    }

    /** Altura del punto más bajo de los dos zapatos, con los huesos ya armados y sin girar hacia el mundo. */
    fun masBajo(m: FloatArray, e: Esqueleto3d): Float = min(zapato(m, e, 7), zapato(m, e, 9))

    private fun zapato(m: FloatArray, e: Esqueleto3d, h: Int): Float {
        val o = h * 12 + 4; val l = e.p[h * 3 + 1]
        return m[o] * e.p[h * 3] + m[o + 3] + min(m[o + 2] * l * TALON, m[o + 2] * l * PUNTA)
    }

    private fun armar(m: FloatArray, e: Esqueleto3d, dx: Float, dy: Float, dz: Float) {
        for (i in 0 until e.n) {
            val raiz = e.padre[i] < 0
            Afin.hueso(
                m, i * 12, if (raiz) -1 else e.padre[i] * 12, e.p[i * 3], e.p[i * 3 + 1], e.p[i * 3 + 2], rx[i], ry[i], rz[i],
                if (raiz) dx else 0f, if (raiz) dy else 0f, if (raiz) dz else 0f,
            )
        }
    }

    /** Gato: 0 cuerpo, 1 cabeza, 2 patas delanteras, 3 patas traseras, 4 cola. */
    fun gato(m: FloatArray, e: Esqueleto3d, fase: Float, t: Float, andando: Boolean) {
        rx.fill(0f); ry.fill(0f); rz.fill(0f)
        if (andando) { rx[2] = sin(fase * 1.6f) * 0.6f; rx[3] = -sin(fase * 1.6f) * 0.6f } else ry[1] = sin(t * 0.7f) * 0.5f
        if (e.n > 4) { rz[4] = sin(t * 2.3f) * 0.35f; ry[4] = sin(t * 1.7f) * 0.3f }
        armar(m, e, 0f, 0f, 0f)
    }

    /** Coche: 0 fijo, 1 pintura, 2 y 3 ejes, 4 faros, 5 calaveras, 6 y 7 torretas. Las ruedas giran y la carrocería se inclina. */
    fun coche(m: FloatArray, e: Esqueleto3d, rueda: Float, cabeceo: Float, balanceo: Float) {
        for (i in 0 until e.n) {
            if (i == 2 || i == 3) Afin.hueso(m, i * 12, -1, e.p[i * 3], e.p[i * 3 + 1], e.p[i * 3 + 2], rueda % DOS_PI, 0f, 0f)
            else Afin.hueso(m, i * 12, -1, 0f, 0.35f, 0f, cabeceo, 0f, balanceo)
        }
    }
}
