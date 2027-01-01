package ovh.gabrielhuav.pow.features.map_exterior.world3d

import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Postes, árboles y puestos: quién choca con ellos, quién los rodea y que nadie se quede atorado. */
class CalleVivaTest {
    private fun con(vararg b: Bulto3d) = Bultos3d().also { l -> b.forEach(l::agregar) }

    @Test
    fun un_poste_detiene_a_quien_camina_hacia_el_pero_no_a_quien_pasa_de_lado() {
        val b = con(Bulto3d(0f, 0f, 0.15f))
        assertTrue(b.topa(0f, 0.6f, 0f, 0.35f, 0.26f))
        assertFalse(b.topa(0.6f, 0.6f, 0.6f, 0.35f, 0.26f))
    }

    @Test
    fun quien_quedo_encimado_siempre_puede_alejarse() {
        val b = con(Bulto3d(0f, 0f, 1f))
        assertFalse(b.topa(0.5f, 0f, 0.7f, 0f, 0.26f))
        assertTrue(b.topa(0.5f, 0f, 0.3f, 0f, 0.26f))
        assertFalse(b.topaCoche(0.5f, 0f, 1.2f, 0f, 0f, 0.9f, 2.2f))
    }

    @Test
    fun el_coche_choca_con_la_defensa_y_no_con_su_centro() {
        // Rumbo 0 = norte (-z): el poste está 2.3 m adelante y la trompa llega a 2.2.
        val b = con(Bulto3d(0f, -2.3f, 0.15f))
        assertTrue(b.topaCoche(0f, 0.5f, 0f, 0f, 0f, 0.9f, 2.2f))
        assertFalse(b.topaCoche(0f, 0.5f, 0f, 0.3f, 0f, 0.9f, 2.2f))
        // Junto a la puerta cabe sin rozar.
        assertFalse(b.topaCoche(1.2f, 0f, 1.2f, -2f, 0f, 0.9f, 2.2f))
    }

    @Test
    fun un_bote_de_basura_no_para_un_coche_pero_si_a_una_persona() {
        val b = Bultos3d().also { it.deModelo("bote_basura", 0f, 0f, 0f) }
        assertFalse(b.topaCoche(0f, 3f, 0f, 2f, 0f, 0.9f, 2.2f))
        assertTrue(b.topa(0f, 1f, 0f, 0.5f, 0.26f))
    }

    @Test
    fun la_gente_rodea_el_puesto_por_el_lado_de_la_calle_sin_brincos() {
        // Camina hacia el este sobre el eje x; la calle queda al sur (+z).
        val b = con(Bulto3d(0f, 0.05f, 0.7f, 0f, 1f))
        var antes = 0f; var maximo = 0f
        var x = -4f
        while (x <= 4f) {
            val d = b.rodeo(x, 0f, 1f, 0f)
            assertTrue(d >= 0f, "se fue contra la pared en x=$x: $d")
            assertTrue(abs(d - antes) < 0.12f, "brinco de ${d - antes} en x=$x")
            antes = d; maximo = maxOf(maximo, d)
            // En la parte más ancha del puesto ya va por fuera.
            if (abs(x) < 0.2f) assertTrue(sqrt(x * x + (d - 0.05f) * (d - 0.05f)) > 0.7f, "atraviesa el puesto en x=$x")
            x += 0.05f
        }
        assertTrue(maximo < 1.3f)
        assertEquals(0f, b.rodeo(4f, 0f, 1f, 0f))
    }

    @Test
    fun los_circulos_de_un_modelo_giran_con_el() {
        // De frente al sur (rumbo PI), la izquierda del puesto (+x local) queda al este.
        val pi = 3.1415927f
        val sur = Bultos3d().also { it.deModelo("puesto_tacos", 10f, 10f, pi) }
        assertTrue(sur.cerca(10.55f, 10.08f, 0.1f))
        assertTrue(sur.cerca(9.45f, 10.08f, 0.1f))
        assertFalse(sur.cerca(10f, 11.5f, 0.3f))
        val este = Bultos3d().also { it.deModelo("puesto_tacos", 10f, 10f, pi / 2f) }
        assertTrue(este.cerca(10.08f, 10.55f, 0.1f))
        assertFalse(este.cerca(11.5f, 10f, 0.3f))
    }
}
