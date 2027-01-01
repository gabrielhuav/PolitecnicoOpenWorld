package ovh.gabrielhuav.pow.features.map_exterior.world3d.interior

import ovh.gabrielhuav.pow.features.map_exterior.world3d.BYTES_VERTICE
import ovh.gabrielhuav.pow.features.map_exterior.world3d.Calidad3d
import ovh.gabrielhuav.pow.features.map_exterior.world3d.Capa
import ovh.gabrielhuav.pow.features.map_exterior.world3d.MallaLista
import ovh.gabrielhuav.pow.features.map_exterior.world3d.Marca3d
import ovh.gabrielhuav.pow.features.map_exterior.world3d.Modelo3d
import ovh.gabrielhuav.pow.features.map_exterior.world3d.Normal3d
import ovh.gabrielhuav.pow.features.map_exterior.world3d.PaqueteP3d
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Los muebles de un edificio, juntos en pocas mallas: una por cada cuadro de [CUADRO] metros de cada celda de visibilidad. Así 40 bancas
 * cuestan una llamada a la tarjeta gráfica y no 40. Donde el modelo trae versión `_lejos` salen dos mallas del mismo cuadro, que se
 * turnan según la distancia a la cámara.
 *
 * La luz de las lámparas, lo oscuro al ras del piso y la luz de ventana que le toca a cada uno quedan en sus vértices, iguales en todos
 * los pisos y calidades: se arma una sola vez, al cargar y en segundo plano.
 */
class MallaSala3d private constructor(
    /** Se dibujan junto con las del paquete, con la misma regla: `VistaInterior.seDibuja`. */
    val piezas: List<PiezaInterior>,
    /** Modelos que pide el edificio y que no vienen en muebles.p3d: para la bitácora. */
    val faltan: List<String>,
) {
    /** Triángulos de todo el edificio, con la versión de cerca y con la de lejos. */
    val deCerca: Int get() = piezas.sumOf { if (it.distMin == 0f) it.malla.triangulos else 0 }
    val deLejos: Int get() = piezas.sumOf { if (it.distMax == Float.MAX_VALUE) it.malla.triangulos else 0 }

    /** Un mueble ya con su modelo y su luz de ventana. */
    private class Puesto(val m: MuebleInterior, val cerca: Modelo3d, val lejos: Modelo3d, val piso: Float, val ventana: Float)

    companion object {
        /** Lado de los cuadros en los que se juntan: más grandes, casi todo se dibujaría como si estuviera cerca. */
        const val CUADRO = 4f
        /** Un triángulo guarda sus vértices en 16 bits. */
        private const val TOPE_VERTICES = 65_000

        /** Metros a la cámara a partir de los cuales se usa la versión de lejos. */
        fun lejosDesde(c: Calidad3d): Float = if (c == Calidad3d.BAJA) 4f else 8f

        /** Los modelos de muebles.p3d por nombre. [textura] = cuál usan sus cinco capas: 0 atlas, 2 objetos o interiores. */
        fun modelos(p: PaqueteP3d, textura: Int): Map<String, Modelo3d> = p.cabecera.modelos.filter { it.nv > 0 }.associate { it.n to p.modelo(it, textura) }

        /** Tarda (décimas de segundo): en segundo plano. */
        fun armar(p: PaqueteInterior, luz: LuzSala3d, modelos: Map<String, Modelo3d>, calidad: Calidad3d): MallaSala3d {
            val d = p.datos; val faltan = LinkedHashSet<String>(); val grupos = LinkedHashMap<Long, ArrayList<Puesto>>()
            val ventanas = HashMap<Int, FloatArray>()
            for (m in d.muebles) {
                val modelo = modelos[m.m]
                if (modelo == null) { faltan.add(m.m); continue }
                val celda = p.celdaEn(m.nivel, m.x, m.z); val piso = p.suelo(m.nivel, m.x, m.z)
                val w = luzDeVentana(ventanas.getOrPut(celda) { pisoDe(p, celda) }, m.x, m.z)
                val k = ((celda.toLong() shl 8 or m.nivel.toLong()) shl 20) or (floor(m.x / CUADRO).toLong() shl 10) or floor(m.z / CUADRO).toLong()
                grupos.getOrPut(k) { ArrayList() }.add(Puesto(m, modelo, modelos["${m.m}_lejos"] ?: modelo, piso, w))
            }
            val piezas = ArrayList<PiezaInterior>(); val limite = lejosDesde(calidad)
            for (g in grupos.values) {
                val n = g[0].m.nivel; val celda = p.celdaEn(n, g[0].m.x, g[0].m.z)
                // Lo que no tiene versión de lejos va aparte: si no, estaría dos veces en la memoria de la tarjeta.
                val (dos, una) = g.partition { it.lejos !== it.cerca }
                repartir(una) { it.cerca }.forEach { piezas.add(PiezaInterior(n, n, celda, "sala", juntar(it, luz) { q -> q.cerca })) }
                // Las dos versiones se cortan igual: la caja de una no puede decir «lejos» mientras la de la otra dice «cerca».
                repartir(dos) { it.cerca }.forEach { l ->
                    val a = juntar(l, luz) { q -> q.cerca }; val b = juntar(l, luz) { q -> q.lejos }
                    for (i in 0..2) { a.min[i] = min(a.min[i], b.min[i]); a.max[i] = max(a.max[i], b.max[i]) }
                    a.min.copyInto(b.min); a.max.copyInto(b.max)
                    piezas.add(PiezaInterior(n, n, celda, "sala", a, distMax = limite)); piezas.add(PiezaInterior(n, n, celda, "sala", b, distMin = limite))
                }
            }
            return MallaSala3d(piezas, faltan.toList())
        }

        private inline fun repartir(l: List<Puesto>, modelo: (Puesto) -> Modelo3d): List<List<Puesto>> {
            val s = ArrayList<List<Puesto>>(); var a = ArrayList<Puesto>(); var n = 0
            for (q in l) {
                val v = modelo(q).nVertices
                if (n + v > TOPE_VERTICES && a.isNotEmpty()) { s.add(a); a = ArrayList(); n = 0 }
                a.add(q); n += v
            }
            if (a.isNotEmpty()) s.add(a)
            return s
        }

        private inline fun juntar(l: List<Puesto>, luz: LuzSala3d, modelo: (Puesto) -> Modelo3d): MallaLista {
            val nv = l.sumOf { modelo(it).nVertices }; val ox = (floor(l[0].m.x / CUADRO) + 0.5f) * CUADRO; val oz = (floor(l[0].m.z / CUADRO) + 0.5f) * CUADRO
            val v = ByteArray(nv * BYTES_VERTICE); val mn = FloatArray(3) { Float.MAX_VALUE }; val mx = FloatArray(3) { -Float.MAX_VALUE }
            var o = 0
            for (q in l) o = poner(v, o, q, modelo(q), luz, ox, oz, mn, mx)
            val ni = l.sumOf { modelo(it).indices.size }; val b = ByteArray(ni * 2); val rangos = IntArray(Capa.TOTAL * 2); var k = 0
            for (c in 0 until Capa.TOTAL) {
                rangos[c * 2] = k; var base = 0
                for (q in l) {
                    val m = modelo(q)
                    for (cp in 0 until min(Capa.TOTAL, m.capas.size / 2)) if (Capa.con(cp, m.textura) == c) {
                        val ini = m.capas[cp * 2]
                        for (j in ini until ini + m.capas[cp * 2 + 1]) { val w = base + m.indices[j]; b[k * 2] = w.toByte(); b[k * 2 + 1] = (w shr 8).toByte(); k++ }
                    }
                    base += m.nVertices
                }
                rangos[c * 2 + 1] = k - rangos[c * 2]
            }
            return MallaLista(ox, oz, 0.01f, v, 0, nv, b, 0, k, rangos, mn, mx)
        }

        /** Copia un modelo ya girado, colocado y alumbrado. Devuelve dónde sigue el siguiente. */
        private fun poner(s: ByteArray, desde: Int, q: Puesto, m: Modelo3d, luz: LuzSala3d, ox: Float, oz: Float, mn: FloatArray, mx: FloatArray): Int {
            val c = -cos(q.m.rumbo); val e = sin(q.m.rumbo); val y0 = q.piso + q.m.y; var o = desde
            fun corto(p: Int, v: Int) { s[p] = v.toByte(); s[p + 1] = (v shr 8).toByte() }
            for (i in 0 until m.nVertices) {
                val a = m.pos[i * 3]; val b = m.pos[i * 3 + 2]
                val x = q.m.x + a * c + b * e; val y = y0 + m.pos[i * 3 + 1]; val z = q.m.z - a * e + b * c
                val n = m.nor; val na = if (n == null) 0f else n[i * 3]; val ny = if (n == null) 1f else n[i * 3 + 1]; val nb = if (n == null) 0f else n[i * 3 + 2]
                val nx = na * c + nb * e; val nz = -na * e + nb * c; val marca = m.w[i].toInt() and 7
                val k = if (marca == Marca3d.ENCENDIDO) 1f else luz.pintada(q.m.nivel, x, y, z, nx, ny, nz, y - q.piso)
                corto(o, ((x - ox) * 100f).roundToInt().coerceIn(-32768, 32767)); corto(o + 2, (y * 100f).roundToInt().coerceIn(-32768, 32767))
                corto(o + 4, ((z - oz) * 100f).roundToInt().coerceIn(-32768, 32767)); corto(o + 6, Normal3d.deMundo(marca, nx, ny, nz))
                corto(o + 8, (m.uv[i * 2] * 65535f).roundToInt()); corto(o + 10, (m.uv[i * 2 + 1] * 65535f).roundToInt())
                for (j in 0..2) s[o + 12 + j] = ((m.col[i * 4 + j].toInt() and 255) * k).roundToInt().coerceIn(0, 255).toByte()
                // Lo que mira hacia abajo recibe menos ventana.
                s[o + 15] = (if (marca == Marca3d.ENCENDIDO) 0f else q.ventana * (0.75f + 0.25f * ny) * 255f).roundToInt().coerceIn(0, 255).toByte()
                mn[0] = min(mn[0], x); mn[1] = min(mn[1], y); mn[2] = min(mn[2], z); mx[0] = max(mx[0], x); mx[1] = max(mx[1], y); mx[2] = max(mx[2], z)
                o += BYTES_VERTICE
            }
            return o
        }

        /** El piso ya horneado de una celda: x, z y cuánta luz de ventana le llega, vértice por vértice. */
        private fun pisoDe(p: PaqueteInterior, celda: Int): FloatArray {
            var s = FloatArray(192); var k = 0; val n = FloatArray(3)
            for (q in p.piezas) {
                if (q.celda != celda || q.tipo != "sala") continue
                val m = q.malla; val b = m.vertices
                fun entero(o: Int) = (b[o].toInt() and 255) or ((b[o + 1].toInt() and 255) shl 8)
                for (i in 0 until m.nVertices) {
                    val o = m.vDesde + i * BYTES_VERTICE
                    Normal3d.abrir(entero(o + 6) shr 3, Normal3d.MUNDO, n)
                    if (n[1] < 0.9f) continue
                    if (k + 3 > s.size) s = s.copyOf(s.size * 2)
                    s[k++] = entero(o).toShort() * m.escala + m.ox; s[k++] = entero(o + 4).toShort() * m.escala + m.oz; s[k++] = (b[o + 15].toInt() and 255) / 255f
                }
            }
            return s.copyOf(k)
        }

        /** Luz de ventana en un punto: la del piso a su alrededor, contando más lo más cercano. */
        private fun luzDeVentana(piso: FloatArray, x: Float, z: Float): Float {
            var s = 0f; var w = 0f
            for (i in piso.indices step 3) {
                val dx = piso[i] - x; val dz = piso[i + 1] - z; val d = dx * dx + dz * dz + 0.05f; val k = 1f / (d * sqrt(d))
                s += piso[i + 2] * k; w += k
            }
            return if (w > 0f) s / w else 0f
        }
    }
}
