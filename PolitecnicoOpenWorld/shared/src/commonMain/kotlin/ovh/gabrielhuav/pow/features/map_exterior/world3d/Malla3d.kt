package ovh.gabrielhuav.pow.features.map_exterior.world3d

import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** Bytes por vértice: x,y,z,w (int16) · u,v (uint16) · r,g,b,a (uint8). */
const val BYTES_VERTICE = 16

/** Malla lista para subir a la tarjeta gráfica. [capas] = inicio y cantidad de índices de cada [Capa]. */
class MallaLista(
    val ox: Float, val oz: Float, val escala: Float,
    val vertices: ByteArray, val vDesde: Int, val nVertices: Int,
    val indices: ByteArray, val iDesde: Int, val nIndices: Int,
    val capas: IntArray,
    val min: FloatArray, val max: FloatArray,
) {
    val triangulos: Int get() = nIndices / 3
}

/** Diccionario de celdas (clave de 64 bits) sin cajas: el plano de la ciudad hace cientos de miles de consultas. */
class MapaCeldas<T : Any>(capacidad: Int = 64) {
    // `HashMap<Long, …>` crea un objeto por consulta, y estas tablas se consultan miles de veces al armar la ciudad y en
    // cada cuadro (faroles, paredes): aquí las claves viven en un arreglo plano.
    private var bits = 32 - capacidad.coerceIn(8, 1 shl 24).minus(1).countLeadingZeroBits()
    private var claves = LongArray(1 shl bits)
    private var datos = arrayOfNulls<Any?>(1 shl bits)
    var n = 0
        private set

    private fun lugar(k: Long): Int {
        var i = ((k * -7046029254386353131L) ushr (64 - bits)).toInt()
        val tope = claves.size - 1
        while (datos[i] != null && claves[i] != k) i = (i + 1) and tope
        return i
    }

    @Suppress("UNCHECKED_CAST")
    operator fun get(k: Long): T? = datos[lugar(k)] as T?

    operator fun set(k: Long, v: T) {
        val i = lugar(k)
        if (datos[i] == null) { claves[i] = k; n++ }
        datos[i] = v
        if (n * 10 > claves.size * 6) crecer()
    }

    inline fun obtener(k: Long, crear: () -> T): T = this[k] ?: crear().also { this[k] = it }

    @Suppress("UNCHECKED_CAST")
    fun valores(): List<T> = ArrayList<T>(n).also { l -> for (d in datos) if (d != null) l.add(d as T) }

    private fun crecer() {
        val c = claves; val d = datos
        bits++
        claves = LongArray(1 shl bits); datos = arrayOfNulls(1 shl bits)
        for (i in d.indices) if (d[i] != null) { val j = lugar(c[i]); claves[j] = c[i]; datos[j] = d[i] }
    }
}

/** Lista de índices que crece sin cajas. */
class ListaEnteros(n: Int = 256) {
    var d = IntArray(n)
    var n = 0
        private set
    fun add(v: Int) {
        if (n == d.size) d = d.copyOf(n * 2)
        d[n++] = v
    }
    operator fun get(i: Int): Int = d[i]
    fun clear() { n = 0 }
}

/**
 * Constructor de mallas del mundo estático: una por zona, en centímetros relativos a (ox, oz).
 * [faroles] = x,z,x,z… de los postes de luz cercanos: cada vértice guarda en su alfa cuánta luz le llega de noche.
 */
class Malla3d(private val ox: Float, private val oz: Float, private val faroles: FloatArray = FloatArray(0)) {
    private var vb = ByteArray(4096 * BYTES_VERTICE)
    var nVertices = 0
        private set
    private val capas = Array(Capa.TOTAL) { ListaEnteros() }
    private val mn = floatArrayOf(Float.MAX_VALUE, Float.MAX_VALUE, Float.MAX_VALUE)
    private val mx = floatArrayOf(-Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE)
    val nIndices: Int get() = capas.sumOf { it.n }
    /** Quedan pocos vértices para el límite de índices de 16 bits: quien construye deja de añadir adornos. */
    val llena: Boolean get() = nVertices > 60_000

    private fun corto(o: Int, v: Int) { vb[o] = v.toByte(); vb[o + 1] = (v shr 8).toByte() }

    /** Luz de farol que llega a un punto (0..1). */
    private fun luzFarol(x: Float, y: Float, z: Float): Float {
        var m = 0f
        var i = 0
        while (i < faroles.size) {
            val dx = faroles[i] - x; val dz = faroles[i + 1] - z
            val d2 = dx * dx + dz * dz + (y - 1f) * (y - 1f) * 0.3f
            if (d2 < ALCANCE_FAROL * ALCANCE_FAROL) {
                val f = 1f - sqrt(d2) / ALCANCE_FAROL
                m = max(m, f * sqrt(f))
            }
            i += 2
        }
        return m
    }

    /** [n] = hacia dónde mira, como la empaca [Normal3d.pegar]; de fábrica, hacia arriba. */
    fun vertice(x: Float, y: Float, z: Float, w: Int, u: Float, v: Float, r: Int, g: Int, b: Int, luz: Float = -1f, n: Int = ARRIBA): Int {
        if ((nVertices + 1) * BYTES_VERTICE > vb.size) vb = vb.copyOf(vb.size * 2)
        val o = nVertices * BYTES_VERTICE
        corto(o, ((x - ox) * 100f).roundToInt().coerceIn(-32768, 32767))
        corto(o + 2, (y * 100f).roundToInt().coerceIn(-32768, 32767))
        corto(o + 4, ((z - oz) * 100f).roundToInt().coerceIn(-32768, 32767))
        corto(o + 6, (w and 7) or (n shl 3))
        corto(o + 8, (u * 65535f).roundToInt()); corto(o + 10, (v * 65535f).roundToInt())
        vb[o + 12] = r.coerceIn(0, 255).toByte(); vb[o + 13] = g.coerceIn(0, 255).toByte(); vb[o + 14] = b.coerceIn(0, 255).toByte()
        val l = if (luz >= 0f) luz else if (faroles.isEmpty()) 0f else luzFarol(x, y, z)
        vb[o + 15] = (l * 255f).roundToInt().coerceIn(0, 255).toByte()
        mn[0] = min(mn[0], x); mn[1] = min(mn[1], y); mn[2] = min(mn[2], z)
        mx[0] = max(mx[0], x); mx[1] = max(mx[1], y); mx[2] = max(mx[2], z)
        return nVertices++
    }

    fun triangulo(capa: Int, a: Int, b: Int, c: Int) { val l = capas[capa]; l.add(a); l.add(b); l.add(c) }

    /**
     * Cuadrilátero visto de frente: a abajo-izquierda, b abajo-derecha, c arriba-derecha, d arriba-izquierda.
     * u0..v1 = trozo de la celda en fracción (v crece hacia abajo). [rgb] = 0xRRGGBB, [luz] = factor de sol de la cara según
     * [LuzPs1] (se quita otra vez: el sol lo pone el sombreador; solo cuenta lo que se aparte de él),
     * [luzAbajo] = factor extra de los dos vértices de abajo (mugre y sombra al pie de los muros).
     */
    fun cuad(
        capa: Int, celda: Celda,
        ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float,
        cx: Float, cy: Float, cz: Float, dx: Float, dy: Float, dz: Float,
        rgb: Int, luz: Float, w: Int = 0, u0: Float = 0f, v0: Float = 0f, u1: Float = 1f, v1: Float = 1f,
        luzAbajo: Float = 1f, farol: Float = -1f,
    ) {
        val pu = celda.u0; val pv = celda.v0
        val ku = celda.ku; val kv = celda.kv
        val r = (rgb shr 16) and 255; val g = (rgb shr 8) and 255; val b = rgb and 255
        // Normal por las diagonales: sirve también para los cuadros con un lado colapsado.
        val px = cx - ax; val py = cy - ay; val pz = cz - az; val qx = dx - bx; val qy = dy - by; val qz = dz - bz
        var nx = py * qz - pz * qy; var ny = pz * qx - px * qz; var nz = px * qy - py * qx
        val l = sqrt(nx * nx + ny * ny + nz * nz)
        if (l < 1e-9f) { nx = 0f; ny = 1f; nz = 0f } else { nx /= l; ny /= l; nz /= l }
        val propia = if (w == Marca3d.ENCENDIDO) luz else (luz / LuzPs1.cara(nx, ny, nz)).coerceAtMost(1.15f)
        val lb = propia * luzAbajo
        val rb = (r * lb).toInt(); val gb = (g * lb).toInt(); val bb = (b * lb).toInt()
        val ra = (r * propia).toInt(); val ga = (g * propia).toInt(); val ba = (b * propia).toInt()
        val n = Normal3d.pegar(nx, ny, nz, Normal3d.MUNDO)
        val m = if (w == Marca3d.VENTANA) Ventanas3d.marca((ax + cx) / 2f, (ay + cy) / 2f, (az + cz) / 2f) else w
        val i0 = vertice(ax, ay, az, m, pu + u0 * ku, pv + v1 * kv, rb, gb, bb, farol, n)
        val i1 = vertice(bx, by, bz, m, pu + u1 * ku, pv + v1 * kv, rb, gb, bb, farol, n)
        val i2 = vertice(cx, cy, cz, m, pu + u1 * ku, pv + v0 * kv, ra, ga, ba, farol, n)
        val i3 = vertice(dx, dy, dz, m, pu + u0 * ku, pv + v0 * kv, ra, ga, ba, farol, n)
        val destino = Capa.con(capa, celda.textura)
        triangulo(destino, i0, i1, i2); triangulo(destino, i0, i2, i3)
    }

    /** Pared vertical de (ax, az) a (bx, bz), mirando a la derecha del recorrido visto desde arriba con el norte al frente… es decir, visible desde el lado donde a queda a la izquierda. */
    fun pared(
        capa: Int, celda: Celda, ax: Float, az: Float, bx: Float, bz: Float, y0: Float, y1: Float, rgb: Int,
        w: Int = 0, u0: Float = 0f, v0: Float = 0f, u1: Float = 1f, v1: Float = 1f, luzAbajo: Float = 1f,
    ) {
        val dx = bx - ax; val dz = bz - az
        val l = sqrt(dx * dx + dz * dz)
        if (l < 1e-4f) return
        // Normal hacia quien la mira: (-dz, dx) con x este y z sur.
        val luz = LuzPs1.cara(-dz / l, 0f, dx / l)
        cuad(capa, celda, ax, y0, az, bx, y0, bz, bx, y1, bz, ax, y1, az, rgb, luz, w, u0, v0, u1, v1, luzAbajo)
    }

    /** Prisma cuadrado (8 triángulos, 10 con [tapa]): la versión de lejos de postes y tinacos. */
    fun prisma(capa: Int, celda: Celda, x: Float, z: Float, y0: Float, y1: Float, r: Float, rgb: Int, tapa: Boolean) {
        pared(capa, celda, x - r, z + r, x + r, z + r, y0, y1, rgb, u1 = 0.5f)
        pared(capa, celda, x + r, z + r, x + r, z - r, y0, y1, rgb, u1 = 0.5f)
        pared(capa, celda, x + r, z - r, x - r, z - r, y0, y1, rgb, u1 = 0.5f)
        pared(capa, celda, x - r, z - r, x - r, z + r, y0, y1, rgb, u1 = 0.5f)
        if (tapa) cuad(capa, celda, x - r, y1, z + r, x + r, y1, z + r, x + r, y1, z - r, x - r, y1, z - r, rgb, LuzPs1.ARRIBA, v1 = 0.2f)
    }

    /** Pared larga: repite la celda cada [mu] metros de ancho y [mv] de alto (el atlas no puede repetir solo). */
    fun paredRepetida(
        capa: Int, celda: Celda, ax: Float, az: Float, bx: Float, bz: Float, y0: Float, y1: Float, rgb: Int,
        mu: Float = 4f, mv: Float = 3f, luzAbajo: Float = 1f, w: Int = 0,
    ) {
        val dx = bx - ax; val dz = bz - az
        val l = sqrt(dx * dx + dz * dz)
        if (l < 0.05f || y1 - y0 < 0.02f) return
        var s = 0f
        while (s < l - 0.01f) {
            val t = min(l, s + mu)
            var y = y0
            while (y < y1 - 0.01f) {
                val q = min(y1, y + mv)
                pared(
                    capa, celda, ax + dx * s / l, az + dz * s / l, ax + dx * t / l, az + dz * t / l, y, q, rgb, w,
                    0f, 1f - (q - y) / mv, (t - s) / mu, 1f, if (y == y0) luzAbajo else 1f,
                )
                y = q
            }
            s = t
        }
    }

    /** Pedazo de piso convexo ya recortado: x, z, u, v por vértice, con u y v en fracción de la celda. */
    fun retazo(capa: Int, celda: Celda, p: FloatArray, y: Float, rgb: Int) {
        val n = p.size / 4; val base = nVertices
        val ku = celda.ku; val kv = celda.kv
        val r = (rgb shr 16) and 255; val g = (rgb shr 8) and 255; val b = rgb and 255
        for (i in 0 until n) vertice(p[i * 4], y, p[i * 4 + 1], 0, celda.u0 + p[i * 4 + 2] * ku, celda.v0 + p[i * 4 + 3] * kv, r, g, b)
        val destino = Capa.con(capa, celda.textura)
        for (i in 1 until n - 1) triangulo(destino, base, base + i, base + i + 1)
    }

    /** Polígono plano hacia arriba con textura repetida cada [metros] (cada triángulo se parte en una rejilla), sin lo que tapan los [huecos]. */
    fun piso(capa: Int, celda: Celda, p: FloatArray, y: Float, rgb: Int, metros: Float, huecos: List<FloatArray> = emptyList()) {
        val idx = triangular(p)
        for (t in idx.indices step 3) {
            val a = idx[t]; val b = idx[t + 1]; val c = idx[t + 2]
            pisoTriangulo(capa, celda, floatArrayOf(p[a * 2], p[a * 2 + 1], p[b * 2], p[b * 2 + 1], p[c * 2], p[c * 2 + 1]), y, rgb, metros, huecos)
        }
    }

    private fun pisoTriangulo(capa: Int, celda: Celda, t: FloatArray, y: Float, rgb: Int, m: Float, huecos: List<FloatArray>) {
        val x0 = minOf(t[0], t[2], t[4]); val x1 = maxOf(t[0], t[2], t[4])
        val z0 = minOf(t[1], t[3], t[5]); val z1 = maxOf(t[1], t[3], t[5])
        var i = kotlin.math.floor(x0 / m).toInt()
        while (i * m < x1 - 1e-3f) {
            var j = kotlin.math.floor(z0 / m).toInt()
            while (j * m < z1 - 1e-3f) {
                var q = t
                q = recortar(q, 0, i * m, true); q = recortar(q, 0, (i + 1) * m, false)
                q = recortar(q, 1, j * m, true); q = recortar(q, 1, (j + 1) * m, false)
                if (q.size >= 6) for (r in CorteSuelo.restar(q, 2, huecos)) abanico(capa, celda, r, y, rgb, i * m, j * m, m)
                j++
            }
            i++
        }
    }

    /** Recorta un polígono convexo por x o z = [lim]; [mayor] = conservar lo que pasa del límite. */
    private fun recortar(p: FloatArray, eje: Int, lim: Float, mayor: Boolean): FloatArray {
        val n = p.size / 2
        if (n < 3) return p
        val s = ArrayList<Float>(p.size + 4)
        for (i in 0 until n) {
            val j = (i + 1) % n
            val a = p[i * 2 + eje]; val b = p[j * 2 + eje]
            val da = if (mayor) a >= lim else a <= lim
            val db = if (mayor) b >= lim else b <= lim
            if (da) { s.add(p[i * 2]); s.add(p[i * 2 + 1]) }
            if (da != db) {
                val f = (lim - a) / (b - a)
                s.add(p[i * 2] + (p[j * 2] - p[i * 2]) * f); s.add(p[i * 2 + 1] + (p[j * 2 + 1] - p[i * 2 + 1]) * f)
            }
        }
        return s.toFloatArray()
    }

    private fun abanico(capa: Int, celda: Celda, p: FloatArray, y: Float, rgb: Int, x0: Float, z0: Float, m: Float) {
        val pu = celda.u0; val pv = celda.v0; val ku = celda.ku; val kv = celda.kv
        val r = (rgb shr 16) and 255; val g = (rgb shr 8) and 255; val b = rgb and 255
        val n = p.size / 2
        val base = nVertices
        for (i in 0 until n) {
            val u = ((p[i * 2] - x0) / m).coerceIn(0f, 1f); val v = ((p[i * 2 + 1] - z0) / m).coerceIn(0f, 1f)
            vertice(p[i * 2], y, p[i * 2 + 1], 0, pu + u * ku, pv + v * kv, r, g, b)
        }
        val destino = Capa.con(capa, celda.textura)
        for (i in 1 until n - 1) triangulo(destino, base, base + i, base + i + 1)
    }

    /**
     * Copia un modelo ya girado y colocado. [rumbo] = hacia dónde mira su frente. [detalle] = solo se dibuja de cerca (los del
     * kit dejan sus recortes a la vista; los de la tercera textura se van completos).
     */
    fun modelo(m: Modelo3d, x: Float, y: Float, z: Float, rumbo: Float, k: Float = 1f, tinte: Int = 0xFFFFFF, detalle: Boolean = false) {
        if (nVertices + m.nVertices > 65_000) return
        val c = -cos(rumbo) * k; val s = sin(rumbo) * k
        val tr = (tinte shr 16) and 255; val tg = (tinte shr 8) and 255; val tb = tinte and 255
        val base = nVertices
        for (i in 0 until m.nVertices) {
            val mxx = m.pos[i * 3]; val my = m.pos[i * 3 + 1]; val mz = m.pos[i * 3 + 2]
            val n = m.nor?.let { q -> Normal3d.pegar(q[i * 3] * c + q[i * 3 + 2] * s, q[i * 3 + 1] * k, -q[i * 3] * s + q[i * 3 + 2] * c, Normal3d.MUNDO) } ?: ARRIBA
            vertice(
                x + mxx * c + mz * s, y + my * k, z - mxx * s + mz * c, m.w[i].toInt(), m.uv[i * 2], m.uv[i * 2 + 1],
                (m.col[i * 4].toInt() and 255) * tr / 255, (m.col[i * 4 + 1].toInt() and 255) * tg / 255, (m.col[i * 4 + 2].toInt() and 255) * tb / 255,
                if (m.w[i].toInt() == Marca3d.ENCENDIDO) 0f else -1f, n,
            )
        }
        for (cp in 0 until minOf(m.capas.size / 2, Capa.TOTAL)) {
            val destino = Capa.con(if (detalle && (cp == Capa.SOLIDO || m.textura == 2)) Capa.DETALLE else cp, m.textura)
            val ini = m.capas[cp * 2]
            val l = capas[destino]
            for (j in ini until ini + m.capas[cp * 2 + 1]) l.add(base + m.indices[j])
        }
    }

    fun lista(): MallaLista {
        val total = nIndices
        val ib = ByteArray(total * 2)
        val rangos = IntArray(Capa.TOTAL * 2)
        var k = 0
        for (c in 0 until Capa.TOTAL) {
            rangos[c * 2] = k
            val l = capas[c]
            for (i in 0 until l.n) { val v = l[i]; ib[k * 2] = v.toByte(); ib[k * 2 + 1] = (v shr 8).toByte(); k++ }
            rangos[c * 2 + 1] = l.n
        }
        return MallaLista(ox, oz, 0.01f, vb, 0, nVertices, ib, 0, total, rangos, mn, mx)
    }

    companion object {
        /** Metros que alumbra un farol. */
        const val ALCANCE_FAROL = 11f
        private val ARRIBA = Normal3d.pegar(0f, 1f, 0f, Normal3d.MUNDO)
    }
}
