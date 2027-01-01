package ovh.gabrielhuav.pow.features.map_exterior.world3d.interior

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import ovh.gabrielhuav.pow.features.map_exterior.world3d.Calidad3d
import ovh.gabrielhuav.pow.features.map_exterior.world3d.PaqueteP3d
import java.io.File
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.hypot

/** Abre los interiores que van en la app, con el lector del juego, y sube las escaleras del Edificio 4 con su misma regla de pisos. */
class InterioresRealesTest {
    private val carpeta = File("src/main/assets/WORLD3D/interiores")
    private fun abrir(id: String): PaqueteInterior = when (val l = PaqueteInterior.leer(File(carpeta, "$id.p3d").readBytes())) {
        is LecturaInterior.Listo -> l.paquete
        is LecturaInterior.Rechazado -> throw AssertionError("$id: ${l.motivo}")
    }
    private val edificio4 by lazy { abrir("escom_4") }
    private val biblioteca by lazy { abrir("uam_azc_I") }

    @Test
    fun los_dos_paquetes_abren_y_se_puede_estar_en_sus_entradas() {
        assertEquals(3, edificio4.nNiveles); assertEquals(1, biblioteca.nNiveles)
        for (p in listOf(edificio4, biblioteca)) {
            p.datos.niveles.forEachIndexed { k, n -> assertFalse("${p.id} ${n.corto}: la entrada está tapada", p.bloquea(k, n.entrada.x, n.entrada.z)) }
            for (q in p.datos.puertas) assertFalse("${p.id} ${q.id}: la llegada está tapada", p.bloquea(q.nivel, q.llegada.x, q.llegada.z))
            assertTrue(p.piezas.isNotEmpty())
            for (t in p.datos.texturas) assertTrue("falta la textura $t", File("src/main/assets/WORLD3D", t).exists())
        }
    }

    @Test
    fun el_salon_2009_esta_en_la_planta_baja_y_cada_letrero_es_unico() {
        assertTrue(edificio4.datos.lugares.any { it.nivel == 0 && it.letrero == "Salón 2009" })
        for (p in listOf(edificio4, biblioteca)) { val l = p.datos.lugares.map { it.nivel to it.letrero }; assertEquals(l.size, l.toSet().size) }
    }

    @Test
    fun todos_los_muebles_vienen_en_el_kit() {
        val kit = PaqueteP3d.leer(File(carpeta, "muebles.p3d").readBytes()); assertNotNull(kit)
        val modelos = MallaSala3d.modelos(kit!!, 2)
        for (p in listOf(edificio4, biblioteca)) {
            val m = MallaSala3d.armar(p, LuzSala3d(p.datos), modelos, Calidad3d.BAJA)
            assertEquals(p.id, emptyList<String>(), m.faltan); assertTrue(m.piezas.isNotEmpty())
        }
    }

    @Test
    fun se_sube_del_patio_al_segundo_piso_y_se_baja_sin_brincos() {
        val e = edificio4.escaleras; assertEquals(2, e.size)
        val c = e[0].caja; val medio = (c[0] + c[2]) / 2; val izq = (c[0] + medio) / 2; val der = (c[2] + medio) / 2; val boca = c[3] + 0.8f; val fondo = (e[0].cambio[1] + e[0].cambio[3]) / 2
        val vuelta = listOf(izq to boca, izq to fondo, der to fondo, der to boca)
        val n = Nivel3d(edificio4); val p = edificio4.datos.puertas[0].llegada; n.poner(0, p.x, p.z)
        andar(n, vuelta); assertEquals(1, n.nivel); andar(n, vuelta); assertEquals(2, n.nivel); assertEquals(edificio4.datos.niveles[2].y, n.y, 0.06f)
        andar(n, vuelta.reversed()); assertEquals(1, n.nivel); andar(n, vuelta.reversed()); assertEquals(0, n.nivel); assertEquals(0f, n.y, 0.06f)
    }

    private fun andar(n: Nivel3d, puntos: List<Pair<Float, Float>>) {
        for ((x, z) in puntos) {
            val ax = n.x; val az = n.z; val pasos = ceil(hypot(x - ax, z - az) / 0.117f).toInt()
            for (i in 1..pasos) {
                val y = n.y; n.mover(ax + (x - ax) * i / pasos, az + (z - az) * i / pasos, 0.033f)
                assertFalse("bloqueado en piso ${n.nivel} (${n.x}, ${n.z})", edificio4.bloquea(n.nivel, n.x, n.z))
                assertTrue("brinco de ${n.y - y} m en piso ${n.nivel} (${n.x}, ${n.z})", abs(n.y - y) < 0.18f)
            }
        }
    }

    @Test
    fun desde_un_salon_se_ve_el_corredor_pero_no_el_salon_de_la_otra_punta() {
        fun celda(nombre: String): Int { val l = edificio4.datos.lugares.first { it.letrero == nombre }; return edificio4.celdaEn(l.nivel, (l.p[0] + l.p[2]) / 2, (l.p[1] + l.p[5]) / 2) }
        val a = celda("Salón 2008"); val b = celda("Salón 2012"); assertTrue(a >= 0 && b >= 0 && a != b)
        assertFalse(edificio4.seVe(a, b)); val p = edificio4.datos.puertas[0].llegada
        assertTrue(edificio4.datos.celdas.indices.any { it != a && edificio4.seVe(a, it) }); assertTrue(edificio4.celdaEn(0, p.x, p.z) >= 0)
    }
}
