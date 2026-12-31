package ovh.gabrielhuav.pow.features.map_exterior.world3d

import kotlin.test.Test
import kotlin.test.assertEquals

class Malla3dTest {
    private fun indices(m: MallaLista, capa: Int) = m.capas[capa * 2 + 1]

    @Test
    fun cada_celda_va_a_la_capa_que_se_dibuja_con_su_textura() {
        val m = Malla3d(0f, 0f)
        m.pared(Capa.SOLIDO, Celda.abarrotes, 0f, 0f, 4f, 0f, 0f, 3f, 0xFFFFFF)
        m.pared(Capa.SOLIDO, Celda.local_barberia, 4f, 0f, 8f, 0f, 0f, 3f, 0xFFFFFF)
        m.pared(Capa.DETALLE, Celda.muro_mural_catrina, 8f, 0f, 12f, 0f, 0f, 3f, 0xFFFFFF)
        val l = m.lista()
        assertEquals(6, indices(l, Capa.SOLIDO), "la primera textura")
        assertEquals(12, indices(l, Capa.FACHADA), "la segunda textura")
        assertEquals(0, indices(l, Capa.DETALLE), "una fachada nunca se dibuja con la primera textura")
    }

    @Test
    fun las_dos_texturas_tienen_el_mismo_acomodo() {
        val primera = Celda.entries.filter { !it.esFachada }; val segunda = Celda.entries.filter { it.esFachada }
        assertEquals(primera.map { it.u0 to it.v0 }, segunda.map { it.u0 to it.v0 })
    }
}
