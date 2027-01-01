package ovh.gabrielhuav.pow.features.map_exterior.world3d

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Qué sonidos salen de la memoria cuando ya no caben. */
class MemoriaSonidos3dTest {
    private val m = MemoriaSonidos3d(5, tope = 100)

    @Test
    fun nunca_pasa_del_tope_y_sale_el_que_lleva_mas_sin_usarse() {
        for (i in 0..2) { m.entra(i, 30); m.enUso(i, 10L + i) }
        assertEquals(MemoriaSonidos3d.CABE, m.sobra(10, 50))
        m.enUso(0, 40)
        assertEquals(1, m.sobra(30, 50))
        m.sale(1)
        assertEquals(MemoriaSonidos3d.CABE, m.sobra(30, 50))
        assertEquals(60, m.total)
        assertFalse(m.esta(1)); assertTrue(m.esta(0))
    }

    @Test
    fun lo_que_esta_sonando_no_sale_aunque_no_quepa_otro() {
        m.entra(0, 90); m.enUso(0, 500)
        assertEquals(MemoriaSonidos3d.NO_CABE, m.sobra(30, 100))
        assertEquals(0, m.sobra(30, 501))
    }
}
