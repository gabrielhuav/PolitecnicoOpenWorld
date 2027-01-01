package ovh.gabrielhuav.pow.features.map_exterior.world3d.interior

import ovh.gabrielhuav.pow.features.map_exterior.world3d.suavizado
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sqrt

/**
 * En qué piso está alguien y a qué altura se le dibuja. Las escaleras se suben caminando: al cruzar la línea de [EscaleraInterior] se
 * cambia de piso en ese instante, con la misma x y z, y como los dos pisos guardan ahí la misma altura no hay brinco.
 *
 * El juego usa [cruzar] con cada paso para saber el cuarto que toca; el dibujo lleva un [Nivel3d] por persona que se mueve. Nada de esto
 * crea objetos.
 */
class Nivel3d(private val t: TerrenoInterior) {
    var nivel = 0
        private set
    var x = 0f
        private set
    var z = 0f
        private set
    /** Altura de los pies, ya suave. */
    var y = 0f
        private set
    /** La del mapa, y lo que le falta a [y] para alcanzarla después de un escalón. */
    private var mapa = 0f; private var falta = 0f

    /** Aparece ahí: puerta, partida cargada o puente. */
    fun poner(nivel: Int, x: Float, z: Float) {
        this.nivel = nivel; this.x = x; this.z = z
        mapa = altura(t, nivel, x, z); y = mapa; falta = 0f
    }

    /** Camina en línea recta hasta (nx, nz). Devuelve `true` si en el camino cambió de piso. */
    fun mover(nx: Float, nz: Float, dt: Float): Boolean {
        val dx = nx - x; val dz = nz - z
        val n = cruzar(t, nivel, x, z, nx, nz); val cambio = n != nivel
        nivel = n; x = nx; z = nz
        val h = altura(t, n, nx, nz); val d = h - mapa
        // Una rampa se sigue tal cual, sin atraso: los pies no se hunden. Solo un escalón suelto se reparte en unos cuadros.
        if (abs(d) > sqrt(dx * dx + dz * dz) * PENDIENTE + 0.02f) falta = if (abs(falta + d) > TOPE) 0f else falta + d
        mapa = h
        falta *= 1f - suavizado(dt, 0.07f)
        y = mapa - falta
        return cambio
    }

    companion object {
        /** Entre dos cuadros vecinos, más que esto ya no es la misma rampa. */
        private const val ESCALON = 0.16f
        /** Lo más empinado que se sigue sin suavizar, y el desnivel a partir del cual ya no es un escalón. */
        private const val PENDIENTE = 1.3f
        private const val TOPE = 0.7f
        private const val P = PaqueteInterior.PASO

        /**
         * Piso en el que queda quien va de (ax, az) a (bx, bz) estando en [nivel]. Cruzar la línea de regreso deshace el cambio: no hay
         * espera ni zona muerta. Es la regla escrita en [EscaleraInterior]; también la siguen los rayos de la cámara.
         */
        fun cruzar(t: TerrenoInterior, nivel: Int, ax: Float, az: Float, bx: Float, bz: Float): Int {
            val l = t.escaleras
            for (i in l.indices) {
                val e = l[i]
                if (nivel != e.de && nivel != e.a) continue
                val c = e.cambio; val lx = c[2] - c[0]; val lz = c[3] - c[1]
                val s = lx * (az - c[1]) - lz * (ax - c[0]); val q = lx * (bz - c[1]) - lz * (bx - c[0])
                if ((s > 0f) == (q > 0f) || nivel != (if (q > 0f) e.de else e.a)) continue
                // ¿Por dónde cruza? Solo cuenta dentro de la línea: más allá está el barandal o el muro.
                val f = s / (s - q); val u = ((ax + (bx - ax) * f - c[0]) * lx + (az + (bz - az) * f - c[1]) * lz) / (lx * lx + lz * lz)
                if (u in 0f..1f) return if (q > 0f) e.a else e.de
            }
            return nivel
        }

        /** Altura de lo que se pisa, sin los saltitos de un cuadro al otro. Un escalón o la orilla de un tramo no se suavizan: ahí vale el cuadro. */
        fun altura(t: TerrenoInterior, nivel: Int, x: Float, z: Float): Float {
            val h = t.suelo(nivel, x, z)
            val u = x / P - 0.5f; val v = z / P - 0.5f
            val i = floor(u); val j = floor(v); val fu = u - i; val fv = v - j
            val a = vecino(t, nivel, i, j, h); val b = vecino(t, nivel, i + 1f, j, h)
            val c = vecino(t, nivel, i, j + 1f, h); val d = vecino(t, nivel, i + 1f, j + 1f, h)
            return (a + (b - a) * fu) * (1f - fv) + (c + (d - c) * fu) * fv
        }

        private fun vecino(t: TerrenoInterior, nivel: Int, i: Float, j: Float, h: Float): Float {
            val x = (i + 0.5f) * P; val z = (j + 0.5f) * P
            val q = t.suelo(nivel, x, z)
            return if (abs(q - h) > ESCALON || t.muro(nivel, x, z)) h else q
        }

        /**
         * El punto libre más cercano a (x, z) SIN atravesar ningún muro: si una llegada o una partida guardada cae en un mueble, se aparece
         * junto a él y nunca en el cuarto de al lado. `null` si a menos de [hasta] metros no hay dónde. Crea memoria: solo al aparecer.
         */
        fun libreCerca(t: TerrenoInterior, nivel: Int, x: Float, z: Float, hasta: Float = 4f): PuntoInterior? {
            if (!t.bloquea(nivel, x, z)) return PuntoInterior(x, z)
            val r = (hasta / P).toInt(); val lado = r * 2 + 1
            val visto = BooleanArray(lado * lado); val cola = IntArray(lado * lado); var n = 0; var k = 0
            val i0 = floor(x / P).toInt() - r; val j0 = floor(z / P).toInt() - r
            fun cx(q: Int) = (i0 + q % lado + 0.5f) * P
            fun cz(q: Int) = (j0 + q / lado + 0.5f) * P
            fun entra(q: Int) { if (!visto[q]) { visto[q] = true; cola[n++] = q } }
            entra(r * lado + r)
            // Si el punto cae dentro del muro, se sale primero por donde esté más cerca el aire.
            var enMuro = t.muro(nivel, x, z); var mejor = -1; var d2 = Float.MAX_VALUE
            while (k < n) {
                val q = cola[k++]; val px = cx(q); val pz = cz(q); val muro = t.muro(nivel, px, pz)
                if (muro && !enMuro) continue
                if (!muro && enMuro) { enMuro = false; n = 0; k = 0; visto.fill(false); entra(q); continue }
                val d = (px - x) * (px - x) + (pz - z) * (pz - z)
                // La cola va por pasos y no por distancia: se sigue un poco para no quedarse con una esquina más lejana.
                if (mejor >= 0 && d > d2 * 2f + 0.1f) break
                if (!muro && d < d2 && !t.bloquea(nivel, px, pz)) { mejor = q; d2 = d }
                val i = q % lado; val j = q / lado
                if (i > 0) entra(q - 1)
                if (i < lado - 1) entra(q + 1)
                if (j > 0) entra(q - lado)
                if (j < lado - 1) entra(q + lado)
            }
            return if (mejor < 0) null else PuntoInterior(cx(mejor), cz(mejor))
        }
    }
}
