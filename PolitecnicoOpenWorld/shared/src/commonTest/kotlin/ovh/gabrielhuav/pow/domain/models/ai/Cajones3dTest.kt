package ovh.gabrielhuav.pow.domain.models.ai

import ovh.gabrielhuav.pow.domain.models.geo.GeoPoint
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Los estacionamientos de un campus 3D se llenan sin que se note y el coche que te llevas no se duplica. */
class Cajones3dTest {
    private val aqui = GeoPoint(19.5, -99.18)
    private fun alNorte(m: Double) = GeoPoint(19.5 + m / 111_320.0, -99.18)
    private fun lote(vararg m: Double) = Cajones3d(m.map { Cajon3d(alNorte(it), 0f) })

    @Test
    fun se_llenan_los_cercanos_sin_encimarse_ni_aparecer_sobre_el_jugador() {
        val (nuevos, _) = lote(1.0, 20.0, 21.0, 40.0, 400.0).actualizar(aqui, emptyList(), 1f, null)
        assertEquals(listOf("PARKED_C3D_1", "PARKED_C3D_3"), nuevos.map { it.id })
    }

    @Test
    fun el_coche_que_te_llevas_no_reaparece_hasta_que_te_alejas() {
        val l = lote(20.0)
        assertEquals(1, l.actualizar(aqui, emptyList(), 1f, null).first.size)
        assertTrue(l.actualizar(aqui, emptyList(), 1f, null).first.isEmpty())
        assertEquals(setOf("PARKED_C3D_0"), l.actualizar(alNorte(500.0), emptyList(), 1f, null).second)
        assertEquals(1, l.actualizar(aqui, emptyList(), 1f, null).first.size)
    }

    @Test
    fun el_cajon_del_coche_que_dejaste_no_se_rellena_con_su_mismo_id() {
        val l = lote(20.0)
        l.actualizar(aqui, emptyList(), 1f, null)
        l.actualizar(alNorte(500.0), emptyList(), 1f, null)
        l.protegidos = setOf("PARKED_C3D_0")
        assertTrue(l.actualizar(aqui, emptyList(), 1f, null).first.isEmpty())
        l.protegidos = emptySet()
        assertEquals(1, l.actualizar(aqui, emptyList(), 1f, null).first.size)
    }

    @Test
    fun ya_estrenado_el_mundo_nadie_ve_aparecer_un_coche() {
        val l = lote(120.0, 300.0)
        l.actualizar(aqui, emptyList(), 1f) { _, _ -> true }
        assertTrue(l.actualizar(alNorte(200.0), emptyList(), 1f) { _, _ -> true }.first.isEmpty())
        assertEquals(1, l.actualizar(alNorte(200.0), emptyList(), 1f) { _, _ -> false }.first.size)
    }

    @Test
    fun no_pasan_del_tope_de_la_calidad() {
        val l = Cajones3d((0 until 40).map { Cajon3d(GeoPoint(19.5 + (it / 8 + 1) * 8 / 111_320.0, -99.18 + (it % 8) * 8 / 104_900.0), 90f) })
        assertEquals(9, l.actualizar(aqui, emptyList(), 0.6f, null).first.size)
    }
}
