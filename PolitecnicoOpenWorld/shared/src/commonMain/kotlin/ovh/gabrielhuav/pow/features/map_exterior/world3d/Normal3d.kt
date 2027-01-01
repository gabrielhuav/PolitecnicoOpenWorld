package ovh.gabrielhuav.pow.features.map_exterior.world3d

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Fórmula con la que alguien pintó la luz en los colores de una malla, según la normal; ver [LuzPs1]. */
typealias LuzPintada = (Float, Float, Float) -> Float

/**
 * La normal de cada vértice, metida en los bits que le sobraban a `w`: así el sol puede moverse sin que el vértice crezca ni
 * cambie el archivo. Se guarda como octaedro (dos números): 6 bits cada uno en el mundo, arriba de los 3 de [Marca3d], y 5 en lo que
 * se mueve, arriba de los 4 del hueso. Los sombreadores la abren con la misma cuenta.
 */
object Normal3d {
    /** Pasos de un lado del octaedro a cada mitad. Son pares en total para que los seis ejes salgan exactos. */
    const val MUNDO = 31
    const val ACTOR = 15

    fun pegar(nx: Float, ny: Float, nz: Float, pasos: Int): Int {
        val l = abs(nx) + abs(ny) + abs(nz)
        if (l < 1e-9f) return pasos + pasos * 2 * (pasos + 1)
        var a = nx / l; var b = nz / l
        if (ny < 0f) { val x = a; a = (1f - abs(b)) * signo(x); b = (1f - abs(x)) * signo(b) }
        return (a * pasos).roundToInt() + pasos + ((b * pasos).roundToInt() + pasos) * 2 * (pasos + 1)
    }

    fun abrir(q: Int, pasos: Int, n: FloatArray) {
        val lado = 2 * (pasos + 1)
        var a = (q % lado - pasos) / pasos.toFloat(); var b = (q / lado - pasos) / pasos.toFloat()
        val y = 1f - abs(a) - abs(b)
        if (y < 0f) { val x = a; a = (1f - abs(b)) * signo(x); b = (1f - abs(x)) * signo(b) }
        val l = sqrt(a * a + y * y + b * b)
        n[0] = a / l; n[1] = y / l; n[2] = b / l
    }

    private fun signo(v: Float) = if (v < 0f) -1f else 1f

    /** `w` de un vértice del mundo: la marca y la normal. */
    fun deMundo(marca: Int, nx: Float, ny: Float, nz: Float): Int = (marca and 7) or (pegar(nx, ny, nz, MUNDO) shl 3)

    /**
     * Normales de una malla indexada, promediadas en los vértices que comparten cara (un tronco o un cofre se ven redondos). [pos]
     * devuelve x, y o z de un vértice. Las hojas de doble cara repiten el triángulo al revés: se queda la primera.
     */
    inline fun calcular(nVertices: Int, nIndices: Int, pos: (Int, Int) -> Float, indice: (Int) -> Int): FloatArray {
        val n = FloatArray(nVertices * 3)
        for (t in 0 until nIndices - 2 step 3) {
            val a = indice(t); val b = indice(t + 1); val c = indice(t + 2)
            val ux = pos(b, 0) - pos(a, 0); val uy = pos(b, 1) - pos(a, 1); val uz = pos(b, 2) - pos(a, 2)
            val vx = pos(c, 0) - pos(a, 0); val vy = pos(c, 1) - pos(a, 1); val vz = pos(c, 2) - pos(a, 2)
            val x = uy * vz - uz * vy; val y = uz * vx - ux * vz; val z = ux * vy - uy * vx
            for (k in 0..2) {
                val o = 3 * (if (k == 0) a else if (k == 1) b else c)
                val punto = n[o] * x + n[o + 1] * y + n[o + 2] * z
                if (punto < 0f && punto * punto > 0.06f * (n[o] * n[o] + n[o + 1] * n[o + 1] + n[o + 2] * n[o + 2]) * (x * x + y * y + z * z)) continue
                n[o] += x; n[o + 1] += y; n[o + 2] += z
            }
        }
        for (o in n.indices step 3) {
            val l = sqrt(n[o] * n[o] + n[o + 1] * n[o + 1] + n[o + 2] * n[o + 2])
            if (l < 1e-12f) { n[o] = 0f; n[o + 1] = 1f; n[o + 2] = 0f } else { n[o] /= l; n[o + 1] /= l; n[o + 2] /= l }
        }
        return n
    }
}

/** Qué ventanas están prendidas de noche. Siempre las mismas: el sorteo sale del lugar y no de la partida. */
object Ventanas3d {
    /** De cada cien: con luz cálida, y además con luz blanca de tele o de tubo. */
    private const val CALIDAS = 30
    private const val FRIAS = 9

    /** Marca para la ventana que está en (x, y, z). Las plantas bajas se prenden un poco más: son locales. */
    fun marca(x: Float, y: Float, z: Float): Int {
        val m = Azar((celda(x) * 73_856_093L) xor (celda(y * 1.3f) * 19_349_663L) xor (celda(z) * 83_492_791L)).n(100)
        val calidas = if (y < 2.6f) CALIDAS + 12 else CALIDAS
        return if (m < calidas) Marca3d.VENTANA else if (m < calidas + FRIAS) Marca3d.VENTANA_FRIA else Marca3d.VENTANA_APAGADA
    }

    private fun celda(v: Float): Long = floor(v / 3.1f).toLong()
}

/**
 * Le quita a una malla de un archivo la luz con la que viene pintada y le guarda la normal, en los mismos bytes. Se hace una sola vez,
 * al cargar y en segundo plano: los archivos no cambian de formato.
 */
internal class Sello3d(private val b: ByteArray) {
    private fun corto(o: Int): Int = ((b[o].toInt() and 255) or (b[o + 1].toInt() shl 8)).toShort().toInt()
    private fun entero(o: Int): Int = (b[o].toInt() and 255) or ((b[o + 1].toInt() and 255) shl 8)
    private fun poner(o: Int, v: Int) { b[o] = v.toByte(); b[o + 1] = (v shr 8).toByte() }
    private fun color(o: Int, k: Float) {
        for (i in 12..14) b[o + i] = ((b[o + i].toInt() and 255) * k).roundToInt().coerceIn(0, 255).toByte()
    }

    private fun normales(v: Int, nv: Int, i: Int, ni: Int): FloatArray =
        Normal3d.calcular(nv, ni, { k, eje -> corto(v + k * BYTES_VERTICE + eje * 2).toFloat() }, { entero(i + it * 2) })

    /** Una zona de un campus. [base] = dónde empieza el bloque binario. */
    fun zona(p: ParteP3d, base: Int) {
        val v = base + p.v; val i = base + p.i
        val n = normales(v, p.nv, i, p.ni)
        ventanas(p, v, i)
        for (k in 0 until p.nv) {
            val o = v + k * BYTES_VERTICE; val x = n[k * 3]; val y = n[k * 3 + 1]; val z = n[k * 3 + 2]
            val w = entero(o + 6) and 7
            if (w != Marca3d.ENCENDIDO) color(o, 1f / LuzPs1.cara(x, y, z))
            poner(o + 6, Normal3d.deMundo(w, x, y, z))
        }
    }

    /** Cada triángulo con ventana prende o apaga sus tres vértices según dónde está; manda el primero que llega a un vértice. */
    fun ventanas(p: ParteP3d, v: Int, i: Int) {
        val hecho = BooleanArray(p.nv)
        for (t in 0 until p.ni - 2 step 3) {
            val q = IntArray(3) { entero(i + (t + it) * 2) }
            if (q.any { hecho[it] || entero(v + it * BYTES_VERTICE + 6) and 7 != Marca3d.VENTANA }) continue
            fun medio(eje: Int) = q.sumOf { corto(v + it * BYTES_VERTICE + eje * 2) } / 3f * p.escala
            val m = Ventanas3d.marca(p.x + medio(0), medio(1), p.z + medio(2))
            // Arriba de los 3 bits de la marca puede venir ya la normal.
            for (k in q) { val o = v + k * BYTES_VERTICE + 6; poner(o, (entero(o) and 7.inv()) or m); hecho[k] = true }
        }
    }

    /**
     * El piso de un campus trae pintada la sombra de un sol que no se mueve: se le deja solo una parte, porque la de verdad se dibuja
     * encima. Cada textura del piso se compara con su vértice más claro; el color liso no dice nada y se queda igual.
     */
    fun pisos(partes: List<ParteP3d>, base: Int) {
        val claro = HashMap<Int, Int>()
        for (vuelta in 0..1) for (p in partes) {
            val hecho = BooleanArray(p.nv)
            for (c in intArrayOf(Capa.SUELO, Capa.MARCAS)) {
                val r = p.capas.getOrNull(c) ?: continue
                for (t in r[0] until r[0] + r[1]) {
                    val k = entero(base + p.i + t * 2); val o = base + p.v + k * BYTES_VERTICE
                    if (hecho[k]) continue
                    hecho[k] = true
                    val celda = (entero(o + 8) shr 12) + (entero(o + 10) shr 13) * 16
                    if (celda == LISO) continue
                    val l = max(b[o + 12].toInt() and 255, max(b[o + 13].toInt() and 255, b[o + 14].toInt() and 255))
                    if (vuelta == 0) { claro[celda] = max(l, claro[celda] ?: 0); continue }
                    val f = l / max(1, claro[celda] ?: l).toFloat()
                    if (f in 0.05f..1f) color(o, (f + (1f - f) * ACLARA) / f)
                }
            }
        }
    }

    /** Un modelo que se mueve: hueso en los 4 bits bajos de `w`, normal arriba y qué tanto refleja en el alfa del color. */
    fun actor(p: ParteP3d, base: Int, pintada: LuzPintada) {
        val v = base + p.v
        val n = normales(v, p.nv, base + p.i, p.ni)
        val coche = p.huesos.size >= HUESOS_COCHE
        for (k in 0 until p.nv) {
            val o = v + k * BYTES_VERTICE; val x = n[k * 3]; val y = n[k * 3 + 1]; val z = n[k * 3 + 2]
            val hueso = entero(o + 6) and 15
            // Los focos y las torretas traen su propia luz.
            if (!coche || hueso < 4) color(o, 1f / pintada(x, y, z))
            b[o + 15] = if (coche) brillo(o, hueso).toByte() else 0
            poner(o + 6, hueso or (Normal3d.pegar(x, y, z, Normal3d.ACTOR) shl 4))
        }
    }

    /** La lámina pintada refleja un poco y los cristales (azulados, sin pintura) mucho. */
    private fun brillo(o: Int, hueso: Int): Int {
        if (hueso == 1) return 70
        val r = b[o + 12].toInt() and 255; val g = b[o + 13].toInt() and 255; val a = b[o + 14].toInt() and 255
        return if (hueso == 0 && a > r + 9 && g > r + 3) 220 else 0
    }

    private companion object {
        const val HUESOS_COCHE = 8
        const val ACLARA = 0.7f
        val LISO = (Celda.liso.u0 * 16f).toInt() + (Celda.liso.v0 * 8f).toInt() * 16
    }
}
