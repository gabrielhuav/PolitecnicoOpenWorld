package ovh.gabrielhuav.pow.features.map_exterior.world3d.interior

import ovh.gabrielhuav.pow.features.map_exterior.world3d.Obstaculos3d
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Lo que tapa la vista dentro de un edificio. Adentro TODO muro cuenta, hasta el de 12 cm: no se ignora lo angosto como en la calle.
 *
 * Al construirse mide, para cada cuadro de cada piso, cuánto hay hasta el muro más cercano. Con eso la cámara sabe de un vistazo si cabe
 * y el límite cambia poco a poco al moverse, sin los brincos de la cuadrícula. Un byte por cuadro: 0.7 MB en el edificio más grande, 0.1
 * en uno normal. Se construye en segundo plano; consultarlo no crea nada.
 */
class ObstaculosSala(val t: TerrenoInterior) : Obstaculos3d {
    /** Piso de donde salen los rayos de [libre]. Al cruzar la línea de una escalera siguen en el otro, igual que una persona. */
    var nivel = 0

    private val columnas = ceil(t.ancho / P - 0.01f).toInt(); private val filas = ceil(t.fondo / P - 0.01f).toInt()
    /** 4 bits bajos: metros al muro en 1/32. 4 altos: lo que mide el mueble de ese cuadro o del de junto, en pasos de 20 cm hacia arriba. */
    private val mapas = Array(t.nNiveles) { medir(it) }

    private fun medir(n: Int): ByteArray {
        val m = ByteArray(columnas * filas); val muro = BooleanArray(columnas * filas) { t.muro(n, (it % columnas + 0.5f) * P, (it / columnas + 0.5f) * P) }
        val cerca = IntArray(ALCANCE * ALCANCE) { q ->
            val a = max(0f, (q % ALCANCE) * P - P / 2f); val b = max(0f, (q / ALCANCE) * P - P / 2f); min(LEJOS, (sqrt(a * a + b * b) * UNIDAD + 0.01f).toInt())
        }
        for (k in m.indices) m[k] = (if (muro[k]) 0 else LEJOS).toByte()
        for (j in 0 until filas) for (i in 0 until columnas) {
            val k = j * columnas + i
            // Solo la orilla del muro tiene a quién avisarle.
            val aLosLados = (i > 0 && !muro[k - 1]) || (i < columnas - 1 && !muro[k + 1])
            val alFrente = (j > 0 && !muro[k - columnas]) || (j < filas - 1 && !muro[k + columnas])
            if (muro[k] && (aLosLados || alFrente)) {
                for (b in max(0, j - ALCANCE + 1)..min(filas - 1, j + ALCANCE - 1)) for (a in max(0, i - ALCANCE + 1)..min(columnas - 1, i + ALCANCE - 1)) {
                    val q = b * columnas + a; val d = cerca[abs(b - j) * ALCANCE + abs(a - i)]
                    if (d < m[q]) m[q] = d.toByte()
                }
            }
        }
        for (j in 0 until filas) for (i in 0 until columnas) {
            val k = j * columnas + i
            if (!muro[k]) m[k] = ((m[k].toInt() and 15) or (bultoJunto(n, i, j) shl 4)).toByte()
        }
        return m
    }

    /**
     * Lo más alto que hay en un cuadro o en los de junto, en pasos de [ALTO] y contado desde el suelo de ESE cuadro: el barandal de un tramo
     * que sube se levanta más visto desde abajo. También cuenta la orilla de un tramo o de un descanso sin barandal.
     */
    private fun bultoJunto(n: Int, i: Int, j: Int): Int {
        val x = (i + 0.5f) * P; val z = (j + 0.5f) * P; val y = t.suelo(n, x, z); var alto = 0f
        for (b in max(0, j - 1)..min(filas - 1, j + 1)) for (a in max(0, i - 1)..min(columnas - 1, i + 1)) {
            // Del otro lado de la línea de una escalera ya vale el otro piso.
            val qx = (a + 0.5f) * P; val qz = (b + 0.5f) * P; val p = Nivel3d.cruzar(t, n, x, z, qx, qz)
            if (t.muro(p, qx, qz)) continue
            val h = t.mueble(p, qx, qz); val d = t.suelo(p, qx, qz) - y
            if (h > 0f || d > ORILLA) alto = max(alto, d + h)
        }
        return min(15, ceil(alto / ALTO - 0.01f).toInt())
    }

    private fun en(m: ByteArray, i: Int, j: Int): Int = if (i < 0 || j < 0 || i >= columnas || j >= filas) 0 else m[j * columnas + i].toInt() and 255

    /** Metros hasta el muro más cercano, hasta [MUCHO]; 0 = adentro de uno o fuera del edificio. Cambia parejo de un cuadro al otro. */
    fun holgura(nivel: Int, x: Float, z: Float): Float {
        if (!(x > 0f && z > 0f && x < t.ancho && z < t.fondo)) return 0f
        val m = mapas[nivel.coerceIn(0, mapas.size - 1)]
        val u = x / P - 0.5f; val v = z / P - 0.5f
        val i = floor(u).toInt(); val j = floor(v).toInt(); val fu = u - i; val fv = v - j
        val a = (en(m, i, j) and 15) * (1f - fu) + (en(m, i + 1, j) and 15) * fu
        val b = (en(m, i, j + 1) and 15) * (1f - fu) + (en(m, i + 1, j + 1) and 15) * fu
        return (a + (b - a) * fv) / UNIDAD
    }

    /** Metros que se levanta el mueble que hay en (x, z) o a menos de un cuadro de ahí, redondeados hacia arriba; 0 = no hay. */
    fun bulto(nivel: Int, x: Float, z: Float): Float {
        if (!(x > 0f && z > 0f && x < t.ancho && z < t.fondo)) return 0f
        return (en(mapas[nivel.coerceIn(0, mapas.size - 1)], (x / P).toInt(), (z / P).toInt()) shr 4) * ALTO
    }

    /** Lo más bajo del techo alrededor de un punto: junto a una puerta cuenta su dintel. */
    fun techoBajo(nivel: Int, x: Float, z: Float): Float {
        val a = min(techoJunto(nivel, x, z, -D, -D), techoJunto(nivel, x, z, D, -D)); val b = min(techoJunto(nivel, x, z, -D, D), techoJunto(nivel, x, z, D, D))
        return min(t.techo(nivel, x, z), min(a, b))
    }

    /** Del otro lado de la línea de una escalera el techo es el del otro piso. */
    private fun techoJunto(n: Int, x: Float, z: Float, dx: Float, dz: Float) = t.techo(Nivel3d.cruzar(t, n, x, z, x + dx, z + dz), x + dx, z + dz)

    /** Recorre los cuadros uno por uno con su forma real: muros, muebles hasta su altura, piso y techo. Sirve para saber si dos puntos se ven. */
    override fun libre(ax: Float, ay: Float, az: Float, bx: Float, by: Float, bz: Float): Float {
        val dx = bx - ax; val dy = by - ay; val dz = bz - az
        var n = nivel; var qx = ax; var qz = az; var t0 = 0f
        // En qué fracción del segmento se pasa al siguiente cuadro, en cada eje.
        val px = if (abs(dx) < 1e-6f) FIN else P / abs(dx); val pz = if (abs(dz) < 1e-6f) FIN else P / abs(dz)
        var sx = if (px == FIN) FIN else (if (dx > 0f) (floor(ax / P) + 1f) * P - ax else ax - floor(ax / P) * P) / abs(dx)
        var sz = if (pz == FIN) FIN else (if (dz > 0f) (floor(az / P) + 1f) * P - az else az - floor(az / P) * P) / abs(dz)
        while (true) {
            val t1 = min(1f, min(sx, sz)); val k = (t0 + t1) / 2f; val x = ax + dx * k; val z = az + dz * k
            n = Nivel3d.cruzar(t, n, qx, qz, x, z); qx = x; qz = z
            if (t.muro(n, x, z)) return t0
            val y0 = ay + dy * t0; val y1 = ay + dy * t1
            val bajo = t.suelo(n, x, z) + t.mueble(n, x, z) - TOLERA; val alto = t.techo(n, x, z) + TOLERA
            if (y0 < bajo || y0 > alto) return t0
            if (y1 < bajo) return t0 + (t1 - t0) * (y0 - bajo) / (y0 - y1)
            if (y1 > alto) return t0 + (t1 - t0) * (alto - y0) / (y1 - y0)
            if (t1 >= 1f) return 1f
            if (sx <= sz) sx += px else sz += pz
            t0 = t1
        }
    }

    companion object {
        private const val P = PaqueteInterior.PASO
        private const val UNIDAD = 32f
        private const val LEJOS = 15
        /** Lo más que devuelve [holgura]. */
        const val MUCHO = LEJOS / UNIDAD
        private const val ALTO = 0.2f
        /** Más desnivel que esto entre dos cuadros vecinos ya no es un escalón. */
        private const val ORILLA = 0.25f
        /** Cuadros a la redonda que mide cada orilla de muro: más allá ya es [MUCHO]. */
        private const val ALCANCE = 5
        private const val D = 0.14f
        private const val TOLERA = 0.02f
        private const val FIN = Float.MAX_VALUE
    }
}
