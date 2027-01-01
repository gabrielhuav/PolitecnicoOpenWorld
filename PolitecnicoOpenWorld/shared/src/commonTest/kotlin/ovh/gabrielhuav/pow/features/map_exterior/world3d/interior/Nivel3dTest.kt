package ovh.gabrielhuav.pow.features.map_exterior.world3d.interior

import ovh.gabrielhuav.pow.features.map_exterior.world3d.interior.SalaDePrueba.Companion.bordes
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class Nivel3dTest {
    private val edificio = (PaqueteInterior.leer(EdificioDePrueba.bytes()) as LecturaInterior.Listo).paquete

    /** Camina la ruta a [v] m/s. Devuelve el cambio de altura más grande entre dos cuadros y revisa que los pies vayan sobre el piso. */
    private fun caminar(t: TerrenoInterior, p: Nivel3d, v: Float, ruta: List<Pair<Float, Float>>, hundido: Float = 0.11f): Float {
        val dt = 1f / 60f; var mayor = 0f
        for ((mx, mz) in ruta) while (hypot(mx - p.x, mz - p.z) > 1e-3f) {
            val d = hypot(mx - p.x, mz - p.z); val k = minOf(1f, v * dt / d); val y = p.y; val x = p.x + (mx - p.x) * k; val z = p.z + (mz - p.z) * k
            val n = Nivel3d.cruzar(t, p.nivel, p.x, p.z, x, z)
            assertFalse(t.bloquea(n, x, z), "no cabe en ($x, $z) del piso $n")
            assertEquals(n != p.nivel, p.mover(x, z, dt)); assertEquals(n, p.nivel)
            mayor = max(mayor, abs(p.y - y))
            assertTrue(abs(p.y - t.suelo(p.nivel, x, z)) < hundido, "los pies en ${p.y} y el piso en ${t.suelo(p.nivel, x, z)}, en ($x, $z)")
        }
        return mayor
    }

    private val sube = listOf(4.625f to 6f, 4.625f to 1.6f, 6f to 1.6f, 6f to 6f)

    @Test
    fun sube_y_baja_tres_pisos_con_altura_continua() {
        val t = SalaDePrueba.cuatroPisos()
        for (v in listOf(1.9f, 3.5f)) {
            val p = Nivel3d(t).apply { poner(0, 4.625f, 6f) }; var mayor = 0f
            repeat(3) { k -> mayor = max(mayor, caminar(t, p, v, sube)); assertEquals(k + 1, p.nivel); assertEquals((k + 1) * 3.4f, p.y, 0.02f) }
            repeat(3) { k -> mayor = max(mayor, caminar(t, p, v, sube.reversed())); assertEquals(2 - k, p.nivel); assertEquals((2 - k) * 3.4f, p.y, 0.02f) }
            // Un escalón mide 17 cm y a este paso se sube en varios cuadros.
            assertTrue(mayor < 0.06f, "a $v m/s brincó $mayor m en un cuadro")
        }
        val p = Nivel3d(edificio).apply { poner(0, 8.1f, 6f) }
        val mayor = max(caminar(edificio, p, 3.5f, listOf(8.1f to 1.6f, 9.5f to 1.6f, 9.5f to 6f)), caminar(edificio, p, 3.5f, listOf(9.5f to 1.6f, 8.1f to 1.6f, 8.1f to 6f)))
        assertEquals(0, p.nivel); assertTrue(mayor < 0.06f, "en el paquete de prueba brincó $mayor")
    }

    @Test
    fun los_pasos_del_juego_tambien_suben_los_tres_pisos() {
        // El motor de cuartos camina 13 px cada 33 ms: 11.6 cm de un salto.
        val t = SalaDePrueba.cuatroPisos(); var n = 0; var x = 4.625f; var z = 6f; var y = 0f; val paso = 13f / 112f
        repeat(3) {
            for ((mx, mz) in sube) while (hypot(mx - x, mz - z) > 1e-3f) {
                val d = hypot(mx - x, mz - z); val k = minOf(1f, paso / d); val bx = x + (mx - x) * k; val bz = z + (mz - z) * k
                n = Nivel3d.cruzar(t, n, x, z, bx, bz); x = bx; z = bz
                assertTrue(abs(t.suelo(n, x, z) - y) < 0.18f, "de $y a ${t.suelo(n, x, z)}"); y = t.suelo(n, x, z)
            }
        }
        assertEquals(3, n); assertEquals(10.2f, y, 1e-3f)
    }

    @Test
    fun ir_y_venir_sobre_la_linea_del_descanso_no_mueve_la_altura() {
        for (t in listOf(edificio, SalaDePrueba.cuatroPisos())) {
            val e = t.escaleras[0]; val linea = e.cambio[0]; val p = Nivel3d(t).apply { poner(e.de, linea - 0.2f, 1.6f) }; val r = Random(3)
            repeat(600) {
                // Con pasos grandes, chicos, en diagonal y quedándose justo en la línea.
                val x = when (it % 5) { 0 -> linea; 1 -> linea + 0.001f; 2 -> linea - 0.001f; else -> linea + (r.nextFloat() - 0.5f) * 0.5f }
                p.mover(x, 1.4f + r.nextFloat() * 0.5f, 1f / 60f)
                assertEquals(1.7f, p.y, 0.011f); assertEquals(if (e.lado(p.x, p.z) > 0f) e.a else e.de, p.nivel, "en x = ${p.x}")
            }
        }
    }

    @Test
    fun en_los_pisos_de_en_medio_cada_mitad_del_descanso_lleva_a_su_piso() {
        val t = SalaDePrueba.cuatroPisos(); val i = 5f; val d = 5.6f
        assertEquals(2, Nivel3d.cruzar(t, 1, i, 1.5f, d, 1.5f)); assertEquals(0, Nivel3d.cruzar(t, 1, d, 1.5f, i, 1.5f))
        assertEquals(1, Nivel3d.cruzar(t, 1, i, 1.5f, i + 0.1f, 1.5f)); assertEquals(0, Nivel3d.cruzar(t, 0, d, 1.5f, i, 1.5f), "desde abajo no se baja más")
        assertEquals(1, Nivel3d.cruzar(t, 1, i, 4f, d, 4f), "sobre el barandal no hay línea")
    }

    @Test
    fun un_escalon_suelto_se_sube_en_varios_cuadros() {
        val t = SalaDePrueba(6f, 3f, listOf(0f to 3f)).bordes(0).suelo(0, 3f, 0f, 6f, 3f) { _, _ -> 0.17f }.cerrar(); val p = Nivel3d(t).apply { poner(0, 2f, 1.5f) }
        // Al pisarlo los pies van atrasados lo que mide el escalón; 30 cm después ya van encima.
        assertTrue(caminar(SinTope(t), p, 1.9f, listOf(3.3f to 1.5f), hundido = 0.171f) < 0.08f); assertEquals(0.17f, p.y, 0.02f)
        assertTrue(caminar(SinTope(t), p, 1.9f, listOf(4.5f to 1.5f), hundido = 0.02f) < 0.01f); assertEquals(0.17f, p.y, 0.001f)
    }

    private class SinTope(t: TerrenoInterior) : TerrenoInterior by t

    @Test
    fun si_el_punto_no_cabe_aparece_en_el_mas_cercano_del_mismo_cuarto() {
        val t = SalaDePrueba.pasillo()
        val p = assertNotNull(Nivel3d.libreCerca(t, 0, 4.9f, 1.2f), "pegado al muro"); assertTrue(p.x < 5f && !t.bloquea(0, p.x, p.z)); assertTrue(hypot(p.x - 4.9f, p.z - 1.2f) < 0.3f)
        val q = assertNotNull(Nivel3d.libreCerca(t, 0, 4.8f, 4.5f), "dentro del librero"); assertTrue(q.x < 4.5f && !t.bloquea(0, q.x, q.z), "el pasillo queda más cerca pero hay un muro: salió en ${q.x}")
        val m = assertNotNull(Nivel3d.libreCerca(t, 0, 5.06f, 1f), "dentro del muro"); assertTrue(!t.bloquea(0, m.x, m.z) && hypot(m.x - 5.06f, m.z - 1f) < 0.5f)
        assertEquals(PuntoInterior(3.5f, 3.5f), Nivel3d.libreCerca(t, 0, 3.5f, 3.5f), "donde cabe no se mueve")
        assertNull(Nivel3d.libreCerca(t, 0, 4.8f, 4.5f, 0.3f)); assertNull(Nivel3d.libreCerca(SalaDePrueba.cuarto(0.5f, 0.5f, 3f).cerrar(), 0, 0.3f, 0.3f))
    }
}
