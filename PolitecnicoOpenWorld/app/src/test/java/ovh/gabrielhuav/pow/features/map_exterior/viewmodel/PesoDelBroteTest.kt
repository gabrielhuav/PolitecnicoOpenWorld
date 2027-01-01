package ovh.gabrielhuav.pow.features.map_exterior.viewmodel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PesoDelBroteTest {
    @Test
    fun en_mundo_libre_los_infectados_de_la_calle_solo_salen_de_noche() {
        for (h in 6..19) assertEquals("a las $h", 0.0, pesoDelBrote(h, 0.0, mision3Hecha = true, mundoLibre = true), 0.0)
        for (h in listOf(20, 21, 23, 0, 3, 5)) assertTrue("a las $h", pesoDelBrote(h, 1.0, mision3Hecha = false, mundoLibre = true) > 0.5)
    }

    @Test
    fun en_la_campania_y_en_supervivencia_sigue_igual() {
        assertEquals(0.25, pesoDelBrote(12, 0.0, mision3Hecha = false, mundoLibre = false), 1e-9)
        assertEquals(0.70, pesoDelBrote(23, 1.0, mision3Hecha = true, mundoLibre = false), 1e-9)
    }
}
