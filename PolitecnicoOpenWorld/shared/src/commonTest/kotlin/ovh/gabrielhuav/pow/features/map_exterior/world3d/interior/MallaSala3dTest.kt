package ovh.gabrielhuav.pow.features.map_exterior.world3d.interior

import ovh.gabrielhuav.pow.features.map_exterior.world3d.BYTES_VERTICE
import ovh.gabrielhuav.pow.features.map_exterior.world3d.Calidad3d
import ovh.gabrielhuav.pow.features.map_exterior.world3d.Capa
import ovh.gabrielhuav.pow.features.map_exterior.world3d.Modelo3d
import ovh.gabrielhuav.pow.features.map_exterior.world3d.Normal3d
import ovh.gabrielhuav.pow.features.map_exterior.world3d.ParteP3d
import kotlin.math.PI
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class MallaSala3dTest {
    /** Una tabla de 1 m a lo ancho con su frente hacia -z: el triángulo de la izquierda es más alto. */
    private fun modelo(nombre: String, triangulos: Int) = Modelo3d(
        nombre, 4,
        floatArrayOf(-0.5f, 0f, -0.2f, 0.5f, 0f, -0.2f, 0.5f, 0.7f, -0.2f, -0.5f, 0.9f, -0.2f),
        FloatArray(8) { 0.5f }, ByteArray(16) { if (it % 4 == 3) 0 else 200.toByte() }, ByteArray(4), IntArray(triangulos * 3) { intArrayOf(0, 1, 2, 0, 2, 3)[it % 6] },
        IntArray(Capa.TOTAL * 2).also { it[1] = triangulos * 3 }, emptyList(), ParteP3d(), 2, FloatArray(12) { if (it % 3 == 2) -1f else 0f },
    )
    private val modelos = mapOf("mesa" to modelo("mesa", 20), "mesa_lejos" to modelo("mesa_lejos", 2), "silla" to modelo("silla", 8))

    private fun paquete(muebles: String) = (PaqueteInterior.leer(EdificioDePrueba.bytes(EdificioDePrueba.encabezado().replace(Regex("\"muebles\":\\[.*?\\]"), "\"muebles\":[$muebles]"))) as LecturaInterior.Listo).paquete

    private val muchos = (0 until 40).joinToString(",") { """{"nivel":${it % 2},"m":"${if (it % 4 < 2) "mesa" else "silla"}","x":${1.5f + (it % 8) * 0.4f},"z":${1.5f + (it / 8)},"rumbo":${it * 0.3f}}""" } + ""","""+"""{"nivel":0,"m":"horno","x":3,"z":3}"""

    @Test
    fun junta_los_muebles_de_cada_cuarto_en_pocas_mallas() {
        val p = paquete(muchos); val m = MallaSala3d.armar(p, LuzSala3d(p.datos), modelos, Calidad3d.ALTA)
        assertEquals(listOf("horno"), m.faltan); assertTrue(m.piezas.size <= 24, "40 muebles en ${m.piezas.size} mallas")
        assertEquals(20 * 20 + 20 * 8, m.deCerca); assertEquals(20 * 2 + 20 * 8, m.deLejos)
        for (q in m.piezas) { assertEquals(q.nivel, q.hasta); assertEquals(if (q.nivel == 0) 0 else 5, q.celda); assertEquals("sala", q.tipo); assertEquals(0, q.malla.capas[1], "la capa del atlas queda vacía"); assertTrue(q.malla.capas[Capa.con(0, 2) * 2 + 1] > 0) }
        // Las dos versiones se turnan justo en el mismo lugar.
        for (q in m.piezas.filter { it.distMin > 0f }) assertTrue(m.piezas.any { it.distMax == q.distMin && it.malla.min.contentEquals(q.malla.min) && it.malla.max.contentEquals(q.malla.max) })
        val mirada = MiradaInterior().apply { celda = 0; celdaCamara = 0; y = 1.6f; z = 4f }
        for (x in listOf(2f, 6f, 9f, 14f)) { mirada.x = x; val v = m.piezas.filter { p.seDibuja(mirada, it) }; val cerca = v.count { it.distMax < 99f }; val lejos = v.count { it.distMin > 0f }; assertEquals(m.piezas.count { it.nivel == 0 && it.distMin > 0f }, cerca + lejos, "en $x") }
        assertTrue(MallaSala3d.armar(p, LuzSala3d(p.datos), modelos, Calidad3d.BAJA).piezas.any { it.distMin == 4f })
    }

    @Test
    fun queda_en_su_lugar_girado_y_alumbrado() {
        for ((rumbo, fx, fz) in listOf(Triple(0f, 0f, -1f), Triple((PI / 2).toFloat(), 1f, 0f), Triple(PI.toFloat(), 0f, 1f))) {
            val p = paquete("""{"nivel":1,"m":"silla","x":3,"z":4,"rumbo":$rumbo,"y":0.5}"""); val m = MallaSala3d.armar(p, LuzSala3d(p.datos), modelos, Calidad3d.ALTA).piezas.single().malla
            fun corto(k: Int, o: Int) = ((m.vertices[k * BYTES_VERTICE + o].toInt() and 255) or (m.vertices[k * BYTES_VERTICE + o + 1].toInt() shl 8))
            val n = FloatArray(3)
            for (k in 0..3) {
                val x = corto(k, 0) * m.escala + m.ox; val z = corto(k, 4) * m.escala + m.oz
                // El frente del modelo es -z: con rumbo 0 sigue viendo a -z y con 90 grados a +x.
                Normal3d.abrir((corto(k, 6) and 0xffff) shr 3, Normal3d.MUNDO, n)
                assertTrue(abs((x - 3f) * n[0] + (z - 4f) * n[2] - 0.2f) < 0.03f, "la tabla está 20 cm al frente: ($x, $z) con normal ${n.toList()}")
                assertTrue(n[0] * fx + n[2] * fz > 0.9f || n[0] * fx + n[2] * fz < -0.9f)
            }
            assertEquals(3.9f, m.min[1], 1e-3f); assertEquals(4.8f, m.max[1], 1e-3f)
            assertTrue((m.vertices[12].toInt() and 255) in 60..220); assertEquals(0, m.vertices[15].toInt(), "sin piso horneado no hay luz de ventana")
        }
    }
}
