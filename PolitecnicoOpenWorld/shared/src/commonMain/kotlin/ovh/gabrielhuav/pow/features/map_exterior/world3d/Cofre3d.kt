package ovh.gabrielhuav.pow.features.map_exterior.world3d

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * El cofre de un coche visto desde el volante. Las mallas lo traen casi plano y de un solo color: desde afuera basta, pero en
 * primera persona llena media pantalla. Aquí se mide su superficie en la propia malla para pintarle encima los dobleces de la
 * lámina (ver `Cabina3d`), así sirve para cualquier coche sin volver a hacer los modelos.
 */
class Cofre3d private constructor(
    /** x, y, z en metros del modelo de cada cruce de la rejilla: [FILAS] + 1 renglones (del parabrisas a la trompa) de [COLUMNAS] + 1. */
    val puntos: FloatArray,
) {
    companion object {
        /** A lo ancho, en medios anchos del cofre: la orilla que cae, el costado, el doblez y el lomo de en medio. */
        private val CORTES = floatArrayOf(-1f, -0.84f, -0.46f, -0.37f, 0f, 0.37f, 0.46f, 0.84f, 1f)
        /** Cuánto aclara (> 1) u oscurece (< 1) cada columna y cada renglón. */
        private val A_LO_ANCHO = floatArrayOf(0.74f, 0.97f, 0.66f, 1.05f, 1.13f, 1.22f, 0.94f, 0.80f)
        private val A_LO_LARGO = floatArrayOf(0.46f, 0.60f, 0.90f, 0.97f, 1.03f, 1.12f)
        /** A lo largo, 0 = pegado al parabrisas, 1 = la trompa. Antes del cofre van la rejilla de los limpiadores y su rendija. */
        private val LARGOS = floatArrayOf(-0.34f, 0f, 0.07f, 0.34f, 0.62f, 0.86f, 1f)
        const val COLUMNAS = 8
        const val FILAS = 6

        fun tono(fila: Int, columna: Int): Float = A_LO_ANCHO[columna] * A_LO_LARGO[fila]

        private const val PASO = 0.08f
        /** Cuánto sube por metro: la fascia, más que [FASCIA]; el cofre en algún punto baja de [LLANO], y pasando [VIDRIO] ya es el parabrisas. */
        private const val FASCIA = 0.42f
        private const val LLANO = 0.2f
        private const val VIDRIO = 0.3f
        private const val LARGO_MINIMO = 0.4f

        /** `null` en los que no tienen cofre a la vista (combis, microbuses). */
        fun medir(m: Modelo3d): Cofre3d? {
            val frente = m.parte.max[2]; val ojos = m.parte.asiento.getOrElse(1) { m.parte.max[1] * 0.8f }
            // De la trompa hacia atrás: primero la fascia, que sube de golpe; luego el cofre, casi a nivel; al final sube el
            // parabrisas, o en un convertible baja el asiento.
            var z = frente - PASO; var antes = altura(m, 0f, z); var trompa = Float.NaN; var base = Float.NaN; var llano = false
            while (z > m.parte.min[2] && base.isNaN()) {
                val y = altura(m, 0f, z - PASO)
                val sube = (y - antes) / PASO
                if (trompa.isNaN()) { if (antes > ojos * 0.45f && sube < FASCIA) trompa = z } else if (abs(sube) < LLANO) llano = true else if (llano && abs(sube) > VIDRIO) base = z
                antes = y; z -= PASO
            }
            if (trompa.isNaN() || base.isNaN() || trompa - base < LARGO_MINIMO || altura(m, 0f, base) > ojos) return null
            val s = FloatArray((FILAS + 1) * (COLUMNAS + 1) * 3)
            for (f in 0..FILAS) {
                val zm = base + (trompa - base) * max(0f, LARGOS[f]); val medio = medioAncho(m, zm)
                val zf = if (LARGOS[f] < 0f) max(base + (trompa - base) * LARGOS[f], m.parte.asiento.getOrElse(2) { base } + 0.1f) else zm
                for (c in 0..COLUMNAS) {
                    val x = CORTES[c] * medio; val o = (f * (COLUMNAS + 1) + c) * 3
                    s[o] = x; s[o + 1] = altura(m, x, zm); s[o + 2] = zf
                }
            }
            return Cofre3d(s)
        }

        /** Hasta dónde llega la lámina de arriba antes de caer hacia la salpicadera. */
        private fun medioAncho(m: Modelo3d, z: Float): Float {
            val tope = min(m.parte.max[0], -m.parte.min[0]); val centro = altura(m, 0f, z)
            var x = 0.1f
            while (x + 0.04f < tope && abs(min(altura(m, x + 0.04f, z), altura(m, -x - 0.04f, z)) - centro) < 0.16f) x += 0.04f
            return x
        }

        /** Altura de lo más alto de la malla en (x, z); -1 si ahí no hay nada. */
        private fun altura(m: Modelo3d, x: Float, z: Float): Float {
            var y = -1f; val p = m.pos; val n = m.indices
            for (t in 0 until n.size / 3) {
                val a = n[t * 3] * 3; val b = n[t * 3 + 1] * 3; val c = n[t * 3 + 2] * 3
                val ax = p[a]; val az = p[a + 2]; val bx = p[b]; val bz = p[b + 2]; val cx = p[c]; val cz = p[c + 2]
                if (x < min(ax, min(bx, cx)) || x > max(ax, max(bx, cx)) || z < min(az, min(bz, cz)) || z > max(az, max(bz, cz))) continue
                val d = (bx - ax) * (cz - az) - (cx - ax) * (bz - az)
                if (abs(d) < 1e-7f) continue
                val v = ((x - ax) * (cz - az) - (cx - ax) * (z - az)) / d; val w = ((bx - ax) * (z - az) - (x - ax) * (bz - az)) / d
                if (v < -1e-4f || w < -1e-4f || v + w > 1.0001f) continue
                y = max(y, p[a + 1] + (p[b + 1] - p[a + 1]) * v + (p[c + 1] - p[a + 1]) * w)
            }
            return y
        }
    }
}
