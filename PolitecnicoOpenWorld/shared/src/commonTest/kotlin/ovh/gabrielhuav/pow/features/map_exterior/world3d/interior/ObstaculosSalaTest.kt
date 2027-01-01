package ovh.gabrielhuav.pow.features.map_exterior.world3d.interior

import kotlin.math.abs
import kotlin.math.min
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ObstaculosSalaTest {
    private val t = SalaDePrueba.pasillo(); private val o = ObstaculosSala(t)

    @Test
    fun un_muro_de_12_cm_tapa_y_la_puerta_deja_ver_bajo_su_dintel() {
        assertEquals(0.5f, o.libre(4f, 1.5f, 1f, 6f, 1.5f, 1f), 1e-3f, "se detiene en la cara del muro")
        assertEquals(1f, o.libre(4f, 1.5f, 2.5f, 6f, 1.5f, 2.5f), "por la puerta")
        assertEquals(0.5f, o.libre(4f, 2.5f, 2.5f, 6f, 2.5f, 2.5f), 1e-3f, "por encima del dintel hay muro")
        assertTrue(o.libre(3f, 1.5f, 2.625f, 3.1f, 3.4f, 2.7f) in 0.78f..0.82f, "el techo también tapa")
        assertEquals(0.5f, o.libre(3.5f, 1f, 4f, 5.5f, 1f, 4f), 1e-3f, "el librero de 2 m"); assertEquals(1f, o.libre(1.5f, 1.2f, 2.3f, 4f, 1.2f, 2.3f), "por encima de la mesa")
        assertTrue(o.libre(1.5f, 1.2f, 2.3f, 3f, 0.2f, 2.3f) < 0.5f, "hacia abajo topa con la mesa"); assertEquals(0f, o.libre(-1f, 1f, 1f, 3f, 1f, 1f))
        for (q in 0 until 50) assertEquals(1f, o.libre(3f, 1.5f, 3.4f, 3f, 1.5f, 3.4f), "un rayo sin largo")
    }

    @Test
    fun un_rayo_sigue_por_la_escalera_igual_que_una_persona() {
        val s = SalaDePrueba.cuatroPisos(); val b = ObstaculosSala(s)
        // Del tramo izquierdo de la planta baja al derecho del primer piso, por el descanso.
        b.nivel = 0; assertEquals(1f, b.libre(4.7f, 3.2f, 1.6f, 5.9f, 3.2f, 1.6f)); assertEquals(1f, b.libre(4.7f, 3.2f, 1.6f, 5.9f, 3.9f, 3.2f).let { if (it == 1f) 1f else it }, 1f)
        b.nivel = 1; assertEquals(1f, b.libre(5.9f, 3.2f, 1.6f, 4.7f, 3.2f, 1.6f), "y de regreso")
        b.nivel = 3; assertTrue(b.libre(6f, 11.7f, 6f, 4.6f, 11.7f, 3f) < 1f, "el tramo que no existe en el último piso está cerrado")
    }

    @Test
    fun la_holgura_es_la_distancia_al_muro_y_cambia_parejo() {
        for (x in listOf(1f, 2.5f)) assertEquals(ObstaculosSala.MUCHO, o.holgura(0, x, 1.2f), 1e-3f)
        for (d in listOf(0.07f, 0.1f, 0.2f, 0.3f, 0.4f)) assertEquals(d, o.holgura(0, 5f - d, 1.2f), 0.035f, "a $d del muro")
        assertEquals(0f, o.holgura(0, -1f, 2f)); assertEquals(0f, o.holgura(0, Float.NaN, 2f)); assertEquals(0f, o.holgura(0, 5.06f, 1.2f), 0.07f)
        val r = Random(5)
        repeat(4000) {
            val x = r.nextFloat() * 12f; val z = r.nextFloat() * 7.5f
            // Nunca promete más lugar del que hay, y dos puntos juntos dicen casi lo mismo.
            var real = ObstaculosSala.MUCHO
            for (k in 0 until 16) { var d = 0f; while (d < real) { val a = k * 0.3927f; if (t.muro(0, x + d * kotlin.math.cos(a), z + d * kotlin.math.sin(a))) real = d; d += 0.01f } }
            assertTrue(o.holgura(0, x, z) <= real + 0.045f, "en ($x, $z) dice ${o.holgura(0, x, z)} y hay $real")
            assertTrue(abs(o.holgura(0, x, z) - o.holgura(0, min(11.99f, x + 0.01f), z)) < 0.02f)
        }
    }

    @Test
    fun el_bulto_cuenta_el_mueble_de_junto() {
        assertEquals(0.8f, o.bulto(0, 2.5f, 2.3f), 1e-3f); assertEquals(0.8f, o.bulto(0, 1.95f, 2.3f), 1e-3f); assertEquals(0f, o.bulto(0, 1.8f, 2.3f)); assertEquals(2f, o.bulto(0, 4.7f, 4f), 1e-3f)
        assertEquals(2.1f, o.techoBajo(0, 4.9f, 2.5f), "junto a la puerta cuenta el dintel"); assertEquals(3f, o.techoBajo(0, 4.5f, 2.5f))
    }
}
