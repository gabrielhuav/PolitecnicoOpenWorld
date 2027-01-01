package ovh.gabrielhuav.pow.features.map_exterior.world3d

/**
 * Recorte exacto de los pisos de la ciudad: a un polígono convexo le quita otro (un pedazo del predio de un campus, el arroyo de otra
 * calle). Cada vértice trae [paso] números: x, z y, si los hay, u y v.
 */
internal object CorteSuelo {
    /** Menos metros cuadrados que esto no se recortan ni se dibujan. */
    private const val MIGAJA = 0.02f

    /** [p] sin lo que tapan los [huecos] convexos. Lo que no toca a ninguno sale igual que entró. */
    fun restar(p: FloatArray, paso: Int, huecos: List<FloatArray>): List<FloatArray> {
        var quedan = listOf(p)
        for (k in huecos.indices) if (quedan.any { seTocan(it, paso, huecos[k]) }) quedan = quedan.flatMap { uno(it, paso, huecos[k]) }
        return quedan
    }

    private fun uno(p: FloatArray, paso: Int, h: FloatArray): List<FloatArray> {
        if (!seTocan(p, paso, h)) return listOf(p)
        val sentido = if (areaPoligono(h) > 0f) 1f else -1f
        val fuera = ArrayList<FloatArray>(4)
        var dentro = p
        for (i in h.indices step 2) {
            val j = (i + 2) % h.size
            val lado = { x: Float, z: Float -> sentido * ((h[j] - h[i]) * (z - h[i + 1]) - (h[j + 1] - h[i + 1]) * (x - h[i])) }
            val sale = mitad(dentro, paso) { x, z -> -lado(x, z) }
            if (area(sale, paso) > MIGAJA) fuera.add(sale)
            dentro = mitad(dentro, paso, lado)
            if (area(dentro, paso) < MIGAJA) return listOf(p)
        }
        return fuera
    }

    /** ¿Se cruzan las cajas de los dos? */
    private fun seTocan(p: FloatArray, paso: Int, h: FloatArray): Boolean = (0..1).all { e ->
        var a0 = Float.MAX_VALUE; var a1 = -Float.MAX_VALUE; var b0 = Float.MAX_VALUE; var b1 = -Float.MAX_VALUE
        for (i in e until p.size step paso) { a0 = minOf(a0, p[i]); a1 = maxOf(a1, p[i]) }
        for (i in e until h.size step 2) { b0 = minOf(b0, h[i]); b1 = maxOf(b1, h[i]) }
        a0 < b1 && b0 < a1
    }

    /** La parte de [p] donde [lado] no es negativo. */
    private fun mitad(p: FloatArray, paso: Int, lado: (Float, Float) -> Float): FloatArray {
        val s = ArrayList<Float>(p.size + paso)
        for (i in p.indices step paso) {
            val j = (i + paso) % p.size
            val a = lado(p[i], p[i + 1]); val b = lado(p[j], p[j + 1])
            if (a >= 0f) for (k in 0 until paso) s.add(p[i + k])
            if ((a > 0f && b < 0f) || (a < 0f && b > 0f)) { val f = a / (a - b); for (k in 0 until paso) s.add(p[i + k] + (p[j + k] - p[i + k]) * f) }
        }
        return s.toFloatArray()
    }

    private fun area(p: FloatArray, paso: Int): Float {
        var s = 0f
        for (i in p.indices step paso) { val j = (i + paso) % p.size; s += p[i] * p[j + 1] - p[j] * p[i + 1] }
        return kotlin.math.abs(s) / 2f
    }

    /** Trozos del segmento a-b que quedan fuera de los [huecos], como pares de fracciones 0..1. */
    fun tramosFuera(ax: Float, az: Float, bx: Float, bz: Float, huecos: List<FloatArray>): List<Float> {
        var quedan = listOf(0f, 1f)
        for (h in huecos) {
            val sentido = if (areaPoligono(h) > 0f) 1f else -1f
            var t0 = 0f; var t1 = 1f
            for (i in h.indices step 2) {
                val j = (i + 2) % h.size
                fun lado(x: Float, z: Float) = sentido * ((h[j] - h[i]) * (z - h[i + 1]) - (h[j + 1] - h[i + 1]) * (x - h[i]))
                val a = lado(ax, az); val b = lado(bx, bz)
                if (a < 0f && b < 0f) t1 = -1f else if (a < 0f) t0 = maxOf(t0, a / (a - b)) else if (b < 0f) t1 = minOf(t1, a / (a - b))
            }
            if (t1 - t0 < 1e-3f) continue
            quedan = quedan.chunked(2).flatMap { (q0, q1) -> if (t1 <= q0 || t0 >= q1) listOf(q0, q1) else (if (t0 > q0) listOf(q0, t0) else emptyList()) + (if (t1 < q1) listOf(t1, q1) else emptyList()) }
        }
        return quedan
    }
}
