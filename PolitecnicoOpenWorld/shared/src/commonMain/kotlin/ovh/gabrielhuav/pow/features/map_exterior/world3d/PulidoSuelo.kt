package ovh.gabrielhuav.pow.features.map_exterior.world3d

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Limpia los pedazos de banqueta que deja [CorteSuelo]: fuera los islotes sueltos en medio del arroyo y las púas donde una calle corta
 * un andador en sesgo. Solo se usa con piezas ya cortadas, así que casi nunca trabaja.
 */
object PulidoSuelo {
    /** Metros cuadrados que debe medir, como poco, lo que queda rodeado de arroyo, y ancho mínimo de una punta. */
    const val ISLOTE = 3f
    const val PUA = 0.25f
    private const val PASO = 0.25f
    private const val RADIO = 14
    private const val LADO = RADIO * 2 + 1
    private const val ALCANZA = (ISLOTE / (PASO * PASO)).toInt()
    /** Dos orillas se juntan en punta si entre ellas hay menos de unos 35 grados. */
    private const val EN_PUNTA = -0.82f

    /**
     * Cuántos metros cuadrados seguidos sin arroyo hay alrededor de (x, z), ¿son menos de [ISLOTE]? Se riega como agua en cuadritos
     * de 25 cm y se detiene al juntar suficientes; cuenta lo que haya, banqueta o terreno: una banqueta angosta pegada a un lote no es isla.
     * Si lo es y se pide [caja], ahí quedan sus orillas (x0, z0, x1, z1) para taparla de asfalto.
     */
    fun islote(x: Float, z: Float, plan: CiudadPlan, caja: FloatArray? = null): Boolean {
        val cruces = plan.crucesCerca(x, z, RADIO * PASO * 1.5f)
        fun arroyo(px: Float, pz: Float) = plan.rejilla.enArroyo(px, pz) || cruces.any { val dx = px - it[0]; val dz = pz - it[1]; dx * dx + dz * dz < it[2] * it[2] }
        val visto = BooleanArray(LADO * LADO); val cola = IntArray(LADO * LADO)
        var fin = 0; var va = 0
        fun ve(i: Int, j: Int): Boolean {
            if (i !in 0 until LADO || j !in 0 until LADO) return true
            val k = i * LADO + j
            if (!visto[k]) { visto[k] = true; if (!arroyo(x + (i - RADIO) * PASO, z + (j - RADIO) * PASO)) cola[fin++] = k }
            return false
        }
        ve(RADIO, RADIO)
        while (va < fin) {
            if (fin >= ALCANZA) return false
            val k = cola[va++]; val i = k / LADO; val j = k % LADO
            if (ve(i + 1, j) || ve(i - 1, j) || ve(i, j + 1) || ve(i, j - 1)) return false
        }
        if (caja != null) {
            caja[0] = x - PASO; caja[1] = z - PASO; caja[2] = x + PASO; caja[3] = z + PASO
            for (k in 0 until fin) {
                val px = x + (cola[k] / LADO - RADIO) * PASO; val pz = z + (cola[k] % LADO - RADIO) * PASO
                if (px - PASO < caja[0]) caja[0] = px - PASO
                if (pz - PASO < caja[1]) caja[1] = pz - PASO
                if (px + PASO > caja[2]) caja[2] = px + PASO
                if (pz + PASO > caja[3]) caja[3] = pz + PASO
            }
        }
        return true
    }

    /**
     * El pedazo [r] (x, z, u, v) de la pieza [p] sin lo que se adelgaza a menos de [PUA] entre dos orillas libres; nada si no queda casi
     * nada. Una orilla es libre si del otro lado ya no hay de la misma banqueta: las demás las puso el corte y ahí sigue el piso.
     */
    fun sinPuas(r: FloatArray, p: FloatArray, huecos: List<FloatArray>): FloatArray? {
        val n = r.size / 4
        val gira = if (area(r) > 0f) 1f else -1f
        // Por orilla: normal hacia adentro y su distancia al origen.
        val nx = FloatArray(n); val nz = FloatArray(n); val d = FloatArray(n); val libre = BooleanArray(n)
        for (i in 0 until n) {
            val a = i * 4; val b = (i + 1) % n * 4
            val dx = r[b] - r[a]; val dz = r[b + 1] - r[a + 1]; val l = sqrt(dx * dx + dz * dz)
            if (l < 0.02f) continue
            nx[i] = -dz / l * gira; nz[i] = dx / l * gira; d[i] = -(nx[i] * r[a] + nz[i] * r[a + 1])
            val mx = (r[a] + r[b]) / 2f - nx[i] * 0.03f; val mz = (r[a + 1] + r[b + 1]) / 2f - nz[i] * 0.03f
            libre[i] = fueraDeLado(p, mx, mz) || huecos.any { dentroPoligono(it, mx, mz) }
        }
        var q = r
        for (i in 0 until n) for (j in i + 1 until n) {
            if (!libre[i] || !libre[j] || nx[i] * nx[j] + nz[i] * nz[j] > EN_PUNTA) continue
            q = recortar(q, nx[i] + nx[j], nz[i] + nz[j], d[i] + d[j] - PUA)
            if (q.size < 12) return null
        }
        return if (abs(area(q)) < 0.02f) null else q
    }

    /** ¿Se sale de la pieza por un costado? Por las puntas no cuenta: ahí sigue la pieza de junto. */
    private fun fueraDeLado(p: FloatArray, x: Float, z: Float): Boolean {
        val gira = if (area(p) > 0f) 1f else -1f
        for (i in LADOS) {
            val a = i * 4; val b = (i + 1) % 4 * 4
            if (gira * ((p[b] - p[a]) * (z - p[a + 1]) - (p[b + 1] - p[a + 1]) * (x - p[a])) < 0f) return true
        }
        return false
    }

    /** La parte de [p] donde x·a + z·b + c no es negativo. */
    private fun recortar(p: FloatArray, a: Float, b: Float, c: Float): FloatArray {
        val s = ArrayList<Float>(p.size + 4)
        for (i in p.indices step 4) {
            val j = (i + 4) % p.size
            val e = p[i] * a + p[i + 1] * b + c; val f = p[j] * a + p[j + 1] * b + c
            if (e >= 0f) for (k in 0..3) s.add(p[i + k])
            if ((e > 0f && f < 0f) || (e < 0f && f > 0f)) { val t = e / (e - f); for (k in 0..3) s.add(p[i + k] + (p[j + k] - p[i + k]) * t) }
        }
        return s.toFloatArray()
    }

    fun area(p: FloatArray): Float {
        var s = 0f
        for (i in p.indices step 4) { val j = (i + 4) % p.size; s += p[i] * p[j + 1] - p[j] * p[i + 1] }
        return s / 2f
    }

    /** Costados de una pieza de `franja`: van a lo largo de la calle; los otros dos son las puntas. */
    private val LADOS = intArrayOf(1, 3)
}
