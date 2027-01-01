package ovh.gabrielhuav.pow.features.map_exterior.world3d

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import ovh.gabrielhuav.pow.data.json.PowJson

// Lector del formato P3D1 que escriben las herramientas de `tools/mundo3d` (p3d.mjs):
// 'P3D1' + u32 largo del JSON + JSON + bloque binario (vértices de 16 bytes e índices u16, little endian).
// 'P3D2' es lo mismo con cada malla guardada por diferencias: comprimido pesa la mitad y se deshace aquí, una vez al leer.

@Serializable
data class HuesoP3d(val p: List<Float> = listOf(0f, 0f, 0f), val padre: Int = -1)

/** Un modelo del kit o una zona del mundo dentro del paquete. `v` e `i` son posiciones en el bloque binario. */
@Serializable
data class ParteP3d(
    val n: String = "",
    val x: Float = 0f, val z: Float = 0f,
    val escala: Float = 0.01f,
    val v: Int = 0, val nv: Int = 0, val i: Int = 0, val ni: Int = 0,
    val capas: List<List<Int>> = emptyList(),
    val min: List<Float> = listOf(0f, 0f, 0f), val max: List<Float> = listOf(0f, 0f, 0f),
    val huesos: List<HuesoP3d> = emptyList(),
    val largo: Float = 0f, val ancho: Float = 0f, val alto: Float = 0f,
    val asiento: List<Float> = emptyList(),
    val pintable: Boolean = true,
    val mochila: Boolean = false,
)

@Serializable
data class ColisionP3d(val h: Float = 3f, val p: List<Float> = emptyList())

@Serializable
data class LugarP3d(val n: String = "", val x: Float = 0f, val z: Float = 0f, val r: Float = 20f, val tipo: String = "")

/** Entrada de un edificio del campus: punto que se pisa junto a su pared y tamaño del edificio en metros. */
@Serializable
data class PuertaP3d(val n: String = "", val x: Float = 0f, val z: Float = 0f, val ancho: Float = 12f, val fondo: Float = 10f)

@Serializable
data class PuntoP3d(val x: Float = 0f, val z: Float = 0f, val yaw: Float = 0f)

/** Rejilla de altura del suelo que se puede pisar: y = y0 + k * byte. */
@Serializable
data class AlturasP3d(
    val x0: Float = 0f, val z0: Float = 0f, val paso: Float = 1f, val ancho: Int = 0, val alto: Int = 0,
    val v: Int = 0, val y0: Float = -4f, val k: Float = 0.1f,
)

@Serializable
data class CabeceraP3d(
    val tipo: String = "",
    val nombre: String = "",
    val id: String = "",
    val lat0: Double = 0.0, val lon0: Double = 0.0,
    val zonas: List<ParteP3d> = emptyList(),
    val modelos: List<ParteP3d> = emptyList(),
    val perimetro: List<Float> = emptyList(),
    val colisiones: List<ColisionP3d> = emptyList(),
    val muros: List<List<Float>> = emptyList(),
    val arboles: List<List<Float>> = emptyList(),
    val faroles: List<List<Float>> = emptyList(),
    val lugares: List<LugarP3d> = emptyList(),
    val accesos: List<LugarP3d> = emptyList(),
    val puertas: List<PuertaP3d> = emptyList(),
    val cajones: List<PuntoP3d> = emptyList(),
    val aparicion: PuntoP3d? = null,
    val alturas: AlturasP3d? = null,
    /** Imagen propia del campus. Si la trae, sus vértices ya llevan la normal y sus colores no tienen luz pintada (importador de Salones). */
    val hoja: String = "",
    /** Lo que las herramientas agreguen y el juego no use. */
    val notas: JsonElement? = null,
)

/** Modelo del kit (coche, objeto o personaje) en metros. `w` = hueso. Los colores ya vienen sin luz pintada: la pone el sol de la hora con [nor]. */
class Modelo3d(
    val nombre: String, val nVertices: Int, val pos: FloatArray, val uv: FloatArray, val col: ByteArray, val w: ByteArray,
    val indices: IntArray, val capas: IntArray, val huesos: List<HuesoP3d>, val parte: ParteP3d,
    /** 0 = atlas (kit.p3d), 2 = objetos (objetos.p3d); ver [Celda.textura]. */
    val textura: Int = 0,
    /** Hacia dónde mira cada vértice: x, y, z. Sin ella, hacia arriba. */
    val nor: FloatArray? = null,
)

class PaqueteP3d(val cabecera: CabeceraP3d, val bytes: ByteArray, val base: Int) {
    /** Los vértices ya traen su normal y ya no traen luz pintada. */
    var sellado = false
        private set

    /**
     * Deja un campus listo para el sol que se mueve (ver [Sello3d]). Cambia los bytes en su lugar: en segundo plano, antes de que el
     * renderer los suba. Repetirlo no hace nada.
     */
    fun sellarMundo(): PaqueteP3d {
        if (sellado) return this
        val s = Sello3d(bytes)
        if (cabecera.hoja.isNotEmpty()) {
            cabecera.zonas.forEach { s.ventanas(it, base + it.v, base + it.i) }
        } else {
            cabecera.zonas.forEach { s.zona(it, base) }
            s.pisos(cabecera.zonas, base)
        }
        sellado = true
        return this
    }

    /** Lo mismo para lo que se mueve. Antes hay que haber sacado los [modelo] que se copian a la ciudad. */
    fun sellarActores(pintada: LuzPintada): PaqueteP3d {
        if (sellado) return this
        val s = Sello3d(bytes)
        cabecera.modelos.forEach { s.actor(it, base, pintada) }
        sellado = true
        return this
    }

    private fun corto(o: Int): Int = ((bytes[o].toInt() and 255) or (bytes[o + 1].toInt() shl 8)).toShort().toInt()
    private fun cortoSinSigno(o: Int): Int = (bytes[o].toInt() and 255) or ((bytes[o + 1].toInt() and 255) shl 8)

    /** Malla lista para la tarjeta gráfica, sin copiar bytes. [dx], [dz] = corrimiento del paquete al origen del mundo. */
    fun malla(p: ParteP3d, dx: Float = 0f, dz: Float = 0f): MallaLista {
        val capas = IntArray(Capa.TOTAL * 2)
        p.capas.forEachIndexed { i, c -> if (i < Capa.TOTAL && c.size >= 2) { capas[i * 2] = c[0]; capas[i * 2 + 1] = c[1] } }
        return MallaLista(
            p.x + dx, p.z + dz, p.escala, bytes, base + p.v, p.nv, bytes, base + p.i, p.ni, capas,
            floatArrayOf(p.min[0] + dx, p.min[1], p.min[2] + dz), floatArrayOf(p.max[0] + dx, p.max[1], p.max[2] + dz),
        )
    }

    fun modelo(nombre: String): Modelo3d? = cabecera.modelos.firstOrNull { it.n == nombre }?.let(::modelo)

    fun modelo(p: ParteP3d, textura: Int = 0): Modelo3d {
        check(!sellado) { "los modelos se sacan antes de sellar el paquete" }
        val pos = FloatArray(p.nv * 3); val uv = FloatArray(p.nv * 2); val col = ByteArray(p.nv * 4); val w = ByteArray(p.nv)
        for (k in 0 until p.nv) {
            val o = base + p.v + k * BYTES_VERTICE
            pos[k * 3] = corto(o) * p.escala; pos[k * 3 + 1] = corto(o + 2) * p.escala; pos[k * 3 + 2] = corto(o + 4) * p.escala
            w[k] = corto(o + 6).toByte()
            uv[k * 2] = cortoSinSigno(o + 8) / 65535f; uv[k * 2 + 1] = cortoSinSigno(o + 10) / 65535f
            for (j in 0..3) col[k * 4 + j] = bytes[o + 12 + j]
        }
        val idx = IntArray(p.ni) { cortoSinSigno(base + p.i + it * 2) }
        val nor = Normal3d.calcular(p.nv, p.ni, { k, eje -> pos[k * 3 + eje] }, { idx[it] })
        for (k in 0 until p.nv) {
            if (w[k].toInt() == Marca3d.ENCENDIDO) continue
            val luz = if (textura == Celda.letrero_liso.textura) LuzPs1.LETRERO else LuzPs1.objeto(nor[k * 3], nor[k * 3 + 1], nor[k * 3 + 2])
            for (j in 0..2) col[k * 4 + j] = ((col[k * 4 + j].toInt() and 255) / luz).toInt().coerceIn(0, 255).toByte()
        }
        val capas = IntArray(Capa.TOTAL * 2)
        p.capas.forEachIndexed { i, c -> if (i < Capa.TOTAL && c.size >= 2) { capas[i * 2] = c[0]; capas[i * 2 + 1] = c[1] } }
        return Modelo3d(p.n, p.nv, pos, uv, col, w, idx, capas, p.huesos, p, textura, nor)
    }

    /** Altura del suelo en coordenadas del paquete; `null` fuera de la rejilla. */
    fun alturaEn(x: Float, z: Float): Float? {
        val a = cabecera.alturas ?: return null
        val i = ((x - a.x0) / a.paso).toInt(); val j = ((z - a.z0) / a.paso).toInt()
        if (x < a.x0 || z < a.z0 || i >= a.ancho || j >= a.alto) return null
        val o = base + a.v + j * a.ancho + i
        return if (o < bytes.size) a.y0 + a.k * (bytes[o].toInt() and 255) else null
    }

    companion object {
        private fun cabe(desde: Int, largo: Int, total: Int) = desde >= 0 && largo >= 0 && desde + largo <= total

        /** `null` si los bytes no son un P3D1 o P3D2 completo. Un P3D2 se descifra sobre [b] y queda marcado como P3D1. */
        fun leer(b: ByteArray): PaqueteP3d? {
            val marca = if (b.size < 8) "" else b.decodeToString(0, 4)
            if (marca != "P3D1" && marca != "P3D2") return null
            val n = (b[4].toInt() and 255) or ((b[5].toInt() and 255) shl 8) or ((b[6].toInt() and 255) shl 16) or ((b[7].toInt() and 255) shl 24)
            if (n <= 0 || 8 + n > b.size) return null
            return try {
                val cabecera = PowJson.decodeFromString(CabeceraP3d.serializer(), b.decodeToString(8, 8 + n))
                if (marca == "P3D2") {
                    val base = 8 + n; val partes = cabecera.zonas + cabecera.modelos
                    if (partes.any { !cabe(it.v, it.nv * BYTES_VERTICE, b.size - base) || !cabe(it.i, it.ni * 2, b.size - base) }) return null
                    partes.forEach { descifrar(b, base + it.v, it.nv, base + it.i, it.ni) }
                    b[3] = '1'.code.toByte()
                }
                PaqueteP3d(cabecera, b, 8 + n)
            } catch (e: IllegalArgumentException) {
                null // SerializationException hereda de esta: cabecera dañada = sin paquete
            }
        }
    }
}
