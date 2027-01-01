package ovh.gabrielhuav.pow.features.map_exterior.world3d

import kotlin.concurrent.Volatile
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

// PLANO de la ciudad: a partir de las calles reales (OSM) decide dónde van lotes, postes, puestos y cruces.
// Se calcula una sola vez por red de calles, en segundo plano, y es determinista: la misma calle da siempre las
// mismas casas en todos los teléfonos. Las mallas se construyen después, zona por zona (CiudadMallas.kt).

enum class TipoCalle { AVENIDA, CALLE, SERVICIO, PEATONAL }

/** Calle en metros locales. [p] = x,z,x,z… [mitad] = medio ancho de arroyo. */
class Calle3d(val id: Long, val p: FloatArray, val mitad: Float, val tipo: TipoCalle, val nombre: String? = null) {
    val nPuntos: Int get() = p.size / 2
    val autos: Boolean get() = tipo != TipoCalle.PEATONAL
    /** Semilla de sus árboles y pisos. Una avenida viene en muchos pedazos: con el mismo nombre, la misma semilla. */
    val arte: Long = nombre?.fold(17L) { s, ch -> s * 31 + ch.code } ?: id
    /** Ancho de banqueta a cada lado (0 = sin banqueta). */
    val acera: Float get() = when (tipo) { TipoCalle.AVENIDA -> 3f; TipoCalle.CALLE -> 2.2f; else -> 0f }

    /** Vectores de inglete por vértice: desplazar d metros a la derecha del recorrido = punto + m*d. */
    val inglete: FloatArray = FloatArray(p.size).also { m ->
        val n = p.size / 2
        for (i in 0 until n) {
            var nx = 0f; var nz = 0f; var px = 0f; var pz = 0f
            if (i > 0) { val d = dir(i - 1); px = -d.second; pz = d.first }
            if (i < n - 1) { val d = dir(i); nx = -d.second; nz = d.first }
            if (i == 0) { px = nx; pz = nz }
            if (i == n - 1) { nx = px; nz = pz }
            var sx = px + nx; var sz = pz + nz
            val l = sqrt(sx * sx + sz * sz)
            if (l < 1e-3f) { sx = nx; sz = nz } else { sx /= l; sz /= l }
            val c = max(0.55f, sx * nx + sz * nz)
            m[i * 2] = sx / c; m[i * 2 + 1] = sz / c
        }
    }

    private fun dir(i: Int): Pair<Float, Float> {
        val dx = p[i * 2 + 2] - p[i * 2]; val dz = p[i * 2 + 3] - p[i * 2 + 1]
        val l = max(1e-4f, sqrt(dx * dx + dz * dz))
        return Pair(dx / l, dz / l)
    }

    /** Distancia acumulada hasta cada vértice. */
    val largo: FloatArray = FloatArray(p.size / 2).also { a ->
        for (i in 1 until a.size) {
            val dx = p[i * 2] - p[i * 2 - 2]; val dz = p[i * 2 + 1] - p[i * 2 - 1]
            a[i] = a[i - 1] + sqrt(dx * dx + dz * dz)
        }
    }
    val total: Float get() = if (largo.isEmpty()) 0f else largo[largo.size - 1]

    /** Punto y dirección a [s] metros del inicio: escribe x, z, tx, tz. */
    fun en(s: Float, out: FloatArray) {
        var i = 0
        while (i < largo.size - 2 && largo[i + 1] < s) i++
        val l = max(1e-4f, largo[i + 1] - largo[i])
        val f = ((s - largo[i]) / l).coerceIn(0f, 1f)
        val dx = p[i * 2 + 2] - p[i * 2]; val dz = p[i * 2 + 3] - p[i * 2 + 1]
        out[0] = p[i * 2] + dx * f; out[1] = p[i * 2 + 1] + dz * f
        out[2] = dx / l; out[3] = dz / l
    }
}

/**
 * Índice de segmentos por celdas: responde "¿qué tan lejos está el borde de la calle más cercana?" sin recorrerlas todas.
 * Todo en arreglos planos: se consulta cientos de miles de veces al planear la ciudad.
 */
class RejillaCalles(calles: List<Calle3d>) {
    /** ax, az, bx, bz, medio ancho por segmento. */
    private var s = FloatArray(4096 * 5)
    private var ns = 0
    private val deCalle = ListaEnteros(4096)
    /** Por segmento: 1 = ahí empieza la calle, 2 = ahí termina. Esas puntas se dibujan planas; en un doblez se cuenta redondo. */
    private val puntas = ListaEnteros(4096)
    private val conAutos = BooleanArray(calles.size) { calles[it].autos }
    private val aceras = FloatArray(calles.size) { calles[it].acera }
    private var i0 = 0; private var j0 = 0; private var ni = 0; private var nj = 0
    private var lado = LADO
    private val inicio: IntArray
    private val ids: IntArray

    init {
        calles.forEachIndexed { ci, c ->
            for (i in 0 until c.nPuntos - 1) {
                val ax = c.p[i * 2]; val az = c.p[i * 2 + 1]; val bx = c.p[i * 2 + 2]; val bz = c.p[i * 2 + 3]
                val n = max(1, (sqrt((bx - ax) * (bx - ax) + (bz - az) * (bz - az)) / LADO).toInt() + 1)
                for (k in 0 until n) {
                    val f0 = k / n.toFloat(); val f1 = (k + 1) / n.toFloat()
                    if ((ns + 1) * 5 > s.size) s = s.copyOf(s.size * 2)
                    val o = ns++ * 5
                    s[o] = ax + (bx - ax) * f0; s[o + 1] = az + (bz - az) * f0; s[o + 2] = ax + (bx - ax) * f1; s[o + 3] = az + (bz - az) * f1
                    s[o + 4] = c.mitad; deCalle.add(ci)
                    puntas.add((if (i == 0 && k == 0) 1 else 0) + if (i == c.nPuntos - 2 && k == n - 1) 2 else 0)
                }
            }
        }
        medir()
        // Dos vueltas: primero cuántos hay por celda y luego dónde va cada uno.
        val cuenta = IntArray(ni * nj + 1)
        for (g in 0 until ns) celdasDe(g) { cuenta[it + 1]++ }
        for (i in 1 until cuenta.size) cuenta[i] += cuenta[i - 1]
        inicio = cuenta; ids = IntArray(cuenta[cuenta.size - 1])
        val puesto = cuenta.copyOf()
        for (g in 0 until ns) celdasDe(g) { ids[puesto[it]++] = g }
    }

    /** Caja que cubre todo. Si una calle larguísima la hace enorme, las celdas crecen en vez de gastar memoria. */
    private fun medir() {
        if (ns == 0) return
        var x0 = Float.MAX_VALUE; var z0 = Float.MAX_VALUE; var x1 = -Float.MAX_VALUE; var z1 = -Float.MAX_VALUE
        for (g in 0 until ns) {
            val o = g * 5; val r = s[o + 4] + ALCANCE
            x0 = min(x0, min(s[o], s[o + 2]) - r); x1 = max(x1, max(s[o], s[o + 2]) + r)
            z0 = min(z0, min(s[o + 1], s[o + 3]) - r); z1 = max(z1, max(s[o + 1], s[o + 3]) + r)
        }
        while (((x1 - x0) / lado + 2) * ((z1 - z0) / lado + 2) > MAX_CELDAS) lado *= 1.5f
        i0 = celda(x0); j0 = celda(z0); ni = celda(x1) - i0 + 1; nj = celda(z1) - j0 + 1
    }

    private inline fun celdasDe(g: Int, hacer: (Int) -> Unit) {
        val o = g * 5; val r = s[o + 4] + ALCANCE
        for (i in celda(min(s[o], s[o + 2]) - r)..celda(max(s[o], s[o + 2]) + r)) {
            for (j in celda(min(s[o + 1], s[o + 3]) - r)..celda(max(s[o + 1], s[o + 3]) + r)) hacer((i - i0) * nj + (j - j0))
        }
    }

    private fun celdaEn(x: Float, z: Float): Int {
        val i = celda(x) - i0; val j = celda(z) - j0
        return if (i < 0 || j < 0 || i >= ni || j >= nj) -1 else i * nj + j
    }

    private fun d2(g: Int, x: Float, z: Float): Float { val o = g * 5; return distancia2Segmento(x, z, s[o], s[o + 1], s[o + 2], s[o + 3]) }

    /** Metros al borde de la calle más cercana (negativo = encima de ella). Más allá de [ALCANCE] devuelve [ALCANCE]. */
    fun borde(x: Float, z: Float, excepto: Int = -1): Float {
        val c = celdaEn(x, z)
        if (c < 0) return ALCANCE
        var m = ALCANCE
        for (k in inicio[c] until inicio[c + 1]) {
            val g = ids[k]
            if (deCalle[g] == excepto) continue
            val d = sqrt(d2(g, x, z)) - s[g * 5 + 4]
            if (d < m) m = d
        }
        return m
    }

    /** Agrega a [l] los arroyos (rectángulos) de otras calles que quedan a menos de [r] metros de (x, z). */
    fun arroyosCerca(x: Float, z: Float, r: Float, excepto: Int, l: MutableList<FloatArray>) {
        val c = celdaEn(x, z)
        if (c < 0) return
        for (k in inicio[c] until inicio[c + 1]) {
            val g = ids[k]; val o = g * 5; val t = s[o + 4] + r
            if (deCalle[g] == excepto || !conAutos[deCalle[g]] || d2(g, x, z) > t * t) continue
            val dx = s[o + 2] - s[o]; val dz = s[o + 3] - s[o + 1]; val d = sqrt(dx * dx + dz * dz)
            if (d < 0.01f) continue
            val nx = -dz / d * s[o + 4]; val nz = dx / d * s[o + 4]
            l.add(floatArrayOf(s[o] - nx, s[o + 1] - nz, s[o + 2] - nx, s[o + 3] - nz, s[o + 2] + nx, s[o + 3] + nz, s[o] + nx, s[o + 1] + nz))
        }
    }

    /** ¿Cae (x, z) en un arroyo dibujado? Sin los cruces: ver [CiudadPlan.crucesCerca]. */
    fun enArroyo(x: Float, z: Float): Boolean {
        val c = celdaEn(x, z)
        if (c < 0) return false
        for (k in inicio[c] until inicio[c + 1]) {
            val g = ids[k]; val t = s[g * 5 + 4]
            if (!conAutos[deCalle[g]] || d2(g, x, z) >= t * t) continue
            val o = g * 5; val dx = s[o + 2] - s[o]; val dz = s[o + 3] - s[o + 1]; val p = (x - s[o]) * dx + (z - s[o + 1]) * dz
            if ((p >= 0f || puntas[g] and 1 == 0) && (p <= dx * dx + dz * dz || puntas[g] and 2 == 0)) return true
        }
        return false
    }

    /** ¿Un arroyo, un andador o su banqueta cubren de verdad (x, z)? Sin holgura: lo que esto niega, se ve. */
    fun cubre(x: Float, z: Float): Boolean {
        val c = celdaEn(x, z)
        if (c < 0) return false
        for (k in inicio[c] until inicio[c + 1]) {
            val g = ids[k]; val t = s[g * 5 + 4] + aceras[deCalle[g]] - 0.05f
            if (d2(g, x, z) >= t * t) continue
            val o = g * 5; val dx = s[o + 2] - s[o]; val dz = s[o + 3] - s[o + 1]; val p = (x - s[o]) * dx + (z - s[o + 1]) * dz
            if ((p >= 0f || puntas[g] and 1 == 0) && (p <= dx * dx + dz * dz || puntas[g] and 2 == 0)) return true
        }
        return false
    }

    /** ¿Hay una calle a menos de [r] metros de su borde? Igual que `borde(x, z) < r`, pero se detiene en la primera. */
    fun cerca(x: Float, z: Float, r: Float): Boolean {
        val c = celdaEn(x, z)
        if (c < 0) return false
        for (k in inicio[c] until inicio[c + 1]) {
            val g = ids[k]; val t = s[g * 5 + 4] + r
            if (d2(g, x, z) < t * t) return true
        }
        return false
    }

    /** Índice de la calle cuyo centro queda más cerca (dentro de su arroyo + [ALCANCE]); -1 = ninguna. Con [conArroyo] no cuentan los andadores, y [excepto] nunca. */
    fun calleEn(x: Float, z: Float, conArroyo: Boolean = false, excepto: Int = -1): Int {
        val c = celdaEn(x, z)
        if (c < 0) return -1
        var m = Float.MAX_VALUE; var r = -1
        for (k in inicio[c] until inicio[c + 1]) {
            val g = ids[k]
            if ((conArroyo && !conAutos[deCalle[g]]) || deCalle[g] == excepto) continue
            val d = sqrt(d2(g, x, z)) - s[g * 5 + 4]
            if (d < m) { m = d; r = deCalle[g] }
        }
        return if (m <= ALCANCE) r else -1
    }

    /** Pares de calles cuyos arroyos quedan a menos de [hasta] metros, con esa distancia (negativa = encimados). Puede repetir un par. */
    fun vecinas(hasta: Float, hacer: (Int, Int, Float) -> Unit) {
        for (c in 0 until ni * nj) for (k in inicio[c] until inicio[c + 1]) for (l in k + 1 until inicio[c + 1]) {
            val g = ids[k]; val h = ids[l]
            if (deCalle[g] == deCalle[h]) continue
            val a = g * 5; val b = h * 5; val r = s[a + 4] + s[b + 4]
            if (max(min(s[a], s[a + 2]) - max(s[b], s[b + 2]), min(s[b], s[b + 2]) - max(s[a], s[a + 2])) > r + hasta) continue
            if (max(min(s[a + 1], s[a + 3]) - max(s[b + 1], s[b + 3]), min(s[b + 1], s[b + 3]) - max(s[a + 1], s[a + 3])) > r + hasta) continue
            val d = distanciaSegmentos(s[a], s[a + 1], s[a + 2], s[a + 3], s[b], s[b + 1], s[b + 2], s[b + 3]) - r
            if (d < hasta) hacer(deCalle[g], deCalle[h], d)
        }
    }

    private fun celda(v: Float): Int = floor(v / lado).toInt()

    companion object {
        private const val LADO = 24f
        private const val MAX_CELDAS = 250_000f
        const val ALCANCE = 6f
        fun clave(i: Int, j: Int): Long = (i.toLong() shl 32) xor (j.toLong() and 0xFFFFFFFFL)
    }
}

enum class UsoLote { CASA, NEGOCIO, EDIFICIO, BARDA, BODEGA }

/**
 * Un predio con su construcción. (cx, cz) = centro del frente, sobre el paño de la banqueta; (ux, uz) = de izquierda a
 * derecha visto desde la calle; la calle queda hacia (-uz, ux)… es decir, la normal del frente es (nx, nz) = (-uz, ux).
 */
class Lote(
    val cx: Float, val cz: Float, val ux: Float, val uz: Float, val ancho: Float, val fondo: Float,
    val uso: UsoLote, val pisos: Int, val semilla: Long,
    /** Está en el corazón de la manzana: casi no se ve desde la calle, así que lleva menos adornos. */
    val interior: Boolean = false,
) {
    /** Alto del costado izquierdo y derecho que ya tapa la construcción de junto (0 = se ve completo). */
    var tapaIzq = 0f; var tapaDer = 0f
    /** Qué tan vivos son sus colores; nunca hay dos de acento juntas. */
    internal var tono = ArteCiudad.Tono.APAGADO
    /** Su mural, anuncio o grafiti, el único que lleva, con la cara (0 = frente, 1 = derecha, 3 = izquierda) y el módulo donde va. */
    internal var ilustrado: Celda? = null
    /** Su fachada, si [CiudadPlan] le escogió una vistosa; si no, la que le toca por su semilla. */
    internal var vestido: ArteCiudad.Fachada? = null
    internal val fachada: ArteCiudad.Fachada get() = vestido ?: ArteCiudad.fachada(semilla, uso == UsoLote.EDIFICIO, tono)
    internal var cara = 0
    internal var modulo = 0
    /** Módulos que ocupa su mural: los de ocho metros y los pintados a dos pisos en un edificio llevan dos. */
    internal var largoMural = 1
    /** ¿Va a dos pisos de alto? */
    internal var muralAlto = false
    internal fun enMural(i: Int): Boolean = ilustrado != null && i >= modulo && i < modulo + largoMural
    /** ¿Le toca el balcón vistoso de su fachada? */
    internal var balcon = false
    /** ¿Su entrada lleva el rótulo «EDIFICIO 5» de la textura? Uno sí; en los de junto se vería copiado. */
    internal var rotulado = false
    /** Pura barda de frente, sin terreno atrás: cierra el hueco entre dos construcciones. */
    val cierre: Boolean get() = fondo < 1f
    /** Su fachada trae el letrero «cuidado con el perro»; lo apunta [CiudadMallas] al dibujarlo. */
    @Volatile var conPerro = false

    /** Anota qué costados se tapan entre dos lotes pegados y alineados: esas paredes no se dibujan. */
    fun juntoA(o: Lote) {
        if (ux * o.ux + uz * o.uz < 0.9999f) return
        val a = esquinas; val b = o.esquinas
        if (pegados(a, 2, b, 0)) { tapaDer = tapa(o); o.tapaIzq = o.tapa(this) } else if (pegados(a, 0, b, 2)) { tapaIzq = tapa(o); o.tapaDer = o.tapa(this) }
    }

    /** El azar con el que [CiudadMallas] lo dibuja. En un negocio, lo primero que sale de ahí es en qué módulo va el local. */
    internal fun azar(): Azar = Azar(semilla xor 0x5DEECE66DL)

    /** El portón de una barda (-1 = no lleva): lejos de su mural. De un solo módulo lleva una cosa o la otra. */
    internal val porton: Int get() {
        val n = modulos(ancho); val sorteo = ArteCiudad.cual(semilla, 221, 12)
        return if (ancho < 3f || (ilustrado != null && n <= largoMural)) -1 else if (ilustrado != null) (modulo + largoMural + sorteo % (n - largoMural)) % n else if (n == 3) 1 else sorteo % min(n, 2)
    }

    /** ¿Por el módulo [i] del frente se entra: la puerta de la casa, la del local o el portón? */
    internal fun esPuerta(i: Int): Boolean {
        val n = modulos(ancho)
        return when (uso) {
            // Con mural en el frente, la puerta va en el módulo que sigue.
            UsoLote.CASA -> i == if (ilustrado != null && cara == 0 && n > largoMural) (modulo + largoMural) % n else ArteCiudad.cual(semilla, 212, n)
            UsoLote.NEGOCIO -> i == azar().n(n) || i == ArteCiudad.cual(semilla, 212, n)
            UsoLote.EDIFICIO, UsoLote.BODEGA -> i == n / 2
            // Una barda larga lleva puerta cada dos módulos.
            UsoLote.BARDA -> porton.let { it >= 0 && !enMural(i) && (i == it || (n > 3 && (i - it) % 2 == 0)) }
        }
    }

    private fun tapa(o: Lote): Float = if (o.fondo >= fondo - 0.05f) o.alto else 0f
    private fun pegados(a: FloatArray, i: Int, b: FloatArray, j: Int): Boolean = abs(a[i] - b[j]) < 0.06f && abs(a[i + 1] - b[j + 1]) < 0.06f

    val nx: Float get() = -uz
    val nz: Float get() = ux
    val alto: Float get() = when (uso) { UsoLote.BARDA -> 2.4f; UsoLote.BODEGA -> 5.5f; else -> pisos * ALTO_PISO }
    /** Esquinas en orden: frente-izquierda, frente-derecha, fondo-derecha, fondo-izquierda. */
    val esquinas: FloatArray by lazy(LazyThreadSafetyMode.PUBLICATION) {
        val m = ancho / 2f
        floatArrayOf(
            cx - ux * m, cz - uz * m, cx + ux * m, cz + uz * m,
            cx + ux * m - nx * fondo, cz + uz * m - nz * fondo, cx - ux * m - nx * fondo, cz - uz * m - nz * fondo,
        )
    }

    companion object {
        const val ALTO_PISO = 3f
        /** En cuántos módulos de unos 4 m se reparte un muro de [largo] metros. */
        fun modulos(largo: Float): Int = max(1, (largo / 4f + 0.4f).toInt())
    }
}

/** Adorno del kit colocado en la calle. [detalle] = solo se dibuja de cerca. */
class Objeto3d(val modelo: String, val x: Float, val y: Float, val z: Float, val rumbo: Float, val k: Float = 1f, val detalle: Boolean = true, val tinte: Int = 0xFFFFFF, dibujo: String? = null) {
    /** El modelo que se ve. Una señal nueva pesa, estorba y se cae igual que la de siempre ([modelo]): solo cambia la lámina. */
    val dibujo: String = dibujo ?: modelo
    /** Un coche se lo llevó: no se dibuja en la calle hasta que se levante. */
    @Volatile var tirado = false
        private set
    internal var bultos: Array<Bulto3d>? = null
    internal var gente: ArrayList<Vecino3d>? = null

    /** Lo tira un coche ([si]) o se vuelve a levantar: con él van su bulto y quien lo atiende. */
    fun tumbar(si: Boolean) {
        tirado = si
        bultos?.forEach { it.quitado = si }
        gente?.forEach { it.sinPuesto = si }
    }
}

/** Cable colgado entre dos postes. */
class Cable3d(val ax: Float, val az: Float, val bx: Float, val bz: Float)

/** Rectángulo pintado en el piso (paso de cebra, coladera, tope). (dx, dz) = dirección de la calle. */
class Pinta3d(val celda: Celda, val x: Float, val z: Float, val dx: Float, val dz: Float, val largo: Float, val ancho: Float, val y: Float = 0.055f, val giro: Boolean = false, val rgb: Int = 0xF4F0E6) {
    /** Sus cuatro esquinas (x, z), en orden. */
    val esquinas: FloatArray get() = floatArrayOf(
        x + dz * ancho / 2f - dx * largo / 2f, z - dx * ancho / 2f - dz * largo / 2f, x - dz * ancho / 2f - dx * largo / 2f, z + dx * ancho / 2f - dz * largo / 2f,
        x - dz * ancho / 2f + dx * largo / 2f, z + dx * ancho / 2f + dz * largo / 2f, x + dz * ancho / 2f + dx * largo / 2f, z - dx * ancho / 2f + dz * largo / 2f,
    )
}

/** Huella real de OpenStreetMap en metros locales. */
class Huella3d(val id: Long, val p: FloatArray, val alto: Float, val clase: ClaseHuella, val nombre: String = "") {
    private var padre: Huella3d? = null
    /** La que le da su material: la primera de las de su clase que se enciman (el mapa trae parques dentro de parques). */
    val raiz: Huella3d get() = padre?.raiz ?: this

    /** Pies de una techumbre: x, z. Sin ellos el techo flota. */
    var columnas = FloatArray(0)
        internal set

    internal fun unir(o: Huella3d) { val a = raiz; val b = o.raiz; if (a !== b) b.padre = a }
}
/** El orden es el de `empaquetar_calles.mjs`: los valores nuevos van AL FINAL. */
enum class ClaseHuella { EDIFICIO, ESCUELA, TECHO, CANCHA, ESTACIONAMIENTO, PARQUE, AGUA, PLAZA }

/** Huella que sale de su zona ([ix], [iz]); [caja] = x mínima, z mínima, x máxima, z máxima. */
class HuellaGrande(val ix: Int, val iz: Int, val caja: FloatArray)

/** Lo que cae en una zona de [CiudadPlan.ZONA] metros. */
class ZonaPlan(val ix: Int, val iz: Int) {
    val tramos = ListaEnteros(32)
    val lotes = ArrayList<Lote>()
    val objetos = ArrayList<Objeto3d>()
    val cables = ArrayList<Cable3d>()
    val pintas = ArrayList<Pinta3d>()
    /** x, z, medio ancho y la calle que le da su material. */
    val cruces = ArrayList<FloatArray>()
    val huellas = ArrayList<Huella3d>()
    /** Quienes atienden los puestos, bailan o descansan aquí. */
    val vecinos = ArrayList<Vecino3d>()
}

class CiudadPlan(
    val calles: List<Calle3d>,
    val huellas: List<Huella3d>,
    /** Predios con modelo propio (campus horneados): aquí la ciudad no pone nada. */
    private val excluidos: List<FloatArray>,
    /** Puertas peatonales de esos predios (x, z): afuera siempre hay puestos y, si cabe, una plaza. */
    private val puertas: List<FloatArray> = emptyList(),
) {
    val rejilla = RejillaCalles(calles)
    private val zonas = MapaCeldas<ZonaPlan>(1024)
    private val lotesPorCelda = MapaCeldas<ArrayList<Lote>>(4096)
    private val huellasPorCelda = MapaCeldas<ArrayList<Huella3d>>(256)
    private val farolesPorZona = MapaCeldas<ArrayList<FloatArray>>(1024)
    private val limitesExcluidos = excluidos.map(::limites)
    /** Los mismos predios en triángulos, para quitarles exactamente eso a los pisos de la ciudad. */
    internal val predios: List<FloatArray> = excluidos.flatMap { p -> triangular(p).toList().chunked(3).map { t -> FloatArray(6) { p[t[it / 2] * 2 + it % 2] } } }
    /** Orillas de esos predios: ax, az, bx, bz con el predio a la derecha de quien va de a hacia b. */
    internal val orillas: List<FloatArray> = excluidos.flatMap { p ->
        p.indices.step(2).map { i -> val j = (i + 2) % p.size; if (areaPoligono(p) > 0f) floatArrayOf(p[i], p[i + 1], p[j], p[j + 1]) else floatArrayOf(p[j], p[j + 1], p[i], p[i + 1]) }
    }
    private val orden = calles.indices.sortedWith(compareBy({ calles[it].tipo.ordinal }, { calles[it].id }))
    internal val suelos = SuelosCiudad(calles, rejilla, orden)
    /** Postes, árboles, puestos: lo que no se atraviesa. */
    val bultos = Bultos3d()
    /** Edificios y parques más grandes que su zona. */
    val grandes = ArrayList<HuellaGrande>()
    /** Centro de cada plaza inventada. */
    val plazas = ArrayList<FloatArray>()
    var nLotes = 0
        private set
    /** Salida reutilizable de [Calle3d.en]. Va antes del `init`, que ya la usa. */
    private val q = FloatArray(4)
    private val caja = FloatArray(6)
    /** Huecos del corazón de las manzanas que esperan árboles. */
    private val siembra = ArrayList<Pair<FloatArray, Azar>>()

    init {
        for (h in huellas) registrarHuella(h)
        for (i in orden) tramosDe(i)
        cruces()
        plazas(orden)
        for (h in huellas) if (h.clase == ClaseHuella.TECHO) columnas(h)
        for (i in orden) lotesDe(i)
        corazones()
        for (i in orden) cerrar(i)
        // Hasta que ya está todo construido: si no, una casa que llega después se queda con el árbol adentro.
        for ((p, az) in siembra) sembrar(p[0], p[1], az)
        ilustrar()
        // De lo que no puede faltar a lo que cabe donde sobre lugar: cada cosa respeta a las que ya están.
        for (i in orden) if (amueblada(calles[i])) postes(calles[i], i)
        for (p in puertas) puestosDePuerta(p)
        for (i in orden) if (amueblada(calles[i])) mobiliarioDe(i)
        for (i in orden) if (amueblada(calles[i])) rellenar(i)
        for (h in huellas) if (h.clase == ClaseHuella.PARQUE) parque(h) else if (h.clase == ClaseHuella.CANCHA) cancha(h)
    }

    fun zona(ix: Int, iz: Int): ZonaPlan? = zonas[RejillaCalles.clave(ix, iz)]
    private fun zonaDe(x: Float, z: Float): ZonaPlan {
        val i = indice(x); val j = indice(z)
        return zonas.obtener(RejillaCalles.clave(i, j)) { ZonaPlan(i, j) }
    }

    /** Faroles que alumbran la zona (los suyos y los de las vecinas): x,z,x,z… */
    fun faroles(ix: Int, iz: Int): FloatArray {
        val r = ArrayList<Float>()
        val x0 = ix * ZONA - Malla3d.ALCANCE_FAROL; val x1 = (ix + 1) * ZONA + Malla3d.ALCANCE_FAROL
        val z0 = iz * ZONA - Malla3d.ALCANCE_FAROL; val z1 = (iz + 1) * ZONA + Malla3d.ALCANCE_FAROL
        for (i in ix - 1..ix + 1) for (j in iz - 1..iz + 1) farolesPorZona[RejillaCalles.clave(i, j)]?.forEach {
            if (it[0] in x0..x1 && it[1] in z0..z1) { r.add(it[0]); r.add(it[1]) }
        }
        return r.toFloatArray()
    }

    /** Luz de farol (0..1) en un punto; no crea basura, se llama por actor. */
    fun luzFarol(x: Float, z: Float): Float {
        var m = 0f
        for (i in indice(x - Malla3d.ALCANCE_FAROL)..indice(x + Malla3d.ALCANCE_FAROL)) for (j in indice(z - Malla3d.ALCANCE_FAROL)..indice(z + Malla3d.ALCANCE_FAROL)) {
            val l = farolesPorZona[RejillaCalles.clave(i, j)] ?: continue
            for (k in l.indices) {
                val dx = l[k][0] - x; val dz = l[k][1] - z
                val f = 1f - sqrt(dx * dx + dz * dz) / Malla3d.ALCANCE_FAROL
                if (f > 0f) m = max(m, f * sqrt(f))
            }
        }
        return m
    }

    /** Recorre los faroles a menos de [r] metros sin crear listas. */
    inline fun farolesCerca(x: Float, z: Float, r: Float, hacer: (Float, Float) -> Unit) {
        for (i in indice(x - r)..indice(x + r)) for (j in indice(z - r)..indice(z + r)) {
            val l = farolesDe(i, j) ?: continue
            for (k in l.indices) { val f = l[k]; val dx = f[0] - x; val dz = f[1] - z; if (dx * dx + dz * dz < r * r) hacer(f[0], f[1]) }
        }
    }

    fun farolesDe(ix: Int, iz: Int): List<FloatArray>? = farolesPorZona[RejillaCalles.clave(ix, iz)]

    /** Árboles que vienen de un campus horneado: ahí solo se agrega el tronco sólido. */
    fun agregarArboles(l: List<FloatArray>) { for (a in l) bultos.deModelo("arbol", a[0], a[1], 0f) }

    /** Faroles que vienen de un campus horneado (ya en metros del mundo). */
    fun agregarFaroles(l: List<FloatArray>) { for (f in l) farol(f[0], f[1]) }

    private fun farol(x: Float, z: Float) { farolesPorZona.obtener(RejillaCalles.clave(indice(x), indice(z))) { ArrayList() }.add(floatArrayOf(x, z)) }

    /** Lotes a menos de [r] metros: para las colisiones del ViewModel. */
    fun lotesCerca(x: Float, z: Float, r: Float): List<Lote> {
        val s = ArrayList<Lote>()
        for (i in indice(x - r)..indice(x + r)) for (j in indice(z - r)..indice(z + r)) zonas[RejillaCalles.clave(i, j)]?.lotes?.forEach {
            val dx = it.cx - x; val dz = it.cz - z
            if (dx * dx + dz * dz <= r * r) s.add(it)
        }
        return s
    }

    fun todosLosLotes(): List<Lote> = zonas.valores().flatMap { it.lotes }

    /** Lotes que tocan la celda de [CELDA_LOTE] metros (i, j); para los choques de la cámara. */
    fun lotesEn(i: Int, j: Int): List<Lote>? = lotesPorCelda[RejillaCalles.clave(i, j)]

    fun excluido(x: Float, z: Float): Boolean {
        for (k in excluidos.indices) {
            val l = limitesExcluidos[k]
            if (x >= l[0] && x <= l[2] && z >= l[1] && z <= l[3] && dentroPoligono(excluidos[k], x, z)) return true
        }
        return false
    }

    /** Cruces (x, z, radio, calle) que llegan a menos de [r] metros de (x, z). */
    internal fun crucesCerca(x: Float, z: Float, r: Float): List<FloatArray> {
        val l = ArrayList<FloatArray>()
        for (i in indice(x - ZONA / 2f)..indice(x + ZONA / 2f)) for (j in indice(z - ZONA / 2f)..indice(z + ZONA / 2f)) {
            zona(i, j)?.cruces?.forEach { val d = r + it[2]; val dx = it[0] - x; val dz = it[1] - z; if (dx * dx + dz * dz < d * d) l.add(it) }
        }
        return l
    }

    /** ¿Hay un campus a unos pasos? En esas bardas se pegan los avisos de la escuela. */
    internal fun cercaDeCampus(x: Float, z: Float): Boolean =
        limitesExcluidos.any { x > it[0] - JUNTO && x < it[2] + JUNTO && z > it[1] - JUNTO && z < it[3] + JUNTO }

    // ── Huellas reales ──────────────────────────────────────────────────────
    private fun registrarHuella(h: Huella3d) {
        val l = limites(h.p)
        val cx = (l[0] + l[2]) / 2f; val cz = (l[1] + l[3]) / 2f
        if (excluido(cx, cz)) return
        zonaDe(cx, cz).huellas.add(h)
        // Sobresale de su zona más de lo que se nota: hay que pedir esa zona aunque su cuadro quede lejos.
        val ix = indice(cx); val iz = indice(cz)
        if (l[0] < ix * ZONA - 8f || l[1] < iz * ZONA - 8f || l[2] > (ix + 1) * ZONA + 8f || l[3] > (iz + 1) * ZONA + 8f) grandes.add(HuellaGrande(ix, iz, l))
        for (i in indice(l[0])..indice(l[2])) for (j in indice(l[1])..indice(l[3])) {
            val aqui = huellasPorCelda.obtener(RejillaCalles.clave(i, j)) { ArrayList() }
            if (h.clase in DE_PISO) for (o in aqui) if (o.clase == h.clase && o.raiz !== h.raiz && seEnciman(o.p, h.p)) o.unir(h)
            aqui.add(h)
        }
    }

    /** Una columna en cada esquina de la techumbre y otra cada [PASO_COLUMNA] metros. Si la orilla cae sobre la calle (paraderos de camellón), se mete hasta donde quepa. */
    private fun columnas(h: Huella3d) {
        val l = ArrayList<Float>()
        val n = h.p.size / 2
        for (i in 0 until n) {
            val j = (i + 1) % n
            val ax = h.p[i * 2]; val az = h.p[i * 2 + 1]; val dx = h.p[j * 2] - ax; val dz = h.p[j * 2 + 1] - az
            val largo = sqrt(dx * dx + dz * dz)
            if (largo < 1f) continue
            val ux = dx / largo; val uz = dz / largo
            // Hacia adentro depende del sentido en que venga dibujado el contorno.
            val s = if (dentroPoligono(h.p, ax + dx / 2f - uz * 0.3f, az + dz / 2f + ux * 0.3f)) 1f else -1f
            val cuantas = max(1, (largo / PASO_COLUMNA).roundToInt())
            for (k in 0 until cuantas) {
                val t = max(METIDAS[0], largo * k / cuantas)
                for (m in METIDAS) {
                    val x = ax + ux * t - uz * s * m; val z = az + uz * t + ux * s * m
                    if (!dentroPoligono(h.p, x, z) || excluido(x, z) || rejilla.borde(x, z) < LIBRE_COLUMNA) continue
                    if (bultos.cerca(x, z, 1.5f)) break
                    bultos.agregar(Bulto3d(x, z, 0.2f))
                    l.add(x); l.add(z)
                    break
                }
            }
        }
        h.columnas = l.toFloatArray()
    }

    private fun enHuella(x: Float, z: Float): Boolean {
        val l = huellasPorCelda[RejillaCalles.clave(indice(x), indice(z))] ?: return false
        for (k in l.indices) if (dentroPoligono(l[k].p, x, z)) return true
        return false
    }

    private fun seEnciman(a: FloatArray, b: FloatArray): Boolean {
        for (i in a.indices step 2) if (dentroPoligono(b, a[i], a[i + 1])) return true
        for (i in b.indices step 2) if (dentroPoligono(a, b[i], b[i + 1])) return true
        for (i in a.indices step 2) for (j in b.indices step 2) {
            val k = (i + 2) % a.size; val l = (j + 2) % b.size
            if (distanciaSegmentos(a[i], a[i + 1], a[k], a[k + 1], b[j], b[j + 1], b[l], b[l + 1]) == 0f) return true
        }
        return false
    }

    // ── Calles: tramos por zona ─────────────────────────────────────────────
    private fun tramosDe(ci: Int) {
        val c = calles[ci]
        for (i in 0 until c.nPuntos - 1) {
            val ax = c.p[i * 2]; val az = c.p[i * 2 + 1]; val bx = c.p[i * 2 + 2]; val bz = c.p[i * 2 + 3]
            val n = piezas(ax, az, bx, bz)
            for (k in 0 until n) {
                val f = (k + 0.5f) / n
                val x = ax + (bx - ax) * f; val z = az + (bz - az) * f
                if (excluido(x, z)) continue
                val t = zonaDe(x, z).tramos
                t.add(ci); t.add(i); t.add(k)
            }
        }
    }

    // ── Cruces ──────────────────────────────────────────────────────────────
    private fun cruces() {
        val nodos = HashMap<Long, ArrayList<IntArray>>()
        val todos = ArrayList<FloatArray>()
        calles.forEachIndexed { ci, c ->
            if (c.autos) for (i in 0 until c.nPuntos) {
                val k = RejillaCalles.clave(floor(c.p[i * 2] * 2f + 0.5f).toInt(), floor(c.p[i * 2 + 1] * 2f + 0.5f).toInt())
                nodos.getOrPut(k) { ArrayList(2) }.add(intArrayOf(ci, i))
            }
        }
        for ((clave, l) in nodos) {
            if (l.size < 2) continue
            val c0 = calles[l[0][0]]
            val x = c0.p[l[0][1] * 2]; val z = c0.p[l[0][1] * 2 + 1]
            if (excluido(x, z)) continue
            var r = 0f; var ancha = l[0][0]; var brazos = 0; var avenidas = 0; var calle = 0
            for ((ci, i) in l) {
                val c = calles[ci]
                r = max(r, c.mitad)
                if (masAncha(ci, ancha)) ancha = ci
                brazos += if (i == 0 || i == c.nPuntos - 1) 1 else 2
                if (c.tipo == TipoCalle.AVENIDA) avenidas++
                if (c.tipo != TipoCalle.SERVICIO) calle++
            }
            floatArrayOf(x, z, r, ancha.toFloat()).let { zonaDe(x, z).cruces.add(it); todos.add(it) }
            if (brazos < 3 || calle < 2) continue
            val az = Azar(clave)
            for ((ci, i) in l) { brazo(ci, i, 1, r, az, avenidas); brazo(ci, i, -1, r, az, avenidas) }
        }
        emparejar(todos)
    }

    private fun masAncha(a: Int, b: Int): Boolean = calles[a].mitad > calles[b].mitad || (calles[a].mitad == calles[b].mitad && calles[a].id < calles[b].id)

    /** Los cruces que se enciman van del material de la calle más ancha de todos ellos: a la misma altura, dos distintos parpadean. */
    private fun emparejar(l: ArrayList<FloatArray>) {
        l.sortWith(compareBy({ it[0] }, { it[1] }))
        val grande = 2.3f * (l.maxOfOrNull { it[2] } ?: return)
        var cambia = true
        while (cambia) {
            cambia = false
            for (i in l.indices) for (j in i + 1 until l.size) {
                val a = l[i]; val b = l[j]; val r = (a[2] + b[2]) * 1.15f
                if (b[0] - a[0] > grande) break
                if (a[3] == b[3] || distancia2(a, b) > r * r) continue
                val g = if (masAncha(a[3].toInt(), b[3].toInt())) a[3] else b[3]
                a[3] = g; b[3] = g; cambia = true
            }
        }
    }

    /** Paso de cebra y señal del brazo que sale del nodo [i] de la calle [ci] hacia [sentido]. */
    private fun brazo(ci: Int, i: Int, sentido: Int, r: Float, az: Azar, avenidas: Int) {
        val c = calles[ci]
        if (c.tipo == TipoCalle.SERVICIO) return
        if ((sentido > 0 && i == c.nPuntos - 1) || (sentido < 0 && i == 0)) return
        val s = c.largo[i] + sentido * (r + c.acera + 1.6f)
        if (s < 1f || s > c.total - 1f || abs(s - c.largo[i]) > c.total * 0.45f) return
        c.en(s, q)
        if (rejilla.borde(q[0], q[1], ci) < 0.4f) return
        val zona = zonaDe(q[0], q[1])
        val cebra = Pinta3d(Celda.cebra, q[0], q[1], q[2], q[3], 2.6f, c.mitad * 2f - 0.4f, giro = true)
        if (!despejar(cebra)) zona.pintas.add(cebra)
        // Loseta podotáctil a la orilla de cada banqueta.
        if (c.acera > 0f) for (lado in SENTIDOS) {
            val x = q[0] - q[3] * lado * (c.mitad + 0.62f); val z = q[1] + q[2] * lado * (c.mitad + 0.62f)
            if (rejilla.borde(x, z, ci) > 0.7f && !excluido(x, z)) zona.pintas.add(Pinta3d(Celda.piso_loseta_podotactil_amarilla, x, z, q[2], q[3], 1.2f, 1f, y = suelos.altoAcera(ci) + 0.01f))
        }
        // El poste va a la derecha de quien LLEGA al cruce, sobre la banqueta.
        val hx = -q[2] * sentido; val hz = -q[3] * sentido
        val px = q[0] - hz * (c.mitad + 0.5f); val pz = q[1] + hx * (c.mitad + 0.5f)
        if (rejilla.borde(px, pz, ci) < 0.3f || excluido(px, pz)) return
        val rumbo = rumboDe(-hx, -hz)
        when {
            avenidas >= 1 -> poner("semaforo", px, pz, rumbo, detalle = false)
            // En un mismo cruce todas dicen lo mismo: o alto o ceda el paso.
            az.prob(0.45f) -> poner("senal_alto", px, pz, rumbo, dibujo = Rotulos3d.deCruce(c.p[i * 2], c.p[i * 2 + 1]))
            az.prob(0.4f) -> poner("placa_calle", px, pz, rumbo)
        }
    }

    /** Donde dos calles llegan casi juntas al cruce sus pasos de cebra caen uno sobre otro: ahí no va ninguno. Cierto si quitó el que ya estaba. */
    private fun despejar(cebra: Pinta3d): Boolean {
        for (a in SENTIDOS) for (b in SENTIDOS) {
            val l = zona(indice(cebra.x + a * CEBRA), indice(cebra.z + b * CEBRA))?.pintas ?: continue
            val otra = l.firstOrNull { it.celda == Celda.cebra && seEnciman(it.esquinas, cebra.esquinas) } ?: continue
            l.removeAll { it === otra || (it.celda == Celda.piso_loseta_podotactil_amarilla && abs(it.x - otra.x) + abs(it.z - otra.z) < otra.ancho) }
            return true
        }
        return false
    }

    // ── Lotes ───────────────────────────────────────────────────────────────
    private fun lotesDe(ci: Int) {
        val c = calles[ci]
        if (c.tipo == TipoCalle.SERVICIO || c.total < 10f) return
        for (lado in intArrayOf(1, -1)) {
            val barrio = Azar(c.id * 31 + lado).n(10)
            var anterior: Lote? = null
            // Por tramos con su propio azar: si al volver a planear cambia una punta de la calle (una vecina que antes no
            // entraba en el plano), el resto conserva las mismas casas.
            for (t in 0..(c.total / TRAMO_LOTES).toInt()) {
                val az = Azar(c.id * 31 + lado + 7919L * (t + 1))
                var s = max(0.5f, t * TRAMO_LOTES)
                val fin = min(c.total, (t + 1) * TRAMO_LOTES)
                while (s < fin - 4f) {
                    var ancho = if (barrio == 0) 16f else if (c.tipo == TipoCalle.AVENIDA) az.de(ANCHOS_AVENIDA) else az.de(ANCHOS_CALLE)
                    // El último lote llega justo a donde empieza el tramo siguiente.
                    if (fin < c.total && fin - s - ancho < 4f && fin - s <= ANCHO_MAXIMO) ancho = fin - s
                    val lote = colocar(c, lado, s, ancho, az, barrio) ?: if (ancho > 4.5f) colocar(c, lado, s, 4f, az, barrio) else null
                    if (lote == null) { s += 2f; continue }
                    guardar(lote)
                    anterior?.juntoA(lote); anterior = lote
                    s += lote.ancho + if (az.prob(0.05f)) 1.2f else 0f
                }
            }
        }
    }

    private fun colocar(c: Calle3d, lado: Int, s: Float, ancho: Float, az: Azar, barrio: Int): Lote? {
        if (s + ancho > c.total + 2f) return null
        c.en(s + ancho / 2f, q)
        val tx = q[2]; val tz = q[3]
        // m = hacia fuera de la calle; la normal del frente mira a la calle, o sea -m.
        val mx = -tz * lado; val mz = tx * lado
        val d = c.mitad + max(c.acera, 0.4f)
        val cx = q[0] + mx * d; val cz = q[1] + mz * d
        val ux = -mz; val uz = mx
        val semilla = az.largo()
        val cabe = fondoLibre(cx, cz, ux, uz, ancho)
        for (fondo in FONDOS) if (fondo <= cabe && !encimaDeOtro(cx, cz, ux, uz, ancho, fondo)) {
            val r = Azar(semilla)
            val uso = uso(c.tipo, barrio, ancho, r)
            val pisos = when (uso) {
                UsoLote.EDIFICIO -> if (barrio == 0) 5 else 3 + r.n(4)
                UsoLote.NEGOCIO -> 1 + r.n(3)
                else -> 1 + r.n(if (ancho < 5f) 2 else 3)
            }
            return Lote(cx, cz, ux, uz, ancho, if (uso == UsoLote.BARDA) min(fondo, 6f) else fondo, uso, pisos, semilla)
        }
        return null
    }

    private fun uso(t: TipoCalle, barrio: Int, ancho: Float, r: Azar): UsoLote {
        val v = r.f()
        return when {
            barrio == 0 -> UsoLote.EDIFICIO
            barrio == 1 && v < 0.16f -> if (ancho >= 8f) UsoLote.BODEGA else UsoLote.BARDA
            t == TipoCalle.AVENIDA -> if (v < 0.58f) UsoLote.NEGOCIO else if (v < 0.80f && ancho >= 8f) UsoLote.EDIFICIO else if (v < 0.95f) UsoLote.CASA else UsoLote.BARDA
            else -> if (v < 0.66f) UsoLote.CASA else if (v < 0.87f) UsoLote.NEGOCIO else if (v < 0.91f && ancho >= 8f) UsoLote.EDIFICIO else if (v < 0.94f) UsoLote.CASA else UsoLote.BARDA
        }
    }

    /** Metros que se puede construir hacia atrás del frente sin tocar calles, campus ni edificios reales (0 = ni el frente cabe). */
    private fun fondoLibre(cx: Float, cz: Float, ux: Float, uz: Float, ancho: Float): Float {
        val nx = -uz; val nz = ux; val m = (ancho / 2f - 0.15f) / 2f
        var libre = 0f
        for (fila in FILAS) {
            val calle = if (fila < 1f) 0.3f else 1.6f
            for (a in -2..2) {
                val x = cx + ux * m * a - nx * fila; val z = cz + uz * m * a - nz * fila
                if (rejilla.cerca(x, z, calle) || excluido(x, z) || enHuella(x, z)) return libre
            }
            libre = fila + 0.1f
        }
        return libre
    }

    private fun enLote(x: Float, z: Float): Boolean = loteEn(x, z) != null

    private fun encimaDeOtro(cx: Float, cz: Float, ux: Float, uz: Float, ancho: Float, fondo: Float): Boolean {
        val m = ancho / 2f - 0.15f
        caja[0] = cx; caja[1] = cz; caja[2] = ux; caja[3] = uz; caja[4] = m; caja[5] = fondo - 0.15f
        val nx = -uz; val nz = ux
        // Centro y medio tamaño de la caja alineada que lo envuelve: solo se miran las celdas que de verdad toca.
        val mx = cx - nx * fondo / 2f; val mz = cz - nz * fondo / 2f
        val hx = m * abs(ux) + fondo / 2f * abs(nx); val hz = m * abs(uz) + fondo / 2f * abs(nz)
        for (i in celdaLote(mx - hx)..celdaLote(mx + hx)) for (j in celdaLote(mz - hz)..celdaLote(mz + hz)) {
            val l = lotesPorCelda[RejillaCalles.clave(i, j)] ?: continue
            for (k in l.indices) if (encima(caja, l[k])) return true
        }
        return false
    }

    /** ¿Se enciman los dos rectángulos? (ejes separadores; [e] = cx, cz, ux, uz, medio ancho, fondo). */
    private fun encima(e: FloatArray, l: Lote): Boolean {
        val anx = -e[3]; val anz = e[2]
        val acx = e[0] - anx * (e[5] / 2f + 0.1f); val acz = e[1] - anz * (e[5] / 2f + 0.1f)
        val bcx = l.cx - l.nx * l.fondo / 2f; val bcz = l.cz - l.nz * l.fondo / 2f
        val dx = bcx - acx; val dz = bcz - acz
        val ha = e[4]; val hb = e[5] / 2f; val hc = l.ancho / 2f; val hd = l.fondo / 2f
        val lejos = ha + hb + hc + hd
        if (dx * dx + dz * dz > lejos * lejos) return false
        for (k in 0..3) {
            val ex = when (k) { 0 -> e[2]; 1 -> anx; 2 -> l.ux; else -> l.nx }
            val ez = when (k) { 0 -> e[3]; 1 -> anz; 2 -> l.uz; else -> l.nz }
            val ra = ha * abs(e[2] * ex + e[3] * ez) + hb * abs(anx * ex + anz * ez)
            val rb = hc * abs(l.ux * ex + l.uz * ez) + hd * abs(l.nx * ex + l.nz * ez)
            if (abs(dx * ex + dz * ez) > ra + rb - 0.05f) return false
        }
        return true
    }

    private fun guardar(l: Lote) {
        nLotes++
        if (l.uso != UsoLote.BARDA && l.uso != UsoLote.BODEGA) l.tono = ArteCiudad.tono(l.semilla).let { if (it == ArteCiudad.Tono.ACENTO && juntoAOtroAcento(l)) ArteCiudad.Tono.MEDIO else it }
        zonaDe(l.cx - l.nx * l.fondo / 2f, l.cz - l.nz * l.fondo / 2f).lotes.add(l)
        val e = l.esquinas
        val x0 = minOf(e[0], e[2], e[4], e[6]); val x1 = maxOf(e[0], e[2], e[4], e[6])
        val z0 = minOf(e[1], e[3], e[5], e[7]); val z1 = maxOf(e[1], e[3], e[5], e[7])
        for (i in celdaLote(x0)..celdaLote(x1)) for (j in celdaLote(z0)..celdaLote(z1)) {
            lotesPorCelda.obtener(RejillaCalles.clave(i, j)) { ArrayList(6) }.add(l)
        }
    }

    private fun juntoAOtroAcento(l: Lote): Boolean {
        val x = l.cx - l.nx * l.fondo / 2f; val z = l.cz - l.nz * l.fondo / 2f
        for (i in celdaLote(x - CELDA_LOTE)..celdaLote(x + CELDA_LOTE)) for (j in celdaLote(z - CELDA_LOTE)..celdaLote(z + CELDA_LOTE)) lotesEn(i, j)?.forEach { o ->
            if (o.tono != ArteCiudad.Tono.ACENTO) return@forEach
            val dx = o.cx - o.nx * o.fondo / 2f - x; val dz = o.cz - o.nz * o.fondo / 2f - z
            if (dx * dx + dz * dz < CELDA_LOTE * CELDA_LOTE) return true
        }
        return false
    }

    /**
     * Para qué se usa el terreno que asoma en (x, z): patio de concreto pegado a lo construido y alrededor de las casas, pasto en los
     * parques y en los jardines de los edificios, tierra donde no hay nada o solo hay naves y bardas.
     */
    internal fun terreno(x: Float, z: Float): ArteCiudad.Terreno {
        var casa = JARDIN; var edificio = JARDIN
        for (i in indice(x - JARDIN)..indice(x + JARDIN)) for (j in indice(z - JARDIN)..indice(z + JARDIN)) huellasPorCelda[RejillaCalles.clave(i, j)]?.forEach { h ->
            if (h.clase == ClaseHuella.AGUA || h.clase == ClaseHuella.CANCHA) return@forEach
            var d = if (dentroPoligono(h.p, x, z)) 0f else JARDIN
            for (k in h.p.indices step 2) { val n = (k + 2) % h.p.size; d = min(d, sqrt(distancia2Segmento(x, z, h.p[k], h.p[k + 1], h.p[n], h.p[n + 1]))) }
            if (h.clase == ClaseHuella.PARQUE) { if (d < ORILLA) return ArteCiudad.Terreno.PASTO } else if (h.clase == ClaseHuella.EDIFICIO) edificio = min(edificio, d) else casa = min(casa, d)
        }
        for (i in celdaLote(x - JARDIN)..celdaLote(x + JARDIN)) for (j in celdaLote(z - JARDIN)..celdaLote(z + JARDIN)) lotesEn(i, j)?.forEach { l ->
            if (l.uso == UsoLote.BARDA || l.uso == UsoLote.BODEGA) return@forEach
            val dx = x - l.cx; val dz = z - l.cz
            val a = max(0f, abs(dx * l.ux + dz * l.uz) - l.ancho / 2f); val t = -(dx * l.nx + dz * l.nz); val b = max(0f, max(-t, t - l.fondo)); val d = sqrt(a * a + b * b)
            if (l.uso == UsoLote.EDIFICIO) edificio = min(edificio, d) else casa = min(casa, d)
        }
        return when {
            casa < PATIO || edificio < PATIO -> ArteCiudad.Terreno.PATIO
            // Camellones y jardineras de la calle.
            rejilla.cerca(x, z, ORILLA) -> if (min(casa, edificio) < ORILLA + 1f) ArteCiudad.Terreno.PATIO else ArteCiudad.Terreno.PASTO
            else -> if (edificio < min(casa, JARDIN)) ArteCiudad.Terreno.PASTO else ArteCiudad.Terreno.TIERRA
        }
    }

    /** ¿Asoma el terreno en (x, z)? Ahí puede crecer hierba. */
    internal fun pelon(x: Float, z: Float): Boolean = !rejilla.cerca(x, z, 3.2f) && !enLote(x, z) && !enHuella(x, z) && !excluido(x, z)

    /** ¿Se ve el terreno en (x, z)? A diferencia de [pelon], que se aparta de la calle para no sembrarle hierba en la orilla, aquí cuenta hasta el último palmo. */
    internal fun asoma(x: Float, z: Float): Boolean = !rejilla.cubre(x, z) && !enLote(x, z) && !enHuella(x, z) && !excluido(x, z)

    /**
     * Cierra con una barda los huecos del paño que dejan ver las traseras de la manzana. Los huecos largos conservan pasos abiertos, y
     * frente a un campus no se cierra nada: ahí hay puertas.
     */
    private fun cerrar(ci: Int) {
        val c = calles[ci]
        if (c.tipo == TipoCalle.SERVICIO || c.total < 10f) return
        for (lado in SENTIDOS) {
            var desde = -1f; var s = 0.5f
            while (s <= c.total) {
                val hueco = s < c.total - 0.5f && abierto(c, ci, s, lado)
                if (hueco && desde < 0f) desde = s
                if (desde >= 0f && (!hueco || s - desde >= BARDA_LARGA)) {
                    val fin = if (hueco) s else s - 0.5f
                    if (fin - desde >= 0.5f) bardaDeCierre(c, desde - 0.3f, fin + 0.3f, lado)
                    desde = -1f
                    if (hueco) s += PASO_ABIERTO
                }
                s += 0.5f
            }
        }
    }

    /** ¿Se ve la manzana por el paño de la banqueta a [s] metros del inicio de la calle? */
    private fun abierto(c: Calle3d, ci: Int, s: Float, lado: Int): Boolean {
        c.en(s, q)
        val mx = -q[3] * lado; val mz = q[2] * lado; val d = c.mitad + max(c.acera, 0.4f)
        val x = q[0] + mx * (d + 0.3f); val z = q[1] + mz * (d + 0.3f)
        if (rejilla.borde(x, z, ci) < LIBRE_CIERRE || rejilla.cerca(x, z, min(d - c.mitad, 2f)) || enHuella(x, z) || enLote(x, z)) return false
        // Ni frente a un campus ni donde atrás hay otra calle (un camellón), una cancha o un parque: eso sí vale la pena verlo.
        for (k in 0..5) { val px = x + mx * k * 3f; val pz = z + mz * k * 3f; if (excluido(px, pz) || rejilla.borde(px, pz, ci) < 0.5f || abiertoAlPublico(px, pz)) return false }
        return puertas.none { (it[0] - x) * (it[0] - x) + (it[1] - z) * (it[1] - z) < LEJOS_DE_PUERTA * LEJOS_DE_PUERTA }
    }

    private fun abiertoAlPublico(x: Float, z: Float): Boolean = huellasPorCelda[RejillaCalles.clave(indice(x), indice(z))]?.any { it.clase in DE_PISO && dentroPoligono(it.p, x, z) } == true

    private fun bardaDeCierre(c: Calle3d, desde: Float, hasta: Float, lado: Int) {
        c.en(desde, q)
        val d = c.mitad + max(c.acera, 0.4f) + 0.06f
        val ax = q[0] - q[3] * lado * d; val az = q[1] + q[2] * lado * d
        c.en(hasta, q)
        val bx = q[0] - q[3] * lado * d; val bz = q[1] + q[2] * lado * d
        val ancho = sqrt((bx - ax) * (bx - ax) + (bz - az) * (bz - az))
        if (ancho < 0.8f) return
        // De izquierda a derecha visto desde la calle: del lado derecho del recorrido, al revés de como avanza.
        val ux = (ax - bx) / ancho * lado; val uz = (az - bz) / ancho * lado
        val cx = (ax + bx) / 2f; val cz = (az + bz) / 2f
        // Donde la calle dobla la cuerda puede meterse a la banqueta o a una casa: ahí se deja como estaba.
        for (k in -4..4) { val x = cx + ux * ancho * k / 8f; val z = cz + uz * ancho * k / 8f; if (rejilla.cerca(x, z, max(c.acera, 0.4f) - 0.25f) || excluido(x, z)) return }
        guardar(Lote(cx, cz, ux, uz, ancho, 0.3f, UsoLote.BARDA, 1, Azar(c.id * 211 + (desde * 2f).toLong() * 7919L + lado).largo()))
    }

    // ── Lo que llama la atención ────────────────────────────────────────────
    private class Vistoso(val celda: Celda, val x: Float, val z: Float)

    /** Reparte murales, grafiti y balcones: uno por lote y nunca dos iguales a menos de [ENTRE_IGUALES] metros. */
    private fun ilustrar() {
        val hechos = MapaCeldas<ArrayList<Vistoso>>(1024)
        // Primero los que pidió el dueño, en la casa que hoy está donde los extrañó.
        for ((x, z, c) in PEDIDOS) lotesCerca(x, z, 5f).filter { it.uso == UsoLote.CASA && !it.interior && Lote.modulos(it.ancho) > 1 }.minByOrNull { (it.cx - x) * (it.cx - x) + (it.cz - z) * (it.cz - z) }?.let {
            it.modulo = 0; it.ilustrado = c; apuntar(c, it.cx, it.cz, hechos)
        }
        for (z in zonas.valores()) for (l in z.lotes) if (l.uso != UsoLote.BODEGA && !l.interior && l.ilustrado == null) mural(l, hechos)
        vestir()
        for (z in zonas.valores()) for (l in z.lotes) {
            if (l.uso == UsoLote.EDIFICIO && !l.interior && solo(Celda.entrada_deptos, l.cx, l.cz, hechos, ENTRE_RELLANOS)) { l.rotulado = true; apuntar(Celda.entrada_deptos, l.cx, l.cz, hechos) }
            if (l.uso == UsoLote.BARDA || l.uso == UsoLote.BODEGA || l.pisos < 2) continue
            val b = l.fachada.balcon ?: continue
            if (solo(b, l.cx, l.cz, hechos)) { l.balcon = true; apuntar(b, l.cx, l.cz, hechos) }
        }
    }

    /** Las casas que más se miran (la de la esquina, la del mural y las de junto) llevan fachada con cantera, arco o macetas, distinta de sus vecinas. */
    private fun vestir() {
        for ((x, z, f) in VESTIDOS) casaEn(x, z)?.vestido = f
        for (z in zonas.valores()) for (l in z.lotes) {
            if (!esCasa(l) || l.vestido != null) continue
            val cerca = lotesCerca(l.cx, l.cz, CERCA_DE_MURAL).filter { it !== l && !it.interior && it.uso != UsoLote.BODEGA }
            val seMira = l.ilustrado != null || cerca.any { it.ilustrado != null && it.cara == 0 && it.nx * l.nx + it.nz * l.nz > 0.9f } || daALaCalle(l, 1) || daALaCalle(l, 3)
            if (!seMira || ArteCiudad.esRica(l.fachada)) continue
            l.vestido = ArteCiudad.rica(l.semilla, l.tono, cerca.filter { esCasa(it) }.map { it.fachada })
        }
    }

    private fun esCasa(l: Lote): Boolean = !l.interior && (l.uso == UsoLote.CASA || l.uso == UsoLote.NEGOCIO)
    private fun casaEn(x: Float, z: Float): Lote? = lotesCerca(x, z, 5f).filter(::esCasa).minByOrNull { (it.cx - x) * (it.cx - x) + (it.cz - z) * (it.cz - z) }

    private fun mural(l: Lote, hechos: MapaCeldas<ArrayList<Vistoso>>) {
        val frente = Lote.modulos(l.ancho); val lado = Lote.modulos(l.fondo)
        val opciones: List<Celda>
        when {
            l.uso == UsoLote.BARDA -> {
                if (l.ancho < 3f || ArteCiudad.cual(l.semilla, 220, 100) >= if (frente > 1) 85 else 50) return
                l.cara = 0; l.modulo = ArteCiudad.cual(l.semilla, 221, frente); opciones = ArteCiudad.EN_BARDA
            }
            // En la esquina, el costado que da a la otra calle; si no hay, la cortina de un edificio.
            l.fondo > 7f && ArteCiudad.cual(l.semilla, 220, 100) < 85 && (daALaCalle(l, 1) || daALaCalle(l, 3)) -> {
                l.cara = if (daALaCalle(l, 1)) 1 else 3; l.modulo = if (l.cara == 1) 0 else lado - 1; opciones = ArteCiudad.EN_COSTADO
            }
            // Una casa con dos módulos o más presta uno de su frente.
            l.uso == UsoLote.CASA && frente > 1 && ArteCiudad.cual(l.semilla, 222, 100) < 14 -> { l.cara = 0; l.modulo = ArteCiudad.cual(l.semilla, 221, frente); opciones = ArteCiudad.EN_CASA }
            l.uso == UsoLote.EDIFICIO && frente > 2 && ArteCiudad.cual(l.semilla, 222, 100) < 40 -> { l.cara = 0; l.modulo = if (ArteCiudad.cual(l.semilla, 221, 2) == 0) 0 else frente - 1; opciones = ArteCiudad.EN_CORTINA }
            else -> return
        }
        val e = l.esquinas; val i = l.cara * 2; val j = (i + 2) % 8
        val f = (l.modulo + 0.5f) / if (l.cara == 0) frente else lado
        val x = e[i] + (e[j] - e[i]) * f; val z = e[i + 1] + (e[j + 1] - e[i + 1]) * f
        val primero = ArteCiudad.cual(l.semilla, 223, opciones.size)
        for (k in opciones.indices) {
            val c = opciones[(primero + k) % opciones.size]
            val n = if (l.cara == 0) frente else lado; val doble = ArteCiudad.mitad(c) != null
            if (doble && n < 2) continue
            if (!solo(c, x, z, hechos)) continue
            l.ilustrado = c; apuntar(c, x, z, hechos)
            l.muralAlto = !doble && l.cara != 0 && l.pisos > 2 && n > 1
            if (doble || l.muralAlto) { l.largoMural = 2; l.modulo = min(l.modulo, n - 2) }
            return
        }
    }

    /** ¿El costado [cara] queda a la vista de otra calle? */
    private fun daALaCalle(l: Lote, cara: Int): Boolean {
        if ((if (cara == 1) l.tapaDer else l.tapaIzq) > 0f) return false
        val s = if (cara == 1) 1f else -1f; val a = (l.ancho / 2f + 1.5f) * s
        val x = l.cx + l.ux * a - l.nx * l.fondo / 2f; val z = l.cz + l.uz * a - l.nz * l.fondo / 2f
        return rejilla.cerca(x, z, 3.5f) && !enLote(x, z)
    }

    private fun solo(c: Celda, x: Float, z: Float, hechos: MapaCeldas<ArrayList<Vistoso>>, r: Float = ENTRE_IGUALES): Boolean {
        for (i in indice(x - r)..indice(x + r)) for (j in indice(z - r)..indice(z + r)) {
            if (hechos[RejillaCalles.clave(i, j)]?.any { it.celda == c && (it.x - x) * (it.x - x) + (it.z - z) * (it.z - z) < r * r } == true) return false
        }
        return true
    }

    private fun apuntar(c: Celda, x: Float, z: Float, hechos: MapaCeldas<ArrayList<Vistoso>>) { hechos.obtener(RejillaCalles.clave(indice(x), indice(z))) { ArrayList() }.add(Vistoso(c, x, z)) }

    // ── Corazón de las manzanas ─────────────────────────────────────────────
    /** Naves, vecindades y árboles donde no llega ninguna calle: sin esto el centro de las manzanas sería un llano vacío. */
    private fun corazones() {
        val zonasConLotes = zonas.valores().filter { it.lotes.isNotEmpty() }
        val hechas = MapaCeldas<Lote>(1024)
        for (o in zonasConLotes) for (i in -1..1) for (j in -1..1) {
            val k = RejillaCalles.clave(o.ix + i, o.iz + j)
            if (hechas[k] != null) continue
            // Se alinean con las casas de junto: así se respeta la traza de la colonia.
            val guia = zonas[k]?.lotes?.firstOrNull() ?: o.lotes[0]
            hechas[k] = guia
            for (c in 0 until 16) corazon((o.ix + i) * ZONA + (c % 4 + 0.5f) * ZONA / 4f, (o.iz + j) * ZONA + (c / 4 + 0.5f) * ZONA / 4f, guia, Azar(k * 31 + c))
        }
    }

    private fun corazon(x: Float, z: Float, guia: Lote, az: Azar) {
        if (rejilla.cerca(x, z, 5.5f) || excluido(x, z) || enHuella(x, z)) return
        if (az.prob(0.84f)) for (t in TAMANOS_CORAZON.indices step 2) {
            val ancho = TAMANOS_CORAZON[t]; val fondo = TAMANOS_CORAZON[t + 1]
            val cx = x + guia.nx * fondo / 2f; val cz = z + guia.nz * fondo / 2f
            if (!cabe(x, z, guia, ancho, fondo) || encimaDeOtro(cx, cz, guia.ux, guia.uz, ancho, fondo)) continue
            val v = az.f(); val grande = ancho > 12f
            val naves = if (grande) 0.2f else 0.04f
            val uso = if (v < naves) UsoLote.BODEGA else if (grande && v < 0.45f) UsoLote.EDIFICIO else UsoLote.CASA
            guardar(Lote(cx, cz, guia.ux, guia.uz, ancho, fondo, uso, if (uso == UsoLote.EDIFICIO) 4 + az.n(2) else 1 + az.n(2), az.largo(), interior = true))
            return
        }
        siembra.add(Pair(floatArrayOf(x, z), az))
    }

    private fun sembrar(x: Float, z: Float, az: Azar) {
        for (i in 0..az.n(3)) {
            val px = x + az.entre(-6f, 6f); val pz = z + az.entre(-6f, 6f)
            if (rejilla.cerca(px, pz, 2f) || excluido(px, pz) || enHuella(px, pz) || encimaDeOtro(px, pz + 1f, 1f, 0f, 2f, 2f)) continue
            poner(if (juntoACampus(px, pz)) ArteCiudad.arbolAngosto(az.f()) else ArteCiudad.arbolDePatio(az.f()), px, pz, az.entre(0f, 6.28f), az.entre(0.8f, 1.2f), detalle = false, y = 0f)
        }
    }

    /** ¿La caja centrada en (x, z) queda libre de calles, campus y edificios reales? */
    private fun cabe(x: Float, z: Float, g: Lote, ancho: Float, fondo: Float): Boolean {
        for (a in -2..2) for (b in -2..2) {
            val px = x + g.ux * ancho * a / 4f + g.nx * fondo * b / 4f; val pz = z + g.uz * ancho * a / 4f + g.nz * fondo * b / 4f
            if (rejilla.cerca(px, pz, 2.4f) || excluido(px, pz) || enHuella(px, pz)) return false
        }
        return true
    }

    // ── Mobiliario urbano ───────────────────────────────────────────────────
    private fun amueblada(c: Calle3d) = c.tipo != TipoCalle.SERVICIO && c.tipo != TipoCalle.PEATONAL && c.total >= 12f

    /**
     * Coloca un objeto con su bulto y, si es un puesto, con quien lo atiende. ([px], [pz]) = hacia dónde lo rodea la gente;
     * [amplio] = sobra lugar enfrente para los clientes.
     */
    private fun poner(
        modelo: String, x: Float, z: Float, rumbo: Float, k: Float = 1f, detalle: Boolean = true, y: Float = ALTO_ACERA,
        px: Float = 0f, pz: Float = 0f, amplio: Boolean = true, dibujo: String? = null,
    ) {
        // Junto a un campus la lámina asomaría sobre su barda: ahí se queda la señal de siempre.
        val lamina = dibujo?.takeIf { SENTIDOS.none { a -> excluido(x + a * LAMINA, z) || excluido(x, z + a * LAMINA) } }
        val o3 = Objeto3d(modelo, x, y, z, rumbo, k, detalle, dibujo = lamina)
        zonaDe(x, z).objetos.add(o3)
        val b = bultos.deModelo(modelo, x, z, rumbo, k, px, pz)
        val suelto = modelo in Bultos3d.DERRIBABLES
        if (suelto) o3.bultos = b
        val oficios = Bultos3d.OFICIOS[modelo] ?: return
        val az = Azar((x * 8f).toLong() * 73_856_093L xor ((z * 8f).toLong() * 19_349_663L))
        val c = -cos(rumbo); val s = sin(rumbo)
        for (o in oficios) {
            if (!az.prob(o.seguido) || (!amplio && o.lz > Bultos3d.HOLGURA)) continue
            val vx = x + o.lx * c + o.lz * s; val vz = z - o.lx * s + o.lz * c
            val v = Vecino3d(az.de(o.quienes), vx, y + o.dy, vz, normalizarAngulo(rumbo + o.giro * GRADO), o.pose)
            zonaDe(vx, vz).vecinos.add(v)
            if (suelto) (o3.gente ?: ArrayList<Vecino3d>(2).also { o3.gente = it }).add(v)
        }
    }

    /**
     * Tumba lo que se pueda tumbar bajo un coche centrado en (x, z), de medio ancho [ma] y medio largo [ml], y se lo pasa a
     * [caido]. Quien llama vuelve a armar la malla de esas zonas.
     */
    fun derribar(x: Float, z: Float, rumbo: Float, ma: Float, ml: Float, caido: (Objeto3d) -> Unit) {
        val s = sin(rumbo); val c = -cos(rumbo); val r = ml + 1f
        for (i in indice(x - r)..indice(x + r)) for (j in indice(z - r)..indice(z + r)) {
            val l = zona(i, j)?.objetos ?: continue
            for (k in l.indices) {
                val o = l[k]
                val dx = o.x - x; val dz = o.z - z
                if (o.tirado || dx * dx + dz * dz > r * r || o.modelo !in Bultos3d.DERRIBABLES) continue
                val radio = o.bultos?.maxOfOrNull { it.r } ?: 0.3f
                if (abs(dx * s + dz * c) > ml + radio || abs(dx * c - dz * s) > ma + radio) continue
                o.tumbar(true)
                caido(o)
            }
        }
    }

    private fun mobiliarioDe(ci: Int) {
        val c = calles[ci]
        val az = Azar(c.id * 131 + 7)
        val fiesta = az.prob(0.16f)
        if (c.tipo == TipoCalle.CALLE && c.total > 70f && az.prob(0.14f)) tianguis(c, ci, az)
        var s = az.entre(4f, 9f)
        while (s < c.total - 4f) {
            val lado = if (az.prob(0.5f)) 1 else -1
            val t = az.f()
            when {
                t < 0.36f -> arbolEnAcera(c, ci, s, lado, az)
                t < 0.42f -> enAcera(c, ci, s, lado, 1.0f, "puesto_tacos", 1f, true)
                t < 0.46f -> enAcera(c, ci, s, lado, 1.0f, "puesto_elotes", 1f, true)
                t < 0.49f -> enAcera(c, ci, s, lado, 1.0f, "puesto_tamales", 1f, true)
                t < 0.52f -> enAcera(c, ci, s, lado, 1.1f, "puesto_periodicos", 1f, true)
                t < 0.53f && c.tipo == TipoCalle.AVENIDA -> enAcera(c, ci, s, lado, 0.5f, "senal_flecha", 1f, true)
                t < 0.57f -> enAcera(c, ci, s, lado, 0.6f, "telefono", 1f, true)
                t < 0.62f -> enAcera(c, ci, s, lado, 0.6f, "bote_basura", 1f, true)
                t < 0.67f -> enAcera(c, ci, s, lado, 0.5f, "tambo", 1f, true)
                t < 0.71f -> enAcera(c, ci, s, lado, 0.5f, "senal_no_estacionar", 1f, true)
                t < 0.74f -> enAcera(c, ci, s, lado, 0.6f, "bulto_basura", 1f, true)
                t < 0.77f && c.tipo == TipoCalle.AVENIDA -> enAcera(c, ci, s, lado, 1.2f, "parabus", 1f, false)
                t < 0.79f -> enAcera(c, ci, s, lado, 0.8f, "jardinera", 1f, true)
                t < 0.80f -> enAcera(c, ci, s, lado, 1.2f, az.de(PERSONAJES_CALLE), 1f, true)
                t < 0.84f -> pinta(c, ci, s, if (t < 0.825f) Celda.coladera else Celda.obj_registro_electrico, 0.9f, 0.9f, az.entre(-0.5f, 0.5f) * c.mitad)
                t < 0.87f && c.tipo == TipoCalle.CALLE -> tope(c, ci, s)
                fiesta && t < 0.95f -> papelPicado(c, ci, s)
                t > 0.95f -> orillado(c, ci, s, lado, az)
            }
            s += az.entre(4.5f, 9.5f)
        }
    }

    /** En los tramos pelones de banqueta pone lo que iría ahí: árbol, maceta, bote o banca, según de qué sea el lote y en su orilla, lejos de la puerta. */
    private fun rellenar(ci: Int) {
        val c = calles[ci]
        for (lado in SENTIDOS) {
            val az = Azar(c.id * 173 + lado)
            var s = 2f; var vacio = az.entre(0f, 6f)
            while (s < c.total - 2f) {
                c.en(s, q)
                val mx = -q[3] * lado; val mz = q[2] * lado; val x = q[0] + mx * (c.mitad + 0.8f); val z = q[1] + mz * (c.mitad + 0.8f)
                vacio = if (bultos.cerca(x, z, 1.8f)) 0f else vacio + 2f
                if (vacio > TRAMO_PELON) {
                    val l = loteEn(x + mx * (c.acera + 0.6f), z + mz * (c.acera + 0.6f))
                    // De la mitad del lote a su orilla más cercana: por ahí no hay puertas.
                    val a = if (l == null) 0f else (x - l.cx) * l.ux + (z - l.cz) * l.uz
                    val t = if (l == null) s else s + (if (a > 0f) l.ancho / 2f - a else -l.ancho / 2f - a) * (l.ux * q[2] + l.uz * q[3]).let { if (it < 0f) -1f else 1f }
                    vacio = if (adornar(c, ci, t, lado, l?.uso, az)) 2f else TRAMO_PELON - 4f
                }
                s += 2f
            }
        }
    }

    private fun adornar(c: Calle3d, ci: Int, s: Float, lado: Int, uso: UsoLote?, az: Azar): Boolean {
        val v = az.f()
        val arbol = when (uso) { UsoLote.CASA -> 0.3f; UsoLote.NEGOCIO -> 0.15f; UsoLote.EDIFICIO -> 0.35f; else -> 0.45f }
        if (v < arbol) return arbolEnAcera(c, ci, s, lado, az)
        val que = when (uso) {
            UsoLote.NEGOCIO -> if (v < 0.5f) "bote_basura" else if (v < 0.8f) "jardinera" else "senal_no_estacionar"
            UsoLote.EDIFICIO -> if (v < 0.8f && c.acera > 2.5f) "banca" else "jardinera"
            UsoLote.CASA -> if (v < 0.85f) "jardinera" else "bote_basura"
            else -> if (v < 0.65f) "bulto_basura" else if (v < 0.85f) "tambo" else "telefono"
        }
        return enAcera(c, ci, s, lado, 0.6f, que, 1f, true)
    }

    private fun loteEn(x: Float, z: Float): Lote? = lotesEn(celdaLote(x), celdaLote(z))?.firstOrNull { dentroPoligono(it.esquinas, x, z) }

    private fun postes(c: Calle3d, ci: Int) {
        val az = Azar(c.id * 77 + 5)
        var s = az.entre(5f, 14f); var lado = 1; var antes: FloatArray? = null; var k = 0
        val ladoCables = if (az.prob(0.5f)) 1 else -1
        while (s < c.total - 3f) {
            c.en(s, q)
            val tx = q[2]; val tz = q[3]
            val ox = q[0] - tz * lado * (c.mitad + 0.45f); val oz = q[1] + tx * lado * (c.mitad + 0.45f)
            if (rejilla.borde(ox, oz, ci) > 0.5f && !excluido(ox, oz) && !estorbado(ox, oz)) {
                // El brazo del farol mira hacia el arroyo.
                poner("poste_luz", ox, oz, rumboDe(tz * lado, -tx * lado), detalle = false)
                farol(ox + tz * lado * 1.4f, oz - tx * lado * 1.4f)
            }
            if (k % 2 == 0) {
                val s2 = s + 9f
                if (s2 < c.total - 2f) {
                    c.en(s2, q)
                    val px = q[0] - q[3] * ladoCables * (c.mitad + 0.45f); val pz = q[1] + q[2] * ladoCables * (c.mitad + 0.45f)
                    if (rejilla.borde(px, pz, ci) > 0.4f && !excluido(px, pz) && !estorbado(px, pz)) {
                        poner("poste_cables", px, pz, rumboDe(q[3] * ladoCables, -q[2] * ladoCables), detalle = false)
                        antes?.let { a -> zonaDe((a[0] + px) / 2f, (a[1] + pz) / 2f).cables.add(Cable3d(a[0], a[1], px, pz)) }
                        antes = floatArrayOf(px, pz)
                    }
                }
            }
            s += 21f; lado = -lado; k++
        }
    }

    /** ¿Hay un campus al alcance de una copa grande plantada en (x, z)? Ahí va un árbol angosto. */
    internal fun juntoACampus(x: Float, z: Float): Boolean = SENTIDOS.any { a -> SENTIDOS.any { b -> excluido(x + a * COPA, z + b * COPA) } }

    /** Árbol de banqueta: la especie la ponen la colonia y la calle ([ArteCiudad.arbolDeCalle]). */
    private fun arbolEnAcera(c: Calle3d, ci: Int, s: Float, lado: Int, az: Azar): Boolean {
        val v = az.f(); val k = az.entre(0.75f, 1.1f); val giro = az.entre(0f, 6.28f)
        c.en(s, q)
        val x = q[0] - q[3] * lado * (c.mitad + 0.75f); val z = q[1] + q[2] * lado * (c.mitad + 0.75f)
        if (!colocar(c, ci, s, lado, 0.75f, if (juntoACampus(x, z)) ArteCiudad.arbolAngosto(v) else ArteCiudad.arbolDeCalle(c, x, z, v), k, false, giro)) return false
        // Su cajete de tierra, donde ninguna otra banqueta llega a la misma altura.
        if (rejilla.borde(x, z, ci) > SIN_OTRA_BANQUETA) zonaDe(x, z).pintas.add(Pinta3d(Celda.piso_tierra_hojas, x, z, q[2], q[3], 1.2f, 1.1f, y = suelos.altoAcera(ci) + 0.01f, rgb = 0xA8B4CC))
        return true
    }

    /**
     * Pone algo sobre la banqueta, a [d] metros de la guarnición: un modelo de la familia de [modelo] y, si ese no cabe, el de
     * siempre. Falso si ahí no cabe ninguno.
     */
    private fun enAcera(c: Calle3d, ci: Int, s: Float, lado: Int, d: Float, modelo: String, k: Float, detalle: Boolean): Boolean {
        val otro = ArteCiudad.variante(modelo, c.id * 31 + (s * 8f).toLong() * 2 + (lado + 1) / 2)
        val mira = if (modelo == "puesto_tianguis") A_LA_CALLE else 0f
        return colocar(c, ci, s, lado, d, otro, k, detalle, mira) || (otro != modelo && colocar(c, ci, s, lado, d, modelo, k, detalle, mira))
    }

    /** [giro] = rumbo de un árbol; en lo demás, [A_LA_CALLE] = de frente al arroyo. */
    private fun colocar(c: Calle3d, ci: Int, s: Float, lado: Int, d: Float, modelo: String, k: Float, detalle: Boolean, giro: Float): Boolean {
        if (s < 1f || s > c.total - 1f) return false
        c.en(s, q)
        val tx = q[2]; val tz = q[3]
        val mx = -tz * lado; val mz = tx * lado
        val x = q[0] + mx * (c.mitad + d); val z = q[1] + mz * (c.mitad + d)
        val arbol = modelo.startsWith("arbol")
        if (rejilla.borde(x, z, ci) < 1.4f || excluido(x, z) || enHuella(x, z) || estorbado(x, z) || bultos.cerca(x, z, if (arbol) 0.9f else HUECOS[modelo] ?: 0.35f)) return false
        if (!modelo.startsWith("senal") && tapaPuerta(x, z, mx, mz, c.acera - d + 0.6f, if (arbol) 0.3f else if (modelo == "puesto_tianguis") MEDIO_TIANGUIS else HUECOS[modelo] ?: 0.35f)) return false
        // Donde la calle dobla, las fachadas se meten a la banqueta: un puesto quedaría dentro de la sala de alguien.
        if (modelo in HUECOS && (enLote(x + mx * 0.75f, z + mz * 0.75f) || enLote(x + tx + mx * 0.6f, z + tz + mz * 0.6f) || enLote(x - tx + mx * 0.6f, z - tz + mz * 0.6f))) return false
        // Los puestos atienden hacia la banqueta, salvo el tianguis; las señales miran a quien viene por la calle.
        val rumbo = when {
            arbol -> giro
            modelo.startsWith("senal") -> rumboDe(-tx * lado, -tz * lado)
            giro == A_LA_CALLE -> rumboDe(-mx, -mz)
            else -> rumboDe(mx, mz)
        }
        // Del lado de las casas no hay lugar: la gente les da la vuelta por el arroyo.
        poner(modelo, x, z, rumbo, k, detalle, px = -mx, pz = -mz, amplio = c.acera > 2.5f || giro == A_LA_CALLE, dibujo = Rotulos3d.deCalle(modelo, c, s))
        return true
    }

    /** ¿Cae (x, z) en un arroyo o dentro de una construcción? Donde la calle dobla pasa, y ahí no va ni un poste. */
    private fun estorbado(x: Float, z: Float): Boolean = rejilla.enArroyo(x, z) || enLote(x, z) ||
        huellasPorCelda[RejillaCalles.clave(indice(x), indice(z))]?.any { it.clase !in DE_PISO && it.clase != ClaseHuella.AGUA && dentroPoligono(it.p, x, z) } == true

    /** ¿Algo de medio ancho [r] puesto en (x, z) queda enfrente de una puerta? (mx, mz) = hacia las casas, que empiezan a menos de [hasta] metros. */
    private fun tapaPuerta(x: Float, z: Float, mx: Float, mz: Float, hasta: Float, r: Float): Boolean {
        for (k in -1..1) {
            val l = loteEn(x + mx * hasta - mz * r * k, z + mz * hasta + mx * r * k) ?: continue
            val n = Lote.modulos(l.ancho); val s = (x - l.cx) * l.ux + (z - l.cz) * l.uz + l.ancho / 2f
            for (i in 0 until n) if (abs(s - (i + 0.5f) * l.ancho / n) < r + MEDIA_PUERTA && l.esPuerta(i)) return true
        }
        return false
    }

    /** Hilera de puestos de lona rosa sobre una banqueta, de cara a la calle. Las puertas de las casas quedan libres. */
    private fun tianguis(c: Calle3d, ci: Int, az: Azar) {
        val lado = if (az.prob(0.5f)) 1 else -1
        var s = az.entre(12f, 20f)
        val fin = min(c.total - 10f, s + 42f)
        while (s < fin) s += if (enAcera(c, ci, s, lado, 1.35f, "puesto_tianguis", 1f, true)) 3.9f else 0.9f
    }

    /** Índice de la calle con banqueta más cercana a un punto y los metros recorridos hasta ahí (en [q]). -1 si no hay a la mano. */
    private fun calleCercana(x: Float, z: Float): Int {
        var m = 70f * 70f; var r = -1; var donde = 0f
        for ((ci, c) in calles.withIndex()) {
            if (!amueblada(c)) continue
            for (i in 0 until c.nPuntos - 1) {
                val ax = c.p[i * 2]; val az = c.p[i * 2 + 1]; val bx = c.p[i * 2 + 2]; val bz = c.p[i * 2 + 3]
                val d = distancia2Segmento(x, z, ax, az, bx, bz)
                if (d >= m) continue
                val l = max(0.1f, c.largo[i + 1] - c.largo[i])
                m = d; r = ci; donde = c.largo[i] + (((x - ax) * (bx - ax) + (z - az) * (bz - az)) / l).coerceIn(0f, l)
            }
        }
        q[0] = donde
        return r
    }

    /** Afuera de la escuela siempre hay quien venda: se forman a los dos lados de la puerta. */
    private fun puestosDePuerta(p: FloatArray) {
        val ci = calleCercana(p[0], p[1])
        if (ci < 0) return
        val c = calles[ci]; val s = q[0]
        var k = 0
        for (paso in 0..9) for (sentido in SENTIDOS) {
            if (k >= PUESTOS_PUERTA.size) return
            val alla = s + sentido * (3.4f + paso * 4.4f)
            if (SENTIDOS.any { enAcera(c, ci, alla, it, 1.1f, PUESTOS_PUERTA[k], 1f, true) }) k++
        }
    }

    /** Vehículo parado junto a la guarnición: el coche tapado del vecino, el mototaxi, el triciclo o la bici. */
    private fun orillado(c: Calle3d, ci: Int, s: Float, lado: Int, az: Azar) {
        c.en(s, q)
        val x = q[0] - q[3] * lado * (c.mitad - 1f); val z = q[1] + q[2] * lado * (c.mitad - 1f)
        if (c.mitad < 3.8f || rejilla.borde(x, z, ci) < 4f || excluido(x, z)) return
        poner(az.de(ORILLADOS), x, z, rumboDe(q[2] * lado, q[3] * lado), y = 0.02f)
    }

    private fun pinta(c: Calle3d, ci: Int, s: Float, celda: Celda, largo: Float, ancho: Float, corrido: Float) {
        c.en(s, q)
        val x = q[0] - q[3] * corrido; val z = q[1] + q[2] * corrido
        if (rejilla.borde(x, z, ci) < 0.5f || excluido(x, z)) return
        zonaDe(x, z).pintas.add(Pinta3d(celda, x, z, q[2], q[3], largo, ancho))
    }

    private fun tope(c: Calle3d, ci: Int, s: Float) {
        c.en(s, q)
        if (rejilla.borde(q[0], q[1], ci) < 5f || excluido(q[0], q[1])) return
        val n = max(1, ((c.mitad * 2f - 0.4f) / 3f + 0.5f).toInt())
        for (i in 0 until n) {
            val d = (i - (n - 1) / 2f) * 3f
            zonaDe(q[0], q[1]).objetos.add(Objeto3d("tope", q[0] - q[3] * d, 0.04f, q[1] + q[2] * d, rumboDe(q[2], q[3]), detalle = true))
        }
    }

    private fun papelPicado(c: Calle3d, ci: Int, s: Float) {
        c.en(s, q)
        if (rejilla.borde(q[0], q[1], ci) < 4f || excluido(q[0], q[1])) return
        val k = (c.mitad * 2f + c.acera * 2f) / 10f
        zonaDe(q[0], q[1]).objetos.add(Objeto3d("papel_picado_calle", q[0], 0f, q[1], rumboDe(q[2], q[3]), k, detalle = false))
    }

    private fun parque(h: Huella3d) {
        val l = limites(h.p)
        val cx = (l[0] + l[2]) / 2f; val cz = (l[1] + l[3]) / 2f
        if (excluido(cx, cz)) return
        val az = Azar(h.id * 17 + 3)
        val area = abs(areaPoligono(h.p))
        val grande = area > 900f && dentroPoligono(h.p, cx, cz)
        // Los parques de verdad llevan su plaza al centro, con el suelo empedrado sobre el pasto.
        val plaza = grande && cabePlaza(h.p, cx, cz)
        if (plaza) armarPlaza(cx, cz, 0f, 1f, az, h.id, h.id)
        else if (grande) poner(if (az.prob(0.6f)) "kiosco" else "fuente", cx, cz, 0f, detalle = false)
        val libre = if (plaza) MEDIO_ANCHO_PLAZA * 1.45f else 8f
        val n = (area / 90f).toInt().coerceIn(1, 60)
        for (i in 0 until n) {
            val x = az.entre(l[0], l[2]); val z = az.entre(l[1], l[3])
            if (!dentroPoligono(h.p, x, z) || (x - cx) * (x - cx) + (z - cz) * (z - cz) < libre * libre || rejilla.borde(x, z) < 0.6f || excluido(x, z) || bultos.cerca(x, z, 1.2f)) continue
            val m = when {
                !az.prob(0.72f) -> ArteCiudad.variante(az.de(ArteCiudad.ADORNOS_PARQUE), h.id * 64 + i)
                juntoACampus(x, z) -> ArteCiudad.arbolAngosto(az.f())
                else -> ArteCiudad.arbolDeParque(h.id, az.f())
            }
            poner(m, x, z, az.entre(0f, 6.28f), az.entre(0.85f, 1.15f), detalle = !m.startsWith("arbol"))
        }
    }

    private fun cabePlaza(p: FloatArray, cx: Float, cz: Float): Boolean {
        for (a in SENTIDOS) for (b in SENTIDOS) {
            val x = cx + a * MEDIO_ANCHO_PLAZA; val z = cz + b * MEDIO_FONDO_PLAZA
            if (!dentroPoligono(p, x, z) || rejilla.cerca(x, z, 1f)) return false
        }
        return true
    }

    // ── Plazas ──────────────────────────────────────────────────────────────
    /** Plazas de barrio con kiosco, puestos y sonidero: una cerca de cada puerta de los campus y otras salpicadas por la colonia. */
    private fun plazas(orden: List<Int>) {
        for (p in puertas) if (plazas.none { distancia2(it, p) < CERCA_PUERTA * CERCA_PUERTA }) plazaDePuerta(orden, p)
        for (ci in orden) {
            val c = calles[ci]
            if (c.tipo != TipoCalle.CALLE || c.total < 45f) continue
            val az = Azar(c.id * 53 + 11)
            if (az.prob(0.06f)) plaza(ci, c.total * az.entre(0.35f, 0.65f), if (az.prob(0.5f)) 1 else -1)
        }
    }

    private fun distancia2(a: FloatArray, b: FloatArray): Float = (a[0] - b[0]) * (a[0] - b[0]) + (a[1] - b[1]) * (a[1] - b[1])

    /** La plaza más cercana posible a una puerta: se prueban todas las calles de alrededor, de lo más cerca a lo más lejos. */
    private fun plazaDePuerta(orden: List<Int>, p: FloatArray) {
        val opciones = ArrayList<FloatArray>()
        for (ci in orden) {
            val c = calles[ci]
            if (!amueblada(c)) continue
            var s = MEDIO_ANCHO_PLAZA
            while (s < c.total - MEDIO_ANCHO_PLAZA * 0.8f) {
                c.en(s, q)
                val d = (q[0] - p[0]) * (q[0] - p[0]) + (q[1] - p[1]) * (q[1] - p[1])
                if (d < CERCA_PUERTA * CERCA_PUERTA) opciones.add(floatArrayOf(d, ci.toFloat(), s))
                s += 4f
            }
        }
        opciones.sortBy { it[0] }
        for (o in opciones) for (lado in SENTIDOS) if (plaza(o[1].toInt(), o[2], lado)) return
    }

    /** Aparta el terreno de una plaza con el frente sobre la banqueta. Falso si ahí no cabe. */
    private fun plaza(ci: Int, s: Float, lado: Int): Boolean {
        val c = calles[ci]
        if (s < MEDIO_ANCHO_PLAZA * 0.8f || s > c.total - MEDIO_ANCHO_PLAZA * 0.8f) return false
        c.en(s, q)
        val mx = -q[3] * lado; val mz = q[2] * lado
        val d = c.mitad + c.acera + MEDIO_FONDO_PLAZA
        val cx = q[0] + mx * d; val cz = q[1] + mz * d
        if (plazas.any { (it[0] - cx) * (it[0] - cx) + (it[1] - cz) * (it[1] - cz) < ENTRE_PLAZAS * ENTRE_PLAZAS }) return false
        for (i in -6..6) for (j in -5..5) {
            val a = MEDIO_ANCHO_PLAZA * i / 6f; val b = MEDIO_FONDO_PLAZA * j / 5f
            val x = cx - mz * a + mx * b; val z = cz + mx * a + mz * b
            if (rejilla.cerca(x, z, if (j == -5) 0.4f else 1.2f) || excluido(x, z) || enHuella(x, z)) return false
        }
        armarPlaza(cx, cz, mx, mz, Azar(c.id * 91 + 13), -1L - plazas.size, c.id)
        return true
    }

    /** ([mx], [mz]) = de la calle hacia el fondo de la plaza. En las medidas de aquí, a = a la derecha y b = hacia el fondo, desde el centro. */
    private fun armarPlaza(cx: Float, cz: Float, mx: Float, mz: Float, az: Azar, id: Long, arte: Long) {
        plazas.add(floatArrayOf(cx, cz))
        val ux = -mz; val uz = mx
        val w = MEDIO_ANCHO_PLAZA; val f = MEDIO_FONDO_PLAZA
        val p = FloatArray(8)
        for (k in 0..3) { val a = if (k == 0 || k == 3) -w else w; val b = if (k < 2) -f else f; p[k * 2] = cx + ux * a + mx * b; p[k * 2 + 1] = cz + uz * a + mz * b }
        registrarHuella(Huella3d(id, p, 0f, ClaseHuella.PLAZA))
        fun pon(modelo: String, a: Float, b: Float, da: Float, db: Float, k: Float = 1f, detalle: Boolean = true, y: Float = ALTO_ACERA) =
            poner(modelo, cx + ux * a + mx * b, cz + uz * a + mz * b, rumboDe(ux * da + mx * db, uz * da + mz * db), k, detalle, y)
        var cosas = 0L
        fun varia(modelo: String) = ArteCiudad.variante(modelo, arte * 64 + cosas++)
        val arbol = ArteCiudad.arbolDePlaza(arte)
        pon("kiosco", 0f, 0f, 0f, -1f, detalle = false)
        // El foco del kiosco, el del taquero y las luces del sonidero.
        farol(cx, cz); farol(cx - ux * 11f - mx * 5f, cz - uz * 11f - mz * 5f); farol(cx + mx * 10.4f, cz + mz * 10.4f)
        // Las bancas de una plaza son todas iguales.
        val bancas = varia("banca")
        for (s in SENTIDOS) {
            val l = s.toFloat()
            pon(bancas, l * 3.7f, -4.4f, l * 0.6f, -0.8f); pon(bancas, l * 5.8f, 0.6f, l, 0f)
            for (t in SENTIDOS) {
                val b = t * 9f
                pon("poste_luz", l * 11.6f, b, -l, 0f, detalle = false)
                farol(cx + ux * l * 9f + mx * b, cz + uz * l * 9f + mz * b)
                // Papel picado del poste al techo del kiosco; se baja porque al estirarlo también crece de alto.
                pon("papel_picado_calle", l * 5.8f, b / 2f, t * 9f, -l * 11.6f, 1.46f, detalle = false, y = -2.2f)
                val a = l * 13.6f; val e = t * 11.4f
                val especie = if (juntoACampus(cx + ux * a + mx * e, cz + uz * a + mz * e)) ArteCiudad.arbolAngosto(az.f()) else arbol
                pon(especie, a, e, az.f(), az.f(), az.entre(0.8f, 1f), detalle = false)
            }
            pon(varia(if (az.prob(0.5f)) "bugambilia" else "jardinera"), l * 7.6f, -12f, 0f, -1f)
            pon(varia("bote_basura"), l * 10.2f, -11.9f, 0f, -1f)
        }
        pon(varia("puesto_tacos"), -12.2f, -5.2f, 1f, 0f); pon(varia("puesto_elotes"), -12.2f, -0.6f, 1f, 0f); pon(varia("puesto_tamales"), -12.2f, 4f, 1f, 0f)
        pon(varia("carrito_helados"), 12.2f, -5f, -1f, 0f); pon(varia("puesto_tianguis"), 12.2f, 0f, -1f, 0f); pon(varia("puesto_tianguis"), 12.2f, 4f, -1f, 0f)
        pon("mesa_plastico", -9f, -8.4f, 0.2f, 1f); pon("mesa_plastico", -8.8f, 6.6f, 0f, 1f)
        pon("sombrilla", -9f, -8.4f, 0f, 1f); pon("sombrilla", -8.8f, 6.6f, 0f, 1f)
        pon("globero", 4.6f, -10.4f, 0f, -1f); pon("organillo", -4.6f, -10.4f, 0f, -1f)
        // El sonidero al fondo, de frente a la plaza, y las parejas bailando.
        pon(varia("bafles"), 0f, 12f, 0f, -1f)
        for (i in 0..3) {
            val a = -4.2f + i * 2.8f; val b = 9.1f - (i % 2) * 0.7f; val giro = az.entre(-0.9f, 0.9f)
            for (s in SENTIDOS) {
                val da = cos(giro) * s; val db = sin(giro) * s
                vecino(az.de(BAILAN), cx + ux * (a + da * 0.45f) + mx * (b + db * 0.45f), cz + uz * (a + da * 0.45f) + mz * (b + db * 0.45f), rumboDe(-(ux * da + mx * db), -(uz * da + mz * db)), Pose3d.BAILAR)
            }
        }
        // Y quienes solo dan la vuelta al kiosco.
        for (i in 0..2) vecino(az.de(PASEAN), cx, cz, i * 2.1f, Pose3d.CAMINAR, vuelta = 7.5f + i * 0.3f, paso = if (i == 1) -1f else 1.15f)
    }

    private fun vecino(modelo: String, x: Float, z: Float, rumbo: Float, pose: Pose3d, vuelta: Float = 0f, paso: Float = 0f) {
        zonaDe(x, z).vecinos.add(Vecino3d(modelo, x, ALTO_ACERA, z, rumbo, pose, vuelta, paso))
    }

    /** Porterías o canastas en las cabeceras y una cascarita en medio. */
    private fun cancha(h: Huella3d) {
        val lim = limites(h.p)
        if (excluido((lim[0] + lim[2]) / 2f, (lim[1] + lim[3]) / 2f)) return
        // Se alinea con el lado más largo del contorno.
        var ux = 1f; var uz = 0f; var mejor = 0f
        val n = h.p.size / 2
        for (i in 0 until n) {
            val j = (i + 1) % n
            val dx = h.p[j * 2] - h.p[i * 2]; val dz = h.p[j * 2 + 1] - h.p[i * 2 + 1]; val l = sqrt(dx * dx + dz * dz)
            if (l > mejor) { mejor = l; ux = dx / l; uz = dz / l }
        }
        var a0 = Float.MAX_VALUE; var a1 = -Float.MAX_VALUE; var b0 = Float.MAX_VALUE; var b1 = -Float.MAX_VALUE
        for (i in 0 until n) {
            val a = h.p[i * 2] * ux + h.p[i * 2 + 1] * uz; val b = -h.p[i * 2] * uz + h.p[i * 2 + 1] * ux
            a0 = min(a0, a); a1 = max(a1, a); b0 = min(b0, b); b1 = max(b1, b)
        }
        val largo = a1 - a0; val ancho = b1 - b0
        val a = (a0 + a1) / 2f; val b = (b0 + b1) / 2f
        val cx = a * ux - b * uz; val cz = a * uz + b * ux
        if (min(largo, ancho) < 7f || !dentroPoligono(h.p, cx, cz)) return
        val chica = largo < 36f
        for (s in SENTIDOS) {
            val d = s * (largo / 2f - if (chica) 1.5f else 2.2f)
            val x = cx + ux * d; val z = cz + uz * d
            if (dentroPoligono(h.p, x, z)) poner(if (chica) "canasta" else "porteria", x, z, rumboDe(-ux * s, -uz * s), detalle = false)
        }
        // Cal: contorno, media cancha y círculo central.
        fun raya(x: Float, z: Float, dx: Float, dz: Float, l: Float) { zonaDe(x, z).pintas.add(Pinta3d(Celda.raya_blanca, x, z, dx, dz, l, 0.8f, y = 0.135f)) }
        val ma = largo / 2f - if (chica) 1f else 2.4f; val mb = ancho / 2f - 1f
        for (s in SENTIDOS) { raya(cx + ux * s * ma, cz + uz * s * ma, -uz, ux, mb * 2f); raya(cx - uz * s * mb, cz + ux * s * mb, ux, uz, ma * 2f) }
        raya(cx, cz, -uz, ux, mb * 2f)
        val rc = if (chica) 1.8f else min(9.15f, mb * 0.5f); val lados = 14
        for (i in 0 until lados) { val t = i * 6.2831855f / lados; raya(cx + cos(t) * rc, cz + sin(t) * rc, -sin(t), cos(t), rc * 6.4f / lados) }
        val az = Azar(h.id * 23 + 1)
        val r = min(ancho * 0.32f, 9f)
        for (i in 0..5) {
            val d = az.entre(-0.25f, 0.25f) * largo
            vecino(az.de(JUEGAN), cx + ux * d, cz + uz * d, az.entre(0f, 6.28f), Pose3d.CORRER, vuelta = az.entre(0.4f, 1f) * r, paso = if (i % 2 == 0) 3.2f else -3.4f)
        }
    }

    companion object {
        /** Lado de una zona, igual que la del campus horneado. */
        const val ZONA = 64f
        private val DE_PISO = setOf(ClaseHuella.PARQUE, ClaseHuella.PLAZA, ClaseHuella.CANCHA, ClaseHuella.ESTACIONAMIENTO)
        /** Altura de banquetas y del nivel de los campus; las calles van en 0. */
        const val ALTO_ACERA = 0.12f
        private const val PIEZA = 4f
        /** Metros mínimos entre dos murales, grafiti o balcones iguales. */
        internal const val ENTRE_IGUALES = 46f
        /** x, z y mural: el de los estudiantes junto a la casa morada y el del baile sonidero. Son metros desde la plaza de la UAM; en otra parte no hay casa ahí y no pasa nada. */
        private val PEDIDOS = listOf(Triple(417f, 46f, Celda.muro_mural_estudiantes), Triple(205f, 306f, Celda.barda_sonidero))
        /** La morada del arco, junto al mural de los estudiantes, y la crema de cantera que lo lleva: así estaban y así le gustaron. */
        private val VESTIDOS by lazy { listOf(Triple(417f, 46f, ArteCiudad.CREMA), Triple(417f, 39f, ArteCiudad.MORADA)) }
        /** Hasta cuántos metros de un mural de frente una casa cuenta como de junto. */
        private const val CERCA_DE_MURAL = 11f
        /** Lo mismo para dos entradas con el mismo número de edificio. */
        internal const val ENTRE_RELLANOS = 150f
        /** De la mitad de un paso de cebra a su esquina, y otro tanto para el de junto. */
        private const val CEBRA = 14f
        /** Medio ancho de la puerta que no se tapa. */
        private const val MEDIA_PUERTA = 0.5f
        /** Medio frente sólido de un puesto de tianguis. Van en hilera: con menos, entre dos seguidos no se pasaba a la puerta. */
        private const val MEDIO_TIANGUIS = 1.55f
        /** Metros de patio de concreto al pie de una construcción, de jardín alrededor de un edificio y de orilla de una calle o de un parque. */
        private const val PATIO = 4.5f
        private const val JARDIN = 20f
        private const val ORILLA = 5f
        /** Barda de cierre más larga, el paso que se deja entre dos y lo que se aleja de otra calle (cabe su banqueta) y de la puerta de un campus. */
        private const val BARDA_LARGA = 12f
        private const val PASO_ABIERTO = 2.5f
        private const val LIBRE_CIERRE = 3.1f
        private const val LEJOS_DE_PUERTA = 25f
        /** Metros de banqueta sin nada a partir de los que se le busca algo. */
        private const val TRAMO_PELON = 9f
        private const val SIN_OTRA_BANQUETA = 4.6f
        private const val PASO_COLUMNA = 8f
        /** Lo que una columna se mete desde la orilla del techo: la primera que quede a [LIBRE_COLUMNA] metros del arroyo. */
        private val METIDAS = floatArrayOf(0.5f, 1.5f, 2.5f, 3.5f, 5f)
        private const val LIBRE_COLUMNA = 0.3f
        /** Metros de cada tramo de acera que se reparte en lotes por su cuenta. */
        private const val TRAMO_LOTES = 64f
        private const val ANCHO_MAXIMO = 20f
        private val ANCHOS_CALLE = listOf(4f, 8f, 8f, 8f, 12f)
        private val ANCHOS_AVENIDA = listOf(8f, 8f, 12f, 12f, 16f)
        private val FONDOS = floatArrayOf(13f, 10f, 7.5f, 5f)
        /** Metros hacia atrás del frente donde se revisa si hay lugar; uno por cada fondo posible. */
        private val FILAS = floatArrayOf(0.1f, 2.5f, 4.9f, 7.4f, 9.9f, 12.9f)
        /** Lado de las celdas del índice de lotes. */
        const val CELDA_LOTE = 24f
        /** Ancho y fondo, del más grande al más chico, de lo que se construye en el corazón de una manzana. */
        private val TAMANOS_CORAZON = floatArrayOf(24f, 20f, 16f, 14f, 10f, 9f)
        private val PERSONAJES_CALLE = listOf("organillo", "globero", "carrito_helados", "altar")
        private val ORILLADOS = listOf("coche_tapado", "mototaxi", "triciclo", "bici", "coche_tapado", "moto")
        private val PUESTOS_PUERTA = listOf("puesto_tacos", "puesto_elotes", "puesto_tamales", "carrito_helados", "puesto_periodicos", "globero", "puesto_tacos")
        /** Metros libres que pide cada cosa para no encimarse con lo que ya está en la banqueta. */
        private val HUECOS = mapOf(
            "puesto_tacos" to 1.25f, "puesto_elotes" to 1.2f, "puesto_tamales" to 1.2f, "puesto_periodicos" to 1.3f, "puesto_tianguis" to 1.1f,
            "puesto_tacos_rojo" to 1.25f, "puesto_tacos_blanco" to 1.25f, "puesto_tortas" to 1.25f, "puesto_jugos" to 1.25f, "puesto_dulces" to 1.25f,
            "puesto_flores" to 1.25f, "puesto_frutas" to 1.3f, "puesto_ropa" to 1.4f, "puesto_juguetes" to 1.25f, "puesto_mascaras" to 1.25f, "puesto_fundas" to 1.2f,
            "puesto_periodicos_cerrado" to 1.15f, "carrito_elotes" to 1.2f, "carrito_camotes" to 1.2f, "carrito_hot_dogs" to 1.2f, "carrito_paletas" to 1.1f,
            "contenedor_verde" to 0.85f, "contenedor_reciclaje" to 0.55f, "ladrillos" to 0.6f, "barrera_obra" to 0.65f, "cajas_carton" to 0.5f, "costales" to 0.5f,
            "maceton" to 0.6f, "macetas_geranio" to 0.95f, "tocon" to 0.5f,
            "parabus" to 1.3f, "jardinera" to 1.1f, "carrito_helados" to 1.2f, "globero" to 0.9f, "organillo" to 0.8f, "altar" to 0.9f,
        )
        private val BAILAN = listOf("senora", "obrero", "trenzas", "darketa", "alumno_rojo", "luchador", "abuelo", "alumna_verde", "vendedor", "estudiante")
        private val PASEAN = listOf("abuelo", "senora", "profesora", "lentes", "trenzas")
        private val JUEGAN = listOf("atleta", "alumno_rojo", "estudiante", "lentes", "obrero", "trenzas")
        private val SENTIDOS = intArrayOf(1, -1)
        private const val GRADO = 0.017453292f
        /** Marca para [colocar]: el frente va hacia el arroyo y no hacia las casas. */
        private const val A_LA_CALLE = -1f
        /** Hasta dónde se revisa que una copa grande no se asome a un campus. */
        private const val COPA = 3.4f
        /** Metros alrededor del predio de un campus que todavía se sienten de la escuela. */
        private const val JUNTO = 40f
        /** Medio ancho de la señal más grande, con holgura. */
        private const val LAMINA = 0.6f
        const val MEDIO_ANCHO_PLAZA = 15f
        const val MEDIO_FONDO_PLAZA = 13f
        private const val ENTRE_PLAZAS = 170f
        private const val CERCA_PUERTA = 210f

        fun indice(v: Float): Int = floor(v / ZONA).toInt()
        fun celdaLote(v: Float): Int = floor(v / CELDA_LOTE).toInt()
        /** En cuántas piezas de ~4 m se parte un segmento de calle. */
        fun piezas(ax: Float, az: Float, bx: Float, bz: Float): Int {
            val l = sqrt((bx - ax) * (bx - ax) + (bz - az) * (bz - az))
            return max(1, (l / PIEZA + 0.5f).toInt())
        }
        /** Rumbo (0 = norte, + este) de una dirección (dx, dz). */
        fun rumboDe(dx: Float, dz: Float): Float = kotlin.math.atan2(dx, -dz)
        fun limites(p: FloatArray): FloatArray {
            val l = floatArrayOf(Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE)
            for (i in p.indices step 2) { l[0] = min(l[0], p[i]); l[1] = min(l[1], p[i + 1]); l[2] = max(l[2], p[i]); l[3] = max(l[3], p[i + 1]) }
            return l
        }
    }
}
